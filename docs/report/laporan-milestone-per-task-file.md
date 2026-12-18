# Laporan Milestone, Task, dan File

Laporan ini mengikuti bagian **Step Pekerjaan Milestone** pada
[`../note/design-phase3.md`](../note/design-phase3.md). Setiap baris di tabel
detail mewakili satu file; task yang melibatkan beberapa file diulang pada
setiap baris agar jejak file dan statusnya jelas.

## Ringkasan status milestone

| Milestone | Status | Ringkasan |
| :---: | :--- | :--- |
| 1 | Selesai | Struktur package, batas layer, namespace `core`, dan aturan lokasi test didokumentasikan. |
| Fondasi persistence | Selesai untuk entity/schema | Migration V1–V15 dan 15 JPA entity tersedia. Lihat laporan schema dan entity untuk rincian per tabel/entity. |
| 2 | Selesai | Packaged config, external module config, typed properties, validasi, dan focused tests tersedia. |
| 3 | Selesai | Pemeriksaan prerequisite dan alur penawaran instalasi JDK/Docker tersedia; pengujian OS dilakukan dengan mock, bukan instalasi manual. |
| 4 | Selesai | PostgreSQL/Redis lokal dan Compose setup diuji melalui script/Compose validation; container nyata belum diuji manual. |
| 5 | Parsial terhadap kontrak terbaru | Installer mengumpulkan konfigurasi, menyimpan default login rate limit, dan melindungi secret. Prompt/cabang SSO serta operation mode yang disyaratkan kontrak terbaru belum tersedia. |
| 6 | Parsial; perlu diselaraskan dengan desain terbaru | First-run bootstrap, hash Bootstrap Admin, tenant `SINGLE`, sanitizer, dan rerun tersedia. Cabang SSO/CONNECTED/STANDALONE serta seed permission dan system-managed role belum lengkap. |
| 6A | Parsial | Fondasi middleware utama tersedia dan dites. Baseline permission Step 6, kesiapan route aktif, dan propagasi konteks ke pekerjaan executor async masih menjadi batas/gap. |
| 7 | Belum dimulai | Login dan penerbitan JWT/JWKS masih placeholder; readiness gate 6A belum ditutup. |
| 8–14 | Belum dimulai | Beberapa tabel/entity/config tersedia sebagai fondasi, tetapi session lifecycle, tenant isolation bisnis, audit writer, admin APIs, OIDC, dan authorization cache belum diimplementasikan. |
| 15 | Parsial | Unit/integration/script tests tersedia untuk milestone awal; validasi lintas seluruh milestone dan CI gate wajib belum selesai. |
| 16 | Belum dimulai | Windows installer belum tersedia. |

Status di atas menilai implementasi terhadap acceptance gate terbaru, bukan
hanya keberadaan file. Schema, entity, konfigurasi, atau placeholder tidak
dengan sendirinya berarti use case terkait selesai.

## Milestone 1 — Struktur package per-layer

| Task | File | Pekerjaan pada file | Status |
| :--- | :--- | :--- | :--- |
| Menetapkan layer, namespace `core`, alur request/response, dan aturan test | `docs/note/design-phase3.md` | Mendokumentasikan package roots `request`, `middleware`, `controller`, `service`, `repository`, `entity`, dan `response`; menetapkan batas kode JAVARA/adopter dan lokasi unit/integration test. | Selesai; disetujui |

Step ini mendokumentasikan struktur dan tidak memindahkan file atau menambah
business feature. Persistence baseline yang mendahului langkah implementasi
dicatat terpisah di bawah ini.

## Fondasi persistence — Action Plan No. 1

Rincian bisnis per tabel/entity tersedia pada
[`pengerjaan-schema-migrasi-db.md`](./pengerjaan-schema-migrasi-db.md) dan
[`pengerjaan-entity.md`](./pengerjaan-entity.md). Berikut file persistence
baseline agar tiap file terpetakan.

### Migration V1–V15

| Task | File | Pekerjaan pada file | Status |
| :--- | :--- | :--- | :--- |
| Membuat schema instalasi | `src/main/resources/db/migration/V1__create_installation_settings.sql` | DDL untuk singleton installation settings. | Selesai (DDL) |
| Membuat schema tenant | `src/main/resources/db/migration/V2__create_tenants.sql` | DDL tenant dan identity model. | Selesai (DDL) |
| Membuat schema akun | `src/main/resources/db/migration/V3__create_user_accounts.sql` | DDL account dan constraint identity/credential. | Selesai (DDL) |
| Membuat schema membership | `src/main/resources/db/migration/V4__create_tenant_memberships.sql` | DDL account–tenant membership dan constraint scope. | Selesai (DDL) |
| Membuat schema platform administrator | `src/main/resources/db/migration/V5__create_platform_administrators.sql` | DDL platform administrator. | Selesai (DDL) |
| Membuat schema permission catalog | `src/main/resources/db/migration/V6__create_permissions.sql` | DDL permission catalog; baseline permission belum di-seed. | Selesai (DDL), seed tertunda |
| Membuat schema tenant role | `src/main/resources/db/migration/V7__create_tenant_roles.sql` | DDL tenant role; `system_managed` belum tersedia. | Selesai (DDL), gap desain |
| Membuat schema role-permission | `src/main/resources/db/migration/V8__create_tenant_role_permissions.sql` | DDL mapping role dengan permission. | Selesai (DDL), baseline mapping tertunda |
| Membuat schema role assignment | `src/main/resources/db/migration/V9__create_membership_role_assignments.sql` | DDL assignment role pada membership. | Selesai (DDL) |
| Membuat schema invitation | `src/main/resources/db/migration/V10__create_tenant_invitations.sql` | DDL invitation tenant. | Selesai (DDL) |
| Membuat schema external identity | `src/main/resources/db/migration/V11__create_external_identities.sql` | DDL mapping external issuer/subject. | Selesai (DDL) |
| Membuat schema auth session | `src/main/resources/db/migration/V12__create_auth_sessions.sql` | DDL penyimpanan sesi autentikasi. | Selesai (DDL); lifecycle tertunda |
| Membuat schema refresh credential | `src/main/resources/db/migration/V13__create_refresh_credentials.sql` | DDL hash refresh credential dan expiry/revocation. | Selesai (DDL); lifecycle tertunda |
| Membuat schema platform activity | `src/main/resources/db/migration/V14__create_platform_activity_events.sql` | DDL event aktivitas platform. | Selesai (DDL); writer tertunda |
| Membuat schema tenant activity | `src/main/resources/db/migration/V15__create_tenant_activity_events.sql` | DDL event aktivitas tenant. | Selesai (DDL); writer tertunda |

