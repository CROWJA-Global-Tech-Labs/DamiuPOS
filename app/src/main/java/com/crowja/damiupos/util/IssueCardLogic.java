package com.crowja.damiupos.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Kartu layar Masalah tampilan baru: satu tombol utama, paling banyak satu tombol selesai, sisanya di "Lainnya".
 * Kelas murni supaya bisa dibuktikan tak ada aksi kartu lama yang hilang (IssueCardLogicTest).
 */
public final class IssueCardLogic {

    private IssueCardLogic() {}

    public enum Action {
        CHAT("Chat"),
        DETAIL("Lihat detail"),
        RESOLVE_ISSUE("Masalah Selesai"),
        RESOLVE_COMPLAINT("Tandai Ditangani"),
        RESOLVE_PROMISE("Tandai Selesai"),
        ADD_TO_RIT("Tambah ke Rit"),
        SEJALUR("Kirim Sejalur"),
        OPEN_ORDER("Buka pesanan"),
        CUSTOMER("Data pelanggan");

        public final String label;

        Action(String label) {
            this.label = label;
        }
    }

    /** Keadaan satu kartu. Kartu janji ke tim hanya memakai promise, open, hasPhone, dan hasOrder. */
    public static final class Facts {
        public boolean promise;
        /** Janji ke tim belum selesai. */
        public boolean open;
        public boolean hasPhone;
        public boolean hasOrder;
        /** Pesanan pernah dikomplain / komplainnya belum ditangani. */
        public boolean complaint;
        public boolean complaintActive;
        /** Ada masalah terbuka (laporan Agen AI, uang). */
        public boolean issue;
        /** Status pesanan PENDING (bukan tertunda): boleh masuk rit. */
        public boolean pending;
        /** Milik perangkat lain: rit dan sejalur tak berlaku di HP ini. */
        public boolean otherDevice;

        public boolean needsAction() {
            return promise ? open : issue || complaintActive;
        }
    }

    public static final class Plan {
        public final Action main;
        /** null = tak ada yang perlu diselesaikan di kartu ini. */
        public final Action finish;
        public final List<Action> more;

        Plan(Action main, Action finish, List<Action> more) {
            this.main = main;
            this.finish = finish;
            this.more = more;
        }
    }

    public static Plan plan(Facts f) {
        List<Action> more = new ArrayList<>();
        if (f.promise) {
            boolean chat = f.hasPhone || f.hasOrder;   // tanpa nomor dan tanpa pesanan tak ada yang bisa di-chat
            if (chat) more.add(Action.DETAIL);
            if (f.hasOrder) more.add(Action.OPEN_ORDER);
            more.add(Action.CUSTOMER);
            return new Plan(chat ? Action.CHAT : Action.DETAIL, f.open ? Action.RESOLVE_PROMISE : null, more);
        }
        Action finish = f.issue ? Action.RESOLVE_ISSUE : f.complaintActive ? Action.RESOLVE_COMPLAINT : null;
        // Masalah dan komplain sekaligus: yang kedua menunggu di "Lainnya", lalu naik ke kartu setelah yang pertama beres.
        if (f.issue && f.complaintActive) more.add(Action.RESOLVE_COMPLAINT);
        more.add(Action.DETAIL);
        if (f.pending && !f.otherDevice) {
            more.add(Action.ADD_TO_RIT);
            more.add(Action.SEJALUR);
        }
        more.add(Action.CUSTOMER);
        return new Plan(Action.CHAT, finish, more);
    }

    /** Di daftar "Lainnya" tak ada kartu di sebelahnya, jadi sebutkan apa yang ditandai. */
    public static String menuLabel(Action a) {
        return a == Action.RESOLVE_COMPLAINT ? "Tandai komplain ditangani" : a.label;
    }

    /** Jenis dan statusnya dalam satu label pendek. */
    public static String status(Facts f) {
        if (!f.needsAction()) return f.promise ? "Janji selesai" : f.complaint ? (f.issue ? "Komplain + masalah selesai" : "Komplain selesai") : "Masalah selesai";
        if (f.promise) return "Janji belum selesai";
        if (f.issue && f.complaintActive) return "Komplain + masalah aktif";
        return f.issue ? "Masalah aktif" : "Komplain aktif";
    }

    /** "30 mnt lalu", "5 jam lalu", "2 hari lalu". */
    public static String ago(long ms) {
        long min = ms / 60000L;
        if (min < 1) return "baru saja";
        if (min < 60) return min + " mnt lalu";
        return min < 1440 ? min / 60 + " jam lalu" : min / 1440 + " hari lalu";
    }

