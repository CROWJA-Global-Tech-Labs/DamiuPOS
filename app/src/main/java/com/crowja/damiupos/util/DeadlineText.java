package com.crowja.damiupos.util;

import com.crowja.damiupos.DeliveryPlanner;
import com.crowja.damiupos.model.Transaction;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * SATU tempat untuk semua tulisan batas antar di HP: lencana kartu, awalan nama di daftar rit, kalimat risiko,
 * dialog sebelum ▶ Jalankan, dan pilihan "Batas waktu hari ini" di Ambil Antrean. MURNI (bisa diuji JVM).
 *
 * <p>Kolom delivery_due_at punya dua arti, dibedakan {@link Transaction#isDeliveryDueTarget()}:
 * <ul>
 *   <li>⏰ JANJI: jam yang diminta pelanggan. Boleh merah, boleh disebut terlambat.</li>
 *   <li>🚰 TARGET: air pelanggan habis, depot memasang target sendiri. Pelanggan tidak dijanjikan jam apa pun, jadi
 *       tulisannya memakai kata "target" dan warnanya tidak pernah merah.</li>
 * </ul>
 * Kata "Air habis" wajib ikut di kartu: 🚰 sendirian sudah berarti galon Keran ({@code GalonTypeUi}).
 *
 * <p>Urutan dan aturan antrean TIDAK diatur di sini: keduanya tetap diurutkan sama ({@link DeliveryPlanner}).
 */
public final class DeadlineText {

    private DeadlineText() {}

    /** Lencana ⏰ memerah mulai sekian sebelum jam berangkat paling lambat. */
    public static final long URGENT_MS = 10L * 60_000L;

    /**
     * Jam berangkat 23:59:59 yang ditulis server pada target 🚰 = "jam berangkatnya sudah lewat", bukan jam sungguhan
     * (cermin DeliveryDeadlines::DEPARTED). Pada janji ⏰ jam itu dibaca apa adanya.
     */
    private static final String DEPARTED = "23:59:59";

    /**
     * Kalimat yang server selipkan di depan alasan prioritas pesanan 🚰 untuk APK lama yang belum mengenal
     * delivery_due_is_target (SyncController::withTarget). Di sini sudah ada lencananya, jadi dibuang dari tampilan.
     */
    static final String STOPGAP_REASON = "🚰 Air habis: jam ⏰ target depot, bukan janji";

    private static final String REASON_SEP = " · ";

    // ------------------------------------------------------------------ jam

    /** Target yang jam berangkatnya sudah lewat: jangan tampilkan jam berangkat. Selalu false untuk janji. */
    public static boolean departed(boolean target, long departMs) {
        return target && known(departMs) && DEPARTED.equals(fmt("HH:mm:ss", departMs));
    }

    /** Lencana harus merah? Hanya janji, mulai {@link #URGENT_MS} sebelum jam berangkat (atau sudah lewat). */
    public static boolean urgent(boolean target, long departMs, long nowMs) {
        return !target && known(departMs) && nowMs >= departMs - URGENT_MS;
    }

    // ------------------------------------------------------------------ kartu dan daftar

    /** "⏰ 10:00 · brkt ≤09:31" atau "🚰 Air habis · target 10:10 · brkt ≤09:31". */
    public static String badge(boolean target, long dueMs, long departMs) {
        String s = target ? "🚰 Air habis · target " + hm(dueMs) : "⏰ " + hm(dueMs);
        return hasDepart(target, departMs) ? s + " · brkt ≤" + hm(departMs) : s;
    }

    /** Label kartu antrean tampilan baru: "Batas 10:00, berangkat sebelum 09:31" atau "Air habis, target 10:10, berangkat sebelum 09:31". */
    public static String sentence(boolean target, long dueMs, long departMs) {
        String s = (target ? "Air habis, target " : "Batas ") + hm(dueMs);
        return hasDepart(target, departMs) ? s + ", berangkat sebelum " + hm(departMs) : s;
    }

    /** Awalan nama di daftar rit: "⏰10:00 " atau "🚰10:10 ". */
    public static String prefix(boolean target, long dueMs) {
        return (target ? "🚰" : "⏰") + hm(dueMs) + " ";
    }

    /** {@link #prefix} untuk pesanan yang batasnya aktif; "⚡ " untuk prioritas lain; "" untuk pesanan biasa. */
    public static String prefix(Transaction t, long nowMs) {
        if (DeliveryPlanner.deadlineActive(t, nowMs)) return prefix(t.isDeliveryDueTarget(), DeliveryPlanner.dueMillis(t));
        return DeliveryPlanner.isPriority(t) ? "⚡ " : "";
    }

    /** Alasan ⚡ yang layak dibaca kurir: kalimat sementara server dibuang, hanya pada pesanan bertarget. Tak pernah null. */
    public static String cleanReason(boolean target, String reason) {
        String r = reason == null ? "" : reason.trim();
        if (!target || !r.startsWith(STOPGAP_REASON)) return r;
        String rest = r.substring(STOPGAP_REASON.length());
        if (rest.isEmpty()) return "";
        // Kalimatnya sudah diubah di server (mis. disambung kata lain) → biarkan utuh, jangan dipotong di tengah.
        return rest.startsWith(REASON_SEP) ? rest.substring(REASON_SEP.length()).trim() : r;
    }

    // ------------------------------------------------------------------ risiko dan dialog sebelum jalan

    /** Ringkasan Strategi: pesanan di rit {@code trip} diperkirakan lewat batasnya. Di rit 1 tak ada yang bisa dibawa lebih awal. */
    public static String lateLine(boolean target, String name, long dueMs, int trip) {
        if (trip <= 1) {
            return target
                    ? "🚰 " + name + " (air habis, target " + hm(dueMs) + ") diperkirakan lewat target. Berangkat secepatnya."
                    : "⚠️ " + name + " (batas " + hm(dueMs) + ") diperkirakan terlambat. Berangkat secepatnya.";
        }
        return target
                ? "🚰 " + name + " (air habis, target " + hm(dueMs) + ") di rit " + trip + " lewat target. Bawa lebih awal kalau muat."
                : "⚠️ " + name + " (batas " + hm(dueMs) + ") di rit " + trip + " diperkirakan terlambat — bawa lebih awal.";
    }

    /** Ringkasan Strategi: rit 1 rit terakhir yang masih sempat. */
    public static String lastSafeLine(boolean target, String name, long dueMs) {
        return target
                ? "🚰 Rit 1 rit terakhir yang sempat untuk " + name + " (air habis, target " + hm(dueMs) + "). Muat sekarang."
                : "⏰ Rit 1 rit terakhir yang aman untuk " + name + " (batas " + hm(dueMs) + ") — muat sekarang.";
    }

    /** Satu baris pesanan di dialog sebelum ▶ Jalankan (tanpa bulatan "• "). */
    public static String runLine(boolean target, String name, long dueMs, long departMs) {
        String s = target ? "🚰 " + name + " — air habis, target " + hm(dueMs) : name + " — batas " + hm(dueMs);
        return hasDepart(target, departMs) ? s + ", berangkat paling lambat " + hm(departMs) : s;
    }

    /** Judul dialog sebelum ▶ Jalankan. */
    public static String runTitle(int promises, int targets) {
        return promises == 0 && targets > 0 ? "🚰 Air Habis" : "⏰ Batas Antar";
    }

    /** Kalimat penutup dialog sebelum ▶ Jalankan. {@code backMs} = perkiraan rit ini kembali. */
    public static String runClosing(int promises, int targets, long backMs) {
        String s = "Rit ini diperkirakan kembali ±" + hm(backMs) + ". Kalau tidak dibawa sekarang, ";
        if (targets <= 0) return s + "pesanan di atas terlambat.";
        if (promises <= 0) return s + "target di atas lewat.";
        return s + "pesanan berbatas jam terlambat dan target 🚰 lewat.";
    }

    /**
     * Peringatan server ({@code {uuid, teks}}) yang belum pernah tampil selama rit ini, dipisah baris kosong; "" = tak ada yang
     * baru. Yang dikembalikan dicatat di {@code shown}: navigasi per titik menghitung ulang rute tiap Selesai.
     */
    public static String freshWarnings(List<String[]> warnings, Set<String> shown) {
        StringBuilder sb = new StringBuilder();
        for (String[] w : warnings) {
            if (shown.add(w[0])) sb.append(sb.length() > 0 ? "\n\n" : "").append(w[1]);
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ Ambil Antrean

    public static final String TAKE_LABEL = "⏰ Batas waktu hari ini";

    /** "⏰ Batas waktu hari ini · 4 pesanan (3 ⏰ · 1 🚰)"; satu jenis saja = tanpa rincian; 0 = "· tidak ada". */
    public static String takeLabel(int promises, int targets) {
        int p = Math.max(0, promises);
        int t = Math.max(0, targets);
        if (p + t == 0) return TAKE_LABEL + " · tidak ada";
        return TAKE_LABEL + " · " + (p + t) + " pesanan" + (p > 0 && t > 0 ? " (" + p + "\u00A0⏰ · " + t + "\u00A0🚰)" : "");
    }

    /** Potongan baris "Cek Order yang Diambil" untuk pesanan 🚰. {@code today} false = targetnya bukan hari ini, jamnya tak disebut. */
    public static String previewTarget(String label, boolean today) {
        String hm = label == null || "null".equals(label) ? "" : label.trim();
        return " · 🚰 Air habis" + (today && !hm.isEmpty() ? ", target " + hm : "");
    }

    // ------------------------------------------------------------------ util

    private static boolean hasDepart(boolean target, long departMs) {
        return known(departMs) && !departed(target, departMs);
    }

    /** Ts.millis mengembalikan MAX_VALUE untuk stempel kosong/tak terurai. */
    private static boolean known(long ms) {
        return ms != Long.MAX_VALUE && ms != Long.MIN_VALUE;
    }

    private static String hm(long ms) {
        return known(ms) ? fmt("HH:mm", ms) : "-";
    }

    private static String fmt(String pattern, long ms) {
        return new SimpleDateFormat(pattern, Locale.US).format(new Date(ms));
    }
}