### JPA entity

| Task | File | Pekerjaan pada file | Status |
| :--- | :--- | :--- | :--- |
| Memetakan installation settings | `src/main/java/com/elsyah/tech/javara/core/entity/installation/InstallationSettingEntity.java` | Mapping pengaturan instalasi singleton. | Selesai |
| Memetakan tenant | `src/main/java/com/elsyah/tech/javara/core/entity/tenancy/TenantEntity.java` | Mapping tenant, key, identity model, status, dan timezone. | Selesai |
| Memetakan user account | `src/main/java/com/elsyah/tech/javara/core/entity/identity/UserAccountEntity.java` | Mapping account global/tenant-local, credential, source, status, dan soft-delete. | Selesai |
| Memetakan membership | `src/main/java/com/elsyah/tech/javara/core/entity/tenancy/TenantMembershipEntity.java` | Mapping account–tenant membership. | Selesai |
| Memetakan platform administrator | `src/main/java/com/elsyah/tech/javara/core/entity/authorization/PlatformAdministratorEntity.java` | Mapping grant/status administrator platform. | Selesai |
| Memetakan permission | `src/main/java/com/elsyah/tech/javara/core/entity/authorization/PermissionEntity.java` | Mapping permission catalog. | Selesai; baseline catalog belum di-seed |
| Memetakan tenant role | `src/main/java/com/elsyah/tech/javara/core/entity/authorization/TenantRoleEntity.java` | Mapping tenant-owned role. | Parsial terhadap desain; `systemManaged` belum ada |
| Memetakan role-permission | `src/main/java/com/elsyah/tech/javara/core/entity/authorization/TenantRolePermissionEntity.java` | Mapping relasi role dan permission. | Selesai; baseline belum di-seed |
| Memetakan membership role assignment | `src/main/java/com/elsyah/tech/javara/core/entity/authorization/MembershipRoleAssignmentEntity.java` | Mapping role pada membership tenant. | Selesai |
| Memetakan invitation | `src/main/java/com/elsyah/tech/javara/core/entity/tenancy/TenantInvitationEntity.java` | Mapping token hash, role, expiry, accepted, dan revoked state. | Selesai; invitation lifecycle tertunda |
| Memetakan external identity | `src/main/java/com/elsyah/tech/javara/core/entity/identity/ExternalIdentityEntity.java` | Mapping issuer/subject ke account. | Selesai; OIDC linking tertunda |
| Memetakan auth session | `src/main/java/com/elsyah/tech/javara/core/entity/authentication/AuthSessionEntity.java` | Mapping sesi, activity, expiry, dan revocation. | Selesai; lifecycle tertunda |
| Memetakan refresh credential | `src/main/java/com/elsyah/tech/javara/core/entity/authentication/RefreshCredentialEntity.java` | Mapping refresh token sebagai hash dengan expiry/revocation. | Selesai; lifecycle tertunda |
| Memetakan platform activity event | `src/main/java/com/elsyah/tech/javara/core/entity/audit/PlatformActivityEventEntity.java` | Mapping event aktivitas platform. | Selesai; writer/retensi tertunda |
| Memetakan tenant activity event | `src/main/java/com/elsyah/tech/javara/core/entity/audit/TenantActivityEventEntity.java` | Mapping event aktivitas tenant. | Selesai; writer/retensi tertunda |

### Spring Data repository baseline

| Task | File | Pekerjaan pada file | Status |
| :--- | :--- | :--- | :--- |
| Repository installation settings | `src/main/java/com/elsyah/tech/javara/core/repository/installation/InstallationSettingRepository.java` | Akses data installation settings. | Selesai sebagai interface |
| Repository tenant | `src/main/java/com/elsyah/tech/javara/core/repository/tenancy/TenantRepository.java` | Akses/query tenant; method khusus tenant context ditambahkan untuk middleware. | Selesai sebagai interface; query scope tertentu tersedia |
| Repository tenant membership | `src/main/java/com/elsyah/tech/javara/core/repository/tenancy/TenantMembershipRepository.java` | Akses/query membership; pemeriksaan aktif tenant/account tersedia untuk middleware. | Selesai; query terkait security tersedia |
| Repository account | `src/main/java/com/elsyah/tech/javara/core/repository/identity/UserAccountRepository.java` | Akses account; query khusus identity/login bukan berarti login use case selesai. | Selesai sebagai interface; autentikasi lokal tertunda |
| Repository platform administrator | `src/main/java/com/elsyah/tech/javara/core/repository/authorization/PlatformAdministratorRepository.java` | Akses data platform administrator. | Selesai sebagai interface |
| Repository permission | `src/main/java/com/elsyah/tech/javara/core/repository/authorization/PermissionRepository.java` | Akses permission catalog. | Selesai sebagai interface; seed tertunda |
| Repository tenant role | `src/main/java/com/elsyah/tech/javara/core/repository/authorization/TenantRoleRepository.java` | Akses role dan query aktif/same-tenant untuk authorization. | Selesai; baseline role masih tertunda |
| Repository role-permission | `src/main/java/com/elsyah/tech/javara/core/repository/authorization/TenantRolePermissionRepository.java` | Akses mapping role-permission. | Selesai sebagai interface |
| Repository membership role assignment | `src/main/java/com/elsyah/tech/javara/core/repository/authorization/MembershipRoleAssignmentRepository.java` | Akses assignment; grant aktif/same-tenant diperiksa middleware. | Selesai; query authorization tersedia |
| Repository invitation | `src/main/java/com/elsyah/tech/javara/core/repository/tenancy/TenantInvitationRepository.java` | Akses data invitation tenant. | Selesai sebagai interface; lifecycle tertunda |
| Repository external identity | `src/main/java/com/elsyah/tech/javara/core/repository/identity/ExternalIdentityRepository.java` | Akses mapping identity eksternal. | Selesai sebagai interface; OIDC tertunda |
| Repository auth session | `src/main/java/com/elsyah/tech/javara/core/repository/authentication/AuthSessionRepository.java` | Akses sesi untuk validasi JWT/session lokal. | Selesai; lifecycle sesi penuh tertunda |
| Repository refresh credential | `src/main/java/com/elsyah/tech/javara/core/repository/authentication/RefreshCredentialRepository.java` | Akses refresh credential. | Selesai sebagai interface; rotasi/reuse handling tertunda |
| Repository platform activity | `src/main/java/com/elsyah/tech/javara/core/repository/audit/PlatformActivityEventRepository.java` | Akses platform activity events. | Selesai sebagai interface; writer tertunda |
| Repository tenant activity | `src/main/java/com/elsyah/tech/javara/core/repository/audit/TenantActivityEventRepository.java` | Akses tenant activity events. | Selesai sebagai interface; writer tertunda |

