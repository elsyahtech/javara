# Desain Role dan Permission JAVARA

> **Status: Desain keseluruhan role/permission dan baseline endpoint telah
> dikunci. Bentuk payload, pagination, serta detail error dapat difinalkan
> bertahap sebelum masing-masing endpoint diimplementasikan. Property dan
> tuning deployment tetap dapat dioverride sesuai kontrak konfigurasi.**
> Keputusan terbuka hanya memblokir fitur atau endpoint yang bergantung padanya;
> keputusan yang sudah final dapat dikerjakan bertahap sesuai urutan keamanan.

Status di dokumen ini dibedakan sebagai:

- **DECIDED**: requirement perilaku sudah disepakati.
- **OPEN**: perlu dipilih sebelum kontrak implementasi dikunci.
- **DEFERRED**: sengaja tidak ditentukan pada tahap ini; tetap menjadi prasyarat
  sebelum fitur terkait diimplementasikan.

## Tujuan dan keputusan yang sudah disepakati

- JAVARA pusat mengelola definisi permission, role, dan mapping role-permission
  melalui endpoint yang terotorisasi.
- Child API CONNECTED tidak memiliki endpoint CRUD role/permission. Ia
  memvalidasi token melalui JWKS JAVARA, memetakan operasi bisnis ke permission
  key yang disepakati, lalu memeriksa hak akses melalui Redis/database ekosistem
  JAVARA. STANDALONE tidak terhubung ke IAM pusat, tidak mendukung protected
  endpoints, dan hanya menerima route yang dinyatakan public secara eksplisit.
- PostgreSQL JAVARA adalah sumber kebenaran; Redis adalah cache authorization.
- JAVARA menyediakan baseline permission administrasi tenant yang terkurasi.
  Permission domain diberikan sesuai kebutuhan; permission baru tidak otomatis
  diberikan ke semua role.
- Opsi `Enable SSO` pada installer menentukan apakah instance menyediakan
  capability lokal sebagai SSO JAVARA. Mode ini terpisah dari `SINGLE`/`SHARED`
  dan tidak mematikan validasi token pada instance Child API.
- Selama dukungan CONNECTED belum tersedia, `make install` hanya mendukung
  `SSO=true` atau `SSO=false` dengan STANDALONE. CONNECTED tidak ditawarkan;
  setelah didukung, default mode `SSO=false` kembali ke CONNECTED.

## Mode capability SSO

Konfigurasi lokal yang diusulkan: `app.security.sso.enabled`, diisi oleh prompt
`Enable JAVARA SSO` pada `make install`, dengan default `true`. Selama CONNECTED
belum didukung, pilihan `false` berarti STANDALONE. Setelah mode CONNECTED
diimplementasikan, wizard menyediakan pilihan mode dengan default CONNECTED:

| Pilihan | Kapabilitas lokal | Konfigurasi dan perilaku |
| :--- | :--- | :--- |
| `SSO=true` | Endpoint dan bean core IAM/SSO aktif: login, penerbitan access/refresh JWT, JWKS, serta manajemen akun, tenancy, role, dan permission dengan guard yang sesuai. | Instance menjadi Identity & Access Provider. IdP eksternal hanya mengautentikasi; JAVARA tetap menerbitkan JWT untuk Child API. Business API/logic boleh berjalan bersamaan. |
| `SSO=false`, `CONNECTED` (mode Child API) | Endpoint dan bean core IAM/SSO lokal dinonaktifkan, termasuk login serta manajemen akun/tenancy/role/permission. Instance tidak membuat Bootstrap Admin atau menerbitkan JWT/JWKS sendiri. | Memvalidasi JWT lewat JWKS JAVARA SSO dan membaca (tidak menulis) authorization data dari ekosistem pusat. Business data tetap lokal. Jika memakai IdP langsung di Child API di luar alur JAVARA SSO, proteksi/verifikasinya di luar tanggung jawab core JAVARA SSO. |
| `SSO=false`, `STANDALONE` | Endpoint/bean core IAM/SSO dan integrasi JWKS dinonaktifkan; tidak ada autentikasi atau authorization terpusat. | Berjalan dengan database lokal untuk business logic dan tanpa koneksi ke ekosistem JAVARA SSO/IAM pusat. Hanya endpoint yang dideklarasikan public secara eksplisit yang dapat digunakan; protected endpoints tidak didukung dan route lain ditolak. |

