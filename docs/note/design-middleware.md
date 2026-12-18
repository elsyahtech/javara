# Desain Middleware dan Fondasi Keamanan Request JAVARA

> **Status: Baseline awal dikunci (DECIDED).** Perilaku keamanan dasar, urutan
> pemrosesan request, dan kriteria kesiapan menjadi baseline untuk tahap awal;
> revisi dapat dilakukan berdasarkan kebutuhan implementasi atau deployment.
> Detail konfigurasi operasional memakai default aman yang dapat di-override.
> Endpoint login belum termasuk implementasi middleware ini. Pemetaan atau
> penilaian terhadap ASVS belum dibahas dan tidak diklaim oleh dokumen ini.

## Tujuan dan batas

Middleware menyediakan kontrol lintas-endpoint agar endpoint login dan
management tidak membangun autentikasi, tenant scope, error handling, atau
logging secara terpisah.

Fondasi ini mencakup:

- request/correlation ID dan konteks logging;
- CORS, security headers, dan perlindungan CSRF sesuai transport;
- security filter chain, autentikasi, serta default-deny authorization;
- resolusi tenant context sesudah autentikasi;
- pemetaan kegagalan keamanan/validasi ke response standar;
- rate limiting dan pencatatan keamanan tanpa secret.

Middleware tidak menggantikan pemeriksaan otorisasi pada service/domain,
transactional audit, atau isolasi tenant di query/repository. Batas ukuran
request, timeout server, TLS termination, dan trusted proxy tetap bagian
konfigurasi server/deployment; middleware harus memakai hasil konfigurasi itu
tanpa menganggap header proxy dari sumber tak tepercaya.

## Temuan implementasi saat ini

- Fondasi awal `SecurityFilterChain` kini mengaktifkan stateless access,
  default-deny, CORS, security headers, CSRF sesuai transport, serta response
  standar untuk 401/403. Route hanya dapat dibuka melalui explicit public atau
  authenticated route configuration; belum ada route aplikasi yang di-allowlist,
  dan login serta JWKS tetap belum diekspos.
- Request ID telah memakai `OncePerRequestFilter`, mempertahankan atribut untuk
  dispatch error/async, dan memasang response header serta MDC. Tenant Context
  memakai `OncePerRequestFilter` pada route yang didaftarkan melalui
  `app.security.tenant-context.tenant-scoped-paths`; filter menerapkan pemilihan
  tenant `SINGLE`/`SHARED`, memvalidasi membership aktif terhadap subject JWT,
  dan menyimpan konteks request. Permission-based authorization dan resource
  scope checks tersedia melalui `app.security.routes.permission-routes`.
  Setiap rule harus dicantumkan juga pada `authenticated-paths`; rule memeriksa
  permission aktif melalui membership, role assignment, role, dan permission
  yang semuanya aktif dalam tenant yang sama. Rule dapat mensyaratkan resource
  role atau membership aktif dengan ID path yang terikat ke tenant context.
  Permission, tenant context, atau authorization storage yang tidak valid/
  tersedia menghasilkan deny (storage unavailable menghasilkan 503).
- Konfigurasi typed sudah menyediakan `app.web.request-id`, `app.web.cors`,
  `app.security.headers`, `app.features.resource-server`, dan
  `app.features.rate-limiting`.
- Default config mengaktifkan request ID (`X-Request-ID`) dan security headers,
  menonaktifkan CORS, serta memberi daftar header CORS default termasuk
  `Authorization`, `X-Request-ID`, `X-Tenant-Key`, dan `X-XSRF-TOKEN`.
- JWT resource-server hanya diaktifkan untuk explicit authenticated route.
  Decoder memvalidasi RS256, issuer, audience, `kid`, expiry, account status,
  dan session `sid` aktif. Rate limiter pre-auth memakai Redis atomic fixed-window
  counter dan feature flag yang sudah ada.
- Dependency Spring Security dan resource server tersedia. Menambahkan
  dependency baru tidak menjadi prasyarat desain ini.

## Urutan pemrosesan request yang dituju

