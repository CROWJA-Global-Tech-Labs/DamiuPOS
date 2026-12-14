package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Calendar;
import java.util.GregorianCalendar;

public class OpenHoursTest {

    private static final long MIN = 60_000L;

    @Before
    public void hours() {
        OpenHours.configure("08:00", "17:00");
    }

    @After
    public void reset() {
        OpenHours.configure("00:00", "00:00");
    }

    private static long at(int day, int hour, int minute) {
        return new GregorianCalendar(2026, Calendar.SEPTEMBER, day, hour, minute).getTimeInMillis();
    }

    @Test
    public void closedHoursDoNotCount() {
        assertEquals(30 * MIN, OpenHours.between(at(2, 21, 0), at(3, 8, 30)));
        assertEquals(0, OpenHours.between(at(2, 18, 0), at(2, 23, 0)));
        assertEquals(180 * MIN, OpenHours.between(at(2, 16, 0), at(3, 10, 0)));
        assertEquals(1080 * MIN, OpenHours.between(at(1, 17, 0), at(3, 17, 0)));
    }

    @Test
    public void scheduledStaysNegative() {
        assertEquals(-5 * MIN, OpenHours.age(-5 * MIN, at(3, 8, 30)));
        assertEquals(30 * MIN, OpenHours.age(690 * MIN, at(3, 8, 30)));
    }

    @Test
    public void invalidHoursFallBackAndAllDayCountsEverything() {
        OpenHours.configure("", "17:00:00");
        assertEquals(30 * MIN, OpenHours.between(at(2, 21, 0), at(3, 8, 30)));
        OpenHours.configure("00:00", "00:00");
        assertEquals(690 * MIN, OpenHours.between(at(2, 21, 0), at(3, 8, 30)));
    }
}