## Milestone 2 — Fondasi konfigurasi modular

| Task | File | Pekerjaan pada file | Status |
| :--- | :--- | :--- | :--- |
| Memuat packaged defaults dan external modules | `src/main/resources/application.yml` | Menjadi entry point konfigurasi dan mengimpor module defaults. | Selesai |
| Mengatur default tenancy | `src/main/resources/modules/tenancy.yml` | Default typed properties tenancy. | Selesai |
| Mengatur default server | `src/main/resources/modules/server.yml` | Default properti server. | Selesai |
| Mengatur default MFA | `src/main/resources/modules/mfa.yml` | Struktur default konfigurasi MFA. | Selesai sebagai konfigurasi; alur MFA tertunda |
| Mengatur default database | `src/main/resources/modules/database.yml` | Default database dan pool. | Selesai |
| Mengatur default Redis | `src/main/resources/modules/redis.yml` | Default koneksi/cache Redis. | Selesai |
| Mengatur default JWT | `src/main/resources/modules/jwt.yml` | Struktur default JWT. | Selesai sebagai konfigurasi; issuance tertunda |
| Mengatur default security | `src/main/resources/modules/security.yml` | Default security properties dan policy limiter. | Selesai untuk konfigurasi dasar |
| Mengatur default SMTP | `src/main/resources/modules/smtp.yml` | Konfigurasi SMTP wajib. | Selesai untuk binding/validasi |
| Mengatur default IdP | `src/main/resources/modules/idp.yml` | Struktur konfigurasi IdP. | Selesai sebagai konfigurasi; OIDC tertunda |
| Binding dan validasi typed properties | `src/main/java/com/elsyah/tech/javara/core/config/JavaraProperties.java` | Binding konfigurasi dan validasi nilai wajib/format, termasuk SMTP dan password hash algorithm. | Selesai untuk kontrak yang tersedia |
| Binding konfigurasi database | `src/main/java/com/elsyah/tech/javara/core/config/DatabaseProperties.java` | Typed database/pool properties. | Selesai |
| Binding konfigurasi Redis | `src/main/java/com/elsyah/tech/javara/core/config/RedisConnectionProperties.java` | Typed koneksi Redis. | Selesai |
| Memuat external module overrides | `src/main/java/com/elsyah/tech/javara/core/config/ExternalModuleConfigEnvironmentPostProcessor.java` | Mendaftarkan external module YAML sebagai override runtime sesuai urutan yang ditentukan. | Selesai |
| Memvalidasi property bean | `src/test/java/com/elsyah/tech/javara/core/config/JavaraPropertiesValidationTest.java` | Unit tests untuk validasi konfigurasi. | Selesai; 9 validator unit tests pada checkpoint desain |
| Memvalidasi konfigurasi dan precedence | `src/test/java/com/elsyah/tech/javara/core/integration/JavaraConfigurationPropertiesIntegrationTests.java` | Integration tests default, external override, environment, dan konfigurasi invalid. | Selesai; 10 integration tests pada checkpoint desain |
| Memastikan application context | `src/test/java/com/elsyah/tech/javara/core/JavaraApplicationTests.java` | Memastikan konfigurasi aplikasi dapat memuat context pada test setup. | Selesai; 1 application-context test pada checkpoint desain |

## Milestone 3 — Installer OS dan prerequisite

| Task | File | Pekerjaan pada file | Status |
| :--- | :--- | :--- | :--- |
| Mengorkestrasi instalasi awal | `Makefile` | Menyediakan target `install` yang memanggil installer dan helper Java. | Selesai untuk target CLI |
| Mendeteksi prerequisite dan menyiapkan alur install | `scripts/install.sh` | Memeriksa JDK/Docker/Compose, meminta persetujuan, menangani daemon, dan menyiapkan staged config. | Selesai secara script; instalasi host nyata belum divalidasi |
| Menentukan OS/package manager | `scripts/os-prerequisites.sh` | Deteksi platform dan instalasi dependency pada OS yang didukung. | Selesai untuk matriks yang tersedia; OS lain ditolak/ditunda |
| Menginstal JDK | `scripts/java-install.sh` | Menyediakan jalur instalasi JDK 25 sesuai OS yang didukung. | Selesai secara script; uji manual OS belum dilakukan |
| Menguji installer/prerequisite | `scripts/test-setup-scripts.sh` | Mock test untuk OS, pilihan pengguna, APT/Brew, permission, dan kegagalan instalasi. | Selesai; mock tests lulus sesuai catatan milestone |

## Milestone 4 — PostgreSQL dan Redis lokal