Urutan berikut adalah urutan tanggung jawab; detail filter order mengikuti
Spring Security saat implementasi dan harus dibuktikan dengan integration test.

1. **Server boundary:** terapkan batas header/body, timeout, TLS/proxy policy.
   Hanya trusted proxy yang boleh menentukan forwarded host/protocol/client IP.
2. **Request ID:** implementasikan sebagai `OncePerRequestFilter`. Validasi ID
   masuk terhadap batas panjang dan karakter aman; gunakan nilai valid atau
   buat ID baru. Set response header dan MDC/log context, lalu bersihkan MDC
   pada akhir request. Jangan menerima nilai yang memungkinkan log injection.
3. **CORS:** proses preflight dan origin/method/header allowlist dari config.
   CORS bukan autentikasi maupun otorisasi.
4. **Security headers dan CSRF:** tambahkan response headers sesuai policy.
   CSRF dimatikan hanya untuk jalur stateless Bearer yang tidak menerima
   credential ambient browser. Bila JWT/session credential memakai cookie,
   CSRF protection wajib aktif dan harus memakai kontrak cookie/token yang
   disepakati.
5. **Route policy dan authentication:** tentukan route public/protected secara
   eksplisit, autentikasi request protected, dan bentuk kegagalan 401/403
   melalui handler standar. Jangan memakai fallback ke identitas anonim pada
   route protected.
6. **Tenant context:** implementasikan sebagai `OncePerRequestFilter`, hanya
   untuk endpoint tenant-scoped. Resolve setelah identitas tervalidasi, lalu
   validasi tenant, account/session, membership, status, dan relasi dalam scope
   yang sama. Jangan percaya header tenant sebagai bukti akses.
7. **Authorization:** cek capability yang diperlukan secara exact-match
   terhadap role/permission aktif. Terapkan aturan domain di authorization
   component/service; middleware menyediakan principal/context yang
   terverifikasi, bukan keputusan akses generik tanpa policy endpoint.
8. **Controller/service:** controller memetakan `ServiceResult<T>` ke
   `ApiResponse<T>` dan HTTP status. Audit mutasi disimpan transactional
   bersama perubahan domain.
9. **Failure handling:** tangani exception pada lapisan pemiliknya, jangan
   menelan error. Selalu bersihkan request/security context setelah request,
   termasuk saat terjadi exception.

Gunakan `SecurityContext` untuk principal Spring Security. Tenant context
adalah immutable, request-scoped data; jangan menyimpan tenant atau principal
di static mutable state. Bila implementasi memerlukan `ThreadLocal`, wajib
dibersihkan pada `finally` dan diuji pada thread reuse/async boundary.

### Once-per-request dan dispatch boundary

- Request ID filter dan Tenant Context filter memakai Spring
  `OncePerRequestFilter`; jangan menggantinya dengan filter servlet generik
  yang memproses request/dispatch berulang tanpa kontrol.
- Atur perilaku `REQUEST`, `ASYNC`, dan `ERROR` dispatch secara eksplisit
  melalui hook filter yang sesuai. Jangan mengandalkan default Spring tanpa
  mengujinya.
- Simpan request ID dan tenant context tervalidasi sebagai request attributes.
  Saat terjadi internal forward ke `/error`, gunakan kembali request ID yang
  sama dan restore konteks logging yang telah disanitasi; jangan membuat ID
  baru atau me-resolve ulang tenant berdasarkan path `/error`.
- Tenant context yang dipertahankan untuk error dispatch hanya untuk korelasi
  log. Error handler tidak boleh menggunakannya sebagai otorisasi baru atau
  mengungkap tenant/resource pada response.
- Untuk async processing/dispatch, propagasikan hanya konteks yang diperlukan
  secara eksplisit ke executor/thread (`SecurityContext` propagation dan
  logging context); jangan mengandalkan MDC atau `ThreadLocal` yang terbawa
  otomatis. Bersihkan konteks pada thread setelah pekerjaan selesai.
- Uji exception sebelum controller, nested/error dispatch, async dispatch,
  response header, kestabilan ID/context, dan cleanup pada thread reuse.

