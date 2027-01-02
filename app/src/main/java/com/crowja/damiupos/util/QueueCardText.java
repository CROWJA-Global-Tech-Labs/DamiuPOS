package com.crowja.damiupos.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Teks kartu Antrean Saya tampilan baru: satu label paling mendesak tampil di kartu, sisanya dibuka lewat "+N".
 * Komplain TIDAK ada di sini: ia punya tombol sendiri di kartu, jadi tak pernah kalah oleh label lain.
 */
public final class QueueCardText {

    private QueueCardText() {}

    public enum Tone { DANGER, WARN, INFO }

    public static final class Label {
        public final String text;
        public final Tone tone;

        Label(String text, Tone tone) {
            this.text = text;
            this.tone = tone;
        }
    }

    /** Keadaan satu order; teks null = tidak berlaku, teks kosong = berlaku tanpa keterangan. */
    public static final class Facts {
        public String notBefore;
        public boolean late;
        public String due;
        public boolean dueUrgent;
        public String issue;
        public String priority;
        public boolean destPhotoMissing;
        public boolean proofRequired;
        public int failedCount;
        public boolean noPhoto;
        public boolean noCoord;
        public boolean pastDay;
        public boolean futureDay;
        public boolean vipCustomer;
        public boolean resellerOrder;
        public boolean selfOrder;
        public boolean ongkir;
        public boolean edited;
    }

    /** Urut dari yang paling mendesak. */
    public static List<Label> labels(Facts f) {
        List<Label> out = new ArrayList<>();
        if (f.notBefore != null) out.add(new Label("Jangan diantar sebelum " + f.notBefore, Tone.DANGER));
        if (f.late) out.add(new Label("Terlambat", Tone.DANGER));
        if (f.due != null) out.add(new Label(f.due, f.dueUrgent ? Tone.DANGER : Tone.WARN));
        if (f.issue != null) out.add(new Label(with("Pelanggan bermasalah", f.issue), Tone.DANGER));
        if (f.priority != null) out.add(new Label(with("Prioritas", f.priority), Tone.WARN));
        if (f.destPhotoMissing) out.add(new Label("Wajib foto lokasi", Tone.WARN));
        if (f.proofRequired) out.add(new Label("Wajib foto bukti", Tone.WARN));
        if (f.failedCount > 0) out.add(new Label("Gagal kirim " + f.failedCount + "x", Tone.WARN));
        if (f.noCoord) out.add(new Label("Lokasi belum ditandai", Tone.WARN));
        if (f.noPhoto && !f.destPhotoMissing) out.add(new Label("Foto rumah belum ada", Tone.WARN));
        if (f.pastDay) out.add(new Label("Order hari sebelumnya", Tone.WARN));
        if (f.futureDay) out.add(new Label("Order untuk hari berikutnya", Tone.INFO));
        if (f.vipCustomer) out.add(new Label("Pelanggan prioritas", Tone.INFO));
        if (f.resellerOrder) out.add(new Label("Pesanan reseller", Tone.INFO));
        if (f.ongkir) out.add(new Label("Ada ongkir", Tone.INFO));
        if (f.edited) out.add(new Label("Pesanan sudah diubah", Tone.INFO));
        if (f.selfOrder) out.add(new Label("Pelanggan pesan sendiri", Tone.INFO));
        return out;
    }

    private static String with(String title, String detail) {
        String d = detail.trim();
        return d.isEmpty() ? title : title + ": " + d;
    }

    /** "Menunggu 1 jam 20 mnt"; negatif = pesanan terjadwal, "Dimulai 30 mnt lagi". */
    public static String waiting(long ms) {
        long min = Math.abs(ms) / 60000L;
        String d;
        if (min >= 1440) {
            d = min / 1440 + " hari" + (min % 1440 >= 60 ? " " + min % 1440 / 60 + " jam" : "");
        } else if (min >= 60) {
            d = min / 60 + " jam" + (min % 60 > 0 ? " " + min % 60 + " mnt" : "");
        } else {
            d = min + " mnt";
        }
        if (ms < 0) return "Dimulai " + d + " lagi";
        return min == 0 ? "Baru masuk" : "Menunggu " + d;
    }

    /** Tombol saringan; "" berarti tombol komplain tak perlu tampil. */
    public static String complaintButton(int count, boolean active) {
        if (active) return "Tampilkan semua";
        return count > 0 ? "Komplain (" + count + ")" : "";
    }
}
