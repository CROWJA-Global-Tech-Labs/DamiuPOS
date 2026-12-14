package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FuelRulesTest {

    @Test
    public void fuelWordsMatchProductionSpellings() {
        String[] fuel = {"bensin", "Pertalite", "bensin karisma", "solar", "solar penther", "b3nsin",
                "bensi  viar box", "petalite viar puckup", "BBM motor", "Pertamax", "pertadex", "Dexlite"};
        for (String n : fuel) assertTrue(n, FuelRules.matchesFuelWord(n));
        String[] other = {"oli", "ganti ban", "tambal ban viar box", "rantai", "ban viar", "bengkel", "", null};
        for (String n : other) assertFalse(String.valueOf(n), FuelRules.matchesFuelWord(n));
    }

    @Test
    public void fuelRuleNeedsVehicleCategory() {
        assertTrue(FuelRules.isFuel("KENDARAAN", null, "bensin"));
        assertTrue(FuelRules.isFuel("KENDARAAN", 1, "isi tangki"));
        assertFalse(FuelRules.isFuel("KENDARAAN", null, "ganti ban"));
        assertFalse(FuelRules.isFuel("UMUM", 1, "bensin"));
        assertFalse(FuelRules.isFuel(null, null, "bensin"));
    }

    @Test
    public void explicitZeroBeatsTheName() {
        assertFalse(FuelRules.isFuel("KENDARAAN", 0, "bensin"));
    }

    @Test
    public void editingPresetsKindForAnyCategory() {
        assertFalse(FuelRules.editDefaultsToFuel("UMUM", null, "Ganti ban"));
        assertFalse(FuelRules.editDefaultsToFuel("UMUM", null, "ganti oli"));
        assertTrue(FuelRules.editDefaultsToFuel("UMUM", null, "pertalite"));
        assertTrue(FuelRules.editDefaultsToFuel("KENDARAAN", 1, "isi tangki"));
        assertFalse(FuelRules.editDefaultsToFuel("KENDARAAN", 0, "bensin"));
    }

    @Test
    public void emptyFieldClearsOnlyAValueThePhoneHad() {
        // Tak pernah terisi di HP: null, supaya push tidak menghapus isian web.
        assertNull(FuelRules.litersToStore(0, null));
        assertNull(FuelRules.odometerToStore(0, null));
        // Pernah terisi (atau pengosongannya belum terkirim): 0 = kosongkan di server.
        assertEquals(Double.valueOf(0), FuelRules.litersToStore(0, 3.5));
        assertEquals(Double.valueOf(0), FuelRules.litersToStore(0, 0d));
        assertEquals(Long.valueOf(0), FuelRules.odometerToStore(0, 12345L));
        assertEquals(Long.valueOf(0), FuelRules.odometerToStore(0, 0L));
        assertEquals(Double.valueOf(2), FuelRules.litersToStore(2, null));
        assertEquals(Long.valueOf(500), FuelRules.odometerToStore(500, 400L));
    }

    @Test
    public void decimalAcceptsCommaOrDot() {
        assertEquals(3.5, FuelRules.parseDecimal("3,5"), 0.0001);
        assertEquals(3.5, FuelRules.parseDecimal(" 3.5 "), 0.0001);
        assertEquals(1000.5, FuelRules.parseDecimal("1.000,5"), 0.0001);
        assertEquals(3.0, FuelRules.parseDecimal("3,"), 0.0001);
        assertEquals(0.5, FuelRules.parseDecimal(",5"), 0.0001);
        assertNull(FuelRules.parseDecimal(""));
        assertNull(FuelRules.parseDecimal(null));
        assertNull(FuelRules.parseDecimal("3,5,1"));
        assertNull(FuelRules.parseDecimal("-2"));
        assertNull(FuelRules.parseDecimal("."));
        assertNull(FuelRules.parseDecimal("1e3"));
    }

    @Test
    public void litersFromForm() {
        assertEquals(0, FuelRules.parseLiters(""), 0);
        assertEquals(0, FuelRules.parseLiters("0"), 0);
        assertEquals(3.46, FuelRules.parseLiters("3,456"), 0.00001);
        assertEquals(1000, FuelRules.parseLiters("1000"), 0);
        assertNull(FuelRules.parseLiters("1000,5"));
        assertNull(FuelRules.parseLiters("0,001"));
        assertNull(FuelRules.parseLiters("abc"));
    }

    @Test
    public void odometerFromForm() {
        assertEquals(Long.valueOf(0), FuelRules.parseOdometer(""));
        assertEquals(Long.valueOf(12345), FuelRules.parseOdometer("12345"));
        assertEquals(Long.valueOf(9999999), FuelRules.parseOdometer("9999999"));
        assertNull(FuelRules.parseOdometer("10000000"));
        assertNull(FuelRules.parseOdometer("12,5"));
        assertNull(FuelRules.parseOdometer("99999999999999999999"));
    }

    @Test
    public void livePricePerLiter() {
        assertEquals("≈ Rp10.000 per liter", FuelRules.pricePreview("35000", "3,5"));
        assertEquals("≈ Rp10.000 per liter", FuelRules.pricePreview("35000", "3.5"));
        assertEquals("≈ Rp13.333 per liter", FuelRules.pricePreview("20000", "1,5"));
        assertEquals("", FuelRules.pricePreview("", "3,5"));
        assertEquals("", FuelRules.pricePreview("35000", ""));
        assertEquals("", FuelRules.pricePreview("35000", "0"));
        assertEquals("", FuelRules.pricePreview("35000", "3,,5"));
    }

    @Test
    public void blankNameBecomesAutoName() {
        assertEquals("Bensin Viar", FuelRules.resolveName("  ", "Viar", null));
        assertEquals("Bensin", FuelRules.resolveName("", "", null));
        assertEquals("pertalite", FuelRules.resolveName("pertalite", "Viar", null));
        // Nama otomatis ikut armada baru saat diedit; nama ketikan sendiri dibiarkan.
        assertEquals("Bensin Motor", FuelRules.resolveName("Bensin Viar", "Motor", "Viar"));
        assertEquals("solar", FuelRules.resolveName("solar", "Motor", "Viar"));
    }

    @Test
    public void editFieldShowsPlainLiters() {
        assertEquals("", FuelRules.editLiters(0));
        assertEquals("3,5", FuelRules.editLiters(3.5));
        assertEquals("40", FuelRules.editLiters(40));
        assertEquals("1000", FuelRules.editLiters(1000));
    }

    @Test
    public void indonesianNumbers() {
        assertEquals("0", FuelRules.num(0, 0));
        assertEquals("1.234.567", FuelRules.num(1234567, 0));
        assertEquals("1.234,50", FuelRules.num(1234.5, 2));
        assertEquals("3", FuelRules.num(2.5, 0));
        assertEquals("-1.500", FuelRules.num(-1500, 0));
    }

    @Test
    public void rowTextShowsOnlyFilledParts() {
        assertEquals("3,50 L · Rp10.000/L · km 12.345", FuelRules.fuelParts(35000, 3.5, 12345));
        assertEquals("km 12.345", FuelRules.fuelParts(35000, 0, 12345));
        assertEquals("", FuelRules.fuelParts(35000, 0, -1));
        assertEquals("⛽ Bensin", FuelRules.kindLine(true, 35000, 0, 0));
        assertEquals("⛽ Bensin · 3,50 L · Rp10.000/L", FuelRules.kindLine(true, 35000, 3.5, 0));
        assertEquals("🔧 Servis & lain", FuelRules.kindLine(false, 35000, 3.5, 12345));
    }
}