## Policy route dan mode instance

Setiap route harus ditandai secara eksplisit sebagai public, authenticated
platform-wide, atau authenticated tenant-scoped. Route yang tidak terdaftar
secara eksplisit ditolak.

| Mode | Policy middleware |
| :--- | :--- |
| SSO aktif | Route public hanya untuk fungsi yang memang public (termasuk login/JWKS sesuai kontraknya); route protected wajib autentikasi lokal/JAVARA dan otorisasi. |
| SSO=false, STANDALONE | Hanya route public eksplisit yang dapat digunakan. Route lain ditolak; tidak ada fallback ke login, key, atau identity store lokal JAVARA. |
| SSO=false, CONNECTED | Tetap **DEFERRED** sampai runtime tersedia. Target desainnya adalah validasi token/tenant dan baca authorization pusat dengan fail-closed; jangan aktifkan hanya dengan config flag sebelum kontrak dan readiness gate CONNECTED terpenuhi. |

Untuk login, path yang dipilih adalah `POST /api/v1/account/login`. Untuk
publikasi key, `GET /oauth2/jwks` menggunakan format JWKS standar dan bukan
`ApiResponse`. Public hanya berarti tidak perlu principal yang sudah login;
rate limit dan validasi input tetap berlaku. Semua endpoint JAVARA biasa
menggunakan `ApiResponse<T>`.

### Resolusi tenant context

- Route non-tenant-scoped (public atau platform-wide) tidak meminta tenant
  context.
- `SINGLE`: tenant tunggal implisit; jika `X-Tenant-Key` dikirim pada endpoint
  tenant-scoped, tolak dengan HTTP `400 Bad Request` dan kode stabil
  `TENANT_HEADER_NOT_ALLOWED`.
- `SHARED`: endpoint tenant-scoped mewajibkan `X-Tenant-Key`; header memilih
  konteks tetapi tidak memberi akses.
- JWT tidak memiliki tenant claim. Gunakan `sub`/`sid` untuk identitas dan
  sesi; validasi membership, permission, dan resource terhadap tenant context
  aktif.
- Route yang memerlukan otorisasi wajib memiliki `permission-routes` dengan
  permission key exact-match, dan path-nya juga dicantumkan pada
  `authenticated-paths`. Untuk resource role/membership, konfigurasi
  `resource-type` dan `resource-id-variable` agar lookup memastikan resource
  aktif berada pada tenant yang sama. Query baca/tulis domain lain tetap wajib
  membatasi tenant di repository/service; pemeriksaan permission route bukan
  pengganti scope predicate pada query resource.
- Tenant tidak dikenal/nonaktif memakai error generik dan tidak boleh
  mengungkap keberadaan tenant lain.
- Di CONNECTED, tenant context harus divalidasi terhadap sumber pusat setiap
  request protected; perilaku detail tetap mengikuti draft
  [`design-connected-mode.md`](./design-connected-mode.md).

## Kontrak autentikasi dan otorisasi

- Spring Security menjadi security chain tunggal untuk route aplikasi; jangan
  membuat filter autentikasi paralel yang mengurai JWT sendiri.
- SSO aktif memakai JWT JAVARA dengan algoritma/issuer/audience yang
  dikonfigurasi, memvalidasi signature, `kid`, `iss`, `aud`, `exp`, dan status
  sesi `sid` sesuai policy session. Tidak cukup hanya memvalidasi signature.
- Mode akses token (`BEARER` default saat ini atau `COOKIE`) perlu konsisten
  dengan CSRF, CORS credentials, cookie security, dan logout/revocation. Jangan
  membuka mode cookie dengan CSRF nonaktif.
- Otorisasi memakai permission key exact-match; wildcard `*` tidak didukung.
  Akun nonaktif, sesi dicabut, membership tidak aktif, tenant tidak valid, atau
  permission tidak ada menghasilkan deny.
- `TENANT_ADMIN` system-managed dan invariant minimal satu admin aktif tetap
  enforced di domain/service/database; filter tidak menjadi satu-satunya
  penjaga invariant.
