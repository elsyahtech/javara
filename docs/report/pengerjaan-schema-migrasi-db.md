# Laporan Pengerjaan Schema Migrasi Database

Laporan ini merangkum tabel yang didefinisikan oleh migration PostgreSQL
`V1`–`V15` pada `src/main/resources/db/migration/`. Status **Selesai (DDL)**
berarti migration schema tersedia dan telah dilewati saat pengujian startup
aplikasi dengan PostgreSQL Testcontainers; bukan pernyataan bahwa migration
sudah dijalankan pada semua environment deployment atau bahwa fitur aplikasinya
sudah selesai.

| No. | Nama Table | Deskripsi | Status | Remarks |
| :---: | :--- | :--- | :--- | :--- |
| 1 | `javara_installation_settings` | Menyimpan pengaturan instalasi tunggal: mode tenancy `SINGLE`/`SHARED` dan timezone default. `settings_id` dibatasi ke singleton ID. | Selesai (DDL, V1) | Bootstrap dan validasi konfigurasi menggunakan tabel ini. |
| 2 | `javara_tenants` | Data tenant: key unik, nama, timezone, model identity `GLOBAL`/`TENANT_LOCAL`, serta status aktif/suspended. | Selesai (DDL, V2) | Menjadi induk untuk membership, role, invitation, identity eksternal, dan event tenant. |
| 3 | `javara_user_accounts` | Akun global atau tenant-local, email, password hash opsional, sumber autentikasi, status, timezone pilihan, dan soft-delete timestamp. | Selesai (DDL, V3) | Ada unique index email case-insensitive per identity scope dan constraint credential untuk akun lokal/eksternal. |
| 4 | `javara_tenant_memberships` | Relasi account–tenant dengan status serta waktu bergabung/perubahan. Primary key gabungan `(account_id, tenant_id)`. | Selesai (DDL, V4) | V4 juga menambahkan FK deferred yang memastikan `identity_tenant_id` akun tenant-local memiliki membership pada tenant yang sama. |
| 5 | `javara_platform_administrators` | Status administrator platform, waktu pemberian, dan akun pemberi grant. | Selesai (DDL, V5) | Tabel ini terpisah dari role tenant; layanan authorization platform tetap perlu diimplementasikan. |
| 6 | `javara_permissions` | Katalog permission global dengan key sebagai primary key, deskripsi, dan status `ACTIVE`/`DISABLED`. | Selesai (DDL, V6) | **Seed katalog permission baseline belum tersedia**; DDL saja belum menghasilkan permission yang dapat diberikan. |
| 7 | `javara_tenant_roles` | Role milik tenant, key unik per tenant, nama/deskripsi, dan status `ACTIVE`/`DISABLED`/`DELETED`. | Selesai (DDL, V7) | Kolom `system_managed` belum ada, padahal desain role/permission mengharuskan proteksi role sistem `TENANT_ADMIN`. |
| 8 | `javara_tenant_role_permissions` | Mapping many-to-many role tenant dengan permission global; primary key gabungan `(role_id, permission_key)`. | Selesai (DDL, V8) | FK mencegah penghapusan permission yang masih dipakai. Mapping baseline `TENANT_ADMIN` belum di-seed/backfill. |
| 9 | `javara_membership_role_assignments` | Penetapan role pada membership tertentu, termasuk account, tenant, role, pemberi, dan waktu penetapan. | Selesai (DDL, V9) | FK gabungan memastikan membership dan role assignment berada pada tenant yang sama. |
| 10 | `javara_tenant_invitations` | Invitation tenant dengan role, email tujuan, hash token, masa berlaku, serta status accepted/revoked. | Selesai (DDL, V10) | FK gabungan memastikan role invitation termasuk tenant yang sama; alur pengiriman dan penerimaan invitation belum lengkap. |
| 11 | `javara_external_identities` | Pemetaan issuer+subject IdP eksternal ke account, opsional tenant scope, pemberi link, dan pencabutan. | Selesai (DDL, V11) | Partial unique index mencegah identity eksternal aktif ganda pada scope global/tenant. Integrasi OIDC belum selesai. |
| 12 | `javara_auth_sessions` | Sesi autentikasi account dengan waktu autentikasi/aktivitas, expiry, revocation, dan authentication context. | Selesai (DDL, V12) | Index mendukung pencarian sesi account dan sesi aktif yang akan kedaluwarsa. Lifecycle login/session tetap perlu implementasi. |
| 13 | `javara_refresh_credentials` | Credential refresh dalam bentuk `token_hash`, terkait sesi, dengan waktu dibuat, expiry, dan revocation. | Selesai (DDL, V13) | Lifecycle rotasi, reuse detection, logout, dan revocation belum lengkap. |
| 14 | `javara_platform_activity_events` | Event aktivitas platform: actor, action, target, waktu, dan metadata JSONB. | Selesai (DDL, V14) | Schema tersedia; writer, kontrol akses baca, retensi, dan penyimpanan atomik bersama operasi belum lengkap. |
| 15 | `javara_tenant_activity_events` | Event aktivitas dalam tenant dengan tenant scope, actor, action, target, waktu, dan metadata JSONB. | Selesai (DDL, V15) | FK tenant/account membatasi referensi; writer dan jaminan transaksi audit dengan perubahan domain belum lengkap. |

## Ringkasan status

- Migration schema saat ini berurutan dari `V1` sampai `V15`.
- Skema IAM/tenancy sudah memiliki tabel permission, role, mapping role-permission,
  membership-role, session, refresh credential, invitation, external identity,
  serta activity event.
- Pekerjaan schema yang masih dibutuhkan menurut desain: seed/backfill permission
  baseline dan mapping `TENANT_ADMIN`, serta penambahan penanda `system_managed`
  untuk role sistem.
- Tabel session, refresh credential, invitation, external identity, dan activity
  event tidak berarti seluruh lifecycle/service terkait sudah selesai.