package com.crowja.damiupos.util;

import java.util.List;

/**
 * Tulisan baris armada di layar "Pilih armada", termasuk 👍 saran kendaraan dari server. MURNI (diuji JVM). Hanya saran: tidak
 * mencentang, mengurutkan, atau menahan apa pun.
 */
public final class ArmadaAdvice {

    private ArmadaAdvice() {}

    /** Armada yang disarankan, atau 0 kalau ia tidak ada di daftar yang tampil (tak ada yang bisa ditandai). */
    public static long shownId(long advisedId, long[] listIds) {
        for (long id : listIds) if (id > 0 && id == advisedId) return id;
        return 0L;
    }

    /** "👍 Disarankan. Cukup untuk muatan pagi ini." */
    public static String line(String reason) {
        return "👍 Disarankan" + (reason == null || reason.trim().isEmpty() ? "" : ". " + reason.trim());
    }

    /**
     * @param reason alasan saran untuk armada INI; null = tidak disarankan. Baris "Dipakai" diganti sarannya: pemakai yang masih
     *               tercatat di sana HP yang orangnya libur atau sudah pulang, dan server sudah memastikan kendaraannya bebas.
     */
    public static String label(String name, int capacity, boolean current, boolean shared, List<String> usedBy, String reason) {
        StringBuilder sb = new StringBuilder();
        if (current) sb.append("✓ ");
        sb.append(name).append(" · ").append(capacity).append(" galon");
        if (shared) sb.append(" · 🤝 bisa kirim bersama");
        if (reason != null) {
            sb.append('\n').append(line(reason));
        } else if (!usedBy.isEmpty()) {
            sb.append("\nDipakai: ");
            for (int i = 0; i < usedBy.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(usedBy.get(i));
            }
        }
        return sb.toString();
    }
}
