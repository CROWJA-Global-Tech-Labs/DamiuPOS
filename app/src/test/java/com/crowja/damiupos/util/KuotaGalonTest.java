package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class KuotaGalonTest {

    @Test public void noQuotaHidesTheLine() {
        assertEquals("", KuotaGalon.line(-1, 50));
        assertFalse(KuotaGalon.full(-1, 50));
    }

    @Test public void progressShowsRemaining() {
        assertEquals("🎯 Kuota galon hari ini: 12/30 (sisa 18 galon)", KuotaGalon.line(30, 12));
        assertFalse(KuotaGalon.full(30, 12));
    }

    @Test public void reachedQuotaSaysNoMoreAutoOrders() {
        assertTrue(KuotaGalon.line(30, 31).startsWith("✅ Kuota galon hari ini tercapai (31/30)."));
        assertTrue(KuotaGalon.full(30, 30));
    }

    @Test public void zeroQuotaIsFullFromTheStart() {
        assertTrue(KuotaGalon.full(0, 0));
    }
}
