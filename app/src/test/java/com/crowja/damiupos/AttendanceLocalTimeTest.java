package com.crowja.damiupos;

import static org.junit.Assert.assertEquals;

import java.util.TimeZone;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Absen tulisan web (ISO UTC) harus terbaca sebagai waktu lokal di rekap & jam kerja, sama dengan absen HP. */
public class AttendanceLocalTimeTest {

    private TimeZone prev;

    @Before public void wib() {
        prev = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"));
    }

    @After public void restore() {
        TimeZone.setDefault(prev);
    }

    @Test public void webClockInBeforeSevenBelongsToTheLocalDay() {
        // 06:30 WIB 26 Des = 23:30Z 25 Des: dulu masuk ke rekap tanggal 25.
        assertEquals("2026-12-26", AttendanceRecap.localDay("2026-12-25T23:30:00.000000Z"));
        assertEquals("2026-12-26", AttendanceRecap.localDay("2026-12-26 06:30:00"));
    }

    @Test public void unreadableStampIsNotADay() {
        assertEquals("?", AttendanceRecap.localDay(null));
        assertEquals("?", AttendanceRecap.localDay(""));
        assertEquals("?", AttendanceRecap.localDay("bukan-tanggal"));
    }

    @Test public void webClockOutEndsTheWorkSegmentInsteadOfRunningUntilNow() {
        long now = 1L;   // cadangan "sekarang" — tak boleh terpakai untuk stempel yang sah
        long in = ShiftReporter.parseMillis("2026-12-26 08:00:00", now);
        long out = ShiftReporter.parseMillis("2026-12-26T09:00:00.123456Z", now);   // 16:00 WIB
        assertEquals(8 * 3600000L, out - in);
    }

    @Test public void onlyMissingStampFallsBackToNow() {
        assertEquals(1234L, ShiftReporter.parseMillis(null, 1234L));
        assertEquals(1234L, ShiftReporter.parseMillis("rusak", 1234L));
    }

    @Test public void clockInTimeInReportIsLocal() {
        assertEquals("06:30", ShiftReporter.formatTime("2026-12-25T23:30:00.000000Z"));
        assertEquals("06:30", ShiftReporter.formatTime("2026-12-26 06:30:00"));
        assertEquals("-", ShiftReporter.formatTime(null));
    }
}
