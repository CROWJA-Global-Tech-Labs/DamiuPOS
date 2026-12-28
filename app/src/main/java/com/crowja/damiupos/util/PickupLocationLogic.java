package com.crowja.damiupos.util;

import com.crowja.damiupos.model.Customer;

import java.util.ArrayList;
import java.util.List;

/**
 * 📥 Lokasi penjemputan transaksi Galon Kembali (KEMBALI) — logika MURNI (tanpa Android; diuji JUnit).
 *
 * <p>Titiknya disimpan di kolom yang sama dengan tujuan JUAL (delivery_dest_name/lat/lng). KEMBALI yang
 * dijemput kurir (ditugaskan ke perangkat lain / Pesanan Terbuka) wajib punya titik; yang dicatat di
 * tempat ("Perangkat ini") menyimpannya bila ada, tapi tak pernah ditahan.
 */
public final class PickupLocationLogic {

    private PickupLocationLogic() {}

    public static final String CARD_LABEL = "Lokasi Penjemputan";

    /** Digit minimum (tanpa 0/62) agar nomor dianggap sungguhan. Sama dengan CustomerPhoneGuard server. */
    private static final int MIN_PHONE_DIGITS = 8;

    /** Lokasi bisa dituju kurir? (0,0) = koordinat belum ditandai. */
    public static boolean usable(Customer.Location l) {
        return l != null && !Double.isNaN(l.lat) && !Double.isNaN(l.lng) && (l.lat != 0 || l.lng != 0);
    }

    /** Lokasi utama (indeks 0) bila berkoordinat, kalau tidak lokasi pertama yang berkoordinat; -1 = tak ada. */
    public static int defaultIndex(List<Customer.Location> locations) {
        if (locations == null) return -1;
        for (int i = 0; i < locations.size(); i++) {
            if (usable(locations.get(i))) return i;
        }
        return -1;
    }

    public static Customer.Location defaultLocation(List<Customer.Location> locations) {
        int i = defaultIndex(locations);
        return i >= 0 ? locations.get(i) : null;
    }

    /** Pilihan lokasi jemput: lokasi salinan pelanggan ini sendiri, atau (bila tak satu pun berkoordinat) lokasi
     *  salinan lain orang yang sama ({@code copies}, urut prioritas). Cermin PickupLocation::resolve di server. */
    public static List<Customer.Location> choices(List<Customer.Location> own, List<List<Customer.Location>> copies) {
        if (defaultIndex(own) < 0 && copies != null) {
            for (List<Customer.Location> list : copies) {
                if (defaultIndex(list) >= 0) return new ArrayList<>(list);
            }
        }
        return own != null ? new ArrayList<>(own) : new ArrayList<>();
    }

    /** Dua salinan yang sudah satu grup dedup boleh saling meminjam lokasi? Nomor pengganti ("081", "0") dipakai
     *  banyak pelanggan berbeda → namanya juga harus sama. Cermin PickupLocation::samePerson di server. */
    public static boolean mayBorrow(String phone, String name, String otherName) {
        String d = phone == null ? "" : phone.replaceAll("\\D+", "");
        if (d.isEmpty()) return true;   // tanpa nomor: grupnya memang sudah berdasarkan nama
        if (d.startsWith("00")) d = d.substring(2);
        if (d.startsWith("62")) d = d.substring(2);
        if (d.startsWith("0")) d = d.substring(1);
        return d.length() >= MIN_PHONE_DIGITS || LocationNames.same(name, otherName);
    }

    /** Posisi {@code before} di daftar yang baru dimuat ulang (id, lalu nama); -1 = hilang / tak berkoordinat lagi. */
    public static int indexOfSame(List<Customer.Location> locations, Customer.Location before) {
        if (locations == null || before == null) return -1;
        String id = before.id != null ? before.id.trim() : "";
        if (!id.isEmpty()) {
            for (int i = 0; i < locations.size(); i++) {
                Customer.Location l = locations.get(i);
                if (l != null && l.id != null && id.equals(l.id.trim())) return usable(l) ? i : -1;
            }
        }
        for (int i = 0; i < locations.size(); i++) {
            Customer.Location l = locations.get(i);
            if (l != null && LocationNames.same(l.name, before.name)) return usable(l) ? i : -1;
        }
        return -1;
    }

    /** Masuk antrean kurir? Perangkat tujuan terisi = perangkat lain atau Pesanan Terbuka. */
    public static boolean isCourierPickup(String assignedDeviceUuid) {
        return assignedDeviceUuid != null && !assignedDeviceUuid.trim().isEmpty();
    }

    /** Awalan nama lokasi pada antrean, navigasi & detail transaksi. */
    public static String destPrefix(boolean kembali) {
        return kembali ? "Jemput di: " : "Kirim ke: ";
    }
}
