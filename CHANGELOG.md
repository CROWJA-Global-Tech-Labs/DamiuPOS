# DAMIU POS — Changelog & Fitur

Daftar fitur yang sudah diimplementasikan, dari yang terbaru.
Brand UI: _by FREZ Tech & Innovation Labs_. Paket/identifier tetap `com.crowja.damiupos`.

> Versi in-app dari dokumen ini tersedia di **Tentang → Changelog & Fitur**
> (sumber: `app/src/main/res/raw/changelog.md`).

## Belum dirilis — Chat WhatsApp (WA Bridge)

- **🍶 Kembalikan Galon Beli** di Detail Pelanggan: galon yang dulu dibeli konsumen dikembalikan, uangnya sebesar harga belinya (pembelian tertua dulu), dan otomatis masuk Pengeluaran HP ini. Butuh internet. Server harus diperbarui lebih dulu.
- **📥 Lokasi Penjemputan di Galon Kembali**: Transaksi Baru menampilkan lokasi jemput pelanggan dan bisa diganti bila lokasinya lebih dari satu. Galon kembali yang ditugaskan ke perangkat lain atau Pesanan Terbuka wajib punya lokasi; antrean dan navigasi menulis "Jemput di".
- **⛽ Biaya bensin per kendaraan**: pengeluaran Kendaraan punya jenis Bensin atau Servis (liter & odometer opsional), tombol **Catat Bensin**, dan layar **📊 KPI Pengiriman** untuk Admin. Server harus diperbarui lebih dulu.
- Tombol **💬 Chat WA** di dashboard untuk Admin, Marketing, dan SPV, dengan badge total pesan baru.
- Inbox semua akun WA cabang: pindah akun lewat chip (badge pesan baru per akun), jendela waktu 3 hari (bawaan) / 7 / 30 / semua waktu / kustom, cari nama atau nomor.
- Foto profil kontak diambil dari WA Bridge (daftar percakapan & header chat); tanpa foto → inisial.
- Label **😠 Komplain** pada percakapan pelanggan yang ordernya ditandai komplain, plus filter "Komplain saja".
- Tampilan chat ala WhatsApp: bubble, kutipan, gambar, voice note (rekam & putar), dokumen, emoji, lampiran, balas, reaksi.
- **Riwayat Chat WA** di Detail Pelanggan: pesan WA pelanggan per hari, tiap sesi diberi judul (Follow Up, Pesanan, Komplain, dst.).
- Butuh endpoint `/api/wa-inbox/*` di DAMIUPOS-Online (lihat `docs/WA_INBOX_API.md` di repo server). Reaksi & voice note tergantung dukungan FREZ WA Bridge.

## Versi 1.4.456: Janji Kemarin Langsung Muncul Saat Masuk

- **Masuk**: masalah yang kemarin dijawab **Selesaikan besok** langsung ditampilkan satu per satu, bersama yang terlewat karena Pulang tidak ditekan. Kalau penanggung jawabnya libur atau tidak datang sampai jam 10, masalahnya dibagi rata ke staf yang masuk.
- **Buka WhatsApp**, chat lengkap, dan telepon sekarang ada di bagian atas tiap masalah. Kalau chat gagal dimuat, sebabnya ditulis dan ada tombol **Coba lagi**.
- Nomor yang belum terdaftar bisa langsung **ditambahkan sebagai konsumen dan dibuatkan pesanan**. Nama, nomor WA, lokasi, dan jumlah galonnya diisi dari chat. Foto dan koordinat dilengkapi saat diantar.
- Ternyata pelanggan lama? Pilih orangnya, dan nomor barunya ditambahkan ke data dia.
- Pesanan yang dibuat saat mau Pulang harus dijadwalkan atau dioper dulu, supaya tidak tertinggal di HP yang sudah pulang.

## Versi 1.4.455: Ditanya Saat Masuk

- **Masuk**: kalau di hari kerja terakhir tombol Pulang tidak ditekan, masalah yang terlewat ditanyakan dulu sebelum mulai kerja, lengkap dengan ringkasan dan chat-nya.
- Jawabannya **Sudah selesai** atau **Kerjakan hari ini**. Yang dipilih untuk hari ini ditanyakan lagi saat Pulang.
- Hanya masalahmu sendiri. Yang selalu menekan Pulang tidak ditanya apa-apa saat Masuk.
- Tidak ada sinyal? Tetap bisa mulai kerja, dan ditanyakan lagi begitu HP tersambung.
- Butuh DAMIUPOS-Online terbaru.

## Versi 1.4.453: Konsumen Aktif dan Perubahan Sistem

