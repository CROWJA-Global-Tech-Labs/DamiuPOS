package com.crowja.damiupos.db;

import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.util.PhoneUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * "Hapus Duplikat": susun grup pelanggan bernomor sama, lalu lebur tiap grup LEWAT SERVER
 * ({@link SyncApi#mergeCustomers}). Jangan melebur di HP: tombstone biasa tak membawa penanda
 * pelanggan mana yang mewarisinya, jadi hutang, cashback & gift-nya ikut lenyap.
 */
public final class DuplicateMerge {

    /** Server membatasi 10 gabung/menit/perangkat → tunggu lalu ulangi, total lebih dari semenit. */
    static final int RATE_LIMIT_TRIES = 8;

    private DuplicateMerge() { }

    /** Satu pelanggan. {@code pushed} = datanya & seluruh catatannya sudah terkirim ke server. */
    public static final class Row {
        public long id;
        public String uuid, name, phone;
        public boolean pushed, geo, photo;
        public int trx;
    }

    /** Satu orang: {@code uuids} memuat semua salinannya, termasuk {@code survivorUuid}. */
    public static final class Group {
        public String survivorUuid;
        public final List<String> uuids = new ArrayList<>();
    }

    public static final class Plan {
        /** Siap dilebur. */
        public final List<Group> groups = new ArrayList<>();
        /** Grup yang ditunda karena ada salinan yang belum terkirim ke server. */
        public int unsynced;
        /** Salinan yang akan hilang (termasuk grup tertunda) — jangan diberi nomor nama. */
        public final Set<Long> loserIds = new HashSet<>();
    }

    public static final class Outcome {
        public int groups, deleted, skipped;
        /** Pesan grup yang ditolak server (terakhir); null = tak ada. */
        public String skipMessage;
        /** Penyebab berhenti di tengah; null = tuntas atau dihentikan pengguna. */
        public Exception error;
        public boolean stopped;
    }

    public interface Merger {
        /** @return jumlah salinan yang dilebur. */
        int merge(Group g) throws Exception;
    }

    public interface Control {
        boolean stopped();
        void progress(int index);
        void waitForQuota() throws InterruptedException;
    }

    public static Plan plan(List<Row> rows) {
        Map<String, List<Row>> byPhone = new LinkedHashMap<>();
        for (Row r : rows) {
            if (CustomerDao.UMUM_NAME.equalsIgnoreCase(CustomerDao.stripNameSuffix(r.name))) continue;
            if (!PhoneUtils.isMatchable(r.phone)) continue;
            String key = PhoneUtils.canonical(r.phone);
            List<Row> g = byPhone.get(key);
            if (g == null) byPhone.put(key, g = new ArrayList<>());
            g.add(r);
        }
        Plan plan = new Plan();
        for (List<Row> rs : byPhone.values()) {
            if (rs.size() < 2) continue;
            Row winner = rs.get(0);
            boolean ready = true;
            for (Row r : rs) {
                if (better(r, winner)) winner = r;
                if (!r.pushed || r.uuid == null || r.uuid.isEmpty()) ready = false;
            }
            Group g = new Group();
            g.survivorUuid = winner.uuid;
            for (Row r : rs) {
                g.uuids.add(r.uuid);
                if (r.id != winner.id) plan.loserIds.add(r.id);
            }
            if (ready) plan.groups.add(g);
            else plan.unsynced++;
        }
        return plan;
    }

    /** Prioritas: transaksi terbanyak → ada koordinat → ada foto → paling lama (id terkecil). */
    private static boolean better(Row a, Row b) {
        if (a.trx != b.trx) return a.trx > b.trx;
        if (a.geo != b.geo) return a.geo;
        if (a.photo != b.photo) return a.photo;
        return a.id < b.id;
    }

    /** Lebur grup satu per satu. 422 = grup itu saja dilewati; galat lain menghentikan semuanya. */
    public static Outcome run(List<Group> groups, Merger merger, Control ctl) {
        Outcome out = new Outcome();
        for (int i = 0; i < groups.size(); i++) {
            ctl.progress(i);
            for (int tries = 1; ; tries++) {
                if (ctl.stopped()) { out.stopped = true; return out; }
                try {
                    int n = merger.merge(groups.get(i));
                    if (n > 0) { out.groups++; out.deleted += n; }
                    break;
                } catch (SyncApi.SyncException e) {
                    if (e.code == 422) {
                        out.skipped++;
                        out.skipMessage = e.serverMessage();
                        break;
                    }
                    if (e.code != 429 || tries >= RATE_LIMIT_TRIES) { out.error = e; return out; }
                    try {
                        ctl.waitForQuota();
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        out.stopped = true;
                        return out;
                    }
                } catch (Exception e) {
                    out.error = e;
                    return out;
                }
            }
        }
        return out;
    }
}
