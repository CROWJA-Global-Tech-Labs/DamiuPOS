package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class SyncValuesTest {

    @Test
    public void angkaBesarDanKoordinatTidakTerpotong() {
        assertEquals("1234567", SyncValues.realText(1234567));
        assertEquals("110.412345", SyncValues.realText(110.412345));
        assertEquals("-7.0501234", SyncValues.realText(-7.0501234));
        assertEquals("0.00001234", SyncValues.realText(0.00001234));
        assertEquals("0", SyncValues.realText(0));
        assertEquals("0", SyncValues.realText(Double.NaN));
    }

    @Test
    public void catatanOrderTidakAdaYangDibuang() {
        assertEquals("web", SyncValues.seedOrderNote("web", ""));
        assertEquals("hp", SyncValues.seedOrderNote(null, " hp "));
        assertEquals("Taruh di teras", SyncValues.seedOrderNote("Taruh di teras", "teras"));
        assertEquals("taruh di teras", SyncValues.seedOrderNote("Teras", "taruh di teras"));
        assertEquals("pagar hijau\nketuk dulu", SyncValues.seedOrderNote("pagar hijau", "ketuk dulu"));
    }

    @Test
    public void gabunganTerlaluPanjangMemakaiCatatanWeb() {
        StringBuilder sb = new StringBuilder();
        while (sb.length() < SyncValues.ORDER_NOTE_MAX - 5) sb.append('a');
        assertEquals(sb.toString(), SyncValues.seedOrderNote(sb.toString(), "ketuk dulu"));
    }

    @Test
    public void kursorMundurHanyaBilaBarisSudahTerlewati() {
        String kept = "2026-12-26 08:00:00.123456";
        assertEquals(kept, SyncValues.rewindCursor("2026-12-26 09:00:00.000000|abc", kept));
        // Tepat di stempel itu: uuid di kursor bisa sudah melewati barisnya.
        assertEquals(kept, SyncValues.rewindCursor(kept + "|zzz", kept));
        assertNull(SyncValues.rewindCursor("2026-12-26 07:59:59.999999|abc", kept));
        assertNull(SyncValues.rewindCursor("", kept));
        assertNull(SyncValues.rewindCursor(null, kept));
        assertNull(SyncValues.rewindCursor("2026-12-26 09:00:00.000000|abc", null));
    }
}
