package com.crowja.damiupos.util;

/**
 * Aturan tampilan "🧮 Monitor Setoran" (Admin) — Java murni supaya bisa diuji di JVM.
 *
 * <p>Semua angka (seharusnya, disetor, selisih, status, berubah, dobel) dihitung SERVER
 * ({@code /api/admin/deposits}, DAMIU docs/API_HP_SETORAN.md) dalam rupiah bulat. HP sengaja tidak
 * berhitung apa pun sendiri supaya angka di HP dan di web tak pernah berbeda; kelas ini hanya
 * memformat uang, tanggal, label, dan warna status — warnanya sama dengan halaman web.
 *
 * <p>Format angka memakai pemisah ribuan "." manual (bukan {@code NumberFormat}) supaya hasilnya
 * tidak bergantung pada locale perangkat.
 */
public final class DepositMonitorRules {

    public static final String PAS = "pas", KURANG = "kurang", LEBIH = "lebih";

    /** Warna "berubah sesudah dicatat" (biru) dan "kemungkinan dobel" (ungu), sama dengan web. */
    public static final int DRIFT_FG = 0xFF1D4ED8, DRIFT_BG = 0xFFEFF6FF, DUP_FG = 0xFF6D28D9, DUP_BG = 0xFFF5F3FF;
    public static final int SLATE_FG = 0xFF475569, SLATE_BG = 0xFFF1F5F9;

    /** Chip rentang di layar HP: {kode preset server, label}. "custom" = 📅 Pilih tanggal. */
    public static final String[][] PRESETS = {
            {"today", "Hari ini"},
            {"yesterday", "Kemarin"},
            {"week", "Pekan ini"},
            {"month", "Bulan ini"},
            {"last_month", "Bulan lalu"},
            {"last_3m", "3 Bulan Terakhir"},
            {"all", "Sepanjang waktu"},
    };
    public static final String DEFAULT_PRESET = "month";

    /** Chip status (pilih satu): kode yang dikirim sebagai {@code status=}. */
    public static final String[] STATUS_FILTERS = {"semua", "bermasalah", "kurang", "lebih", "berubah", "dobel"};
    public static final String DEFAULT_STATUS = "semua";

    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"};

    private DepositMonitorRules() {
    }

    // ------------------------------------------------------------------ uang

    /** "Rp1.250.000", "-Rp5.000", "Rp0" — tanpa spasi, seperti web dan DepositDialog. */
    public static String rp(long v) {
        return v < 0 ? "-Rp" + group(v) : "Rp" + group(v);
    }

    /** Selisih dengan tanda eksplisit: "+Rp5.000", "-Rp5.000", "Rp0". */
    public static String signedRp(long v) {
        if (v > 0) return "+Rp" + group(v);
        if (v < 0) return "-Rp" + group(v);
        return "Rp0";
    }

    /** Nilai mutlak dengan pemisah ribuan ".". */
    static String group(long v) {
        String digits = Long.toString(v);
        if (digits.startsWith("-")) digits = digits.substring(1);
        StringBuilder sb = new StringBuilder(digits.length() + digits.length() / 3);
        int lead = digits.length() % 3;
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (i - lead) % 3 == 0) sb.append('.');
            sb.append(digits.charAt(i));
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ status & warna

    public static String statusLabel(String code) {
        if (PAS.equals(code)) return "Pas";
        if (KURANG.equals(code)) return "Kurang";
        if (LEBIH.equals(code)) return "Lebih";
        return "—";
    }

    public static int statusFg(String code) {
        if (PAS.equals(code)) return 0xFF047857;
        if (KURANG.equals(code)) return 0xFFB91C1C;
        if (LEBIH.equals(code)) return 0xFFB45309;
        return SLATE_FG;
    }

    public static int statusBg(String code) {
        if (PAS.equals(code)) return 0xFFECFDF5;
        if (KURANG.equals(code)) return 0xFFFEF2F2;
        if (LEBIH.equals(code)) return 0xFFFFFBEB;
        return SLATE_BG;
    }

    /** Warna total selisih: merah bila kurang dari −toleransi, kuning bila lebih, hijau bila pas. */
    public static String statusForDiff(long diff, long tolerance) {
        if (diff < -tolerance) return KURANG;
        if (diff > tolerance) return LEBIH;
        return PAS;
    }

    /** Tingkat belum-disetor / saldo selisih: ok slate, warn kuning, alert merah. */
    public static int levelFg(String level) {
        if ("warn".equals(level)) return 0xFFB45309;
        if ("alert".equals(level)) return 0xFFB91C1C;
        return SLATE_FG;
    }

