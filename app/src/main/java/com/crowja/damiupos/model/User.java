package com.crowja.damiupos.model;

/** Pengguna aplikasi (multi user): kasir/operator depot dengan PIN login. */
public class User {

    public static final String ROLE_ADMIN = "admin";
    public static final String ROLE_STAF = "staf";
    /** SPV: turunan Staf (absen + transaksi sama seperti staf) PLUS kelola reseller penuh
     *  (tambah/edit/atur komisi/cairkan). Staf biasa hanya boleh MELIHAT reseller. */
    public static final String ROLE_SPV = "spv";
    /** Viewer: bisa lihat-lihat, TAPI tidak bisa buat transaksi & tidak diabsen.
     *  Diaktif/nonaktifkan admin, punya PIN seperti user lain. */
    public static final String ROLE_VIEWER = "viewer";
    /** Marketing: staf pemasaran. Membuat transaksi jual galon (opsi gratis/berbayar) &
     *  mengakuisisi pelanggan baru (poin promosi). Absensi dihitung fixed-day tanpa lembur. */
    public static final String ROLE_MARKETING = "marketing";
    /** Pengisian (Day-time): karyawan depot yang mengisi galon dari pagi sampai sore dan dipandu
     *  server per produk ("isi N lagi") sesuai pesanan berjalan. Diabsen &amp; digaji per jam seperti
     *  Staf. BEDA dari flag web {@code is_pengisian} (pengisi freelance malam, tanpa absen, lewat
     *  link publik) — itu tak pernah sampai ke HP dan tak ada hubungannya dengan peran ini.
     *
     *  <p>PERINGATAN urutan rilis: peran ini ikut sinkron staf ke SEMUA HP cabang. APK LAMA tak
     *  mengenalnya ({@code tracksAttendance()} false) — pekerja itu login tanpa selfie/absen dan
     *  melihat beranda penuh. Terbitkan APK ini + tunggu update wajib (hash) menjangkau semua HP
     *  SEBELUM memberi seseorang peran ini di dashboard. */
    public static final String ROLE_PENGISIAN = "pengisian";

    /** Nama & PIN admin default yang dibuat otomatis saat fitur multi user
     *  diaktifkan — supaya owner selalu punya akses admin. Sebaiknya diganti. */
    public static final String DEFAULT_ADMIN_NAME = "Admin";
    public static final String DEFAULT_ADMIN_PIN = "00000";

    private long id;
    private String name;
    private String pin;        // PIN LOKAL (fallback), disimpan SHA-256
    private String pinHash;    // PIN dari WEB (di-pull, SHA-256) — otoritatif bila terisi
    private String role = ROLE_STAF;
    private boolean active = true;
    private String createdAt;

    /** SHA-256 hex dari sebuah PIN (huruf kecil). Dipakai auth (bandingkan hash) + set PIN lokal. */
    public static String sha256Hex(String pin) {
        if (pin == null) return "";
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(pin.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : d) sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            return sb.toString();
        } catch (Exception e) {
            return pin;   // fallback tak mungkin (SHA-256 selalu ada) — jangan sampai auth crash
        }
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPin() { return pin; }
    public void setPin(String pin) { this.pin = pin; }

