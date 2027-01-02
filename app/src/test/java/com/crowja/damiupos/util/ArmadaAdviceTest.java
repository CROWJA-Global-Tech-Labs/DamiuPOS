package com.crowja.damiupos.util;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

/** Baris di layar pilih armada: tanpa saran persis seperti sebelumnya, dengan saran hanya tulisannya yang bertambah. */
public class ArmadaAdviceTest {

    private static final List<String> NONE = Collections.emptyList();

    @Test
    public void tanpaSaranSepertiSebelumnya() {
        assertEquals("Viar · 20 galon", ArmadaAdvice.label("Viar", 20, false, false, NONE, null));
        assertEquals("✓ Viar · 20 galon · 🤝 bisa kirim bersama\nDipakai: HP A, HP B",
                ArmadaAdvice.label("Viar", 20, true, true, Arrays.asList("HP A", "HP B"), null));
    }

    @Test
    public void yangDisarankanMemuatAlasanTanpaDipakai() {
        assertEquals("Viar · 20 galon\n👍 Disarankan. Cukup untuk muatan pagi ini kalau tidak hujan.",
                ArmadaAdvice.label("Viar", 20, false, false, Collections.singletonList("HP A"),
                        "Cukup untuk muatan pagi ini kalau tidak hujan."));
        assertEquals("✓ Viar · 20 galon · 🤝 bisa kirim bersama\n👍 Disarankan",
                ArmadaAdvice.label("Viar", 20, true, true, NONE, ""));
    }

    @Test
    public void alasanKosongHanyaDisarankan() {
        assertEquals("👍 Disarankan", ArmadaAdvice.line(null));
        assertEquals("👍 Disarankan", ArmadaAdvice.line("  "));
        assertEquals("👍 Disarankan. Muat.", ArmadaAdvice.line(" Muat. "));
    }

    @Test
    public void hanyaYangAdaDiDaftar() {
        long[] list = {3, 7};
        assertEquals(7, ArmadaAdvice.shownId(7, list));
        assertEquals(0, ArmadaAdvice.shownId(9, list));
        assertEquals(0, ArmadaAdvice.shownId(0, list));
        assertEquals(0, ArmadaAdvice.shownId(0, new long[]{0}));
        assertEquals(0, ArmadaAdvice.shownId(7, new long[0]));
    }
}
