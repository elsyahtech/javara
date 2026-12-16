# Desain Integrasi Ticketing untuk Break-Glass

> **Status: DEFERRED.** Dokumen ini mencatat requirement referensi tiket pada
> break-glass; belum ada provider, protokol, atau integrasi ticketing yang
> dipilih. Jangan menganggap verifikasi tiket eksternal sudah tersedia.

## Requirement yang sudah diputuskan

Aktivasi break-glass wajib memuat nomor tiket/insiden yang valid, selain target
`tenant_id`, justifikasi singkat, re-authentication, dan hak aktivasi platform
terpisah yang diberikan eksplisit kepada admin terpilih. Context selection dan
setiap mutasi tenant dicatat secara transaksional. Sesi break-glass berakhir
otomatis paling lama 60 menit.

## Keputusan yang masih terbuka

| Topik | Pilihan / pertanyaan | Status |
| :--- | :--- | :--- |
| Sumber validasi | Integrasi online ke provider ticketing, atau pemeriksaan format/referensi lokal tanpa verifikasi provider? | **OPEN** |
| Jenis referensi | Jenis tiket/insiden apa yang diterima; apakah harus berstatus tertentu atau terikat ke tenant/aktor? | **OPEN** |
| Kontrak request | Nama field, format, batas panjang, dan normalisasi ticket/incident reference. | **OPEN** |
| Gangguan provider | Jika provider eksternal dipilih dan tidak tersedia, apakah aktivasi harus fail-closed atau ada prosedur break-glass alternatif yang terkontrol? | **OPEN**; jangan membuat fallback diam-diam. |
| Bukti audit | Field referensi yang disimpan, retensi, akses pembacaan, dan relasi ke event aktivasi/mutasi. | **OPEN**; jangan menyimpan kredensial provider atau data sensitif tiket. |

Tutup keputusan yang relevan sebelum implementasi validasi atau aktivasi
break-glass. Sampai saat itu, desain hanya menetapkan bahwa referensi tiket
wajib ada dan tervalidasi; cara validasinya belum ditetapkan.