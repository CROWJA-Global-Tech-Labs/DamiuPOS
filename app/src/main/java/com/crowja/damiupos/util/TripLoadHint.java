package com.crowja.damiupos.util;

import com.crowja.damiupos.DeliveryPlanner;
import com.crowja.damiupos.model.Transaction;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Jarak pulang-pergi dan galon per km satu rit, dari data di HP saja (jalan tanpa sinyal). MURNI (diuji JUnit).
 * Jaraknya perkiraan ({@link DeliveryPlanner#tripKm}), jadi selalu bertanda "±".
 */
public final class TripLoadHint {

    /** Batas peringatan "jauh dan hampir kosong", dari rit sungguhan supaya jarang muncul. */
    public static final double FAR_KM = 10.0;
    public static final int EMPTY_PERCENT = 15;

    /** "±14 km PP · 0,9 galon/km", atau "" bila jaraknya tak bisa dihitung. */
    public final String line;
    /** Peringatan satu kalimat, atau "". Tidak menahan apa pun. */
    public final String warning;

    private TripLoadHint(String line, String warning) {
        this.line = line;
        this.warning = warning;
    }

    /** @param maxLoad muatan kendaraan; {@code <= 0} = tak diketahui, tanpa peringatan */
    public static TripLoadHint of(List<Transaction> trip, int maxLoad, double depotLat, double depotLng, long nowMs) {
        List<Transaction> stops = driven(trip);
        double km = DeliveryPlanner.tripKm(stops, depotLat, depotLng);
        int noGeo = 0;
        for (Transaction t : stops) if (!DeliveryPlanner.hasGeo(t)) noGeo++;
        boolean deadline = false;
        for (Transaction t : trip) if (DeliveryPlanner.deadlineActive(t, nowMs)) deadline = true;
        int galon = RunLoadLogic.load(trip);
        return new TripLoadHint(line(galon, km, noGeo), farAndEmpty(galon, maxLoad, km, deadline) ? warning(galon, maxLoad, km) : "");
    }

    /** Titik yang dihitung: pengantaran saja; rit yang isinya hanya ambil galon = titik ambilnya. */
    static List<Transaction> driven(List<Transaction> trip) {
        List<Transaction> sales = new ArrayList<>();
        for (Transaction t : trip) if (!DeliveryPlanner.isPickupOnly(t)) sales.add(t);
        return sales.isEmpty() ? trip : sales;
    }

    static String line(int galon, double km, int noGeo) {
        if (km < 0) return "";
        String s = "±" + kmText(km) + " km PP";
        if (galon > 0 && km > 0) {
            double r = galon / km;
            s += " · " + (r < 0.1 ? "<0,1" : one(r)) + " galon/km";
        }
        return noGeo > 0 ? s + " (" + noGeo + " titik tanpa lokasi belum dihitung)" : s;
    }

    static boolean farAndEmpty(int galon, int maxLoad, double km, boolean deadline) {
        return maxLoad > 0 && !deadline && km >= FAR_KM && galon * 100L < (long) maxLoad * EMPTY_PERCENT;
    }

    static String warning(int galon, int maxLoad, double km) {
        return "⚠️ Jauh dan hampir kosong: " + galon + " dari " + maxLoad + " galon, ±" + kmText(km)
                + " km. Cek Ambil Antrean untuk yang searah.";
    }

    /** Di bawah 10 km satu desimal ("3,2"), selebihnya bulat ("14"). */
    private static String kmText(double km) {
        return km < 9.95 ? one(km) : String.valueOf(Math.round(km));
    }

    private static String one(double v) {
        return String.format(Locale.US, "%.1f", v).replace('.', ',');
    }
}
