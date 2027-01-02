package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

/** Sisa waktu 5 menit + teks dua tahap popup "Tanya dulu sebelum dialokasikan" (AllocationOfferRules). */
public class AllocationOfferRulesTest {

    private static final long NOW = 1_800_000_000_000L;

    @Test
    public void windowIsFiveMinutes() {
        assertEquals(300_000L, AllocationOfferRules.WINDOW_MS);
    }

    @Test
    public void msLeftCountsDownToZeroNeverNegative() {
        assertEquals(240_000L, AllocationOfferRules.msLeft(NOW + 240_000L, NOW, NOW));
        assertEquals(0L, AllocationOfferRules.msLeft(NOW - 1L, NOW, NOW));
        assertTrue(AllocationOfferRules.isExpired(NOW - 1L, NOW, NOW));
        assertFalse(AllocationOfferRules.isExpired(NOW + 1L, NOW, NOW));
    }

    @Test
    public void unparsableExpiryFallsBackToFiveMinutesFromShown() {
        assertEquals(300_000L, AllocationOfferRules.msLeft(0L, NOW, NOW));
        assertEquals(60_000L, AllocationOfferRules.msLeft(0L, NOW, NOW + 240_000L));
        assertTrue(AllocationOfferRules.isExpired(0L, NOW, NOW + 300_000L));
    }

    @Test
    public void leftLabelReadsNaturally() {
        assertEquals("habis", AllocationOfferRules.leftLabel(0L));
        assertEquals("45 dtk", AllocationOfferRules.leftLabel(45_000L));
        assertEquals("4 mnt 05 dtk", AllocationOfferRules.leftLabel(245_000L));
        assertEquals("5 mnt 00 dtk", AllocationOfferRules.leftLabel(300_000L));
    }

    @Test
    public void offerMessageListsOrderAndDeadline() {
        String m = AllocationOfferRules.offerMessage("Bu Sari", "Jl. Mawar 3",
                Arrays.asList("Galon FREZ × 2"), 2, 20000, "10:05", "4 mnt 30 dtk");
        assertTrue(m.contains("Bersediakah"));
        assertTrue(m.contains("👤 Bu Sari"));
        assertTrue(m.contains("🏠 Jl. Mawar 3"));
        assertTrue(m.contains("• Galon FREZ × 2"));
        assertTrue(m.contains("2 galon · Rp 20.000"));
        assertTrue(m.contains("sebelum 10:05 (4 mnt 30 dtk)"));
    }

    @Test
    public void offerMessageToleratesMissingFields() {
        String m = AllocationOfferRules.offerMessage("", null, null, 0, 0, "10:05", "1 dtk");
        assertTrue(m.contains("👤 Pelanggan"));
        assertFalse(m.contains("🏠"));
        assertFalse(m.contains("Rp"));
    }

    @Test
    public void confirmMessageStatesResponsibility() {
        String m = AllocationOfferRules.confirmMessage("Bu Sari");
        assertTrue(m.contains("Bu Sari"));
        assertTrue(m.contains("DIALOKASIKAN kepada Anda"));
        assertTrue(m.contains("bertanggung jawab"));
        assertFalse(m.contains("Berangkat"));
    }

    /** Tawaran biasa harus tetap persis seperti sebelum ada tawaran ⏰. */
    @Test
    public void ordinaryOfferTextIsUnchanged() {
        assertEquals("🙋 Tawaran pesanan", AllocationOfferRules.offerTitle(""));
        assertEquals("🙋 Tawaran pesanan", AllocationOfferRules.offerTitle(null));
        assertEquals("Sistem hendak mengalokasikan pesanan berikut ke HP ini. Bersediakah Anda mengantarnya?\n\n"
                        + "👤 Bu Sari\n🏠 Jl. Mawar 3\n\n• Galon FREZ × 2\n\n2 galon · Rp 20.000\n"
                        + "\n⏱ Jawab sebelum 10:05 (4 mnt 30 dtk)\nTidak dijawab = pesanan ditawarkan ke perangkat lain.",
                AllocationOfferRules.offerMessage("Bu Sari", "Jl. Mawar 3", Arrays.asList("Galon FREZ × 2"), 2, 20000,
                        "10:05", "4 mnt 30 dtk"));
        assertEquals("⌛ Tawaran pesanan habis waktu — ditawarkan ke perangkat lain.", AllocationOfferRules.expiredToast(false));
    }

