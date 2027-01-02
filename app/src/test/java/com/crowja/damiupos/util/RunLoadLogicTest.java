package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.DeliveryPlanner;
import com.crowja.damiupos.model.Transaction;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

public class RunLoadLogicTest {

    private TimeZone prev;
    private long now;
    private long nextId;

    @Before public void wib() {
        prev = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"));
        now = Ts.millis("2026-10-29 08:30:00");
        nextId = 1;
    }

    @After public void restore() {
        TimeZone.setDefault(prev);
    }

    // ------------------------------------------------------------------ bahan

    private Transaction order(String name, int galon) {
        Transaction t = new Transaction();
        t.setId(nextId++);
        t.setType(Transaction.TYPE_JUAL);
        t.setDeliveryStatus(Transaction.DELIVERY_PENDING);
        t.setCustomerName(name);
        t.setJumlahGalon(galon);
        return t;
    }

    private Transaction due(String name, int galon, String hhmmDue, String hhmmDepart) {
        Transaction t = order(name, galon);
        t.setPriorityLevel(1);
        t.setDeliveryDueAt("2026-10-29 " + hhmmDue + ":00");
        t.setDeliveryDepartBy("2026-10-29 " + hhmmDepart + ":00");
        return t;
    }

    private Transaction pickup(String name, int galon) {
        Transaction t = order(name, galon);
        t.setType(Transaction.TYPE_KEMBALI);
        return t;
    }

    private static RunLoadLogic.Row<String> row(String name, boolean pickup, Object... need) {
        Map<String, Integer> m = new LinkedHashMap<>();
        int g = 0;
        for (int i = 0; i < need.length; i += 2) {
            m.put((String) need[i], (Integer) need[i + 1]);
            g += (Integer) need[i + 1];
        }
        return new RunLoadLogic.Row<>(name, m, g, pickup);
    }

