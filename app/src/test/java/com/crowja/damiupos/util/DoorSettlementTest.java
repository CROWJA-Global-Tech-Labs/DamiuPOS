package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Uang di pintu untuk order yang sebagian dibayar saldo cashback — kasus Pak Agus
 * (SA-0512260800-91RYE, 5 Des 2026): total 10.000, cashback 6.000, sisa dibayar 4.000.
 */
public class DoorSettlementTest {

    private static final double TOTAL = 10000;
    private static final double CASHBACK = 6000;

    private static double due() {
        return DoorSettlement.saleDue(TOTAL, CASHBACK, 0);
    }

    @Test
    public void cashbackMengurangiTagihanBukanTotal() {
        assertEquals(4000, due(), 0.001);
    }

    @Test
    public void bayarPasSisaTidakJadiHutang() {
        DoorSettlement.Result r = DoorSettlement.settle(due(), 0, 0, 4000.0, false);
        assertEquals(0, r.owed, 0.001);
        assertEquals(0, r.toOldDebt, 0.001);
        assertFalse(r.shortPaid);
        assertFalse(r.forceHutang);
    }

    @Test
    public void bayarEnamRibuTanpaHutangLamaTidakJadiKasbon() {
        // Bug produksi: kurir mengetik 6.000 → dulu "[BAYAR SEBAGIAN Rp 6.000]" + kasbon 4.000.
        DoorSettlement.Result r = DoorSettlement.settle(due(), 0, 0, 6000.0, false);
        assertEquals(0, r.owed, 0.001);
        assertEquals(0, r.toOldDebt, 0.001);   // kelebihan 2.000 = kembalian, tak ke mana-mana
        assertFalse(r.shortPaid);
    }

    @Test
    public void kelebihanHanyaKeHutangLamaBilaAda() {
        DoorSettlement.Result r = DoorSettlement.settle(due(), 5000, 5000, 6000.0, false);
        assertEquals(0, r.owed, 0.001);
        assertEquals(2000, r.toOldDebt, 0.001);
        assertTrue(r.shortPaid);   // tagihan pintu 9.000, diterima 6.000
    }

    @Test
    public void bayarKurangHutangnyaSelisihDariSisaBukanDariTotal() {
        DoorSettlement.Result r = DoorSettlement.settle(due(), 0, 0, 1000.0, false);
        assertEquals(3000, r.owed, 0.001);
        assertTrue(r.shortPaid);
        assertFalse(r.forceHutang);
    }

    @Test
    public void cashBonHutangnyaSisaSetelahCashback() {
        DoorSettlement.Result r = DoorSettlement.settle(due(), 0, 0, 0.0, false);
        assertEquals(4000, r.owed, 0.001);
        assertTrue(r.shortPaid);
        assertTrue(r.forceHutang);
    }

    @Test
    public void hutangEksplisitJalurLamaJugaSisaSetelahCashback() {
        DoorSettlement.Result r = DoorSettlement.settle(due(), 0, 0, null, true);
        assertEquals(4000, r.owed, 0.001);
        assertFalse(r.shortPaid);
        assertEquals(0, DoorSettlement.settle(due(), 0, 0, null, false).owed, 0.001);
    }

    @Test
    public void hutangLamaLimaRibuTagihSembilanRibu() {
        DoorSettlement.Result r = DoorSettlement.settle(due(), 5000, 5000, 9000.0, false);
        assertEquals(9000, r.expected, 0.001);
        assertEquals(0, r.owed, 0.001);
        assertEquals(5000, r.toOldDebt, 0.001);
        assertFalse(r.shortPaid);
    }

    @Test
    public void legBukanPintuTagihTetapBolehMelunasiHutangLama() {
        DoorSettlement.Result r = DoorSettlement.settle(due(), 0, 5000, 6000.0, false);
        assertEquals(4000, r.expected, 0.001);
        assertEquals(2000, r.toOldDebt, 0.001);
        assertFalse(r.shortPaid);
    }

    @Test
    public void cashbackMenutupSemuaTanpaTagihan() {
        double d = DoorSettlement.saleDue(5000, 6000, 0);
        assertEquals(0, d, 0.001);
        DoorSettlement.Result r = DoorSettlement.settle(d, 0, 0, 0.0, false);
        assertEquals(0, r.owed, 0.001);
        assertFalse(r.shortPaid);
        assertFalse(r.forceHutang);
    }

    @Test
    public void saldoKomisiDariPenandaIkutMengurangi() {
        String note = "[SALDO KOMISI Rp 3.000] Galon keran";
        assertEquals(3000, DoorSettlement.saldoKomisiUsed(note), 0.001);
        assertEquals(1000, DoorSettlement.saleDue(TOTAL, CASHBACK, DoorSettlement.saldoKomisiUsed(note)), 0.001);
        assertEquals(0, DoorSettlement.saldoKomisiUsed("CASHBACK Rp 6.000"), 0.001);
        assertEquals(0, DoorSettlement.saldoKomisiUsed(null), 0.001);
    }

