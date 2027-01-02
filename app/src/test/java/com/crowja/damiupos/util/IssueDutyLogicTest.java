package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class IssueDutyLogicTest {

    private static final String NOTE = "Galon bocor sudah ditukar";

    private static String done(String with, String name, String note) {
        return IssueDutyLogic.doneError(with, name, note, 10, false, null, null);
    }

    @Test
    public void doneNeedsSourceAndNote() {
        assertNotNull(done(null, null, NOTE));
        assertNotNull(done(IssueDutyLogic.WITH_CUSTOMER, null, "  ok       "));
        assertNotNull(done(IssueDutyLogic.WITH_STAFF, " ", NOTE));
        assertNull(done(IssueDutyLogic.WITH_STAFF, "Rafi", NOTE));
        assertNull(done(IssueDutyLogic.WITH_SELF, null, NOTE));
    }

    @Test
    public void moneyNeedsAResolutionAndCashbackNeedsAnAmount() {
        assertNotNull(IssueDutyLogic.doneError(IssueDutyLogic.WITH_SELF, null, NOTE, 10, true, null, "5000"));
        assertNotNull(IssueDutyLogic.doneError(IssueDutyLogic.WITH_SELF, null, NOTE, 10, true, "refund_saldo", ""));
        assertNull(IssueDutyLogic.doneError(IssueDutyLogic.WITH_SELF, null, NOTE, 10, true, "refund_saldo", "5.000"));
        assertNull(IssueDutyLogic.doneError(IssueDutyLogic.WITH_SELF, null, NOTE, 10, true, "tunai", ""));
    }

    @Test
    public void laterNeedsAReason() {
        assertNotNull(IssueDutyLogic.laterError("besok aja", 10));
        assertNull(IssueDutyLogic.laterError("Konsumen baru di rumah besok", 10));
    }

    @Test
    public void onlyAnOldServerLetsThemPassSilently() {
        assertTrue(IssueDutyLogic.passOnError(404));
        for (int code : new int[]{0, 401, 422, 500, 503}) assertFalse(IssueDutyLogic.passOnError(code));
    }

    @Test
    public void someoneElsesProblemSaysWhyItIsAsked() {
        assertEquals("", IssueDutyLogic.sharedText(null, true));
        assertEquals("", IssueDutyLogic.sharedText(" ", false));
        String why = "Ini sebenarnya tanggung jawab Rafi, tapi Rafi sudah pulang.";
        assertTrue(IssueDutyLogic.sharedText(why, true).startsWith(why + " Kamu yang pulang"));
        assertEquals(why + " Hari ini bagianmu.", IssueDutyLogic.sharedText(why, false));
    }

    @Test
    public void theOrderMadeHereIsWrittenOut() {
        assertEquals("RF-1 · 2 galon", IssueDutyLogic.orderMade("RF-1", 2));
        assertEquals("2 galon sudah dicatat", IssueDutyLogic.orderMade(null, 2));
        assertNull(IssueDutyLogic.laterError(IssueDutyLogic.orderNote(0), 10));
    }

    @Test
    public void masukAsksOnlyWhenTheServerKnowsIt() {
        assertEquals(3, IssueDutyLogic.arrivalCount("masuk", true, 3));
        assertEquals(0, IssueDutyLogic.arrivalCount("masuk", false, 3));   // kewajibannya dimatikan di web
        assertEquals(0, IssueDutyLogic.arrivalCount("", true, 3));         // server lama mengirim daftar Pulang
        assertEquals(0, IssueDutyLogic.arrivalCount(null, true, 3));
    }

    @Test
    public void nobodyIsLockedOutWhenTheServerCannotSave() {
        for (int code : new int[]{0, 401, 408, 429, 500, 503}) {
            assertTrue(IssueDutyLogic.mayWorkFirst(code, IssueDutyLogic.DONE));
            assertTrue(IssueDutyLogic.mayWorkFirst(code, IssueDutyLogic.TODAY));
        }
        assertFalse(IssueDutyLogic.mayWorkFirst(422, IssueDutyLogic.DONE));   // isiannya yang salah: perbaiki, bukan dilewati
        assertTrue(IssueDutyLogic.mayWorkFirst(422, IssueDutyLogic.TODAY));   // tanpa isian wajib, jadi bukan salah staf
        assertFalse(IssueDutyLogic.mayWorkFirst(404, IssueDutyLogic.TODAY));
    }

    @Test
    public void yesterdaysUnfinishedRunDoesNotHideTheQuestion() {
        assertFalse(IssueDutyLogic.hasNewRun(Collections.<Long>emptySet(), Collections.<Long>emptySet()));
        assertFalse(IssueDutyLogic.hasNewRun(Arrays.asList(7L), Arrays.asList(7L, 8L)));
        assertTrue(IssueDutyLogic.hasNewRun(Arrays.asList(7L, 9L), Arrays.asList(7L)));
        assertTrue(IssueDutyLogic.hasNewRun(Arrays.asList(9L), Collections.<Long>emptySet()));
        // Dihentikan lalu dimulai lagi: bukan sisa kemarin lagi.
        assertEquals("8", IssueDutyLogic.stillRunning("7,8", Arrays.asList(8L, 78L)));
        assertEquals("", IssueDutyLogic.stillRunning("7,8", null));
    }

    @Test
    public void textsStayReadable() {
        assertEquals("Masalah 1 dari 3", IssueDutyLogic.progress(0, 3));
        assertEquals("Masalah 3 dari 3", IssueDutyLogic.progress(3, 3));
        assertEquals(25000, IssueDutyLogic.digits("Rp 25.000"));
        assertEquals(0, IssueDutyLogic.digits("-"));
        assertEquals("Halo Rafi, mau tanya soal masalah Bu Sari (R-1).\n\n• Galon bocor\n\nCeritanya bagaimana, dan apa sudah beres?",
                IssueDutyLogic.askStaff("Rafi", "Bu Sari", "R-1", "• Galon bocor"));
    }
}