    private static Map<String, Integer> budget(Object... kv) {
        Map<String, Integer> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], (Integer) kv[i + 1]);
        return m;
    }

    private static List<String> names(List<RunLoadLogic.Row<String>> rows) {
        List<String> out = new ArrayList<>();
        for (RunLoadLogic.Row<String> r : rows) out.add(r.order);
        return out;
    }

    private static List<String> custs(List<Transaction> rows) {
        List<String> out = new ArrayList<>();
        for (Transaction t : rows) out.add(t.getCustomerName());
        return out;
    }

    private static HashSet<Long> ids(Transaction... rows) {
        HashSet<Long> out = new HashSet<>();
        for (Transaction t : rows) out.add(t.getId());
        return out;
    }

    // ------------------------------------------------------------------ galon dan teks

    @Test public void pickupsAndBrokenNumbersWeighNothing() {
        Transaction visit = pickup("Kunjungan", 0);
        assertEquals(0, RunLoadLogic.load(pickup("Ambil", 7)));
        assertEquals(0, RunLoadLogic.load(visit));
        assertEquals(0, RunLoadLogic.load(order("Minus", -3)));
        assertEquals(0, RunLoadLogic.load((Transaction) null));
        assertEquals(5, RunLoadLogic.load(Arrays.asList(order("A", 5), pickup("B", 9), null)));
    }

    @Test public void loadMatchesThePlanner() {
        List<Transaction> q = Arrays.asList(order("A", 4), pickup("B", 6), order("C", 0), order("D", 11));
        assertEquals(DeliveryPlanner.plan(q, 0, 0, 0, DeliveryPlanner.MODE_NEAREST, now).get(0).galon, RunLoadLogic.load(q));
    }

    @Test public void texts() {
        assertEquals("7 pesanan · 24 dari 25 galon", RunLoadLogic.headline(7, 24, 25));
        assertEquals("7 pesanan · 24 galon", RunLoadLogic.headline(7, 24, 0));
        assertEquals("34/36 galon", RunLoadLogic.meter(34, 36));
        assertEquals("34 galon", RunLoadLogic.meter(34, 0));
        assertEquals("", RunLoadLogic.overLine(36, 36));
        assertEquals("⚠ Melebihi muatan 1 galon", RunLoadLogic.overLine(37, 36));
        assertEquals("", RunLoadLogic.overLine(99, 0));
    }

    // ------------------------------------------------------------------ memilih menurut jumlah

    @Test public void fullAmountTakesEverySaleInOrder() {
        List<RunLoadLogic.Row<String>> rows = Arrays.asList(
                row("A", false, "MIN", 2), row("Ambil", true, "MIN", 3), row("B", false, "MIN", 1, "BIO", 2));
        Map<String, Integer> totals = RunLoadLogic.totals(rows);
        assertEquals(budget("MIN", 3, "BIO", 2), totals);
        assertEquals(Arrays.asList("A", "B"), names(RunLoadLogic.pick(rows, totals, false)));
        assertEquals(Arrays.asList("A", "Ambil", "B"), names(RunLoadLogic.pick(rows, totals, true)));
        assertEquals(1, RunLoadLogic.pickups(rows));
        assertEquals("ambil galon tak menambah muatan", 5, RunLoadLogic.galon(rows));
    }

    @Test public void oneShortSkipsThatWholeOrderAndStillTriesTheNext() {
        List<RunLoadLogic.Row<String>> rows = Arrays.asList(
                row("Besar", false, "MIN", 5), row("Kecil", false, "MIN", 2), row("Lain", false, "MIN", 3));
        assertEquals(Arrays.asList("Kecil"), names(RunLoadLogic.pick(rows, budget("MIN", 4), false)));
        assertEquals(Arrays.asList("Besar", "Kecil"), names(RunLoadLogic.pick(rows, budget("MIN", 9), false)));
    }

    @Test public void skippedOrderGivesNothingBackHalfTaken() {
        // MIN-nya muat, BIO-nya tidak: MIN itu tetap tersedia untuk pesanan berikutnya.
        List<RunLoadLogic.Row<String>> rows = Arrays.asList(row("Campur", false, "MIN", 2, "BIO", 1), row("B", false, "MIN", 2));
        assertEquals(Arrays.asList("B"), names(RunLoadLogic.pick(rows, budget("MIN", 2, "BIO", 0), false)));
        assertEquals("produk tanpa isian = tak dibawa", Arrays.asList("B"), names(RunLoadLogic.pick(rows, budget("MIN", 2), false)));
    }

    @Test public void galonTypesOfOneProductAreSeparate() {
        List<RunLoadLogic.Row<String>> rows = Arrays.asList(row("A", false, "MIN\u0001KRN", 2), row("B", false, "MIN\u0001BTL", 2));
        assertEquals(Arrays.asList("B"), names(RunLoadLogic.pick(rows, budget("MIN\u0001KRN", 1, "MIN\u0001BTL", 2), false)));
    }

    @Test public void orderWithoutProductDetailAlwaysRides() {
        List<RunLoadLogic.Row<String>> rows = Arrays.asList(row("A", false, "MIN", 2), row("Tanpa rincian", false));
        assertEquals(Arrays.asList("Tanpa rincian"), names(RunLoadLogic.pick(rows, budget("MIN", 0), false)));
        assertEquals(Collections.emptyList(), names(RunLoadLogic.pick(rows.subList(0, 1), budget("MIN", 0), true)));
    }

    @Test public void pickLeavesTheAmountsAlone() {
        Map<String, Integer> b = budget("MIN", 2);
        List<RunLoadLogic.Row<String>> rows = Arrays.asList(row("A", false, "MIN", 2));
        RunLoadLogic.pick(rows, b, false);
        assertEquals(budget("MIN", 2), b);
        assertEquals(Arrays.asList("A"), names(RunLoadLogic.pick(rows, b, false)));
    }

    @Test public void sameLoadSpotsAnEditedOrder() {
        assertTrue(row("A", false, "MIN", 2).sameLoad(row("A", false, "MIN", 2)));
        assertFalse(row("A", false, "MIN", 2).sameLoad(row("A", false, "MIN", 3)));
        assertFalse(row("A", false, "MIN", 2).sameLoad(row("A", false, "BIO", 2)));
        assertFalse(row("A", false, "MIN", 2).sameLoad(row("A", true, "MIN", 2)));
        assertFalse(row("A", false, "MIN", 2).sameLoad(null));
        // tanpa rincian: jumlah galonnya yang dibandingkan
        assertFalse(new RunLoadLogic.Row<>("A", budget(), 2, false).sameLoad(new RunLoadLogic.Row<>("A", budget(), 4, false)));
    }

    // ------------------------------------------------------------------ kirim mulai

    @Test public void ordersBeforeTheirStartTimeStayOut() {
        Transaction a = order("A", 2), early = order("Nanti", 3), p = pickup("Ambil", 1);
        assertEquals(Arrays.asList("A", "Ambil"), custs(RunLoadLogic.dueNow(Arrays.asList(a, early, p), Arrays.asList(early))));
        assertEquals(Arrays.asList("A", "Nanti"), custs(RunLoadLogic.dueNow(Arrays.asList(a, early), new ArrayList<>())));
    }

    @Test public void whenNothingElseIsLeftAllRideAndTheGateAsks() {
        Transaction e1 = order("N1", 2), e2 = order("N2", 3), p = pickup("Ambil", 1);
        assertEquals(Arrays.asList("N1", "N2"), custs(RunLoadLogic.dueNow(Arrays.asList(e1, e2), Arrays.asList(e1, e2))));
        // Sisanya hanya ambil galon (tidak tercentang sendiri): tanpa ini lembarnya kosong.
        assertEquals(Arrays.asList("N1", "Ambil"), custs(RunLoadLogic.dueNow(Arrays.asList(e1, p), Arrays.asList(e1))));
        // Ambil galon yang belum waktunya tak menyeret apa pun.
        Transaction pe = pickup("Ambil nanti", 1);
        assertEquals(Arrays.asList("Ambil"), custs(RunLoadLogic.dueNow(Arrays.asList(p, pe), Arrays.asList(pe))));
    }

    private List<String> start(List<Transaction> trip, List<Transaction> all, Transaction... notYet) {
        return custs(RunLoadLogic.startStops(trip, all, Arrays.asList(notYet), 25, 0, 0, now));
    }

    @Test public void roomOfAnOrderNotYetDueIsFilledFromLaterTrips() {
        Transaction a = due("Nanti", 20, "15:00", "14:20"), b = order("B", 3), c = order("C", 22), d = order("D", 9);
        List<Transaction> all = Arrays.asList(a, b, c, d);
        assertEquals(Arrays.asList("B", "C"), start(Arrays.asList(a, b), all, a));
        assertEquals("rit 1 hanya yang belum waktunya", Arrays.asList("B", "C"), start(Arrays.asList(a), all, a));
        assertEquals("semua sudah waktunya: rit apa adanya", Arrays.asList("Nanti", "B"), start(Arrays.asList(a, b), all));
        assertEquals("yang belum waktunya di rit berikutnya tak mengubah rit 1", Arrays.asList("B", "C"), start(Arrays.asList(b, c), all, a));
    }

    @Test public void onlyOrdersNotYetDueKeepTheGate() {
        Transaction a = order("Nanti", 20), b = order("Besok", 9), p = pickup("Ambil", 1);
        assertEquals(Arrays.asList("Nanti"), start(Arrays.asList(a), Arrays.asList(a, b), a, b));
        assertEquals(Arrays.asList("Nanti", "Ambil"), start(Arrays.asList(a, p), Arrays.asList(a, p, b), a, b));
    }

    // ------------------------------------------------------------------ Pesanan baru ikut rit otomatis

    @Test public void onlyOrdersThatCameWhileLoadingAreNew() {
        Transaction held = order("Nanti", 2);   // masuk selama galon dimuat, tapi belum waktunya
        held.setId(40L);
        HashSet<Long> seen = new HashSet<>(Arrays.asList(1L, 2L, 3L));
        assertEquals(new HashSet<>(Arrays.asList(3L, 40L)),
                RunLoadLogic.autoAddBaseline(seen, Arrays.asList(held), Arrays.asList(1L, 2L)));
        assertEquals("catatan lembarnya tidak diubah", 3, seen.size());
    }

    @Test public void noteNamesWhoIsToldAtTheStart() {
        String s = "Tekan saat galon sudah dimuat dan siap berangkat.";
        assertEquals("hanya ambil galon", s, RunLoadLogic.startNote(0));
        assertEquals(s + " Pelanggannya langsung dikabari.", RunLoadLogic.startNote(1));
        assertEquals(s + " Dua pelanggan pertama langsung dikabari.", RunLoadLogic.startNote(5));
    }

    // ------------------------------------------------------------------ Batas Antar

    @Test public void everythingThatFitsIsTicked() {
        Transaction a = due("A", 3, "10:00", "09:20"), b = due("B", 2, "11:00", "10:20");
        assertEquals(ids(a, b), RunLoadLogic.preselect(Arrays.asList(a, b), 30, 36));
        assertEquals("tepat penuh masih muat", ids(a, b), RunLoadLogic.preselect(Arrays.asList(a, b), 31, 36));
    }

    @Test public void tooBigIsSkippedAndTheSmallerOneStillRides() {
        Transaction big = due("Besar", 8, "10:00", "09:20"), small = due("Kecil", 3, "11:00", "10:20");
        assertEquals(ids(small), RunLoadLogic.preselect(Arrays.asList(big, small), 30, 36));
    }

    @Test public void mostUrgentWinsTheLastSpaceWhateverTheListOrder() {
        Transaction later = due("Nanti", 4, "10:30", "09:40"), first = due("Dulu", 4, "10:45", "09:20"),
                tie = due("Seri", 4, "10:15", "09:40");
        List<Transaction> q = Arrays.asList(later, tie, first);
        assertEquals(Arrays.asList("Dulu", "Seri", "Nanti"), custs(RunLoadLogic.byUrgency(q)));
        assertEquals(ids(first), RunLoadLogic.preselect(q, 32, 36));
        assertEquals(ids(first, tie), RunLoadLogic.preselect(q, 28, 36));
    }

    @Test public void fullOrOverloadedRitTicksNothingWithWeight() {
        Transaction a = due("A", 1, "10:00", "09:20"), none = due("Tanpa galon", 0, "10:00", "09:30");
        assertEquals(ids(none), RunLoadLogic.preselect(Arrays.asList(a, none), 36, 36));
        assertEquals(ids(none), RunLoadLogic.preselect(Arrays.asList(a, none), 50, 36));
    }

    @Test public void unknownCapacityTicksAll() {
        Transaction a = due("A", 40, "10:00", "09:20"), b = due("B", 40, "11:00", "10:20");
        assertEquals(ids(a, b), RunLoadLogic.preselect(Arrays.asList(a, b), 90, 0));
    }

    @Test public void onlyOrdinaryOrdersWithWeightCanMakeRoom() {
        Transaction plain = order("Biasa", 4), promise = due("Janji", 2, "10:00", "09:20"), target = due("Target", 2, "10:10", "09:31");
        target.setDeliveryDueTarget(true);
        Transaction tomorrow = due("Besok", 3, "10:00", "09:20");
        tomorrow.setDeliveryDueAt("2026-10-30 10:00:00");
        assertEquals(Arrays.asList("Biasa", "Besok"), custs(RunLoadLogic.releasable(
                Arrays.asList(promise, plain, target, pickup("Ambil", 5), order("Nol", 0), tomorrow), now)));
    }

    @Test public void composeKeepsOrderDropsReleasedAndNeverDoubles() {
        Transaction a = order("A", 1), b = order("B", 2), c = due("C", 3, "10:00", "09:20"), d = due("D", 1, "11:00", "10:00");
        List<Transaction> rit = Arrays.asList(a, b);
        assertEquals(Arrays.asList("A", "C"), custs(RunLoadLogic.compose(rit, Arrays.asList(c, d), ids(c), ids(b))));
        assertEquals(Arrays.asList("A", "B"), custs(RunLoadLogic.compose(rit, Arrays.asList(c, d), ids(), ids())));
        assertEquals(Arrays.asList("A", "B", "D"), custs(RunLoadLogic.compose(rit, Arrays.asList(b, d), ids(b, d), ids())));
        assertEquals("rit asal tak berubah", 2, rit.size());
    }
}
