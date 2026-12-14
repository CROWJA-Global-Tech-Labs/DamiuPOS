package com.crowja.damiupos.util;

import java.util.TimeZone;

/**
 * Umur pesanan tanpa jam tutup, cermin {@code App\Support\LateDeliveryGuard::openMinutes} di server:
 * hanya waktu di antara jam buka dan jam tutup cabang yang dibandingkan dengan ambang warna/terlambat.
 * Sebelum {@link #configure} dipanggil (atau jam tutup &le; jam buka) seluruh waktu dihitung.
 */
public final class OpenHours {

    private static final long DAY = 86_400_000L;

    private static volatile long[] window = {0L, DAY};   // {jam buka sejak tengah malam, lama buka}

    private OpenHours() {
    }

    public static void configure(String openTime, String closeTime) {
        long open = parse(openTime, 8 * 3_600_000L);
        long length = parse(closeTime, 17 * 3_600_000L) - open;
        window = length > 0 ? new long[]{open, length} : new long[]{0L, DAY};
    }

    /** Milidetik jam buka di antara dua saat (epoch ms); 0 bila {@code to} tak sesudah {@code from}. */
    public static long between(long from, long to) {
        long[] w = window;
        return Math.max(0L, accumulated(to, w) - accumulated(from, w));
    }

    /** Umur {@code elapsedMs} yang berakhir pada {@code now}, tanpa jam tutup. Negatif (terjadwal) dibiarkan. */
    public static long age(long elapsedMs, long now) {
        return elapsedMs <= 0L ? elapsedMs : between(now - elapsedMs, now);
    }

    private static long accumulated(long t, long[] w) {
        long wall = t + TimeZone.getDefault().getOffset(t);
        return wall / DAY * w[1] + Math.min(Math.max(wall % DAY - w[0], 0L), w[1]);
    }

    private static long parse(String time, long fallback) {
        String[] p = time == null ? new String[0] : time.trim().split(":");
        if (p.length < 2) return fallback;
        try {
            int h = Integer.parseInt(p[0]);
            int m = Integer.parseInt(p[1]);
            return h >= 0 && h <= 23 && m >= 0 && m <= 59 ? (h * 60L + m) * 60_000L : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
