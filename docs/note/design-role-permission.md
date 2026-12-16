# Desain Role dan Permission JAVARA

> **Status: Draft; aturan permission baseline dan perlindungan `TENANT_ADMIN`
> sudah ditentukan, detail operasional lain masih menunggu keputusan. Belum
> diimplementasikan.**
> Dokumen ini mendahului finalisasi endpoint login. Perubahan data model maupun
> kode harus menunggu review keputusan yang ditandai terbuka.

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
- Jika SSO nonaktif, installer meminta mode operasi `CONNECTED` atau
  `STANDALONE`; Child API tidak otomatis diasumsikan terhubung ke pusat.

## Mode capability SSO

Konfigurasi lokal yang diusulkan: `app.security.sso.enabled`, diisi oleh prompt
`Enable JAVARA SSO` pada `make install`, dengan default `true`. Jika dipilih
`false`, wizard meminta mode operasi dengan default `CONNECTED`:

| Pilihan | Kapabilitas lokal | Konfigurasi dan perilaku |
| :--- | :--- | :--- |
| `SSO=true` | Login/authentication endpoints dan endpoint management role/permission JAVARA tersedia, dengan guard autentikasi/otorisasi yang sesuai. Instance menjadi penerbit JWT dan menyediakan JWKS. | Business API/logic tetap boleh berjalan bersamaan pada instance yang sama. |
| `SSO=false`, `CONNECTED` (default) | Login dan CRUD management role/permission lokal tidak tersedia; instance tidak membuat Bootstrap Admin lokal atau menerbitkan JWT/JWKS sendiri. | Resource server memvalidasi JWT dari issuer/JWKS JAVARA yang dipercaya dan membaca authorization data melalui koneksi PostgreSQL dan Redis pusat. Installer meminta konfigurasi kedua koneksi tersebut. |
| `SSO=false`, `STANDALONE` | Login/management SSO lokal dan penerbitan token JAVARA tidak tersedia. Tidak ada integrasi autentikasi atau authorization terpusat maupun autentikasi user aplikasi. | Hanya endpoint yang dideklarasikan public secara eksplisit yang dapat digunakan; protected endpoints tidak didukung. Route yang tidak dinyatakan public ditolak. Tidak meminta URL JWKS atau koneksi IAM pusat. |

Dalam `CONNECTED`, endpoint protected harus fail-closed jika token atau
authorization data tidak dapat divalidasi; jangan fallback ke local issuer.
Dalam `STANDALONE`, tidak ada asumsi token JAVARA atau autentikasi user aplikasi.
Hanya route yang secara eksplisit dideklarasikan public dapat diakses; route
lainnya ditolak (deny-by-default). Proteksi jaringan/deployment dapat membatasi
akses infrastruktur, tetapi bukan pengganti authorization endpoint.

`SINGLE`/`SHARED` tetap merupakan pilihan tenancy yang terpisah dari toggle SSO.
Pada `CONNECTED`, tenant context divalidasi terhadap tenant yang aktif di
ekosistem pusat; tidak diwajibkan membuat tenant JAVARA duplikat di database
business lokal. Pada `STANDALONE`, tenant/SSO pusat tidak diwajibkan; konteks
tenant lokal hanya diperlukan jika aplikasi business membutuhkannya.
Default mode operasi setelah SSO=false adalah `CONNECTED`.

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

## Batas aktor dan scope — usulan

| Aktor | Scope normal | Kemampuan normal | Pembatasan |
| :--- | :--- | :--- | :--- |
| Bootstrap Admin / Platform Admin aktif | Platform-wide. | Mengelola permission catalog global dan operasi platform. | Tidak memperoleh akses mutasi tenant secara implisit hanya karena berstatus Platform Admin. |
| Tenant Admin | Tenant aktif saja; `X-Tenant-Key` wajib di `SHARED`, tenant tunggal implisit di `SINGLE`. | Mengelola custom role, mapping permission yang diizinkan, dan role assignment membership tenant-nya. | Tidak dapat membaca atau mengubah resource tenant lain. |
| Child API CONNECTED | Tidak mengelola katalog atau role. | Memvalidasi JWT, memetakan business operation ke permission key, lalu membaca authorization data melalui koneksi PostgreSQL/Redis pusat. | Koneksi pusat wajib; tanpa integrasi, gunakan STANDALONE. |
| Service STANDALONE | Tidak mengelola SSO/IAM JAVARA. | Menjalankan hanya route yang dinyatakan public secara eksplisit. | Tidak mendukung protected endpoint; route lain ditolak. |

