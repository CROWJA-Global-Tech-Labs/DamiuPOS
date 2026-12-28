package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.model.Customer;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class PickupLocationLogicTest {

    private static Customer.Location loc(String id, String name, double lat, double lng) {
        Customer.Location l = new Customer.Location(name, lat, lng, false);
        l.id = id;
        return l;
    }

    private static final Customer.Location RUMAH = loc("a", "Kediaman", -7.51, 110.75);
    private static final Customer.Location KEDAI = loc("b", "Kedai", -7.55, 110.80);
    private static final Customer.Location KOSONG = loc("c", "Kantor", 0, 0);

    @Test
    public void zeroOrMissingCoordinatesAreNotUsable() {
        assertTrue(PickupLocationLogic.usable(RUMAH));
        assertTrue(PickupLocationLogic.usable(loc(null, "Khatulistiwa", 0, 109.3)));
        assertFalse(PickupLocationLogic.usable(KOSONG));
        assertFalse(PickupLocationLogic.usable(loc(null, "Rusak", Double.NaN, 110)));
        assertFalse(PickupLocationLogic.usable(null));
    }

    @Test
    public void defaultIsPrimaryElseFirstWithCoordinates() {
        assertEquals(0, PickupLocationLogic.defaultIndex(Arrays.asList(RUMAH, KEDAI)));
        assertEquals(1, PickupLocationLogic.defaultIndex(Arrays.asList(KOSONG, KEDAI)));
        assertEquals("Kedai", PickupLocationLogic.defaultLocation(Arrays.asList(KOSONG, KEDAI)).name);
    }

    @Test
    public void customerWithoutUsableLocationHasNoDefault() {
        assertEquals(-1, PickupLocationLogic.defaultIndex(null));
        assertEquals(-1, PickupLocationLogic.defaultIndex(Collections.<Customer.Location>emptyList()));
        assertEquals(-1, PickupLocationLogic.defaultIndex(Collections.singletonList(KOSONG)));
        assertNull(PickupLocationLogic.defaultLocation(Collections.singletonList(KOSONG)));
    }

    @Test
    public void ownLocationsWinOverOtherCopies() {
        List<Customer.Location> own = Arrays.asList(KOSONG, KEDAI);
        assertEquals(own, PickupLocationLogic.choices(own,
                Collections.singletonList(Collections.singletonList(RUMAH))));
        assertEquals(own, PickupLocationLogic.choices(own, null));
    }

    @Test
    public void copyWithoutLocationBorrowsFromFirstUsableCopy() {
        List<List<Customer.Location>> copies = Arrays.asList(
                Collections.singletonList(KOSONG), Arrays.asList(RUMAH, KEDAI), Collections.singletonList(KEDAI));
        assertEquals(Arrays.asList(RUMAH, KEDAI), PickupLocationLogic.choices(null, copies));
        assertEquals(Arrays.asList(RUMAH, KEDAI),
                PickupLocationLogic.choices(Collections.singletonList(KOSONG), copies));
    }

    @Test
    public void placeholderPhoneNeedsSameName() {
        for (String phone : new String[]{"081", "0", "-0-", "+62 81"}) {
            assertFalse(phone, PickupLocationLogic.mayBorrow(phone, "Pak Agus", "Bu Wati"));
            assertTrue(phone, PickupLocationLogic.mayBorrow(phone, "Pak Agus", " pak  agus "));
            assertFalse(phone, PickupLocationLogic.mayBorrow(phone, "", ""));
        }
        assertTrue(PickupLocationLogic.mayBorrow("0812-3456-7890", "Pak Agus", "Agus HP"));
        assertTrue(PickupLocationLogic.mayBorrow("+62 81234567", "Pak Agus", "Agus HP"));
        assertTrue(PickupLocationLogic.mayBorrow(null, "Pak Agus", "pak agus"));
    }

    @Test
    public void noCopyHasLocationStaysWithoutPickup() {
        assertTrue(PickupLocationLogic.choices(null, null).isEmpty());
        assertEquals(-1, PickupLocationLogic.defaultIndex(PickupLocationLogic.choices(null,
                Collections.singletonList(Collections.singletonList(KOSONG)))));
    }

    @Test
    public void tappedRowFollowsReloadedList() {
        // Pemilih masih menampilkan daftar lama saat sinkron menghapus lokasi pertama.
        List<Customer.Location> shown = Arrays.asList(RUMAH, loc("d", "Gudang", -7.6, 110.9), KEDAI);
        List<Customer.Location> now = Arrays.asList(KEDAI, RUMAH);
        assertEquals(0, PickupLocationLogic.indexOfSame(now, shown.get(2)));
        assertEquals(-1, PickupLocationLogic.indexOfSame(now, shown.get(1)));
    }

    @Test
    public void chosenLocationSurvivesReload() {
        // Diganti nama & digeser urutannya di Edit Pelanggan → id yang menentukan.
        List<Customer.Location> after = Arrays.asList(loc("b", "Warung", -7.56, 110.81), RUMAH);
        assertEquals(0, PickupLocationLogic.indexOfSame(after, KEDAI));
        // Lokasi lama tanpa id → dicocokkan lewat nama.
        assertEquals(1, PickupLocationLogic.indexOfSame(after, loc(null, " kediaman ", -7.51, 110.75)));
    }

    @Test
    public void removedOrClearedLocationIsNotKept() {
        assertEquals(-1, PickupLocationLogic.indexOfSame(Collections.singletonList(RUMAH), KEDAI));
        assertEquals(-1, PickupLocationLogic.indexOfSame(
                Arrays.asList(RUMAH, loc("b", "Kedai", 0, 0)), KEDAI));
        assertEquals(-1, PickupLocationLogic.indexOfSame(Collections.singletonList(RUMAH), null));
    }

    @Test
    public void onlyAssignedReturnIsCourierPickup() {
        assertTrue(PickupLocationLogic.isCourierPickup("11111111-2222-3333-4444-555555555555"));
        assertFalse(PickupLocationLogic.isCourierPickup(null));
        assertFalse(PickupLocationLogic.isCourierPickup("  "));
    }

    @Test
    public void wordingFollowsTransactionType() {
        assertEquals("Jemput di: ", PickupLocationLogic.destPrefix(true));
        assertEquals("Kirim ke: ", PickupLocationLogic.destPrefix(false));
    }
}