Status implementasi: perilaku CONNECTED sudah didefinisikan, tetapi dukungan
installer/runtime CONNECTED ditunda. Keputusan sementara sudah dikunci:
`make install` hanya menawarkan SSO aktif atau STANDALONE; CONNECTED tidak
ditawarkan sampai seluruh dukungan runtime tersedia. Default mode setelah
CONNECTED tersedia adalah CONNECTED. Detail dan syarat resume dicatat di
[`design-connected-mode.md`](./design-connected-mode.md).

Dalam `CONNECTED`, endpoint protected harus fail-closed jika token atau
authorization data tidak dapat divalidasi; jangan fallback ke local issuer.
Dalam `STANDALONE`, tidak ada asumsi token JAVARA atau autentikasi user aplikasi.
Hanya route yang secara eksplisit dideklarasikan public dapat diakses; route
lainnya ditolak (deny-by-default). Proteksi jaringan/deployment dapat membatasi
akses infrastruktur, tetapi bukan pengganti authorization endpoint.
`Public API (No Auth)` adalah klasifikasi endpoint, bukan mode instance keempat;
route public dapat ada pada mode lain jika policy instance mengizinkannya.

`SINGLE`/`SHARED` tetap merupakan pilihan tenancy yang terpisah dari toggle SSO.
Pada `CONNECTED`, tenant context divalidasi terhadap tenant yang aktif di
ekosistem pusat; tidak diwajibkan membuat tenant JAVARA duplikat di database
business lokal. Pada `STANDALONE`, tenant/SSO pusat tidak diwajibkan; konteks
tenant lokal hanya diperlukan jika aplikasi business membutuhkannya.
Setelah CONNECTED tersedia, default mode operasi setelah SSO=false adalah
`CONNECTED`; selama dukungan ditunda, satu-satunya mode SSO-disabled yang
ditawarkan installer adalah STANDALONE.

## Model yang sudah ada

| Konsep | Model persistence saat ini | Implikasi desain |
| :--- | :--- | :--- |
| Permission | `javara_permissions`; global, `permission_key` sebagai primary key, memiliki `description` dan status `ACTIVE`/`DISABLED`. | Definisi permission tidak terikat tenant. Key perlu stabil; nonaktifkan, jangan hard-delete key yang dipakai. |
| Tenant role | `javara_tenant_roles`; setiap role milik satu tenant, `role_key` unik per tenant, status `ACTIVE`/`DISABLED`/`DELETED`. | Tidak ada platform role atau role template global. |
| Role-permission | `javara_tenant_role_permissions`; relasi role dan permission dengan key gabungan. | Permission yang dinonaktifkan harus berhenti memberi akses walaupun relasi lama masih tersimpan. |
| Membership-role | `javara_membership_role_assignments`; role diberikan pada membership dalam tenant yang sama; `assigned_by` dan `assigned_at` dicatat. | Validasi wajib mengikat account, membership, role, dan tenant dalam satu scope. |
| Platform Admin | `javara_platform_administrators`; status langsung pada account, terpisah dari tenant role. | Kewenangan platform saat ini bukan hasil dari tenant permission. |

Entity/repository untuk tabel tersebut sudah tersedia. Migration V6–V9 membentuk
schema tetapi tidak men-seed permission. Bootstrap saat ini membuat role
`TENANT_ADMIN` dan assignment membership di mode `SINGLE`, tanpa default
permission mapping. Role juga belum mempunyai penanda `system-managed`.

## Batas aktor dan scope

| Aktor | Scope normal | Kemampuan normal | Pembatasan |
| :--- | :--- | :--- | :--- |
| Bootstrap Admin | Platform-wide. | Mengelola permission catalog global dan operasi platform yang ditetapkan untuk Bootstrap Admin. | Tidak memperoleh akses mutasi tenant secara implisit; di SHARED akses tenant tetap memerlukan break-glass. |
| Platform Admin lain yang diberi kewenangan eksplisit | Platform scope sesuai capability yang didelegasikan. | Hanya menjalankan tindakan platform yang diberikan secara eksplisit, termasuk grant/revoke entitlement break-glass bila berwenang. | Tidak memperoleh akses tenant atau hak mengelola permission catalog global secara otomatis. |
| Tenant Admin | Tenant aktif saja; `X-Tenant-Key` wajib di `SHARED`, tenant tunggal implisit di `SINGLE`. | Mengelola custom role, mapping permission yang diizinkan, dan role assignment membership tenant-nya. | Tidak dapat membaca atau mengubah resource tenant lain. |
| Child API CONNECTED | Tidak mengelola katalog atau role. | Memvalidasi JWT, memetakan business operation ke permission key, lalu membaca authorization data melalui koneksi PostgreSQL/Redis pusat. | Koneksi pusat wajib; tanpa integrasi, gunakan STANDALONE. |
| Service STANDALONE | Tidak mengelola SSO/IAM JAVARA. | Menjalankan hanya route yang dinyatakan public secara eksplisit. | Tidak mendukung protected endpoint; route lain ditolak. |

