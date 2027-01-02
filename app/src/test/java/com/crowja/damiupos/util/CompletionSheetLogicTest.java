package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.util.CompletionSheetLogic.Bill;
import com.crowja.damiupos.util.CompletionSheetLogic.Draft;
import com.crowja.damiupos.util.CompletionSheetLogic.Facts;
import com.crowja.damiupos.util.CompletionSheetLogic.Kind;
import com.crowja.damiupos.util.CompletionSheetLogic.Missing;
import com.crowja.damiupos.util.CompletionSheetLogic.Outcome;
import com.crowja.damiupos.util.CompletionSheetLogic.Pay;
import com.crowja.damiupos.util.CompletionSheetLogic.Reason;

import org.junit.Test;

public class CompletionSheetLogicTest {

    private static Facts sale(double due, double prior) {
        Facts f = new Facts();
        f.bill = CompletionSheetLogic.billOf(false, due, prior, false, "CASH");
        f.total = due;
        f.saleDue = due;
        f.prior = prior;
        f.oldDebt = prior;
        f.seededGalon = 2;
        return f;
    }

    private static Draft ok(int qty) {
        Draft d = new Draft();
        d.qty = qty;
        d.galonOk = true;
        return d;
    }

    private static String button(Facts f, Draft d) {
        return CompletionSheetLogic.buttonText(f, d);
    }

    @Test
    public void hanyaJualDanAmbilGalonYangMemakaiLembar() {
        assertEquals(Kind.SALE, CompletionSheetLogic.kindOf("JUAL", false));
        assertEquals(Kind.PICKUP, CompletionSheetLogic.kindOf("KEMBALI", false));
        assertEquals(Kind.NONE, CompletionSheetLogic.kindOf("KEMBALI", true));
        assertEquals(Kind.NONE, CompletionSheetLogic.kindOf(null, false));
    }

    @Test
    public void uangPas_terkunciSampaiGalonDipastikan() {
        Facts f = sale(12000, 0);
        Draft d = new Draft();
        d.qty = 2;
        assertEquals(Missing.GALON, CompletionSheetLogic.missing(f, d));
        assertEquals("Pastikan galon kosong dulu", button(f, d));
        assertEquals("Sesuai, terima 2 galon", CompletionSheetLogic.confirmText(f.kind, d));
        d.galonOk = true;
        assertNull(CompletionSheetLogic.missing(f, d));
        assertEquals("Selesai, terima Rp 12.000", button(f, d));
        assertEquals(12000, CompletionSheetLogic.paid(f, d), 0);
    }

    @Test
    public void mengubahJumlahGalonMembatalkanKepastian() {
        Draft d = ok(2);
        CompletionSheetLogic.setQty(d, 2);
        assertTrue(d.galonOk);
        CompletionSheetLogic.setQty(d, 1);
        assertFalse(d.galonOk);
        CompletionSheetLogic.setQty(d, -1);
        d.galonOk = true;
        assertEquals(Missing.GALON, CompletionSheetLogic.missing(sale(12000, 0), d));
    }

    @Test
    public void nominalLain_kosongNolAtauBukanAngkaDitolak() {
        Facts f = sale(12000, 0);
        Draft d = ok(2);
        d.pay = Pay.OTHER;
        for (String s : new String[]{"", "0", "abc", "-5"}) {
            d.amount = s;
            assertEquals(s, Missing.AMOUNT, CompletionSheetLogic.missing(f, d));
        }
        d.amount = "10000";
        assertEquals("Selesai, terima Rp 10.000", button(f, d));
        assertEquals("Kurang Rp 2.000, dicatat sebagai hutang pesanan ini.", CompletionSheetLogic.amountNote(f, d));
        d.amount = "20000";
        assertEquals("Kembalian Rp 8.000.", CompletionSheetLogic.amountNote(f, d));
    }

    @Test
    public void hutangLama_ditagihBersamaPesanan() {
        Facts f = sale(12000, 20000);
        Draft d = ok(2);
        assertEquals("Selesai, terima Rp 32.000", button(f, d));
        d.pay = Pay.OTHER;
        d.amount = "12000";
        assertEquals("Hutang lama Rp 20.000 belum dibayar.", CompletionSheetLogic.amountNote(f, d));
        d.amount = "20000";
        assertEquals("Hutang lama dibayar Rp 8.000, sisa Rp 12.000.", CompletionSheetLogic.amountNote(f, d));
        d.amount = "40000";
        assertEquals("Hutang lama dibayar Rp 20.000, lunas.\nKembalian Rp 8.000.", CompletionSheetLogic.amountNote(f, d));
    }

    @Test
    public void hutangLamaDitagihDiPintuLain_kelebihanTetapMelunasi() {
        Facts f = sale(12000, 0);
        f.oldDebt = 5000;
        Draft d = ok(2);
        assertEquals("Selesai, terima Rp 12.000", button(f, d));
        d.pay = Pay.OTHER;
        d.amount = "15000";
        assertEquals("Hutang lama dibayar Rp 3.000, sisa Rp 2.000.", CompletionSheetLogic.amountNote(f, d));
    }

