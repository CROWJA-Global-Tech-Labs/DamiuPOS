package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Piutang bertaut penjualan sesudah metode / total / catatannya diedit. */
public class DoorSettlementOwedTest {

    @Test
    public void bayarSebagianTetapBerutangSisanyaWalauMetodeTunai() {
        assertEquals(15000, DoorSettlement.owedNow(20000, "titip pos\n[BAYAR SEBAGIAN Rp 5.000]", "TUNAI"), 0.001);
        assertEquals(5000, DoorSettlement.partialPaid("[BAYAR SEBAGIAN Rp 5.000]"), 0.001);
        assertNull(DoorSettlement.partialPaid("lunas"));
    }

    @Test
    public void totalTurunDiBawahYangDiterimaTidakMinus() {
        assertEquals(0, DoorSettlement.owedNow(4000, "[BAYAR SEBAGIAN Rp 5.000]", "TUNAI"), 0.001);
    }

    @Test
    public void hutangPenuhDanLunas() {
        assertEquals(12000, DoorSettlement.owedNow(12000, null, "HUTANG"), 0.001);
        assertEquals(0, DoorSettlement.owedNow(12000, null, "QRIS"), 0.001);
        assertEquals(0, DoorSettlement.owedNow(12000, null, null), 0.001);
    }

    @Test
    public void jejakBelumLunasDikenali() {
        assertTrue(DoorSettlement.hasUnpaidTrace("[CASH BON] besok", "TUNAI"));
        assertTrue(DoorSettlement.hasUnpaidTrace("[BAYAR SEBAGIAN Rp 5.000]", "TUNAI"));
        assertTrue(DoorSettlement.hasUnpaidTrace(null, "HUTANG"));
        assertFalse(DoorSettlement.hasUnpaidTrace("pagar hijau", "TUNAI"));
    }
}
