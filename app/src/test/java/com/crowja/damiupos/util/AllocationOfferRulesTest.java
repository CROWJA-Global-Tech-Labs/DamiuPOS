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
    }
}
