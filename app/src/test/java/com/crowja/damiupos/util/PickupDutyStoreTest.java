package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.util.PickupDutyStore.Dropped;
import com.crowja.damiupos.util.PickupDutyStore.Op;
import com.crowja.damiupos.util.PickupDutyStore.Pending;
import com.crowja.damiupos.util.PickupDutyStore.Pickup;
import com.crowja.damiupos.util.PickupDutyStore.Reply;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PickupDutyStoreTest {

    private static final String TODAY = "2027-01-03";
    private static final String TOMORROW = "2027-01-04";
    private static final long NOW = 1_800_000_000_000L;

    private static final class MapBacking implements PickupDutyStore.Backing {
        final Map<String, String> map = new HashMap<>();

        @Override
        public String get(String key, String defaultValue) {
            String v = map.get(key);
            return v != null ? v : defaultValue;
        }

        @Override
        public void set(String key, String value) {
            map.put(key, value);
        }
    }

    private MapBacking disk;
    private PickupDutyStore store;

    @Before
    public void setUp() {
        disk = new MapBacking();
        store = new PickupDutyStore(disk);
    }

    /** Aplikasi dimatikan lalu dibuka lagi: objek baru, isi penyimpanan sama. */
    private PickupDutyStore restarted() {
        return new PickupDutyStore(disk);
    }

    private static Pending sale(String uuid, String staff) {
        Pending p = new Pending();
        p.saleUuid = uuid;
        p.saleName = "Bu Ani";
        p.saleGalon = 10;
        p.lat = -7.5;
        p.lng = 110.7;
        p.doneAt = TODAY + " 14:20:00";
        p.staffUuid = staff;
        return p;
    }

    private static Pickup pickup(String uuid) {
        Pickup p = new Pickup();
        p.uuid = uuid;
        p.name = "Pak Budi";
        p.galon = 3;
        p.distanceM = 80;
        p.source = PickupNearbyLogic.SRC_OPEN;
        return p;
    }

    private static Op op(String sale, String pickup, String action, long atMs) {
        return Op.of(sale(sale, "rafi"), pickup(pickup), action, "Kendaraan penuh", 30, 100, TODAY + " 14:21:00", atMs);
    }

    // ---- belum terjawab

    @Test
    public void pendingSurvivesRestartAndIsNotDuplicated() {
        store.addPending(sale("s1", "rafi"));
        store.addPending(sale("s1", "rafi"));
        List<Pending> got = restarted().pendingFor("rafi", TODAY);
        assertEquals(1, got.size());
        assertEquals("Bu Ani", got.get(0).saleName);
        assertEquals(10, got.get(0).saleGalon);
        assertEquals(-7.5, got.get(0).lat, 0);
        assertEquals(110.7, got.get(0).lng, 0);
    }

    @Test
    public void onlyTheStaffWhoFinishedTheSaleIsAsked() {
        store.addPending(sale("s1", "rafi"));
        assertTrue(store.pendingFor("zaky", TODAY).isEmpty());
        assertTrue(store.pendingFor(null, TODAY).isEmpty());
        assertEquals("staf lain tak menghapusnya", 1, store.pendingFor("rafi", TODAY).size());
        store.addPending(sale("s2", ""));
        assertEquals("HP tanpa login staf", 1, store.pendingFor(null, TODAY).size());
    }

    @Test
    public void pendingEndsWithItsDay() {
        store.addPending(sale("s1", "rafi"));
        assertTrue(store.pendingFor("rafi", TOMORROW).isEmpty());
        assertTrue("dibuang, bukan disembunyikan", restarted().pendingFor("rafi", TODAY).isEmpty());
    }

    @Test
    public void unusableSalesAreIgnored() {
        store.addPending(null);
        store.addPending(sale("", "rafi"));
        Pending noTime = sale("s1", "rafi");
        noTime.doneAt = "";
        store.addPending(noTime);
        assertTrue(store.pendingFor("rafi", TODAY).isEmpty());
    }

    @Test
    public void shownButUnansweredPopupComesBackAfterKill() {
        store.addPending(sale("s1", "rafi"));
        store.markShown("s1", pickup("p1"));
        store.markShown("s1", pickup("p1"));
        store.markShown("lain", pickup("p2"));

        PickupDutyStore again = restarted();
        // Server tak mengirim p1 lagi (sudah "tampil"), jadi pemeriksaan sukses pun tak boleh membuangnya.
        assertFalse(again.finishPending("s1", true));
        List<Pickup> shown = again.pendingFor("rafi", TODAY).get(0).shown;
        assertEquals(1, shown.size());
        assertEquals("Pak Budi", shown.get(0).name);
        assertEquals(80, shown.get(0).distanceM);
        assertEquals(PickupNearbyLogic.SRC_OPEN, shown.get(0).source);

        again.markAnswered("s1", "p1", TODAY);
        assertTrue(again.finishPending("s1", true));
        assertTrue(again.pendingFor("rafi", TODAY).isEmpty());
    }

    @Test
    public void offlineCheckKeepsThePendingSale() {
        store.addPending(sale("s1", "rafi"));
        store.markAnswered("s1", "p1", TODAY);
        assertFalse(store.finishPending("s1", false));
        assertEquals(1, restarted().pendingFor("rafi", TODAY).size());
        assertTrue(store.finishPending("s1", true));
        assertTrue("sudah tak ada = tuntas", store.finishPending("s1", false));
    }

    @Test
    public void switchingTheRuleOffDropsQuestionsButNotReports() {
        store.addPending(sale("s1", "rafi"));
        store.enqueue(op("s1", "p1", PickupDutyLogic.ACTION_SHOWN, NOW));
        store.clearPending();
        assertTrue(store.pendingFor("rafi", TODAY).isEmpty());
        assertEquals(1, store.outbox().size());
    }

    // ---- sekali per hari, janji

    @Test
    public void pickupIsAskedOncePerDay() {
        assertFalse(store.isAsked("p1", TODAY));
        store.markAnswered("s1", "p1", TODAY);
        store.markAnswered("s2", "p1", TODAY);
        assertTrue(restarted().isAsked("p1", TODAY));
        assertFalse(store.isAsked("p2", TODAY));
        assertFalse(store.isAsked("p1", TOMORROW));
        store.markAnswered("s3", "p9", TOMORROW);
        assertFalse("catatan kemarin ikut terhapus", store.isAsked("p1", TODAY));
    }

    @Test
    public void promisesLastOneDayAndCanBeTakenBack() {
        store.promise("p1", "s1", 3, TODAY);
        store.promise("p1", "s1", 1.5, TODAY);
        store.promise("p2", "s1", 3, TODAY);
        assertEquals(2, restarted().promisedToday(TODAY).size());
        assertEquals(1.5, store.promisedToday(TODAY).get(0).cut, 0);
        assertTrue(store.promisedToday(TOMORROW).isEmpty());
        store.unpromise("p1");
        assertEquals("p2", store.promisedToday(TODAY).get(0).pickupUuid);
    }

    // ---- kotak keluar

    @Test
    public void flushSendsInOrderAndEmptiesTheBox() {
        store.enqueue(op("s1", "p1", PickupDutyLogic.ACTION_SHOWN, NOW));
        store.enqueue(op("s1", "p1", PickupDutyLogic.ACTION_REFUSE, NOW + 1));
        List<Op> sent = new ArrayList<>();
        restarted().flush(o -> {
            sent.add(o);
            return new Reply(200, "", "tampil", "");
        }, NOW + 2);
        assertEquals(2, sent.size());
        assertEquals("tampil", sent.get(0).action);
        assertEquals("tolak", sent.get(1).action);
        assertEquals("Kendaraan penuh", sent.get(1).reason);
        assertEquals(30, sent.get(1).percent);
        assertEquals(100, sent.get(1).radiusM);
        assertEquals("rafi", sent.get(1).staffUuid);
        assertEquals(TODAY + " 14:20:00", sent.get(1).doneAt);
        assertTrue(store.outbox().isEmpty());
    }

    @Test
    public void unsyncedSaleWaitsWithoutBlockingOthers() {
        store.enqueue(op("s1", "p1", PickupDutyLogic.ACTION_SHOWN, NOW));
        store.enqueue(op("s1", "p1", PickupDutyLogic.ACTION_TAKE, NOW));
        store.enqueue(op("s2", "p2", PickupDutyLogic.ACTION_SHOWN, NOW));
        List<String> tried = new ArrayList<>();
        store.flush(o -> {
            tried.add(o.saleUuid + ":" + o.action);
            return o.saleUuid.equals("s1") ? new Reply(409, "{\"code\":\"sale_not_synced\"}", "", "")
                    : new Reply(200, "", "tampil", "");
        }, NOW);
        assertEquals("'ambil' tak mendahului 'tampil'", Arrays.asList("s1:tampil", "s2:tampil"), tried);
        assertEquals(2, store.outbox().size());

        tried.clear();
        store.flush(o -> {
            tried.add(o.saleUuid + ":" + o.action);
            return new Reply(200, "", "janji", "");
        }, NOW);
        assertEquals(Arrays.asList("s1:tampil", "s1:ambil"), tried);
        assertTrue(store.outbox().isEmpty());
    }

    @Test
    public void networkFailureStopsAndKeepsEverything() {
        store.enqueue(op("s1", "p1", PickupDutyLogic.ACTION_SHOWN, NOW));
        store.enqueue(op("s2", "p2", PickupDutyLogic.ACTION_SHOWN, NOW));
        int[] calls = {0};
        store.flush(o -> {
            calls[0]++;
            return new Reply(0, "", "", "");
        }, NOW);
        assertEquals(1, calls[0]);
        assertEquals(2, store.outbox().size());
    }

    @Test
    public void permanentRejectionAndOldReportsAreDropped() {
        store.enqueue(op("lama", "p0", PickupDutyLogic.ACTION_SHOWN, NOW - PickupDutyStore.EXPIRE_AFTER_MS - 1));
        store.enqueue(op("s1", "p1", PickupDutyLogic.ACTION_SHOWN, NOW));
        List<String> tried = new ArrayList<>();
        store.flush(o -> {
            tried.add(o.saleUuid);
            return new Reply(422, "{}", "", "bukan galon kembali");
        }, NOW);
        assertEquals(Arrays.asList("s1"), tried);
        assertTrue(store.outbox().isEmpty());
    }

    @Test
    public void refusedClaimFreesTheCourier() {
        store.promise("p1", "s1", 3, TODAY);
        store.promise("p2", "s1", 3, TODAY);
        Op lost = op("s1", "p1", PickupDutyLogic.ACTION_TAKE, NOW);
        lost.cut = 1.5;
        store.enqueue(lost);
        store.enqueue(op("s1", "p2", PickupDutyLogic.ACTION_TAKE, NOW));
        List<Dropped> dropped = store.flush(o -> o.pickupUuid.equals("p1")
                ? new Reply(200, "", "gugur", "Pesanan sudah diambil HP lain.")
                : new Reply(200, "", "janji", null), NOW);
        assertEquals(1, dropped.size());
        assertEquals("p1", dropped.get(0).op.pickupUuid);
        assertEquals("Pak Budi", dropped.get(0).op.pickupName);
        assertEquals("Pesanan sudah diambil HP lain.", dropped.get(0).message);
        assertEquals(PickupDutyStore.Why.REFUSED, dropped.get(0).why);
        assertEquals("kabar susulannya tahu ada poin yang dipertaruhkan", 1.5, dropped.get(0).op.cut, 0);
        assertEquals(1, store.promisedToday(TODAY).size());
        assertEquals("p2", store.promisedToday(TODAY).get(0).pickupUuid);
    }

    @Test
    public void everySavedTakeThatDoesNotCountIsReported() {
        store.enqueue(op("s0", "basi", PickupDutyLogic.ACTION_TAKE, NOW - PickupDutyStore.EXPIRE_AFTER_MS - 1));
        store.enqueue(op("s0", "basi2", PickupDutyLogic.ACTION_SHOWN, NOW - PickupDutyStore.EXPIRE_AFTER_MS - 1));
        for (String p : new String[]{"batal", "tolak", "telat", "lewat", "oke", "diambil"}) {
            store.promise(p, "s1", 3, TODAY);
            store.enqueue(op("s1", p, PickupDutyLogic.ACTION_TAKE, NOW));
        }
        List<String> out = new ArrayList<>();
        for (Dropped d : store.flush(o -> {
            switch (o.pickupUuid) {
                case "batal": return new Reply(200, "", "diabaikan", "", false);
                case "tolak": return new Reply(422, "{}", "", "");
                case "telat": return new Reply(200, "", "janji", "", false);
                case "lewat": return new Reply(200, "", "lewat", "", false);
                case "diambil": return new Reply(200, "", "diambil", "", false);
                default: return new Reply(200, "", "janji", "", true);
            }
        }, NOW)) out.add(d.op.pickupUuid + ":" + d.why);
        assertEquals(Arrays.asList("basi:UNRECORDED", "batal:GONE", "tolak:UNRECORDED", "telat:LATE", "lewat:LATE"), out);
        assertEquals("chip tinggal di yang berlaku", 2, store.promisedToday(TODAY).size());
        assertTrue(store.outbox().isEmpty());
    }

    @Test
    public void reportQueuedDuringFlushIsKept() {
        store.enqueue(op("s1", "p1", PickupDutyLogic.ACTION_SHOWN, NOW));
        store.flush(o -> {
            store.enqueue(op("s1", "p1", PickupDutyLogic.ACTION_REFUSE, NOW));
            return new Reply(200, "", "tampil", "");
        }, NOW);
        assertEquals(1, store.outbox().size());
        assertEquals("tolak", store.outbox().get(0).action);
    }

    @Test
    public void corruptStorageReadsAsEmpty() {
        disk.map.put(PickupDutyStore.KEY_PENDING, "{rusak");
        disk.map.put(PickupDutyStore.KEY_OUTBOX, "null");
        disk.map.put(PickupDutyStore.KEY_ASKED, "[1,null,{\"pickupUuid\":\"p1\",\"day\":\"" + TODAY + "\"}]");
        assertTrue(store.pendingFor("rafi", TODAY).isEmpty());
        assertTrue(store.outbox().isEmpty());
        assertTrue(store.isAsked("p1", TODAY));
        store.addPending(sale("s1", "rafi"));
        assertEquals(1, store.pendingFor("rafi", TODAY).size());
    }

    // ---- pop-up

    @Test
    public void questionsPutUnansweredPopUpsFirstAndSkipAskedOnes() {
        store.addPending(sale("s1", "rafi"));
        store.addPending(sale("s2", "rafi"));
        store.markShown("s1", pickup("p2"));
        store.markAnswered("s2", "p3", TODAY);
        List<Pickup> q = restarted().questions("s1", Arrays.asList(pickup("p1"), pickup("p2"), pickup("p3")), TODAY);
        assertEquals(2, q.size());
        assertEquals("p2", q.get(0).uuid);
        assertEquals("p1", q.get(1).uuid);
        assertTrue(store.questions("tak-ada", Arrays.asList(pickup("p1")), TODAY).isEmpty());
    }

    @Test
    public void shownIsReportedOnceEvenAfterAKill() {
        store.addPending(sale("s1", "rafi"));
        Pickup p = pickup("p1");
        p.percent = 30;
        p.radiusM = 100;
        assertTrue(store.shown(op("s1", "p1", PickupDutyLogic.ACTION_SHOWN, NOW), p));
        assertFalse(restarted().shown(op("s1", "p1", PickupDutyLogic.ACTION_SHOWN, NOW + 1), p));
        assertEquals(1, store.outbox().size());
        Pickup again = store.questions("s1", new ArrayList<Pickup>(), TODAY).get(0);
        assertEquals("angka yang dulu tertulis di pop-up", 30, again.percent);
        assertEquals(100, again.radiusM);
    }

    @Test
    public void shownWithoutAPendingSaleReportsNothing() {
        assertFalse(store.shown(op("s1", "p1", PickupDutyLogic.ACTION_SHOWN, NOW), pickup("p1")));
        assertTrue(store.outbox().isEmpty());
    }

    @Test
    public void answersAreQueuedAfterShownAndNotAskedAgain() {
        store.addPending(sale("s1", "rafi"));
        store.shown(op("s1", "p1", PickupDutyLogic.ACTION_SHOWN, NOW), pickup("p1"));
        store.shown(op("s1", "p2", PickupDutyLogic.ACTION_SHOWN, NOW), pickup("p2"));
        Op take = op("s1", "p1", PickupDutyLogic.ACTION_TAKE, NOW);
        take.cut = 3;
        store.answer(take, TODAY);
        store.answer(op("s1", "p2", PickupDutyLogic.ACTION_REFUSE, NOW), TODAY);
        assertEquals(Arrays.asList("tampil", "tampil", "ambil", "tolak"), actions());
        assertEquals(1, store.promisedToday(TODAY).size());
        assertEquals("p1", store.promisedToday(TODAY).get(0).pickupUuid);
        assertEquals(3, store.promisedToday(TODAY).get(0).cut, 0);
        assertTrue(store.questions("s1", Arrays.asList(pickup("p1"), pickup("p2")), TODAY).isEmpty());
        assertTrue(store.finishPending("s1", true));
    }

    @Test
    public void refusalWithoutACutIsStillReported() {
        store.addPending(sale("s1", "rafi"));
        Pickup p = pickup("p1");   // percent 0
        store.shown(Op.of(sale("s1", "rafi"), p, PickupDutyLogic.ACTION_SHOWN, "", 0, 100, TODAY + " 14:21:00", NOW), p);
        store.answer(Op.of(sale("s1", "rafi"), p, PickupDutyLogic.ACTION_REFUSE, "Kendaraan penuh", 0, 100,
                TODAY + " 14:22:00", NOW), TODAY);
        List<Op> sent = new ArrayList<>();
        store.flush(o -> {
            sent.add(o);
            return new Reply(200, "", "ditolak", "");
        }, NOW);
        assertEquals(2, sent.size());
        assertEquals("tolak", sent.get(1).action);
        assertEquals("Kendaraan penuh", sent.get(1).reason);
        assertEquals(0, sent.get(1).percent);
        assertTrue(store.outbox().isEmpty());
    }

    @Test
    public void offlineAnswersLeaveTheSaleForTheNextServerCheck() {
        store.addPending(sale("s1", "rafi"));
        store.shown(op("s1", "p1", PickupDutyLogic.ACTION_SHOWN, NOW), pickup("p1"));
        store.answer(op("s1", "p1", PickupDutyLogic.ACTION_REFUSE, NOW), TODAY);
        assertFalse(store.finishPending("s1", false));
        assertEquals(1, restarted().pendingFor("rafi", TODAY).size());
        List<Pickup> q = store.questions("s1", Arrays.asList(pickup("p1"), pickup("p9")), TODAY);
        assertEquals(1, q.size());
        assertEquals("p9", q.get(0).uuid);
    }

    @Test
    public void cancelledSaleIsNoLongerAsked() {
        store.addPending(sale("s1", "rafi"));
        store.addPending(sale("s2", "rafi"));
        store.dropPending("s1");
        store.dropPending("tak-ada");
        assertEquals(1, store.pendingFor("rafi", TODAY).size());
        assertEquals("s2", store.pendingFor("rafi", TODAY).get(0).saleUuid);
    }

    private List<String> actions() {
        List<String> out = new ArrayList<>();
        for (Op o : store.outbox()) out.add(o.action);
        return out;
    }
}
