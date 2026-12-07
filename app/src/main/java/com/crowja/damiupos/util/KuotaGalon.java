package com.crowja.damiupos.util;

/**
 * Teks kuota galon selesai hari ini untuk Antrean Saya. Kuotanya diatur web per staf (Karyawan → Kuota Galon
 * Selesai per Hari); begitu tercapai, server tak lagi menugaskan order OTOMATIS ke HP ini. Ambil Alih manual tetap bisa.
 */
public final class KuotaGalon {
    private KuotaGalon() {}

    /** quota &lt; 0 = tanpa batas → "" (baris disembunyikan). */
    public static String line(int quota, int done) {
        if (quota < 0) return "";
        int d = Math.max(0, done);
        if (d >= quota) {
            return "✅ Kuota galon hari ini tercapai (" + d + "/" + quota + "). "
                    + "HP ini tidak menerima antaran otomatis lagi; Ambil Alih manual tetap bisa.";
        }
        return "🎯 Kuota galon hari ini: " + d + "/" + quota + " (sisa " + (quota - d) + " galon)";
    }

    public static boolean full(int quota, int done) {
        return quota >= 0 && done >= quota;
    }
}
