package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BottleRefundTest {

    private static BottleRefund data(double debt) {
        return new BottleRefund(4, 0, 0, debt, new int[]{2, 1, 1}, new double[]{40000, 45000, 40000},
                new String[]{"2026-11-02", "2026-12-01", "2026-12-30"});
    }

    private static BottleRefund none(int unpriced) {
        return new BottleRefund(0, 0, unpriced, 0, new int[0], new double[0], new String[0]);
    }

    @Test
    public void paysThePurchasePriceOldestFirst() {
        BottleRefund d = data(0);
        assertEquals(40000, d.amount(1), 0);
        assertEquals(125000, d.amount(3), 0);
        assertEquals(165000, d.amount(4), 0);
        assertEquals("2 × Rp40.000 + 1 × Rp45.000", d.breakdown(3));
        assertEquals("3 × Rp40.000 + 1 × Rp45.000", d.breakdown(4));
    }

    @Test
    public void tellsWhatIsMissing() {
        assertTrue(data(20000).intro("Aziz").contains("hutang Rp20.000"));
        assertTrue(data(0).intro("Aziz").contains("02/11/2026: 2 × Rp40.000"));
        assertTrue(none(2).emptyMessage("Aziz").startsWith("2 galon"));
        assertTrue(none(0).emptyMessage("Aziz").startsWith("Belum ada pembelian"));
    }
}
