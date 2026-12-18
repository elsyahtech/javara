# Laporan Pengerjaan Entity

Laporan ini merangkum 15 JPA entity pada `src/main/java/com/elsyah/tech/javara/core/entity/`.
Status menjelaskan kelengkapan mapping entity, bukan penyelesaian seluruh
service/lifecycle yang memakai data tersebut. Rincian tabel dan migration
terkait ada di [`pengerjaan-schema-migrasi-db.md`](./pengerjaan-schema-migrasi-db.md).
Path pada kolom Direktori relatif terhadap
`src/main/java/com/elsyah/tech/javara/core/`.

| No. | Nama Entity | Direktori | Deskripsi | Status | Remarks |
| :---: | :--- | :--- | :--- | :--- | :--- |
| 1 | `InstallationSettingEntity` | `entity/installation/` | Memetakan pengaturan instalasi singleton: tenancy mode, timezone default, dan timestamp. | Selesai | `settingsId` memakai singleton ID; tenancy mode direpresentasikan sebagai enum. |
| 2 | `TenantEntity` | `entity/tenancy/` | Memetakan tenant, key, nama tampilan, identity model, status, timezone, dan timestamp. | Selesai | Menjadi induk relasi tenant-scoped untuk membership, role, invitation, dan event. |
| 3 | `UserAccountEntity` | `entity/identity/` | Memetakan akun global/tenant-local, email, password hash, tenant identity opsional, authentication source, status, timezone pilihan, dan soft-delete timestamp. | Selesai | `LOCAL`/`EXTERNAL` dan status akun dimodelkan sebagai enum. Verifikasi hash dan lifecycle account berada di service. |
| 4 | `TenantMembershipEntity` | `entity/tenancy/` | Memetakan hubungan account dengan tenant, status membership, serta waktu bergabung/perubahan. | Selesai | Menggunakan embedded composite ID `(accountId, tenantId)` dan `@MapsId` untuk kedua relasi. |
| 5 | `PlatformAdministratorEntity` | `entity/authorization/` | Memetakan status administrator platform, waktu grant, dan pemberi grant. | Selesai | Platform Admin terpisah dari tenant role; policy serta lifecycle delegasi platform belum seluruhnya diimplementasikan. |
| 6 | `PermissionEntity` | `entity/authorization/` | Memetakan katalog permission global berdasarkan `permissionKey`, deskripsi, status, dan timestamp. | Selesai | Seed/backfill permission baseline belum tersedia; entity tidak memberikan permission secara otomatis. |
| 7 | `TenantRoleEntity` | `entity/authorization/` | Memetakan role yang dimiliki tenant, role key, nama, deskripsi, status, dan timestamp. | Parsial terhadap desain | Field `systemManaged` belum ada; desain mensyaratkan perlindungan role sistem `TENANT_ADMIN`. |
| 8 | `TenantRolePermissionEntity` | `entity/authorization/` | Memetakan relasi role tenant dengan permission global. | Selesai | Menggunakan embedded composite ID `(roleId, permissionKey)`; mapping baseline `TENANT_ADMIN` belum di-seed/backfill. |
| 9 | `MembershipRoleAssignmentEntity` | `entity/authorization/` | Memetakan role yang diberikan pada membership, termasuk pemberi dan waktu assignment. | Selesai | Embedded composite ID mengikat `(accountId, tenantId, roleId)`; association memakai composite join agar tenant role dan membership tetap satu scope. |
| 10 | `TenantInvitationEntity` | `entity/tenancy/` | Memetakan invitation tenant, role yang ditawarkan, pemberi, email, hash token, expiry, accepted, dan revoked timestamp. | Selesai | Model state tersedia; pengiriman email, penerimaan token, dan lifecycle invitation belum lengkap. |
| 11 | `ExternalIdentityEntity` | `entity/identity/` | Memetakan issuer+subject eksternal ke account, dengan tenant scope opsional, linker, waktu link, dan pencabutan. | Selesai | Entity tersedia; OIDC login/linking, approval/JIT, dan validasi issuer merupakan pekerjaan terpisah. |
| 12 | `AuthSessionEntity` | `entity/authentication/` | Memetakan sesi account, waktu autentikasi/aktivitas, expiry, revocation, dan authentication context. | Selesai | Dipakai dalam validasi sesi JWT; pembuatan, update aktivitas, dan lifecycle sesi lengkap belum selesai. |
| 13 | `RefreshCredentialEntity` | `entity/authentication/` | Memetakan credential refresh yang disimpan sebagai `tokenHash`, terkait auth session, dengan expiry dan revocation timestamp. | Selesai | Entity/schema tersedia; rotasi, reuse detection, logout, dan revocation lifecycle belum lengkap. |
| 14 | `PlatformActivityEventEntity` | `entity/audit/` | Memetakan event aktivitas platform: actor, action, target, waktu, dan metadata JSON. | Selesai | Entity tidak dengan sendirinya menjamin append-only, retensi, akses baca, atau transaksi atomik dengan perubahan domain. |
| 15 | `TenantActivityEventEntity` | `entity/audit/` | Memetakan event aktivitas tenant dengan tenant scope, actor, action, target, waktu, dan metadata JSON. | Selesai | Writer/audit service serta jaminan transaksi audit dengan mutasi tenant belum lengkap. |

## Catatan cakupan

- Embedded ID untuk membership, role-permission, dan membership-role assignment
  didefinisikan sebagai nested `@Embeddable` class, bukan file entity terpisah.
- Mapping JPA entity tersedia untuk tabel migration V1–V15; hal ini tidak berarti
  seluruh use case/service untuk entity tersebut sudah selesai.
- Beberapa keputusan desain belum tercermin penuh pada model: khususnya
  `systemManaged` untuk role sistem dan provisioning permission baseline.
- Tidak ada entity untuk signing key JWT, authorization cache, atau outbox pada
  model saat ini; kebutuhan tersebut tidak disimpulkan sebagai telah
  diimplementasikan oleh tabel/entity yang ada.