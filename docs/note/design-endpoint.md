# Desain Endpoint Step 7 — Login Lokal dan JWT

> **Status: DRAFT — belum disetujui untuk implementasi.** Nama route, DTO, class,
> dan perilaku yang belum diputuskan ditandai `OPEN` atau `DEFERRED` di bawah.
> Keputusan teknis yang tersisa ditutup tepat sebelum mulai coding; dokumen ini
> tidak dengan sendirinya mengizinkan implementasi.

Endpoint lokal pada dokumen ini hanya tersedia jika `app.security.sso.enabled=true`.
Dalam mode `false`, login dan JWKS lokal tidak tersedia. Instance kemudian
memilih `CONNECTED` (validasi issuer/JWKS remote dan koneksi PostgreSQL/Redis
pusat wajib) atau `STANDALONE` (tanpa integrasi SSO/IAM JAVARA; hanya route
public yang dideklarasikan eksplisit didukung, protected endpoints tidak
didukung).

Fondasi management role/permission dibahas terpisah di
[`design-role-permission.md`](./design-role-permission.md). Keputusan di dokumen itu
memuat perilaku baseline yang sudah diputuskan dan daftar `OPEN`/`DEFERRED`.
Endpoint management yang memerlukan autentikasi juga tidak boleh diaktifkan
sebelum tersedia mekanisme autentikasi dan otorisasi yang aman.

Status yang digunakan:

- **DECIDED**: requirement perilaku sudah disepakati.
- **OPEN**: pilihan kontrak/desain yang harus ditutup sebelum kode terkait
  dimulai.
- **DEFERRED**: sengaja berada di luar Step 7 atau menunggu prasyarat; tidak
  boleh diasumsikan telah tersedia.

## Kontrak endpoint login yang diusulkan

| No. | Method dan path | Tujuan dan akses | Request / response yang diusulkan | Error dan catatan | Status |
| :---: | :--- | :--- | :--- | :--- | :--- |
| 1 | `POST /api/v1/auth/login` | Public; autentikasi akun lokal JAVARA dan terbitkan access JWT untuk satu Child API. | Draft request: `email`, `password`, `audience`, serta `tenant_key` opsional. Draft response: `access_token`, `token_type`, `expires_in`. | `tenant_key` hanya locator untuk resolusi `TENANT_LOCAL`; bukan autentikasi atau konteks otorisasi. Kegagalan akun/password/status/scope generik; audience harus di allowlist; jangan log password/token; throttling per akun/IP. | **OPEN**: route dan DTO belum disetujui. |
| 2 | `GET /oauth2/jwks` | Public; menerbitkan public signing keys untuk Child API. | Draft JWKS hanya berisi public key, termasuk `kid`, `kty`, `use`, `alg`, `n`, dan `e` untuk RS256. | Private key tidak pernah dikirim. Pemakaian endpoint Spring Authorization Server atau implementasi lain belum diputuskan. | **OPEN**: route serta mekanisme publikasi key perlu dikonfirmasi. |

### Perilaku login yang menjadi dasar rancangan

- `GLOBAL` mencari akun berdasarkan email global. `TENANT_LOCAL` memerlukan
  `tenant_key` untuk membatasi pencarian ke tenant yang dituju. Di mode `SINGLE`,
  tenant tunggal bersifat implisit; di `SHARED`, tenant hint berasal dari request.
- `tenant_key` hanya membantu resolusi identitas. Tenant context, membership,
  role, dan permission tetap divalidasi ulang pada request terlindungi.
- Hanya akun `LOCAL`, `ACTIVE`, dan tidak dihapus yang dapat login. Email dicari
  case-insensitive; password diverifikasi persis seperti yang dikirim.
- Access JWT berisi `sub`, `sid`, `iss`, `aud`, `iat`, dan `exp`. `sub` adalah
  account ID; `sid` adalah ID sesi tersimpan. Tenant, membership, role, dan
  permission tidak dimasukkan sebagai pengganti otorisasi saat request.
- Refresh lifecycle, logout/revocation endpoint, External IdP, dan endpoint CRUD
  role/permission tidak termasuk Step 7.

## Struktur package/class login yang diusulkan

Usulan mempertahankan dua stub kosong yang sudah ada dan menambah class seperlunya
tanpa memindahkan package secara luas.

| Path / class | Tanggung jawab |
| :--- | :--- |
| `controller/core/LoginController.java` — `LoginController` | Menangani login HTTP dan bentuk response. |
| `request/core/LoginRequest.java` — `LoginRequest` | DTO email, password, audience, dan tenant key opsional. |
| `response/core/LoginResponse.java` — `LoginResponse` | DTO access token, token type, dan waktu berlaku dalam detik. |
| `service/core/LoginService.java` — `LoginService` | Orkestrasi resolusi akun, verifikasi/upgrade hash, sesi, dan penerbitan token. |
| `service/core/JwtTokenService.java` — `JwtTokenService` | Membuat JWT dengan claims dan audience tervalidasi. |
| `service/core/JwtSigningKeyService.java` — `JwtSigningKeyService` | Memuat/membuat key persisten dan mengelola key aktif serta overlap rotasi. |
| `config/core/JwtAuthorizationServerConfig.java` — `JwtAuthorizationServerConfig` | Mengonfigurasi issuer, `JWKSource`, dan endpoint JWKS Spring Authorization Server. |
| `repository/core/identity/UserAccountRepository.java` — `UserAccountRepository` | Query akun global atau tenant-local secara eksplisit, termasuk email case-insensitive. |
| `repository/core/authentication/AuthSessionRepository.java` — `AuthSessionRepository` | Menyimpan sesi login yang ID-nya menjadi claim `sid`. |