Tenant key/header hanya memilih scope; tidak memberi otorisasi. Semua endpoint
tenant harus memastikan role, membership, account, dan tenant benar-benar berada
dalam scope yang sama. Jangan membocorkan keberadaan role/account tenant lain
melalui respons berbeda.

### Akses dukungan platform ke tenant

Pada mode SHARED, Bootstrap Admin/Platform Admin tidak memiliki akses tenant
secara implisit; akses dukungan tenant hanya melalui break-glass Just-in-Time
(JIT). Pada mode SINGLE, Bootstrap Admin juga menjadi Tenant Admin sehingga
operasi tenant normal dilakukan dengan membership/role tersebut, bukan
break-glass.

- Pilih tenant context secara eksplisit di SHARED.
- Status Platform Admin saja tidak memberi akses ke tenant. Kelayakan aktivasi
  disimpan sebagai entitlement terpisah untuk pasangan `platform_admin` dan
  `target_tenant`; request tidak dapat membawa flag bebas untuk memberi dirinya
  sendiri hak tersebut.
- Hanya admin platform yang memiliki hak grant/revoke terpisah boleh mengelola
  entitlement; admin tidak dapat memberi entitlement kepada dirinya sendiri.
  Grant/revoke entitlement harus diaudit.
- Entitlement berlaku sampai dicabut. Pencabutan segera membatalkan sesi
  break-glass aktif untuk pasangan admin+tenant yang sama.
- Admin yang memiliki entitlement tetap harus melakukan aktivasi eksplisit per
  operasi/sesi, dengan re-authentication dan masa aktif maksimum 60 menit.
  Sesi kedaluwarsa otomatis; aktivasi baru memerlukan konteks dan justifikasi
  baru.
- Request aktivasi wajib menyertakan `tenant_id` target, justifikasi singkat,
  dan nomor tiket/insiden yang valid sebelum akses diberikan.
- Catat aktivasi/context selection dan setiap mutasi: aktor, tenant, alasan atau
  ticket, waktu, request ID, target, serta perubahan before/after sebagai
  platform activity event. Audit context selection dan mutasi harus tersimpan
  secara transaksional bersama perubahan yang bersangkutan.
- Jika break-glass tidak aktif atau context tidak valid, tolak mutasi tenant.
- Break-glass tidak dapat melewati proteksi role sistem atau mengurangi
  permission minimum `TENANT_ADMIN`.

Aktivasi juga mewajibkan re-authentication. Kontrak validator tiket bersifat
modular; default produksi fail-closed jika validator yang memadai belum
dikonfigurasi. Format-only/pass-through tidak dianggap verifikasi dan hanya
boleh dipilih secara eksplisit, sesuai batasan deployment. Bootstrap Admin
mendelegasikan hak grant/revoke kepada admin platform lain; penerima tidak
boleh self-grant dan semua perubahan entitlement diaudit.

Status: lifecycle entitlement, delegasi, audit minimum, dan default validator
aman **DECIDED**. Gunakan baseline schema/audit yang extensible; detail
kolom/migration, retensi, akses baca, dan enrichment **CONFIGURABLE**. Provider
ticketing, jenis referensi, dan policy validasi **OPEN per deployment**. Jangan
aktifkan break-glass bila validator yang dikonfigurasi tidak dapat menyatakan
referensi valid. Detail ada di [`design-ticketing.md`](./design-ticketing.md).

## Kontrak endpoint role/permission — baseline dikunci

Path berikut adalah kandidat untuk direview. Endpoint hanya didaftarkan ketika
`app.security.sso.enabled=true`; semua operasi management memerlukan autentikasi
dan otorisasi. Endpoint tenant menggunakan konteks tenant terlindungi yang telah
disepakati.

Semua endpoint JAVARA biasa menggunakan envelope
`com.elsyah.tech.javara.core.response.ApiResponse<T>` yang sudah tersedia.
`httpCode` pada body harus sesuai dengan HTTP status aktual; payload sukses
berada pada `data`, sedangkan kegagalan memakai field `error` dan HTTP status
yang sesuai. Endpoint yang wajib mengikuti format protokol standar, seperti
OAuth2/OIDC atau JWKS, menjadi pengecualian dan menggunakan format protokolnya.
Envelope ini tidak mengunci bentuk DTO di dalam `data`; request/response payload
dan pagination dapat difinalkan bertahap per endpoint.

