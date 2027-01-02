package com.crowja.damiupos.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 📥 "Galon Kembali Wajib Diambil": logika MURNI (tanpa Android / org.json; diuji JUnit di src/test).
 *
 * <p>Sesudah HP ini menyelesaikan pesanan antar, galon kembali yang masih menunggu dalam radius dari TITIK
 * PESANAN itu wajib sekalian diambil hari itu juga. Menolak (dengan alasan) atau tidak jadi mengambil →
 * poin pesanannya dipotong sekian persen. Potongannya dihitung SERVER; HP hanya menampilkan angkanya.
 *
 * <p>Beda dari {@link PickupNearbyLogic} (peringatan saat kurir LEWAT, dari GPS): yang ini tak pernah
 * memakai posisi kurir, dan radiusnya boleh sampai 1000 m.
 */
public final class PickupDutyLogic {

    private PickupDutyLogic() {}

    public static final int DEFAULT_RADIUS_M = 100;
    public static final int MIN_RADIUS_M = 10;
    public static final int MAX_RADIUS_M = 1000;
    public static final int DEFAULT_CUT_PERCENT = 30;
    /** Paling banyak ditanyakan untuk satu pesanan antar (sama dengan PickupDuties::MAX_PER_SALE di server). */
    public static final int MAX_PER_SALE = 5;

    public static final int REASON_MIN = 10;
    public static final int REASON_MAX = 300;

    /** Nilai {@code action} POST /api/delivery/pickup-duty/report. */
    public static final String ACTION_SHOWN = "tampil";
    public static final String ACTION_TAKE = "ambil";
    public static final String ACTION_REFUSE = "tolak";

    // ------------------------------------------------------------------ pengaturan

    /** Setelan per perangkat dari /api/me. */
    public static final class Rule {
        public final boolean enabled;
        public final int radiusM;
        public final int cutPercent;

        Rule(boolean enabled, int radiusM, int cutPercent) {
            this.enabled = enabled;
            this.radiusM = radiusM;
            this.cutPercent = cutPercent;
        }
    }

    /**
     * Nilai mentah {@code r.opt("pickup_duty_…")} dari /api/me. Kunci absen / null / tak terurai = MATI
     * (server lama atau di-rollback tak boleh meninggalkan kewajiban yang tak bisa dijawab), angka = bawaan.
     */
    public static Rule parseRule(Object enabled, Object radius, Object percent) {
        return new Rule(PickupNearbyLogic.parseBool(enabled, false),
                clampRadius(parseInt(radius, DEFAULT_RADIUS_M)),
                clampPercent(parseInt(percent, DEFAULT_CUT_PERCENT)));
    }

    public static int clampRadius(int r) {
        return Math.max(MIN_RADIUS_M, Math.min(MAX_RADIUS_M, r));
    }

    public static int clampPercent(int p) {
        return Math.max(0, Math.min(100, p));
    }

    private static int parseInt(Object raw, int dflt) {
        double d;
        if (raw instanceof Number) {
            d = ((Number) raw).doubleValue();
        } else if (raw instanceof String) {
            try {
                d = Double.parseDouble(((String) raw).trim());
            } catch (NumberFormatException e) {
                return dflt;
            }
        } else {
            return dflt;
        }
        return Double.isNaN(d) || Double.isInfinite(d) ? dflt : (int) Math.round(Math.max(-1e6, Math.min(1e6, d)));
    }

    // ------------------------------------------------------------------ jarak

    /** SEMUA kandidat dalam radius dari titik pesanan, terdekat dulu, paling banyak {@code max}. */
    public static List<PickupNearbyLogic.Hit> within(List<PickupNearbyLogic.Candidate> cands,
                                                     double lat, double lng, int radiusM, int max) {
        List<PickupNearbyLogic.Hit> out = new ArrayList<>();
        if (cands == null || !PickupNearbyLogic.hasGeo(lat, lng)) return out;
        int r = clampRadius(radiusM);
        for (PickupNearbyLogic.Candidate c : cands) {
            if (c == null || !PickupNearbyLogic.hasGeo(c.lat, c.lng)) continue;
            double d = PickupNearbyLogic.distanceM(lat, lng, c.lat, c.lng);
            if (d <= r) out.add(new PickupNearbyLogic.Hit(c, d));
        }
        Collections.sort(out, (a, b) -> Double.compare(a.distanceM, b.distanceM));
        return out.size() > max ? new ArrayList<>(out.subList(0, Math.max(0, max))) : out;
    }