Tenant key/header hanya memilih scope; tidak memberi otorisasi. Semua endpoint
tenant harus memastikan role, membership, account, dan tenant benar-benar berada
dalam scope yang sama. Jangan membocorkan keberadaan role/account tenant lain
melalui respons berbeda.

### Akses dukungan platform ke tenant

Jika Bootstrap Admin/Platform Admin perlu membantu tenant, gunakan break-glass
Just-in-Time (JIT), bukan bypass tersembunyi:

- Pilih tenant context secara eksplisit, baik di `SINGLE` maupun `SHARED`.
- Hanya Platform Admin/Bootstrap Admin aktif yang secara eksplisit diberi hak
  platform untuk aktivasi break-glass dapat memulainya. Status admin aktif saja
  tidak cukup; user tenant tidak dapat mengaktifkan atau memperluas akses ini.
- Aktifkan eksplisit per operasi/sesi dengan batas maksimum 60 menit; context
  berakhir otomatis saat waktunya habis dan perlu aktivasi baru untuk digunakan
  lagi.
- Request aktivasi wajib menyertakan `tenant_id` target, justifikasi singkat,
  dan nomor tiket/insiden yang valid sebelum akses diberikan.
- Catat aktivasi/context selection dan setiap mutasi: aktor, tenant, alasan atau
  ticket, waktu, request ID, target, serta perubahan before/after sebagai
  platform activity event. Audit context selection dan mutasi harus tersimpan
  secara transaksional bersama perubahan yang bersangkutan.
- Jika break-glass tidak aktif atau context tidak valid, tolak mutasi tenant.
- Break-glass tidak dapat melewati proteksi role sistem atau mengurangi
  permission minimum `TENANT_ADMIN`.

Aktivasi juga mewajibkan re-authentication. Cara memverifikasi tiket/insiden
ditunda sampai integrasi ticketing ditentukan. Toggle SSO instalasi sendiri
adalah pilihan capability instance; toggle lain per fitur tidak termasuk
kecuali ditetapkan kemudian.

Status: requirement break-glass di atas **DECIDED**; model data/konfigurasi
untuk memberikan hak platform terpisah kepada admin terpilih masih **OPEN**.
Verifikasi tiket melalui sistem ticketing eksternal atau aturan validasi
referensi lokal **DEFERRED** dan tidak boleh diasumsikan tersedia.

## Draft operasi endpoint

Path berikut adalah kandidat untuk direview. Endpoint hanya didaftarkan ketika
`app.security.sso.enabled=true`; semua operasi management memerlukan autentikasi
dan otorisasi. Endpoint tenant menggunakan konteks tenant terlindungi yang telah
disepakati.

| No. | Method dan path | Tujuan | Aktor/scope draft |
| :---: | :--- | :--- | :--- |
| 1 | `GET /api/v1/platform/permissions` | Membaca katalog permission global. | Bootstrap Admin / Platform Admin aktif. |
| 2 | `POST /api/v1/platform/permissions` | Membuat permission global. | Bootstrap Admin / Platform Admin aktif. |
| 3 | `PATCH /api/v1/platform/permissions/{permissionKey}` | Mengubah deskripsi atau menonaktifkan permission non-baseline; key tidak berubah. | Bootstrap Admin / Platform Admin aktif. |
| 4 | `GET /api/v1/tenant/permissions` | Membaca permission aktif yang dapat dipetakan pada tenant aktif. | Tenant Admin berotorisasi; scope tenant aktif. |
| 5 | `GET /api/v1/tenant/roles` | Mendaftar role tenant. | Tenant Admin berotorisasi; scope tenant aktif. |
| 6 | `POST /api/v1/tenant/roles` | Membuat custom role. | Tenant Admin berotorisasi; scope tenant aktif. |
| 7 | `GET /api/v1/tenant/roles/{roleId}` | Membaca role dan mapping permission. | Tenant Admin berotorisasi; role harus berada dalam tenant aktif. |
| 8 | `PATCH /api/v1/tenant/roles/{roleId}` | Mengubah metadata atau status custom role. | Jika `system_managed=true`, `role_key`, nama, dan label tidak dapat diubah; disable/delete mendapat `409 Conflict`. |
| 9 | `PUT /api/v1/tenant/roles/{roleId}/permissions` | Mengganti permission set role. | Atomik dan idempotent; permission minimum `TENANT_ADMIN` tidak dapat dikurangi. |
| 10 | `PUT /api/v1/tenant/memberships/{accountId}/roles` | Mengganti role set membership. | Tenant aktif harus mempertahankan setidaknya satu membership aktif ber-role `TENANT_ADMIN`; pelanggaran mendapat `409 Conflict`. |