- Break-glass hanya di SHARED dan mengikuti entitlement serta policy validasi
  tiket yang tercatat di desain role/permission dan ticketing. Status Platform
  Admin sendiri tidak memberi tenant access.

## Error, response, dan logging

### Format response

- Endpoint JAVARA biasa: `ApiResponse.success(...)` atau
  `ApiResponse.failure(...)`; status HTTP harus sama dengan field `httpCode`.
- Service mengembalikan `ServiceResult<T>`; wrapper service tidak pernah
  diserialisasi langsung sebagai response publik.
- Endpoint protokol seperti OAuth2/OIDC/JWKS memakai format protokol.
- Security filter errors yang terjadi sebelum controller harus memakai response
  standar yang sama untuk endpoint JAVARA biasa. Sediakan handler 401 dan 403
  pada security chain; exception MVC/validation dipetakan pada advice global.
- Error mengandung kode stabil, bukan exception class, SQL, stack trace, token,
  atau detail yang membocorkan tenant/account lain.

### Kode status default

| Kondisi | HTTP status | Contoh kode error |
| :--- | :--- | :--- |
| Request malformed atau validasi input gagal | `400` | `INVALID_REQUEST` |
| `X-Tenant-Key` dikirim pada endpoint tenant-scoped dalam mode `SINGLE` | `400` | `TENANT_HEADER_NOT_ALLOWED` |
| Tidak ada credential/credential tidak valid | `401` | `UNAUTHENTICATED` |
| Identitas valid tetapi policy menolak akses | `403` | `ACCESS_DENIED` |
| Tenant/resource tidak ditemukan dalam scope aktif | `404` | `NOT_FOUND` atau kode generik tenant |
| Pelanggaran invariant/conflict state | `409` | Kode domain spesifik yang stabil |
| Rate limit terlampaui | `429` | `RATE_LIMITED`; sertakan `Retry-After` jika retry window diketahui |
| Body melebihi batas identity extraction login | `413` | `REQUEST_BODY_TOO_LARGE` |
| Redis rate-limit counter tidak tersedia | `503` | `RATE_LIMITER_UNAVAILABLE`; request ditolak (fail-closed) |
| Tenant resolver/data store tidak tersedia | `503` | Kode tenant/tenancy unavailable yang stabil |
| Kegagalan internal | `500` | `INTERNAL_ERROR`; detail hanya pada log terlindungi |

Pesan login tidak boleh mengungkap apakah email, password, status akun, atau
tenant-local identity yang gagal. Jangan mencatat password, access/refresh
token, cookie, `Authorization`, secret, atau payload sensitif. Request ID boleh
dicatat untuk korelasi; activity audit domain tidak digantikan oleh access log.

## Rate limiting

Rate limiting memiliki dua tahap policy yang terpisah:

- **Pre-auth (public/login):** gunakan client IP yang diperoleh dari koneksi
  langsung atau forwarded header hanya jika dikirim oleh trusted proxy yang
  dikonfigurasi. Untuk login, gunakan bucket IP dan bucket terpisah berdasarkan
  identity key yang dinormalisasi (email: trim dan lowercase); masing-masing
  memakai batas 10 request per 1 menit secara default, dan request ditolak jika
  salah satu bucket melewati batas. Jika identity tidak ada/valid, bucket IP
  tetap berlaku. Jangan menulis nilai identity mentah ke log; storage key/counter
  sebaiknya memakai representasi yang tidak mengungkap identity.
- Implementasi awal memakai fixed window dengan Redis Lua `INCR`/`PEXPIRE`
  atomik, sehingga counter berlaku lintas instance yang memakai Redis bersama.
  `Retry-After` memakai sisa TTL counter. Jika Redis tidak tersedia, request
  pada endpoint terdaftar ditolak dengan `503 RATE_LIMITER_UNAVAILABLE`.
- Key bucket IP dan identity memakai HMAC-SHA-256 menggunakan
  `app.security.rate-limits.key-hmac-secret`; installer menghasilkan secret
  acak dan konfigurasi runtime wajib merahasiakannya. Endpoint identity rate
  limit hanya membaca `body.email`, dengan batas body default 64 KiB.
