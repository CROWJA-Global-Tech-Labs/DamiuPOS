package com.crowja.damiupos.model;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 30/11/2026 (ibu Rini Agen frez): lokasi "Toko" disimpan dengan tarif Rp0 (gratis ongkir), tapi Transaksi Baru
 * mengambil ongkir Rp1.000 dari order terakhir dan menolak "Tanpa" ongkir. Tarif 0 yang tersimpan = gratis; hanya
 * lokasi tanpa tarif (null) yang boleh menebak dari riwayat.
 */
public class CustomerLocationZeroRateTest {

    private static Customer.Location loc(Double ongkir) {
        Customer.Location l = new Customer.Location("Toko", -7.52239, 110.76471, false);
        l.ongkir = ongkir;
        return l;
    }

    @Test
    public void tarifNolTersimpan_gratis_tanpaTebakanRiwayat() {
        Customer.Location l = loc(0.0);
        assertTrue(l.hasRate());
        assertFalse(Customer.Location.historyRateAllowed(l));
        assertFalse(l.chargesOngkir());
    }

    @Test
    public void tanpaTarif_bolehTebakRiwayat() {
        assertFalse(loc(null).hasRate());
        assertTrue(Customer.Location.historyRateAllowed(loc(null)));
        assertTrue(Customer.Location.historyRateAllowed(loc(Double.NaN)));
        assertTrue(Customer.Location.historyRateAllowed(null));
    }

    @Test
    public void bertarif_tidakPerluRiwayat() {
        assertFalse(Customer.Location.historyRateAllowed(loc(1000.0)));
    }
}