Usulan tidak menyediakan hard-delete: permission memakai `DISABLED`, role memakai
`DELETED`; schema permission memakai FK `ON DELETE RESTRICT`. Path, actor,
status code, pagination, bentuk response, dan semantik penggantian set belum
final.

## Desain katalog dan permission key

Katalog permission bersifat global karena entity tidak memiliki `tenant_id`.
Usulan awal: hanya Bootstrap Admin yang membuat, mengubah deskripsi, atau
menonaktifkan permission global; Tenant Admin hanya membaca permission aktif
dan memetakan permission tersebut ke role dalam tenant-nya. Ini mencegah satu
Tenant Admin mengubah katalog bersama untuk semua tenant.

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

Draft merekomendasikan endpoint `PUT` untuk mengganti seluruh permission set
role atau role set membership sekaligus. Operasi memvalidasi seluruh isi dan
menerapkan perubahan secara atomik.

- Set yang sama dengan state saat ini adalah no-op sukses (`200 OK` dengan state
  efektif); tidak membuat audit duplikat atau mengubah timestamp.
- Jika operasi sebelumnya meninggalkan invalidasi/outbox tertunda, retry harus
  menyelesaikan atau mengonfirmasi status tersebut sebelum mengembalikan sukses.
  Jangan mengirim event perubahan baru hanya karena request identik diulang.
- Jika ada perubahan, simpan state dan audit sesuai transaksi, lalu kirim
  invalidasi melalui mekanisme yang dapat di-retry; response sukses hanya
  setelah kontrak konsistensi cache terpenuhi.
- Permission `DISABLED`, assignment lintas tenant, dan pelanggaran invariant
  tidak diterapkan sebagian.
- Alternatif add/remove per item belum dipilih.

Setiap mutasi harus:

- Mencatat actor, tenant/platform scope, target, dan perubahan tanpa merekam
  secret atau payload sensitif.
- Menjaga audit dan perubahan data dalam transaksi sesuai kontrak activity event.
- Menginvalidasi authorization cache secara sinkron sesuai kontrak fail-closed;
  mekanisme retry/ack perlu diselaraskan dengan implementasi Redis yang tersedia.
- Memastikan permintaan ulang dan kegagalan parsial tidak meninggalkan mapping
  yang berbeda dari response sukses.

Kesalahan tidak boleh mengungkap data cross-tenant. Draft status/error:

