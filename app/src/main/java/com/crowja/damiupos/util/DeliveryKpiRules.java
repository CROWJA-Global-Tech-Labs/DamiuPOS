package com.crowja.damiupos.util;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Aturan tampilan "📊 KPI Pengiriman" (Admin) — Java murni supaya bisa diuji di JVM.
 *
 * <p>Semua angka dihitung SERVER ({@code /api/admin/delivery-kpi}, DAMIU
 * docs/API_HP_KPI_PENGIRIMAN.md); kelas ini hanya memformat dan mewarnai, sama dengan halaman web.
 * Nilai null (tak bisa dihitung) selalu tampil "—", bukan 0.
 */
public final class DeliveryKpiRules {

    public static final String DASH = "—";

    /** Chip rentang: {kode preset server, label}. */
    public static final String[][] PRESETS = {
            {"week_prev", "Pekan lalu"},
            {"week", "Pekan ini"},
            {"month", "Bulan ini"},
            {"last_month", "Bulan lalu"},
    };
    public static final String DEFAULT_PRESET = "week_prev";
    public static final String CUSTOM = "custom";

    /** Ambang bawaan bila server tak mengirim {@code targets}/{@code warn}. */
    public static final double TARGET_MEDIAN_MINUTES = 120, TARGET_FAST_PCT = 60,
            TARGET_PRIORITY_PCT = 10, TARGET_RUN_PCT = 80;
    public static final double WARN_MEDIAN_MINUTES = 180, WARN_FAST_PCT = 40,
            WARN_PRIORITY_PCT = 20, WARN_RUN_PCT = 50;

    /** Hijau = target tercapai, kuning = dekat, merah = jauh, NONE = tak ada angka. */
    public enum Tone { GOOD, WARN, BAD, NONE }

    private static final String[] DAYS = {"Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"};
    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"};

    private DeliveryKpiRules() {
    }

    // ------------------------------------------------------------------ warna

    /** Makin kecil makin baik (median waktu antar, % prioritas). */
    public static Tone lowerIsBetter(Double v, double good, double warn) {
        if (v == null) return Tone.NONE;
        return v <= good ? Tone.GOOD : v <= warn ? Tone.WARN : Tone.BAD;
    }

    /** Makin besar makin baik (% selesai cepat, % Jalankan). */
    public static Tone higherIsBetter(Double v, double good, double warn) {
        if (v == null) return Tone.NONE;
        return v >= good ? Tone.GOOD : v >= warn ? Tone.WARN : Tone.BAD;
    }

    // ------------------------------------------------------------------ angka

    public static String num(Double v, int decimals) {
        return v == null ? DASH : FuelRules.num(v, decimals);
    }

    public static String pct(Double v) {
        return v == null ? DASH : FuelRules.num(v, 0) + "%";
    }

    public static String rp(Double v) {
        return v == null ? DASH : "Rp" + FuelRules.num(v, 0);
    }

    /** Menit → "1 j 40 m" / "45 m". */
    public static String duration(Double minutes) {
        if (minutes == null) return DASH;
        long m = Math.round(minutes);
        return m >= 60 ? (m / 60) + " j " + (m % 60) + " m" : m + " m";
    }

    /** "12,50 L"; "—" bila null. */
    public static String liters(Double v) {
        return v == null ? DASH : FuelRules.num(v, 2) + " L";
    }

    // ------------------------------------------------------------------ tanggal

    /** "2026-12-07" → "7 Des"; teks aslinya bila bukan tanggal. */
    public static String shortDate(String ymd) {
        LocalDate d = parseDay(ymd);
        if (d == null) return ymd == null || ymd.isEmpty() ? DASH : ymd;
        return d.getDayOfMonth() + " " + MONTHS[d.getMonthValue() - 1];
    }

    /** "2026-12-07" → "Sen, 7 Des 2026". */
    public static String longDate(String ymd) {
        LocalDate d = parseDay(ymd);
        if (d == null) return ymd == null || ymd.isEmpty() ? DASH : ymd;
        return DAYS[d.getDayOfWeek().getValue() - 1] + ", " + shortDate(ymd) + " " + d.getYear();
    }

    private static LocalDate parseDay(String ymd) {
        if (ymd == null) return null;
        try {
            return LocalDate.parse(ymd);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ permintaan & galat

    /** Kunci cache per rentang: preset, atau "custom:awal..akhir". */
    public static String rangeKey(String preset, String start, String end) {
        return CUSTOM.equals(preset) ? CUSTOM + ":" + start + ".." + end : preset;
    }

    /** Server menolak orang ini: angka tersimpan tak boleh ditampilkan lagi. */
    public static boolean isDenied(int code) {
        return code == 401 || code == 403;
    }

    public static String errorMessage(int code, String serverMessage) {
        if (code == 404) return "Server belum diperbarui, KPI Pengiriman belum tersedia.";
        if (serverMessage != null && !serverMessage.trim().isEmpty()) return serverMessage.trim();
        return "Ditolak server (kode " + code + ").";
    }
}