    @Test
    public void kasbon_wajibAlasanDanFoto() {
        Facts f = sale(12000, 0);
        Draft d = ok(2);
        d.pay = Pay.KASBON;
        assertEquals(Missing.PHOTO, CompletionSheetLogic.missing(f, d));
        d.reason = Reason.OTHER;
        d.reasonText = "  ";
        assertEquals(Missing.REASON, CompletionSheetLogic.missing(f, d));
        d.reasonText = " lupa dompet ";
        assertEquals("Lainnya — lupa dompet", CompletionSheetLogic.reasonNote(d, "A", "B", "Lainnya"));
        d.photoPath = "x.jpg";
        assertEquals("Selesai, catat kasbon Rp 12.000", button(f, d));
        assertNull(CompletionSheetLogic.paid(f, d));
    }

    @Test
    public void pesananHabisDibayarSaldo_hutangLamaBelumDibayarBukanKasbon() {
        Facts f = sale(0, 20000);
        Draft d = ok(2);
        assertEquals("Selesai, terima Rp 20.000", button(f, d));
        d.pay = Pay.KASBON;
        assertEquals("Selesai, hutang lama belum dibayar", button(f, d));
    }

    @Test
    public void tagihan_urutannyaSamaDenganDialogLama() {
        assertEquals(Bill.LUNAS, CompletionSheetLogic.billOf(true, 12000, 0, true, "HUTANG"));
        assertEquals(Bill.NOTHING, CompletionSheetLogic.billOf(false, 0, 0, true, "HUTANG"));
        assertEquals(Bill.KASBON, CompletionSheetLogic.billOf(false, 12000, 0, true, "HUTANG"));
        assertEquals(Bill.HUTANG, CompletionSheetLogic.billOf(false, 12000, 0, false, "hutang"));
        assertEquals(Bill.COLLECT, CompletionSheetLogic.billOf(false, 0, 5000, false, null));
    }

    @Test
    public void rincianTagihan_hanyaBilaAdaPotonganAtauHutangLama() {
        assertEquals("Tagih Rp 12.000", CompletionSheetLogic.billText(sale(12000, 0)));
        Facts t = sale(12000, 0);
        t.payLabel = "Transfer";
        assertEquals("Tagih Rp 12.000 (Transfer)", CompletionSheetLogic.billText(t));
        Facts f = sale(4000, 20000);
        f.total = 10000;
        f.prepaidLabel = "saldo cashback";
        f.debtDay = "8 Nov";
        assertEquals("Tagih Rp 24.000\nPesanan Rp 10.000\nDipotong saldo cashback Rp 6.000\nHutang lama 8 Nov Rp 20.000",
                CompletionSheetLogic.billText(f));
    }

    @Test
    public void sudahLunas_tidakMenanyakanUang() {
        Facts f = sale(12000, 0);
        f.bill = Bill.LUNAS;
        Draft d = ok(2);
        d.pay = Pay.KASBON;   // sisa pilihan sebelum tanda lunas tiba
        assertEquals("Selesai", button(f, d));
        assertNull(CompletionSheetLogic.paid(f, d));
    }

    @Test
    public void fotoWajibMenahanTombol() {
        Draft d = ok(2);
        for (int i = 0; i < 4; i++) {
            Facts f = sale(12000, 0);
            if (i == 0) f.orderProof = true;
            if (i == 1) f.deviceProof = true;
            if (i == 2) f.branchProof = true;
            if (i == 3) f.cashBonMark = true;
            assertEquals(Missing.PHOTO, CompletionSheetLogic.missing(f, d));
            assertEquals("Ambil foto bukti dulu", button(f, d));
        }
    }

    @Test
    public void ambilGalon_pilihKelanjutanDulu() {
        Facts f = new Facts();
        f.kind = Kind.PICKUP;
        f.seededGalon = 3;
        Draft d = new Draft();
        d.qty = 3;
        assertEquals("Sesuai, ambil 3 galon", CompletionSheetLogic.confirmText(f.kind, d));
        assertEquals(Missing.GALON, CompletionSheetLogic.missing(f, d));
        d.galonOk = true;
        assertEquals(Missing.OUTCOME, CompletionSheetLogic.missing(f, d));
        d.outcome = Outcome.LATER;
        assertEquals("Selesai, ambil 3 galon", button(f, d));
        d.outcome = Outcome.STOP;
        assertEquals("Selesai, berhenti langganan", button(f, d));
        f.branchProof = true;
        assertEquals(Missing.PHOTO, CompletionSheetLogic.missing(f, d));
        // Pesanan baru membatalkan tugas ini: galon & foto belum perlu.
        d.outcome = Outcome.ORDER_NOW;
        d.galonOk = false;
        assertEquals("Buat pesanan baru", button(f, d));
    }

    @Test
    public void sidikBerubahBilaTagihanBerubah() {
        Facts a = sale(12000, 0);
        Facts b = sale(12000, 0);
        assertEquals(a.fingerprint(), b.fingerprint());
        b.bill = Bill.LUNAS;
        assertNotEquals(a.fingerprint(), b.fingerprint());
        assertNotEquals(a.fingerprint(), sale(12000, 1000).fingerprint());
        Facts c = sale(12000, 0);
        c.items = "2 Bio Galon";
        assertNotEquals(a.fingerprint(), c.fingerprint());
    }
}
