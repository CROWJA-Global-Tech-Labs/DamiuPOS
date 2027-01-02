package com.crowja.damiupos.util;

import java.util.Locale;

/** Aturan tampilan tab Konsumen Aktif di HP. Angkanya dari server ({@code /api/admin/active-customers}); di sini hanya kata-katanya. */
public final class ActiveCustomersRules {

    public static final String[] GRANS = {"hari", "minggu", "bulan", "tahun"};
    public static final String DEFAULT_GRAN = "bulan";

    private ActiveCustomersRules() {
    }

    public static String granLabel(String gran) {
        switch (gran) {
            case "hari": return "Harian";
            case "minggu": return "Mingguan";
            case "tahun": return "Tahunan";
            default: return "Bulanan";
        }
    }

    public static String unit(String gran) {
        return "minggu".equals(gran) ? "pekan" : gran;
    }

    /** "bulan sebelumnya" */
    public static String before(String gran) {
        return "hari".equals(gran) ? "hari sebelumnya" : unit(gran) + " sebelumnya";
    }

    /** Arti tiap bagian, sama dengan halaman web. */
    public static String info(String segment, String gran, boolean running) {
        switch (segment) {
            case "baru": return "Pertama kali membeli";
            case "lama": return "Sudah pernah membeli sebelumnya";
            case "bertahan": return "Membeli juga " + before(gran);
            case "kembali": return "Pernah berhenti, membeli lagi";
            default: return "Membeli " + before(gran) + (running ? ", belum membeli lagi" : ", tidak membeli lagi");
        }
    }

    /** "▲ 18 dari 519"; pembanding kosong = "". */
    public static String delta(Integer now, Integer prev) {
        if (now == null || prev == null) return "";
        int d = now - prev;
        return (d == 0 ? "Tetap" : (d > 0 ? "▲ " : "▼ ") + num(Math.abs(d))) + " dari " + num(prev);
    }

    public static String num(double v) {
        return String.format(Locale.US, "%,d", Math.round(v)).replace(',', '.');
    }

    /** Satu angka di belakang koma, tanpa ",0". */
    public static String dec(double v) {
        double r = Math.round(v * 10) / 10.0;
        return r == Math.rint(r) ? num(r) : String.format(Locale.US, "%.1f", r).replace('.', ',');
    }

    public static String rp(double v) {
        return "Rp " + num(v);
    }
}
