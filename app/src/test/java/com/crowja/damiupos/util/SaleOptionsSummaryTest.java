package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.model.Transaction;

import org.junit.Test;

public class SaleOptionsSummaryTest {

    private static String line(SaleOptionsSummary.Facts f) {
        return SaleOptionsSummary.line(SaleOptionsSummary.items(f), f);
    }

    @Test
    public void penjualanBiasa_tanpaRingkasan() {
        SaleOptionsSummary.Facts f = new SaleOptionsSummary.Facts();
        assertTrue(SaleOptionsSummary.items(f).isEmpty());
        assertEquals("Ongkir, diskon, botol, catatan, tanggal", line(f));
        f.multiLoc = true;
        assertEquals("Botol, catatan, tanggal", line(f));
        f.multiLoc = false;
        f.jual = false;
        assertEquals("Catatan, tanggal", line(f));
    }

    @Test
    public void semuaIsianDisebut() {
        SaleOptionsSummary.Facts f = new SaleOptionsSummary.Facts();
        f.ongkirType = Transaction.ONGKIR_PER_GALON;
        f.ongkir = 1000;
        f.ongkirTotal = 2000;
        f.diskon = 1500;
        f.ownership = Transaction.OWNERSHIP_BAWA_SENDIRI;
        f.bottles = 1;
        f.bottlePrice = 35000;
        f.reseller = "Budi";
        f.galonType = "Biasa";
        f.priority = true;
        f.priorityReason = "hajatan";
        f.device = "HP Kurir";
        f.pickedDate = "1 Jan 2027 08:00";
        f.note = "titip\nsatpam";
        assertEquals("Ongkir Rp 1.000/galon · Diskon Rp 1.500 · Beli 1 botol × Rp 35.000 · Botol sendiri"
                + " · Reseller Budi · Jenis galon Biasa · Prioritas: hajatan · Dikerjakan oleh HP Kurir"
                + " · Tanggal 1 Jan 2027 08:00 · Catatan: titip satpam", line(f));
        assertFalse(SaleOptionsSummary.anyWarn(SaleOptionsSummary.items(f)));
    }

    @Test
    public void konfirmasi_hanyaYangBelumDisebutDiRincian() {
        SaleOptionsSummary.Facts f = new SaleOptionsSummary.Facts();
        f.ongkirType = Transaction.ONGKIR_BORONGAN;
        f.ongkir = f.ongkirTotal = 5000;
        f.ownership = Transaction.OWNERSHIP_BAWA_SENDIRI;
        assertEquals("", SaleOptionsSummary.confirmLine(SaleOptionsSummary.items(f)));
        f.diskon = 1000;
        f.note = "pagi";
        assertEquals("Diskon Rp 1.000\nCatatan: pagi", SaleOptionsSummary.confirmLine(SaleOptionsSummary.items(f)));
    }

    @Test
    public void borongan() {
        SaleOptionsSummary.Facts f = new SaleOptionsSummary.Facts();
        f.ongkirType = Transaction.ONGKIR_BORONGAN;
        f.ongkir = f.ongkirTotal = 5000;
        assertEquals("Ongkir borongan Rp 5.000", line(f));
    }

    @Test
    public void wajibOngkirKosong_diperingatkan() {
        SaleOptionsSummary.Facts f = new SaleOptionsSummary.Facts();
        f.ongkirRequired = true;
        f.ongkirType = Transaction.ONGKIR_PER_GALON;
        assertEquals("Ongkir wajib, belum diisi", line(f));
        assertTrue(SaleOptionsSummary.anyWarn(SaleOptionsSummary.items(f)));
        f.freePromo = true;
        assertTrue(SaleOptionsSummary.items(f).isEmpty());
    }

    @Test
    public void botolTanpaHarga_diperingatkan() {
        SaleOptionsSummary.Facts f = new SaleOptionsSummary.Facts();
        f.ownership = Transaction.OWNERSHIP_BELI;
        assertEquals("Botol dibeli", line(f));
        f.water = 3;
        assertEquals("Botol dibeli 0, tercatat pinjam", line(f));
        assertTrue(SaleOptionsSummary.anyWarn(SaleOptionsSummary.items(f)));
        f.umum = true;
        assertEquals("Botol dibeli 0, tercatat botol sendiri", line(f));
        f.multiLoc = true;
        assertEquals("Botol dibeli", line(f));
        f.multiLoc = false;
        f.bottles = 2;
        assertEquals("Beli 2 botol × Rp 0", line(f));
        assertTrue(SaleOptionsSummary.anyWarn(SaleOptionsSummary.items(f)));
    }

    /** Isian jual yang tertinggal di form tidak ikut disimpan pada Galon Kembali, jadi tidak disebut. */
    @Test
    public void galonKembali_hanyaYangBerlaku() {
        SaleOptionsSummary.Facts f = new SaleOptionsSummary.Facts();
        f.jual = false;
        f.ongkirRequired = true;
        f.ongkirType = Transaction.ONGKIR_PER_GALON;
        f.ongkir = 1000;
        f.diskon = 500;
        f.reseller = "Budi";
        f.ownership = Transaction.OWNERSHIP_BELI;
        f.bottles = 1;
        f.komisiPerGalon = 500;
        f.note = "pagi";
        assertEquals("Komisi Rp 500/galon · Catatan: pagi", line(f));
    }

    /** Dibagi ke beberapa lokasi: ongkir, botol, dan perangkat ada di kartu pembagian. */
    @Test
    public void bagiLokasi_ongkirDanPerangkatTidakDisebut() {
        SaleOptionsSummary.Facts f = new SaleOptionsSummary.Facts();
        f.multiLoc = true;
        f.ongkirRequired = true;
        f.diskon = 500;
        f.bottles = 1;
        f.device = "HP Kurir";
        f.ownership = Transaction.OWNERSHIP_BAWA_SENDIRI;
        f.reseller = "Budi";
        assertEquals("Botol sendiri · Reseller Budi", line(f));
    }

    @Test
    public void catatanPanjangDipotong() {
        SaleOptionsSummary.Facts f = new SaleOptionsSummary.Facts();
        f.note = "a234567890 b234567890 c234567890 d234567890 e";
        assertEquals("Catatan: a234567890 b234567890 c234567890 d23456…", line(f));
    }
}
