package com.crowja.damiupos.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One line item within a transaction (product + qty + price). */
public class TransactionItem {
    /** Penanda baris botol galon yang dibeli (bukan air) — kontrak server: BottleLine::KIND. */
    public static final String KIND_BOTOL = "BOTOL";
    /** Nama baris botol galon. */
    public static final String NAME_BOTOL = "Botol Galon";

    public long productId;
    public String productName;
    public int jumlah;
    public double hargaPerGalon;
    /** Jenis baris: null = air (produk), "BOTOL" = botol galon yang dibeli. */
    public String kind;
    /** Baris hadiah (dari server) — tak pernah dianggap botol. */
    public boolean gift;

    public TransactionItem() {}

    public TransactionItem(long productId, String productName, int jumlah, double hargaPerGalon) {
        this.productId = productId;
        this.productName = productName;
        this.jumlah = jumlah;
        this.hargaPerGalon = hargaPerGalon;
    }

    /** Baris botol galon baru: {"kind":"BOTOL","name":"Botol Galon","qty":N,"price":P}. */
    public static TransactionItem bottle(int qty, double price) {
        TransactionItem it = new TransactionItem(0, NAME_BOTOL, qty, price);
        it.kind = KIND_BOTOL;
        return it;
    }

    public double getSubtotal() {
        return jumlah * hargaPerGalon;
    }

    /**
     * Baris ini botol galon yang dibeli? Dikenali dari kind ATAU namanya (beberapa penulis membangun ulang baris
     * tanpa kind) — sama dengan BottleLine::is di server. Baris hadiah tak pernah botol.
     */
    public boolean isBottle() {
        if (gift) return false;
        if (kind != null && KIND_BOTOL.equalsIgnoreCase(kind.trim())) return true;
        return isBottleName(productName);
    }

    /** Nama produk yang berarti botol galon ("Botol Galon", "Botol Galon Kosong", "Beli Botol Galon"). */
    public static boolean isBottleName(String name) {
        if (name == null) return false;
        String n = name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        return n.equals("botol galon") || n.equals("botol galon kosong") || n.equals("beli botol galon");
    }

    private static final java.util.regex.Pattern FREE_SUFFIX =
            java.util.regex.Pattern.compile("\\s*\\((?:bonus|gratis)\\)\\s*$", java.util.regex.Pattern.CASE_INSENSITIVE);

    /**
     * Baris gratis "Beli N Gratis 1" buatan HP ("Aqua (Bonus)", Rp0): tak dihitung ke jumlah_galon. Baris hadiah
     * (gift) tak termasuk — ia tetap galon. Cermin BottleLine::isFreeSuffix di server.
     */
    public boolean isFreeSuffix() {
        return !gift && hargaPerGalon <= 0 && productName != null && FREE_SUFFIX.matcher(productName).find();
    }

    /** Nama produk tanpa akhiran "(Bonus)"/"(Gratis)". */
    public String baseName() {
        return productName == null ? "" : FREE_SUFFIX.matcher(productName).replaceFirst("").trim();
    }

    /** Σ qty air (baris bukan botol). */
    public static int waterQty(List<TransactionItem> items) {
        int s = 0;
        if (items != null) for (TransactionItem it : items) if (it != null && !it.isBottle()) s += it.jumlah;
        return s;
    }

    /** Σ qty botol. */
    public static int bottleQty(List<TransactionItem> items) {
        int s = 0;
        if (items != null) for (TransactionItem it : items) if (it != null && it.isBottle()) s += it.jumlah;
        return s;
    }

    /** Σ qty × harga baris botol. */
    public static double bottleValue(List<TransactionItem> items) {
        double s = 0;
        if (items != null) for (TransactionItem it : items) if (it != null && it.isBottle()) s += it.getSubtotal();
        return s;
    }

    /** Harga satuan botol (baris botol pertama ber-qty), 0 bila tak ada. */
    public static double bottleUnitPrice(List<TransactionItem> items) {
        if (items != null) for (TransactionItem it : items) {
            if (it != null && it.isBottle() && it.jumlah > 0) return it.hargaPerGalon;
        }
        return 0;
    }

    /** Semua baris ber-qty adalah botol (pesanan botol saja)? */
    public static boolean onlyBottles(List<TransactionItem> items) {
        boolean any = false;
        if (items != null) for (TransactionItem it : items) {
            if (it == null || it.jumlah <= 0) continue;
            if (!it.isBottle()) return false;
            any = true;
        }
        return any;
    }

    /**
     * Kepemilikan tersimpan untuk keranjang ber-botol — cermin BottleLine::deriveOnSave server: botol saja
     * atau botol ≥ air → BELI (Botol Sendiri tetap bila ada air); botol &lt; air dengan BELI → PINJAM. "Di Beli"
     * tanpa satu botol pun bukan pembelian botol → PINJAM.
     */
    public static String deriveOwnership(String ownership, int water, int bottles) {
        if (bottles <= 0) {
            return Transaction.OWNERSHIP_BELI.equals(ownership) ? Transaction.OWNERSHIP_PINJAM : ownership;
        }
        if (water <= 0 || bottles >= water) {
            return Transaction.OWNERSHIP_BAWA_SENDIRI.equals(ownership) && water > 0
                    ? ownership : Transaction.OWNERSHIP_BELI;
        }
        return Transaction.OWNERSHIP_BELI.equals(ownership) ? Transaction.OWNERSHIP_PINJAM : ownership;
    }

    /** Baris air saja (tanpa botol). */
    public static List<TransactionItem> waterItems(List<TransactionItem> items) {
        List<TransactionItem> out = new ArrayList<>();
        if (items != null) for (TransactionItem it : items) if (it != null && !it.isBottle()) out.add(it);
        return out;
    }

    /** Baris botol saja. */
    public static List<TransactionItem> bottleItems(List<TransactionItem> items) {
        List<TransactionItem> out = new ArrayList<>();
        if (items != null) for (TransactionItem it : items) if (it != null && it.isBottle()) out.add(it);
        return out;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        if (kind != null && !kind.isEmpty()) o.put("kind", kind);
        o.put("pid", productId);
        o.put("name", productName != null ? productName : "");
        o.put("qty", jumlah);
        o.put("price", hargaPerGalon);
        if (gift) o.put("gift", true);
        return o;
    }

    public static TransactionItem fromJson(JSONObject o) {
        TransactionItem it = new TransactionItem();
        it.productId = o.optLong("pid", 0);
        it.productName = o.optString("name", "");
        it.jumlah = o.optInt("qty", 0);
        it.hargaPerGalon = o.optDouble("price", 0);
        String k = o.optString("kind", "");
        it.kind = k.isEmpty() ? null : k;
        it.gift = o.optBoolean("gift", false);
        return it;
    }

    public static String listToJson(List<TransactionItem> items) {
        if (items == null || items.isEmpty()) return null;
        try {
            JSONArray arr = new JSONArray();
            for (TransactionItem it : items) arr.put(it.toJson());
            return arr.toString();
        } catch (JSONException e) {
            return null;
        }
    }

    public static List<TransactionItem> listFromJson(String json) {
        List<TransactionItem> list = new ArrayList<>();
        if (json == null || json.isEmpty()) return list;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                list.add(fromJson(arr.getJSONObject(i)));
            }
        } catch (JSONException ignored) {}
        return list;
    }
}
