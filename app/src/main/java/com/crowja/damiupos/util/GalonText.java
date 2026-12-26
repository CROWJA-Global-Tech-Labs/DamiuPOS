package com.crowja.damiupos.util;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Teks angka galon di HP. Bentuknya sama dengan web ({@code StaffGalon::fmt}): 1.141,5 — bukan 1.141. */
public final class GalonText {

    private GalonText() {
    }

    /** Ribuan bertitik, desimal hanya bila ada (kirim bersama membagi galon jadi ,5), maksimal 2 angka. */
    public static String num(double v) {
        DecimalFormatSymbols s = new DecimalFormatSymbols(Locale.US);
        s.setGroupingSeparator('.');
        s.setDecimalSeparator(',');
        DecimalFormat f = new DecimalFormat("#,##0.##", s);
        f.setRoundingMode(RoundingMode.HALF_UP);
        return f.format(v);
    }

    /**
     * Keterangan "diantar telat" di bawah galon terjual, atau "" bila tak ada. Galonnya SUDAH termasuk di
     * angka terjual, jadi kalimatnya menegaskan itu dan tak pernah memakai tanda minus.
     *
     * @param noPoints poin karyawan ini dicabut untuk pesanan telat; null = tak berlaku (total / tanpa karyawan)
     */
    public static String late(double late, Boolean noPoints) {
        if (late <= 0) return "";
        String tail = noPoints == null ? "" : noPoints ? ", tanpa poin" : ", poin tetap";
        return "⏰ " + num(late) + " galon diantar telat (tetap terhitung terjual" + tail + ")";
    }
}