Service layer mengembalikan `com.elsyah.tech.javara.core.service.ServiceResult<T>`.
Controller menerjemahkan hasil tersebut ke `ApiResponse<T>` dan HTTP status;
`ServiceResult` bukan response body publik. Service result membawa status 2xx
untuk sukses atau 4xx/5xx untuk kegagalan. Kode error yang stabil diteruskan
melalui field `error` pada `ApiResponse`.

| No. | Method dan path | Tujuan | Aktor/scope |
| :---: | :--- | :--- | :--- |
| 1 | `GET /api/v1/platform/permissions` | Membaca katalog permission global. | Bootstrap Admin. |
| 2 | `POST /api/v1/platform/permissions` | Membuat permission global. | Bootstrap Admin. |
| 3 | `PATCH /api/v1/platform/permissions/{permissionKey}` | Mengubah deskripsi atau menonaktifkan permission non-baseline; key tidak berubah. | Bootstrap Admin. |
| 4 | `GET /api/v1/tenant/permissions` | Membaca permission aktif yang dapat dipetakan pada tenant aktif. | Tenant Admin berotorisasi; scope tenant aktif. |
| 5 | `GET /api/v1/tenant/roles` | Mendaftar role tenant. | Tenant Admin berotorisasi; scope tenant aktif. |
| 6 | `POST /api/v1/tenant/roles` | Membuat custom role. | Tenant Admin berotorisasi; scope tenant aktif. |
| 7 | `GET /api/v1/tenant/roles/{roleId}` | Membaca role dan mapping permission. | Tenant Admin berotorisasi; role harus berada dalam tenant aktif. |
| 8 | `PATCH /api/v1/tenant/roles/{roleId}` | Mengubah metadata atau status custom role. | Jika `system_managed=true`, `role_key`, nama, dan label tidak dapat diubah; disable/delete mendapat `409 Conflict`. |
| 9 | `PUT /api/v1/tenant/roles/{roleId}/permissions` | Mengganti permission set role. | Atomik dan idempotent; permission minimum `TENANT_ADMIN` tidak dapat dikurangi. |
| 10 | `PUT /api/v1/tenant/memberships/{accountId}/roles` | Mengganti role set membership. | Tenant aktif harus mempertahankan setidaknya satu membership aktif ber-role `TENANT_ADMIN`; pelanggaran mendapat `409 Conflict`. |

Kontrak route, method, dan aktor/scope pada tabel ini **DECIDED**. Tidak
menyediakan hard-delete: permission memakai `DISABLED`, role memakai `DELETED`;
schema permission memakai FK `ON DELETE RESTRICT`. Semantik PUT replace-set
yang atomik dan idempotent juga **DECIDED**. Field DTO, format pagination, dan
kode error terperinci difinalkan per endpoint sebelum implementasi endpoint
tersebut; hal ini tidak membuka kembali keputusan route dan scope yang sudah
dikunci.

## Desain katalog dan permission key

Katalog permission bersifat global karena entity tidak memiliki `tenant_id`.
Keputusan final: hanya Bootstrap Admin yang boleh membuat, membaca, mengubah
deskripsi, atau menonaktifkan permission global; Platform Admin lain tidak
memperoleh kewenangan katalog ini hanya karena status platform. Tenant Admin
hanya membaca permission aktif dan memetakan permission tersebut ke role
dalam tenant-nya. Ini mencegah satu Tenant Admin mengubah katalog bersama
untuk semua tenant.

Permission key adalah capability stabil yang dikelola JAVARA. Struktur key
mengikuti `<domain>:<resource>:<action>`; resource dapat memiliki segmen
bertingkat, seperti `tenant:members:roles:assign`. Rangkaian baseline tenant
yang ditentukan:

| Permission key | Kapabilitas baseline |
| :--- | :--- |
| `tenant:members:read` | Membaca anggota tenant. |
| `tenant:members:invite` | Mengundang anggota. |
| `tenant:members:manage` | Mengelola status anggota. |
| `tenant:members:roles:assign` | Memberi/mengganti role anggota. |
| `tenant:roles:read` | Membaca role tenant dan mapping permission. |
| `tenant:roles:create` | Membuat role tenant. |
| `tenant:roles:update` | Mengubah metadata role tenant. |
| `tenant:roles:disable` | Mengelola status custom role tenant. |
| `tenant:roles:permissions:manage` | Mengelola permission mapping role. |

