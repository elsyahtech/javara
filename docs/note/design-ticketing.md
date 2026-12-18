# Desain Integrasi Ticketing untuk Break-Glass

> **Status: modular contract DECIDED; provider/policy DEFERRED.** Kontrak
> validator dan perilaku default aman ditetapkan di sini. Provider ticketing,
> aturan spesifik deployment, dan nilai konfigurasi final dapat ditentukan atau
> dioverride tanpa mengubah alur break-glass. Break-glass tetap disabled by
> default jika belum ada validator yang dapat menyatakan referensi valid.

## Requirement yang sudah diputuskan

Aktivasi break-glass wajib memuat nomor tiket/insiden yang valid, selain target
`tenant_id`, justifikasi singkat, re-authentication, dan hak aktivasi platform
terpisah yang diberikan eksplisit kepada admin terpilih melalui entitlement
per `platform_admin`+`target_tenant`. Entitlement berlaku sampai dicabut;
pencabutan segera membatalkan sesi aktif untuk pasangan tersebut. Sesi
break-glass terpisah dari entitlement, perlu aktivasi eksplisit dan berakhir
otomatis paling lama 60 menit. Context selection dan setiap mutasi tenant
dicatat secara transaksional. Alur ini berlaku untuk akses platform ke tenant
di mode `SHARED`; pada `SINGLE`, Bootstrap Admin memiliki membership
`TENANT_ADMIN` dan melakukan operasi tenant melalui role tersebut.

## Kontrak modular dan default aman

- Sediakan kontrak `TicketReferenceValidator` yang dapat diganti melalui
  dependency/module configuration. Alur break-glass bergantung pada hasil
  validator, bukan pada provider tertentu.
- Validator dasar boleh memastikan referensi tersedia dan mengikuti format
  dasar, tetapi hasil itu **bukan** bukti bahwa tiket valid.
- Default produksi adalah fail-closed: tanpa validator terkonfigurasi yang
  dapat memverifikasi referensi, aktivasi break-glass ditolak.
- Mode format-only atau pass-through hanya boleh dipilih secara eksplisit
  untuk tahap/deployment yang menyetujuinya; jangan melaporkannya sebagai
  tiket terverifikasi. Pilihan tersebut harus tercatat di audit dan dapat
  dibatasi melalui konfigurasi deployment.
- Catat sekurang-kurangnya aktor, tenant/context, target, referensi, waktu,
  hasil validasi, dan perubahan terkait. Jangan mencatat kredensial provider,
  secret, atau payload tiket. Gunakan event/recorder yang dapat diperluas
  tanpa mengubah kontrak audit minimum.
- Sediakan properti konfigurasi terkelompok untuk memilih validator dan
  parameternya. Nilai awal harus aman, tervalidasi, dapat dioverride per
  deployment, dan tidak mengandung credential.

## Detail yang tetap configurable / open

| Topik | Pilihan / pertanyaan | Status |
| :--- | :--- | :--- |
| Sumber dan jenis validasi | Provider online, validasi internal, atau mekanisme lain; jenis referensi, status tiket yang diterima, dan apakah harus terkait tenant/aktor. | **OPEN per deployment**; default tetap fail-closed tanpa validator yang memadai. |
| Kontrak request/config | Nama field/property final, format, batas panjang, normalisasi, serta secret source provider. | Kontrak modular **DECIDED**; nilai dan nama final **OPEN** sebelum implementasi. |
| Gangguan validator/provider | Timeout, retry, dan recovery behavior. Tidak ada fallback diam-diam; kegagalan validasi menolak aktivasi. | Default fail-closed **DECIDED**; nilai retry/timeout **CONFIGURABLE**. |
| Audit | Field minimum dan larangan secret/payload sensitif sudah ditetapkan. Retensi, akses baca, dan enrichment tambahan dapat ditentukan per deployment. | Baseline **DECIDED**; retensi/akses **CONFIGURABLE**. |

Nilai default dan batas konfigurasi harus didokumentasikan saat implementasi.
Menyediakan validator format dasar atau mode development tidak dengan sendirinya
menyelesaikan validasi tiket; aktivasi tetap memerlukan hasil validasi yang
memenuhi policy deployment.