    @Test
    public void tanpaSaldoSamaDenganPerilakuLama() {
        DoorSettlement.Result r = DoorSettlement.settle(DoorSettlement.saleDue(TOTAL, 0, 0), 0, 0, 6000.0, false);
        assertEquals(4000, r.owed, 0.001);
        assertTrue(r.shortPaid);
    }

    @Test
    public void pesanPopupPembayaranMemakaiSisaSetelahCashback() {
        DeliveryNavLogic.DoorMoney m = new DeliveryNavLogic.DoorMoney(TOTAL, CASHBACK, 5000, true);
        assertEquals("💰 Tagih Rp 9.000 (pesanan Rp 4.000 + hutang lama Rp 5.000)",
                DeliveryNavLogic.collectSummary(m, ""));
    }

    @Test
    public void labelSaldo() {
        assertEquals("saldo cashback", DoorSettlement.prepaidLabel(6000, 0));
        assertEquals("saldo komisi", DoorSettlement.prepaidLabel(0, 3000));
        assertEquals("saldo cashback + komisi", DoorSettlement.prepaidLabel(6000, 3000));
    }

    // ---- ujung ke ujung: keputusan applyDeliveryAdjustment (hutang, penanda, metode bayar) ----

    private static final String CATATAN = "Galon keran. CASHBACK Rp 6.000. · by FREZ AI Agent";

    @Test
    public void pakAgusTerimaEnamRibuTanpaKasbonTanpaPenanda() {
        DoorSettlement.Outcome o = DoorSettlement.settleOrder(TOTAL, CASHBACK, CATATAN, 0, 0, 6000.0, "TUNAI", null);
        assertEquals(0, o.pay.owed, 0.001);
        assertEquals(0, o.pay.toOldDebt, 0.001);
        assertEquals("TUNAI", o.payment);
        assertEquals(CATATAN, o.note);   // dulu: + "[BAYAR SEBAGIAN Rp 6.000]" & kasbon 4.000
    }

    @Test
    public void pakAgusBayarKurangPenandaNominalDiterimaHutangDariSisa() {
        DoorSettlement.Outcome o = DoorSettlement.settleOrder(TOTAL, CASHBACK, CATATAN, 0, 0, 1000.0, "TUNAI", null);
        assertEquals(3000, o.pay.owed, 0.001);
        assertEquals("TUNAI", o.payment);
        assertEquals(CATATAN + "\n[BAYAR SEBAGIAN Rp 1.000]", o.note);
    }

    @Test
    public void pakAgusCashBonHutangSisaDanMetodeHutang() {
        DoorSettlement.Outcome o = DoorSettlement.settleOrder(TOTAL, CASHBACK, CATATAN, 0, 0, 0.0, "TUNAI",
                "Konsumen tidak ada di tempat");
        assertEquals(4000, o.pay.owed, 0.001);
        assertEquals("HUTANG", o.payment);
        assertTrue(o.note.endsWith("\n[CASH BON] Konsumen tidak ada di tempat"));
    }

    @Test
    public void lunasSaldoPlusHutangLamaCashBonTetapTunaiTanpaHutangBaru() {
        // Cermin DeliveryFinalize web: HUTANG hanya bila ada yang terutang ($received <= 0 && $owed > 0).
        DoorSettlement.Outcome o = DoorSettlement.settleOrder(TOTAL, TOTAL, "", 5000, 5000, 0.0, "TUNAI", null);
        assertEquals(0, o.pay.owed, 0.001);
        assertEquals("TUNAI", o.payment);
        assertEquals("", o.note);   // sama dengan web: tak ada yang terutang dari penjualan ini → bukan Cash Bon
    }

    @Test
    public void laporanUangBaruMenggantikanPenandaLama() {
        // Selesai diulang: penanda lama dibuang dulu (web juga), supaya server tak membaca angka basi.
        DoorSettlement.Outcome o = DoorSettlement.settleOrder(TOTAL, 6000, CATATAN + "\n[BAYAR SEBAGIAN Rp 6.000]",
                0, 0, 4000.0, "TUNAI", null);
        assertEquals(CATATAN, o.note);
        assertEquals(0, o.pay.owed, 0.001);
        DoorSettlement.Outcome bon = DoorSettlement.settleOrder(TOTAL, 6000, CATATAN + "\n[CASH BON] Uang belum diterima",
                0, 0, 1000.0, "TUNAI", null);
        assertEquals(CATATAN + "\n[BAYAR SEBAGIAN Rp 1.000]", bon.note);
        assertEquals(3000, bon.pay.owed, 0.001);
    }

