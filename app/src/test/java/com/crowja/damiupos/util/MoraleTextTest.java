package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MoraleTextTest {

    @Test
    public void unreadCountShowsOnlyWhenThereIsSomethingNew() {
        assertEquals("Kabar baik", MoraleText.withNew("Kabar baik", 0));
        assertEquals("Kabar baik\n2 baru", MoraleText.withNew("Kabar baik", 2));
    }

    @Test
    public void pointsOfOneOrder() {
        assertEquals("+4", MoraleText.counted(4, 4));
        assertEquals("+2,5 dari 5", MoraleText.counted(2.5, 5));
        assertEquals("0 dari 3", MoraleText.counted(0, 3));
        // Lima galon isi dihitung satu poin.
        assertEquals("+1 dari 5", MoraleText.counted(1, 5));
    }

    @Test
    public void daySummary() {
        assertEquals("12 poin", MoraleText.day(12, 0));
        assertEquals("12,5 poin · 4 tidak dihitung", MoraleText.day(12.5, 4));
    }

    @Test
    public void errorsSayWhatHappened() {
        assertEquals("Tidak ada sinyal. Coba lagi sebentar.", MoraleText.error(0, null));
        assertEquals("Fitur ini belum tersedia di server.", MoraleText.error(404, null));
        assertEquals("Fitur ini belum tersedia di server.", MoraleText.error(404, "The route api/staff/points could not be found."));
        assertEquals("Staf tidak dikenal di cabang ini. Masuk lagi dengan PIN Anda.", MoraleText.error(404, "Staf tidak dikenal di cabang ini. Masuk lagi dengan PIN Anda."));
        assertEquals("Gagal memuat (kode 500).", MoraleText.error(500, ""));
    }
}
