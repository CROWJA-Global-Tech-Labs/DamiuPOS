package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class ChatCoordinatesTest {

    @Test
    public void pesanLokasiWhatsApp() {
        String t = "[lokasi] -7.51649284362793,110.78167724609375";
        List<ChatCoordinates.Match> r = ChatCoordinates.find(t);
        assertEquals(1, r.size());
        assertEquals(-7.51649284362793, r.get(0).lat, 0);
        assertEquals(110.78167724609375, r.get(0).lng, 0);
        assertEquals("-7.51649284362793,110.78167724609375", t.substring(r.get(0).start, r.get(0).end));
    }

    @Test
    public void diTengahKalimatDanLebihDariSatu() {
        assertEquals(2, ChatCoordinates.find("ke -7.516492, 110.781677. atau -7.52001,110.79002 ya").size());
    }

    @Test
    public void bukanKoordinat() {
        for (String t : new String[]{null, "", "[lokasi] Warung Bu Sri", "harga 6.000,7.000",
                "08.00,17.00", "-97.51649,110.78167", "-7.51649,190.78167",
                "https://www.google.com/maps?q=-7.51649,110.78167"}) {
            assertTrue(String.valueOf(t), ChatCoordinates.find(t).isEmpty());
        }
    }
}
