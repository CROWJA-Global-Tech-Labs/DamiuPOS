package com.crowja.damiupos;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * "Wilayah" penugasan perangkat (cermin App\Support\Wilayah di server): peta persebaran pelanggan
 * dibagi beberapa zona, tiap zona ditugaskan ke satu perangkat. Tiga mode, dibawa tiap zona di kunci
 * {@code mode} (dari /api/me {@code wilayah_zones_v2}; config lama tanpa {@code mode} = pie):
 *  - "pie"    : sektor sudut — arah kompas (bearing) pusat cabang → titik jatuh di sektor mana.
 *  - "radius" : cincin jarak — jarak pusat cabang → titik (km) jatuh di cincin mana.
 *  - "trip"   : Wilayah Khusus — poligon desa aturan wilayah yang memuat titik (area ber-{@code rank} terkecil
 *               menang, urutan sama dengan server); di luar semua area → zona sisa ({@code trip_rule_id} null).
 * Dipakai HP untuk:
 *  - default perangkat saat buat transaksi (perangkat wilayah pelanggan), dan
 *  - filter "Hanya Pelanggan Wilayah Saya".
 *
 * Config datang dari /api/me (pusat cabang + zona) dan di-cache di {@link com.crowja.damiupos.sync.SyncSettings}.
 */
public final class Wilayah {

    private Wilayah() {}

    public static final String MODE_PIE = "pie";
    public static final String MODE_RADIUS = "radius";
    public static final String MODE_TRIP = "trip";

    /** Bearing kompas pusat→titik: 0=Utara, 90=Timur, 180=Selatan, 270=Barat (derajat 0..360). */
    public static double bearing(double lat0, double lng0, double lat, double lng) {
        double dLng = Math.toRadians(lng - lng0), a = Math.toRadians(lat0), b = Math.toRadians(lat);
        double y = Math.sin(dLng) * Math.cos(b);
        double x = Math.cos(a) * Math.sin(b) - Math.sin(a) * Math.cos(b) * Math.cos(dLng);
        double d = Math.toDegrees(Math.atan2(y, x));
        return (d + 360) % 360;
    }