    @Test
    public void deadlineOfferSaysNothingMovesByItself() {
        assertEquals("⏰ Bisa antar sebelum 13:00?", AllocationOfferRules.offerTitle("13:00"));
        String m = AllocationOfferRules.deadlineMessage("Bu Sari (⏰ sebelum 13:00)", "Jl. Mawar 3",
                Arrays.asList("Galon FREZ × 2"), 2, 20000, "12:25");
        assertTrue(m.startsWith("Pesanan ini belum berangkat dan jamnya sudah dekat. Bisa Anda antar?\n\n👤 Bu Sari"));
        assertTrue(m.contains("2 galon · Rp 20.000"));
        assertTrue(m.contains("paling lambat 12:25"));
        assertTrue(m.endsWith("Yang lebih dulu menjawab Ya yang mengantar. Tidak dijawab = pesanan tidak pindah ke HP ini."));
        assertFalse(m.contains("ditawarkan ke perangkat lain"));
        assertFalse(m.contains("mengalokasikan"));
    }

    @Test
    public void deadlineOfferToleratesMissingFields() {
        String m = AllocationOfferRules.deadlineMessage(null, "", null, 0, 0, "12:25");
        assertTrue(m.contains("👤 Pelanggan"));
        assertFalse(m.contains("🏠"));
        assertFalse(m.contains("Rp"));
    }

    @Test
    public void deadlineConfirmAddsDepartureTime() {
        assertEquals("Pesanan Bu Sari akan DIALOKASIKAN kepada Anda, dan Anda bertanggung jawab mengantarnya sampai selesai."
                + "\nBerangkat paling lambat 12:25.\n\nLanjutkan?", AllocationOfferRules.deadlineConfirmMessage("Bu Sari", "12:25"));
        assertEquals(AllocationOfferRules.confirmMessage("Bu Sari"), AllocationOfferRules.deadlineConfirmMessage("Bu Sari", ""));
    }

    @Test
    public void deadlineToastsTellWhatHappened() {
        assertEquals("⌛ Tawaran ⏰ sudah lewat waktunya. Pesanan tidak pindah ke HP ini.", AllocationOfferRules.expiredToast(true));
        assertEquals(AllocationOfferRules.expiredToast(true), AllocationOfferRules.closedToast(true, false));
        assertTrue(AllocationOfferRules.closedToast(false, false).contains("diambil kurir lain"));
        // Ya sudah dikirim tapi balasannya hilang: jangan bilang diambil orang lain.
        assertFalse(AllocationOfferRules.closedToast(false, true).contains("kurir lain"));
        assertTrue(AllocationOfferRules.closedToast(true, true).contains("Cek Antrian Saya"));
    }

    @Test
    public void notifIdsAreUniquePerOfferAndOutsideOtherRanges() {
        int a = AllocationOfferRules.notifId(41), b = AllocationOfferRules.notifId(42);
        assertTrue(a != b);
        for (long id : new long[]{0, 1, 42, 999_999, 0x0FFFFFFFL, 0x1_0000_0000L, -1L}) {
            int n = AllocationOfferRules.notifId(id);
            assertTrue(AllocationOfferRules.isOfferNotif(n));
            assertTrue(n > 20_000);
        }
        // Pesan depot, siaran, komplain, dan galon kembali wajib bukan notifikasi tawaran: tak boleh ikut terhapus.
        for (int other : new int[]{7701, 7842, 7861, 7871, 7873, 7900, 7972, 7872 + 0xFFF, PickupDutyLogic.notifId("abc"), -5}) {
            assertFalse(AllocationOfferRules.isOfferNotif(other));
        }
    }
}
