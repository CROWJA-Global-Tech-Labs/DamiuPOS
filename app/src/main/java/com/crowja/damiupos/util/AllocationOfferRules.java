package com.crowja.damiupos.util;

import java.util.List;
import java.util.Locale;

/**
 * Aturan MURNI (tanpa Android/org.json, bisa diuji JVM) untuk popup "Tanya dulu sebelum dialokasikan":
 * sisa waktu tawaran (maks 5 menit sejak dibuat server) dan teks kedua tahap popup.
 *
 * <p>Alurnya: perangkat bercentang "Tanya Dulu Sebelum Dialokasikan" (web → Perangkat) ditawari pesanan yang
 * hendak dialokasikan otomatis. Tahap 1 = "bersedia atau tidak" (hilang sendiri saat tawaran kedaluwarsa); Tidak →
 * server mencoba perangkat lain. Bersedia → tahap 2 = konfirmasi bahwa pesanan jadi tanggung jawab pemegang HP;
 * hanya "Ya" kedua yang dikirim ke server sebagai {@code accept=true, confirmed=true}.</p>
 */
public final class AllocationOfferRules {

    private AllocationOfferRules() {}

    /** Batas tampil bila server tak menyebut {@code expires_at} yang bisa diurai (cermin AllocationConsent::WINDOW_MINUTES). */
    public static final long WINDOW_MS = 5L * 60_000L;

    /** Sisa waktu dalam ms (≥ 0). {@code expiresAtMs <= 0} (tak terurai) → pakai {@link #WINDOW_MS} dari {@code shownAtMs}. */
    public static long msLeft(long expiresAtMs, long shownAtMs, long nowMs) {
        long end = expiresAtMs > 0 ? expiresAtMs : shownAtMs + WINDOW_MS;
        return Math.max(0L, end - nowMs);
    }

    public static boolean isExpired(long expiresAtMs, long shownAtMs, long nowMs) {
        return msLeft(expiresAtMs, shownAtMs, nowMs) <= 0L;
    }

    /** "4 mnt 30 dtk" / "45 dtk" / "habis". */
    public static String leftLabel(long msLeft) {
        if (msLeft <= 0L) return "habis";
        long s = (msLeft + 999L) / 1000L;
        long m = s / 60L;
        long r = s % 60L;
        if (m <= 0L) return r + " dtk";
        return m + " mnt " + (r < 10 ? "0" : "") + r + " dtk";
    }

    /** Isi popup tahap 1. {@code untilHm} = jam:menit batas jawab, {@code left} = {@link #leftLabel}. */
    public static String offerMessage(String customer, String address, List<String> itemLines,
                                      int galon, double total, String untilHm, String left) {
        StringBuilder sb = new StringBuilder();
        sb.append("Sistem hendak mengalokasikan pesanan berikut ke HP ini. Bersediakah Anda mengantarnya?\n\n");
        sb.append("👤 ").append(customer == null || customer.isEmpty() ? "Pelanggan" : customer).append('\n');
        if (address != null && !address.isEmpty()) sb.append("🏠 ").append(address).append('\n');
        if (itemLines != null && !itemLines.isEmpty()) {
            sb.append('\n');
            for (String l : itemLines) sb.append("• ").append(l).append('\n');
        }
        StringBuilder tail = new StringBuilder();
        if (galon > 0) tail.append(galon).append(" galon");
        if (total > 0) {
            if (tail.length() > 0) tail.append(" · ");
            tail.append("Rp ").append(String.format(Locale.US, "%,.0f", total).replace(',', '.'));
        }
        if (tail.length() > 0) sb.append('\n').append(tail).append('\n');
        sb.append("\n⏱ Jawab sebelum ").append(untilHm).append(" (").append(left).append(')');
        sb.append("\nTidak dijawab = pesanan ditawarkan ke perangkat lain.");
        return sb.toString();
    }

    /** Isi popup tahap 2 (konfirmasi tanggung jawab). */
    public static String confirmMessage(String customer) {
        String c = customer == null || customer.isEmpty() ? "pelanggan ini" : customer;
        return "Pesanan " + c + " akan DIALOKASIKAN kepada Anda, dan Anda bertanggung jawab mengantarnya sampai selesai."
                + "\n\nLanjutkan?";
    }
}