- **Tren** punya tab **Konsumen aktif** (khusus Admin): berapa orang yang membeli per hari, pekan, bulan, atau tahun, dengan grafik dan pembanding periode sebelumnya.
- Terlihat juga siapa yang baru, yang bertahan, yang kembali, dan yang berhenti membeli. Ketuk namanya untuk membuka Detail Pelanggan.
- Angkanya se-cabang, sama dengan Laporan di web. Kalau sedang offline, angka terakhir tetap bisa dibuka.
- **📋 Perubahan Sistem** di HP Admin (ubin Ringkasan dan menu Depot): semua fitur baru, perubahan, dan perbaikan di web maupun HP, lengkap dengan gambar dan log teknisnya.
- Bisa dicari, disaring per jenis dan per bagian, serta dipilih per periode (tanggal 29 sampai 28).
- Daftarnya langsung dari server, jadi butuh internet.
- Butuh endpoint `/api/admin/system-changes*` di DAMIUPOS-Online.

## Versi 1.4.452: Tidak Ada Masalah yang Terlewat

- **Pulang**: masalah yang belum ada penanggung jawabnya, atau yang penanggung jawabnya tidak masuk atau sudah pulang, sekarang ikut ditanyakan ke siapa pun yang pulang sampai ada yang menjawab.
- Tiap masalah diawali **Ini soal apa?**: penjelasan jenisnya (janji tim, komplain, pembayaran, koreksi galon, dan lainnya) dan kapan boleh dibilang selesai.
- Masalah uang milik staf lain hanya bisa dipilih **Selesaikan besok**. Yang membereskannya tetap penanggung jawabnya atau Admin.
- Butuh DAMIUPOS-Online terbaru; di server lama layarnya tampil seperti versi 1.4.450.

## Versi 1.4.450: Masalah Dijawab Sebelum Pulang

- **Pulang**: sebelum foto pulang, semua masalah yang jadi tanggung jawabmu ditampilkan satu per satu dengan ringkasan, chat terakhir, dan nama staf yang tahu ceritanya.
- Tiap masalah dijawab **Sudah selesai** (dari mana kamu tahu dan apa yang dilakukan) atau **Selesaikan besok** (beserta alasannya). Yang ditunda ditanyakan lagi saat Pulang berikutnya.
- Penanggung jawabnya staf di HP yang terakhir memegang pesanan itu, walaupun pesanannya sudah selesai. Kartu di menu **Masalah** menulis namanya.
- Mau dicicil? Buka **Masalah**, lalu **Bereskan masalahku satu per satu**.
- Tidak ada sinyal? Tetap bisa pulang, masalahnya ditanyakan lagi saat Pulang berikutnya.
- Butuh endpoint `/api/masalah/wajib*` di DAMIUPOS-Online; saklarnya di Pengaturan Komplain.

## Versi 1.4.449: Galon Kembali Wajib

- **📥 Galon kembali wajib diambil sekalian**: kalau depot menyalakannya untuk HP ini, pop-up muncul sesudah pesanan antar selesai dan masih ada galon kembali di dekat situ. Pilih **Ambil sekarang** atau **Tidak bisa ambil** dengan alasan.
- Menolak, atau tidak mengambil sampai hari berganti, memotong sebagian poin pesanan itu. Besarnya ditulis di pop-up.
- Potongan diatur **0%**? Tetap wajib diambil atau tulis alasannya, tanpa potongan poin.
- Kartu antrean memberi tanda **Wajib ambil** di pesanan yang dekat galon kembali, dan **Wajib diambil** di galon kembali yang sudah kamu pilih.
- Pelanggannya tidak ada? **Gagal & Jadwalkan Ulang** dengan foto membebaskan poin.
- Saat tak ada sinyal pop-up memakai daftar galon kembali di HP; sisanya ditanyakan begitu tersambung lagi di hari yang sama. Laporan jawaban antre di HP sampai terkirim.
- Butuh endpoint `/api/delivery/pickup-duty/*` di DAMIUPOS-Online dan setelan per perangkat di halaman Perangkat.

## Versi 1.2.10 — Transaksi Pending & Penyempurnaan

### Sinkronisasi Cloud diperluas
- Sinkron online kini mencakup **pesanan WA (order_inbox)**, **konfigurasi gaji per staf (salary_configs)**, dan **pengaturan depot (app_settings)** — otomatis menyebar ke semua perangkat cabang.
- Data sensitif (token, sandi SMTP/Claude, sesi login) **tidak pernah** disinkronkan — hanya konfigurasi bisnis yang aman (allowlist). salary_config memakai `sync_uuid` = uuid staf (1:1, tanpa duplikat lintas perangkat).

### Akun Marketing & Promosi (BARU)
- **Peran "Marketing"**: jenis akun baru untuk staf pemasaran (login PIN, tanpa absensi).
- **Promosi Galon Gratis**: akun Marketing (dan Admin) bisa memberi galon GRATIS ke pelanggan baru lewat alur mirip Transaksi Baru — pilih/tambah pelanggan, tentukan jumlah galon, simpan. Tercatat sebagai transaksi Rp 0 berpenanda `[PROMOSI]`.
- Akun Marketing fokus ke Promosi: tombol **🎁 Promosi Galon Gratis** di dashboard; tidak bisa membuat transaksi penjualan biasa.