| Task | File | Pekerjaan pada file | Status |
| :--- | :--- | :--- | :--- |
| Mendefinisikan layanan lokal | `compose.yaml` | PostgreSQL 16 dan Redis 7, bind loopback, healthcheck, volume PostgreSQL; Redis ephemeral. | Selesai; validasi Compose lulus, container manual belum dijalankan |
| Mengelola pembuatan konfigurasi DB | `scripts/database-setup.sh` | Menyiapkan nilai koneksi database lokal untuk konfigurasi instalasi. | Selesai untuk setup lokal |
| Mengorkestrasi Docker Compose | `scripts/docker-compose.sh` | Wrapper Docker Compose dengan penanganan akses daemon. | Selesai untuk operasi dasar |
| Menjalankan layanan lokal saat instalasi | `scripts/install.sh` | Menulis `.env` dengan secret lokal dan menjalankan layanan yang dibutuhkan. | Selesai secara script |
| Mengetes alur setup/Compose | `scripts/test-setup-scripts.sh` | Memeriksa bind loopback, secret/permission, healthcheck, rerun aman, dan tidak menghapus volume. | Selesai; mock tests/Compose config check lulus |
| Menyediakan target operasional | `Makefile` | Target `db-up`, `db-down`, `db-reset`, `psql`, dan `redis-cli`. | Selesai untuk helper; bukan bukti backup/restore produksi |

## Milestone 5 — Wizard `make install`

| Task | File | Pekerjaan pada file | Status |
| :--- | :--- | :--- | :--- |
| Mengumpulkan konfigurasi instalasi | `scripts/install.sh` | Prompt konfigurasi awal, validasi, staged write, password hashing selection, SMTP, secret, serta konfigurasi policy login. | Parsial: installer belum menyimpan `app.security.sso.enabled` dan belum mengimplementasikan cabang SSO/operation-mode dari kontrak terbaru |
| Menjalankan wizard setup ulang | `scripts/setup.sh` | Mengubah konfigurasi instalasi yang sudah ada, termasuk tenancy dan opsi runtime yang disediakan script. | Parsial terhadap kontrak terbaru; SSO/operation-mode contract belum ada |
| Mengelola endpoint rate-limit tambahan | `scripts/security-setup.sh` | Default awal login 10 request per 1 menit dan registrasi endpoint pre-auth tambahan. | Selesai untuk endpoint registry awal |
| Membantu baca/tulis config | `scripts/configuration-support.sh` | Helper pembacaan, validasi, quoting, dan penulisan config. | Selesai untuk setup scripts |
| Menyimpan config rate limiter default | `src/main/resources/modules/security.yml` | Packaged defaults security/rate-limiting. | Selesai untuk properti yang tersedia |
| Menguji prompt, secret, dan penulisan config | `scripts/test-setup-scripts.sh` | Mock regresi installer termasuk login policy default, secret HMAC, SMTP, algoritma hash, invalid input, dan kegagalan write. | Selesai untuk perilaku yang dites; tidak mencakup cabang SSO yang belum ada |
| Memvalidasi property runtime | `src/main/java/com/elsyah/tech/javara/core/config/JavaraProperties.java` | Typed validation bagi nilai konfigurasi hasil wizard. | Selesai untuk property yang tersedia |

## Milestone 6 — Startup validation dan first-run bootstrap

| Task | File | Pekerjaan pada file | Status |
| :--- | :--- | :--- | :--- |
| Mengorkestrasi bootstrap saat startup | `src/main/java/com/elsyah/tech/javara/core/bootstrap/InstallationBootstrapRunner.java` | Menjalankan bootstrap instalasi setelah aplikasi mulai. | Selesai untuk bootstrap mode yang tersedia |
| Membuat data first-run | `src/main/java/com/elsyah/tech/javara/core/service/InstallationBootstrapService.java` | Membuat installation settings/Bootstrap Admin secara transaksional, hash password, dan membuat tenant/membership/role pada mode SINGLE. Rerun mempertahankan instalasi yang sudah ada. | Parsial terhadap kontrak terbaru; cabang operasi SSO/CONNECTED/STANDALONE, seed permission, dan system-managed role belum lengkap |
| Membersihkan credential plaintext bootstrap | `src/main/java/com/elsyah/tech/javara/core/bootstrap/BootstrapAdminConfigSanitizer.java` | Menghapus password Bootstrap Admin dari config setelah bootstrap berhasil dengan penulisan atomik dan permission terbatas. | Selesai untuk sanitizer |
| Menguji first-run dan rerun | `src/test/java/com/elsyah/tech/javara/core/integration/InstallationBootstrapIntegrationTests.java` | Menguji instalasi awal dan perilaku rerun/bootstrap yang ada. | Selesai untuk mode yang diuji; belum mencakup seluruh cabang terbaru |
| Menguji sanitizer | `src/test/java/com/elsyah/tech/javara/core/bootstrap/BootstrapAdminConfigSanitizerTest.java` | Menguji penghapusan password, preservasi config lain, serta kondisi file yang tidak aman. | Selesai |
| Menyediakan kontrak ServiceResult | `src/main/java/com/elsyah/tech/javara/service/ServiceResult.java` | Validasi status service dan hasil operasi. | Selesai |
| Menguji kontrak ServiceResult | `src/test/java/com/elsyah/tech/javara/core/service/ServiceResultUnitTests.java` | Unit tests untuk status valid dan invalid. | Selesai |

**Gap gate Milestone 6:** permission catalog/grants `TENANT_ADMIN` belum di-seed
atau di-backfill; role belum memiliki penanda `system_managed`; mode CONNECTED
belum ada; perilaku `SSO=false` belum bercabang menjadi STANDALONE/CONNECTED.
Karena itu, bootstrap yang tersedia tidak memenuhi seluruh acceptance gate
terbaru.

## Milestone 6A — Middleware security readiness

Detail fungsi, batas cakupan, dan hasil tes juga tersedia di
[`pengerjaan-middleware.md`](./pengerjaan-middleware.md).

