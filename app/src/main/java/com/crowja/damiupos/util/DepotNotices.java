package com.crowja.damiupos.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.function.Predicate;

/**
 * Daftar pesan depot yang belum dibaca di HP ini, disimpan sebagai teks JSON di setelan LOKAL
 * ({@code SettingsDao#setPendingAdminMessage}). MURNI (diuji JVM).
 *
 * <p>Urutannya TERBARU dulu, menurut kedatangan dan bukan jam HP: jam HP bisa mundur. Judul + isi yang persis sama hanya ada sekali
 * di daftar, jadi pasangan itu sekaligus jadi pengenal pesannya. Dua jenis pesan hanya berlaku yang terakhir: pengingat Masalah
 * ({@link #isIssueReminder}) dan pesan rit pertama ({@link #isFirstLoad}).
 */
public final class DepotNotices {

    /** Yang disimpan paling banyak sekian; yang paling lama belum dibaca dibuang dulu. */
    public static final int MAX = 10;
    /** Pesan yang tak dibaca selama ini tidak ditampilkan lagi. */
    public static final long KEEP_MS = 24L * 60L * 60_000L;

    /** Judul colekan tawaran pesanan. APK lama menyimpannya sebagai pesan biasa; tawarannya punya dialog sendiri. */
    private static final String[] OFFER_TITLES = {"🙋 Tawaran pesanan", "⏰ Bisa antar sebelum "};

    /** Akhir judul pengingat Masalah ("🚨 3 Masalah belum dibaca"); jumlahnya berubah-ubah. */
    public static final String ISSUE_REMINDER_TITLE = " Masalah belum dibaca";

    private DepotNotices() {}

    public static final class Notice {
        public final String title;
        public final String body;
        /** Saat DITERIMA HP ini (epoch ms), bukan saat dikirim. */
        public final long at;

        Notice(String title, String body, long at) {
            this.title = title != null ? title : "";
            this.body = body != null ? body : "";
            this.at = at;
        }

        boolean same(Notice o) {
            return title.equals(o.title) && body.equals(o.body);
        }
    }

    /** Pesan yang masih berlaku, terbaru dulu. JSON kosong / rusak = daftar kosong. */
    public static List<Notice> active(String json, long nowMs) {
        List<Notice> out = new ArrayList<>();
        try {
            for (JsonElement e : new JsonParser().parse(json).getAsJsonArray()) {
                if (!e.isJsonObject()) continue;
                JsonObject o = e.getAsJsonObject();
                Notice n = new Notice(text(o, "title"), text(o, "body"), o.has("at") ? o.get("at").getAsLong() : 0L);
                if (nowMs - n.at < KEEP_MS) out.add(n);
            }
        } catch (RuntimeException ignored) {   // null, bukan array, atau isiannya aneh: yang sudah terbaca tetap dipakai
        }
        return out;
    }

    /** Pengingat Masalah yang diulang HP ini sendiri tiap beberapa menit, selalu dengan jumlah terbaru. */
    public static boolean isIssueReminder(Notice n) {
        return n.title.endsWith(ISSUE_REMINDER_TITLE);
    }

    /** Pesan depot sebelum rit pertama: "Muatan pertama: 7 pesanan, 24 galon" dan "Sudah 08.15, rit 1 belum jalan". */
    public static boolean isFirstLoad(Notice n) {
        return n.title.startsWith("Muatan pertama: ") || n.title.endsWith(", rit 1 belum jalan");
    }

    /**
     * Pesan baru di depan. Yang persis sama dan belum dibaca tidak digandakan, hanya jamnya ikut yang terakhir. Pengingat Masalah
     * ditaruh paling belakang: ulangannya tak boleh menutupi pesan depot yang belum dibaca.
     */
    public static String add(String json, String title, String body, long nowMs) {
        Notice fresh = new Notice(title, body, nowMs);
        List<Notice> list = active(json, nowMs);
        if (!fresh.title.trim().isEmpty() || !fresh.body.trim().isEmpty()) {
            drop(list, fresh);
            boolean reminder = isIssueReminder(fresh);
            if (reminder) list.removeIf(DepotNotices::isIssueReminder);
            if (isFirstLoad(fresh)) list.removeIf(DepotNotices::isFirstLoad);
            list.add(reminder ? list.size() : 0, fresh);
        }
        return write(list.size() > MAX ? list.subList(0, MAX) : list);
    }

    /** Buang yang sudah dibaca; pesan yang datang sesudah {@code read} diambil tetap tinggal. */
    public static String remove(String json, List<Notice> read, long nowMs) {
        List<Notice> list = active(json, nowMs);
        for (Notice r : read) drop(list, r);
        return write(list);
    }

    /** Buang pesan yang sudah tidak berlaku. */
    public static String removeIf(String json, Predicate<Notice> stale, long nowMs) {
        List<Notice> list = active(json, nowMs);
        list.removeIf(stale);
        return write(list);
    }

    /** Pindahkan pesan dari satu slot APK lama ({@code title}/{@code body}); jam datangnya tak tercatat, dipakai jam pindahnya. */
    public static String migrate(String json, String title, String body, long nowMs) {
        for (String offer : OFFER_TITLES) if (title != null && title.startsWith(offer)) return write(active(json, nowMs));
        return add(json, title, body, nowMs);
    }

    /** "08:12", atau "kemarin 21:40". */
    public static String when(long atMs, long nowMs) {
        Calendar at = Calendar.getInstance();
        at.setTimeInMillis(atMs);
        Calendar yesterday = Calendar.getInstance();
        yesterday.setTimeInMillis(nowMs);
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        boolean isYesterday = at.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR)
                && at.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR);
        return (isYesterday ? "kemarin " : "") + ClaimRequestRules.hm(atMs);
    }

    /** Baris kecil di bawah kartu: "📩 Diterima 08:12 · +1 pesan lagi · ketuk untuk baca lengkap". */
    public static String footer(Notice n, int total, boolean cut, long nowMs) {
        return "📩 Diterima " + when(n.at, nowMs)
                + (total > 1 ? " · +" + (total - 1) + " pesan lagi" : "")
                + (cut ? " · ketuk untuk baca lengkap" : "");
    }

    private static void drop(List<Notice> list, Notice gone) {
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).same(gone)) list.remove(i);
    }

    private static String text(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && !e.isJsonNull() ? e.getAsString() : "";
    }

    private static String write(List<Notice> list) {
        JsonArray a = new JsonArray();
        for (Notice n : list) {
            JsonObject o = new JsonObject();
            o.addProperty("title", n.title);
            o.addProperty("body", n.body);
            o.addProperty("at", n.at);
            a.add(o);
        }
        return a.toString();
    }
}
