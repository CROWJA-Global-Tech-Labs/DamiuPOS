package com.crowja.damiupos.checkout;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Penanda catatan potongan SALDO CASHBACK: "[CASHBACK Rp 12.000]". Transaksi lama (dan HP versi
 * lama) masih menulis "[REFUND Rp 12.000]" — pembaca & penyaring di sini menerima KEDUANYA.
 * Cermin penanda yang sama di web.
 */
public final class CashbackMarker {

    private CashbackMarker() {}

    /** Kata penanda baru (ditulis) dan lama (hanya dibaca). */
    public static final String TAG = "CASHBACK";
    public static final String LEGACY_TAG = "REFUND";

    /** Alternasi regex untuk penyaring "[(... | CASHBACK | REFUND ...)]". */
    public static final String TAG_ALTERNATION = TAG + "|" + LEGACY_TAG;

    private static final Pattern AMOUNT = Pattern.compile("\\[(?:" + TAG_ALTERNATION + ") Rp ([0-9.]+)\\]");

    /** Awal penanda yang ditulis — harfiah supaya SyncParityTest web bisa mencocokkannya. */
    public static final String WRITE_PREFIX = "[CASHBACK Rp ";

    /** Penanda untuk ditulis ke catatan transaksi baru. */
    public static String format(double amount) {
        NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
        return WRITE_PREFIX + nf.format(Math.round(amount)) + "]";
    }

    /** Nominal penanda cashback (baru atau lama) di catatan; 0 bila tak ada. */
    public static double parse(String catatan) {
        if (catatan == null) return 0;
        Matcher m = AMOUNT.matcher(catatan);
        if (!m.find()) return 0;
        try {
            return Double.parseDouble(m.group(1).replace(".", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