`LoginController`, `LoginService`, `AuthSessionEntity`, dan `UserAccountEntity`
sudah ada. Nama/path lainnya merupakan rancangan, bukan instruksi untuk membuat
class sebelum desain disetujui.

## Status keputusan login dan implementasi

| No. | Topik | Draft / batasan saat ini | Status |
| :---: | :--- | :--- | :--- |
| 1 | Path login dan JWKS | Kandidat `POST /api/v1/auth/login` dan `GET /oauth2/jwks`. | **OPEN**: finalisasi route, versioning, dan pemakaian endpoint JWKS framework/custom sebelum coding. |
| 2 | Request/response login | Kandidat `email`, `password`, `audience`, `tenant_key`; response OAuth-style atau `ApiResponse<LoginResponse>`. | **OPEN**: pilih bentuk kontrak dan error envelope. |
| 3 | Audience dan property issuer | Kandidat audience per request dengan allowlist; konfigurasi saat ini memiliki `jwt.audience` scalar. | **OPEN**: audience tunggal vs multi-audience, allowlist, issuer value, dan property key belum diselaraskan. |
| 4 | Konfigurasi remote `CONNECTED` | Mode membutuhkan trusted issuer/JWKS serta PostgreSQL/Redis pusat. | Requirement koneksi **DECIDED**; property key, format/secret source, expected issuer/audience, pool/TLS, dan startup validation **OPEN** sebelum coding installer/runtime. |
| 5 | Transport token | Konfigurasi saat ini mendukung `BEARER` dan `COOKIE`; draft awal memakai Bearer. | **OPEN**: pilih Bearer atau cookie; jika cookie dipertimbangkan, tetapkan CSRF, origin, dan cookie policy. Jangan menganggap salah satu sudah dipilih. |
| 6 | Persistensi dan rotasi signing key | Konfigurasi saat ini menunjuk satu pasangan private/public key; overlap rotasi memerlukan key ring. | **OPEN**: storage, key generation, `kid`, rotasi/overlap, backup, dan recovery contract. |
| 7 | Hash MD5 legacy | Hash MD5 lama hanya boleh diverifikasi; login sukses melakukan rehash ke algoritma kuat terpilih. MD5 tidak boleh membuat hash baru. | **DEFERRED** sampai format hash legacy dan salt/encoding diketahui; verifier tidak boleh menebak format. |
| 8 | Tenant claim pada JWT | Kontrak saat ini memakai `sub`, `sid`, `iss`, `aud`, `iat`, `exp`; tenant tidak menjadi claim. Tenant context di-resolve per request. | **DECIDED**: tidak menambahkan tenant claim. Identitas tenant yang dibawa request/token tetap harus cocok dengan tenant context aktif. |
| 9 | Resolusi identity scope | `GLOBAL` memakai email global; `TENANT_LOCAL` memakai `tenant_key` hanya untuk membatasi lookup. | **DECIDED** sebagai perilaku; kontrak error generik tetap harus diuji. |
| 10 | Urutan login dan management API | Alternatif (A) autentikasi/session/JWT dan guard dahulu, lalu management API; atau (B) persistence/seed/domain authorization dahulu, autentikasi/guard berikutnya, dan API baru diaktifkan setelah guard tersedia. | **OPEN**: pilih tepat sebelum coding. Management endpoint tidak boleh di-expose tanpa autentikasi dan otorisasi. |
| 11 | Spring Authorization Server sebagai implementasi JWKS | Dependency tersedia menurut rancangan sebelumnya; endpoint framework menjadi salah satu opsi. | **OPEN**: verifikasi kecocokan dependency, issuer config, key rotation, dan route aktual sebelum memilih. |
| 12 | External IdP dan refresh lifecycle | External IdP, refresh token, logout/revocation lifecycle penuh tidak termasuk cakupan Step 7. | **DEFERRED** ke milestone terpisah; jangan menambahkan endpoint atau perilaku refresh pada Step 7. |

### Urutan implementasi — belum diputuskan

Urutan implementasi tidak disimpulkan dari urutan tabel maupun stub class yang
sudah ada. Sebelum coding, pilih opsi A atau B pada keputusan No. 10 di atas.
Pada kedua opsi, invariant-nya sama: API management role/permission tidak boleh
tersedia sampai autentikasi, otorisasi, dan proteksi scope-nya aktif dan teruji.

