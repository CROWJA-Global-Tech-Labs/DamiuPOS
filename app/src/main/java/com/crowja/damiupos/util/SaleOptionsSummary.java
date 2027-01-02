package com.crowja.damiupos.util;

import com.crowja.damiupos.model.Transaction;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Ringkasan bagian "Opsi lain" di form Transaksi Baru tampilan ringkas: semua isian terlipat yang bukan bawaan
 * dan akan ikut tersimpan disebut di sini, supaya tidak ada nilai tersembunyi.
 * Isian yang tidak berlaku untuk jenis transaksinya (jadi tidak ikut disimpan) tidak disebut.
 */
public final class SaleOptionsSummary {

    private static final int NOTE_MAX = 40;

    private SaleOptionsSummary() {}

    /** Isian form saat ini; teks null / kosong = bawaan. */
    public static final class Facts {
        /** false = Galon Kembali. */
        public boolean jual = true;
        /** Dibagi ke beberapa lokasi: ongkir, diskon, perangkat diatur per lokasi, bukan di sini. */
        public boolean multiLoc;
        /** Promosi gratis selalu tanpa ongkir dan tanpa diskon. */
        public boolean freePromo;
        /** Tanggal yang dipilih sendiri oleh staf; null = waktu simpan. */
        public String pickedDate;
        /** Perangkat tujuan; null = perangkat ini. */
        public String device;
        public String reseller;
        public String ownership = Transaction.OWNERSHIP_PINJAM;
        /** Galon air di keranjang. */
        public int water;
        /** Pelanggan umum: galonnya tidak pernah dicatat pinjam. */
        public boolean umum;
        public int bottles;
        public double bottlePrice;
        public String ongkirType = Transaction.ONGKIR_NONE;
        /** Nominal di kolom ongkir (tarif per galon, atau borongan). */
        public double ongkir;
        /** Ongkir total yang masuk tagihan; 0 padahal wajib = peringatan. */
        public double ongkirTotal;
        public boolean ongkirRequired;
        /** Diskon yang benar-benar dipotong (sudah dipagari ke total). */
        public double diskon;
        public String galonType;
        public double komisiPerGalon;
        public boolean priority;
        public String priorityReason;
        public String note;
    }

    public static final class Item {
        public final String text;
        /** Perlu diperbaiki sebelum simpan. */
        public final boolean warn;
        /** Sudah ditulis sendiri di rincian konfirmasi (ongkir, botol). */
        final boolean inDetail;

        Item(String text, boolean warn) {
            this(text, warn, false);
        }

        Item(String text, boolean warn, boolean inDetail) {
            this.text = text;
            this.warn = warn;
            this.inDetail = inDetail;
        }
    }

    public static List<Item> items(Facts f) {
        List<Item> out = new ArrayList<>();
        boolean single = f.jual && !f.multiLoc;
        if (single && !f.freePromo) {
            if (f.ongkirRequired && f.ongkirTotal <= 0) {
                out.add(new Item("Ongkir wajib, belum diisi", true, true));
            } else if (Transaction.ONGKIR_PER_GALON.equals(f.ongkirType)) {
                out.add(new Item("Ongkir " + rp(f.ongkir) + "/galon", false, true));
            } else if (Transaction.ONGKIR_BORONGAN.equals(f.ongkirType)) {
                out.add(new Item("Ongkir borongan " + rp(f.ongkir), false, true));
            }
            if (f.diskon > 0) out.add(new Item("Diskon " + rp(f.diskon), false));
        }
        if (f.jual) {
            if (single && f.bottles > 0) {
                out.add(new Item("Beli " + f.bottles + " botol × " + rp(f.bottlePrice), f.bottlePrice <= 0, true));
            } else if (single && f.water > 0 && Transaction.OWNERSHIP_BELI.equals(f.ownership)) {
                // Sama dengan TransactionItem.deriveOwnership: "Di Beli" tanpa botol tidak disimpan sebagai beli.
                out.add(new Item("Botol dibeli 0, tercatat " + (f.umum ? "botol sendiri" : "pinjam"), true, true));
            } else if (Transaction.OWNERSHIP_BELI.equals(f.ownership)) {
                out.add(new Item("Botol dibeli", false, true));
            }
            if (Transaction.OWNERSHIP_BAWA_SENDIRI.equals(f.ownership)) out.add(new Item("Botol sendiri", false, true));
            if (has(f.reseller)) out.add(new Item("Reseller " + f.reseller.trim(), false));
            if (has(f.galonType)) out.add(new Item("Jenis galon " + f.galonType.trim(), false));
            if (f.priority) {
                out.add(new Item(has(f.priorityReason) ? "Prioritas: " + cut(f.priorityReason) : "Prioritas", false));
            }
        } else if (f.komisiPerGalon > 0) {
            out.add(new Item("Komisi " + rp(f.komisiPerGalon) + "/galon", false));
        }
        if (!f.multiLoc && has(f.device)) out.add(new Item("Dikerjakan oleh " + f.device.trim(), false));
        if (has(f.pickedDate)) out.add(new Item("Tanggal " + f.pickedDate.trim(), false));
        if (has(f.note)) out.add(new Item("Catatan: " + cut(f.note), false));
        return out;
    }

    public static boolean anyWarn(List<Item> items) {
        for (Item i : items) if (i.warn) return true;
        return false;
    }

    /** Satu baris untuk judul bagian; tanpa isian = contoh isinya, supaya orang tahu apa yang ada di dalam. */
    public static String line(List<Item> items, Facts f) {
        if (items.isEmpty()) {
            return !f.jual ? "Catatan, tanggal" : f.multiLoc ? "Botol, catatan, tanggal"
                    : "Ongkir, diskon, botol, catatan, tanggal";
        }
        StringBuilder sb = new StringBuilder();
        for (Item i : items) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(i.text);
        }
        return sb.toString();
    }

    /** Isian yang belum disebut di rincian konfirmasi, satu per baris; kosong = tidak ada. */
    public static String confirmLine(List<Item> items) {
        StringBuilder sb = new StringBuilder();
        for (Item i : items) {
            if (i.inDetail) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(i.text);
        }
        return sb.toString();
    }

    private static boolean has(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private static String cut(String s) {
        String one = s.trim().replaceAll("\\s+", " ");
        return one.length() <= NOTE_MAX ? one : one.substring(0, NOTE_MAX - 1).trim() + "…";
    }

    private static String rp(double v) {
        return "Rp " + NumberFormat.getIntegerInstance(new Locale("id", "ID")).format(Math.round(v));
    }
}