| Task | File | Pekerjaan pada file | Status |
| :--- | :--- | :--- | :--- |
| Mempertahankan Request ID lintas dispatch | `src/main/java/com/elsyah/tech/javara/core/filter/RequestIdFilter.java` | `OncePerRequestFilter`, header Request ID, MDC, dan dispatch REQUEST/ASYNC/ERROR. | Selesai untuk perilaku filter yang diuji |
| Mempertahankan tenant context | `src/main/java/com/elsyah/tech/javara/core/filter/TenantContext.java` | Holder konteks tenant/request. | Selesai untuk pemakaian request |
| Memvalidasi tenant request | `src/main/java/com/elsyah/tech/javara/core/filter/TenantContextFilter.java` | Validasi tenant context, tenancy mode, dan membership pada request terlindungi. | Selesai untuk local SINGLE/SHARED; CONNECTED belum didukung |
| Mengonfigurasi tenant context | `src/main/java/com/elsyah/tech/javara/core/config/TenantContextProperties.java` | Typed configuration untuk tenant filter. | Selesai untuk properti yang tersedia |
| Mengonfigurasi security chain | `src/main/java/com/elsyah/tech/javara/core/config/SecurityFilterConfiguration.java` | Default-deny, public/authenticated routes, JWT resource-server, error response, CORS dan security headers. | Selesai sebagai fondasi; login/JWKS belum dibuka |
| Memvalidasi daftar route | `src/main/java/com/elsyah/tech/javara/core/config/SecurityRouteProperties.java` | Validasi route public/authenticated dan permission policy exact-match. | Selesai; konfigurasi permission route runtime masih kosong |
| Mengonfigurasi pre-auth rate limit | `src/main/java/com/elsyah/tech/javara/core/config/RateLimitProperties.java` | Binding dan validasi policy endpoint, bucket, dan limit. | Selesai untuk konfigurasi limiter |
| Membatasi request pre-auth | `src/main/java/com/elsyah/tech/javara/core/filter/RateLimitFilter.java` | Policy method/path, IP dan identity bucket, trusted proxy, normalisasi identity, dan fail-closed Redis. | Selesai untuk endpoint yang dikonfigurasi |
| Mendefinisikan counter limiter | `src/main/java/com/elsyah/tech/javara/core/service/security/RateLimitCounter.java` | Kontrak counter rate limit. | Selesai |
| Menyediakan counter Redis atomik | `src/main/java/com/elsyah/tech/javara/core/service/security/RedisRateLimitCounter.java` | Counter fixed-window Redis atomik. | Selesai untuk rate limiter; bukan authorization cache |
| Membuat decoder sesi/JWT | `src/main/java/com/elsyah/tech/javara/core/service/security/SessionJwtDecoderFactory.java` | Validasi JWT RS256/issuer/audience/kid/expiry dan status session/account. | Selesai untuk validasi token/session lokal |
| Memeriksa permission tenant | `src/main/java/com/elsyah/tech/javara/core/service/security/TenantPermissionAuthorizationManager.java` | Pemeriksaan grant aktif dan resource role/membership dalam tenant yang sama. | Selesai sebagai guard; baseline permission dan route aktif tertunda |
| Mengonfigurasi JWT resource server | `src/main/resources/modules/jwt.yml` | Default JWT resource-server yang dibutuhkan middleware. | Selesai untuk config; issuer/token signing belum aktif |
| Mengonfigurasi tenancy filter | `src/main/resources/modules/tenancy.yml` | Default tenancy properties. | Selesai untuk config |
| Mengonfigurasi security routes/rate limit | `src/main/resources/modules/security.yml` | Default security properties. | Selesai untuk policy yang tersedia |
| Menguji Request ID | `src/test/java/com/elsyah/tech/javara/core/filter/RequestIdFilterTests.java` | Unit tests validasi ID, MDC, dan dispatch. | Selesai |
| Menguji tenant context | `src/test/java/com/elsyah/tech/javara/core/filter/TenantContextFilterTests.java` | Unit tests mode tenant, header, status tenant, dan membership. | Selesai |
| Menguji rate limiter | `src/test/java/com/elsyah/tech/javara/core/filter/RateLimitFilterTests.java` | Unit tests bucket, normalization, trusted proxy, dan error path. | Selesai |
| Menguji security chain | `src/test/java/com/elsyah/tech/javara/core/config/SecurityFilterConfigurationTests.java` | HTTP/security route dan response tests. | Selesai untuk kasus yang ada |
| Menguji route properties | `src/test/java/com/elsyah/tech/javara/core/config/SecurityRoutePropertiesTests.java` | Unit tests validasi policy/path/method. | Selesai |
| Menguji decoder JWT/session | `src/test/java/com/elsyah/tech/javara/core/service/security/SessionJwtDecoderFactoryTests.java` | Unit tests validasi token dan sesi. | Selesai |
| Menguji permission authorization | `src/test/java/com/elsyah/tech/javara/core/service/security/TenantPermissionAuthorizationManagerTests.java` | Unit tests grant/resource allow-deny. | Selesai |
| Menguji query repository authorization | `src/test/java/com/elsyah/tech/javara/core/integration/UserAccountRepositoryIntegrationTests.java` | Integration checks untuk query authorization/tenant yang tercakup. | Selesai untuk query yang diuji |
| Menguji integrasi aplikasi dan Redis counter | `src/test/java/com/elsyah/tech/javara/core/JavaraApplicationTests.java` | Application/integration tests termasuk Redis rate counter pada test setup. | Selesai untuk kasus yang ada |
| Mendaftarkan default dan endpoint limiter | `scripts/install.sh` | Menulis default login policy 10 request/1m dan secret HMAC pada instalasi awal. | Selesai untuk instalasi script saat ini |
| Mengelola policy endpoint limiter | `scripts/security-setup.sh` | Memungkinkan developer menambah/mengubah endpoint policy rate limiter. | Selesai untuk setup script saat ini |
| Menguji setup policy limiter | `scripts/test-setup-scripts.sh` | Regresi installer/security-setup termasuk default login dan endpoint tambahan. | Selesai; script tests lulus pada checkpoint terakhir |

