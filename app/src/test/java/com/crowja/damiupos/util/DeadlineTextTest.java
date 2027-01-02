package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.model.Transaction;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.TimeZone;

/** Semua tulisan batas antar: ⏰ janji ke pelanggan dan 🚰 target depot untuk pelanggan yang airnya habis. */
public class DeadlineTextTest {

    private static final String STOPGAP = "🚰 Air habis: jam ⏰ target depot, bukan janji";

    private TimeZone prev;
    private long now;

    @Before public void wib() {
        prev = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"));
        now = at("08:30:00");
    }

    @After public void restore() {
        TimeZone.setDefault(prev);
    }

    private static long at(String hms) {
        return Ts.millis("2026-10-29 " + hms);
    }

    private static Transaction order(boolean target, String dueAt) {
        Transaction t = new Transaction();
        t.setType(Transaction.TYPE_JUAL);
        t.setDeliveryStatus(Transaction.DELIVERY_PENDING);
        t.setPriorityLevel(1);
        t.setDeliveryDueAt(dueAt);
        t.setDeliveryDueTarget(target);
        return t;
    }

    // ---- lencana

    @Test public void badgeForPromiseAndTarget() {
        assertEquals("⏰ 10:00 · brkt ≤09:31", DeadlineText.badge(false, at("10:00:00"), at("09:31:00")));
        assertEquals("🚰 Air habis · target 10:10 · brkt ≤09:31", DeadlineText.badge(true, at("10:10:00"), at("09:31:00")));
    }

    @Test public void sentenceForTheNewQueueCard() {
        assertEquals("Batas 10:00, berangkat sebelum 09:31", DeadlineText.sentence(false, at("10:00:00"), at("09:31:00")));
        assertEquals("Air habis, target 10:10, berangkat sebelum 09:31", DeadlineText.sentence(true, at("10:10:00"), at("09:31:00")));
        assertEquals("Air habis, target 10:10", DeadlineText.sentence(true, at("10:10:00"), at("23:59:59")));
    }

    @Test public void badgeReadsServerUtcStamps() {
        assertEquals("🚰 Air habis · target 10:10 · brkt ≤09:31", DeadlineText.badge(true,
                Ts.millis("2026-10-29T03:10:00.000000Z"), Ts.millis("2026-10-29T02:31:00.000000Z")));
    }

    @Test public void departedMarkerIsNeverPrintedForTarget() {
        long marker = at("23:59:59");
        assertTrue(DeadlineText.departed(true, marker));
        assertTrue(DeadlineText.departed(true, Ts.millis("2026-10-29T16:59:59.000000Z")));
        assertEquals("🚰 Air habis · target 10:10", DeadlineText.badge(true, at("10:10:00"), marker));
        // Janji yang memang jam itu (atau target jam 23:59 biasa) tetap dibaca apa adanya.
        assertFalse(DeadlineText.departed(false, marker));
        assertFalse(DeadlineText.departed(true, at("23:59:00")));
        assertEquals("⏰ 23:59 · brkt ≤23:59", DeadlineText.badge(false, marker, marker));
    }

    @Test public void badgeWithoutDepartureTime() {
        assertEquals("⏰ 10:00", DeadlineText.badge(false, at("10:00:00"), Long.MAX_VALUE));
        assertEquals("🚰 Air habis · target 10:10", DeadlineText.badge(true, at("10:10:00"), Long.MAX_VALUE));
        assertFalse(DeadlineText.departed(true, Long.MAX_VALUE));
    }

    @Test public void onlyPromisesTurnRed() {
        long by = at("09:31:00");
        assertFalse(DeadlineText.urgent(false, by, at("09:20:59")));
        assertTrue(DeadlineText.urgent(false, by, at("09:21:00")));
        assertTrue(DeadlineText.urgent(false, by, at("11:00:00")));
        assertFalse(DeadlineText.urgent(true, by, at("09:25:00")));
        assertFalse(DeadlineText.urgent(true, by, at("11:00:00")));
        assertFalse(DeadlineText.urgent(false, Long.MAX_VALUE, now));
    }

