package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SystemChangeTextTest {

    @Test
    public void tanggalDanJamMemakaiWaktuServer() {
        assertEquals("Sabtu, 2 Januari 2027", SystemChangeText.day("2027-01-02T18:31:00+07:00"));
        assertEquals("18:31", SystemChangeText.time("2027-01-02T18:31:00+07:00"));
        assertEquals("Minggu, 27 Desember 2026", SystemChangeText.day("2026-12-27T00:05:00+07:00"));
        assertEquals("", SystemChangeText.day("kemarin"));
        assertEquals("", SystemChangeText.time(null));
    }

    @Test
    public void metaHanyaMenyebutYangAda() {
        assertEquals("18:31 · 3 gambar · 1.4.450", SystemChangeText.meta("2027-01-02T18:31:00+07:00", 3, "1.4.450"));
        assertEquals("18:31", SystemChangeText.meta("2027-01-02T18:31:00+07:00", 0, ""));
    }

    @Test
    public void ukuranDanPesanGalat() {
        assertEquals("1 KB", SystemChangeText.size(10));
        assertEquals("2,5 MB", SystemChangeText.size(2621440));
        assertEquals("Hanya Admin.", SystemChangeText.errorMessage(403, " Hanya Admin. "));
        assertEquals("Tidak ditemukan. Server mungkin belum diperbarui.", SystemChangeText.errorMessage(404, "Not Found"));
    }
}
