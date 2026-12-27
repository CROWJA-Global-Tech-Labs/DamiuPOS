package com.crowja.damiupos.util;

import com.crowja.damiupos.model.Customer;

import java.util.List;

/**
 * Catatan penyelesaian per LOKASI pelanggan — cermin {@code App\Support\CompletionNote} di server. null di lokasi =
 * belum pernah diisi (boleh meminjam dari salinan pelanggan lain bernomor sama di titik yang sama); "" = sengaja
 * dihapus.
 */
public final class CompletionNote {

    private CompletionNote() {
    }

    /** Catatan lokasi tujuan order; "" bila tak ada. {@code copies} = lokasi salinan lain bernomor sama. */
    public static String resolve(Customer customer, List<List<Customer.Location>> copies,
                                 String destName, double destLat, double destLng) {
        if (customer == null) return "";
        Customer.Location loc = destination(customer.getLocations(), destName, destLat, destLng);
        if (loc == null) return "";
        if (loc.completionNote != null) return loc.completionNote.trim();
        if (copies == null) return "";
        for (List<Customer.Location> list : copies) {
            if (list == null) continue;
            for (Customer.Location l : list) {
                String note = l.completionNote != null ? l.completionNote.trim() : "";
                if (!note.isEmpty() && samePoint(l, loc.lat, loc.lng)) return note;
            }
        }
        return "";
    }

    /** Awal baris kebiasaan antar yang diingat agen WA ("🏠 Kebiasaan: Titip di teras"), cermin {@code src/habit.js} di agen. */
    private static final String HABIT = "🏠 Kebiasaan:";

    /**
     * Catatan lokasi untuk KARTU antrean, dibaca kurir SEBELUM berangkat: kebiasaan antar lebih dulu, lalu catatan
     * staf. "" bila kosong. Popup "Catatan Penyelesaian" saat Selesai tetap memakai teks utuhnya.
     */
    public static String forCard(String note) {
        if (note == null) return "";
        StringBuilder habits = new StringBuilder();
        StringBuilder rest = new StringBuilder();
        for (String line : note.split("\\r?\\n")) {
            String l = line.trim();
            if (l.isEmpty()) continue;
            boolean habit = l.startsWith(HABIT);
            StringBuilder to = habit ? habits : rest;
            if (to.length() > 0) to.append(" · ");
            to.append(habit ? l.substring(HABIT.length()).trim() : l);
        }
        if (habits.length() > 0) habits.insert(0, "🏠 ");
        if (rest.length() == 0) return habits.toString();
        return (habits.length() > 0 ? habits + "\n" : "") + "📌 " + rest;
    }

    /** Lokasi tujuan: titik sama → nama sama → (order tanpa tujuan) lokasi utama. */
    private static Customer.Location destination(List<Customer.Location> locations, String destName,
                                                 double lat, double lng) {
        if (locations == null || locations.isEmpty()) return null;
        boolean hasPoint = lat != 0 || lng != 0;
        if (hasPoint) {
            for (Customer.Location l : locations) {
                if (samePoint(l, lat, lng)) return l;
            }
        }
        if (!LocationNames.isBlank(destName)) {
            for (Customer.Location l : locations) {
                if (LocationNames.same(l.name, destName)) return l;
            }
            return null;
        }
        return hasPoint ? null : locations.get(0);
    }

    /** 5 desimal ≈ 1 m, cermin Customer::coordKey. */
    private static boolean samePoint(Customer.Location l, double lat, double lng) {
        return Math.round(l.lat * 1e5) == Math.round(lat * 1e5) && Math.round(l.lng * 1e5) == Math.round(lng * 1e5);
    }
}
