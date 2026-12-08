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
}
