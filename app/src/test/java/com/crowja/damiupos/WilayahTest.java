package com.crowja.damiupos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

/** Logika zona murni (tanpa org.json, yang di-stub di uji unit): cincin radius & wilayah khusus. */
public class WilayahTest {

    /** Kotak [lng0,lat0]-[lng1,lat1] sebagai cincin GeoJSON tertutup. */
    private static double[][] box(double lng0, double lat0, double lng1, double lat1) {
        return new double[][]{{lng0, lat0}, {lng1, lat0}, {lng1, lat1}, {lng0, lat1}, {lng0, lat0}};
    }

    private static Wilayah.TripArea area(int zone, int rank, double lng0, double lat0, double lng1, double lat1) {
        return new Wilayah.TripArea(zone, rank, lat0, lng0, lat1, lng1, new double[][][][]{{box(lng0, lat0, lng1, lat1)}});
    }

    @Test public void radiusRingsByDistanceWithOpenOuterRing() {
        double[] starts = {0, 2.5, 5};
        assertEquals(0, Wilayah.radiusIndex(starts, 1.0));
        assertEquals(1, Wilayah.radiusIndex(starts, 2.5));
        assertEquals(2, Wilayah.radiusIndex(starts, 40));
    }

    @Test public void distanceMatchesServerHaversine() {
        double d = Wilayah.distanceKm(-7.55, 110.83, -7.55, 110.93);   // sama dengan WilayahTest server: 9..13 km
        assertTrue(d > 9 && d < 13);
    }

    @Test public void polygonContainsRespectsHoles() {
        double[][][][] donut = {{box(110.0, -8.0, 111.0, -7.0), box(110.4, -7.6, 110.6, -7.4)}};
        assertTrue(Wilayah.polygonsContain(donut, -7.9, 110.1));
        assertFalse(Wilayah.polygonsContain(donut, -7.5, 110.5));   // di lubang
        assertFalse(Wilayah.polygonsContain(donut, -6.5, 110.5));   // di luar
    }

    @Test public void tripPicksBestRankedAreaElseTheRestZone() {
        // Zona 0 = lingkaran luas (rank 1), zona 1 = area gambar kecil di dalamnya (rank 0), zona 2 = sisa.
        java.util.List<Wilayah.TripArea> areas = Arrays.asList(
                area(0, 1, 110.70, -7.55, 110.80, -7.45),
                area(1, 0, 110.74, -7.51, 110.76, -7.49));
        assertEquals(1, Wilayah.tripZoneIndex(areas, 2, -7.50, 110.75));   // di keduanya → rank terkecil
        assertEquals(0, Wilayah.tripZoneIndex(areas, 2, -7.46, 110.71));   // hanya di lingkaran
        assertEquals(2, Wilayah.tripZoneIndex(areas, 2, -7.60, 110.60));   // di luar semua → sisa
        assertEquals(-1, Wilayah.tripZoneIndex(Collections.emptyList(), -1, -7.50, 110.75));
    }

    @Test public void pieArcWrapsAround360() {
        assertTrue(Wilayah.inArc(350, 300, 20));
        assertTrue(Wilayah.inArc(10, 300, 20));
        assertFalse(Wilayah.inArc(100, 300, 20));
    }
    @Test public void legacyRadiusWithoutEndChainsToTheNextRing() {
        double[] starts = {0, 2.5, 5}, ends = new double[3];
        Wilayah.chainRadius(starts, ends);
        assertEquals(2.5, ends[0], 1e-9);
        assertEquals(5, ends[1], 1e-9);
        assertTrue(Double.isNaN(ends[2]));
    }

    /** Campuran: 0 = pie 0°, 1 = cincin 0–2 km, 2 = pie 180°, 3 = cincin 1–5 km, 4 = area trip (barat laut). */
    private static Wilayah.Mixed mixed(boolean withPie) {
        Wilayah.Trip trip = new Wilayah.Trip(Arrays.asList(area(4, 0, 110.74, -7.51, 110.76, -7.49)), -1);
        return withPie
            ? new Wilayah.Mixed(trip, new int[]{1, 3}, new double[]{0, 1}, new double[]{2, 5}, new int[]{0, 2}, new double[]{0, 180})
            : new Wilayah.Mixed(trip, new int[]{1}, new double[]{0}, new double[]{2}, new int[0], new double[0]);
    }

    @Test public void mixedZonesFollowTripThenRadiusInListOrderThenPie() {
        Wilayah.Mixed m = mixed(true);
        double lat0 = -7.55, lng0 = 110.78;
        assertEquals(1, Wilayah.mixedIndex(m, lat0, lng0, -7.55, 110.794));   // ~1.5 km: dua cincin → yang lebih atas
        assertEquals(3, Wilayah.mixedIndex(m, lat0, lng0, -7.55, 110.81));    // ~3.3 km: cincin mengalahkan pie
        assertEquals(0, Wilayah.mixedIndex(m, lat0, lng0, -7.55, 110.84));    // ~6.6 km timur: pie
        assertEquals(2, Wilayah.mixedIndex(m, lat0, lng0, -7.55, 110.70));    // ~8.8 km barat: pie
        assertEquals(4, Wilayah.mixedIndex(m, lat0, lng0, -7.50, 110.75));    // area trip mengalahkan pie
    }

    @Test public void pointOutsideEveryZoneHasNoWilayahWithoutPie() {
        Wilayah.Mixed m = mixed(false);
        assertEquals(-1, Wilayah.mixedIndex(m, -7.55, 110.78, -7.55, 110.84));
        assertEquals(1, Wilayah.mixedIndex(m, -7.55, 110.78, -7.55, 110.79));
        assertEquals(4, Wilayah.mixedIndex(m, -7.55, 110.78, -7.50, 110.75));
    }
}