- **Post-auth (protected):** endpoint dapat didaftarkan pada policy terpisah
  dengan key principal yang tervalidasi dan, bila sesuai, tenant scope. Jangan
  menggunakan identity/header yang dapat dipilih bebas oleh pemanggil sebagai
  satu-satunya bucket.
- Satu request ditolak dengan `429 RATE_LIMITED` saat salah satu bucket yang
  dikonfigurasi untuk endpoint itu melampaui limit. Sertakan `Retry-After`
  bila backend/algoritma dapat menghitung waktu retry dengan benar.
- Registry policy endpoint harus modular: konfigurasi per endpoint mencakup
  method/path matcher, limit, window, dan key dimensions. Endpoint tak
  terdaftar tidak dikenai policy tambahan rate limiter; security chain dan
  route default-deny tetap berlaku. Hindari path matcher luas yang tanpa
  sengaja mengubah cakupan.
- Saat `make install`, seed policy awal untuk `POST /api/v1/account/login`
  dengan `max-requests: 10` dan `window: 1m`, memakai bucket IP dan normalized
  identity. Nilai dapat di-override.
- `make security-setup` memungkinkan developer menambah, mengubah, dan
  menghapus pendaftaran endpoint/policy sesuai deployment, tanpa mengubah
  kode aplikasi. Perubahan config harus divalidasi dan diterapkan secara
  atomik; konfigurasi invalid tidak boleh menonaktifkan seluruh perlindungan
  secara diam-diam.
- Rate limit bukan pengganti throttling/verifikasi credential, dan tidak boleh
  menjadi permanent account lockout. Jangan mencatat email/IP mentah pada
  security log lebih dari yang diperlukan; retensi dan akses log dibatasi.

Post-auth rate limit belum didaftarkan secara global; kebutuhan dan key dimension
untuk policy itu ditentukan saat endpoint protected terkait dibuat. Default awal
login tetap 10 request per 1 menit per bucket key yang aktif.

## Konfigurasi dan default

Gunakan typed configuration yang sudah ada sebagai sumber tunggal dan validasi
konfigurasi saat startup. Perluas modul config yang ada, jangan menambah
boolean/field duplikat untuk policy yang sama.

| Area | Default saat ini | Ketentuan |
| :--- | :--- | :--- |
| Request ID | Enabled, `X-Request-ID` | Validasi input; jika invalid/missing, buat ID baru. Nama header dapat dioverride secara valid. |
| CORS | Disabled; origin kosong; credentials false | Saat diaktifkan, origin harus explicit dan bukan wildcard; credentials tidak boleh dipasangkan dengan wildcard. |
| Security headers | Enabled | Gunakan Spring Security headers dan konfigurasi deployment-aware; HSTS hanya untuk HTTPS/TLS deployment. Hindari mengiklankan framework/server detail. |
| JWT transport | `BEARER` | Bila deployment memilih cookie, aktifkan CSRF dan validasi konfigurasi cookie Secure/SameSite serta CORS credentials. |
| Rate limiting | Feature flag enabled; installer seed login `POST /api/v1/account/login`: 10 requests / 1m pada setiap bucket aktif | Fixed window Redis atomic counter, fail-closed saat Redis unavailable; HMAC-SHA-256 bucket keys. Pre-auth memakai bucket IP dan normalized identity (trim/lowercase email) terpisah; request ditolak jika salah satu melewati batas. Registry pre-auth dapat diatur lewat `make security-setup`; nilai lain dapat dioverride. |
| Forwarded headers | `none`, trusted proxy list kosong | Jangan percaya forwarded header sebelum proxy range dikonfigurasi. |
| Connected mode | Deferred | Tidak mengaktifkan remote trust/access hanya dengan memilih flag; butuh readiness gate tersendiri. |

Nilai operasional (CORS origins, rate limits, proxy ranges, cookie details, dan
throttling windows) dapat diubah developer per deployment. Nilai wajib
divalidasi dengan fail-fast; konfigurasi tidak valid tidak boleh diam-diam
menurunkan policy keamanan.

