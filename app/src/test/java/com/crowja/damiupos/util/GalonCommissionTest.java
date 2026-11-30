package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.crowja.damiupos.model.Transaction;

import org.junit.Test;

public class GalonCommissionTest {
    private static Transaction kembali(Double komisi) {
        Transaction t = new Transaction();
        t.setType(Transaction.TYPE_KEMBALI);
        t.setGalonCommission(komisi);
        return t;
    }

    @Test
    public void labelShowsRatePerGalon() {
        assertEquals("💰 Komisi Rp 2.000/galon", GalonCommission.label(kembali(2000d)));
    }

    @Test
    public void noLabelForZeroNullOrSale() {
        assertNull(GalonCommission.label(kembali(0d)));
        assertNull(GalonCommission.label(kembali(null)));
        Transaction jual = kembali(2000d);
        jual.setType(Transaction.TYPE_JUAL);
        assertNull(GalonCommission.label(jual));
    }
}