**Batas readiness 6A:** permission guard tersedia tetapi policy route aktif masih
kosong sampai permission baseline tersedia. Scope resource bisnis selain role
dan membership memerlukan tenant-aware repository/service tersendiri. Filter
menangani dispatch request; propagasi `SecurityContext`/MDC ke executor atau
background task belum disediakan. CONNECTED juga belum menjadi runtime mode.

## Milestone 7 — Login lokal dan penerbitan JWT

File di bawah adalah kerangka/placeholder. Tidak satu pun dianggap sebagai
endpoint login, autentikasi lokal, token issuer, atau JWKS yang berfungsi.

| Task | File | Pekerjaan pada file | Status |
| :--- | :--- | :--- | :--- |
| Batas HTTP login | `src/main/java/com/elsyah/tech/javara/core/controller/login/UserLoginController.java` | Placeholder controller; endpoint login belum diimplementasikan/dibuka. | Kerangka |
| DTO request login | `src/main/java/com/elsyah/tech/javara/core/request/login/UserLoginRequest.java` | Bentuk request dasar; validasi dan alur autentikasi belum selesai. | Kerangka |
| DTO response login | `src/main/java/com/elsyah/tech/javara/core/response/login/UserLoginResponse.java` | Bentuk response dasar; token belum diterbitkan. | Kerangka |
| Orkestrasi login | `src/main/java/com/elsyah/tech/javara/core/service/login/UserLoginService.java` | Placeholder; identity resolution/password verification/session creation belum ada. | Kerangka |
| Service akun | `src/main/java/com/elsyah/tech/javara/core/service/identity/UserAccountService.java` | Placeholder; lifecycle/management akun belum selesai. | Kerangka |
| Penerbitan access token | `src/main/java/com/elsyah/tech/javara/core/service/jwt/JwtTokenService.java` | Placeholder; claim, audience validation, dan signing belum diimplementasikan. | Kerangka |
| Signing key persistence/rotation | `src/main/java/com/elsyah/tech/javara/core/service/jwt/JwtSigningKeyService.java` | Placeholder; key generation, persistence, dan overlap rotation belum ada. | Kerangka |
| Konfigurasi issuer/JWKS | `src/main/java/com/elsyah/tech/javara/core/config/JwtAuthorizationServerConfig.java` | Placeholder; JWKSource dan endpoint JWKS belum dikonfigurasi. | Kerangka |
| Query account untuk identity resolution | `src/main/java/com/elsyah/tech/javara/core/repository/identity/UserAccountRepository.java` | Repository tersedia; tidak berarti resolusi login `GLOBAL`/`TENANT_LOCAL` selesai. | Fondasi tersedia; task login belum selesai |
| Repository sesi untuk claim `sid` | `src/main/java/com/elsyah/tech/javara/core/repository/session/AuthSessionRepository.java` | Kerangka repository pada package session. | Belum menjadi session lifecycle/login |

## Milestone 8–16 — Task belum dimulai atau belum memenuhi gate

Untuk setiap task berikut, migration/entity/repository yang sudah ada dicatat
sebagai data model/fondasi saja. Setiap file yang sudah ada dicantumkan
tersendiri; baris **Belum ada file implementasi** menandai gap fitur.

