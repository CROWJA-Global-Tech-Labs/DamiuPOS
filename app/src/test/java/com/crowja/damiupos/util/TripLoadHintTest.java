package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.DeliveryPlanner;
import com.crowja.damiupos.model.Transaction;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

/** Jarak rit di HP: DeliveryPlanner.tripKm, teks "±14 km PP · 0,9 galon/km", dan peringatan jauh + hampir kosong. */
public class TripLoadHintTest {

    private static final double LAT = -7.5600, LNG = 110.8200;
    private static final double DEG = Math.toDegrees(1.0 / 6371.0);   // derajat lintang untuk 1 km garis lurus

    private TimeZone prev;
    private long now;

    @Before public void wib() {
        prev = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"));
        now = Ts.millis("2026-10-29 08:30:00");
    }

    @After public void restore() {
        TimeZone.setDefault(prev);
    }

    /** Pemberhentian {@code km} garis lurus di utara depot; 0 = tanpa koordinat. */
    private static Transaction stop(int galon, double km) {
        Transaction t = new Transaction();
        t.setType(Transaction.TYPE_JUAL);
        t.setDeliveryStatus(Transaction.DELIVERY_PENDING);
        t.setJumlahGalon(galon);
        if (km > 0) {
            t.setCustomerLat(LAT + km * DEG);
            t.setCustomerLng(LNG);
        }
        return t;
    }

    private static Transaction pickup(int galon, double km) {
        Transaction t = stop(galon, km);
        t.setType(Transaction.TYPE_KEMBALI);
        return t;
    }

    private TripLoadHint hint(int max, Transaction... stops) {
        return TripLoadHint.of(Arrays.asList(stops), max, LAT, LNG, now);
    }

    // ------------------------------------------------------------------ km

    @Test public void roundTripByRoad() {
        assertEquals(7.8, DeliveryPlanner.tripKm(Collections.singletonList(stop(1, 3)), LAT, LNG), 1e-6);
        // depot → 2 km → 5 km → depot = 10 km garis lurus
        assertEquals(13.0, DeliveryPlanner.tripKm(Arrays.asList(stop(1, 2), stop(1, 5)), LAT, LNG), 1e-6);
        // urutannya ikut dihitung: 5 → 2 → 5,5 (bolak-balik)
        assertEquals((5 + 3 + 3.5 + 5.5) * 1.3,
                DeliveryPlanner.tripKm(Arrays.asList(stop(1, 5), stop(1, 2), stop(1, 5.5)), LAT, LNG), 1e-6);
    }

    @Test public void noDepotOrNoCoordinateMeansNoNumber() {
        assertEquals(-1, DeliveryPlanner.tripKm(Collections.singletonList(stop(1, 3)), 0, 0), 0);
        assertEquals(-1, DeliveryPlanner.tripKm(Collections.singletonList(stop(1, 0)), LAT, LNG), 0);
        assertEquals(-1, DeliveryPlanner.tripKm(Collections.emptyList(), LAT, LNG), 0);
        assertEquals(-1, DeliveryPlanner.tripKm(null, LAT, LNG), 0);
        assertEquals("", hint(80, stop(1, 0)).line);
        assertEquals("", TripLoadHint.of(Collections.singletonList(stop(1, 30)), 80, 0, 0, now).line);
        assertEquals("", TripLoadHint.of(Collections.singletonList(stop(1, 30)), 80, 0, 0, now).warning);
    }

    @Test public void stopWithoutCoordinateIsSkippedNotGuessed() {
        assertEquals(7.8, DeliveryPlanner.tripKm(Arrays.asList(stop(1, 0), null, stop(1, 3), stop(1, 0)), LAT, LNG), 1e-6);
    }

    @Test public void sameChainAsTripMinutes() {
        List<Transaction> s = Arrays.asList(stop(1, 2), stop(1, 7), stop(1, 4));
        double min = DeliveryPlanner.tripKm(s, LAT, LNG) / DeliveryPlanner.DL_SPEED_KMH * 60 + 3 * DeliveryPlanner.DL_SERVICE_MIN;
        assertEquals(DeliveryPlanner.tripMinutes(s, LAT, LNG), min, 1e-6);
    }

    // ------------------------------------------------------------------ teks

    @Test public void lineUsesDecimalComma() {
        assertEquals("±14 km PP · 0,9 galon/km", TripLoadHint.line(13, 14.2, 0));
        assertEquals("±3,2 km PP · 2,5 galon/km", TripLoadHint.line(8, 3.2, 0));
        assertEquals("±10 km PP · 1,0 galon/km", TripLoadHint.line(10, 9.97, 0));
        assertEquals("±9,9 km PP · 1,0 galon/km", TripLoadHint.line(10, 9.94, 0));
        assertEquals("±30 km PP · <0,1 galon/km", TripLoadHint.line(1, 30, 0));
        assertEquals("±30 km PP", TripLoadHint.line(0, 30, 0));
        assertEquals("", TripLoadHint.line(5, -1, 2));
    }

    @Test public void stopsWithoutLocationAreNamed() {
        assertEquals("±7,8 km PP · 0,5 galon/km (1 titik tanpa lokasi belum dihitung)", hint(0, stop(2, 3), stop(2, 0)).line);
    }

    @Test public void pickupsCountOnlyWhenTheyAreTheWholeRit() {
        assertEquals("±7,8 km PP · 0,5 galon/km", hint(0, stop(4, 3), pickup(9, 20), pickup(1, 0)).line);
        assertEquals("±26 km PP", hint(0, pickup(9, 10)).line);
        // pengantaran tanpa lokasi: jarak titik ambil tak boleh mewakilinya
        assertEquals("", hint(0, stop(4, 0), pickup(9, 10)).line);
    }

    // ------------------------------------------------------------------ jauh dan hampir kosong

    @Test public void warningText() {
        assertEquals("⚠️ Jauh dan hampir kosong: 4 dari 80 galon, ±14 km. Cek Ambil Antrean untuk yang searah.",
                hint(80, stop(4, 14 / 2.6)).warning);
    }

    @Test public void warningLimits() {
        assertTrue(TripLoadHint.farAndEmpty(11, 80, 10.0, false));
        assertFalse("tepat 15%", TripLoadHint.farAndEmpty(12, 80, 10.0, false));
        assertFalse("di bawah 10 km", TripLoadHint.farAndEmpty(1, 80, 9.99, false));
        assertFalse("muatan tak diketahui", TripLoadHint.farAndEmpty(1, 0, 40, false));
        assertFalse("jarak tak diketahui", TripLoadHint.farAndEmpty(1, 80, -1, false));
        assertFalse("ada batas antar", TripLoadHint.farAndEmpty(1, 80, 40, true));
    }

    @Test public void activeDeadlineOrTargetSilencesIt() {
        Transaction d = stop(1, 8);
        d.setPriorityLevel(1);
        d.setDeliveryDueAt("2026-10-29 10:00:00");
        assertEquals("", hint(80, d).warning);
        d.setDeliveryDueTarget(true);
        assertEquals("", hint(80, d).warning);
        d.setDeliveryDueAt("2026-10-30 10:00:00");   // besok: bukan alasan berangkat sekarang
        assertFalse(hint(80, d).warning.isEmpty());
    }
}
