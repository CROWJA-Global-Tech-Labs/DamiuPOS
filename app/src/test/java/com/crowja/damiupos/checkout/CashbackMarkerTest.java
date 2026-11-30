package com.crowja.damiupos.checkout;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Penanda potongan saldo cashback di catatan: tulis "[CASHBACK Rp X]", baca juga "[REFUND Rp X]" lama. */
public class CashbackMarkerTest {

    private static final double EPS = 0.001;

    @Test public void writesNewMarker() {
        assertEquals("[CASHBACK Rp 12.000]", CashbackMarker.format(12000));
        assertEquals("[CASHBACK Rp 1.500]", CashbackMarker.format(1499.6));
    }

    @Test public void parsesNewAndLegacyMarker() {
        assertEquals(12000, CashbackMarker.parse("[CASHBACK Rp 12.000] titip satpam"), EPS);
        assertEquals(20000, CashbackMarker.parse("[SALDO KOMISI Rp 5.000] [REFUND Rp 20.000]"), EPS);
        assertEquals(1500, CashbackMarker.parse(CashbackMarker.format(1500)), EPS);
    }

    @Test public void noMarkerIsZero() {
        assertEquals(0, CashbackMarker.parse(null), EPS);
        assertEquals(0, CashbackMarker.parse("[SALDO KOMISI Rp 5.000]"), EPS);
        assertEquals(0, CashbackMarker.parse("[CASHBACK]"), EPS);
    }
}