    public String getPinHash() { return pinHash; }
    public void setPinHash(String pinHash) { this.pinHash = pinHash; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public boolean isAdmin() { return ROLE_ADMIN.equals(role); }
    public boolean isStaf() { return ROLE_STAF.equals(role); }
    public boolean isSpv() { return ROLE_SPV.equals(role); }
    public boolean isViewer() { return ROLE_VIEWER.equals(role); }
    public boolean isMarketing() { return ROLE_MARKETING.equals(role); }
    public boolean isPengisian() { return ROLE_PENGISIAN.equals(role); }

    /** Diabsen (clock in/out): Staf, SPV, Marketing, Pengisian. Admin & Viewer tidak.
     *  (Marketing diabsen tapi gajinya dihitung fixed-day tanpa lembur — lihat payroll.) */
    public boolean tracksAttendance() { return isStaf() || isSpv() || isMarketing() || isPengisian(); }

    /** Menerima notifikasi/alarm OPERASIONAL (pesanan baru, follow-up, jenis galon ganda, inbox
     *  Pesanan Terjadwal). Marketing dan Pengisian tidak menangani antrean kiriman, jadi mereka
     *  hanya menerima "Pesan &amp; Pembaruan" dari admin. SATU-SATUNYA predikat untuk semua titik
     *  peredaman (OrderAlertService, banner/menu inbox, SyncEngine) — dulu tiap titik mengecek
     *  {@code isMarketing()} sendiri dan peredaman marketing bolong tiga kali. */
    public boolean receivesOperationalAlerts() { return !isMarketing() && !isPengisian(); }

    /** Menerima notifikasi "Chat Pesanan" (balasan pelanggan di WhatsApp pesanan). Marketing tetap
     *  menerimanya (memakai chat WA); Pengisian tidak — ia tak melayani pelanggan, dan notifikasinya
     *  membuka layar chat yang bisa dipakai membalas pelanggan atas nama staf. Diturunkan dari
     *  {@link #receivesOperationalAlerts()} supaya peran baru yang diredam otomatis ikut diredam. */
    public boolean receivesOrderChatAlerts() { return isMarketing() || receivesOperationalAlerts(); }

    /** Beranda terkunci "Pengisian" (layar panduan isi galon): peran Pengisian selalu dialihkan ke
     *  sana dari MainActivity. Admin boleh MEMBUKA layarnya ({@link #canOpenPengisianScreen()})
     *  tapi tidak dikunci ke sana. */
    public boolean usesPengisianHome() { return isPengisian(); }

    /** Boleh membuka layar panduan pengisian: Pengisian &amp; Admin (server memeriksa aturan yang
     *  sama dari tabel staff lewat header X-Staff-Uuid — FillPlanController). */
    public boolean canOpenPengisianScreen() { return true; }

    /** Boleh MENCATAT di layar Pengisian Live (Isi / Hitung / batal catatan sendiri): semua peran kecuali Viewer
     *  (hanya lihat). Server menegakkan aturan yang sama (FillPlanController::deny, kode forbidden_role). */
    public boolean canRecordPengisian() { return !isViewer(); }

    /** Transaksi penjualan: Admin, Staf, SPV, Marketing. Viewer tidak. */
    public boolean canCreateTransaction() { return isAdmin() || isStaf() || isSpv() || isMarketing(); }

    /** Kelola reseller (tambah/edit/atur komisi/cairkan): Admin & SPV. Staf/Marketing/Viewer hanya lihat. */
    public boolean canManageReseller() { return isAdmin() || isSpv(); }

    /** Boleh menandai transaksi GRATIS (promosi): Admin & Marketing. */
    public boolean canGiveFree() { return isAdmin() || isMarketing(); }

    /** Boleh menandai pelanggan "Sudah Order Ulang" (serah-terima ke perangkat lain):
     *  Admin & Marketing — mengikuti pola {@link #canGiveFree()}. */
    public boolean canHandoffCustomer() { return isAdmin() || isMarketing(); }

    /** Hapus transaksi: HANYA Admin. Karyawan non-admin (Staf/SPV/Marketing/Viewer)
     *  tidak boleh menghapus riwayat penjualan — mencegah manipulasi omzet/poin dari HP.
     *  Mode single-user (belum/tanpa login, uid<=0) tetap boleh — itu owner (di-handle pemanggil). */
    public boolean canDeleteTransaction() { return isAdmin(); }

    /** Hapus PELANGGAN: HANYA Admin. Karyawan non-admin (Staf/SPV/Marketing/Viewer) tidak boleh
     *  menghapus pelanggan dari HP — mencegah kehilangan data pelanggan tak sengaja/disengaja.
     *  Mode single-user (uid<=0) tetap boleh — itu owner (di-handle pemanggil). */
    public boolean canDeleteCustomer() { return isAdmin(); }

    /** AJUKAN koreksi "Galon Dipinjam" (perlu persetujuan email laporan / diterima otomatis 24 jam):
     *  Staf, SPV, Marketing. Admin tak perlu — ia mengoreksi langsung. */
    public boolean canRequestPinjamCorrection() { return isStaf() || isSpv() || isMarketing(); }

    /** Edit TERBATAS transaksi (staf operator di konter): hanya metode pembayaran (JUAL) & jumlah
     *  galon pada transaksi KEMBALI — memperbaiki salah input tanpa bisa mengubah nominal/omzet.
     *  Staf, SPV, Admin (operasional konter); BUKAN Marketing (tak menangani transaksi) / Viewer. */
    public boolean canEditTransactionLimited() { return isStaf() || isSpv() || isAdmin(); }

    /** Layar "Pencapaian Penjualan" (rekap penjualan SE-CABANG, hidup dari server): Admin &
     *  Marketing — peran yang memang bertugas memantau capaian tim. Staf/SPV/Viewer tidak: mereka
     *  hanya perlu antrian & transaksinya sendiri, dan layar ini memuat omzet seluruh cabang. */
    public boolean canViewSalesAchievement() { return isAdmin() || isMarketing() || isStaf(); }

    /** Laporan → "📈 Tren Penjualan" (omzet se-cabang dari server): Admin, SPV, Marketing. */
    public boolean canViewSalesTrend() { return isAdmin() || isSpv() || isMarketing(); }

    /** Layar "Rekor Pengiriman" (hari &amp; bulan terbaik tiap perangkat): Staf, SPV, dan Admin.
     *  Beda dari {@link #canViewSalesAchievement()} yang menutup pintu bagi Staf — layar itu memuat
     *  OMZET se-cabang, sedangkan yang ini cuma hitungan order selesai, dan justru kurirlah yang
     *  paling berkepentingan melihat rekornya sendiri. Marketing/Viewer tak mengantar. */
    public boolean canViewDeliveryRecord() { return isStaf() || isSpv() || isAdmin(); }

    /** Layar "Chat WhatsApp" (inbox semua akun WA cabang lewat Bridge): Admin, Marketing, SPV.
     *  Server memeriksa aturan yang sama dari tabel staff (WaInboxController::ROLES). */
    public boolean canUseWaChat() { return isAdmin() || isMarketing() || isSpv() || isStaf(); }

    /** @deprecated pakai {@link #canGiveFree()} — dipertahankan untuk pemanggil lama. */
    public boolean canPromote() { return canGiveFree(); }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    /** Dipakai Spinner di layar login. */
    @Override
    public String toString() { return name != null ? name : "?"; }
}
