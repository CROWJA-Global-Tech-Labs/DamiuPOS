package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.util.DeliveryKpiRules.Tone;

import org.junit.Test;

public class DeliveryKpiRulesTest {

    @Test
    public void lowerIsBetterThresholds() {
        assertEquals(Tone.GOOD, DeliveryKpiRules.lowerIsBetter(120d, 120, 180));
        assertEquals(Tone.WARN, DeliveryKpiRules.lowerIsBetter(120.5, 120, 180));
        assertEquals(Tone.WARN, DeliveryKpiRules.lowerIsBetter(180d, 120, 180));
        assertEquals(Tone.BAD, DeliveryKpiRules.lowerIsBetter(181d, 120, 180));
        assertEquals(Tone.NONE, DeliveryKpiRules.lowerIsBetter(null, 120, 180));
    }

    @Test
    public void higherIsBetterThresholds() {
        assertEquals(Tone.GOOD, DeliveryKpiRules.higherIsBetter(60d, 60, 40));
        assertEquals(Tone.WARN, DeliveryKpiRules.higherIsBetter(59.9, 60, 40));
        assertEquals(Tone.WARN, DeliveryKpiRules.higherIsBetter(40d, 60, 40));
        assertEquals(Tone.BAD, DeliveryKpiRules.higherIsBetter(39.9, 60, 40));
        assertEquals(Tone.NONE, DeliveryKpiRules.higherIsBetter(null, 60, 40));
    }

    @Test
    public void nullShowsDashNotZero() {
        assertEquals("—", DeliveryKpiRules.num(null, 1));
        assertEquals("—", DeliveryKpiRules.pct(null));
        assertEquals("—", DeliveryKpiRules.rp(null));
        assertEquals("—", DeliveryKpiRules.duration(null));
        assertEquals("—", DeliveryKpiRules.liters(null));
        assertEquals("Rp0", DeliveryKpiRules.rp(0d));
    }

    @Test
    public void formatting() {
        assertEquals("12,3", DeliveryKpiRules.num(12.34, 1));
        assertEquals("67%", DeliveryKpiRules.pct(66.666));
        assertEquals("Rp6.250", DeliveryKpiRules.rp(6250d));
        assertEquals("45 m", DeliveryKpiRules.duration(45d));
        assertEquals("1 j 0 m", DeliveryKpiRules.duration(59.5));
        assertEquals("2 j 5 m", DeliveryKpiRules.duration(125d));
        assertEquals("12,50 L", DeliveryKpiRules.liters(12.5));
    }

    @Test
    public void dates() {
        assertEquals("7 Des", DeliveryKpiRules.shortDate("2026-12-07"));
        assertEquals("Sen, 7 Des 2026", DeliveryKpiRules.longDate("2026-12-07"));
        assertEquals("Min, 13 Des 2026", DeliveryKpiRules.longDate("2026-12-13"));
        assertEquals("—", DeliveryKpiRules.shortDate(""));
        assertEquals("—", DeliveryKpiRules.longDate(null));
        assertEquals("kemarin", DeliveryKpiRules.shortDate("kemarin"));
    }

    @Test
    public void cacheKeyPerRange() {
        assertEquals("week_prev", DeliveryKpiRules.rangeKey("week_prev", null, null));
        assertEquals("custom:2026-12-01..2026-12-07",
                DeliveryKpiRules.rangeKey("custom", "2026-12-01", "2026-12-07"));
        assertEquals("week_prev", DeliveryKpiRules.DEFAULT_PRESET);
        assertEquals(DeliveryKpiRules.DEFAULT_PRESET, DeliveryKpiRules.PRESETS[0][0]);
    }

    @Test
    public void errors() {
        assertTrue(DeliveryKpiRules.isDenied(401));
        assertTrue(DeliveryKpiRules.isDenied(403));
        assertFalse(DeliveryKpiRules.isDenied(404));
        assertFalse(DeliveryKpiRules.isDenied(422));
        assertEquals("Server belum diperbarui, KPI Pengiriman belum tersedia.",
                DeliveryKpiRules.errorMessage(404, "Not Found"));
        assertEquals("Rentang terlalu panjang.",
                DeliveryKpiRules.errorMessage(422, "Rentang terlalu panjang."));
        assertEquals("Ditolak server (kode 500).", DeliveryKpiRules.errorMessage(500, null));
    }
}