    // ---- awalan daftar rit

    @Test public void prefixByKind() {
        assertEquals("⏰10:00 ", DeadlineText.prefix(order(false, "2026-10-29 10:00:00"), now));
        assertEquals("🚰10:10 ", DeadlineText.prefix(order(true, "2026-10-29T03:10:00.000000Z"), now));
    }

    @Test public void prefixFallsBackWhenDeadlineIsNotActive() {
        assertEquals("⚡ ", DeadlineText.prefix(order(true, "2026-10-30 10:00:00"), now));   // besok
        assertEquals("⚡ ", DeadlineText.prefix(order(false, null), now));
        Transaction plain = order(true, "2026-10-29 10:00:00");
        plain.setPriorityLevel(0);   // ⚡ dibatalkan staf
        assertEquals("", DeadlineText.prefix(plain, now));
        Transaction pickup = order(false, "2026-10-29 10:00:00");
        pickup.setType(Transaction.TYPE_KEMBALI);
        assertEquals("⚡ ", DeadlineText.prefix(pickup, now));
    }

    // ---- alasan prioritas

    @Test public void stopgapSentenceIsRemovedOnlyForTargets() {
        assertEquals("", DeadlineText.cleanReason(true, STOPGAP));
        assertEquals("Pelanggan baru", DeadlineText.cleanReason(true, STOPGAP + " · Pelanggan baru"));
        assertEquals("A · B", DeadlineText.cleanReason(true, "  " + STOPGAP + " · A · B "));
        // Penandanya belum sampai di HP → kalimat itu satu-satunya keterangan, jangan dibuang.
        assertEquals(STOPGAP, DeadlineText.cleanReason(false, STOPGAP));
    }

    @Test public void otherReasonsStayAsTheyAre() {
        assertEquals("", DeadlineText.cleanReason(true, null));
        assertEquals("", DeadlineText.cleanReason(false, "  "));
        assertEquals("🚰 Air habis sejak pagi", DeadlineText.cleanReason(true, "🚰 Air habis sejak pagi"));
        assertEquals("A · " + STOPGAP, DeadlineText.cleanReason(true, "A · " + STOPGAP));
        assertEquals(STOPGAP + " lagi", DeadlineText.cleanReason(true, STOPGAP + " lagi"));
    }

    // ---- kalimat risiko dan dialog

    /** Tulisan janji yang sudah dikenal kurir tidak berubah. */
    @Test public void promiseSentencesAreUnchanged() {
        assertEquals("⚠️ Bu Sari (batas 10:00) di rit 2 diperkirakan terlambat — bawa lebih awal.",
                DeadlineText.lateLine(false, "Bu Sari", at("10:00:00"), 2));
        assertEquals("⚠️ Bu Sari (batas 10:00) diperkirakan terlambat. Berangkat secepatnya.",
                DeadlineText.lateLine(false, "Bu Sari", at("10:00:00"), 1));
        assertEquals("🚰 Pak Joko (air habis, target 10:10) diperkirakan lewat target. Berangkat secepatnya.",
                DeadlineText.lateLine(true, "Pak Joko", at("10:10:00"), 1));
        assertEquals("⏰ Rit 1 rit terakhir yang aman untuk Bu Sari (batas 10:00) — muat sekarang.",
                DeadlineText.lastSafeLine(false, "Bu Sari", at("10:00:00")));
        assertEquals("Bu Sari — batas 10:00, berangkat paling lambat 09:31",
                DeadlineText.runLine(false, "Bu Sari", at("10:00:00"), at("09:31:00")));
        assertEquals("⏰ Batas Antar", DeadlineText.runTitle(2, 0));
        assertEquals("Rit ini diperkirakan kembali ±10:45. Kalau tidak dibawa sekarang, pesanan di atas terlambat.",
                DeadlineText.runClosing(1, 0, at("10:45:00")));
    }

