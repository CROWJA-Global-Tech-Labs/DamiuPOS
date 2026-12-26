package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ServerClockTest {

    private static final long T = 1_798_000_000_000L;
    private static final long MIN = 60_000L;
    private static final long HOUR = 60 * MIN;

    @Test
    public void selisihKecilTetapJamHp() {
        assertEquals(T, ServerClock.pick(T, T + 90_000));
        assertEquals(T, ServerClock.pick(T, T - 90_000));
    }

    @Test
    public void jamMelencengMemakaiJamServer() {
        assertEquals(T + 10 * MIN, ServerClock.pick(T, T + 10 * MIN));
        assertEquals(T - 26 * HOUR, ServerClock.pick(T, T - 26 * HOUR));
        assertEquals(T + 3 * HOUR, ServerClock.pick(T, T + 3 * HOUR));
    }

    @Test
    public void bedaZonaWaktuIndonesiaBukanJamSalah() {
        assertEquals(T, ServerClock.pick(T, T + HOUR));
        assertEquals(T, ServerClock.pick(T, T - 2 * HOUR + MIN));
        assertEquals(T + 90 * MIN, ServerClock.pick(T, T + 90 * MIN));
    }
}
