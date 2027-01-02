package com.crowja.damiupos.util;

import com.crowja.damiupos.db.SettingsDao;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Penyimpanan LOKAL 📥 "Galon Kembali Wajib": pertanyaan yang belum terjawab, pickup yang sudah ditanyakan
 * atau dijanjikan hari ini, dan kotak keluar laporan ke server. Tahan aplikasi dimatikan di tengah pop-up.
 *
 * <p>Kuncinya sengaja TIDAK ada di {@code SettingsDao.SHAREABLE_KEYS} (milik perangkat ini saja). Semua
 * akses lewat satu monitor: diisi dari UI, dikirim dari thread latar.
 */
public final class PickupDutyStore {

    static final String KEY_PENDING = "pickup_duty_pending_json";
    static final String KEY_ASKED = "pickup_duty_asked_json";
    static final String KEY_PROMISED = "pickup_duty_promised_json";
    static final String KEY_OUTBOX = "pickup_duty_outbox_json";

    /** Laporan yang tertahan lebih lama dari ini dibuang: keputusan harinya sudah lewat. */
    public static final long EXPIRE_AFTER_MS = 48L * 60L * 60L * 1000L;

    /** Pintu baca/tulis teks kunci-nilai (SettingsDao di aplikasi, peta di memori pada uji JVM). */
    public interface Backing {
        String get(String key, String defaultValue);

        void set(String key, String value);
    }

    /** Satu galon kembali yang wajib diambil (dari server, atau kandidat lokal saat tak ada sinyal). */
    public static final class Pickup {
        public String uuid = "";
        /** _id lokal; 0 = belum ada di HP ini. */
        public long localId;
        public String name = "";
        public int galon;
        public int distanceM;
        /** {@link PickupNearbyLogic#SRC_MINE} / SRC_OPEN / SRC_OTHER. */
        public String source = PickupNearbyLogic.SRC_MINE;
        public String holder = "";
        /** Sudah ada di rit yang sedang berjalan. */
        public boolean inRit;
        /** Potongan & radius yang TERTULIS di pop-up-nya: tak pernah dipotong lebih dari itu walau setelannya lalu naik. */
        public int percent;
        public int radiusM;
    }

    /** Pesanan antar yang baru selesai dan belum tuntas ditanyakan. */
    public static final class Pending {
        public String saleUuid = "";
        public String saleName = "";
        public int saleGalon;
        /** Titik PESANAN (bukan GPS kurir). */
        public double lat;
        public double lng;
        /** Waktu selesai, lokal "yyyy-MM-dd HH:mm:ss". */
        public String doneAt = "";
        /** sync_uuid staf yang menyelesaikan; hanya dia yang ditanya. "" = HP tanpa login staf. */
        public String staffUuid = "";
        /**
         * Pop-up yang SUDAH tampil tapi belum dijawab. Server tak mengirimnya lagi sesudah laporan "tampil",
         * jadi tanpa catatan ini aplikasi yang dimatikan di pop-up akan memotong poin tanpa bisa dijawab.
         */
        public List<Pickup> shown = new ArrayList<>();
    }

    /** Pickup yang dipilih "Ambil sekarang" dan belum selesai (chip di kartu antrean). */
    public static final class Promise {
        public String pickupUuid = "";
        public String saleUuid = "";
        public String day = "";
        /** Poin yang hilang bila tak diambil. */
        public double cut;
    }

    /** Satu laporan untuk POST /api/delivery/pickup-duty/report. */
    public static final class Op {
        public String id = "";
        public String saleUuid = "";
        public String pickupUuid = "";
        public String pickupName = "";
        public String action = "";
        public String reason = "";
        /** Persen & radius yang TAMPIL di pop-up (server memakai yang terkecil dengan setelannya). */
        public int percent;
        public int radiusM;
        /** Poin yang tertulis akan hilang; 0 = tanpa potongan, kabar susulannya pun tak menyebut poin. Tak dikirim. */
        public double cut;
        public String doneAt = "";
        /** Saat diketuk, lokal "yyyy-MM-dd HH:mm:ss". */
        public String at = "";
        public String staffUuid = "";
        public long createdAtMs;

        public static Op of(Pending sale, Pickup p, String action, String reason, int percent, int radiusM,
                            String at, long nowMs) {
            Op o = new Op();
            o.id = UUID.randomUUID().toString();
            o.saleUuid = nz(sale.saleUuid);
            o.pickupUuid = nz(p.uuid);
            o.pickupName = nz(p.name);
            o.action = action;
            o.reason = nz(reason);
            o.percent = percent;
            o.radiusM = radiusM;
            o.doneAt = nz(sale.doneAt);
            o.staffUuid = nz(sale.staffUuid);
            o.at = nz(at);
            o.createdAtMs = nowMs;
            return o;
        }
    }

