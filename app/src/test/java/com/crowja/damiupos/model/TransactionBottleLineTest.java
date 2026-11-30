package com.crowja.damiupos.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 🍶 Botol galon yang dibeli = baris items {"kind":"BOTOL","name":"Botol Galon"} — kontrak yang sama dengan
 * App\Support\BottleLine di server: dikenali dari kind ATAU nama, baris hadiah tak pernah botol,
 * dan baris lama (BELI + harga_botol, items kosong) tetap terbaca.
 */
public class TransactionBottleLineTest {

    private static final double EPS = 0.0001;

    private static Transaction jual(List<TransactionItem> items, int jumlah, String own, double hargaBotol) {
        Transaction t = new Transaction();
        t.setType(Transaction.TYPE_JUAL);
        t.setItems(items);
        t.setJumlahGalon(jumlah);
        t.setGalonOwnership(own);
        t.setHargaBotolGalon(hargaBotol);
        return t;
    }

    @Test public void bottleDetectedByKindOrName() {
        assertTrue(TransactionItem.bottle(1, 45000).isBottle());
        assertTrue(new TransactionItem(0, "Botol Galon", 1, 45000).isBottle());
        assertTrue(new TransactionItem(0, " botol  galon KOSONG ", 1, 45000).isBottle());
        assertTrue(new TransactionItem(0, "Beli Botol Galon", 1, 45000).isBottle());
        assertFalse(new TransactionItem(3, "Galon", 1, 6000).isBottle());
        assertFalse(new TransactionItem(3, "Galon Isi Ulang", 1, 6000).isBottle());
        TransactionItem gift = new TransactionItem(0, "Botol Galon", 1, 0);
        gift.gift = true;
        assertFalse(gift.isBottle());   // hadiah tak pernah botol
    }

    @Test public void waterAndBottleAggregates() {
        List<TransactionItem> items = Arrays.asList(new TransactionItem(1, "Galon", 2, 6000),
                new TransactionItem(2, "RO", 1, 8000), TransactionItem.bottle(1, 45000));
        assertEquals(3, TransactionItem.waterQty(items));
        assertEquals(1, TransactionItem.bottleQty(items));
        assertEquals(45000, TransactionItem.bottleValue(items), EPS);
        assertEquals(45000, TransactionItem.bottleUnitPrice(items), EPS);
        assertFalse(TransactionItem.onlyBottles(items));
        assertTrue(TransactionItem.onlyBottles(Arrays.asList(TransactionItem.bottle(2, 45000))));
        assertFalse(TransactionItem.onlyBottles(new ArrayList<>()));
    }

    @Test public void ownershipMirrorsServerDerive() {
        String P = Transaction.OWNERSHIP_PINJAM, B = Transaction.OWNERSHIP_BELI, S = Transaction.OWNERSHIP_BAWA_SENDIRI;
        assertEquals(B, TransactionItem.deriveOwnership(P, 0, 2));    // botol saja
        assertEquals(B, TransactionItem.deriveOwnership(S, 0, 2));
        assertEquals(B, TransactionItem.deriveOwnership(P, 2, 2));    // botol ≥ air
        assertEquals(S, TransactionItem.deriveOwnership(S, 2, 2));    // botol sendiri tetap bila ada air
        assertEquals(P, TransactionItem.deriveOwnership(B, 3, 1));    // sebagian botol → sisanya dipinjam
        assertEquals(P, TransactionItem.deriveOwnership(P, 3, 1));
        assertEquals(P, TransactionItem.deriveOwnership(B, 3, 0));    // "Di Beli" tanpa botol
        assertEquals(S, TransactionItem.deriveOwnership(S, 3, 0));
    }

    @Test public void newRowBottleQtyAndNoLegacyValue() {
        Transaction t = jual(Arrays.asList(new TransactionItem(1, "Galon", 2, 6000), TransactionItem.bottle(1, 45000)),
                2, Transaction.OWNERSHIP_PINJAM, 45000);
        t.setBotolQty(1);
        assertTrue(t.hasBottleLine());
        assertEquals(1, t.bottleQty());
        assertEquals(0, t.legacyBottleValue(), EPS);
        assertEquals(45000, t.boughtBottleValue(), EPS);
        assertEquals(2, t.waterGalon());

        Transaction only = jual(Arrays.asList(TransactionItem.bottle(2, 45000)), 2, Transaction.OWNERSHIP_BELI, 45000);
        assertEquals(0, only.waterGalon());
        assertEquals(2, only.bottleQty());
    }

    @Test public void legacyRowsStillRead() {
        // BELI + harga_botol: semua galon dibeli, uangnya dilipat ke total di luar items.
        Transaction beli = jual(Arrays.asList(new TransactionItem(1, "Galon", 2, 6000)), 2, Transaction.OWNERSHIP_BELI, 35000);
        assertNull(beli.getBotolQty());
        assertFalse(beli.hasBottleLine());
        assertEquals(2, beli.bottleQty());
        assertEquals(70000, beli.legacyBottleValue(), EPS);
        assertEquals(70000, beli.boughtBottleValue(), EPS);
        assertEquals(2, beli.waterGalon());

        // "[JUAL BOTOL KOSONG]": items kosong, bukan air.
        Transaction kosong = jual(new ArrayList<>(), 3, Transaction.OWNERSHIP_BELI, 35000);
        kosong.setCatatan("[JUAL BOTOL KOSONG] titip");
        assertEquals(3, kosong.bottleQty());
        assertEquals(0, kosong.waterGalon());

        // Pinjam biasa: tak ada botol dibeli.
        Transaction pinjam = jual(Arrays.asList(new TransactionItem(1, "Galon", 2, 6000)), 2, Transaction.OWNERSHIP_PINJAM, 0);
        assertEquals(0, pinjam.bottleQty());
        assertEquals(0, pinjam.legacyBottleValue(), EPS);
    }
}