    public static int levelBg(String level) {
        if ("warn".equals(level)) return 0xFFFFFBEB;
        if ("alert".equals(level)) return 0xFFFEF2F2;
        return SLATE_BG;
    }

    /** 0 "Hari ini", 1 "Kemarin", n "n hari lalu"; belum pernah setor → "Belum pernah setor". */
    public static String daysLabel(int days, boolean neverDeposited) {
        if (neverDeposited) return "Belum pernah setor";
        if (days <= 0) return "Hari ini";
        if (days == 1) return "Kemarin";
        return days + " hari lalu";
    }

    /** Lencana peringatan per perangkat; null bila tingkatnya ok. */
    public static String pendingBadge(String level, int days) {
        if (level == null || "ok".equals(level)) return null;
        return "⚠️ " + days + " hari belum setor";
    }

    /** Kolom "Seharusnya sekarang": "aturan lama" (legacy), "sama" (0), atau selisih bertanda. */
    public static String driftLabel(long drift, boolean legacy) {
        if (legacy) return "aturan lama";
        if (drift == 0) return "sama";
        return signedRp(drift);
    }

    // ------------------------------------------------------------------ filter

    public static String presetLabel(String preset) {
        if (preset == null) return "—";
        switch (preset) {
            case "today": return "Hari ini";
            case "yesterday": return "Kemarin";
            case "week": return "Pekan ini";
            case "week_prev": return "Pekan lalu";
            case "month": return "Bulan ini";
            case "last_month": return "Bulan lalu";
            case "last_3m": return "3 Bulan Terakhir";
            case "all": return "Sepanjang waktu";
            case "custom": return "Pilih tanggal";
            default: return "—";
        }
    }

    public static String statusFilterLabel(String f) {
        if (f == null) return "Semua";
        switch (f) {
            case "bermasalah": return "Bermasalah";
            case "pas": return "Pas";
            case "kurang": return "Kurang";
            case "lebih": return "Lebih";
            case "berubah": return "Berubah";
            case "dobel": return "Dobel";
            default: return "Semua";
        }
    }

    /** Filter bawaan (Bulan ini · Semua · semua perangkat) — hanya hasil ini yang disimpan untuk offline. */
    public static boolean isDefaultFilter(String preset, String status, String deviceUuid) {
        return DEFAULT_PRESET.equals(preset)
                && (status == null || DEFAULT_STATUS.equals(status))
                && (deviceUuid == null || deviceUuid.isEmpty());
    }

    public static boolean hasMore(int page, int lastPage) {
        return page < lastPage;
    }

    /**
     * Teks riwayat kosong. {@code periodCount} = {@code totals.count} (periode + filter perangkat, TANPA
     * filter status): ada setoran di periode tapi filter menyaringnya habis → sebut "pada periode ini".
     */
    public static String emptyHistoryText(boolean filtered, int periodCount) {
        if (!filtered) return "Belum ada setoran pada periode ini.";
        if (periodCount > 0) return "Tidak ada setoran yang cocok dengan filter ini pada periode ini.";
        return "Tidak ada setoran yang cocok dengan filter ini.";
    }

    /** "Selisih sampai Rp1.000 dianggap Pas." — sama di Monitor Setoran dan kartu Setoran di Laporan. */
    public static String toleranceNote(long tolerance) {
        return "Selisih sampai " + rp(tolerance) + " dianggap Pas.";
    }

    /** "3 dari 17" untuk ubin Bermasalah. */
    public static String problemOf(int problems, int count) {
        return problems + " dari " + count;
    }

    // ------------------------------------------------------------------ alasan perubahan

    /**
     * Alasan informatif dari server ({@code amount} selalu 0): transaksi/pengeluaran diubah sesudah
     * setoran, atau bersih dibatasi Rp0. Nominalnya tidak ditampilkan — selisih uangnya (bila ada)
     * sudah masuk {@code lainnya}.
     */
    public static boolean isInfoReason(String code) {
        return "diubah_sesudah".equals(code) || "pengeluaran_diubah".equals(code) || "batas_nol".equals(code);
    }

    /** Nominal alasan ditampilkan hanya bila bukan alasan informatif dan tidak nol. */
    public static boolean showReasonAmount(String code, long amount) {
        return amount != 0 && !isInfoReason(code);
    }