Seluruh permission di atas adalah permission minimum `TENANT_ADMIN` pada setiap
tenant agar admin dapat mengelola anggota, undangan, role, dan mapping role
dalam tenant-nya. Ini bukan wildcard grant. Permission domain Child API, seperti
orders, tidak otomatis ditambahkan ke role.

Format permission key:

- Huruf kecil dan karakter yang diizinkan sesuai `[a-z0-9:_-]+`.
- Minimal tiga segmen non-kosong dipisahkan `:` untuk bentuk
  `<domain>:<resource>:<action>`; segmen resource tambahan diperbolehkan.
- Bentuk validasi struktural yang diusulkan:
  `^[a-z0-9_-]+(:[a-z0-9_-]+){2,}$`, maksimal 160 karakter sesuai schema.
- `*` tidak valid sebagai karakter literal. `tenant:*` hanya notasi kelompok
  dalam dokumen, bukan permission yang dapat diberikan.
- Tidak ada ekspansi wildcard: setiap permission key dicocokkan secara exact.
  Jangan mengubah kapitalisasi input secara diam-diam.

Permission nonaktif tidak boleh memberi akses atau dipasang pada mapping baru.
Baseline system permission tidak dapat dinonaktifkan melalui endpoint CRUD
umum; perubahan baseline dilakukan melalui perubahan versi yang diaudit.

## Role Tenant Admin dan proteksi lockout

Bootstrap Admin mendapat kewenangan platform. Pada `SINGLE`, bootstrap juga
membuat membership dan role `TENANT_ADMIN` pada tenant tunggal; pada `SHARED`,
bootstrap tidak membuat tenant. Role tenant tidak menggantikan platform
authority.

Role `TENANT_ADMIN` adalah system-managed dan memiliki kolom eksplisit
`system_managed BOOLEAN NOT NULL DEFAULT FALSE` di `javara_tenant_roles`.
Migration menandai role baseline `TENANT_ADMIN` sebagai `TRUE`; custom role
baru tetap `FALSE`. Endpoint umum tidak menerima atau mengubah flag tersebut.

- `TENANT_ADMIN` tidak boleh di-`DISABLED` atau di-`DELETED` melalui endpoint
  umum; percobaan ditolak dengan `409 Conflict`. `role_key`, nama, dan label
  role system tidak dapat di-rename.
- Semua role bertanda `system_managed=true` tidak dapat mengubah `role_key`,
  nama, atau label melalui endpoint umum.
- Tenant aktif wajib memiliki setidaknya satu membership aktif dengan role
  `TENANT_ADMIN`; mutasi yang menghapus assignment/admin terakhir ditolak dengan
  `409 Conflict`.
- Seluruh permission minimum pada tabel baseline wajib tetap ada pada role
  system `TENANT_ADMIN`; tidak seorang pun boleh menguranginya melalui endpoint
  umum, termasuk Platform Admin dalam mode dukungan.
- Permission domain tambahan boleh ditambahkan/dikurangi sesuai kebutuhan
  tenant, selama tidak mengubah minimum system baseline.
- Aturan yang sama berlaku untuk pergantian role actor sendiri, disable
  membership, dan penghapusan/disable role yang sedang dipakai.

## Baseline permission dan provisioning

Migration V6–V9 belum men-seed katalog permission maupun mapping. Gunakan pola
hybrid, idempotent, dan non-destructive:

- Flyway menambah permission catalog baseline yang belum ada, menandai role
  `TENANT_ADMIN` existing sebagai system-managed, dan menambah link baseline
  yang belum ada pada role tersebut untuk tenant existing.
- Provisioning/bootstrap memberi permission baseline yang sama kepada role
  `TENANT_ADMIN` pada setiap tenant baru.
- Pada operasi ulang/upgrading, pertahankan custom role, metadata custom,
  permission domain, dan mapping tambahan yang dibuat admin.
- Jangan menghapus atau mengganti custom permission mapping. Jangan memberi
  permission domain baru secara otomatis.
- Karena permission baseline adalah minimum wajib, backfill boleh memulihkan
  grant baseline yang hilang pada `TENANT_ADMIN`, tetapi tidak boleh mengubah
  grant tambahan.
- Jika key/role baseline bentrok dengan data existing atau melanggar invariant,
  migration/provisioning harus gagal jelas atau menyediakan laporan remediation;
  jangan diam-diam menimpa data.

Perubahan versi baseline tetap additive dan diaudit. Backfill tidak menghapus
atau mengganti grant tambahan; grant minimum yang hilang pada system
`TENANT_ADMIN` dipulihkan.

