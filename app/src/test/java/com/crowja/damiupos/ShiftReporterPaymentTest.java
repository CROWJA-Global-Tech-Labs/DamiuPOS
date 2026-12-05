package com.crowja.damiupos;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.model.Transaction;

import java.text.NumberFormat;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.junit.Test;

/**
 * Laporan shift "Pembayaran (JUAL)": bagian yang dibayar saldo cashback/komisi bukan uang tunai kurir
 * (kasus Pak Agus, 5 Des 2026: total 10.000, cashback 6.000 → tunai yang diterima 4.000).
 */
public class ShiftReporterPaymentTest {

    private static Transaction sale(long id, double total, String pm) {
        Transaction t = new Transaction();
        t.setId(id);
        t.setType(Transaction.TYPE_JUAL);
        t.setDeliveryStatus(Transaction.DELIVERY_DONE);
        t.setTotalHarga(total);
        t.setPaymentMethod(pm);
        return t;
    }

    private static String report(Map<Long, Double> prepaid, Transaction... trx) {
        StringBuilder sb = new StringBuilder();
        ShiftReporter.appendPaymentMethods(sb, Arrays.asList(trx), NumberFormat.getInstance(new Locale("id", "ID")),
                t -> prepaid.getOrDefault(t.getId(), 0.0));
        return sb.toString();
    }

    @Test
    public void tunaiHanyaSisaSetelahCashback() {
        Map<Long, Double> prepaid = new HashMap<>();
        prepaid.put(1L, 6000.0);
        String r = report(prepaid, sale(1, 10000, Transaction.PAY_TUNAI));
        assertTrue(r, r.contains("Tunai: Rp 4.000\n"));
        assertTrue(r, r.contains("Dibayar saldo cashback/komisi: Rp 6.000\n"));
    }

    @Test
    public void hutangHanyaSisaSetelahCashback() {
        Map<Long, Double> prepaid = new HashMap<>();
        prepaid.put(2L, 6000.0);
        String r = report(prepaid, sale(2, 10000, Transaction.PAY_HUTANG));
        assertTrue(r, r.contains("Hutang (belum diterima): Rp 4.000\n"));
        assertTrue(r, r.contains("Tunai: Rp 0\n"));
    }

    @Test
    public void tanpaSaldoTakAdaBarisSaldo() {
        String r = report(new HashMap<>(), sale(3, 10000, Transaction.PAY_TUNAI));
        assertTrue(r, r.contains("Tunai: Rp 10.000\n"));
        assertFalse(r, r.contains("Dibayar saldo"));
    }
}