    /** Balasan server untuk satu laporan. */
    public static final class Reply {
        /** Kode HTTP; 0 = tak sampai ke server. */
        public final int code;
        public final String body;
        /** Status kewajiban di server ("janji", "gugur", "diabaikan", …). */
        public final String status;
        public final String message;
        /** Jawaban "ambil": pickup-nya ada di HP ini di server. false = tak pernah dipindah ke sini. */
        public final boolean claimed;

        public Reply(int code, String body, String status, String message) {
            this(code, body, status, message, true);
        }

        public Reply(int code, String body, String status, String message, boolean claimed) {
            this.claimed = claimed;
            this.code = code;
            this.body = body;
            this.status = nz(status);
            this.message = nz(message);
        }
    }

    public interface Sender {
        Reply send(Op op);
    }

    /** Kenapa jawaban "ambil" yang dikirim belakangan tidak jadi berlaku. */
    public enum Why {
        /** Server menolak memindahkannya (pickup direbut / butuh persetujuan pemiliknya). */
        REFUSED,
        /** Aturan, pesanan, atau pickup-nya sudah tidak ada. */
        GONE,
        /** Baru sampai sesudah harinya lewat: kartunya tak dipindah, kewajibannya tetap tercatat. */
        LATE,
        /** Ditolak permanen atau terlalu lama tertahan di HP. */
        UNRECORDED
    }

    /** Jawaban "ambil" yang tidak jadi berlaku, untuk dikabarkan ke kurir. */
    public static final class Dropped {
        public final Op op;
        public final Why why;
        public final String message;

        Dropped(Op op, Why why, String message) {
            this.op = op;
            this.why = why;
            this.message = message;
        }
    }

    private static final Object LOCK = new Object();
    private static final Object FLUSH_LOCK = new Object();
    private static final Gson GSON = new Gson();

    private final Backing settings;

    public PickupDutyStore(final SettingsDao dao) {
        this(new Backing() {
            @Override
            public String get(String key, String defaultValue) {
                return dao.get(key, defaultValue);
            }

            @Override
            public void set(String key, String value) {
                dao.set(key, value);
            }
        });
    }

    public PickupDutyStore(Backing settings) {
        this.settings = settings;
    }

    // ------------------------------------------------------------------- belum terjawab

    /** Catat pesanan yang baru selesai; pesanan yang sama tak dicatat dua kali. */
    public void addPending(Pending p) {
        if (p == null || nz(p.saleUuid).isEmpty() || PickupDutyLogic.dayOf(p.doneAt).isEmpty()) return;
        synchronized (LOCK) {
            List<Pending> all = readPending();
            if (find(all, p.saleUuid) != null) return;
            all.add(p);
            write(KEY_PENDING, all);
        }
    }

    /**
     * Yang harus ditanyakan ke {@code staffUuid} hari ini, urut selesainya. Yang harinya sudah lewat dibuang.
     *
     * @param today "yyyy-MM-dd" lokal
     */
    public List<Pending> pendingFor(String staffUuid, String today) {
        synchronized (LOCK) {
            List<Pending> all = readPending();
            List<Pending> keep = new ArrayList<>();
            List<Pending> mine = new ArrayList<>();
            for (Pending p : all) {
                if (PickupDutyLogic.dayOf(p.doneAt).compareTo(today) < 0) continue;
                keep.add(p);
                if (p.staffUuid.equals(nz(staffUuid))) mine.add(p);
            }
            if (keep.size() != all.size()) write(KEY_PENDING, keep);
            return mine;
        }
    }

    /**
     * Yang ditanyakan untuk satu pesanan: pop-up yang sudah tampil tapi belum dijawab dulu (server tak
     * mengirimnya lagi), lalu hasil pemeriksaan {@code found} yang belum pernah ditanyakan hari ini.
     */
    public List<Pickup> questions(String saleUuid, List<Pickup> found, String today) {
        synchronized (LOCK) {
            Pending p = find(readPending(), saleUuid);
            List<Pickup> out = new ArrayList<>();
            if (p == null) return out;
            out.addAll(p.shown);
            for (Pickup f : found) {
                if (find(p, f.uuid) == null && !isAsked(f.uuid, today)) out.add(f);
            }
            return out;
        }
    }

    /**
     * Pop-up {@code pickup} tampil di layar → laporan "tampil" masuk kotak keluar. Sekali per pop-up: yang
     * ditampilkan lagi sesudah aplikasi dimatikan tidak dilaporkan ulang.
     *
     * @return true bila laporannya baru dicatat
     */
    public boolean shown(Op tampil, Pickup pickup) {
        synchronized (LOCK) {
            Pending p = find(readPending(), tampil.saleUuid);
            if (p == null || find(p, pickup.uuid) != null) return false;
            enqueue(tampil);
            markShown(tampil.saleUuid, pickup);
            return true;
        }
    }

