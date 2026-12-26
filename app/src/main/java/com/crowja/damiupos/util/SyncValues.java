package com.crowja.damiupos.util;

import java.math.BigDecimal;

/** Aturan murni (tanpa Android) untuk nilai yang lewat sinkron — dipakai SyncEngine & pemulihan cadangan. */
public final class SyncValues {

    /**
     * Kursor tarik sesudah server menjawab "kept_server" (versi HP kalah): mundur ke {@code keptUpdatedAt} supaya
     * baris versi server itu ditarik ulang. Tanpa ini HP menandai barisnya terkirim tapi tetap menyimpan versi yang
     * kalah selamanya. Null = tak perlu diubah (kursor belum melewatinya, atau nilainya tak ada).
     */
    public static String rewindCursor(String cursor, String keptUpdatedAt) {
        if (cursor == null || cursor.isEmpty() || keptUpdatedAt == null || keptUpdatedAt.isEmpty()) return null;
        int bar = cursor.indexOf('|');
        String at = bar >= 0 ? cursor.substring(0, bar) : cursor;
        return at.compareTo(keptUpdatedAt) >= 0 ? keptUpdatedAt : null;
    }

    private SyncValues() {}

    /** Batas panjang Catatan Order di form web (validasi max:500). */
    public static final int ORDER_NOTE_MAX = 500;

    /**
     * Teks persis sebuah nilai REAL untuk dikirim/disalin. {@code Cursor.getString()} pada kolom REAL
     * memformat dengan "%g" (6 angka penting): 1.234.567 jadi "1.23457e+06" dan bujur 110,412345 jadi
     * "110.412" — jadi kolom REAL harus dibaca sebagai double lalu ditulis lewat sini.
     */
    public static String realText(double d) {
        if (Double.isNaN(d) || Double.isInfinite(d)) return "0";
        if (d == Math.rint(d) && Math.abs(d) < 9.0e15) return Long.toString((long) d);
        return new BigDecimal(Double.toString(d)).toPlainString();
    }

    /**
     * Catatan Order yang disimpan saat PERTAMA kali kolom itu ikut sinkron. Sebelumnya catatan HP dan
     * catatan web tak pernah saling terkirim, jadi keduanya bisa berisi dan berbeda; tak ada stempel
     * yang bisa menentukan mana yang lebih baru, maka tak satu pun dibuang: yang kosong mengikuti yang
     * berisi, yang sudah termuat di lainnya tak digandakan, selebihnya digabung (catatan web dulu).
     * Gabungan yang melewati batas form web → catatan web dipertahankan.
     */
    public static String seedOrderNote(String server, String local) {
        String s = server == null ? "" : server.trim();
        String l = local == null ? "" : local.trim();
        if (l.isEmpty()) return s;
        if (s.isEmpty()) return l;
        String sl = s.toLowerCase(java.util.Locale.ROOT);
        String ll = l.toLowerCase(java.util.Locale.ROOT);
        if (sl.contains(ll)) return s;
        if (ll.contains(sl)) return l;
        String merged = s + "\n" + l;
        return merged.length() > ORDER_NOTE_MAX ? s : merged;
    }
}
