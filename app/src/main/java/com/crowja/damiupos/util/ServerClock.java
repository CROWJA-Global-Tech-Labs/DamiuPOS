package com.crowja.damiupos.util;

/**
 * Jam untuk stempel {@code edited_at} (kunci "yang terakhir diubah menang" di server).
 *
 * <p>Jam HP yang melenceng merusak kunci itu: jam terlalu lambat membuat suntingan staf selalu kalah dari versi
 * server, jam terlalu cepat membuat versi HP mengalahkan suntingan web yang lebih baru. Tiap sinkron membawa
 * {@code server_time}; selisihnya diikat ke waktu-sejak-menyala perangkat, jadi tetap benar walau jam HP
 * dibetulkan sesudahnya. Hanya di memori: sebelum sinkron pertama, jam HP dipakai apa adanya.
 */
public final class ServerClock {

    private ServerClock() {}

    /** Selisih sekecil ini (termasuk lama perjalanan respons) dianggap sama. */
    static final long TOLERANCE_MS = 120_000L;
    private static final long HOUR_MS = 3_600_000L;

    /** {waktu server, waktu-sejak-menyala saat itu}. */
    private static volatile long[] anchor;

    /** Catat {@code server_time} sebuah respons. Nilai kosong / tak terurai diabaikan. */
    public static void sync(String serverTime, long elapsedMs) {
        long ms = Ts.millis(serverTime);
        if (ms != Long.MAX_VALUE) anchor = new long[]{ms, elapsedMs};
    }

    /** Waktu sekarang untuk stempel edited_at. */
    public static long now(long wallMs, long elapsedMs) {
        long[] a = anchor;
        return a == null ? wallMs : pick(wallMs, a[0] + (elapsedMs - a[1]));
    }

    /**
     * Pakai jam server hanya bila jam HP jelas melenceng. Selisih pas 1–2 jam = HP di zona waktu lain
     * (WIB/WITA/WIT), bukan jam yang salah: server_time tak membawa zona, jadi jam HP dipertahankan.
     */
    static long pick(long wallMs, long serverMs) {
        long diff = Math.abs(serverMs - wallMs);
        if (diff <= TOLERANCE_MS) return wallMs;
        long hours = Math.round(diff / (double) HOUR_MS);
        if (hours >= 1 && hours <= 2 && Math.abs(diff - hours * HOUR_MS) <= TOLERANCE_MS) return wallMs;
        return serverMs;
    }
}
