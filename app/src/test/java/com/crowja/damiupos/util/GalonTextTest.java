package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class GalonTextTest {

    @Test
    public void setengahGalonTidakHilangDanRibuanBertitik() {
        assertEquals("1.141,5", GalonText.num(1141.5));
        assertEquals("1.500", GalonText.num(1500));
        assertEquals("3,33", GalonText.num(3.33));
        assertEquals("0", GalonText.num(0));
    }

    @Test
    public void telatDitulisTanpaTandaMinus() {
        assertEquals("⏰ 516 galon diantar telat (tetap terhitung terjual, tanpa poin)", GalonText.late(516, true));
        assertEquals("⏰ 4,5 galon diantar telat (tetap terhitung terjual, poin tetap)", GalonText.late(4.5, false));
        assertEquals("⏰ 1.158 galon diantar telat (tetap terhitung terjual)", GalonText.late(1158, null));
    }

    @Test
    public void tanpaPesananTelatTakAdaKeterangan() {
        assertEquals("", GalonText.late(0, true));
    }
}