## Assignment, audit, dan cache

Gunakan endpoint `PUT` untuk mengganti seluruh permission set role atau role
set membership sekaligus. Operasi memvalidasi seluruh isi dan menerapkan
perubahan secara atomik.

- Set yang sama dengan state saat ini adalah no-op sukses (`200 OK` dengan state
  efektif); tidak membuat audit duplikat atau mengubah timestamp.
- Jika operasi sebelumnya meninggalkan invalidasi/outbox tertunda, retry harus
  menyelesaikan atau mengonfirmasi status tersebut sebelum mengembalikan sukses.
  Jangan mengirim event perubahan baru hanya karena request identik diulang.
- Jika ada perubahan, PostgreSQL mengonfirmasi commit data, audit, pencabutan
  sesi/token terkait, dan outbox dalam satu transaksi. Redis mengonfirmasi
  eviction cache authorization/session. Balas sukses hanya setelah PostgreSQL
  commit dan Redis ack; bila ack Redis gagal setelah retry terbatas, catat
  `PENDING`/`RETRY` di outbox dan lanjutkan retry background.
- Child API tidak memberi acknowledgement sinkron per instance. Gunakan
  authoritative re-check bila dapat membuktikan state terkini; jika tidak,
  fail-closed.
- Retry/backoff/TTL memiliki default aman dan konfigurasi modular yang dapat
  dioverride per deployment; TTL harus moderat dan bukan permanen.
- Permission `DISABLED`, assignment lintas tenant, dan pelanggaran invariant
  tidak diterapkan sebagian.
- Alternatif add/remove per item belum dipilih.

Setiap mutasi harus:

- Mencatat actor, tenant/platform scope, target, dan perubahan tanpa merekam
  secret atau payload sensitif.
- Menjaga audit dan perubahan data dalam transaksi sesuai kontrak activity event.
- Memastikan PostgreSQL commit dan Redis eviction ack sesuai kontrak; kegagalan
  ack tidak boleh menghasilkan response sukses, dan status retry harus
  tersimpan di outbox.
- Memastikan permintaan ulang dan kegagalan parsial tidak meninggalkan mapping
  yang berbeda dari response sukses.

Kesalahan tidak boleh mengungkap data cross-tenant. Untuk endpoint JAVARA biasa,
semua hasil di bawah dibungkus dengan `ApiResponse`; `error` memuat kode error
stabil dan HTTP status tetap menjadi status transport:

| Kondisi | Response yang diusulkan |
| :--- | :--- |
| Payload/key format tidak valid atau duplicate item dalam satu request | HTTP `400 Bad Request` dan `ApiResponse.failure(...)` dengan kode error stabil. |
| Tidak terautentikasi / tidak berwenang | HTTP `401 Unauthorized` / `403 Forbidden` dan envelope failure standar. |
| Target tidak ditemukan dalam tenant context | HTTP `404 Not Found` generik, tanpa membedakan tenant lain, dan envelope failure standar. |
| Permission nonaktif atau role dari tenant lain dicoba untuk di-assign; percobaan men-disable role system, menghapus minimum baseline, menghapus Tenant Admin terakhir, atau konflik state lain | HTTP `409 Conflict` dengan kode stabil seperti `ASSIGNMENT_CONFLICT`, `SYSTEM_ROLE_PROTECTED`, atau `TENANT_ADMIN_REQUIRED`, dibungkus envelope failure standar. Untuk assignment lintas tenant, gunakan error generik agar tidak mengungkap data tenant lain. |
| Request `PUT` mengulang state yang sudah sama | HTTP `200 OK` dengan `ApiResponse.success(...)` dan state efektif; no-op tanpa perubahan state atau efek audit/cache duplikat. |

Gunakan status/error yang sama secara konsisten pada seluruh operasi role dan
permission.

## Struktur package/class — kandidat

