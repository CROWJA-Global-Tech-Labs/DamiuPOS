package com.crowja.damiupos;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * "Wilayah" penugasan perangkat (cermin App\Support\Wilayah di server): peta persebaran pelanggan
 * dibagi beberapa zona, tiap zona ditugaskan ke satu perangkat. Tiap zona membawa MODE-nya sendiri di
 * kunci {@code mode} — boleh CAMPUR dalam satu config (dari /api/me {@code wilayah_zones_v3}; v2/v1 lama
 * tetap terbaca, zona tanpa {@code mode} = pie):
 *  - "pie"    : sektor sudut — zona-zona pie bersama membagi lingkaran (urut start); satu pie = semua arah.
 *  - "radius" : cincin jarak [start, end) km dari pusat cabang; {@code end} null = tanpa batas. Tanpa kunci
 *               {@code end} (config lama) = cincin berantai: end = start cincin radius berikutnya.
 *  - "trip"   : Wilayah Khusus — poligon desa aturan wilayah yang memuat titik (area ber-{@code rank} terkecil
 *               menang, urutan sama dengan server). Wilayah khusus tanpa {@code trip_rule_id} = zona sisa lama.
 * PRIORITAS bila titik termuat beberapa zona (sama dengan server): Wilayah Khusus → Radius (urutan daftar) →
 * Pie → zona sisa wilayah khusus lama; tak ada yang memuat → -1 (tanpa wilayah).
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

    /** Mode satu zona: kunci {@code mode}; tanpa kunci (config lama) = pie. */
    public static String modeOfZone(JSONObject z) {
        String m = z != null ? z.optString("mode", MODE_PIE) : MODE_PIE;
        return MODE_RADIUS.equals(m) || MODE_TRIP.equals(m) ? m : MODE_PIE;
    }

    /** Mode zona pertama (dipertahankan untuk pemanggil lama; config campuran → pakai {@link #modeOfZone}). */
    public static String modeOf(JSONArray zones) {
        return zones == null || zones.length() == 0 ? MODE_PIE : modeOfZone(zones.optJSONObject(0));
    }

    /** Butuh pusat cabang bila ada zona pie/radius (poligon wilayah khusus berdiri sendiri). */
    public static boolean needsCenter(JSONArray zones) {
        if (zones == null) return true;
        for (int i = 0; i < zones.length(); i++) {
            if (!MODE_TRIP.equals(modeOfZone(zones.optJSONObject(i)))) return true;
        }
        return false;
    }

    /** Index zona (0..N-1) untuk koordinat, atau -1 bila tanpa config/koordinat atau titik tak masuk zona mana pun.
     *  Pusat hanya dipakai zona pie/radius. */
    public static int zoneIndex(JSONArray zones, double lat0, double lng0, double lat, double lng) {
        if (zones == null || zones.length() < 1) return -1;
        if (lat == 0 && lng == 0) return -1;
        Mixed m = mixedOf(zones);
        return mixedIndex(m, lat0, lng0, lat, lng);
    }

    // ------------------------------------------------------------- mode campuran ----

    /** Config terurai: wilayah khusus + index zona sisa, cincin radius (urutan daftar), sektor pie (urut start). */
    static final class Mixed {
        final Trip trip;
        final int[] radIdx; final double[] radStart, radEnd;   // radEnd NaN = tanpa batas
        final int[] pieIdx; final double[] pieStart;           // urut naik by start
        Mixed(Trip trip, int[] radIdx, double[] radStart, double[] radEnd, int[] pieIdx, double[] pieStart) {
            this.trip = trip; this.radIdx = radIdx; this.radStart = radStart; this.radEnd = radEnd;
            this.pieIdx = pieIdx; this.pieStart = pieStart;
        }
    }

    private static JSONArray memoMixedZones;
    private static Mixed memoMixed;

    private static synchronized Mixed mixedOf(JSONArray zones) {
        if (zones == memoMixedZones && memoMixed != null) return memoMixed;
        int n = zones.length();
        List<Integer> rad = new ArrayList<>(), pie = new ArrayList<>();
        boolean anyEnd = false;
        for (int i = 0; i < n; i++) {
            JSONObject z = zones.optJSONObject(i);
            String m = modeOfZone(z);
            if (MODE_RADIUS.equals(m)) { rad.add(i); if (z != null && z.has("end")) anyEnd = true; }
            else if (MODE_PIE.equals(m)) pie.add(i);
        }
        int[] ri = new int[rad.size()]; double[] rs = new double[ri.length], re = new double[ri.length];
        for (int k = 0; k < ri.length; k++) {
            JSONObject z = zones.optJSONObject(rad.get(k));
            ri[k] = rad.get(k);
            rs[k] = z != null ? z.optDouble("start", 0) : 0;
            re[k] = z != null && z.has("end") && !z.isNull("end") ? z.optDouble("end", Double.NaN) : Double.NaN;
        }
        if (!anyEnd) chainRadius(rs, re);   // config radius lama: cincin berantai
        Integer[] pi = pie.toArray(new Integer[0]);
        java.util.Arrays.sort(pi, (a, b) -> Double.compare(startOf(zones, a), startOf(zones, b)));
        int[] pIdx = new int[pi.length]; double[] pS = new double[pi.length];
        for (int k = 0; k < pi.length; k++) { pIdx[k] = pi[k]; pS[k] = startOf(zones, pi[k]); }
        memoMixedZones = zones;
        memoMixed = new Mixed(tripOf(zones), ri, rs, re, pIdx, pS);
        return memoMixed;
    }

    private static double startOf(JSONArray zones, int i) {
        JSONObject z = zones.optJSONObject(i);
        return z != null ? z.optDouble("start", 0) : 0;
    }

    /** Cincin tanpa {@code end} (config radius lama): end = start cincin berikutnya (urut start), terluar tanpa batas. */
    static void chainRadius(double[] starts, double[] ends) {
        for (int k = 0; k < starts.length; k++) {
            double next = Double.NaN;
            for (int j = 0; j < starts.length; j++) {
                if (starts[j] > starts[k] && (Double.isNaN(next) || starts[j] < next)) next = starts[j];
            }
            ends[k] = next;
        }
    }

    /** Zona untuk titik dengan prioritas Wilayah Khusus → Radius (urutan daftar) → Pie → zona sisa trip; -1 bila tak ada. */
    static int mixedIndex(Mixed m, double lat0, double lng0, double lat, double lng) {
        int t = tripZoneIndex(m.trip.areas, -1, lat, lng);
        if (t >= 0) return t;
        if (m.radIdx.length > 0) {
            double d = distanceKm(lat0, lng0, lat, lng);
            for (int k = 0; k < m.radIdx.length; k++) {
                if (d >= m.radStart[k] && (Double.isNaN(m.radEnd[k]) || d < m.radEnd[k])) return m.radIdx[k];
            }
        }
        int n = m.pieIdx.length;
        if (n == 1) return m.pieIdx[0];
        if (n > 1) {
            double br = bearing(lat0, lng0, lat, lng);
            for (int k = 0; k < n; k++) {
                if (inArc(br, m.pieStart[k], m.pieStart[(k + 1) % n])) return m.pieIdx[k];
            }
            return m.pieIdx[n - 1];
        }
        return m.trip.restIdx;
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
            if (z == null || !MODE_TRIP.equals(modeOfZone(z))) continue;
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

    /** Larik zona dari respons /api/me: {@code wilayah_zones_v3} (mode campuran per zona) bila ada, lalu
     *  {@code wilayah_zones_v2} (satu mode, membawa mode + wilayah khusus), selain itu {@code wilayah_zones} (server lama,
     *  sektor pie). "" bila semuanya kosong. */
    public static String zonesFromMe(JSONObject me) {
        if (me == null) return "";
        JSONArray v3 = me.optJSONArray("wilayah_zones_v3");
        if (v3 != null) return v3.toString();
        JSONArray v2 = me.optJSONArray("wilayah_zones_v2");
        if (v2 != null) return v2.toString();
        JSONArray v1 = me.optJSONArray("wilayah_zones");
        return v1 != null ? v1.toString() : "";
    }
}