    @Test public void targetSentencesNeverClaimAPromise() {
        String[] all = {
                DeadlineText.badge(true, at("10:10:00"), at("09:31:00")),
                DeadlineText.lateLine(true, "Pak Joko", at("10:10:00"), 2),
                DeadlineText.lastSafeLine(true, "Pak Joko", at("10:10:00")),
                DeadlineText.runLine(true, "Pak Joko", at("10:10:00"), at("09:31:00")),
                DeadlineText.runClosing(0, 1, at("10:45:00")),
        };
        for (String s : all) {
            String l = s.toLowerCase(java.util.Locale.ROOT);
            assertTrue(s, l.contains("target"));
            assertFalse(s, l.contains("terlambat"));
            assertFalse(s, l.contains("janji"));
        }
        assertEquals("🚰 Air Habis", DeadlineText.runTitle(0, 1));
        assertEquals("🚰 Pak Joko — air habis, target 10:10, berangkat paling lambat 09:31", all[3]);
        // Rit malam yang baru kembali lewat tengah malam: penanda 23:59:59 tetap tak tercetak.
        assertEquals("🚰 Pak Joko — air habis, target 10:10", DeadlineText.runLine(true, "Pak Joko", at("10:10:00"), at("23:59:59")));
    }

    @Test public void mixedDialogNamesBothKinds() {
        assertEquals("⏰ Batas Antar", DeadlineText.runTitle(1, 1));
        assertEquals("Rit ini diperkirakan kembali ±10:45. Kalau tidak dibawa sekarang, pesanan berbatas jam terlambat dan target 🚰 lewat.",
                DeadlineText.runClosing(1, 2, at("10:45:00")));
    }

    // ---- Ambil Antrean

    @Test public void takeLabelCounts() {
        assertEquals("⏰ Batas waktu hari ini · 4 pesanan (3\u00A0⏰ · 1\u00A0🚰)", DeadlineText.takeLabel(3, 1));
        assertEquals("⏰ Batas waktu hari ini · 3 pesanan", DeadlineText.takeLabel(3, 0));
        assertEquals("⏰ Batas waktu hari ini · 2 pesanan", DeadlineText.takeLabel(0, 2));
        assertEquals("⏰ Batas waktu hari ini · tidak ada", DeadlineText.takeLabel(0, 0));
        assertEquals("⏰ Batas waktu hari ini · tidak ada", DeadlineText.takeLabel(-1, 0));
    }

    @Test public void previewTarget() {
        assertEquals(" · 🚰 Air habis, target 10:10", DeadlineText.previewTarget("10:10", true));
        assertEquals(" · 🚰 Air habis", DeadlineText.previewTarget("10:10", false));
        assertEquals(" · 🚰 Air habis", DeadlineText.previewTarget("", true));
        assertEquals(" · 🚰 Air habis", DeadlineText.previewTarget("null", true));
        assertEquals(" · 🚰 Air habis", DeadlineText.previewTarget(null, true));
    }

    @Test public void aWarningIsShownOncePerTrip() {
        java.util.Set<String> shown = new java.util.HashSet<>();
        java.util.List<String[]> first = java.util.Arrays.asList(new String[]{"u1", "Bu Sari lewat"}, new String[]{"u2", "Pak Joko lewat"});
        assertEquals("Bu Sari lewat\n\nPak Joko lewat", DeadlineText.freshWarnings(first, shown));
        assertEquals("sesudah Selesai berikutnya", "", DeadlineText.freshWarnings(first, shown));
        assertEquals("Baru", DeadlineText.freshWarnings(
                java.util.Arrays.asList(new String[]{"u1", "Bu Sari, jam lain"}, new String[]{"u3", "Baru"}), shown));
    }
}