    /** Apa masalahnya: laporan Agen AI bila ada, kalau tidak keadaan komplainnya. "" = tak ada yang perlu dijelaskan. */
    public static String problem(Facts f, String note, boolean orderUnfinished) {
        if (f.issue) {
            String s = plain(note).replaceFirst("^Eskalasi AI:?\\s*", "");
            return s.isEmpty() ? "Agen AI melaporkan masalah pada pesanan ini." : s;
        }
        if (!f.complaintActive) return "";
        return orderUnfinished ? "Baca keluhannya di Chat. Selesaikan pesanan ini untuk menutup komplain."
                : "Pelanggan komplain setelah pesanan selesai. Baca keluhannya di Chat.";
    }

    /** Buang ikon emoji di depan kalimat lama ("🤖 Eskalasi AI" menjadi "Eskalasi AI"). */
    public static String plain(String s) {
        return s == null ? "" : s.replaceFirst("^[^\\p{L}\\p{N}\"(]+", "").trim();
    }

    /** "PESANAN BELUM SELESAI" menjadi "Pesanan belum selesai"; nama, akun (" · ") dan kode (" #") dibiarkan. */
    public static String sentence(String s) {
        if (s == null || s.isEmpty()) return "";
        int dot = s.indexOf(" · ");
        int hash = s.indexOf(" #");
        int cut = dot < 0 ? hash : hash < 0 ? dot : Math.min(dot, hash);
        String a = cut < 0 ? s : s.substring(0, cut);
        if (a.isEmpty()) return s;
        return a.charAt(0) + a.substring(1).toLowerCase(Locale.ROOT).replace(" — ", ", ") + (cut < 0 ? "" : s.substring(cut));
    }

    /** Subjudul layar; jumlah tidak disebut selagi daftarnya belum ada, supaya "0" tidak dikira aman. */
    public static String subtitle(int open, boolean all, boolean loading, boolean failed) {
        return (loading ? "Memuat" : failed ? "Gagal dimuat" : open + " aktif") + " · " + (all ? "Semua HP" : "HP ini");
    }

    /** Pencarian atau hari lain yang sedang dipakai; "" = tidak ada. Jenis tidak disebut: tombolnya sendiri sudah menyala. */
    public static String filters(String query, String day) {
        StringBuilder sb = new StringBuilder();
        if (query != null && !query.isEmpty()) sb.append("cari \"").append(query).append('"');
        if (day != null) sb.append(sb.length() > 0 ? " · " : "").append("pesanan ").append(day);
        return sb.length() == 0 ? "" : "Saringan: " + sb;
    }

    private static final java.util.regex.Pattern KEY = java.util.regex.Pattern.compile(
            "(?<![\\p{L}\\p{N}])(?:rp\\.?\\s?[\\d.]+\\d|\\d+\\s?(?:galon|botol|kali|hari|jam)|(?:galon |air )?kurang(?: \\d+)?|hari ini|besok|lusa|nanti sore"
                    + "|(?:pagi|siang|sore|malam) ini|bocor|pecah|rusak|kotor|keruh|berbau|bau|berlumut|terlambat|telat|belum (?:datang|diantar|dikirim|sampai)"
                    + "|salah (?:kirim|produk|alamat)|uang kembali(?:an)?|refund|diganti|dibatalkan|batal)(?![\\p{L}\\p{N}])", java.util.regex.Pattern.CASE_INSENSITIVE);

    /** Bagian kalimat yang perlu menonjol: jumlah, uang, waktu, dan jenis keluhan. Isi = {awal, akhir}. */
    public static java.util.List<int[]> highlights(String text) {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        java.util.regex.Matcher m = KEY.matcher(text == null ? "" : text);
        while (m.find()) out.add(new int[]{m.start(), m.end()});
        return out;
    }

    /** Apakah "Nama (HP ...)" itu staf yang sedang login di HP ini. */
    public static boolean isMine(String duty, String user) {
        if (duty == null || duty.isEmpty()) return false;
        if (duty.endsWith("(HP ini)")) return true;
        int p = duty.indexOf(" (");
        String name = (p < 0 ? duty : duty.substring(0, p)).trim();
        return user != null && !user.trim().isEmpty() && name.equalsIgnoreCase(user.trim());
    }

    /** false = tulisan pengganti ("kurir pemegang pesanan ini", "belum ada staf login di HP X"), bukan nama orang. */
    public static boolean isPerson(String duty) {
        return !duty.isEmpty() && !duty.startsWith("kurir pemegang") && !duty.startsWith("belum ada");
    }

    /** "Siti Contoh (HP Contoh)" menjadi "SC"; "?" bila orangnya belum diketahui. */
    public static String initials(String duty) {
        if (!isPerson(duty)) return "?";
        int p = duty.indexOf(" (");
        StringBuilder sb = new StringBuilder();
        for (String w : (p < 0 ? duty : duty.substring(0, p)).trim().split("\\s+")) {
            if (sb.length() < 2 && !w.isEmpty() && Character.isLetterOrDigit(w.charAt(0))) sb.append(Character.toUpperCase(w.charAt(0)));
        }
        return sb.length() == 0 ? "?" : sb.toString();
    }

}