    /** Jawaban kurir: laporannya masuk kotak keluar, "ambil" jadi kewajiban yang ditandai di antrean, dan tak ditanyakan lagi. */
    public void answer(Op op, String today) {
        synchronized (LOCK) {
            enqueue(op);
            if (PickupDutyLogic.ACTION_TAKE.equals(op.action)) promise(op.pickupUuid, op.saleUuid, op.cut, today);
            else unpromise(op.pickupUuid);
            markAnswered(op.saleUuid, op.pickupUuid, today);
        }
    }

    /** Pesanannya sudah tak ada di HP ini (dibatalkan): tak ada lagi yang dipertaruhkan. */
    public void dropPending(String saleUuid) {
        synchronized (LOCK) {
            List<Pending> all = readPending();
            if (all.remove(find(all, saleUuid))) write(KEY_PENDING, all);
        }
    }

    /** Pop-up benar-benar tampil di layar (belum tentu dijawab). */
    public void markShown(String saleUuid, Pickup pickup) {
        synchronized (LOCK) {
            List<Pending> all = readPending();
            Pending p = find(all, saleUuid);
            if (p == null || nz(pickup.uuid).isEmpty() || find(p, pickup.uuid) != null) return;
            p.shown.add(pickup);
            write(KEY_PENDING, all);
        }
    }

    /** Kurir menjawab (ambil / tolak), atau kewajibannya gugur: pickup ini tak ditanyakan lagi hari ini. */
    public void markAnswered(String saleUuid, String pickupUuid, String today) {
        synchronized (LOCK) {
            List<Pending> all = readPending();
            Pending p = find(all, saleUuid);
            Pickup s = p != null ? find(p, pickupUuid) : null;
            if (s != null) {
                p.shown.remove(s);
                write(KEY_PENDING, all);
            }
            if (nz(pickupUuid).isEmpty() || isAsked(pickupUuid, today)) return;
            List<Promise> asked = today(KEY_ASKED, today);
            Promise a = new Promise();
            a.pickupUuid = pickupUuid;
            a.saleUuid = nz(saleUuid);
            a.day = today;
            asked.add(a);
            write(KEY_ASKED, asked);
        }
    }

    /**
     * Selesai bertanya untuk satu pesanan. Dibuang hanya sesudah pemeriksaan ke SERVER berhasil dan semua
     * pop-up-nya terjawab: saat tak ada sinyal HP hanya tahu pickup lokal, sisanya ditanyakan begitu
     * tersambung lagi di hari yang sama (mematikan data bukan jalan keluar).
     *
     * @return true bila pesanannya sudah tuntas
     */
    public boolean finishPending(String saleUuid, boolean serverChecked) {
        synchronized (LOCK) {
            List<Pending> all = readPending();
            Pending p = find(all, saleUuid);
            if (p == null) return true;
            if (!serverChecked || !p.shown.isEmpty()) return false;
            all.remove(p);
            write(KEY_PENDING, all);
            return true;
        }
    }

    /** Aturannya dimatikan untuk HP ini: tak ada lagi yang perlu ditanyakan. */
    public void clearPending() {
        synchronized (LOCK) {
            if (!readPending().isEmpty()) write(KEY_PENDING, new ArrayList<Pending>());
        }
    }

    // ------------------------------------------------------------------- sudah ditanya / dijanjikan hari ini

    /** Satu pickup ditanyakan sekali per HP per hari, walau dekat dengan beberapa pesanan. */
    public boolean isAsked(String pickupUuid, String today) {
        synchronized (LOCK) {
            for (Promise a : today(KEY_ASKED, today)) if (a.pickupUuid.equals(pickupUuid)) return true;
            return false;
        }
    }

    public void promise(String pickupUuid, String saleUuid, double cut, String today) {
        if (nz(pickupUuid).isEmpty()) return;
        synchronized (LOCK) {
            List<Promise> all = today(KEY_PROMISED, today);
            removePromise(all, pickupUuid);
            Promise p = new Promise();
            p.pickupUuid = pickupUuid;
            p.saleUuid = nz(saleUuid);
            p.day = today;
            p.cut = cut;
            all.add(p);
            write(KEY_PROMISED, all);
        }
    }

    public void unpromise(String pickupUuid) {
        synchronized (LOCK) {
            List<Promise> all = read(KEY_PROMISED, Promise.class);
            if (removePromise(all, pickupUuid)) write(KEY_PROMISED, all);
        }
    }

    public List<Promise> promisedToday(String today) {
        synchronized (LOCK) {
            return today(KEY_PROMISED, today);
        }
    }

    // ------------------------------------------------------------------- kotak keluar