| Path / class | Tanggung jawab |
| :--- | :--- |
| `controller/core/authorization/PlatformPermissionController.java` | Pengelolaan katalog permission global. |
| `controller/core/authorization/TenantPermissionController.java` | Membaca permission yang dapat dipakai tenant aktif. |
| `controller/core/authorization/TenantRoleController.java` | Role tenant dan mapping role-permission. |
| `controller/core/authorization/MembershipRoleController.java` | Role assignment membership. |
| `request/core/authorization/CreatePermissionRequest.java`, `UpdatePermissionRequest.java` | DTO katalog global. |
| `request/core/authorization/CreateTenantRoleRequest.java`, `UpdateTenantRoleRequest.java` | DTO role tenant. |
| `request/core/authorization/ReplaceRolePermissionsRequest.java` | DTO permission set role. |
| `request/core/authorization/ReplaceMembershipRolesRequest.java` | DTO role set membership. |
| `service/core/authorization/PermissionCatalogService.java` | Aturan katalog dan validasi permission global. |
| `service/core/authorization/TenantRoleService.java` | Role tenant, scope, serta mapping permission transaksional. |
| `service/core/authorization/MembershipRoleService.java` | Assignment role dan pencegahan lockout. |
| `repository/core/authorization/*Repository.java` | Repository permission, role, mapping, membership-role, dan Platform Admin sudah tersedia. |

Nama/path adalah usulan; ikuti pola repository saat implementasi dan hindari
memindahkan class yang tidak terkait.

## Status keputusan dan tindak lanjut

| No. | Keputusan | Ketentuan / alternatif | Status |
| :---: | :--- | :--- | :--- |
| 1 | Akses platform ke mutasi tenant di SHARED | Entitlement terpisah per `platform_admin`+`target_tenant`; status admin saja tidak memberi akses; Bootstrap Admin mendelegasikan hak grant/revoke kepada admin platform lain; no self-grant dan semua grant/revoke diaudit. Entitlement berlaku sampai revoked; revoke langsung membatalkan sesi aktif. Aktivasi wajib re-auth, alasan/tiket, target eksplisit, maksimal 60 menit, dan audit. Di SINGLE, Bootstrap Admin menjadi Tenant Admin. | Delegasi, baseline entitlement, dan audit minimum **DECIDED**; detail schema/migration, retensi, akses baca, dan enrichment **CONFIGURABLE** sebelum implementasi. |
| 2 | Mutasi role `TENANT_ADMIN` | Tidak boleh rename (`role_key`, nama, label), disable, atau delete; tenant aktif mempertahankan minimal satu membership aktif dengan role ini; pelanggaran mendapat `409`. | **DECIDED**. |
| 3 | Permission minimum `TENANT_ADMIN` | Sembilan permission tenant pada tabel baseline wajib ada; tidak dapat dikurangi lewat endpoint umum. Permission domain tetap opt-in. | **DECIDED**. |
| 4 | Penanda role system-managed | `system_managed BOOLEAN NOT NULL DEFAULT FALSE`; migration menandai role baseline sebagai managed. | **DECIDED**. |
| 5 | Format/wildcard permission key | Lowercase, format domain/resource/action, karakter `[a-z0-9:_-]+`, `*` dilarang, exact match, maksimal 160 karakter. | **DECIDED**. |
| 6 | Idempotency/error PUT | State sama adalah `200` no-op tanpa efek duplikat; konflik/invariant konsisten memakai `409`. | **DECIDED**. |
| 7 | Seed/backfill baseline | Hybrid: Flyway seed/backfill catalog dan role existing; provisioning/bootstrap memberi baseline pada tenant baru. Additive dan tidak menyentuh custom grants/domain permissions. | **DECIDED**. |
| 8 | Audit dan cache invalidation | PostgreSQL mengonfirmasi dalam satu transaksi perubahan data, pencabutan sesi/token, audit, dan event outbox. Redis mengonfirmasi eviction cache authorization serta sesi/refresh token aktif. Child API tidak memberi ack sinkron per instance; Child API fail-closed atau re-check ke sumber otoritatif saat data/cache invalid atau belum konsisten. Retry terbatas, backoff bertahap, TTL moderat, dan sinyal cache stale diekspos sebagai konfigurasi modular. Jika Redis tidak ack, jangan balas sukses; tandai `PENDING`/`RETRY` di outbox dan lanjutkan retry background. | Perilaku aman dan modularisasi **DECIDED**; nilai default spesifik dan tuning per deployment **CONFIGURABLE**. |
| 9 | Urutan implementasi login dan management | Default: siapkan schema/seed dan guard authn/authz lebih dulu. Login/session dan domain management dapat dikerjakan sebagai modul independen, tetapi endpoint management tidak boleh dibuka sebelum guard aman dan teruji. | Urutan keamanan default **DECIDED**; pembagian kerja dan urutan modul setelah guard siap fleksibel. |
| 10 | Mode `SSO=false` | Perilaku CONNECTED: tenant context per request divalidasi terhadap data tenant pusat, independen dari `SINGLE`/`SHARED` lokal; central tenant ID menjadi nilai opaque di business DB lokal. STANDALONE tidak mewajibkan tenant/SSO pusat. Selama CONNECTED ditunda, installer hanya mendukung STANDALONE; setelah tersedia, CONNECTED menjadi default. | Perilaku dan pembatasan installer sementara **DECIDED**; implementasi CONNECTED **DEFERRED**; rincian ada di [`design-connected-mode.md`](./design-connected-mode.md). |
| 11 | Kontrak konfigurasi pusat `CONNECTED` | Gunakan konfigurasi terstruktur dan typed untuk issuer/JWKS serta koneksi PostgreSQL/Redis pusat; sediakan default dan override per deployment. Secret berasal dari konfigurasi deployment, bukan hard-code. | Pendekatan modular/terstruktur **DECIDED**; nama property, nilai default spesifik, dan secret source **CONFIGURABLE** sebelum implementasi. |
| 12 | Validasi tiket break-glass | Kontrak validator modular; pemeriksaan format/keberadaan dasar tidak dianggap verifikasi valid. Default produksi fail-closed jika validator yang memadai belum dikonfigurasi; format-only/pass-through harus opt-in dan diaudit. | Kontrak dan default aman **DECIDED**; provider, jenis referensi, dan policy **CONFIGURABLE/OPEN**. Break-glass tetap disabled tanpa validator sesuai policy. |
| 13 | Pengelola permission catalog global | Hanya Bootstrap Admin mengelola katalog permission global. Tenant Admin hanya membaca permission aktif dan mengelola mapping role tenant; Platform Admin lain perlu kewenangan eksplisit dan tidak mendapat hak katalog otomatis. | **DECIDED**. |
| 14 | Kontrak service/response | Service layer memakai `ServiceResult<T>`; controller memetakannya ke `ApiResponse<T>` untuk endpoint JAVARA biasa. Endpoint yang diwajibkan format protokol seperti OAuth2/OIDC/JWKS memakai format protokolnya. HTTP status dan `httpCode` harus sesuai. | Pola wrapper dan pengecualian protokol **DECIDED**; bentuk payload/pagination/error code ditutup per endpoint sebelum implementasi endpoint tersebut. |