    /**
     * Kotak "Perubahan sesudah setoran dicatat" tampil bila seharusnya benar-benar berubah, atau ada
     * {@code batas_nol} (sama dengan web). Alasan informatif lain saja (drift 0) tidak memunculkannya.
     */
    public static boolean showReasonsBox(long drift, String[] codes) {
        if (drift != 0) return true;
        if (codes == null) return false;
        for (String c : codes) {
            if ("batas_nol".equals(c)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ kartu Setoran di Laporan → Tren

    /** Kartu Setoran di Laporan hanya untuk Admin pada perangkat terhubung dengan akun staf tersinkron. */
    public static boolean canShowReportCard(boolean admin, boolean enrolled, String staffUuid) {
        return admin && enrolled && staffUuid != null && !staffUuid.trim().isEmpty();
    }

    /** Judul kartu: "🧮 Setoran 22 Okt – 28 Nov 2026". */
    public static String reportCardTitle(String start, String end) {
        return "🧮 Setoran " + rangeLabel(start, end);
    }

    /** Baris kecil per perangkat: "4 setoran · Seharusnya Rp1.912.000 · Disetor Rp2.405.000". */
    public static String deviceRowSub(int count, long expected, long amount) {
        return count + " setoran · Seharusnya " + rp(expected) + " · Disetor " + rp(amount);
    }

    /** Kunci rentang balasan setoran, supaya kartu hanya tampil untuk periode Tren yang sama. */
    public static String rangeKey(String start, String end) {
        if (!isDay(start) || !isDay(end)) return null;
        return start.substring(0, 10) + "|" + end.substring(0, 10);
    }

    /** "yyyy-MM-dd" yang sah (juga untuk extra Intent dari Laporan). */
    public static boolean isDay(String s) {
        return s != null && s.length() == 10 && ymd(s) != null;
    }

    /**
     * Kunci cache offline per cabang + staf Admin (uuid cabang; tanpa uuid → hash token perangkat),
     * supaya angka tersimpan hanya tampil ke Admin yang terakhir diterima server (seperti cache Tren).
     */
    public static String cacheKey(String branchUuid, String staffUuid, String token) {
        String base = branchUuid != null && !branchUuid.isEmpty() ? branchUuid
                : Integer.toHexString(token != null ? token.hashCode() : 0);
        return "last_" + base + "|" + (staffUuid != null ? staffUuid : "");
    }

    /** 401/403 dari server = Admin ini ditolak (peran dicabut / staf nonaktif / tak terdaftar): buang cache. */
    public static boolean isDenied(int httpCode) {
        return httpCode == 401 || httpCode == 403;
    }

    // ------------------------------------------------------------------ catatan (sama dengan web)

    /** Subjudul kartu Setoran di Laporan — sama dengan kartu Setoran Tunai di Laporan web. */
    public static final String REPORT_CARD_SUBTITLE =
            "Yang seharusnya disetor dibanding setoran yang di-input, menurut tanggal setoran.";

    /** Catatan kaki kartu Laporan: kenapa angkanya bisa berbeda dari pendapatan Tren di atasnya. */
    public static final String REPORT_CARD_BASIS_NOTE = "Angka ini bisa berbeda dari pendapatan di atas: setoran "
            + "dihitung menurut tanggal setoran dan mencakup transaksi TUNAI perangkat sejak setoran sebelumnya, "
            + "ditambah pemasukan lain-lain TUNAI, dikurangi pengeluaran staf.";

    /** Keterangan "Belum disetor" total cabang (lepas dari filter) — sama dengan /setoran. */
    public static final String PENDING_ALL_NOTE = "saat ini, semua perangkat";

    /** "2 bermasalah" di baris perangkat (Kurang dan Lebih bisa saling menutup); null bila 0. */
    public static String problemNote(int problems) {
        return problems > 0 ? problems + " bermasalah" : null;
    }

    /** Judul daftar perangkat di kartu Laporan; saat terpotong, angkanya hanya dari 500 setoran terbaru. */
    public static String byDeviceHeading(boolean truncated) {
        return truncated ? "Per perangkat · dari 500 setoran terbaru" : "Per perangkat";
    }

    // ------------------------------------------------------------------ galat

    /**
     * Pesan galat untuk layar. {@code httpCode} 0 = jaringan/HP (tak ada balasan server).
     * Pesan server dipakai apa adanya (mis. teks gerbang 403 "Monitor Setoran hanya untuk Admin.").
     */
    public static String errorMessage(int httpCode, String serverMessage) {
        if (httpCode == 0) return "Gagal memuat setoran — periksa koneksi internet.";
        if (serverMessage != null && !serverMessage.trim().isEmpty()) return serverMessage.trim();
        if (httpCode == 404) return "Fitur ini belum tersedia di server.";
        if (httpCode == 429) return "Terlalu banyak permintaan. Coba lagi sebentar.";
        return "Ditolak server (kode " + httpCode + ").";
    }

    /**
     * Pesan server yang layak tampil: hanya dari amplop Monitor Setoran ({@code {ok:false,message}})
     * atau validasi 422. Pesan lain (404 rute belum ada, 401 "Unauthenticated.") berbahasa Inggris
     * dari Laravel → null, supaya {@link #errorMessage} memakai teks Indonesia.
     */
    public static String usableServerMessage(int httpCode, String serverMessage, boolean hasOkEnvelope) {
        if (serverMessage == null) return null;
        return hasOkEnvelope || httpCode == 422 ? serverMessage : null;
    }

    // ------------------------------------------------------------------ tanggal

    /** "2026-11-17" (atau stempel berawalan tanggal) → "17 Nov 2026"; teks lain dikembalikan apa adanya. */
    public static String dayLabel(String ymd) {
        int[] d = ymd(ymd);
        if (d == null) return ymd == null ? "" : ymd;
        return d[2] + " " + MONTHS[d[1] - 1] + " " + d[0];
    }

    /**
     * Stempel server "2026-11-21T12:13:05+07:00" / "2026-11-21 12:13:05" → "21 Nov 12:13". Jamnya
     * dibaca apa adanya (server sudah mengirim waktu Asia/Jakarta), tidak dikonversi zona HP.
     */
    public static String stampLabel(String stamp) {
        int[] d = ymd(stamp);
        if (d == null) return stamp == null ? "" : stamp;
        String hm = hm(stamp);
        return d[2] + " " + MONTHS[d[1] - 1] + (hm != null ? " " + hm : "");
    }

    /** Seperti {@link #stampLabel} tapi dengan tahun: "21 Nov 2026 12:13". */
    public static String stampLabelLong(String stamp) {
        int[] d = ymd(stamp);
        if (d == null) return stamp == null ? "" : stamp;
        String hm = hm(stamp);
        return d[2] + " " + MONTHS[d[1] - 1] + " " + d[0] + (hm != null ? " " + hm : "");
    }

    /** Rentang aktif: "1 Nov – 30 Nov 2026"; beda tahun "28 Des 2025 – 3 Jan 2026"; satu hari "29 Nov 2026". */
    public static String rangeLabel(String start, String end) {
        int[] s = ymd(start), e = ymd(end);
        if (s == null || e == null) return (start == null ? "" : start) + " – " + (end == null ? "" : end);
        if (s[0] == e[0] && s[1] == e[1] && s[2] == e[2]) return dayLabel(end);
        String left = s[2] + " " + MONTHS[s[1] - 1] + (s[0] != e[0] ? " " + s[0] : "");
        return left + " – " + dayLabel(end);
    }

    private static int[] ymd(String s) {
        if (s == null || s.length() < 10) return null;
        try {
            if (s.charAt(4) != '-' || s.charAt(7) != '-') return null;
            int y = Integer.parseInt(s.substring(0, 4));
            int m = Integer.parseInt(s.substring(5, 7));
            int d = Integer.parseInt(s.substring(8, 10));
            if (m < 1 || m > 12 || d < 1 || d > 31) return null;
            return new int[]{y, m, d};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String hm(String s) {
        if (s.length() < 16) return null;
        char sep = s.charAt(10);
        if ((sep != 'T' && sep != ' ') || s.charAt(13) != ':') return null;
        String h = s.substring(11, 13), m = s.substring(14, 16);
        for (char c : (h + m).toCharArray()) {
            if (c < '0' || c > '9') return null;
        }
        return h + ":" + m;
    }

    // ------------------------------------------------------------------ teks rincian

    /** "Tunai Rp… · Lain-lain Rp… · Pengeluaran staf -Rp…" — hanya bagian yang tidak nol. */
    public static String pendingParts(long tunai, long otherIncome, long expenses) {
        StringBuilder sb = new StringBuilder();
        if (tunai != 0) sb.append("Tunai ").append(rp(tunai));
        if (otherIncome != 0) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append("Lain-lain ").append(rp(otherIncome));
        }
        if (expenses != 0) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append("Pengeluaran staf ").append(rp(-Math.abs(expenses)));
        }
        return sb.length() > 0 ? sb.toString() : "Tunai " + rp(0);
    }

    /** Teks "Diantar perangkat lain" (sama dengan halaman web); null bila jumlahnya 0. */
    public static String handoffOut(int count, long total, String device) {
        if (count <= 0) return null;
        return count + " pesanan TUNAI buatan " + device + " diantar perangkat lain (" + rp(total)
                + ") — uangnya mungkin dipegang kurir lain.";
    }

    public static String handoffIn(int count, long total, String device) {
        if (count <= 0) return null;
        return count + " pesanan TUNAI buatan perangkat lain diantar " + device + " (" + rp(total)
                + ") — uangnya mungkin ikut disetor " + device + ".";
    }
}
