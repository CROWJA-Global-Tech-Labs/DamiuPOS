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