    /** Jarak haversine (km) antar dua koordinat — sama dengan Wilayah::distanceKm di server. */
    public static double distanceKm(double lat0, double lng0, double lat, double lng) {
        double dLat = Math.toRadians(lat - lat0), dLng = Math.toRadians(lng - lng0);
        double h = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat0)) * Math.cos(Math.toRadians(lat)) * Math.pow(Math.sin(dLng / 2), 2);
        return 6371.0 * 2 * Math.asin(Math.min(1.0, Math.sqrt(h)));
    }

    /** Apakah bearing di busur [start, end) searah jam (menangani lilitan 360°). */
    static boolean inArc(double bearing, double start, double end) {
        double bb = ((bearing - start) % 360 + 360) % 360;
        double sp = ((end - start) % 360 + 360) % 360;
        if (sp == 0) sp = 360;
        return bb < sp;
    }

    /** Index cincin (mode radius) untuk jarak {@code distKm}: cincin ke-i = [starts[i], starts[i+1]), terluar tanpa batas. */
    static int radiusIndex(double[] starts, double distKm) {
        int idx = 0;
        for (int i = 0; i < starts.length; i++) {
            if (starts[i] <= distKm) idx = i; else break;
        }
        return idx;
    }

    /** Mode config zona: kunci {@code mode} zona pertama; tanpa kunci (config lama) = pie. */
    public static String modeOf(JSONArray zones) {
        if (zones == null || zones.length() == 0) return MODE_PIE;
        JSONObject z = zones.optJSONObject(0);
        String m = z != null ? z.optString("mode", MODE_PIE) : MODE_PIE;
        return MODE_RADIUS.equals(m) || MODE_TRIP.equals(m) ? m : MODE_PIE;
    }

    /** Mode trip tak butuh pusat cabang (poligon berdiri sendiri). */
    public static boolean needsCenter(JSONArray zones) {
        return !MODE_TRIP.equals(modeOf(zones));
    }

    /** Index zona (0..N-1) untuk koordinat, atau -1 bila tanpa config/koordinat. Pusat diabaikan di mode trip. */
    public static int zoneIndex(JSONArray zones, double lat0, double lng0, double lat, double lng) {
        if (zones == null || zones.length() < 1) return -1;
        if (lat == 0 && lng == 0) return -1;
        int n = zones.length();
        String mode = modeOf(zones);
        if (MODE_TRIP.equals(mode)) {
            Trip t = tripOf(zones);
            return t.restIdx >= 0 || !t.areas.isEmpty() ? tripZoneIndex(t.areas, t.restIdx, lat, lng) : -1;
        }
        if (MODE_RADIUS.equals(mode)) {
            double[] starts = new double[n];
            for (int i = 0; i < n; i++) {
                JSONObject z = zones.optJSONObject(i);
                starts[i] = z != null ? z.optDouble("start", 0) : 0;
            }
            return radiusIndex(starts, distanceKm(lat0, lng0, lat, lng));
        }
        double br = bearing(lat0, lng0, lat, lng);
        for (int i = 0; i < n; i++) {
            JSONObject a = zones.optJSONObject(i);
            JSONObject b = zones.optJSONObject((i + 1) % n);
            double s = a != null ? a.optDouble("start", 0) : 0;
            double e = b != null ? b.optDouble("start", 0) : 0;
            if (inArc(br, s, e)) return i;
        }
        return n - 1;
    }

    // ------------------------------------------------------------------ Wilayah Khusus ----

    /** Satu wilayah khusus terurai: zona pemiliknya, peringkat (kecil = lebih baik), kotak pembatas, poligon GeoJSON. */
    static final class TripArea {
        final int zone, rank;
        final double minLat, minLng, maxLat, maxLng;
        /** [poligon][cincin][titik][lng, lat] — cincin 0 = luar, sisanya lubang (urutan GeoJSON). */
        final double[][][][] polys;

        TripArea(int zone, int rank, double minLat, double minLng, double maxLat, double maxLng, double[][][][] polys) {
            this.zone = zone; this.rank = rank;
            this.minLat = minLat; this.minLng = minLng; this.maxLat = maxLat; this.maxLng = maxLng;
            this.polys = polys;
        }
    }

    /** Zona trip terurai + index zona sisa (-1 bila tak ada). */
    static final class Trip {
        final List<TripArea> areas;
        final int restIdx;
        Trip(List<TripArea> areas, int restIdx) { this.areas = areas; this.restIdx = restIdx; }
    }

    /** Memo hasil urai terakhir: config yang sama dipakai untuk ratusan pelanggan (daftar, sync). */
    private static JSONArray memoZones;
    private static Trip memoTrip;

    private static synchronized Trip tripOf(JSONArray zones) {
        if (zones == memoZones && memoTrip != null) return memoTrip;
        List<TripArea> areas = new ArrayList<>();
        int rest = -1;
        for (int i = 0; i < zones.length(); i++) {
            JSONObject z = zones.optJSONObject(i);
            if (z == null) continue;
            if (z.isNull("trip_rule_id") || z.optLong("trip_rule_id", 0) <= 0) {
                if (rest < 0) rest = i;
                continue;
            }
            JSONArray as = z.optJSONArray("areas");
            for (int k = 0; as != null && k < as.length(); k++) {
                TripArea a = parseArea(i, as.optJSONObject(k));
                if (a != null) areas.add(a);
            }
        }
        memoZones = zones;
        memoTrip = new Trip(areas, rest);
        return memoTrip;
    }

    private static TripArea parseArea(int zone, JSONObject a) {
        if (a == null) return null;
        JSONObject g = a.optJSONObject("geometry");
        JSONArray bbox = a.optJSONArray("bbox");
        if (g == null || bbox == null || bbox.length() < 4) return null;
        JSONArray coords = g.optJSONArray("coordinates");
        if (coords == null) return null;
        double[][][][] polys;
        if ("Polygon".equals(g.optString("type"))) {
            polys = new double[][][][]{rings(coords)};
        } else if ("MultiPolygon".equals(g.optString("type"))) {
            polys = new double[coords.length()][][][];
            for (int p = 0; p < coords.length(); p++) polys[p] = rings(coords.optJSONArray(p));
        } else {
            return null;
        }
        return new TripArea(zone, a.optInt("rank", Integer.MAX_VALUE),
                bbox.optDouble(0), bbox.optDouble(1), bbox.optDouble(2), bbox.optDouble(3), polys);
    }

    private static double[][][] rings(JSONArray rs) {
        if (rs == null) return new double[0][][];
        double[][][] out = new double[rs.length()][][];
        for (int r = 0; r < rs.length(); r++) {
            JSONArray ring = rs.optJSONArray(r);
            int n = ring != null ? ring.length() : 0;
            out[r] = new double[n][];
            for (int k = 0; k < n; k++) {
                JSONArray pt = ring.optJSONArray(k);
                out[r][k] = new double[]{pt != null ? pt.optDouble(0) : 0, pt != null ? pt.optDouble(1) : 0};
            }
        }
        return out;
    }

    /** Zona untuk titik di mode trip: area berisi titik dengan rank terkecil, selain itu zona sisa (-1 bila tak ada). */
    static int tripZoneIndex(List<TripArea> areas, int restIdx, double lat, double lng) {
        TripArea best = null;
        for (TripArea a : areas) {
            if (lat < a.minLat || lat > a.maxLat || lng < a.minLng || lng > a.maxLng) continue;
            if (best != null && a.rank >= best.rank) continue;
            if (polygonsContain(a.polys, lat, lng)) best = a;
        }
        return best != null ? best.zone : restIdx;
    }

    /** Titik di dalam salah satu poligon (di cincin luar, bukan di lubang) — cermin Geo::contains server. */
    static boolean polygonsContain(double[][][][] polys, double lat, double lng) {
        for (double[][][] rings : polys) {
            if (rings.length == 0 || !ringContains(rings[0], lat, lng)) continue;
            boolean inHole = false;
            for (int h = 1; h < rings.length && !inHole; h++) inHole = ringContains(rings[h], lat, lng);
            if (!inHole) return true;
        }
        return false;
    }

    /** Ray casting: sumbu x = lng, y = lat (titik GeoJSON [lng, lat]). */
    static boolean ringContains(double[][] ring, double lat, double lng) {
        boolean inside = false;
        for (int i = 0, j = ring.length - 1; i < ring.length; j = i++) {
            double xi = ring[i][0], yi = ring[i][1], xj = ring[j][0], yj = ring[j][1];
            if ((yi > lat) != (yj > lat) && lng < (xj - xi) * (lat - yi) / (yj - yi) + xi) inside = !inside;
        }
        return inside;
    }

    // -------------------------------------------------------------------- config ----

    /** Pusat cabang {lat,lng} dari JSON cache, atau null. */
    public static double[] parseCenter(String centerJson) {
        if (centerJson == null || centerJson.isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(centerJson);
            if (!o.has("lat") || !o.has("lng")) return null;
            return new double[]{o.optDouble("lat"), o.optDouble("lng")};
        } catch (Exception e) { return null; }
    }

    /** Memo urai JSON zona terakhir — string cache yang sama dipakai berulang (loop pelanggan). */
    private static String memoJson;
    private static JSONArray memoParsed;

    public static synchronized JSONArray parseZones(String zonesJson) {
        if (zonesJson == null || zonesJson.isEmpty()) return null;
        if (zonesJson.equals(memoJson)) return memoParsed;
        try {
            memoParsed = new JSONArray(zonesJson);
            memoJson = zonesJson;
            return memoParsed;
        } catch (Exception e) { return null; }
    }

    /** uuid perangkat yang ditugaskan pada wilayah koordinat ini, atau null (tanpa config/tak
     *  ditugaskan/tanpa koordinat). */
    public static String deviceForCoord(String centerJson, String zonesJson, double lat, double lng) {
        JSONArray z = parseZones(zonesJson);
        if (z == null || z.length() < 2) return null;
        double[] c = parseCenter(centerJson);
        if (c == null) {
            if (needsCenter(z)) return null;
            c = new double[]{0, 0};
        }
        int idx = zoneIndex(z, c[0], c[1], lat, lng);
        if (idx < 0) return null;
        JSONObject zo = z.optJSONObject(idx);
        if (zo == null) return null;
        String dev = zo.optString("device", "");
        return dev.isEmpty() || "null".equals(dev) ? null : dev;
    }

    /** Perangkat PENUGASAN EFEKTIF pelanggan: override per-pelanggan (di-set web) MENGALAHKAN wilayah
     *  otomatis. Kosong/null override → jatuh ke {@link #deviceForCoord}. Null bila keduanya kosong. */
    public static String effectiveDevice(String override, String centerJson, String zonesJson, double lat, double lng) {
        if (override != null && !override.trim().isEmpty()) return override.trim();
        return deviceForCoord(centerJson, zonesJson, lat, lng);
    }

    /** Larik zona dari respons /api/me: {@code wilayah_zones_v2} (server baru, membawa mode + wilayah khusus) bila ada,
     *  selain itu {@code wilayah_zones} (server lama, sektor pie). "" bila keduanya kosong. */
    public static String zonesFromMe(JSONObject me) {
        if (me == null) return "";
        JSONArray v2 = me.optJSONArray("wilayah_zones_v2");
        if (v2 != null) return v2.toString();
        JSONArray v1 = me.optJSONArray("wilayah_zones");
        return v1 != null ? v1.toString() : "";
    }
}