    public void enqueue(Op op) {
        synchronized (LOCK) {
            List<Op> box = read(KEY_OUTBOX, Op.class);
            box.add(op);
            write(KEY_OUTBOX, box);
        }
    }

    public List<Op> outbox() {
        synchronized (LOCK) {
            return read(KEY_OUTBOX, Op.class);
        }
    }

    /**
     * Kirim kotak keluar sesuai urutan ketukan (panggil di thread latar, SESUDAH sinkron supaya pesanannya
     * sudah ada di server). Laporan yang ditunda ikut menahan laporan berikutnya dari pesanan yang sama,
     * jadi "ambil" tak pernah mendahului "tampil"-nya. Aman dipanggil dua thread: yang kedua menunggu.
     *
     * @return jawaban "ambil" yang tidak jadi berlaku, untuk dikabarkan ke kurir
     */
    public List<Dropped> flush(Sender sender, long nowMs) {
        List<Dropped> out = new ArrayList<>();
        synchronized (FLUSH_LOCK) {
            List<String> held = new ArrayList<>();
            for (Op op : outbox()) {
                if (nowMs - op.createdAtMs > EXPIRE_AFTER_MS) {
                    remove(op.id);
                    if (PickupDutyLogic.ACTION_TAKE.equals(op.action)) {
                        unpromise(op.pickupUuid);
                        out.add(new Dropped(op, Why.UNRECORDED, ""));
                    }
                    continue;
                }
                if (held.contains(op.saleUuid)) continue;
                Reply r = sender.send(op);   // di luar LOCK: jaringan tak boleh menahan UI
                int v = PickupDutyLogic.verdict(r.code, r.body);
                if (v == PickupDutyLogic.SEND_STOP) break;
                if (v == PickupDutyLogic.SEND_KEEP) {
                    held.add(op.saleUuid);
                    continue;
                }
                remove(op.id);
                if (!PickupDutyLogic.ACTION_TAKE.equals(op.action)) continue;
                // Ditolak permanen / gugur / aturannya sudah mati → bukan kewajiban lagi, chip-nya hilang.
                Why why = v == PickupDutyLogic.SEND_DROP ? Why.UNRECORDED
                        : "gugur".equals(r.status) ? Why.REFUSED
                        : "diabaikan".equals(r.status) ? Why.GONE
                        : !r.claimed && ("janji".equals(r.status) || "lewat".equals(r.status)) ? Why.LATE : null;
                if (why != null) {
                    unpromise(op.pickupUuid);
                    out.add(new Dropped(op, why, r.message));
                }
            }
        }
        return out;
    }

    private void remove(String opId) {
        synchronized (LOCK) {
            List<Op> box = read(KEY_OUTBOX, Op.class);
            for (int i = 0; i < box.size(); i++) {
                if (box.get(i).id.equals(opId)) {
                    box.remove(i);
                    write(KEY_OUTBOX, box);
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------- bantu

    private List<Pending> readPending() {
        List<Pending> all = read(KEY_PENDING, Pending.class);
        for (Pending p : all) if (p.shown == null) p.shown = new ArrayList<>();
        return all;
    }

    /** Isi kunci per-hari; catatan hari lain dianggap tak ada (terhapus saat penulisan berikutnya). */
    private List<Promise> today(String key, String today) {
        List<Promise> out = new ArrayList<>();
        for (Promise p : read(key, Promise.class)) if (p.day.equals(today)) out.add(p);
        return out;
    }

    private static Pending find(List<Pending> all, String saleUuid) {
        for (Pending p : all) if (p.saleUuid.equals(saleUuid)) return p;
        return null;
    }

    private static Pickup find(Pending p, String pickupUuid) {
        for (Pickup s : p.shown) if (s.uuid.equals(pickupUuid)) return s;
        return null;
    }

    private static boolean removePromise(List<Promise> all, String pickupUuid) {
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).pickupUuid.equals(pickupUuid)) {
                all.remove(i);
                return true;
            }
        }
        return false;
    }

    /** Toleran: teks rusak → kosong; satu baris rusak tak membuang yang lain. */
    private <T> List<T> read(String key, Class<T> type) {
        List<T> out = new ArrayList<>();
        String json = settings.get(key, "");
        if (json == null || json.trim().isEmpty()) return out;
        try {
            JsonArray arr = JsonParser.parseString(json).getAsJsonArray();
            for (JsonElement e : arr) {
                try {
                    T v = GSON.fromJson(e, type);
                    if (v != null) out.add(v);
                } catch (RuntimeException ignored) {
                }
            }
        } catch (RuntimeException ignored) {
        }
        return out;
    }

    private void write(String key, List<?> rows) {
        settings.set(key, rows.isEmpty() ? "" : GSON.toJson(rows));
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
