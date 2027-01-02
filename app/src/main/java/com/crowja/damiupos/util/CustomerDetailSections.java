package com.crowja.damiupos.util;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Detail Pelanggan tampilan baru: isi baris ringkasan tiap kelompok. Kelompok yang tertutup tetap menunjukkan
 * hal pentingnya (mis. nilai hutang) lewat baris ini, yang mendesak selalu paling depan.
 */
public final class CustomerDetailSections {

    private CustomerDetailSections() {}

    public static final int RINGKASAN = 0;
    public static final int UANG = 1;
    public static final int LOKASI = 2;
    public static final int RIWAYAT = 3;
    public static final int COUNT = 4;

    private static final long DAY = 86400000L;

    public enum Tone { NORMAL, WARN, DANGER }

    public static final class Part {
        public final String text;
        public final Tone tone;

        Part(String text, Tone tone) {
            this.text = text;
            this.tone = tone;
        }
    }

    public static final class Facts {
        public double debt;
        public double cashback;
        public int giftsWaiting;
        public boolean specialPrice;
        public boolean reseller;
        /** Pelanggan "Umum": tak punya rumah, jadi jangan diminta melengkapi lokasi dan foto. */
        public boolean walkIn;
        /** 0 = tidak diketahui. */
        public long lastOrderMs;
        public int transactions;
        public String address;
        public int locations;
        public boolean ongkir;
        public boolean photo;
        /** null = peran ini tak melihatnya, atau belum ada order selesai. */
        public String deliveryAvg;
    }

    /** Hanya Ringkasan yang terbuka saat layar pertama kali dibuka. */
    public static boolean openAtFirst(int section) {
        return section == RINGKASAN;
    }

    public static List<Part> summary(int section, Facts f, long now, TimeZone tz) {
        List<Part> out = new ArrayList<>();
        switch (section) {
            case RINGKASAN:
                if (f.reseller) out.add(normal("Reseller"));
                if (f.lastOrderMs > 0) out.add(normal("Order terakhir " + daysAgo(f.lastOrderMs, now, tz)));
                else if (f.transactions <= 0) out.add(normal("Belum pernah order"));
                break;
            case UANG:
                out.add(f.debt > 0 ? new Part("Hutang " + rupiah(f.debt), Tone.DANGER) : normal("Tidak ada hutang"));
                if (f.giftsWaiting > 0) out.add(new Part(f.giftsWaiting + " gift belum diberikan", Tone.WARN));
                if (f.cashback > 0) out.add(normal("Cashback " + rupiah(f.cashback)));
                if (f.specialPrice) out.add(normal("Harga khusus"));
                break;
            case LOKASI:
                if (f.locations <= 0 && !f.walkIn) out.add(new Part("Lokasi belum ditandai", Tone.WARN));
                if (!f.photo && !f.walkIn) out.add(new Part("Foto belum ada", Tone.WARN));
                if (f.locations > 1) out.add(normal(f.locations + " lokasi"));
                if (f.ongkir) out.add(normal("Ada ongkir"));
                if (!blank(f.address)) out.add(normal(f.address.trim()));
                break;
            case RIWAYAT:
                out.add(normal(f.transactions > 0 ? f.transactions + " transaksi" : "Belum ada transaksi"));
                if (f.deliveryAvg != null) out.add(normal("Rata-rata antar " + f.deliveryAvg));
                break;
            default:
                break;
        }
        return out;
    }

    /** "hari ini" / "kemarin" / "5 hari lalu", dihitung per tanggal setempat, bukan per 24 jam. */
    static String daysAgo(long ms, long now, TimeZone tz) {
        long d = Math.floorDiv(now + tz.getOffset(now), DAY) - Math.floorDiv(ms + tz.getOffset(ms), DAY);
        if (d <= 0) return "hari ini";
        return d == 1 ? "kemarin" : d + " hari lalu";
    }

    /** Tanda bermasalah di bagian atas; masalah dan catatannya ikut supaya tak perlu dibuka dulu. */
    public static String issueText(List<String> labels, String note) {
        StringBuilder sb = new StringBuilder("Data bermasalah");
        for (int i = 0; i < labels.size(); i++) sb.append(i == 0 ? ": " : ", ").append(labels.get(i));
        if (!blank(note)) sb.append("\nCatatan: ").append(note.trim());
        return sb.append("\nKetuk untuk ubah atau tandai sudah diperbaiki").toString();
    }

    public static String priorityText(String reason) {
        return blank(reason) ? "Pelanggan prioritas" : "Pelanggan prioritas: " + reason.trim();
    }

    public static String rupiah(double v) {
        return "Rp " + NumberFormat.getNumberInstance(new Locale("in", "ID")).format(Math.round(v));
    }

    /** Warna teks di atas kapsul produk: putih bila kontrasnya cukup (4,5:1), selain itu hitam. */
    public static int textOn(int bg) {
        double lum = 0.2126 * linear(bg >> 16) + 0.7152 * linear(bg >> 8) + 0.0722 * linear(bg);
        return 1.05 / (lum + 0.05) >= 4.5 ? 0xFFFFFFFF : 0xFF000000;
    }

    private static double linear(int channel) {
        double c = (channel & 0xFF) / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static Part normal(String s) {
        return new Part(s, Tone.NORMAL);
    }

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
