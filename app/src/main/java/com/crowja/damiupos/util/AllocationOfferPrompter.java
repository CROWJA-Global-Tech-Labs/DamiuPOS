package com.crowja.damiupos.util;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.StatusBarNotification;
import android.widget.Button;
import android.widget.Toast;

import com.crowja.damiupos.DamiuApplication;
import com.crowja.damiupos.DeepLinkActivity;
import com.crowja.damiupos.LoginActivity;
import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncScheduler;
import com.crowja.damiupos.sync.SyncSettings;

import androidx.core.app.NotificationManagerCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Popup "🙋 Tawaran pesanan" untuk perangkat yang mencentang <b>Tanya Dulu Sebelum Dialokasikan</b> (web → Perangkat).
 * Saat sistem hendak mengalokasikan pesanan penjualan ke HP ini, server membuat tawaran PENDING (5 menit). Selama app
 * di depan, poll {@code GET /api/delivery/allocation-offers} tiap ±15 dtk dan tampilkan SATU dialog per tawaran di
 * activity mana pun yang sedang tampil:
 * <ol>
 *   <li><b>Tahap 1</b> — "bersedia atau tidak". ❌ Tidak → server mencoba perangkat lain. Dialog hilang SENDIRI saat
 *       tawaran kedaluwarsa (5 menit) — sama dengan tidak dijawab.</li>
 *   <li><b>Tahap 2</b> — hanya bila Bersedia: konfirmasi bahwa pesanan dialokasikan kepada pemegang HP dan ia
 *       bertanggung jawab mengantarnya. ✅ Ya (klik ke-2) → {@code accept=true, confirmed=true}. Batal = Tidak.</li>
 * </ol>
 * Baris ber-{@code due_at} = tawaran ⏰ (pesanan kurir lain yang jamnya sudah dekat): alurnya sama, teksnya sendiri.
 * Teks & hitungan waktu ada di {@link AllocationOfferRules} (diuji JVM). Semua state di sini hanya disentuh di thread
 * UTAMA (jaringan di thread latar), kecuali {@link #closed}. Pola dialognya sama dengan {@link ClaimApprovalPrompter}.
 */
public final class AllocationOfferPrompter {

    private AllocationOfferPrompter() {}

    private static final long POLL_MS = 15_000L;
    /** Server lama (endpoint belum ada → 404/405): jangan ditanya terus. */
    private static final long BACKOFF_MS = 30L * 60_000L;

    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final AtomicBoolean IN_FLIGHT = new AtomicBoolean(false);

    private static int started = 0;
    private static long backoffUntil = 0L;

    /** Tawaran yang MASIH menunggu menurut poll terakhir (id → baris), urut id. */
    private static final TreeMap<Long, JSONObject> pending = new TreeMap<>();
    /** Dialog yang sedang tampil per id tawaran. */
    private static final Map<Long, Shown> showing = new HashMap<>();
    /** Tahap yang sedang dijawab per id (1 = bersedia?, 2 = konfirmasi). Tak ada = tahap 1. */
    private static final Map<Long, Integer> stage = new HashMap<>();
    /** Waktu tawaran PERTAMA tampil di HP ini (cadangan bila expires_at tak terurai). */
    private static final Map<Long, Long> shownAt = new HashMap<>();
    /** Sedang/sudah dijawab atau kedaluwarsa di HP ini — jangan dimunculkan lagi walau poll masih memuatnya. */
    private static final Set<Long> decided = new HashSet<>();
    /** Jawaban yang masih di jalan ke server: hasilnya sendiri yang menutup dialognya, bukan poll. */
    private static final Set<Long> answering = new HashSet<>();
    /** "Ya" pernah dikirim tapi balasannya tak sampai (sinyal putus): pesanannya mungkin sudah masuk. */
    private static final Set<Long> yesSent = new HashSet<>();
    /** Selesai di HP ini (dijawab / habis waktu): notifikasinya jangan dipasang lagi. Dibaca juga dari thread latar. */
    private static final Set<Long> closed = Collections.synchronizedSet(new HashSet<>());

    private static final class Shown {
        final AlertDialog dialog;
        final WeakReference<Activity> activity;
        /** Salinan baris tawarannya: saat ditutup server, barisnya sudah hilang dari {@link #pending}. */
        final JSONObject row;
        Shown(AlertDialog d, Activity a, JSONObject row) {
            this.dialog = d;
            this.activity = new WeakReference<>(a);
            this.row = row;
        }
    }

    private static final Runnable TICK = new Runnable() {
        @Override public void run() {
            if (started <= 0) return;
            poll();
            H.postDelayed(this, POLL_MS);
        }
    };

    // ------------------------------------------------------------ kait siklus hidup (DamiuApplication)

    public static void onActivityStarted() {
        if (++started == 1) {
            H.removeCallbacks(TICK);
            H.postDelayed(TICK, 2000L);   // beri layar pertama waktu menggambar dulu
        }
    }

    public static void onActivityStopped() {
        if (--started <= 0) {
            started = 0;
            H.removeCallbacks(TICK);
        }
    }

    /** Layar baru di depan → pindahkan dialog yang masih menunggu ke sana. */
    public static void onActivityResumed(Activity a) {
        H.postDelayed(AllocationOfferPrompter::attachAll, 400L);
    }

    public static void onActivityDestroyed(Activity a) {
        Iterator<Map.Entry<Long, Shown>> it = showing.entrySet().iterator();
        while (it.hasNext()) {
            Shown s = it.next().getValue();
            Activity owner = s.activity.get();
            if (owner == null || owner == a) {
                safeDismiss(s.dialog);
                it.remove();
            }
        }
    }

    // ------------------------------------------------------------ poll

    private static void poll() {
        final DamiuApplication app = DamiuApplication.get();
        if (app == null || System.currentTimeMillis() < backoffUntil) return;
        if (!IN_FLIGHT.compareAndSet(false, true)) return;
        new Thread(() -> {
            try {
                SyncSettings cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(app)));
                if (!cfg.isEnrolled()) return;
                JSONObject r = new SyncApi(cfg).allocationOffers();
                final JSONArray offers = r.optJSONArray("offers");
                final long serverNow = ClaimRequestRules.parseServerTime(str(r, "server_time"), 0L);
                H.post(() -> applyOffers(offers, serverNow));
                clearNotifs(app, offers);
            } catch (SyncApi.SyncException se) {
                if (se.code == 404 || se.code == 405) {
                    H.post(() -> backoffUntil = System.currentTimeMillis() + BACKOFF_MS);
                }
            } catch (Throwable ignored) {
                // jaringan putus dsb. → coba lagi tick berikutnya
            } finally {
                IN_FLIGHT.set(false);
            }
        }, "alloc-offers-poll").start();
    }

    private static void applyOffers(JSONArray offers, long serverNow) {
        pending.clear();
        if (offers != null) {
            for (int i = 0; i < offers.length(); i++) {
                JSONObject o = offers.optJSONObject(i);
                if (o == null) continue;
                long id = o.optLong("id", 0L);
                if (id > 0) pending.put(id, o);
            }
        }
        // Sudah tak menunggu (kedaluwarsa / diambil / dijawab di tempat lain) → tutup dialognya.
        Iterator<Map.Entry<Long, Shown>> it = showing.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, Shown> e = it.next();
            if (!pending.containsKey(e.getKey()) && !decided.contains(e.getKey()) && !answering.contains(e.getKey())) {
                safeDismiss(e.getValue().dialog);
                it.remove();
                stage.remove(e.getKey());
                toastClosed(e.getKey(), e.getValue().row, serverNow);
            }
        }
        decided.retainAll(pending.keySet());
        yesSent.retainAll(pending.keySet());
        stage.keySet().retainAll(pending.keySet());
        shownAt.keySet().retainAll(pending.keySet());
        attachAll();
    }

    /** Dialog ⏰ yang masih tampil ditutup server → kurir diberi tahu kenapa. Tawaran biasa tetap ditutup diam-diam. */
    private static void toastClosed(long id, JSONObject q, long serverNow) {
        boolean yes = yesSent.remove(id);
        if (dueHm(q).isEmpty()) return;
        // Pesanan yang sama baru saja ditanyakan lewat tawaran biasa → dialognya langsung menyusul, tak ada yang hilang.
        String trx = str(q, "transaction_uuid");
        for (JSONObject o : pending.values()) if (!trx.isEmpty() && trx.equals(str(o, "transaction_uuid"))) return;
        DamiuApplication app = DamiuApplication.get();
        if (app == null) return;
        long exp = expiresMs(q);
        boolean expired = exp > 0 && (serverNow > 0 ? serverNow : System.currentTimeMillis()) >= exp;
        Toast.makeText(app, AllocationOfferRules.closedToast(expired, yes), Toast.LENGTH_LONG).show();
        if (yes) SyncScheduler.syncNow(app);
    }

    /** Pastikan tiap tawaran menunggu punya dialog di activity yang SEDANG tampil. */
    private static void attachAll() {
        DamiuApplication app = DamiuApplication.get();
        Activity a = app != null ? app.getCurrentActivity() : null;
        if (a == null || a.isFinishing() || a.isDestroyed() || !canHost(a)) return;
        long now = System.currentTimeMillis();
        for (Map.Entry<Long, JSONObject> e : pending.entrySet()) {
            long id = e.getKey();
            if (decided.contains(id)) continue;
            if (!shownAt.containsKey(id)) shownAt.put(id, now);
            if (leftMs(id, e.getValue(), now) <= 0L) {   // 5 menit lewat → hilang sendiri
                expire(id);
                continue;
            }
            Shown s = showing.get(id);
            if (s != null) {
                if (s.activity.get() == a && s.dialog.isShowing()) continue;
                safeDismiss(s.dialog);
                showing.remove(id);
            }
            try {
                showStage(a, id, e.getValue());
            } catch (Throwable ignored) {
                // window activity belum siap → dicoba lagi di poll/resume berikutnya
            }
        }
    }

    /** Layar yang tak pantas ditumpangi popup: transit deep-link, login staf, mode PiP. */
    private static boolean canHost(Activity a) {
        if (a instanceof DeepLinkActivity || a instanceof LoginActivity) return false;
        try {
            if (a.isInPictureInPictureMode()) return false;
        } catch (Throwable ignored) {}
        return true;
    }

    // ------------------------------------------------------------ notifikasi

    /** Dipanggil OnlineTasks (thread latar): tawaran ini sudah selesai di HP ini, notifikasinya tak perlu lagi? */
    public static boolean isClosed(long id) {
        return closed.contains(id);
    }

    /** Ada notifikasi tawaran yang masih menempel? */
    public static boolean hasNotif(Context ctx) {
        for (StatusBarNotification n : active(ctx)) if (AllocationOfferRules.isOfferNotif(n.getId())) return true;
        return false;
    }

    /** Hapus notifikasi tawaran yang tak lagi menunggu menurut jawaban server {@code offers}. Aman dari thread mana pun. */
    public static void clearNotifs(Context ctx, JSONArray offers) {
        if (offers == null) return;   // jawaban tak dikenal → jangan menebak
        Set<Integer> keep = new HashSet<>();
        for (int i = 0; i < offers.length(); i++) {
            JSONObject o = offers.optJSONObject(i);
            long id = o != null ? o.optLong("id", 0L) : 0L;
            if (id > 0 && !closed.contains(id)) keep.add(AllocationOfferRules.notifId(id));
        }
        for (StatusBarNotification n : active(ctx)) {
            if (AllocationOfferRules.isOfferNotif(n.getId()) && !keep.contains(n.getId())) cancel(ctx, n.getId());
        }
    }

    private static StatusBarNotification[] active(Context ctx) {
        try {
            NotificationManager nm = ctx.getSystemService(NotificationManager.class);
            StatusBarNotification[] l = nm != null ? nm.getActiveNotifications() : null;
            return l != null ? l : new StatusBarNotification[0];
        } catch (Throwable t) {
            return new StatusBarNotification[0];
        }
    }

    private static void cancel(Context ctx, int notifId) {
        try { NotificationManagerCompat.from(ctx).cancel(notifId); } catch (Throwable ignored) {}
    }

    private static void close(long id) {
        closed.add(id);
        DamiuApplication app = DamiuApplication.get();
        if (app != null) cancel(app, AllocationOfferRules.notifId(id));
    }

    // ------------------------------------------------------------ waktu

    private static long expiresMs(JSONObject q) {
        return ClaimRequestRules.parseServerTime(str(q, "expires_at"), 0L);
    }

    /** "13:00" untuk tawaran ⏰; "" untuk tawaran biasa (due_at null / server lama). */
    private static String dueHm(JSONObject q) {
        long due = q != null ? ClaimRequestRules.parseServerTime(str(q, "due_at"), 0L) : 0L;
        return due > 0 ? ClaimRequestRules.hm(due) : "";
    }

    private static long leftMs(long id, JSONObject q, long now) {
        Long shown = shownAt.get(id);
        return AllocationOfferRules.msLeft(expiresMs(q), shown != null ? shown : now, now);
    }

    /** Tawaran habis waktu di HP ini: tutup dialog (tahap mana pun) tanpa menjawab ke server — server ikut mengedaluwarsakannya. */
    private static void expire(long id) {
        decided.add(id);
        close(id);
        Shown s = showing.remove(id);
        stage.remove(id);
        if (s == null) return;   // tak pernah sempat tampil di HP ini → tak perlu memberi tahu
        safeDismiss(s.dialog);
        Toast.makeText(DamiuApplication.get(), AllocationOfferRules.expiredToast(!dueHm(s.row).isEmpty()),
                Toast.LENGTH_LONG).show();
    }

    // ------------------------------------------------------------ dialog

    private static void showStage(Activity a, long id, JSONObject q) {
        Integer st = stage.get(id);
        Shown shown = (st != null && st == 2) ? showConfirm(a, id, q) : showOffer(a, id, q);
        showing.put(id, shown);
        // Hilang sendiri tepat saat tawaran kedaluwarsa.
        final long left = leftMs(id, q, System.currentTimeMillis());
        H.postDelayed(() -> {
            if (pending.containsKey(id) && !decided.contains(id) && leftMs(id, pending.get(id), System.currentTimeMillis()) <= 0L) {
                expire(id);
            }
        }, left + 300L);
    }

    private static Shown showOffer(Activity a, long id, JSONObject q) {
        final long now = System.currentTimeMillis();
        final long exp = expiresMs(q);
        final long left = leftMs(id, q, now);
        final String due = dueHm(q);
        final String until = ClaimRequestRules.hm(exp > 0 ? exp : now + left);
        final AlertDialog dialog = new AlertDialog.Builder(a)
                .setTitle(AllocationOfferRules.offerTitle(due))
                .setMessage(due.isEmpty()
                        ? AllocationOfferRules.offerMessage(str(q, "customer_name"), str(q, "address"),
                                itemLines(q), q.optInt("galon", 0), q.optDouble("total", 0.0),
                                until, AllocationOfferRules.leftLabel(left))
                        : AllocationOfferRules.deadlineMessage(str(q, "customer_name"), str(q, "address"),
                                itemLines(q), q.optInt("galon", 0), q.optDouble("total", 0.0), until))
                .setCancelable(false)
                .setPositiveButton("✅ Bersedia", null)
                .setNegativeButton("❌ Tidak", null)
                .create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnShowListener(d -> {
            final Button pos = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            final Button neg = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            // Klik ke-1: belum ke server — lanjut ke konfirmasi tanggung jawab.
            pos.setOnClickListener(v -> {
                stage.put(id, 2);
                Shown prev = showing.remove(id);
                safeDismiss(prev != null ? prev.dialog : dialog);
                Activity cur = DamiuApplication.get() != null ? DamiuApplication.get().getCurrentActivity() : a;
                if (cur == null || cur.isFinishing()) cur = a;
                try {
                    showing.put(id, showConfirm(cur, id, q));
                } catch (Throwable ignored) {
                    attachAll();
                }
            });
            neg.setOnClickListener(v -> respond(dialog, pos, neg, id, false));
        });
        dialog.show();
        return new Shown(dialog, a, q);
    }

    private static Shown showConfirm(Activity a, long id, JSONObject q) {
        final long exp = expiresMs(q);
        final AlertDialog dialog = new AlertDialog.Builder(a)
                .setTitle("⚠ Konfirmasi tanggung jawab")
                .setMessage(dueHm(q).isEmpty() ? AllocationOfferRules.confirmMessage(str(q, "customer_name"))
                        : AllocationOfferRules.deadlineConfirmMessage(str(q, "customer_name"), exp > 0 ? ClaimRequestRules.hm(exp) : ""))
                .setCancelable(false)
                .setPositiveButton("✅ Ya, saya antar", null)
                .setNegativeButton("↩ Batal", null)
                .create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnShowListener(d -> {
            final Button pos = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            final Button neg = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            pos.setOnClickListener(v -> respond(dialog, pos, neg, id, true));
            neg.setOnClickListener(v -> respond(dialog, pos, neg, id, false));   // batal di tahap 2 = tidak bersedia
        });
        dialog.show();
        return new Shown(dialog, a, q);
    }

    private static List<String> itemLines(JSONObject q) {
        List<String> out = new ArrayList<>();
        JSONArray items = q.optJSONArray("items");
        if (items == null) return out;
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            String name = str(it, "name");
            double qty = it.optDouble("qty", 0.0);
            out.add((name.isEmpty() ? "Produk" : name) + " × " + fmtQty(qty));
        }
        return out;
    }

    private static void respond(AlertDialog dialog, Button pos, Button neg, long id, boolean accept) {
        final DamiuApplication app = DamiuApplication.get();
        if (app == null) return;
        decided.add(id);
        answering.add(id);
        pos.setEnabled(false);
        neg.setEnabled(false);
        (accept ? pos : neg).setText("Memproses…");
        new Thread(() -> {
            String msg;
            boolean done;   // tawaran sudah tak menunggu (berhasil ATAU ditolak server 4xx)
            boolean ok = false;
            try {
                SyncSettings cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(app)));
                JSONObject r = new SyncApi(cfg).respondAllocationOffer(id, accept, accept);
                msg = r.optString("message", "");
                if (msg.isEmpty()) msg = accept ? "✅ Pesanan dialokasikan ke HP ini." : "❌ Tawaran ditolak.";
                done = true;
                ok = true;
            } catch (SyncApi.SyncException se) {
                msg = se.serverMessage();
                done = se.code == 422 || se.code == 404 || se.code == 409;
                if (msg == null) msg = (accept ? "Gagal menerima" : "Gagal menolak") + " (kode " + se.code + ").";
            } catch (Throwable t) {
                msg = (accept ? "Gagal menerima" : "Gagal menolak") + " — periksa koneksi internet.";
                done = false;
            }
            final String msgF = msg;
            final boolean doneF = done;
            final boolean syncF = ok && accept;
            H.post(() -> {
                answering.remove(id);
                Toast.makeText(app, msgF, Toast.LENGTH_LONG).show();
                if (doneF) {
                    close(id);
                    yesSent.remove(id);
                    pending.remove(id);
                    stage.remove(id);
                    Shown s = showing.remove(id);
                    safeDismiss(s != null ? s.dialog : dialog);
                    if (s != null && s.dialog != dialog) safeDismiss(dialog);
                    // Pesanan masuk antrean ini → tarik perubahan sekarang.
                    if (syncF) SyncScheduler.syncNow(app);
                } else {
                    decided.remove(id);   // boleh dicoba lagi
                    if (accept) yesSent.add(id);
                    try {
                        pos.setEnabled(true);
                        neg.setEnabled(true);
                        pos.setText(accept ? "✅ Ya, saya antar" : "✅ Bersedia");
                        neg.setText(accept ? "↩ Batal" : "❌ Tidak");
                    } catch (Throwable ignored) {}
                }
            });
        }, "alloc-offer-respond").start();
    }

    // ------------------------------------------------------------ util

    private static void safeDismiss(AlertDialog d) {
        if (d == null) return;
        try { if (d.isShowing()) d.dismiss(); } catch (Throwable ignored) {}
    }

    private static String fmtQty(double q) {
        if (q == Math.rint(q)) return String.valueOf((long) q);
        return String.format(java.util.Locale.US, "%.2f", q).replace('.', ',');
    }

    private static String str(JSONObject o, String key) {
        String v = o.optString(key, "");
        return v == null || "null".equals(v) ? "" : v;
    }
}
