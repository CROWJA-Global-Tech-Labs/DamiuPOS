package com.crowja.damiupos.util;

import com.crowja.damiupos.DeliveryPlanner;
import com.crowja.damiupos.model.Transaction;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Hitungan MUATAN sebelum rit berangkat: lembar ▶ Jalankan Rit, dialog muatan Wilayah Khusus, dan dialog ⏰ Batas
 * Antar. MURNI (tanpa Android & org.json; diuji JUnit).
 *
 * <p>Muatan satu pesanan = {@code jumlah_galon}-nya, ambil galon saja = 0, sama dengan {@link DeliveryPlanner#plan}.
 */
public final class RunLoadLogic {

    private RunLoadLogic() {}

    // ------------------------------------------------------------------ galon

    public static int load(Transaction t) {
        return t == null || DeliveryPlanner.isPickupOnly(t) ? 0 : Math.max(0, t.getJumlahGalon());
    }

    public static int load(Collection<Transaction> stops) {
        int g = 0;
        for (Transaction t : stops) g += load(t);
        return g;
    }

    // ------------------------------------------------------------------ teks

    /** "7 pesanan · 24 dari 25 galon"; muatan kendaraan tak diketahui ({@code max <= 0}) = "7 pesanan · 24 galon". */
    public static String headline(int stops, int galon, int max) {
        return stops + " pesanan · " + galon + (max > 0 ? " dari " + max : "") + " galon";
    }

    /** "34/36 galon"; muatan kendaraan tak diketahui = "34 galon". */
    public static String meter(int galon, int max) {
        return galon + (max > 0 ? "/" + max : "") + " galon";
    }

    public static boolean over(int galon, int max) {
        return max > 0 && galon > max;
    }

    /** "⚠ Melebihi muatan 5 galon", atau "" bila masih muat. */
    public static String overLine(int galon, int max) {
        return over(galon, max) ? "⚠ Melebihi muatan " + (galon - max) + " galon" : "";
    }

    /** Kalimat di atas tombol ▶. {@code sales} = pesanan antar yang ikut: server mengabari paling banyak dua yang pertama. */
    public static String startNote(int sales) {
        String s = "Tekan saat galon sudah dimuat dan siap berangkat.";
        if (sales <= 0) return s;
        return s + (sales == 1 ? " Pelanggannya" : " Dua pelanggan pertama") + " langsung dikabari.";
    }

    // ------------------------------------------------------------------ memilih menurut jumlah per produk

    /** Satu pesanan dan galon yang dibutuhkannya per produk & jenis. Tanpa rincian produk = {@code need} kosong. */
    public static final class Row<T> {
        public final T order;
        public final Map<String, Integer> need;
        public final int galon;
        public final boolean pickup;

        public Row(T order, Map<String, Integer> need, int galon, boolean pickup) {
            this.order = order;
            this.need = need;
            this.galon = pickup ? 0 : Math.max(0, galon);
            this.pickup = pickup;
        }

        /** Isi muatannya sama (pesanannya belum diubah sejak dibaca)? */
        public boolean sameLoad(Row<T> o) {
            return o != null && this.pickup == o.pickup && this.galon == o.galon && this.need.equals(o.need);
        }
    }

    public static <T> int galon(Collection<Row<T>> rows) {
        int g = 0;
        for (Row<T> r : rows) g += r.galon;
        return g;
    }

    public static <T> int pickups(Collection<Row<T>> rows) {
        int n = 0;
        for (Row<T> r : rows) if (r.pickup) n++;
        return n;
    }

    /** Jumlah per produk & jenis, urutan kemunculan; ambil galon saja tak dihitung. */
    public static <T> LinkedHashMap<String, Integer> totals(Collection<Row<T>> rows) {
        LinkedHashMap<String, Integer> out = new LinkedHashMap<>();
        for (Row<T> r : rows) {
            if (r.pickup) continue;
            for (Map.Entry<String, Integer> n : r.need.entrySet()) {
                Integer v = out.get(n.getKey());
                out.put(n.getKey(), (v == null ? 0 : v) + n.getValue());
            }
        }
        return out;
    }

    /**
     * Pesanan yang ikut dengan {@code budget} galon per produk & jenis. Diambil menurut urutan rit selama SEMUA barisnya
     * masih muat; yang tak muat dilewati utuh (tak pernah dipecah), yang sesudahnya tetap dicoba. Pesanan tanpa rincian
     * produk selalu ikut. {@code budget} tidak diubah.
     */
    public static <T> List<Row<T>> pick(List<Row<T>> rows, Map<String, Integer> budget, boolean includePickup) {
        Map<String, Integer> left = new HashMap<>(budget);
        List<Row<T>> out = new ArrayList<>();
        for (Row<T> r : rows) {
            if (r.pickup) {
                if (includePickup) out.add(r);
                continue;
            }
            boolean fits = true;
            for (Map.Entry<String, Integer> n : r.need.entrySet()) {
                Integer l = left.get(n.getKey());
                if (l == null || l < n.getValue()) {
                    fits = false;
                    break;
                }
            }
            if (!fits) continue;
            for (Map.Entry<String, Integer> n : r.need.entrySet()) left.put(n.getKey(), left.get(n.getKey()) - n.getValue());
            out.add(r);
        }
        return out;
    }

    /**
     * Isi rit tanpa pesanan yang "kirim mulai"-nya belum tiba ({@code notYet}). Kalau tak ada pengantaran lain yang tersisa,
     * semuanya ikut dan gerbang kirim-lebih-awal yang bertanya: lembar ▶ tak boleh jadi jalan buntu.
     */
    public static List<Transaction> dueNow(List<Transaction> trip, Collection<Transaction> notYet) {
        List<Transaction> out = new ArrayList<>();
        boolean sale = false, heldSale = false;
        for (Transaction t : trip) {
            boolean s = !DeliveryPlanner.isPickupOnly(t);
            if (notYet.contains(t)) {
                heldSale |= s;
                continue;
            }
            sale |= s;
            out.add(t);
        }
        return out.isEmpty() || (heldSale && !sale) ? new ArrayList<>(trip) : out;
    }

    /**
     * Isi lembar ▶. Ada pesanan rit 1 ({@code trip}) yang belum waktunya → tempatnya diisi pesanan lain yang sudah waktunya:
     * seluruh antrean ({@code all}, memuat {@code trip}) disusun lagi tanpa {@code notYet}. Tak ada pengantaran yang sudah
     * waktunya → {@link #dueNow}.
     */
    public static List<Transaction> startStops(List<Transaction> trip, List<Transaction> all, Collection<Transaction> notYet,
                                               int max, double depotLat, double depotLng, long nowMs) {
        if (Collections.disjoint(trip, notYet)) return new ArrayList<>(trip);
        List<Transaction> due = new ArrayList<>();
        boolean sale = false;
        for (Transaction t : all) {
            if (notYet.contains(t)) continue;
            due.add(t);
            sale |= !DeliveryPlanner.isPickupOnly(t);
        }
        if (!sale) return dueNow(trip, notYet);
        return new ArrayList<>(DeliveryPlanner.plan(due, max, depotLat, depotLng, DeliveryPlanner.MODE_NEAREST, nowMs).get(0).stops);
    }

    /**
     * Pesanan menunggu yang TIDAK dianggap baru saat rit mulai dari lembar ▶: yang sudah ada waktu lembarnya dibuka
     * ({@code seen}) dan yang "kirim mulai"-nya belum tiba. Yang masuk selama galon dimuat sengaja tidak termasuk, jadi ikut
     * otomatis sesudah rit jalan.
     */
    public static HashSet<Long> autoAddBaseline(Collection<Long> seen, Collection<Transaction> notYet, Collection<Long> running) {
        HashSet<Long> out = new HashSet<>(seen);
        for (Transaction t : notYet) out.add(t.getId());
        out.removeAll(new HashSet<>(running));
        return out;
    }

    // ------------------------------------------------------------------ ⏰ Batas Antar: bawa sekalian

    /** Paling mendesak dulu: jam berangkat paling lambat, lalu batasnya (urutan yang sama dengan planner). */
    public static List<Transaction> byUrgency(Collection<Transaction> cands) {
        final Map<Transaction, long[]> key = new java.util.IdentityHashMap<>();
        for (Transaction t : cands) {
            key.put(t, new long[]{DeliveryPlanner.deadlineRankMillis(t), DeliveryPlanner.dueMillis(t)});
        }
        List<Transaction> out = new ArrayList<>(cands);
        Collections.sort(out, (a, b) -> {
            long[] x = key.get(a), y = key.get(b);
            return x[0] != y[0] ? Long.compare(x[0], y[0]) : Long.compare(x[1], y[1]);
        });
        return out;
    }

    /**
     * Yang dicentang sejak awal: paling mendesak dulu selama muat di atas {@code baseLoad}; yang tidak muat dilewati dan
     * yang lebih kecil sesudahnya tetap dicoba. Muatan kendaraan tak diketahui ({@code max <= 0}) = semua dicentang.
     */
    public static LinkedHashSet<Long> preselect(Collection<Transaction> cands, int baseLoad, int max) {
        LinkedHashSet<Long> out = new LinkedHashSet<>();
        int g = baseLoad;
        for (Transaction t : byUrgency(cands)) {
            int l = load(t);
            if (max > 0 && l > 0 && g + l > max) continue;
            out.add(t.getId());
            g += l;
        }
        return out;
    }

    /** Pesanan rit yang boleh dilepas untuk memberi tempat: memakan muatan dan tidak punya batas ⏰/🚰 hari ini. */
    public static List<Transaction> releasable(List<Transaction> rit, long nowMs) {
        List<Transaction> out = new ArrayList<>();
        for (Transaction t : rit) if (load(t) > 0 && !DeliveryPlanner.deadlineActive(t, nowMs)) out.add(t);
        return out;
    }

    /** Isi rit sesudah dialog: urutan rit tetap, yang dilepas keluar, yang dicentang menyusul di belakang, tanpa dobel. */
    public static List<Transaction> compose(List<Transaction> rit, List<Transaction> cands, Set<Long> ticked, Set<Long> released) {
        List<Transaction> out = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (Transaction t : rit) if (t != null && !released.contains(t.getId()) && seen.add(t.getId())) out.add(t);
        for (Transaction t : cands) if (ticked.contains(t.getId()) && seen.add(t.getId())) out.add(t);
        return out;
    }
}
