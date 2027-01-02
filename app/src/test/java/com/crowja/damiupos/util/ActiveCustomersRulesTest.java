package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ActiveCustomersRulesTest {

    @Test
    public void deltaSaysDirectionAndBase() {
        assertEquals("▲ 18 dari 519", ActiveCustomersRules.delta(537, 519));
        assertEquals("▼ 1.200 dari 2.400", ActiveCustomersRules.delta(1200, 2400));
        assertEquals("Tetap dari 5", ActiveCustomersRules.delta(5, 5));
        assertEquals("", ActiveCustomersRules.delta(5, null));
    }

    @Test
    public void numbersUseIndonesianSeparators() {
        assertEquals("1.234.567", ActiveCustomersRules.num(1234567));
        assertEquals("2,7", ActiveCustomersRules.dec(2.7));
        assertEquals("83", ActiveCustomersRules.dec(83.0));
        assertEquals("Rp 33.099", ActiveCustomersRules.rp(33099));
    }

    @Test
    public void runningPeriodDoesNotCallPeopleLost() {
        assertEquals("Membeli bulan sebelumnya, belum membeli lagi", ActiveCustomersRules.info("hilang", "bulan", true));
        assertEquals("Membeli bulan sebelumnya, tidak membeli lagi", ActiveCustomersRules.info("hilang", "bulan", false));
        assertEquals("pekan sebelumnya", ActiveCustomersRules.before("minggu"));
    }
}
