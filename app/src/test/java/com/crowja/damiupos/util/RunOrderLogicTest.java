package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.util.RunOrderLogic.Manual;
import com.crowja.damiupos.util.RunOrderLogic.Stop;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

public class RunOrderLogicTest {

    private static final long NOW = 1_800_000_000_000L;
    private static final double LNG = 110.8;

    private static List<Long> ids(long... v) {
        List<Long> out = new ArrayList<>();
        for (long x : v) out.add(x);
        return out;
    }

    private static Manual manual(int state, long... v) {
        return new Manual(NOW, state, state == RunOrderLogic.SENT ? NOW + 2000L : 0L, ids(v));
    }

    private static Map<Long, Integer> seq(int... pairs) {
        Map<Long, Integer> out = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) out.put((long) pairs[i], pairs[i + 1]);
        return out;
    }

    /** Titik di satu jalan lurus, ±km dari depot. */
    private static Stop at(double km) {
        return new Stop(-7.5 - km / 111.2, LNG, false);
    }

    private static Stop pickupAt(double km) {
        return new Stop(-7.5 - km / 111.2, LNG, true);
    }

    // ------------------------------------------------------------------ geser

    @Test
    public void draggingAcrossSeveralRowsKeepsTheOthersInOrder() {
        // A digeser ke bawah B lalu C: RecyclerView melaporkannya satu per satu.
        List<Long> rows = ids(1, 2, 3);
        assertTrue(RunOrderLogic.move(rows, 0, 1));
        assertTrue(RunOrderLogic.move(rows, 1, 2));
        assertEquals(ids(2, 3, 1), rows);
        // dan sekaligus dua baris (kartu dilempar cepat), ke bawah maupun ke atas.
        rows = ids(1, 2, 3, 4);
        assertTrue(RunOrderLogic.move(rows, 0, 2));
        assertEquals(ids(2, 3, 1, 4), rows);
        assertTrue(RunOrderLogic.move(rows, 3, 0));
        assertEquals(ids(4, 2, 3, 1), rows);
    }

    @Test
    public void invalidMovesChangeNothing() {
        List<Long> rows = ids(1, 2);
        assertFalse(RunOrderLogic.move(rows, 0, 0));
        assertFalse(RunOrderLogic.move(rows, -1, 1));
        assertFalse(RunOrderLogic.move(rows, 0, 2));
        assertFalse(RunOrderLogic.move(rows, 5, 0));
        assertFalse(RunOrderLogic.move(null, 0, 1));
        assertEquals(ids(1, 2), rows);
    }

    // ------------------------------------------------------------------ simpan

    @Test
    public void savedOrderSurvivesRestart() {
        Manual m = RunOrderLogic.decode(RunOrderLogic.encode(manual(RunOrderLogic.SENT, 12, 15, 9)));
        assertEquals(NOW, m.at);
        assertEquals(RunOrderLogic.SENT, m.state);
        assertEquals(NOW + 2000L, m.acceptedAt);
        assertEquals(ids(12, 15, 9), m.ids);
    }

    @Test
    public void emptyOrBrokenSettingMeansNoManualOrder() {
        for (String s : new String[]{null, "", " ", "abc", "1|2", "1|0|0|", "1|0|0|x,2", "1|9|0|1,2", "0|0|0|1,2", "1|0|0|0,-3", "1|0|0|1,2|5"}) {
            assertNull(String.valueOf(s), RunOrderLogic.decode(s));
        }
        assertEquals("", RunOrderLogic.encode(null));
        assertEquals("", RunOrderLogic.encode(manual(RunOrderLogic.PENDING)));
    }

    @Test
    public void duplicateAndInvalidIdsAreDropped() {
        assertEquals(ids(3, 1), new Manual(1L, 0, 0L, Arrays.asList(3L, null, 1L, 3L, 0L, -2L)).ids);
    }

    @Test
    public void versionsAlwaysGrowEvenWhenThePhoneClockGoesBack() {
        Manual m = manual(RunOrderLogic.PENDING, 1, 2);
        assertEquals(NOW + 5L, RunOrderLogic.nextVersion(m, NOW + 5L));
        assertEquals(NOW + 1L, RunOrderLogic.nextVersion(m, NOW));
        assertEquals(NOW + 1L, RunOrderLogic.nextVersion(m, NOW - 3_600_000L));
        assertTrue(RunOrderLogic.nextVersion(null, 0L) > 0L);
    }

    // ------------------------------------------------------------------ tampil

    @Test
    public void listFollowsTheDraggedOrderWhateverThePlannerSays() {
        Manual m = manual(RunOrderLogic.PENDING, 3, 1, 2);
        assertEquals(ids(3, 1, 2), RunOrderLogic.order(ids(1, 2, 3), m));
        // yang selesai keluar, sisanya tetap; order baru menyusul sampai diberi tempat
        assertEquals(ids(3, 2), RunOrderLogic.order(ids(2, 3), m));
        assertEquals(ids(3, 1, 2, 9, 8), RunOrderLogic.order(ids(9, 1, 2, 8, 3), m));
        assertEquals(ids(2, 1), RunOrderLogic.order(ids(2, 1), null));
        assertEquals(ids(), RunOrderLogic.order(ids(), m));
    }

    // ------------------------------------------------------------------ sisipkan

    @Test
    public void newOrderGoesWhereTheDetourIsSmallest() {
        List<Stop> route = Arrays.asList(at(1), at(3), at(6));
        assertEquals(2, RunOrderLogic.insertAt(route, at(4), 0, 0));
        assertEquals(1, RunOrderLogic.insertAt(route, at(2), 0, 0));
        assertEquals(3, RunOrderLogic.insertAt(route, at(7), 0, 0));
    }

    @Test
    public void theCouriersOwnOrderIsNotSortedByTheInsert() {
        // Kurir sengaja ke titik terjauh dulu: order dekat titik terjauh tetap di awal.
        List<Stop> route = Arrays.asList(at(6), at(1), at(3));
        assertEquals(1, RunOrderLogic.insertAt(route, at(5), 0, 0));
    }

    @Test
    public void beforeTheFirstStopOnlyWhenThePositionIsKnown() {
        List<Stop> route = Arrays.asList(at(3), at(6));
        Stop me = at(1);
        assertEquals(0, RunOrderLogic.insertAt(route, at(2), me.lat, me.lng));
        assertEquals(1, RunOrderLogic.insertAt(route, at(2), 0, 0));
    }

    @Test
    public void pickupGoesLastAndSalesNeverPassTheTrailingPickups() {
        List<Stop> route = Arrays.asList(at(1), at(3), pickupAt(8));
        assertEquals(3, RunOrderLogic.insertAt(route, pickupAt(2), 0, 0));
        assertEquals(2, RunOrderLogic.insertAt(route, at(9), 0, 0));
        assertEquals(2, RunOrderLogic.insertAt(route, new Stop(0, 0, false), 0, 0));
        // rit berisi ambil galon saja: yang menunggu air didahulukan
        assertEquals(0, RunOrderLogic.insertAt(Collections.singletonList(pickupAt(2)), at(9), 0, 0));
    }

    @Test
    public void stopsWithoutCoordinatesDoNotConfuseTheInsert() {
        Stop none = new Stop(0, 0, false);
        assertEquals(2, RunOrderLogic.insertAt(Arrays.asList(none, at(1), none, at(5)), at(3), 0, 0));
        assertEquals(2, RunOrderLogic.insertAt(Arrays.asList(none, none), at(3), 0, 0));
        assertEquals(0, RunOrderLogic.insertAt(Collections.<Stop>emptyList(), at(3), 0, 0));
        Stop me = at(1);
        assertEquals(0, RunOrderLogic.insertAt(Collections.<Stop>emptyList(), at(3), me.lat, me.lng));
    }

    // ------------------------------------------------------------------ sinkron

    @Test
    public void pulledNumbersWaitUntilTheServerHasTheDraggedOrder() {
        Manual pending = manual(RunOrderLogic.PENDING, 1, 2);
        assertTrue(pending.keepsSeq(1L, NOW + 9_999_999L));
        assertFalse("order di luar rit", pending.keepsSeq(7L, NOW));
        Manual sent = manual(RunOrderLogic.SENT, 1, 2);
        assertTrue("diminta sebelum server menerimanya", sent.keepsSeq(1L, NOW + 1999L));
        assertFalse(sent.keepsSeq(1L, NOW + 2001L));
        assertTrue("server lama: dijaga terus", manual(RunOrderLogic.LOCAL, 1, 2).keepsSeq(2L, Long.MAX_VALUE));
    }

    @Test
    public void aClockSetBackDoesNotBlockTheOfficeOrder() {
        Manual sent = manual(RunOrderLogic.SENT, 1, 2);
        assertTrue("tarikan lambat", sent.keepsSeq(1L, sent.acceptedAt - 120_000L));
        assertFalse("jam HP mundur dua jam", sent.keepsSeq(1L, sent.acceptedAt - 7_200_000L));
        assertTrue("belum terkirim: tetap dijaga", manual(RunOrderLogic.PENDING, 1, 2).keepsSeq(1L, NOW - 7_200_000L));
    }

    @Test
    public void oneStopLeftIsNoLongerAnOrder() {
        Manual m = manual(RunOrderLogic.SENT, 5, 1, 4);
        assertTrue(RunOrderLogic.stillOrdered(RunOrderLogic.retain(m.ids, Arrays.asList(4L, 5L, 9L))));
        assertFalse("sisa satu, tambahan ikut rute otomatis",
                RunOrderLogic.stillOrdered(RunOrderLogic.retain(m.ids, Arrays.asList(4L, 8L, 9L))));
        assertFalse(RunOrderLogic.stillOrdered(RunOrderLogic.retain(m.ids, Collections.<Long>emptyList())));
    }

    @Test
    public void officeOrderReplacesTheDraggedOne() {
        List<Long> order = ids(3, 1, 2);
        assertFalse(RunOrderLogic.replaced(order, seq(3, 1, 1, 2, 2, 3)));
        assertTrue(RunOrderLogic.replaced(order, seq(1, 1, 2, 2, 3, 3)));
        assertTrue("dikosongkan di web", RunOrderLogic.replaced(order, seq(1, 0, 2, 0, 3, 0)));
    }

    @Test
    public void finishedOrMissingStopsAreNotAReplacement() {
        List<Long> order = ids(3, 1, 2);
        assertFalse(RunOrderLogic.replaced(order, seq(1, 2, 2, 3)));
        assertFalse("belum dikenal server = tanpa nomor", RunOrderLogic.replaced(order, seq(3, 1, 1, 0, 2, 3)));
        assertFalse(RunOrderLogic.replaced(ids(3), seq(3, 0)));
        assertFalse(RunOrderLogic.replaced(ids(), seq()));
        // nomor melompat karena order lain disisipkan server di antaranya
        assertFalse(RunOrderLogic.replaced(order, seq(3, 4, 1, 9, 2, 12)));
    }

    @Test
    public void numberingIsRewrittenOnlyWhenNeeded() {
        List<Long> order = ids(3, 1, 2);
        assertTrue(RunOrderLogic.numbered(order, seq(3, 1, 1, 2, 2, 3)));
        assertFalse(RunOrderLogic.numbered(order, seq(3, 1, 1, 3, 2, 2)));
        assertFalse(RunOrderLogic.numbered(order, seq(3, 1, 1, 2, 2, 0)));
        assertTrue("baris yang sedang tak ada dilewati", RunOrderLogic.numbered(order, seq(3, 1, 2, 3)));
    }

    @Test
    public void serverAnswersDecideWhetherToSendAgain() {
        assertEquals(RunOrderLogic.SENT, RunOrderLogic.stateAfter(200, true, 0));
        assertEquals("order baru belum terdorong", RunOrderLogic.PENDING, RunOrderLogic.stateAfter(200, false, 0));
        assertEquals("tidak diulang selamanya", RunOrderLogic.SENT, RunOrderLogic.stateAfter(200, false, RunOrderLogic.MAX_PARTIAL));
        assertEquals(RunOrderLogic.LOCAL, RunOrderLogic.stateAfter(404, false, 0));
        assertEquals(RunOrderLogic.LOCAL, RunOrderLogic.stateAfter(405, false, 0));
        for (int code : new int[]{0, 401, 422, 429, 500, 503}) {
            assertEquals(String.valueOf(code), RunOrderLogic.PENDING, RunOrderLogic.stateAfter(code, false, 0));
        }
    }

    @Test
    public void ordersLeavingTheTripKeepTheRestAndTheVersion() {
        Manual m = manual(RunOrderLogic.SENT, 5, 2, 8);
        Manual left = m.withIds(RunOrderLogic.retain(m.ids, new HashSet<>(ids(8, 5, 99))));
        assertEquals(ids(5, 8), left.ids);
        assertEquals(m.at, left.at);
        assertEquals(m.acceptedAt, left.acceptedAt);
    }
}