    /** Kandidat lokal → pertanyaan pop-up. */
    public static PickupDutyStore.Pickup toPickup(PickupNearbyLogic.Hit h, boolean inRit) {
        PickupDutyStore.Pickup p = new PickupDutyStore.Pickup();
        p.uuid = h.cand.uuid;
        p.localId = h.cand.localId;
        p.name = h.cand.name;
        p.galon = h.cand.galon;
        p.distanceM = (int) Math.round(h.distanceM);
        p.source = h.cand.source;
        p.holder = h.cand.holder;
        p.inRit = inRit;
        return p;
    }

    /** Pesanan yang sedang diperiksa masih baru (kurir menunggu di layar) → tampilkan "Memeriksa…". */
    public static boolean justFinished(String doneAt, long nowMs) {
        long at = Ts.millis(doneAt);
        return at != Long.MAX_VALUE && nowMs - at >= 0 && nowMs - at < 60_000L;
    }

    /**
     * Perlu ditanyakan SEKARANG? Pop-up yang sudah tampil selalu kembali; selebihnya pemeriksaan yang gagal
     * (tak ada sinyal) baru diulang sesudah {@code retryAtMs}, supaya tiap buka layar tak menunggu server.
     *
     * @param retryAtMs null = belum pernah gagal diperiksa
     */
    public static boolean due(PickupDutyStore.Pending p, Long retryAtMs, long nowMs) {
        return !p.shown.isEmpty() || retryAtMs == null || nowMs >= retryAtMs;
    }

    /** Pickup lokal masih wajib untuk pesanan yang selesai {@code doneAt}? Yang baru masuk sesudahnya tidak. */
    public static boolean queuedBefore(String queuedAt, String doneAt) {
        long q = Ts.millis(queuedAt);
        return q == Long.MAX_VALUE || q <= Ts.millis(doneAt);
    }

    // ------------------------------------------------------------------ balasan server

    /** Balasan POST /api/delivery/pickup-duty/nearby. */
    public static final class Nearby {
        public boolean enabled;
        public int percent;
        public int radiusM;
        /** "" / -1 = server belum tahu, pakai catatan HP. 0 galon itu sah: tak ada poin yang bisa dipotong. */
        public String saleName = "";
        public int saleGalon = -1;
        /** Poin yang benar-benar akan hilang menurut server; -1 = tak disebut. */
        public double saleCut = -1;
        public final List<PickupDutyStore.Pickup> pickups = new ArrayList<>();
    }

    /** @throws RuntimeException bentuknya bukan balasan yang dikenal (diperlakukan sama dengan tak tersambung) */
    public static Nearby parseNearby(String json) {
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        if (!o.has("enabled")) throw new IllegalArgumentException("nearby: tanpa enabled");
        Nearby n = new Nearby();
        n.enabled = o.get("enabled").getAsBoolean();
        if (!n.enabled) return n;
        n.percent = clampPercent((int) num(o, "percent", DEFAULT_CUT_PERCENT));
        n.radiusM = clampRadius((int) num(o, "radius_m", DEFAULT_RADIUS_M));
        if (o.has("sale") && o.get("sale").isJsonObject()) {
            JsonObject s = o.getAsJsonObject("sale");
            n.saleName = str(s, "name");
            n.saleGalon = (int) Math.round(num(s, "galon", -1));
            n.saleCut = num(s, "cut", -1);
        }
        for (JsonElement e : o.getAsJsonArray("pickups")) {
            JsonObject r = e.getAsJsonObject();
            PickupDutyStore.Pickup p = new PickupDutyStore.Pickup();
            p.uuid = str(r, "uuid");
            if (p.uuid.isEmpty()) continue;
            p.name = str(r, "name");
            p.galon = (int) num(r, "galon", 0);
            p.distanceM = (int) Math.round(num(r, "distance_m", 0));
            p.source = str(r, "source");
            p.holder = str(r, "holder");
            p.inRit = r.has("in_rit") && !r.get("in_rit").isJsonNull() && r.get("in_rit").getAsBoolean();
            n.pickups.add(p);
        }
        return n;
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString().trim() : "";
    }