| No. | Milestone / Task | File | Description | Status | Remarks |
| :---: | :--- | :--- | :--- | :--- | :--- |
| 1 | 8 — Session lifecycle | `src/main/java/com/elsyah/tech/javara/core/entity/authentication/AuthSessionEntity.java` | Model sesi autentikasi dan status expiry/revocation. | Fondasi tersedia | Belum ada lifecycle multi-device, logout, suspension, atau recovery service. |
| 2 | 8 — Refresh rotation/reuse detection | `src/main/java/com/elsyah/tech/javara/core/entity/authentication/RefreshCredentialEntity.java` | Model refresh credential yang disimpan dalam bentuk hash. | Fondasi tersedia | Rotasi, reuse detection, family revoke, dan retry/outbox belum diimplementasikan. |
| 3 | 8 — Session persistence | `src/main/java/com/elsyah/tech/javara/core/repository/authentication/AuthSessionRepository.java` | Repository untuk validasi session lokal yang dipakai middleware. | Parsial | Query status sesi tidak sama dengan lifecycle session lengkap. |
| 4 | 8 — Refresh persistence | `src/main/java/com/elsyah/tech/javara/core/repository/authentication/RefreshCredentialRepository.java` | Repository untuk refresh credential. | Fondasi tersedia | Belum ada service yang menjalankan rotasi/reuse/logout. |
| 5 | 8 — Session schema | `src/main/resources/db/migration/V12__create_auth_sessions.sql` | DDL tabel auth session. | Selesai (DDL) | Tabel tidak membuktikan lifecycle selesai. |
| 6 | 8 — Refresh schema | `src/main/resources/db/migration/V13__create_refresh_credentials.sql` | DDL tabel refresh credential. | Selesai (DDL) | Tabel tidak membuktikan rotasi/reuse detection selesai. |
| 7 | 8 — Session/refresh service | Belum ada file implementasi | Mengelola refresh, logout, introspection, incident suspension, recovery, dan outbox. | Belum dimulai | Acceptance gate milestone 8 belum terpenuhi. |
| 8 | 9 — Validasi JWT/session lokal | `src/main/java/com/elsyah/tech/javara/core/service/security/SessionJwtDecoderFactory.java` | Validasi token dan status sesi lokal yang sudah dicakup Milestone 6A. | Parsial terhadap milestone 9 | Tidak mengimplementasikan remote introspection/CONNECTED. |
| 9 | 9 — Tenant context lokal | `src/main/java/com/elsyah/tech/javara/core/filter/TenantContextFilter.java` | Validasi konteks tenant lokal dan membership. | Parsial terhadap milestone 9 | CONNECTED central tenant context belum ada. |
| 10 | 9 — Permission lokal | `src/main/java/com/elsyah/tech/javara/core/service/security/TenantPermissionAuthorizationManager.java` | Guard permission/resource role dan membership lokal. | Parsial terhadap milestone 9 | Belum ada remote authorization, cache Child API, dan permission baseline. |
| 11 | 9 — Protected route lokal | `src/main/java/com/elsyah/tech/javara/core/config/SecurityFilterConfiguration.java` | Security chain default-deny untuk route yang dikonfigurasi. | Parsial terhadap milestone 9 | CONNECTED runtime/remote authority belum tersedia. |
| 12 | 9 — Remote introspection/CONNECTED | Belum ada file implementasi | Validasi sesi dan tenant terhadap issuer/authorization pusat. | Belum dimulai | Local middleware 6A bukan pengganti connected-mode runtime. |
| 13 | 10 — Tenant data model | `src/main/java/com/elsyah/tech/javara/core/entity/tenancy/TenantEntity.java` | Model tenant. | Fondasi tersedia | Bukan implementasi isolasi semua domain bisnis. |
| 14 | 10 — Membership data model | `src/main/java/com/elsyah/tech/javara/core/entity/tenancy/TenantMembershipEntity.java` | Model membership account–tenant. | Fondasi tersedia | Bukan tenant predicate pada business repositories. |
| 15 | 10 — Tenant repository | `src/main/java/com/elsyah/tech/javara/core/repository/tenancy/TenantRepository.java` | Query tenant yang digunakan bootstrap/middleware. | Parsial sebagai fondasi | Belum ada domain business repository/service untuk isolasi menyeluruh. |
| 16 | 10 — Membership repository | `src/main/java/com/elsyah/tech/javara/core/repository/tenancy/TenantMembershipRepository.java` | Query membership untuk pemeriksaan akses. | Parsial sebagai fondasi | Tidak membuktikan isolasi data business domain. |
| 17 | 10 — Tenant-scoped business repositories | Belum ada file implementasi | Membatasi seluruh operasi bisnis berdasarkan tenant context tervalidasi. | Belum dimulai | Acceptance test lintas dua tenant belum tersedia untuk business data. |
| 18 | 11 — Platform activity model | `src/main/java/com/elsyah/tech/javara/core/entity/audit/PlatformActivityEventEntity.java` | Model event aktivitas platform. | Fondasi tersedia | Belum ada writer, access policy, atau retention lifecycle. |
| 19 | 11 — Tenant activity model | `src/main/java/com/elsyah/tech/javara/core/entity/audit/TenantActivityEventEntity.java` | Model event aktivitas tenant. | Fondasi tersedia | Belum ada writer, access policy, atau retention lifecycle. |
| 20 | 11 — Platform activity repository | `src/main/java/com/elsyah/tech/javara/core/repository/audit/PlatformActivityEventRepository.java` | Repository event aktivitas platform. | Fondasi tersedia | Tidak menjamin append-only/transaksi atomik. |
| 21 | 11 — Tenant activity repository | `src/main/java/com/elsyah/tech/javara/core/repository/audit/TenantActivityEventRepository.java` | Repository event aktivitas tenant. | Fondasi tersedia | Tidak menjamin append-only/transaksi atomik. |
| 22 | 11 — Platform activity schema | `src/main/resources/db/migration/V14__create_platform_activity_events.sql` | DDL event aktivitas platform. | Selesai (DDL) | Writer dan audit transaction belum ada. |
| 23 | 11 — Tenant activity schema | `src/main/resources/db/migration/V15__create_tenant_activity_events.sql` | DDL event aktivitas tenant. | Selesai (DDL) | Writer dan audit transaction belum ada. |
| 24 | 11 — Activity writer/audit transaction | Belum ada file implementasi | Menulis event dengan actor/scope yang tepat dalam transaksi mutasi. | Belum dimulai | Tidak semua read harus diaudit; retensi dan akses juga belum diterapkan. |
| 25 | 12 — Tenant management model | `src/main/java/com/elsyah/tech/javara/core/entity/tenancy/TenantEntity.java` | Model tenant yang akan dikelola API admin. | Fondasi tersedia | Bukan API provisioning atau perubahan tenant. |
| 26 | 12 — Tenant membership model | `src/main/java/com/elsyah/tech/javara/core/entity/tenancy/TenantMembershipEntity.java` | Model anggota tenant. | Fondasi tersedia | Belum ada endpoint lifecycle anggota. |
| 27 | 12 — Tenant role model | `src/main/java/com/elsyah/tech/javara/core/entity/authorization/TenantRoleEntity.java` | Model role tenant. | Parsial terhadap desain | `systemManaged` dan baseline permission belum tersedia. |
| 28 | 12 — Role assignment model | `src/main/java/com/elsyah/tech/javara/core/entity/authorization/MembershipRoleAssignmentEntity.java` | Model assignment role pada membership. | Fondasi tersedia | Tidak ada API terotorisasi untuk mengelolanya. |
| 29 | 12 — Invitation model | `src/main/java/com/elsyah/tech/javara/core/entity/tenancy/TenantInvitationEntity.java` | Model invitation, token hash, expiry, accepted/revoked. | Fondasi tersedia | Belum ada alur kirim/terima invitation. |
| 30 | 12 — Tenant repository | `src/main/java/com/elsyah/tech/javara/core/repository/tenancy/TenantRepository.java` | Repository tenant. | Fondasi tersedia | Belum ada API tenant administration. |
| 31 | 12 — Membership repository | `src/main/java/com/elsyah/tech/javara/core/repository/tenancy/TenantMembershipRepository.java` | Repository membership. | Fondasi tersedia | Belum ada lifecycle management anggota. |
| 32 | 12 — Role repository | `src/main/java/com/elsyah/tech/javara/core/repository/authorization/TenantRoleRepository.java` | Repository role tenant. | Fondasi tersedia | Belum ada tenant role administration API. |
| 33 | 12 — Role assignment repository | `src/main/java/com/elsyah/tech/javara/core/repository/authorization/MembershipRoleAssignmentRepository.java` | Repository assignment role. | Fondasi tersedia | Belum ada API terotorisasi untuk mengubah assignment. |
| 34 | 12 — Invitation repository | `src/main/java/com/elsyah/tech/javara/core/repository/tenancy/TenantInvitationRepository.java` | Repository invitation. | Fondasi tersedia | Belum ada token/email workflow. |
| 35 | 12 — Tenant administration API/service | Belum ada file implementasi | Provisioning tenant, membership, role, invitation, dan email. | Belum dimulai | `make tenant-setup` bukan pengganti API yang terotorisasi. |
| 36 | 13 — External identity model | `src/main/java/com/elsyah/tech/javara/core/entity/identity/ExternalIdentityEntity.java` | Model issuer/subject yang ditautkan ke account. | Fondasi tersedia | Tidak mengimplementasikan OIDC flow/account linking. |
| 37 | 13 — External identity repository | `src/main/java/com/elsyah/tech/javara/core/repository/identity/ExternalIdentityRepository.java` | Repository external identity. | Fondasi tersedia | Tidak ada provider validation atau group mapping. |
| 38 | 13 — IdP configuration defaults | `src/main/resources/modules/idp.yml` | Struktur konfigurasi IdP. | Fondasi config saja | Bukan OIDC integration runtime. |
| 39 | 13 — External identity schema | `src/main/resources/db/migration/V11__create_external_identities.sql` | DDL mapping external identity. | Selesai (DDL) | OIDC service dan tests belum ada. |
| 40 | 13 — OIDC login/linking service | Belum ada file implementasi | Authorization code flow, state/nonce validation, linking, approval/JIT, dan JAVARA token issuance. | Belum dimulai | External IdP tetap belum aktif sebagai fitur. |
| 41 | 14 — Redis infrastructure config | `src/main/java/com/elsyah/tech/javara/core/config/RedisConnectionProperties.java` | Typed koneksi Redis. | Fondasi tersedia | Tidak mengimplementasikan cache authorization. |
| 42 | 14 — Redis rate counter | `src/main/java/com/elsyah/tech/javara/core/service/security/RedisRateLimitCounter.java` | Counter atomik untuk pre-auth rate limiter. | Selesai untuk use case berbeda | Tidak menyimpan/cache membership, role, atau permission. |
| 43 | 14 — Authorization cache | Belum ada file implementasi | Cache fakta authorization per account+tenant dan post-commit invalidation. | Belum dimulai | TTL, acknowledgement, authoritative fallback, dan fail-closed cache behavior belum dibuat. |
| 44 | 15 — Configuration tests | `src/test/java/com/elsyah/tech/javara/core/integration/JavaraConfigurationPropertiesIntegrationTests.java` | Verifikasi konfigurasi milestone awal. | Lulus untuk scope file | Tidak mencakup seluruh acceptance suite Phase 3. |
| 45 | 15 — Bootstrap tests | `src/test/java/com/elsyah/tech/javara/core/integration/InstallationBootstrapIntegrationTests.java` | Verifikasi bootstrap mode yang tersedia. | Lulus untuk scope file | Cabang CONNECTED/SSO terbaru belum diuji. |
| 46 | 15 — Security chain tests | `src/test/java/com/elsyah/tech/javara/core/config/SecurityFilterConfigurationTests.java` | Verifikasi route/security HTTP yang tersedia. | Lulus untuk scope file | Tidak menguji seluruh milestone 7–14. |
| 47 | 15 — Security route tests | `src/test/java/com/elsyah/tech/javara/core/config/SecurityRoutePropertiesTests.java` | Verifikasi konfigurasi route/policy. | Lulus untuk scope file | Policy aktif masih menunggu baseline permission. |
| 48 | 15 — Request ID tests | `src/test/java/com/elsyah/tech/javara/core/filter/RequestIdFilterTests.java` | Verifikasi filter Request ID dan dispatch. | Lulus untuk scope file | Milestone-specific, bukan full CI gate. |
| 49 | 15 — Tenant context tests | `src/test/java/com/elsyah/tech/javara/core/filter/TenantContextFilterTests.java` | Verifikasi resolusi tenant lokal. | Lulus untuk scope file | CONNECTED dan business isolation tests belum ada. |
| 50 | 15 — Rate limiter tests | `src/test/java/com/elsyah/tech/javara/core/filter/RateLimitFilterTests.java` | Verifikasi limiter pre-auth. | Lulus untuk scope file | Bukan authorization cache tests. |
| 51 | 15 — JWT/session decoder tests | `src/test/java/com/elsyah/tech/javara/core/service/security/SessionJwtDecoderFactoryTests.java` | Verifikasi token/session middleware. | Lulus untuk scope file | Bukan issuer, key rotation, atau OIDC test suite. |
| 52 | 15 — Permission manager tests | `src/test/java/com/elsyah/tech/javara/core/service/security/TenantPermissionAuthorizationManagerTests.java` | Verifikasi permission/resource allow-deny lokal. | Lulus untuk scope file | Baseline permission/route activation masih tertunda. |
| 53 | 15 — Script tests | `scripts/test-setup-scripts.sh` | Verifikasi setup/install scripts dengan mock. | Lulus untuk scope file | Tidak menggantikan install manual atau full runtime suite. |
| 54 | 15 — Cross-milestone CI gate | Belum ada bukti konfigurasi required CI gate | Menjalankan seluruh test pada CI sebagai syarat PR. | Belum diverifikasi | `make test`/CI belum dicatat memenuhi acceptance gate wajib. |
| 55 | 16 — Windows installer | Belum ada file implementasi | Installer `.exe` Windows 11 64-bit dan upgrade/rerun flow. | Belum dimulai | Tidak ada file installer atau test Windows yang tersedia. |

## Laporan rinci yang terkait

- [Pengerjaan middleware](./pengerjaan-middleware.md)
- [Pengerjaan schema migrasi database](./pengerjaan-schema-migrasi-db.md)
- [Pengerjaan entity](./pengerjaan-entity.md)

Laporan ini merekam status pada dokumen dan file yang tersedia saat dibuat.
Perubahan pada `design-phase3.md` atau worktree setelah tanggal laporan perlu
direkonsiliasi sebelum status milestone dinaikkan menjadi selesai.