### Transaksi Pending (BARU)
- **Catat transaksi pending**: di layar Jual Air Minum ada tombol **"Simpan sebagai Pending"** — dipakai saat pesanan belum bisa dieksekusi (mis. staf hendak pulang). Menyimpan pelanggan + ringkasan pesanan + catatan.
- **Pill berkedip**: tombol **"Jual Air Minum"** menampilkan badge merah berkedip berisi jumlah transaksi pending.
- **Eksekusi cepat**: ketuk badge → daftar **Transaksi Pending** → ketuk satu item → layar Transaksi Baru terbuka terisi otomatis. Setelah transaksi disimpan, pending terhapus sendiri.
- **Notifikasi saat masuk kerja**: ketika staf clock in kembali, muncul notifikasi Android + popup berisi jumlah transaksi pending.
- **Pengingat saat Pulang**: popup tanda seru saat menekan Pulang — mengingatkan membuat transaksi pending untuk rencana besok agar tidak lupa.
- **Akses**: lewat badge berkedip di tombol Jual Air Minum, indikator **PENDING (N)** di pojok kanan atas layar Transaksi Baru, atau popup saat clock in.
- **Laporan shift**: rincian transaksi pending kini ikut tercetak di laporan shift yang dikirim ke admin.
- Teknis: tabel DB baru `pending_transactions` (skema v25).

### Peta & Lokasi
- **Tombol "Chat Follow-up"** pada tiap pin pelanggan di Peta Follow Up — langsung membuka WhatsApp dengan pesan follow-up siap kirim.
- **Perbaikan peta**: basemap pindah ke CARTO Voyager + User-Agent pengenal aplikasi, sehingga peta tidak lagi terblokir ("tile usage policy") dan tile selalu tampil (Detail Pelanggan, Peta Follow Up, pemilih lokasi, stempel selfie absensi).

### Slip Gaji & Absensi
- **Lembur** dihitung dan dicetak di slip gaji (hanya bila staf benar-benar lembur).
- **Satuan "Rp"** ditampilkan di depan nominal pada slip gaji XLSX.
- **Jam kerja per periode cut-off**: pemenuhan jam kerja & notifikasi dihitung berbasis periode cut-off (bukan harian), lengkap dengan popup apresiasi di aplikasi.
- Pengaturan **"Hari kerja / pekan"** (1–7) menggantikan "hari ideal per bulan"; jam ideal periode otomatis menyesuaikan panjang periode.

### Dashboard
- Judul **"Pendapatan Hari Ini"** & **"Galon Terjual Hari Ini"** dipindah ke bawah kartu (rata bawah) agar tidak terpotong.
- Label **TRX / GLN / CUST** kini di samping ikon; tombol **"Report & Grafik"** dibuat dua baris.
- Harga **rata-rata per galon** dihitung dari berbagai jenis air minum saja (tanpa ongkir/botol).

## Versi 1.2.x — Multi-user, Absensi & Laporan

### Multi-user & Absensi
- Login multi-user dengan **PIN**; peran **Admin / Staf / Viewer** dengan pembatasan akses.
- **Clock in / Istirahat / Pulang** dengan **selfie wajah** otomatis saat clock in & pulang.
- **Peringatan lokasi depot** sebelum selfie clock in/out bila berada jauh dari depot.
- **Pengingat jam kerja**: notifikasi bersuara saat target jam kerja terpenuhi.
- Pengaturan **Karyawan** untuk admin (kelola pegawai, riwayat & rekap absensi).

### Laporan & Rekap
- **Laporan shift** otomatis terkirim ke email admin saat Pulang (teks + foto clock in & pulang).
- Rincian laporan shift: air minum per jenis, metode pembayaran, pengeluaran, follow-up.
- **Rekap absensi** bulanan (cut-off) dalam ZIP (XLSX + foto) + **rekap pekanan PDF**.
- **Slip gaji** per periode cut-off (XLSX dalam ZIP ber-password PIN admin + PDF).
- Antrian kirim + **retry** otomatis bila gagal terkirim di lapangan.

### Transaksi
- **Metode pembayaran**: Tunai / QRIS / Transfer.
- Layar **Transaksi Baru** dirapikan: semua jenis air sebagai baris entri, kartu reseller, tanggal transaksi.
- **Komisi reseller**: opsi "Tambahkan Komisi ke Harga Air Minum"; pencairan komisi tercatat sebagai pengeluaran.

### Pelanggan & Follow Up
- Daftar **Follow Up** pelanggan + **Peta** semua pelanggan + posisi live (ikon pengendara).
- Aksi cepat kartu, swipe untuk mengeluarkan dari follow up, urutan & badge reseller.
- Template pesan follow-up yang bisa diatur.

## Fitur Inti
- Manajemen pelanggan, produk air minum, stok galon, dan pengeluaran.
- Pesanan masuk dari **WhatsApp** (inbox + konversi ke transaksi).
- Struk transaksi + berbagi via WhatsApp.
- Analisa & prediksi penjualan (PDF), ekspor data, dan backup/restore database.
