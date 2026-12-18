# Laporan Pengerjaan Repository

Laporan ini merangkum file di
`src/main/java/com/elsyah/tech/javara/core/repository/`. Setiap baris
merepresentasikan satu file. Status **Selesai (CRUD dasar)** berarti interface
Spring Data JPA terhubung ke entity; status tersebut tidak menyatakan lifecycle
bisnis, API, seed data, atau seluruh query khusus sudah tersedia.

Terdapat 15 interface `JpaRepository` dan satu class `AuthSessionRepository`
kosong di package `session/`. Class kosong tersebut bukan Spring Data
repository, dan dibedakan dari `AuthSessionRepository` aktif di package
`authentication/`.

| No. | Nama Repository | File | Deskripsi | Status | Remarks |
| :---: | :--- | :--- | :--- | :--- | :--- |
| 1 | `InstallationSettingRepository` | `repository/installation/InstallationSettingRepository.java` | Akses data `InstallationSettingEntity` dengan key UUID melalui operasi CRUD Spring Data. | Selesai (CRUD dasar) | Tidak ada query khusus pada interface. |
| 2 | `TenantRepository` | `repository/tenancy/TenantRepository.java` | Akses data `TenantEntity`. | Selesai; query khusus tersedia | `findAllByStatus` dan `findByTenantKeyAndStatus` mendukung pencarian tenant aktif/status tertentu. |
| 3 | `TenantMembershipRepository` | `repository/tenancy/TenantMembershipRepository.java` | Akses data membership account–tenant. | Selesai; query authorization tersedia | `existsActiveMembership` memeriksa membership aktif; `existsActiveMembershipResourceInTenant` juga memastikan account belum dihapus/aktif dan tenant aktif. |
| 4 | `UserAccountRepository` | `repository/identity/UserAccountRepository.java` | Akses data `UserAccountEntity` dengan UUID. | Parsial untuk use case identity | Hanya mewarisi CRUD. Query email case-insensitive dan resolusi `GLOBAL`/`TENANT_LOCAL` untuk login belum tersedia di repository. |
| 5 | `PlatformAdministratorRepository` | `repository/authorization/PlatformAdministratorRepository.java` | Akses data administrator platform dengan UUID. | Selesai (CRUD dasar) | Policy authorization, delegation, dan lifecycle platform administrator belum disediakan di repository ini. |
| 6 | `PermissionRepository` | `repository/authorization/PermissionRepository.java` | Akses data `PermissionEntity` dengan `permissionKey` sebagai ID. | Selesai (CRUD dasar) | Seed/backfill permission baseline `TENANT_ADMIN` belum tersedia. |
| 7 | `TenantRoleRepository` | `repository/authorization/TenantRoleRepository.java` | Akses data role tenant dengan UUID. | Selesai; query resource-scope tersedia | `existsActiveRoleInTenant` memastikan role dan tenant aktif serta tenant cocok. |
| 8 | `TenantRolePermissionRepository` | `repository/authorization/TenantRolePermissionRepository.java` | Akses mapping role–permission dengan composite ID. | Selesai (CRUD dasar) | Baseline mapping permission `TENANT_ADMIN` belum di-seed/backfill. |
| 9 | `MembershipRoleAssignmentRepository` | `repository/authorization/MembershipRoleAssignmentRepository.java` | Akses assignment role pada membership dengan composite ID. | Selesai; query authorization tersedia | `existsActivePermission` memeriksa assignment, membership, account, role, tenant, dan permission dalam status aktif serta scope tenant yang sama. |
| 10 | `TenantInvitationRepository` | `repository/tenancy/TenantInvitationRepository.java` | Akses data `TenantInvitationEntity` dengan UUID. | Selesai (CRUD dasar) | Pembuatan, pengiriman, penerimaan token, expiry, dan revocation flow belum diimplementasikan. |
| 11 | `ExternalIdentityRepository` | `repository/identity/ExternalIdentityRepository.java` | Akses data pemetaan external identity ke account dengan UUID. | Selesai (CRUD dasar) | OIDC lookup/linking, issuer validation, approval/JIT, dan group mapping belum diimplementasikan. |
| 12 | `AuthSessionRepository` | `repository/authentication/AuthSessionRepository.java` | Akses data auth session dan query status session. | Selesai; query validasi tersedia | `existsActiveSession` membatasi account/session berdasarkan status account, soft-delete, revocation, dan expiry. Ini bukan lifecycle refresh/logout penuh. |
| 13 | `RefreshCredentialRepository` | `repository/authentication/RefreshCredentialRepository.java` | Akses data refresh credential dengan UUID. | Selesai (CRUD dasar) | Rotasi credential, reuse detection, family revoke, dan logout lifecycle belum tersedia. |
| 14 | `PlatformActivityEventRepository` | `repository/audit/PlatformActivityEventRepository.java` | Akses data platform activity event dengan UUID. | Selesai (CRUD dasar) | Audit writer, append-only enforcement, policy baca, retensi, dan transaksi atomik belum diimplementasikan. |
| 15 | `TenantActivityEventRepository` | `repository/audit/TenantActivityEventRepository.java` | Akses data tenant activity event dengan UUID. | Selesai (CRUD dasar) | Audit writer, scope akses tenant, retensi, dan transaksi atomik belum diimplementasikan. |
| 16 | `AuthSessionRepository` (placeholder) | `repository/session/AuthSessionRepository.java` | File berisi class Java kosong; tidak meng-extend `JpaRepository` dan tidak memiliki repository method. | Placeholder; bukan repository fungsional | Berbeda package dari repository auth session aktif pada baris 12. Belum menyediakan session lifecycle atau persistence. |

## Bukti pengujian repository

| No. | File test | Cakupan | Status |
| :---: | :--- | :--- | :--- |
| 1 | `src/test/java/com/elsyah/tech/javara/core/JavaraApplicationTests.java` | Integration test PostgreSQL memeriksa permission grant aktif/same-tenant, role resource-scope, dan membership resource-scope melalui `MembershipRoleAssignmentRepository`, `TenantRoleRepository`, serta `TenantMembershipRepository`. | Test tersedia; tercakup pada focused integration run yang dilaporkan sebelumnya. |
| 2 | `src/test/java/com/elsyah/tech/javara/core/service/security/TenantPermissionAuthorizationManagerTests.java` | Unit test memakai mock repository untuk allow/deny, cross-tenant resource, dan backend failure. | Test manager/kolaborasi tersedia; bukan pengujian query SQL repository. |
| 3 | `src/test/java/com/elsyah/tech/javara/core/integration/UserAccountRepositoryIntegrationTests.java` | File class kosong; tidak berisi test method. | Tidak dihitung sebagai bukti pengujian repository. |

## Catatan cakupan

- Repository authorization yang memiliki query khusus adalah membership-role
  assignment, tenant role, tenant membership, tenant, dan auth session.
- Repository lain saat ini menyediakan operasi CRUD dasar Spring Data. Itu
  belum berarti seluruh kebutuhan pencarian, validasi status, concurrency,
  soft-delete policy, atau lifecycle bisnis sudah tertangani.
- Login belum memiliki query repository untuk resolusi email case-insensitive
  dan identity scope. `UserAccountRepository` hanya mewarisi CRUD.
- Seed permission baseline dan mapping role `TENANT_ADMIN` belum tersedia.
- Belum ada repository domain bisnis yang membuktikan isolasi data untuk semua
  query tenant-scoped.
- Repository refresh, invitation, external identity, serta activity event
  belum memiliki service lifecycle yang lengkap.