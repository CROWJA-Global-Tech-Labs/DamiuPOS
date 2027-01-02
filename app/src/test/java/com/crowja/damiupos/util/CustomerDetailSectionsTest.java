package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.util.CustomerDetailSections.Facts;
import com.crowja.damiupos.util.CustomerDetailSections.Part;
import com.crowja.damiupos.util.CustomerDetailSections.Tone;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

public class CustomerDetailSectionsTest {

    private static final TimeZone WIB = TimeZone.getTimeZone("Asia/Jakarta");
    private static final long HOUR = 3600000L;
    /** 2 Januari 2027 01:00 WIB. */
    private static final long NOW = 1798826400000L;

    private static List<Part> parts(int section, Facts f) {
        return CustomerDetailSections.summary(section, f, NOW, WIB);
    }

    private static String text(int section, Facts f) {
        StringBuilder sb = new StringBuilder();
        for (Part p : parts(section, f)) sb.append(sb.length() > 0 ? " | " : "").append(p.text);
        return sb.toString();
    }

    @Test
    public void pelangganBaru_kosong() {
        Facts f = new Facts();
        assertEquals("Belum pernah order", text(CustomerDetailSections.RINGKASAN, f));
        assertEquals("Tidak ada hutang", text(CustomerDetailSections.UANG, f));
        assertEquals("Lokasi belum ditandai | Foto belum ada", text(CustomerDetailSections.LOKASI, f));
        assertEquals("Belum ada transaksi", text(CustomerDetailSections.RIWAYAT, f));
    }

    @Test
    public void hutangPalingDepanDanMerah() {
        Facts f = new Facts();
        f.cashback = 5000;
        f.giftsWaiting = 2;
        f.specialPrice = true;
        f.debt = 125000;
        assertEquals("Hutang Rp 125.000 | 2 gift belum diberikan | Cashback Rp 5.000 | Harga khusus",
                text(CustomerDetailSections.UANG, f));
        assertEquals(Tone.DANGER, parts(CustomerDetailSections.UANG, f).get(0).tone);
    }

    @Test
    public void lokasi_alamatTetapTerbacaTanpaDibuka() {
        Facts f = new Facts();
        f.address = " Jl. Mawar 3 ";
        f.locations = 2;
        f.ongkir = true;
        f.photo = true;
        assertEquals("2 lokasi | Ada ongkir | Jl. Mawar 3", text(CustomerDetailSections.LOKASI, f));
        f.photo = false;
        f.locations = 1;
        assertEquals("Foto belum ada | Ada ongkir | Jl. Mawar 3", text(CustomerDetailSections.LOKASI, f));
        assertEquals(Tone.WARN, parts(CustomerDetailSections.LOKASI, f).get(0).tone);
    }

    @Test
    public void orderTerakhir_dihitungPerTanggalSetempat() {
        Facts f = new Facts();
        f.transactions = 3;
        // Ada transaksi tapi tanggalnya belum diketahui: jangan mengaku belum pernah order.
        assertEquals("", text(CustomerDetailSections.RINGKASAN, f));
        f.lastOrderMs = NOW - HOUR / 2;
        assertEquals("Order terakhir hari ini", text(CustomerDetailSections.RINGKASAN, f));
        f.lastOrderMs = NOW - 2 * HOUR;
        assertEquals("Order terakhir kemarin", text(CustomerDetailSections.RINGKASAN, f));
        f.lastOrderMs = NOW - 5 * 24 * HOUR;
        f.reseller = true;
        assertEquals("Reseller | Order terakhir 5 hari lalu", text(CustomerDetailSections.RINGKASAN, f));
    }

    @Test
    public void riwayat_waktuAntarHanyaBilaAda() {
        Facts f = new Facts();
        f.transactions = 12;
        assertEquals("12 transaksi", text(CustomerDetailSections.RIWAYAT, f));
        f.deliveryAvg = "17 mnt 36 dtk";
        assertEquals("12 transaksi | Rata-rata antar 17 mnt 36 dtk", text(CustomerDetailSections.RIWAYAT, f));
    }

    @Test
    public void hanyaRingkasanTerbukaDiAwal() {
        assertTrue(CustomerDetailSections.openAtFirst(CustomerDetailSections.RINGKASAN));
        for (int i = 1; i < CustomerDetailSections.COUNT; i++) assertFalse(CustomerDetailSections.openAtFirst(i));
    }

    @Test
    public void pelangganUmum_takDimintaLokasiDanFoto() {
        Facts f = new Facts();
        f.walkIn = true;
        assertEquals("", text(CustomerDetailSections.LOKASI, f));
    }

    @Test
    public void teksKapsulSelaluTerbaca() {
        assertEquals(0xFFFFFFFF, CustomerDetailSections.textOn(0xFF1565C0));
        assertEquals(0xFF000000, CustomerDetailSections.textOn(0xFF388E3C));   // putih hanya 4,12:1
        assertEquals(0xFF000000, CustomerDetailSections.textOn(0xFFF57C00));
    }

    @Test
    public void tandaDiAtas() {
        assertEquals("Data bermasalah: Nomor HP tidak sesuai, Lainnya\nCatatan: nomor mati\n"
                        + "Ketuk untuk ubah atau tandai sudah diperbaiki",
                CustomerDetailSections.issueText(Arrays.asList("Nomor HP tidak sesuai", "Lainnya"), " nomor mati "));
        assertEquals("Data bermasalah\nKetuk untuk ubah atau tandai sudah diperbaiki",
                CustomerDetailSections.issueText(Collections.emptyList(), null));
        assertEquals("Pelanggan prioritas", CustomerDetailSections.priorityText(" "));
        assertEquals("Pelanggan prioritas: hajatan", CustomerDetailSections.priorityText("hajatan"));
    }
}