    private static double num(JsonObject o, String k, double dflt) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsDouble() : dflt;
    }

    /** Hasil "ambil" yang dikirim langsung (pickup-nya belum di HP ini). */
    public enum Take {
        /** Sudah dipindah ke HP ini; kurirnya sedang mengambil. */
        OURS,
        /** Server menolak memindahkannya → bukan kewajiban lagi, pesannya ditunjukkan. */
        LOST,
        /** Bukan kewajiban lagi karena sebab lain (aturan mati, sudah diselesaikan, ditolak permanen). */
        FREE,
        /** Belum sampai ke server. */
        UNSENT
    }

    public static Take takeOutcome(PickupDutyStore.Reply r) {
        int v = verdict(r.code, r.body);
        if (v == SEND_DROP) return Take.FREE;
        if (v != SEND_OK) return Take.UNSENT;
        if ("gugur".equals(r.status)) return Take.LOST;
        return "diabaikan".equals(r.status) || "diambil".equals(r.status) ? Take.FREE : Take.OURS;
    }

    /** Batas satu permintaan "ambil" dari pop-up. */
    public static final int CLAIM_CALL_SEC = 8;
    /** Batas SELURUH klaim: pop-up-nya terkunci selama itu, dan kurir mungkin sedang punya sinyal tanpa data. */
    public static final long CLAIM_LIMIT_MS = 10_000L;

    /** Satu kali kirim "ambil" ke server. */
    public interface Claim {
        PickupDutyStore.Reply send();
    }

    /**
     * Klaim dari pop-up (panggil di thread latar): kirim "ambil"; bila pesanannya belum sampai di server,
     * sinkronkan lalu kirim sekali lagi. Lewat {@code limitMs} dianggap tak tersambung ({@link Take#UNSENT}).
     * Balasan yang datang sesudahnya dibuang: laporannya idempoten, jadi ketukan berikutnya atau kotak keluar
     * mendapat jawaban yang sama, dan barisnya tetap ikut sinkron.
     */
    public static PickupDutyStore.Reply claim(Claim ambil, Runnable sync, long limitMs) {
        AtomicBoolean late = new AtomicBoolean();
        PickupDutyStore.Reply got = limited(() -> {
            PickupDutyStore.Reply r = ambil.send();
            if (r.code != 409 || takeOutcome(r) != Take.UNSENT) return r;
            sync.run();
            return late.get() ? r : ambil.send();   // kurirnya bisa sudah menjawab lain
        }, limitMs);
        late.set(true);
        return got != null ? got : new PickupDutyStore.Reply(0, "", "", "");
    }

    /**
     * Jalankan {@code job} dengan batas waktu yang pasti, apa pun yang menahannya: unggahan foto, kunci sinkron,
     * atau pencarian DNS (tak ikut berhenti oleh callTimeout OkHttp).
     *
     * @return null bila gagal atau lewat batas; pekerjaannya dibiarkan selesai sendiri dan hasilnya dibuang
     */
    public static <T> T limited(Callable<T> job, long limitMs) {
        FutureTask<T> task = new FutureTask<>(job);
        new Thread(task, "pickup-duty-net").start();
        try {
            return task.get(limitMs, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ poin

    /**
     * Galon pesanan yang dipakai pop-up. {@code unsynced} (koreksi di pintu yang belum terkirim) mengalahkan
     * jawaban server, yang masih jumlah lama; sesudah terkirim server yang paling baru (bisa dikoreksi di web).
     * -1 = tak diketahui. 0 galon itu sah: tak ada poin yang bisa dipotong.
     */
    public static int saleGalon(int unsynced, int server, int noted) {
        return unsynced >= 0 ? unsynced : server >= 0 ? server : noted;
    }

    /**
     * Persen yang ditulis di pop-up. Server bilang tak ada yang hilang padahal pesanannya bergalon = poinnya
     * memang sudah 0 karena sebab lain → jangan mengancam potongan. Hanya dipercaya bila pesanannya sudah terkirim.
     */
    public static int shownPercent(Nearby n, int unsynced) {
        return unsynced < 0 && n.saleGalon > 0 && n.saleCut == 0 ? 0 : n.percent;
    }

    /** Poin yang hilang: 10 galon 30% → 3; 5 galon 30% → 1,5. Maks 2 desimal, sama dengan StaffGalon::clean di web. */
    public static double cutOf(double galon, int percent) {
        if (!(galon > 0)) return 0;
        return Math.round(galon * clampPercent(percent)) / 100.0;
    }

    /** Sisa poin sesudah dipotong. */
    public static double leftOf(double galon, int percent) {
        if (!(galon > 0)) return 0;
        return Math.round((galon - cutOf(galon, percent)) * 100.0) / 100.0;
    }

    /**
     * Potongan yang berlaku untuk pop-up yang sudah pernah tampil = yang TERKECIL antara yang dulu tertulis dan
     * setelan sekarang, sama dengan server. Diturunkan ke 0% selagi belum dijawab → tak menyebut poin lagi.
     */
    public static void capPercent(List<PickupDutyStore.Pickup> asks, int current) {
        for (PickupDutyStore.Pickup p : asks) p.percent = Math.min(p.percent, clampPercent(current));
    }

    /** Angka poin gaya Indonesia tanpa ",0" berlebih: 3.0 → "3", 1.5 → "1,5". */
    public static String fmt(double v) {
        String s = String.format(Locale.US, "%.2f", v);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return "-0".equals(s) ? "0" : s.replace('.', ',');
    }

    // ------------------------------------------------------------------ hari

    /** Hari kalender LOKAL ("yyyy-MM-dd") dari stempel bentuk apa pun; "" bila tak terurai. */
    public static String dayOf(String stamp) {
        String v = Ts.local(stamp);
        return v.length() >= 10 ? v.substring(0, 10) : "";
    }

    // ------------------------------------------------------------------ alasan

    /** Tombol cepat alasan; "Lainnya (jelaskan)" mengosongkan isian (DeliveryVoidDialog.buildQuickReasonRow). */
    public static String[] reasonPresets() {
        return new String[]{"Kendaraan penuh", "Dikejar pesanan lain", "Alamat tidak ketemu",
                "Kendaraan bermasalah", "Lainnya (jelaskan)"};
    }

    /** Pesan galat isian alasan, atau null bila sah (10 sampai 300 huruf, sama dengan server). */
    public static String reasonError(String raw) {
        String s = cleanReason(raw);
        int n = s.codePointCount(0, s.length());
        if (n < REASON_MIN) return "Tulis alasan yang jelas (minimal " + REASON_MIN + " huruf)";
        return n > REASON_MAX ? "Alasan terlalu panjang (maksimal " + REASON_MAX + " huruf)" : null;
    }

    /** Spasi beruntun diringkas: sepuluh spasi bukan alasan. */
    public static String cleanReason(String raw) {
        return raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
    }

    // ------------------------------------------------------------------ teks pop-up
    // Tanpa potongan (0%, atau pesanannya 0 galon) tak satu pun teks di sini boleh menyebut poin atau potongan.

    public static final String BTN_TAKE_NOW = "📥 Ambil sekarang";
    /** Pengganti tombol di atas bila pickup-nya sudah ada di rit yang sedang berjalan. */
    public static final String BTN_IN_RIT = "Lanjut, sudah ada di rit ini";
    public static final String BTN_REFUSE = "✖ Tidak bisa ambil";
    public static final String BTN_BACK = "Kembali";
    public static final String BTN_REFUSE_CONFIRM = "Ketuk lagi untuk setuju";

    public static final String MSG_CHECKING = "Memeriksa galon kembali di sekitar…";
    public static final String MSG_CLAIMING = "Memindahkan ke HP ini…";
    public static final String MSG_EXPIRED = "Pertanyaan galon kembali ini sudah tidak berlaku.";

    /** "Ambil sekarang" tanpa sinyal: jawabannya disimpan dan kartunya menyusul, jadi kurir tak terpaksa menolak. */
    public static String savedOffline(String pickupName) {
        return "Belum tersambung ke server. Jawabanmu disimpan, dan kartu galon kembali " + name(pickupName)
                + " masuk ke antrean HP ini begitu ada sinyal. Pastikan tersambung hari ini juga.";
    }

    /** "Ambil sekarang" kedua dan seterusnya dari satu pesanan: yang terbuka hanya yang pertama. */
    public static String alsoWaiting(String pickupName) {
        return "Galon kembali " + name(pickupName) + " juga wajib diambil. Kartunya ada di antrean.";
    }

    /** Jalan keluar bila pelanggannya tidak ada di tempat. Menu ⋮ memuat "Gagal" hanya di kartu yang sedang dijalankan. */
    public static String notHome(boolean cuts, boolean inRit) {
        return "Pelanggannya tidak ada? Pilih "
                + (inRit ? "Lanjut, lalu di menu ⋮ kartunya" : "Ambil sekarang lalu Batal, jalankan ▶ kartunya, lalu di menu ⋮")
                + " pilih Gagal & Jadwalkan Ulang dengan foto. " + (cuts ? "Poin tidak dipotong." : "Itu tidak dihitung menolak.");
    }

    /** Tombol kirim di pop-up alasan; tanpa potongan (0%) tak menyebut poin. */
    public static String refuseButton(double saleGalon, int percent) {
        return cutOf(saleGalon, percent) > 0 ? "Kirim alasan, poin dipotong" : "Kirim alasan";
    }

    /** "📥 WAJIB AMBIL GALON KEMBALI (1/2)"; satu saja → tanpa nomor. */
    public static String title(int index, int total) {
        return "📥 WAJIB AMBIL GALON KEMBALI" + (total > 1 ? " (" + index + "/" + total + ")" : "");
    }

    /** Isi pop-up utama. */
    public static String body(String saleName, int saleGalon, int percent, PickupDutyStore.Pickup p) {
        StringBuilder b = new StringBuilder();
        b.append("Pesanan ").append(name(saleName));
        if (saleGalon > 0) b.append(" (").append(saleGalon).append(" galon)");
        b.append(" sudah selesai. Ada galon kembali yang belum diambil, ").append(p.distanceM)
                .append(" m dari sana:\n\n")
                .append(name(p.name)).append(" · ").append(p.galon).append(" galon\n")
                .append("Sekarang di: ").append(sourceLine(p)).append("\n\n")
                .append(p.inRit ? "HP ini wajib mengambilnya di rit ini. " : "HP ini wajib mengambilnya sekarang. ");
        double cut = cutOf(saleGalon, percent);
        if (cut > 0) {
            b.append("Kalau tidak diambil, poin pesanan ").append(name(saleName)).append(" dipotong ")
                    .append(clampPercent(percent)).append("%: dari ").append(saleGalon).append(" jadi ")
                    .append(fmt(leftOf(saleGalon, percent))).append(" (hilang ").append(fmt(cut)).append(" poin).");
        } else {
            b.append("Alasan tidak mengambil dikirim ke admin.");
        }
        return b.toString();
    }

    /** "Antrean kamu" | "Pesanan Terbuka, akan dipindah ke HP ini" | "Antrean HP ZAKY, akan dipindah ke HP ini". */
    public static String sourceLine(PickupDutyStore.Pickup p) {
        if (p.inRit) return "Rit kamu yang sedang jalan";
        if (PickupNearbyLogic.SRC_OPEN.equals(p.source)) return "Pesanan Terbuka, akan dipindah ke HP ini";
        if (PickupNearbyLogic.SRC_OTHER.equals(p.source)) {
            String h = p.holder == null ? "" : p.holder.trim();
            return "Antrean " + (h.isEmpty() ? "HP lain" : h) + ", akan dipindah ke HP ini";
        }
        return "Antrean kamu";
    }

    public static String refuseTitle(PickupDutyStore.Pickup p) {
        return "Kenapa galon kembali " + name(p.name) + " tidak diambil?";
    }

    /** Penjelasan di bawah isian alasan: kenapa dan berapa poin yang hilang. */
    public static String refuseBody(String saleName, int saleGalon, int percent, PickupDutyStore.Pickup p) {
        double cut = cutOf(saleGalon, percent);
        if (cut <= 0) return "Alasan ini dikirim ke admin.";
        return "POIN DIPOTONG " + fmt(cut) + ". Poin pesanan " + name(saleName) + " jadi "
                + fmt(leftOf(saleGalon, percent)) + " dari " + saleGalon + " (" + clampPercent(percent)
                + "%), karena galon kembali " + name(p.name) + " yang jaraknya " + p.distanceM + " m tidak diambil.\n"
                + "Alasan ini dikirim ke admin. Potongannya batal sendiri kalau galonnya kamu selesaikan hari ini, "
                + "dan admin juga bisa membatalkannya.";
    }

    /**
     * Server menolak memindahkan pickup-nya (direbut / butuh persetujuan): kewajibannya gugur.
     *
     * @param cuts menolaknya tadi memotong poin → perlu ditenangkan bahwa poinnya aman
     */
    public static String claimFailed(String pickupName, String serverMessage, boolean cuts) {
        String m = serverMessage == null ? "" : serverMessage.trim();
        if (m.isEmpty()) m = "sudah tidak tersedia.";
        else if (!m.endsWith(".") && !m.endsWith("!")) m += ".";
        return name(pickupName) + " tidak bisa dipindah ke HP ini: " + m
                + " Ini tidak jadi kewajiban kamu" + (cuts ? " dan poin aman." : ".");
    }

    /** Pickup-nya keburu selesai / dibatalkan / dijadwalkan ulang sebelum dijawab. */
    public static String noLongerDuty(String pickupName, boolean cuts) {
        return "Galon kembali " + name(pickupName) + " sudah tidak wajib kamu ambil." + (cuts ? " Poin aman." : "");
    }

    public static String droppedTitle(PickupDutyStore.Why why) {
        return why == PickupDutyStore.Why.LATE || why == PickupDutyStore.Why.UNRECORDED
                ? "Jawaban galon kembali tidak terkirim tepat waktu" : "Galon kembali tidak jadi wajib";
    }

    /** Kabar untuk jawaban "ambil" yang dikirim belakangan dan tidak jadi berlaku. */
    public static String droppedText(PickupDutyStore.Why why, String pickupName, String serverMessage, boolean cuts) {
        switch (why) {
            case REFUSED:
                return claimFailed(pickupName, serverMessage, cuts);
            case GONE:
                return noLongerDuty(pickupName, cuts);
            case LATE:
                return "Jawabanmu untuk galon kembali " + name(pickupName) + " baru sampai sesudah harinya lewat, jadi "
                        + "kartunya tidak masuk ke HP ini. " + (cuts ? "Poin pesanannya bisa dipotong. " : "")
                        + "Kabari admin kalau kemarin tidak ada sinyal.";
            default:
                return "Jawabanmu untuk galon kembali " + name(pickupName) + " tidak tercatat di server. Kabari admin.";
        }
    }

    /** Chip kartu pesanan dari semua pickup dalam radius: yang terdekat, sisanya "+N"; "" bila tak ada. */
    public static String saleChip(List<PickupNearbyLogic.Hit> hits) {
        if (hits == null || hits.isEmpty()) return "";
        PickupNearbyLogic.Hit h = hits.get(0);
        return saleChip(h.cand.name, Math.round(h.distanceM)) + (hits.size() > 1 ? " (+" + (hits.size() - 1) + ")" : "");
    }

    /** Chip di kartu pesanan antar: "📥 Wajib ambil: Pak Budi · 80 m". */
    public static String saleChip(String pickupName, long distanceM) {
        return "📥 Wajib ambil: " + name(pickupName) + " · " + distanceM + " m";
    }

    /** Chip di kartu pickup yang dipilih "Ambil sekarang" tapi belum selesai: "📥 Wajib diambil · 3 poin". */
    public static String promisedChip(double cut) {
        return "📥 Wajib diambil" + (cut > 0 ? " · " + fmt(cut) + " poin" : "");
    }

    /** Baris tambahan di konfirmasi Selesai; "" bila tak ada pickup dalam radius. */
    public static String confirmLine(List<PickupNearbyLogic.Hit> hits, int saleGalon, int percent) {
        if (hits == null || hits.isEmpty()) return "";
        StringBuilder b = new StringBuilder("Sesudah ini wajib ambil galon kembali: ");
        for (int i = 0; i < hits.size(); i++) {
            if (i > 0) b.append("; ");
            b.append(name(hits.get(i).cand.name)).append(", ").append(Math.round(hits.get(i).distanceM)).append(" m");
        }
        b.append('.');
        if (cutOf(saleGalon, percent) > 0) {
            b.append(" Kalau tidak diambil, poin pesanan ini dipotong ").append(clampPercent(percent)).append("%.");
        }
        return b.toString();
    }

    private static String name(String s) {
        return s == null || s.trim().isEmpty() ? "Pelanggan" : s.trim();
    }

    // ------------------------------------------------------------------ kotak keluar

    public static final int SEND_OK = 0;
    /** Tunda pesanan ini saja; yang lain tetap dikirim. */
    public static final int SEND_KEEP = 1;
    /** Jaringan / batas laju: berhenti dulu, semuanya dicoba lagi tick berikutnya. */
    public static final int SEND_STOP = 2;
    /** Ditolak permanen: buang. */
    public static final int SEND_DROP = 3;

    /**
     * Nasib satu laporan dari kode HTTP-nya ({@code 0} = tak sampai ke server). 409 hanya ditunda bila
     * memang "sale_not_synced"; 401 ditunda karena itu soal token HP, bukan isi laporannya.
     */
    public static int verdict(int httpCode, String body) {
        if (httpCode >= 200 && httpCode < 300) return SEND_OK;
        if (httpCode <= 0 || httpCode == 401 || httpCode == 408 || httpCode == 429) return SEND_STOP;
        if (httpCode >= 500) return SEND_KEEP;
        if (httpCode == 409 && "sale_not_synced".equals(code(body))) return SEND_KEEP;
        return SEND_DROP;
    }

    private static String code(String body) {
        try {
            JsonObject o = JsonParser.parseString(body).getAsJsonObject();
            return o.get("code").getAsString();
        } catch (RuntimeException e) {
            return "";
        }
    }

    // ------------------------------------------------------------------ notifikasi admin

    /** Id notifikasi sendiri per pesanan antar supaya kejadian beruntun tak saling menimpa. */
    public static int notifId(String saleUuid) {
        return 0x50000000 | ((saleUuid == null ? 0 : saleUuid.hashCode()) & 0x0FFFFFFF);
    }

    /** Path dashboard dari payload perintah; selain path lokal ("/…") → "" (beranda dashboard). */
    public static String safePath(String path) {
        String p = path == null ? "" : path.trim();
        return p.startsWith("/") && !p.startsWith("//") && !p.contains("\\") ? p : "";
    }
}
