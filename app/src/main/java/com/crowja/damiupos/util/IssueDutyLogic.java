package com.crowja.damiupos.util;

import androidx.annotation.Nullable;

import java.util.Collection;

/** Aturan & kalimat wizard "Bereskan Masalah" yang tak butuh Android (diuji di JVM). */
public final class IssueDutyLogic {

    private IssueDutyLogic() {}

    public static final String DONE = "selesai";
    public static final String LATER = "besok";
    /** Hanya saat Masuk. */
    public static final String TODAY = "hari_ini";


    public static final String WITH_CUSTOMER = "konsumen";
    public static final String WITH_STAFF = "staf";
    public static final String WITH_SELF = "sendiri";

    /** Urutan pilihan di dialog "Sudah selesai". */
    public static final String[] WITH = {WITH_CUSTOMER, WITH_STAFF, WITH_SELF};
    public static final String[] WITH_LABELS = {"Sudah kutanyakan ke konsumen", "Sudah kutanyakan ke staf lain", "Kutangani sendiri"};

    /** Penyelesaian uang, sama dengan pilihan di web. */
    public static final String[] MONEY = {"refund_saldo", "tunai", "transfer", "tidak_valid"};
    public static final String[] MONEY_LABELS = {"Saldo cashback (potong pesanan berikutnya)", "Dikembalikan tunai", "Dikembalikan transfer", "Tidak valid"};

    public static final int NOTE_MIN = 10;
    public static final int NOTE_MAX = 300;

    /** Gagal memuat daftarnya saat Pulang: server lama yang belum punya wizard tak boleh menahan orang pulang. */
    public static boolean passOnError(int httpCode) {
        return httpCode == 404;
    }

    /** Yang harus ditanyakan saat Masuk. Server lama tak mengenal "saat: masuk" dan mengirim daftar Pulang. */
    public static int arrivalCount(@Nullable String when, boolean required, int items) {
        return "masuk".equals(when) && required ? items : 0;
    }

    /** Ada pesanan di rit berjalan yang bukan sisa dari sebelum absen Masuk. */
    public static boolean hasNewRun(Collection<Long> running, Collection<Long> before) {
        return !before.containsAll(running);
    }

    /** Daftar id "7,8" disaring jadi yang masih ada di rit berjalan. */
    public static String stillRunning(String ids, @Nullable Collection<Long> running) {
        StringBuilder out = new StringBuilder();
        if (running != null) {
            for (Long id : running) {
                if (id != null && ("," + ids + ",").contains("," + id + ",")) out.append(out.length() > 0 ? "," : "").append(id);
            }
        }
        return out.toString();
    }

    /** Jawaban saat Masuk gagal tersimpan: boleh kerja dulu, kecuali yang salah isi jawabannya sendiri. Kode 0 = tanpa sinyal. */
    public static boolean mayWorkFirst(int httpCode, String action) {
        if (httpCode == 404) return false;   // masalahnya sudah tak ada, langsung lanjut ke berikutnya
        return TODAY.equals(action) || httpCode != 422 && httpCode != 403;
    }

    public static String missedLeaveText(int left) {
        return "Masih ada " + left + " masalah yang belum dijawab. Kalau belum sempat dibereskan, pilih Kerjakan hari ini.";
    }

    public static String progress(int answered, int total) {
        return "Masalah " + Math.min(answered + 1, total) + " dari " + total;
    }

    /** Kenapa masalah orang lain ditanyakan ke staf yang sedang pulang; kosong = memang miliknya. */
    public static String sharedText(@Nullable String why, boolean leaving) {
        return why == null || why.trim().isEmpty() ? "" : why.trim()
                + (leaving ? " Kamu yang pulang sekarang, jadi tolong pastikan tidak terlewat hari ini." : " Hari ini bagianmu.");
    }

    /** Kalimat pembuka wizard sesudah Masuk. */
    public static final String ARRIVAL_INTRO = "Ini yang perlu dibereskan hari ini. Sudah beres? Pilih Sudah selesai. "
            + "Belum? Pilih Kerjakan hari ini, lalu hubungi orangnya. Yang belum selesai ditanyakan lagi saat Pulang.";

    /** Penjelasan di dialog "Selesaikan besok". */
    public static final String LATER_TEXT = "Besok masalah ini langsung ditampilkan ke yang masuk kerja: kamu, atau staf lain kalau kamu tidak masuk. "
            + "Alasanmu dibaca orang yang melanjutkannya.";

    public static String orderMade(@Nullable String receipt, int gallons) {
        return join(" · ", receipt, gallons > 0 ? gallons + " galon" : "") + (receipt == null || receipt.isEmpty() ? " sudah dicatat" : "");
    }

    /** Isi awal "Apa yang sudah dilakukan?" sesudah pesanannya dibuat dari wizard. */
    public static String orderNote(int gallons) {
        return "Pesanan" + (gallons > 0 ? " " + gallons + " galon" : "") + " sudah dibuat";
    }

    public static String join(String glue, String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append(glue);
            sb.append(p.trim());
        }
        return sb.toString();
    }

    /** null = boleh dikirim. */
    @Nullable
    public static String doneError(@Nullable String with, @Nullable String staffName, @Nullable String note, int min,
                                   boolean money, @Nullable String resolution, @Nullable String amount) {
        if (money) {
            if (resolution == null) return "Pilih penyelesaian uangnya.";
            if (MONEY[0].equals(resolution) && digits(amount) <= 0) return "Isi nominal saldo cashback-nya.";
        }
        if (with == null) return "Pilih dari mana kamu memastikannya.";
        if (WITH_STAFF.equals(with) && (staffName == null || staffName.trim().isEmpty())) return "Pilih staf yang kamu tanya.";
        return tooShort(note, min) ? "Tulis apa yang sudah dilakukan (minimal " + min + " huruf)." : null;
    }

    @Nullable
    public static String laterError(@Nullable String note, int min) {
        return tooShort(note, min) ? "Tulis alasan kenapa baru bisa besok (minimal " + min + " huruf)." : null;
    }

    private static boolean tooShort(@Nullable String note, int min) {
        return note == null || note.trim().length() < min;
    }

    /** "25.000" → 25000; kosong / bukan angka → 0. */
    public static long digits(@Nullable String s) {
        String d = s == null ? "" : s.replaceAll("[^0-9]", "");
        if (d.isEmpty() || d.length() > 12) return 0;
        return Long.parseLong(d);
    }

    /** Pesan WA awal ke staf yang tahu ceritanya. */
    public static String askStaff(String staff, String customer, @Nullable String receipt, @Nullable String problem) {
        StringBuilder sb = new StringBuilder("Halo ").append(staff).append(", mau tanya soal masalah ").append(customer);
        if (receipt != null && !receipt.isEmpty()) sb.append(" (").append(receipt).append(")");
        sb.append(".");
        if (problem != null && !problem.trim().isEmpty()) sb.append("\n\n").append(problem.trim());
        return sb.append("\n\nCeritanya bagaimana, dan apa sudah beres?").toString();
    }
}
