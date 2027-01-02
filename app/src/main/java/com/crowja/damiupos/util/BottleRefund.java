package com.crowja.damiupos.util;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Galon beli yang masih bisa dikembalikan menurut server, tertua dulu. Hitungannya cermin BottleReturns di server. */
public final class BottleRefund {

    public final int available;
    private final int pending;
    private final int unpriced;
    private final double debt;
    private final int[] qty;
    private final double[] price;
    private final String[] date;

    public BottleRefund(int available, int pending, int unpriced, double debt, int[] qty, double[] price, String[] date) {
        this.available = available;
        this.pending = pending;
        this.unpriced = unpriced;
        this.debt = debt;
        this.qty = qty;
        this.price = price;
        this.date = date;
    }

    public static BottleRefund from(JSONObject o) {
        JSONArray lots = o.optJSONArray("lots");
        int n = lots == null ? 0 : lots.length();
        int[] qty = new int[n];
        double[] price = new double[n];
        String[] date = new String[n];
        for (int i = 0; i < n; i++) {
            JSONObject l = lots.optJSONObject(i);
            if (l == null) continue;
            qty[i] = l.optInt("qty");
            price[i] = l.optDouble("price", 0);
            date[i] = l.optString("tanggal", "");
        }
        return new BottleRefund(o.optInt("available"), o.optInt("pending"), o.optInt("unpriced"),
                o.optDouble("debt", 0), qty, price, date);
    }

    /** Harga => jumlah untuk n galon tertua. */
    private Map<Double, Integer> take(int n) {
        Map<Double, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < qty.length && n > 0; i++) {
            int t = Math.min(n, qty[i]);
            if (t < 1) continue;
            Integer have = out.get(price[i]);
            out.put(price[i], (have == null ? 0 : have) + t);
            n -= t;
        }
        return out;
    }

    public double amount(int n) {
        double sum = 0;
        for (Map.Entry<Double, Integer> e : take(n).entrySet()) sum += e.getKey() * e.getValue();
        return sum;
    }

    /** "2 × Rp40.000 + 1 × Rp45.000" */
    public String breakdown(int n) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Double, Integer> e : take(n).entrySet()) {
            if (sb.length() > 0) sb.append(" + ");
            sb.append(e.getValue()).append(" × ").append(rp(e.getKey()));
        }
        return sb.toString();
    }

    public String intro(String customerName) {
        StringBuilder sb = new StringBuilder(customerName)
                .append(" mengembalikan galon yang dulu dibeli. Uangnya sebesar harga saat membeli:\n");
        for (int i = 0; i < qty.length; i++) {
            sb.append("\n• ").append(tanggal(date[i])).append(": ").append(qty[i]).append(" × ").append(rp(price[i]));
        }
        if (unpriced > 0) {
            sb.append("\n\n").append(unpriced).append(" galon lain belum ada harganya. Minta admin mengisinya di web.");
        }
        if (pending > 0) sb.append("\n\n").append(pending).append(" galon lain sedang menunggu dijemput.");
        if (debt > 0) {
            sb.append("\n\nKonsumen ini masih punya hutang ").append(rp(debt)).append(". Uang galon tidak otomatis memotongnya.");
        }
        return sb.toString();
    }

    public String emptyMessage(String customerName) {
        if (unpriced > 0) {
            return unpriced + " galon yang dibeli " + customerName
                    + " belum ada harganya. Minta admin mengisi harganya di transaksi itu lewat web.";
        }
        if (pending > 0) return pending + " galon beli " + customerName + " sudah menunggu dijemput.";
        return "Belum ada pembelian galon yang tercatat untuk " + customerName
                + ". Galon pinjaman dikembalikan lewat Galon Kembali biasa.";
    }

    public static String rp(double n) {
        return "Rp" + String.format(Locale.US, "%,.0f", n).replace(',', '.');
    }

    /** "2026-12-30" → "30/12/2026" */
    private static String tanggal(String ymd) {
        String[] p = ymd == null ? new String[0] : ymd.split("-");
        return p.length == 3 ? p[2] + "/" + p[1] + "/" + p[0] : "—";
    }
}