Contoh bentuk konfigurasi yang diusulkan (nama property final mengikuti typed
binding implementasi):

```yaml
app:
  security:
    routes:
      public-paths: []
      authenticated-paths:
        - /api/v1/tenant/roles/{roleId}
      permission-routes:
        - method: GET
          path: /api/v1/tenant/roles/{roleId}
          permission: tenant:roles:read
          resource-type: TENANT_ROLE
          resource-id-variable: roleId
    tenant-context:
      tenant-scoped-paths:
        - /api/v1/tenant/**
    rate-limits:
      key-hmac-secret: "<generated secret; never log>"
      max-identity-body-bytes: 65536
      endpoints:
        - id: account-login
          method: POST
          path: /api/v1/account/login
          max-requests: 10
          window: 1m
          keys:
            - ip
            - identity
          identity-source: body.email
          identity-normalization:
            - trim
            - lowercase
```

Gunakan feature flag yang sudah ada, `app.features.rate-limiting`, untuk
mengaktifkan atau menonaktifkan fungsi rate limiting; jangan menambah flag
kedua untuk policy yang sama.

`make install` menginisialisasi entry login dan membuat secret HMAC secara acak.
`make security-setup` mempertahankan secret yang sudah ada, mengatur limit login,
dan mendaftarkan endpoint pre-auth tambahan. Setiap entry divalidasi; secret/key
material tidak ditampilkan.

## Urutan implementasi sebelum endpoint login

1. Tetapkan route classification, mode policy, error-code mapping, dan config
   validation.
2. Implementasikan request ID dan tenant context `OncePerRequestFilter`,
   dispatch behavior, CORS, security headers, centralized error mapping, dan
   Spring Security chain.
3. Tambahkan JWT authentication/resource-server path untuk protected request,
   dengan 401/403 standar dan tanpa endpoint login terlebih dahulu.
4. Tambahkan tenant context resolver serta exact-match authorization hook;
   uji `SINGLE`/`SHARED` dan fail-closed behavior.
5. Tambahkan endpoint registry rate limiting, default login policy
   `10 requests / 1m`, konfigurasi `make security-setup`, log redaction, dan
   negative-path integration tests.
6. Baru implementasikan `POST /api/v1/account/login` setelah readiness gates
   berikut lulus.

## Readiness gate

Login endpoint belum boleh dibuka sampai:

- route default-deny dan public allowlist teruji;
- security errors sebelum controller menghasilkan `ApiResponse` dengan status
  HTTP/`httpCode` konsisten;
- invalid/missing JWT ditolak dan protected route tidak menerima anonymous
  fallback;
- `X-Request-ID`, logging correlation, context cleanup, CORS, dan security
  headers teruji pada success/error/async dispatch paths;
- Request ID dan tenant context filter teruji pada REQUEST, ASYNC, dan ERROR
  dispatch; error forward memakai ID yang sama dan context tidak ter-reset;
- tenant rules untuk SINGLE (`X-Tenant-Key` mendapat `400
  TENANT_HEADER_NOT_ALLOWED`) dan SHARED (header wajib) teruji;
- login pre-auth rate limit menerapkan limit default 10/1m pada bucket IP dan
  normalized identity, dapat dituning lewat `make security-setup`, dan tidak
  menulis identity mentah ke log;
- cookie mode tidak dapat berjalan tanpa CSRF protection; Bearer path bebas
  dari credential rahasia di log;
- middleware fail-closed saat status sesi/tenant/authorization tidak dapat
  dipastikan;
- route OAuth2/JWKS dikecualikan hanya dari `ApiResponse` envelope, bukan dari
  security headers, request ID, atau rate controls yang relevan.

Desain ini adalah baseline fondasi lintas-cutting sebelum login. Nilai
deployment dan detail implementasi filter Spring dapat disesuaikan selama
kontrak, urutan keamanan, dan readiness gates di atas tetap dipenuhi. Pemetaan
ASVS dapat dilakukan terpisah pada tahap berikutnya.