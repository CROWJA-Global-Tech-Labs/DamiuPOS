package com.crowja.damiupos.model;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** ⏳ Kirim mulai: sebelum jadwal pelanggan = belum waktunya diantar (gerbang alasan + konfirmasi 3×). */
public class TransactionNotBeforeTest {

    private static Transaction at(String notBefore) {
        Transaction t = new Transaction();
        t.setDeliveryNotBefore(notBefore);
        return t;
    }

    @Test public void beforeTheRequestedTimeIsEarly() {
        long now = com.crowja.damiupos.util.Ts.millis("2026-11-29 10:21:00");
        assertTrue(at("2026-11-30 08:00:00").isBeforeNotBefore(now));
    }

    @Test public void atOrAfterTheRequestedTimeIsFine() {
        long now = com.crowja.damiupos.util.Ts.millis("2026-11-30 08:00:00");
        assertFalse(at("2026-11-30 08:00:00").isBeforeNotBefore(now));
        assertFalse(at("2026-11-29 08:00:00").isBeforeNotBefore(now));
    }

    @Test public void noScheduleIsNeverEarly() {
        long now = System.currentTimeMillis();
        assertFalse(at(null).isBeforeNotBefore(now));
        assertFalse(at("").isBeforeNotBefore(now));
        assertFalse(at("null").isBeforeNotBefore(now));
    }
}