| Kondisi | Response yang diusulkan |
| :--- | :--- |
| Payload/key format tidak valid atau duplicate item dalam satu request | `400 Bad Request` dengan kode error stabil. |
| Tidak terautentikasi / tidak berwenang | `401 Unauthorized` / `403 Forbidden`. |
| Target tidak ditemukan dalam tenant context | `404 Not Found` generik, tanpa membedakan tenant lain. |
| Permission nonaktif atau role dari tenant lain dicoba untuk di-assign; percobaan men-disable role system, menghapus minimum baseline, menghapus Tenant Admin terakhir, atau konflik state lain | `409 Conflict` dengan kode error stabil seperti `ASSIGNMENT_CONFLICT`, `SYSTEM_ROLE_PROTECTED`, atau `TENANT_ADMIN_REQUIRED`. Untuk assignment lintas tenant, gunakan pesan generik agar tidak mengungkap data tenant lain. |
| Request `PUT` mengulang state yang sudah sama | `200 OK` dengan state efektif; sukses no-op tanpa perubahan state atau efek audit/cache duplikat. |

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
| 1 | Akses platform ke mutasi tenant | Hanya Platform Admin/Bootstrap Admin aktif yang secara eksplisit diberi hak platform break-glass dapat memakai JIT. Target tenant, batas 60 menit, re-auth, justifikasi, tiket valid, audit transaksional, dan larangan bypass baseline `TENANT_ADMIN` sudah ditentukan. | **DECIDED** untuk perilaku; **OPEN** untuk penyimpanan/pemberian hak platform; validasi tiket **DEFERRED**. |
| 2 | Mutasi role `TENANT_ADMIN` | Tidak boleh rename (`role_key`, nama, label), disable, atau delete; tenant aktif mempertahankan minimal satu membership aktif dengan role ini; pelanggaran mendapat `409`. | **DECIDED**. |
| 3 | Permission minimum `TENANT_ADMIN` | Sembilan permission tenant pada tabel baseline wajib ada; tidak dapat dikurangi lewat endpoint umum. Permission domain tetap opt-in. | **DECIDED**. |
| 4 | Penanda role system-managed | `system_managed BOOLEAN NOT NULL DEFAULT FALSE`; migration menandai role baseline sebagai managed. | **DECIDED**. |
| 5 | Format/wildcard permission key | Lowercase, format domain/resource/action, karakter `[a-z0-9:_-]+`, `*` dilarang, exact match, maksimal 160 karakter. | **DECIDED**. |
| 6 | Idempotency/error PUT | State sama adalah `200` no-op tanpa efek duplikat; konflik/invariant konsisten memakai `409`. | **DECIDED**. |
| 7 | Seed/backfill baseline | Hybrid: Flyway seed/backfill catalog dan role existing; provisioning/bootstrap memberi baseline pada tenant baru. Additive dan tidak menyentuh custom grants/domain permissions. | **DECIDED**. |
| 8 | Audit dan cache invalidation | Audit context selection dan mutasi bersifat transaksional. Perubahan otorisasi tidak boleh membiarkan grant stale setelah hasil sukses. Pilihan implementasi: invalidasi sinkron/ack atau transactional outbox dengan batas TTL/fail-closed. | Requirement **DECIDED**; protokol ack, retry, outbox, TTL dan perilaku response **OPEN** sebelum coding management API. |
| 9 | Urutan implementasi login dan management | Alternatif: (A) selesaikan login/session/JWT dan guard dahulu, lalu management API; atau (B) selesaikan schema, seed, service/domain role dahulu, kemudian autentikasi/guard, dan expose API sesudahnya. Management endpoint tidak boleh diaktifkan tanpa authn/authz. | **OPEN**; pilih tepat sebelum coding. |
| 10 | Mode `SSO=false` | `CONNECTED` default; tenant context per request divalidasi terhadap data tenant pusat, independen dari `SINGLE`/`SHARED` lokal. ID tenant pusat dipakai sebagai nilai opaque di business DB lokal tanpa FK lintas database atau mirror wajib. `STANDALONE` tidak mewajibkan tenant/SSO pusat; konteks lokal hanya bila aplikasi membutuhkannya. | **DECIDED**. |
| 11 | Kontrak konfigurasi pusat `CONNECTED` | Tetapkan property key, format/secret source, validasi dan nama untuk issuer/JWKS serta koneksi PostgreSQL/Redis pusat. | Kebutuhan koneksi **DECIDED**; kontrak property dan secret handling **OPEN**, tutup sebelum implementasi installer/runtime. |
| 12 | Validasi tiket break-glass | Nomor tiket/insiden wajib; pilihan antara verifikasi ke provider ticketing atau validasi format/referensi lokal. | **DEFERRED**; jangan mengasumsikan provider atau validasi online. |

Rincian ticketing yang masih deferred dicatat di
[`design-ticketing.md`](./design-ticketing.md).

Pilihan default SSO (`true`), property `app.security.sso.enabled`, dan default
mode `CONNECTED` saat SSO nonaktif disepakati. CONNECTED tetap menyiapkan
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

Keputusan baseline, proteksi `TENANT_ADMIN`, dan perilaku mode sudah **DECIDED**.
Butir **OPEN/DEFERRED** di atas tetap terlihat sebagai prasyarat yang harus
ditutup sebelum implementasi yang terkait. Rute login/JWKS dan urutan coding
dirinci sebagai draft berstatus eksplisit di [`design-endpoint.md`](./design-endpoint.md).