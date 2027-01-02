package com.crowja.damiupos;

import android.app.ProgressDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.db.TransactionDao;
import com.crowja.damiupos.model.Transaction;
import com.crowja.damiupos.sync.LocationReporter;
import com.crowja.damiupos.sync.PickupDutySync;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncEngine;
import com.crowja.damiupos.sync.SyncScheduler;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.util.PickupDutyLogic;
import com.crowja.damiupos.util.PickupDutyStore;
import com.crowja.damiupos.util.PickupDutyStore.Op;
import com.crowja.damiupos.util.PickupDutyStore.Pending;
import com.crowja.damiupos.util.PickupDutyStore.Pickup;
import com.crowja.damiupos.util.PickupDutyStore.Reply;
import com.crowja.damiupos.util.PickupNearbyLogic;
import com.crowja.damiupos.util.PickupNearbyLogic.Candidate;
import com.crowja.damiupos.util.PickupNearbyLogic.Hit;
import com.crowja.damiupos.util.ThemeColors;
import com.crowja.damiupos.util.Ts;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 📥 Pop-up "Galon Kembali Wajib" sesudah pesanan antar selesai: pemeriksaan ke server (jatuh ke antrean
 * lokal bila tak ada sinyal), pop-up yang tak bisa ditutup, lalu jawaban kurir. Data dan pengirimannya ada
 * di {@link PickupDutyStore} dan {@code sync/PickupDutySync}; teksnya di {@code util/PickupDutyLogic}.
 *
 * <p>Satu {@link Session} untuk seluruh aplikasi, menempel ke layar yang memanggil {@link #maybeShow}. Layar
 * lain yang tampil mengambil alihnya, dan layar yang ditutup melepasnya: yang belum terjawab tetap di
 * penyimpanan dan ditanyakan lagi oleh layar berikutnya. Semua keadaan di sini hanya disentuh di thread UI.
 */
public final class PickupDutyGate {

    private PickupDutyGate() {}

    /** Layar yang menampung pop-up. */
    public interface Host {
        /**
         * Pemeriksaan dan semua pop-up selesai (juga bila ternyata tak ada yang ditanyakan).
         *
         * @param answered ada pop-up yang dijawab → chip kartu dan antrean perlu dimuat ulang
         * @param takeNow  pickup yang dipilih "📥 Ambil sekarang", sudah milik HP ini (barisnya mungkin belum
         *                 tersinkron); null = tak ada
         */
        void onPickupDutyDone(boolean answered, @Nullable Pickup takeNow);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** Jeda antar pemeriksaan "layar sudah bebas"; dua kali berturut-turut baru dianggap bebas. */
    private static final long TICK_MS = 300L;
    /** Tanpa sinyal: server baru dicoba lagi sesudah ini, bukan di tiap buka layar. */
    private static final long RETRY_MS = 60_000L;

    @Nullable
    private static Session session;
    /** uuid pesanan → kapan boleh diperiksa lagi (pemeriksaan terakhir gagal). */
    private static final Map<String, Long> RETRY_AT = new HashMap<>();
    /** Alasan yang sedang diketik, supaya tak hilang saat layarnya dibuat ulang. */
    private static String draftPickup = "";
    private static String draftText = "";

    /** Sedang memeriksa atau pop-up tampil → navigasi terpandu jangan lanjut ke titik berikutnya dulu. */
    public static boolean busy() {
        return session != null;
    }

    /** Dari beranda: "📥 Ambil sekarang" dibuka di Antrian Delivery. */
    public static void maybeShow(AppCompatActivity a) {
        final Context app = a.getApplicationContext();
        maybeShow(a, (answered, p) -> {
            if (p == null) return;
            app.startActivity(PickupNearbyMonitor.ambilIntent(app, new Candidate(p.uuid, p.localId, p.name,
                            p.galon, 0, 0, p.source, p.holder, ""), false)
                    .putExtra(DeliveryQueueActivity.EXTRA_NEARBY_PICKUP_CLAIMED, true));
        });
    }

    /**
     * Tampilkan pop-up bila staf yang sedang login punya pesanan selesai yang belum tuntas ditanyakan.
     * Aman dipanggil berkali-kali (onResume, sesudah Selesai, sesudah sinkron).
     */
    public static void maybeShow(AppCompatActivity a, Host host) {
        if (a.isFinishing() || a.isDestroyed()) return;
        try {
            Session s = session;
            Pickup chosen = null;
            if (s != null) {
                if (s.a == a) {
                    s.recheck();
                    return;
                }
                if (s.claiming) {   // jawabannya sedang dikirim; layar ini melanjutkan begitu selesai
                    s.nextActivity = a;
                    s.nextHost = host;
                    return;
                }
                chosen = s.takeNow;   // dipilih di layar lama, pop-up berikutnya belum terjawab
                s.release();
            }
            Session n = new Session(a, host);
            if (n.nextSale() == null) {
                if (chosen != null) host.onPickupDutyDone(true, chosen);
                return;
            }
            n.takeNow = chosen;
            session = n;
            a.getLifecycle().addObserver(n);
            n.go();
        } catch (RuntimeException e) {
            // Selesai-nya sudah tersimpan; gangguan di sini tak boleh menjatuhkan layar antrean.
            android.util.Log.w("PickupDutyGate", "pop-up galon kembali wajib gagal", e);
            if (session != null) session.release();
        }
    }

    // ================================================================== kandidat lokal (tanpa jaringan)

    /**
     * Galon kembali di HP ini (Antrean Saya + Pesanan Terbuka) yang bisa diwajibkan dan belum ditanyakan hari
     * ini. Aturannya sama dengan PickupDuties::nearby di web; pengecualian yang butuh data server dinilai
     * server saat laporannya sampai.
     */
    static List<Candidate> candidates(TransactionDao dao, PickupDutyStore store, List<Transaction> queue) {
        List<Candidate> out = new ArrayList<>();
        String today = today();
        long now = System.currentTimeMillis();
        for (Transaction t : queue) {
            if (t == null || !Transaction.TYPE_KEMBALI.equals(t.getType())) continue;
            if (t.hasPendingVoidRequest() || t.isBeforeNotBefore(now)) continue;
            String uuid = dao.getSyncUuidById(t.getId());
            if (uuid == null || uuid.isEmpty() || store.isAsked(uuid, today)) continue;
            Candidate c = PickupNearbyLogic.localCandidate(t.getId(), uuid, t.getType(), t.getCatatan(),
                    t.getJumlahGalon(), DeliveryPlanner.lat(t), DeliveryPlanner.lng(t), t.isOpenDispatch(), false,
                    t.getCustomerName());
            if (c != null) out.add(c);
        }
        return out;
    }

    private static String nowLocal() {
        return Ts.local(DatabaseHelper.nowIso());
    }

    static String today() {
        return PickupDutyLogic.dayOf(nowLocal());
    }

    // ================================================================== sesi

    private static final class Session implements LifecycleEventObserver {
        /** null = layarnya sudah ditutup; yang masih berjalan di latar hanya mencatat hasilnya. */
        @Nullable
        private AppCompatActivity a;
        private Host host;
        private final Context app;
        private final SyncSettings cfg;
        private final TransactionDao dao;
        private final PickupDutyStore store;
        private final String staff;
        private final String day;

        /** Pesanan yang sudah dibereskan di sesi ini (yang offline tetap tersimpan, tak ditanya berulang). */
        private final Set<String> handled = new HashSet<>();
        private Pending sale;
        private String saleName = "";
        private int saleGalon;
        /** Yang belum dijawab untuk {@link #sale}; yang pertama = yang tampil. */
        private final List<Pickup> asks = new ArrayList<>();
        private int asked;
        private boolean serverChecked;
        private boolean offline;

        private boolean checking;
        private boolean claiming;
        private boolean answered;
        private Pickup takeNow;

        private AlertDialog main;
        private AlertDialog refusal;
        private AlertDialog notice;
        private ProgressDialog progress;
        private TextView status;
        private final List<Button> buttons = new ArrayList<>();
        private int freeTicks;

        private AppCompatActivity nextActivity;
        private Host nextHost;

        private final Runnable tick = this::tick;

        Session(AppCompatActivity a, Host host) {
            this.a = a;
            this.host = host;
            this.app = a.getApplicationContext();
            DatabaseHelper db = DatabaseHelper.getInstance(app);
            SettingsDao settings = new SettingsDao(db);
            this.cfg = new SyncSettings(settings);
            this.dao = new TransactionDao(db);
            this.store = new PickupDutyStore(settings);
            this.staff = currentStaff();
            this.day = today();
        }

        private String currentStaff() {
            String s = LocationReporter.currentStaffUuid(app);
            return s != null ? s : "";
        }

        /** Aturannya masih menyala, stafnya masih sama, dan harinya belum berganti? */
        private boolean valid() {
            return cfg.isEnrolled() && cfg.isPickupDutyEnabled() && staff.equals(currentStaff()) && day.equals(today());
        }

        @Nullable
        private Pending nextSale() {
            if (!valid()) return null;
            long now = System.currentTimeMillis();
            List<Pending> all = store.pendingFor(staff, day);
            if (all.isEmpty()) RETRY_AT.clear();
            for (Pending p : all) {
                if (handled.contains(p.saleUuid) || !PickupDutyLogic.due(p, RETRY_AT.get(p.saleUuid), now)) continue;
                if (dao.getIdBySyncUuid(p.saleUuid) <= 0) {
                    store.dropPending(p.saleUuid);
                    continue;
                }
                return p;
            }
            return null;
        }

        // ------------------------------------------------------------- putaran

        @Override
        public void onStateChanged(@NonNull LifecycleOwner source, @NonNull Lifecycle.Event event) {
            if (event == Lifecycle.Event.ON_RESUME) {
                recheck();
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                MAIN.removeCallbacks(tick);
            } else if (event == Lifecycle.Event.ON_DESTROY) {
                release();
            }
        }

        private boolean resumed() {
            return a != null && !a.isFinishing() && a.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED);
        }

        private void go() {
            freeTicks = 0;
            MAIN.removeCallbacks(tick);
            MAIN.postDelayed(tick, TICK_MS);
        }

        /** Layar kembali / sinkron baru masuk: pop-up yang sedang tampil masih berlaku? */
        private void recheck() {
            if (a == null || claiming) return;
            if (main != null) {
                if (!valid()) finish();
                else if (gone(asks.get(0), true)) skipGone();
                else if (cfg.getPickupDutyCutPercent() < asks.get(0).percent) {
                    // Potongannya baru diturunkan di web → pop-up yang sama dengan angka barunya.
                    PickupDutyLogic.capPercent(asks, cfg.getPickupDutyCutPercent());
                    dismissMain();
                    go();
                }
            } else if (notice == null) {
                go();
            }
        }

        /**
         * Menunggu layar bebas: tak ada dialog lain (koreksi galon, pesan admin, izin), tak sedang di WhatsApp
         * atau kamera. Fokus sesaat di antara dua dialog beruntun tak dihitung.
         */
        private void tick() {
            if (!resumed() || main != null || notice != null) return;   // dilanjutkan ON_RESUME / tombolnya
            freeTicks = a.hasWindowFocus() ? freeTicks + 1 : 0;
            if (checking) {
                if (freeTicks >= 2 && progress == null
                        && PickupDutyLogic.justFinished(sale.doneAt, System.currentTimeMillis())) {
                    showProgress();
                }
            } else {
                step(freeTicks >= 2);
            }
            if (a != null && main == null && notice == null) MAIN.postDelayed(tick, TICK_MS);
        }

        private void step(boolean screenFree) {
            if (!asks.isEmpty()) {
                if (!screenFree) return;
                if (!valid()) {
                    finish();
                    return;
                }
                while (!asks.isEmpty() && gone(asks.get(0), wasShown(asks.get(0)))) {
                    store.markAnswered(sale.saleUuid, asks.remove(0).uuid, day);
                    asked++;
                }
                if (!asks.isEmpty()) {
                    showMain(asks.get(0));
                    return;
                }
            }
            if (sale != null) {
                store.finishPending(sale.saleUuid, serverChecked);
                handled.add(sale.saleUuid);
                sale = null;
            }
            Pending p = nextSale();
            if (p == null) finish();
            else check(p);
        }

        private void showProgress() {
            progress = new ProgressDialog(a);
            progress.setMessage(PickupDutyLogic.MSG_CHECKING);
            progress.setCancelable(false);
            progress.show();
        }

        private void dismissProgress() {
            if (progress != null) progress.dismiss();
            progress = null;
        }

        // ------------------------------------------------------------- pemeriksaan

        private void check(final Pending p) {
            sale = p;
            asks.clear();
            asked = 0;
            checking = true;
            final boolean tryServer = !offline;
            new Thread(() -> {
                int unsynced = -1;
                try {
                    unsynced = dao.unsyncedGalon(p.saleUuid);   // SEBELUM bertanya: sinkron bisa selesai di tengahnya
                } catch (RuntimeException e) {
                    android.util.Log.w("PickupDutyGate", "galon pesanan gagal dibaca", e);
                }
                PickupDutyLogic.Nearby n = null;
                if (tryServer) {
                    // null: tak ada sinyal / server bermasalah → yang diketahui HP saja, sisanya menyusul
                    n = PickupDutyLogic.limited(() -> PickupDutyLogic.parseNearby(new SyncApi(cfg).pickupDutyNearby(
                            new JSONObject().put("sale_uuid", p.saleUuid).put("lat", p.lat).put("lng", p.lng)
                                    .put("done_at", p.doneAt), p.staffUuid).toString()), SyncApi.PICKUP_DUTY_TIMEOUT_SEC * 1000L + 500L);
                }
                List<Pickup> found = new ArrayList<>();
                try {
                    found = n != null ? localize(n, unsynced) : local(p);
                } catch (RuntimeException e) {
                    android.util.Log.w("PickupDutyGate", "kandidat galon kembali gagal dibaca", e);
                }
                final PickupDutyLogic.Nearby fn = n;
                final List<Pickup> ff = found;
                final int galon = PickupDutyLogic.saleGalon(unsynced, n != null ? n.saleGalon : -1, p.saleGalon);
                MAIN.post(() -> onChecked(p, fn, ff, galon));
            }, "pickup-duty").start();
        }

        /** Lengkapi jawaban server dengan keadaan di HP ini (id lokal, sudah di rit atau belum). */
        private List<Pickup> localize(PickupDutyLogic.Nearby n, int unsynced) {
            Set<Long> rit = new SettingsDao(DatabaseHelper.getInstance(app)).getDeliveryRunningTrxIds();
            for (Pickup p : n.pickups) {
                p.localId = Math.max(0L, dao.getIdBySyncUuid(p.uuid));
                if (p.localId > 0) p.inRit = rit.contains(p.localId);
                p.percent = PickupDutyLogic.shownPercent(n, unsynced);
                p.radiusM = n.radiusM;
            }
            return n.pickups;
        }

        private List<Pickup> local(Pending p) {
            Set<Long> rit = new SettingsDao(DatabaseHelper.getInstance(app)).getDeliveryRunningTrxIds();
            List<Transaction> queue = new ArrayList<>();
            for (Transaction t : dao.getDeliveryQueue()) {
                if (PickupDutyLogic.queuedBefore(t.getDeliveryQueuedAt(), p.doneAt)) queue.add(t);
            }
            int radius = cfg.getPickupDutyRadiusM();
            int percent = cfg.getPickupDutyCutPercent();
            List<Pickup> out = new ArrayList<>();
            for (Hit h : PickupDutyLogic.within(candidates(dao, store, queue), p.lat, p.lng, radius,
                    PickupDutyLogic.MAX_PER_SALE)) {
                Pickup u = PickupDutyLogic.toPickup(h, rit.contains(h.cand.localId));
                u.percent = percent;
                u.radiusM = radius;
                out.add(u);
            }
            return out;
        }

        private void onChecked(Pending p, @Nullable PickupDutyLogic.Nearby n, List<Pickup> found, int galon) {
            if (a == null) return;   // layarnya ditutup; diperiksa lagi oleh layar berikutnya
            checking = false;
            dismissProgress();
            serverChecked = n != null;
            offline = n == null;
            if (n != null && !n.enabled) {
                store.clearPending();   // tak ada lagi yang tertunda → putaran berikutnya menutup sendiri
            } else {
                if (offline) RETRY_AT.put(p.saleUuid, System.currentTimeMillis() + RETRY_MS);
                else RETRY_AT.remove(p.saleUuid);
                saleName = n != null && !n.saleName.isEmpty() ? n.saleName : p.saleName;
                saleGalon = galon;
                // Setelan dari server lebih baru dari /api/me terakhir: chip, konfirmasi, dan pop-up sebut angka yang sama.
                if (n != null) cfg.setPickupDutyRule(PickupDutyLogic.parseRule(true, n.radiusM, n.percent));
                asks.addAll(store.questions(p.saleUuid, found, day));
                PickupDutyLogic.capPercent(asks, cfg.getPickupDutyCutPercent());
            }
            if (resumed()) go();
        }

        private boolean wasShown(Pickup p) {
            for (Pickup s : sale.shown) if (s.uuid.equals(p.uuid)) return true;
            return false;
        }

        /**
         * Pickup-nya keburu beres? Yang pop-up-nya SUDAH tampil hanya bila benar-benar selesai: kewajibannya
         * sudah tercatat di server, dan ditunda / dipindah belum tentu membatalkannya (server yang menilai).
         */
        private boolean gone(Pickup p, boolean shown) {
            long id = dao.getIdBySyncUuid(p.uuid);
            if (id <= 0) return !shown && p.localId > 0;   // tadi ada di HP ini, sudah ditarik lagi
            Transaction t = dao.getById(id);
            String st = t != null ? t.getDeliveryStatus() : null;
            if (st == null || Transaction.DELIVERY_PENDING.equals(st)) return false;
            return !shown || Transaction.DELIVERY_DONE.equals(st);
        }

        private void skipGone() {
            Pickup p = asks.get(0);
            toast(PickupDutyLogic.noLongerDuty(p.name, cut(p) > 0));
            store.markAnswered(sale.saleUuid, p.uuid, day);
            next(p);
        }

        // ------------------------------------------------------------- pop-up utama

        private void showMain(final Pickup p) {
            LinearLayout box = box();
            box.addView(text(PickupDutyLogic.body(saleName, saleGalon, p.percent, p), 15f, 0xFF212121));
            status = text("", 14f, 0xFFB71C1C);
            status.setVisibility(View.GONE);
            box.addView(status);
            buttons.clear();
            if (p.inRit) {
                addButton(box, PickupDutyLogic.BTN_IN_RIT, ThemeColors.primary(a), v -> take(p, false));
            } else {
                addButton(box, PickupDutyLogic.BTN_TAKE_NOW, ThemeColors.primary(a), v -> take(p, true));
            }
            addButton(box, PickupDutyLogic.BTN_REFUSE, 0xFFB71C1C, v -> showRefusal(p));
            box.addView(text(PickupDutyLogic.notHome(cut(p) > 0, p.inRit), 12f, 0xFF455A64));

            final AlertDialog d = new AlertDialog.Builder(a)
                    .setTitle(PickupDutyLogic.title(asked + 1, asked + asks.size()))
                    .setView(scroll(box))
                    .setCancelable(false)
                    .create();
            // Baru dilaporkan "tampil" setelah jendelanya benar-benar ada: tanpa itu poin tak boleh terpotong.
            d.setOnShowListener(x -> {
                if (a == null || main != d) return;
                if (store.shown(op(p, PickupDutyLogic.ACTION_SHOWN, ""), p)) SyncScheduler.syncNow(app);
            });
            main = d;
            d.show();
        }

        private Op op(Pickup p, String action, String reason) {
            Op o = Op.of(sale, p, action, reason, p.percent, p.radiusM, nowLocal(), System.currentTimeMillis());
            o.cut = cut(p);
            return o;
        }

        private double cut(Pickup p) {
            return PickupDutyLogic.cutOf(saleGalon, p.percent);
        }

        /** Masih boleh dijawab? Sejak pop-up-nya tampil aturannya bisa mati, harinya berganti, atau pickup-nya selesai. */
        private boolean answerable(Pickup p) {
            if (a == null || claiming || main == null || asks.isEmpty() || asks.get(0) != p) return false;
            if (!valid()) {
                toast(PickupDutyLogic.MSG_EXPIRED);
                finish();
                return false;
            }
            if (gone(p, true)) {
                skipGone();
                return false;
            }
            return true;
        }

        private void take(final Pickup p, final boolean now) {
            if (!answerable(p)) return;
            final Op op = op(p, PickupDutyLogic.ACTION_TAKE, "");
            if (DeliveryQueueActivity.findQueuedMine(dao, p.uuid) != null) {
                store.answer(op, day);
                SyncScheduler.syncNow(app);
                taken(p, now);
                return;
            }
            // Masih Pesanan Terbuka / antrean HP lain: server memindahkannya dulu.
            claiming = true;
            for (Button b : buttons) b.setEnabled(false);
            say(PickupDutyLogic.MSG_CLAIMING);
            new Thread(() -> {
                final Reply r = claim(op);
                MAIN.post(() -> onClaimed(p, op, now, r));
            }, "pickup-duty").start();
        }

        /**
         * Thread latar. Kotak keluar tak dikirim dulu: isinya bisa banyak, dan server membuka kewajibannya sendiri
         * bila "ambil" datang sebelum "tampil".
         */
        private Reply claim(Op op) {
            try {
                SyncApi api = new SyncApi(cfg);
                Reply r = PickupDutyLogic.claim(() -> PickupDutySync.send(api, op, PickupDutyLogic.CLAIM_CALL_SEC),
                        () -> new SyncEngine(app).sync(), PickupDutyLogic.CLAIM_LIMIT_MS);
                if (PickupDutyLogic.takeOutcome(r) == PickupDutyLogic.Take.OURS) {
                    long id = dao.getIdBySyncUuid(op.pickupUuid);
                    if (id > 0) dao.markClaimedLocally(id, cfg.getDeviceUuid());
                }
                return r;
            } catch (Throwable e) {
                return new Reply(0, "", "", "");
            }
        }

        /** Hasilnya selalu dicatat, juga bila layarnya sudah ditutup selagi menunggu. */
        private void onClaimed(Pickup p, Op op, boolean now, Reply r) {
            claiming = false;
            PickupDutyLogic.Take got = PickupDutyLogic.takeOutcome(r);
            boolean unsent = got == PickupDutyLogic.Take.UNSENT;
            if (got == PickupDutyLogic.Take.OURS) {
                store.promise(p.uuid, op.saleUuid, op.cut, day);
                store.markAnswered(op.saleUuid, p.uuid, day);
            } else if (!unsent) {
                store.unpromise(p.uuid);
                store.markAnswered(op.saleUuid, p.uuid, day);
            } else {
                // Jawabannya tetap sah: laporannya menyusul, pemindahannya ikut saat terkirim.
                store.answer(op, day);
            }
            SyncScheduler.syncNow(app);

            if (a == null || nextActivity != null) {
                AppCompatActivity na = nextActivity;
                Host nh = nextHost;
                // Layarnya sudah pergi: kabarnya tetap harus sampai.
                if (got == PickupDutyLogic.Take.OURS) openNext(p, now);
                else toast(unsent ? PickupDutyLogic.savedOffline(p.name)
                        : got == PickupDutyLogic.Take.LOST ? PickupDutyLogic.claimFailed(p.name, r.message, op.cut > 0)
                        : PickupDutyLogic.noLongerDuty(p.name, op.cut > 0));
                Pickup t = takeNow;
                release();
                if (na == null || na.isFinishing() || na.isDestroyed()) return;
                maybeShow(na, nh);
                if (session == null) nh.onPickupDutyDone(true, t);
                else session.takeNow = t;
            } else if (unsent) {
                showNotice(p, PickupDutyLogic.savedOffline(p.name));
            } else if (got == PickupDutyLogic.Take.LOST) {
                showNotice(p, PickupDutyLogic.claimFailed(p.name, r.message, op.cut > 0));
            } else if (got == PickupDutyLogic.Take.FREE) {
                toast(PickupDutyLogic.noLongerDuty(p.name, op.cut > 0));
                next(p);
            } else {
                taken(p, now);
            }
        }

        private void taken(Pickup p, boolean now) {
            openNext(p, now);
            next(p);
        }

        /** Alurnya baru dibuka sesudah semua pop-up terjawab; "sekarang" yang berikutnya menunggu di antrean. */
        private void openNext(Pickup p, boolean now) {
            if (!now) return;
            if (takeNow == null) takeNow = p;
            else toast(PickupDutyLogic.alsoWaiting(p.name));
        }

        private void showNotice(final Pickup p, String msg) {
            dismissMain();
            final AlertDialog d = new AlertDialog.Builder(a).setMessage(msg).setPositiveButton("OK", null).create();
            d.setOnDismissListener(x -> {
                if (a == null || notice != d) return;
                notice = null;
                next(p);
            });
            notice = d;
            d.show();
        }

        /** Pickup ini beres → pertanyaan berikutnya langsung (layarnya memang sedang milik pop-up ini). */
        private void next(Pickup p) {
            PickupNearbyMonitor.markActed(app, PickupNearbyLogic.keyFor(p.uuid, p.localId));
            dismissMain();
            asks.remove(p);
            asked++;
            answered = true;
            if (!resumed()) return;   // ON_RESUME melanjutkan
            step(true);
            if (a != null && main == null) go();
        }

        // ------------------------------------------------------------- pop-up alasan

        private void showRefusal(final Pickup p) {
            if (refusal != null || !answerable(p)) return;
            final boolean cuts = cut(p) > 0;
            final String send = PickupDutyLogic.refuseButton(saleGalon, p.percent);
            LinearLayout box = box();
            final EditText reason = new EditText(a);
            reason.setHint("Tulis alasannya…");
            reason.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            reason.setMinLines(2);
            reason.setFilters(new InputFilter[]{new InputFilter.LengthFilter(PickupDutyLogic.REASON_MAX)});
            if (p.uuid.equals(draftPickup)) reason.setText(draftText);
            box.addView(reason);
            View presets = DeliveryVoidDialog.buildQuickReasonRow(a, reason, PickupDutyLogic.reasonPresets());
            // Baris bersama itu hanya setinggi hurufnya: terlalu tipis untuk ditekan kurir di jalan.
            LinearLayout chips = (LinearLayout) ((ViewGroup) presets).getChildAt(0);
            for (int i = 0; i < chips.getChildCount(); i++) chips.getChildAt(i).setMinimumHeight(dp(48f));
            box.addView(presets);
            box.addView(text(PickupDutyLogic.refuseBody(saleName, saleGalon, p.percent, p), 14f,
                    cuts ? 0xFFB71C1C : 0xFF455A64));

            final AlertDialog d = new AlertDialog.Builder(a)
                    .setTitle(PickupDutyLogic.refuseTitle(p))
                    .setView(scroll(box))
                    .setNegativeButton(PickupDutyLogic.BTN_BACK, null)
                    .setPositiveButton(send, null)
                    .create();
            d.setCanceledOnTouchOutside(false);   // tombol kembali HP = "Kembali" ke pop-up utama
            d.setOnDismissListener(x -> {
                if (refusal == d) refusal = null;
            });
            refusal = d;
            d.show();
            final Button ok = d.getButton(DialogInterface.BUTTON_POSITIVE);
            final boolean[] armed = {!cuts};   // ketukan kedua hanya untuk menyetujui potongan poin
            reason.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {}

                @Override
                public void afterTextChanged(Editable e) {
                    draftPickup = p.uuid;
                    draftText = e.toString();
                    armed[0] = !cuts;
                    ok.setText(send);
                }
            });
            ok.setOnClickListener(v -> {
                String err = PickupDutyLogic.reasonError(reason.getText().toString());
                if (err != null) {
                    reason.setError(err);
                    reason.requestFocus();
                    return;
                }
                if (!armed[0]) {
                    armed[0] = true;
                    ok.setText(PickupDutyLogic.BTN_REFUSE_CONFIRM);
                    return;
                }
                if (!answerable(p)) return;
                store.answer(op(p, PickupDutyLogic.ACTION_REFUSE,
                        PickupDutyLogic.cleanReason(reason.getText().toString())), day);
                SyncScheduler.syncNow(app);
                draftPickup = "";
                draftText = "";
                next(p);
            });
        }

        // ------------------------------------------------------------- selesai / dilepas

        /** Tak ada lagi yang ditanyakan (atau aturannya tak berlaku lagi) → layar penampung melanjutkan. */
        private void finish() {
            Host h = host;
            Pickup t = takeNow;
            boolean any = answered;
            release();
            if (h != null) h.onPickupDutyDone(any, t);
        }

        /** Lepaskan layarnya: semua jendela ditutup, tak ada rujukan ke Activity yang tersisa. */
        private void release() {
            MAIN.removeCallbacks(tick);
            AppCompatActivity old = a;
            a = null;
            host = null;
            dismissProgress();
            dismissMain();
            AlertDialog n = notice;
            notice = null;
            if (n != null) n.dismiss();
            // Pertanyaan yang belum sempat dijawab jangan ikut tertahan jeda "tak ada sinyal".
            if (sale != null && !asks.isEmpty()) RETRY_AT.remove(sale.saleUuid);
            if (old != null) old.getLifecycle().removeObserver(this);
            if (!claiming && session == this) session = null;   // klaim yang berjalan menutup sendiri di onClaimed
        }

        private void dismissMain() {
            AlertDialog r = refusal;
            AlertDialog d = main;
            refusal = null;
            main = null;
            status = null;
            buttons.clear();
            if (r != null) r.dismiss();
            if (d != null) d.dismiss();
        }

        // ------------------------------------------------------------- tampilan

        private void say(String msg) {
            status.setText(msg);
            status.setVisibility(View.VISIBLE);
        }

        private void toast(String msg) {
            Toast.makeText(app, msg, Toast.LENGTH_LONG).show();
        }

        private int dp(float v) {
            return Math.round(v * app.getResources().getDisplayMetrics().density);
        }

        private LinearLayout box() {
            LinearLayout box = new LinearLayout(a);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(20f), dp(8f), dp(20f), dp(8f));
            return box;
        }

        private ScrollView scroll(View content) {
            ScrollView sv = new ScrollView(a);
            sv.addView(content);
            return sv;
        }

        private TextView text(String s, float sp, int color) {
            TextView tv = new TextView(a);
            tv.setText(s);
            tv.setTextSize(sp);
            tv.setTextColor(color);
            tv.setPadding(0, dp(6f), 0, 0);
            return tv;
        }

        private void addButton(LinearLayout box, String label, int color, View.OnClickListener onClick) {
            Button b = new Button(a);
            b.setText(label);
            b.setAllCaps(false);
            b.setTextColor(0xFFFFFFFF);
            b.setBackgroundTintList(ColorStateList.valueOf(color));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(8f);
            b.setLayoutParams(lp);
            b.setOnClickListener(onClick);
            box.addView(b);
            buttons.add(b);
        }
    }
}
