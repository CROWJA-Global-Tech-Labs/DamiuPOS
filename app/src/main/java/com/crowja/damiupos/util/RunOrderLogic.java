package com.crowja.damiupos.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * ✋ Urutan rit yang DIGESER kurir sendiri — logika MURNI (tanpa Android & org.json; diuji JUnit).
 *
 * <p>Pembawa urutannya tetap delivery_seq (daftar antrean, panel navigasi, dan LocationReporter membacanya);
 * {@link Manual} menandai bahwa nomor itu pilihan kurir, sampai 🔄 ditekan, rit selesai, atau depot mengatur
 * urutannya di web. Keadaannya:
 * <ul>
 *   <li>{@link #PENDING}: belum diterima server. Nomor di HP dijaga dari tarikan sinkron, pengiriman diulang;</li>
 *   <li>{@link #SENT}: server menahan urutan ini. Nomor dari tarikan SESUDAHNYA berlaku, jadi urutan yang
 *       berubah berarti diganti dari web ({@link #replaced});</li>
 *   <li>{@link #LOCAL}: server lama tanpa /delivery/run-order. Dijaga di HP saja, tanpa kirim ulang.</li>
 * </ul>
 */
public final class RunOrderLogic {

    private RunOrderLogic() {}

    public static final int PENDING = 0;
    public static final int SENT = 1;
    public static final int LOCAL = 2;

    /** Jeda kirim ulang: galat biasa / server meminta pelan-pelan (429). */
    public static final long RETRY_MS = 15_000L;
    public static final long RETRY_BUSY_MS = 60_000L;
    /** Order baru yang belum dikenal server (belum terdorong): dikirim ulang paling banyak sekian kali. */
    public static final int MAX_PARTIAL = 5;
    /** Tarikan yang diminta sebelum server menerima urutannya paling lama selesai sekian. Lebih dari ini = jam HP dimundurkan. */
    public static final long LATE_PULL_MS = 180_000L;

    /** Urutan tersimpan; tak berubah (tiap perubahan = objek baru). */
    public static final class Manual {
        /** Versi geseran: selalu naik, pembeda jawaban server untuk geseran yang sudah diganti. */
        public final long at;
        public final int state;
        /** Jam HP saat server menerimanya (0 = belum). */
        public final long acceptedAt;
        public final List<Long> ids;

        public Manual(long at, int state, long acceptedAt, Collection<Long> ids) {
            this.at = at;
            this.state = state;
            this.acceptedAt = acceptedAt;
            LinkedHashSet<Long> clean = new LinkedHashSet<>();
            if (ids != null) for (Long id : ids) if (id != null && id > 0L) clean.add(id);
            this.ids = java.util.Collections.unmodifiableList(new ArrayList<>(clean));
        }

        public Manual withIds(Collection<Long> next) {
            return new Manual(this.at, this.state, this.acceptedAt, next);
        }

        /** Nomor rute order ini di HP tak boleh ditimpa jawaban sinkron yang diminta pada {@code askedAt}. */
        public boolean keepsSeq(long id, long askedAt) {
            return this.ids.contains(id) && (this.state != SENT
                    || (askedAt <= this.acceptedAt && this.acceptedAt - askedAt < LATE_PULL_MS));
        }
    }

    /** "versi|keadaan|diterima|12,15,9"; kosong = tak ada urutan sendiri. */
    public static String encode(Manual m) {
        if (m == null || m.ids.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        sb.append(m.at).append('|').append(m.state).append('|').append(m.acceptedAt).append('|');
        for (int i = 0; i < m.ids.size(); i++) sb.append(i > 0 ? "," : "").append(m.ids.get(i));
        return sb.toString();
    }

    /** null = tak ada / rusak. */
    public static Manual decode(String s) {
        if (s == null) return null;
        String[] p = s.trim().split("\\|", -1);
        if (p.length != 4) return null;
        try {
            long at = Long.parseLong(p[0]);
            int state = Integer.parseInt(p[1]);
            if (at <= 0L || state < PENDING || state > LOCAL) return null;
            List<Long> ids = new ArrayList<>();
            for (String id : p[3].split(",")) ids.add(Long.parseLong(id.trim()));
            Manual m = new Manual(at, state, Long.parseLong(p[2]), ids);
            return m.ids.isEmpty() ? null : m;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Versi berikutnya: jam sekarang, tapi selalu lebih besar dari yang lama (jam HP bisa mundur). */
    public static long nextVersion(Manual prev, long nowMs) {
        return prev == null ? Math.max(1L, nowMs) : Math.max(prev.at + 1L, nowMs);
    }

    /** Pindahkan satu baris, sama artinya dengan RecyclerView.notifyItemMoved. @return ada yang berubah */
    public static <T> boolean move(List<T> rows, int from, int to) {
        if (rows == null || from == to || from < 0 || to < 0 || from >= rows.size() || to >= rows.size()) return false;
        rows.add(to, rows.remove(from));
        return true;
    }

    /** {@code current} menurut urutan kurir; yang belum punya tempat di sana menyusul, urutannya tetap. */
    public static List<Long> order(List<Long> current, Manual m) {
        if (m == null) return new ArrayList<>(current);
        List<Long> out = retain(m.ids, current);
        for (Long id : current) if (!out.contains(id)) out.add(id);
        return out;
    }

    /** Yang masih ada di {@code alive}, urutannya tetap. */
    public static List<Long> retain(List<Long> ids, Collection<Long> alive) {
        List<Long> out = new ArrayList<>();
        for (Long id : ids) if (alive.contains(id)) out.add(id);
        return out;
    }

    /** Sisa urutan kurir masih berarti? Tinggal satu titik = tak ada urutan lagi, pesanan tambahan ikut rute otomatis. */
    public static boolean stillOrdered(List<Long> left) {
        return left.size() >= 2;
    }

    /** Satu perhentian untuk {@link #insertAt}; 0,0 = tanpa titik peta. */
    public static final class Stop {
        final double lat, lng;
        final boolean pickup;

        public Stop(double lat, double lng, boolean pickup) {
            this.lat = lat;
            this.lng = lng;
            this.pickup = pickup;
        }

        boolean geo() {
            return this.lat != 0.0 || this.lng != 0.0;
        }
    }

    /**
     * Tempat order baru di urutan kurir: celah dengan tambahan jarak terkecil (garis lurus), tidak melewati
     * kelompok ambil galon di ujung rit. Ambil galon saja = paling akhir. Tanpa titik peta = sesudah pengantaran
     * terakhir. Di depan perhentian pertama hanya kalau posisi kurir diketahui (0,0 = tidak).
     */
    public static int insertAt(List<Stop> route, Stop add, double myLat, double myLng) {
        if (add.pickup) return route.size();
        int end = route.size();
        while (end > 0 && route.get(end - 1).pickup) end--;
        if (!add.geo()) return end;
        int best = end;
        double bestKm = Double.MAX_VALUE;
        Stop prev = new Stop(myLat, myLng, false);
        for (int i = 0; i <= end; i++) {
            Stop next = null;
            for (int j = i; j < route.size() && next == null; j++) if (route.get(j).geo()) next = route.get(j);
            if (prev.geo()) {
                double km = km(prev, add) + (next == null ? 0.0 : km(add, next) - km(prev, next));
                if (km < bestKm - 1e-9) {
                    bestKm = km;
                    best = i;
                }
            }
            if (i < end && route.get(i).geo()) prev = route.get(i);
        }
        return best;
    }

    private static double km(Stop a, Stop b) {
        return SejalurPlanLogic.km(a.lat, a.lng, b.lat, b.lng);
    }

    /**
     * Nomor rute di HP ({@code seq}, 0/null = tanpa nomor) bukan lagi urutan kurir: ada yang terbalik, atau semuanya
     * dikosongkan ("kembalikan urutan otomatis" di web). Berkurang karena Selesai/batal bukan perubahan.
     */
    public static boolean replaced(List<Long> ids, Map<Long, Integer> seq) {
        if (ids.size() < 2) return false;
        int last = 0;
        for (Long id : ids) {
            Integer s = seq.get(id);
            if (s == null || s <= 0) continue;
            if (s < last) return true;
            last = s;
        }
        return last == 0;
    }

    /** Nomor 1..k sudah persis urutan ini? */
    public static boolean numbered(List<Long> ids, Map<Long, Integer> seq) {
        for (int i = 0; i < ids.size(); i++) {
            Integer s = seq.get(ids.get(i));
            if (s != null && s != i + 1) return false;
        }
        return true;
    }

    /**
     * Keadaan sesudah jawaban server untuk pengiriman urutan. @param code kode HTTP; 0 = tak sampai
     *
     * @param complete semua order yang dikirim dikenal server
     * @param tries    berapa kali sudah dijawab "sebagian" untuk versi ini
     */
    public static int stateAfter(int code, boolean complete, int tries) {
        if (code == 200) return complete || tries >= MAX_PARTIAL ? SENT : PENDING;
        return code == 404 || code == 405 ? LOCAL : PENDING;
    }
}