Kontrak dan default ticketing dicatat di
[`design-ticketing.md`](./design-ticketing.md).

Pilihan default SSO (`true`), property `app.security.sso.enabled`, dan default
mode `CONNECTED` setelah dukungannya tersedia disepakati. Untuk sementara,
installer hanya mendukung STANDALONE saat SSO nonaktif. CONNECTED tetap menyiapkan
PostgreSQL/Redis lokal untuk business data/cache serta koneksi terpisah ke
PostgreSQL/Redis pusat untuk authorization. `STANDALONE` tidak memiliki
autentikasi aplikasi dan hanya menerima endpoint public yang dideklarasikan
eksplisit; route lain ditolak. CONNECTED tidak membuat tenant JAVARA duplikat
secara wajib; konteks per request di-resolve terhadap tenant pusat terlepas dari
mode `SINGLE`/`SHARED` lokal. ID pusat dapat disimpan sebagai nilai opaque pada
business DB lokal tanpa FK lintas database atau mirror wajib. Setiap tenant ID
pada request/token harus cocok dengan konteks tenant aktif pusat. Standalone
tidak membutuhkan tenant JAVARA; konteks lokal bersifat opsional sesuai
kebutuhan business service.
Tidak ada local JAVARA login/JWT pada STANDALONE kecuali kelak diputuskan sebagai
kapabilitas terpisah.

Kontrak JWT tidak memuat claim tenant; context diselesaikan lagi pada setiap
request. Jika request atau token yang diterima membawa tenant identity, nilai
tersebut tetap harus divalidasi terhadap tenant aktif dan authorized context
dari sumber pusat di CONNECTED. Tenant context CONNECTED tidak dibatasi oleh
pilihan `SINGLE`/`SHARED` lokal.

Keputusan baseline, proteksi `TENANT_ADMIN`, pengelola permission catalog,
route/method/aktor endpoint, semantik PUT, urutan keamanan default, dan
pendekatan modular sudah **DECIDED**. Field request/response, pagination, serta
detail kode error difinalkan bertahap dan ditutup per endpoint sebelum
implementasinya.
Nilai/property/provider yang bertanda
**OPEN/CONFIGURABLE** harus memiliki default aman, batas validasi, serta aturan
override yang terdokumentasi sebelum modul terkait dirilis; hal itu tidak
mengharuskan satu policy deployment universal. Rute login/JWKS dirinci sebagai
draft berstatus eksplisit di [`design-endpoint.md`](./design-endpoint.md).