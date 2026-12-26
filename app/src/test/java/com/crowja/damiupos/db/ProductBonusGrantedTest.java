package com.crowja.damiupos.db;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.checkout.CheckoutStrukText;
import com.crowja.damiupos.model.TransactionItem;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

/** Baris gratis "Beli N Gratis 1": dihitung sebagai jatah yang sudah diberikan, bukan galon berongkir. */
public class ProductBonusGrantedTest {

    private static final List<TransactionItem> ITEMS = Arrays.asList(
            new TransactionItem(1, "Aqua", 10, 6000),
            new TransactionItem(1, "Aqua (Bonus)", 1, 0),
            new TransactionItem(2, "Isi Ulang (Gratis)", 2, 0));

    @Test
    public void hanyaBarisGratisProdukItuYangDihitung() {
        assertEquals(1, ProductBonusDao.grantedIn(ITEMS, "Aqua"));
        assertEquals(2, ProductBonusDao.grantedIn(ITEMS, "Isi Ulang"));
        assertEquals(0, ProductBonusDao.grantedIn(ITEMS, "Le Minerale"));
    }

    @Test
    public void barisBerbayarAtauHadiahBukanBonus() {
        assertFalse(new TransactionItem(1, "Aqua (Bonus)", 1, 6000).isFreeSuffix());
        assertFalse(new TransactionItem(1, "Aqua", 1, 0).isFreeSuffix());
        TransactionItem gift = new TransactionItem(1, "Aqua (Gratis)", 1, 0);
        assertTrue(gift.isFreeSuffix());
        gift.gift = true;
        assertFalse(gift.isFreeSuffix());
    }

    @Test
    public void strukTidakMenagihOngkirUntukBonus() {
        String s = CheckoutStrukText.rincianItems(ITEMS.subList(0, 2), null, 0, 0, 1000, "per_galon", 70000,
                false, 0, true, CheckoutStrukText.rupiah());
        assertTrue(s, s.contains("Ongkir Per Galon Rp1.000 x 10 = Rp10.000"));
    }
}