    @Test
    public void saldoKomisiDiCatatanIkutDipotongSaatSelesai() {
        DoorSettlement.Outcome o = DoorSettlement.settleOrder(TOTAL, 0, "[SALDO KOMISI Rp 3.000]", 0, 0, 7000.0,
                "TUNAI", null);
        assertEquals(0, o.pay.owed, 0.001);
        assertEquals("[SALDO KOMISI Rp 3.000]", o.note);
    }

    @Test
    public void hutangEksplisitTanpaNominalHutangnyaSisa() {
        DoorSettlement.Outcome o = DoorSettlement.settleOrder(TOTAL, CASHBACK, CATATAN, 0, 0, null, "HUTANG", null);
        assertEquals(4000, o.pay.owed, 0.001);
        assertEquals("HUTANG", o.payment);
        assertEquals(CATATAN, o.note);
    }

    @Test
    public void penandaSamaDenganTransactionDao() {
        assertEquals(com.crowja.damiupos.db.TransactionDao.CASH_BON_MARKER, DoorSettlement.CASH_BON_MARKER);
        assertEquals(com.crowja.damiupos.db.TransactionDao.PARTIAL_PAYMENT_MARKER, DoorSettlement.PARTIAL_PAYMENT_MARKER);
    }

    // ---- popup "💰 Pembayaran" cepat (DeliveryQueueActivity.askPaymentThenComplete) ----

    @Test
    public void popupCepatTetapDibukaBilaLunasSaldoTapiAdaHutangLama() {
        assertTrue(DoorSettlement.quickPayOpens(0, 5000));
        assertTrue(DoorSettlement.quickPayOpens(due(), 0));
        assertFalse(DoorSettlement.quickPayOpens(0, 0));
    }

    @Test
    public void popupCepatPakAgusBayarPasSisaTakDicatatUlang() {
        assertFalse(DoorSettlement.quickPayNeedsAdjustment(due(), 0, 4000, false));
        // 6.000 ≠ sisa → dicatat, tapi lewat settleOrder di atas hasilnya tanpa hutang.
        assertTrue(DoorSettlement.quickPayNeedsAdjustment(due(), 0, 6000, false));
        assertTrue(DoorSettlement.quickPayNeedsAdjustment(due(), 0, 0, true));
    }

    @Test
    public void popupCepatAdaHutangLamaSelaluDicatat() {
        // Bayar pas sisa penjualan tapi hutang lama tak dibayar → [BAYAR SEBAGIAN] seperti web.
        assertTrue(DoorSettlement.quickPayNeedsAdjustment(due(), 5000, 4000, false));
        // Lunas saldo + hutang lama dibayar → pelunasan hutang lama harus tercatat.
        assertTrue(DoorSettlement.quickPayNeedsAdjustment(0, 5000, 5000, false));
        DoorSettlement.Result r = DoorSettlement.settle(0, 5000, 5000, 5000.0, false);
        assertEquals(5000, r.toOldDebt, 0.001);
        assertFalse(r.shortPaid);
    }

    // ---- teks ----

    @Test
    public void barisSaldoSamaDenganStrukWa() {
        assertEquals("\nDipotong saldo cashback: -Rp 6.000\nSisa dibayar: Rp 4.000",
                DoorSettlement.prepaidLines(TOTAL, CASHBACK, 0));
        assertEquals("\nDipotong saldo komisi: -Rp 3.000\nSisa dibayar: Rp 7.000",
                DoorSettlement.prepaidLines(TOTAL, 0, 3000));
        assertEquals("", DoorSettlement.prepaidLines(TOTAL, 0, 0));
    }

    @Test
    public void pipMenyebutSaldoKomisiBukanCashback() {
        DeliveryNavLogic.DoorMoney m = new DeliveryNavLogic.DoorMoney(TOTAL, TOTAL, 0, true, "saldo komisi");
        assertEquals("Lunas (saldo komisi)", DeliveryNavLogic.payLine(DeliveryNavLogic.PayKind.COLLECT, m, "Tunai"));
        assertEquals("Sudah tertutup saldo komisi Rp 10.000 — jangan ditagih.",
                DeliveryNavLogic.payHint(DeliveryNavLogic.PayKind.COLLECT, m));
        DeliveryNavLogic.DoorMoney plain = new DeliveryNavLogic.DoorMoney(TOTAL, CASHBACK, 0, true);
        assertEquals("Lunas · Rp 10.000", DeliveryNavLogic.payLine(DeliveryNavLogic.PayKind.PAID, plain, ""));
        assertTrue(DeliveryNavLogic.payHint(DeliveryNavLogic.PayKind.COLLECT, plain).contains("− saldo cashback Rp 6.000"));
    }
}
