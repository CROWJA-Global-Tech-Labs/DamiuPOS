package com.crowja.damiupos;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.provider.Settings;
import android.util.Rational;
import android.view.View;
import android.webkit.WebView;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;

import com.crowja.damiupos.checkout.CheckoutStrukText;
import com.crowja.damiupos.db.CustomerDao;
import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.ProductDao;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.db.TransactionDao;
import com.crowja.damiupos.model.Customer;
import com.crowja.damiupos.model.Product;
import com.crowja.damiupos.model.Transaction;
import com.crowja.damiupos.model.TransactionItem;
import com.crowja.damiupos.sync.SyncEngine;
import com.crowja.damiupos.util.BitmapUtils;
import com.crowja.damiupos.util.DeliveryNavLogic;
import com.crowja.damiupos.util.DeliveryNavLogic.DoorMoney;
import com.crowja.damiupos.util.DeliveryNavLogic.PayKind;
import com.crowja.damiupos.util.DeliveryNavLogic.StopState;
import com.crowja.damiupos.util.PickupLocationLogic;
import com.crowja.damiupos.util.PickupNearbyLogic;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 🧭 NAVIGASI PENGIRIMAN — jendela melayang (Picture-in-Picture) di atas Google Maps.
 *
 * <p>Alur: tombol 🧭 Navigasi rit di Antrian Saya (atau "🧭 Navigasi" satu order di Preview / panel
 * mode terpandu) meluncurkan layar ini di TASK-nya sendiri (taskAffinity terpisah di manifest, jadi
 * antrean tidak ikut mengecil), lalu layar ini masuk PiP dan membuka Google Maps layar penuh. Kurir
 * mengemudi dengan Maps sementara DAMIU POS melayang menampilkan perhentian AKTIF: nama konsumen,
 * jumlah galon, total yang ditagih, "Perhentian k/N" dan nama lokasi (pelanggan multi-lokasi).
 *
 * <p>Data dibaca SEGAR dari DB (bukan dititipkan lewat Intent): antrean hanya mengirim id lokal
 * order rit (urutan rit), lalu layar ini menyegarkan diri saat resume / ganti mode PiP / sinkron
 * selesai / tiap 30 detik — jadi setelah kurir menandai Selesai di aplikasi, jendela melayang
 * menampilkan perhentian berikutnya. Begitu semua habis: "Rit selesai ✓" lalu menutup sendiri.
 *
 * <p>Diketuk/diperbesar → layar penuh dengan tombol "🧭 Lanjut Navigasi" (rute perhentian tersisa)
 * dan "📋 Kembali ke Antrian". PiP tak didukung HP / dimatikan pengguna untuk aplikasi ini → Maps
 * tetap dibuka (antrean membukanya langsung, seperti dulu) + petunjuk SEKALI cara mengaktifkannya.
 * Tanpa izin baru (bukan overlay SYSTEM_ALERT_WINDOW) — PiP bawaan Android saja.
 */
public class NavigationPipActivity extends AppCompatActivity {

    static final String EXTRA_TRX_IDS = "nav_pip_trx_ids";
    static final String EXTRA_MAPS_URL = "nav_pip_maps_url";
    static final String EXTRA_SINGLE = "nav_pip_single";
    static final String EXTRA_LAT = "nav_pip_lat";
    static final String EXTRA_LNG = "nav_pip_lng";

    /** Aksi PiP "Buka DAMIU" — siaran ke penerima dinamis milik layar ini (tidak diekspor). */
    private static final String ACTION_OPEN_QUEUE = "com.crowja.damiupos.action.NAV_PIP_OPEN_QUEUE";
    /** Aksi PiP "Ganti tampilan": Detail → Foto lokasi → Peta (DeliveryNavLogic.nextPipView). */
    private static final String ACTION_SWITCH_VIEW = "com.crowja.damiupos.action.NAV_PIP_SWITCH_VIEW";
    // Kunci baru: bawaan kini FOTO lokasi + badge (pilihan "Detail" lama tak ikut terbawa).
    private static final String KEY_PIP_VIEW = "pip_view_v2";
    /** HP ini membuka peluncuran berdampingan sebagai pop-up, bukan layar terbagi → pakai PiP. */
    private static final String KEY_NO_SPLIT = "no_split_screen";   // (tak dipakai lagi)

    private static final String PREFS = "nav_pip";
    private static final String KEY_HINT_SHOWN = "pip_hint_shown";

    private static final long REFRESH_MS = 30000L;
    private static final long FINISH_DELAY_MS = 4000L;
    /** Jeda kecil sebelum masuk PiP: jendela sempat tergambar dulu, animasi mengecil tak kosong. */
    private static final long LAUNCH_DELAY_MS = 150L;
    /**
     * Cadangan onNewIntent saat masih melayang: normalnya sistem memperbesar jendela (±300 ms
     * animasi, lebih lama di HP lambat) lalu onResume yang meluncurkan. Hanya bila setelah selama ini
     * jendela TETAP melayang (ROM yang tak memperbesar) Maps dibuka dari sini.
     */
    private static final long PINNED_RESTART_FALLBACK_MS = 1500L;

    /**
     * Instans yang hidup (thread UI saja) — tombol Navigasi berikutnya mengarahkan ulang jendela yang
     * sedang MELAYANG di tempat ({@link #retargetPinned}) alih-alih startActivity.
     */
    private static WeakReference<NavigationPipActivity> sLive;

    /** Panel navigasi masih hidup (melayang / layar terbagi) — antrean memakainya untuk navigasi per titik. */
    static boolean isLive() {
        NavigationPipActivity a = sLive != null ? sLive.get() : null;
        return a != null && !a.isFinishing() && !a.isDestroyed();
    }

    /**
     * Id lokal perhentian yang sedang dipantau panel ini (rit / satu order). PickupNearbyMonitor tak
     * memperingatkan "galon kembali di sekitar rute" untuk tujuan navigasi itu sendiri. Thread mana pun.
     */
    private static volatile Set<Long> sLiveIds = Collections.emptySet();

    static Set<Long> liveTargetIds() {
        return isLive() ? sLiveIds : Collections.<Long>emptySet();
    }

    /** 📥 Pita "Galon kembali dekat" berkedip: dua oranye, teks putih tebal — kontras 5,2:1 dan 7,3:1. */
    private static final int PICKUP_BG = 0xFFC2410C;
    private static final int PICKUP_BG_DARK = 0xFF9A3412;
    private static final long PICKUP_BLINK_MS = 600L;

    // ---- keadaan (thread UI) ----
    /** Id lokal order rit menurut URUTAN rit; order yang masuk rit belakangan ditambahkan di ekor. */
    private final List<Long> ids = new ArrayList<>();
    private boolean single;
    private double fallbackLat, fallbackLng;
    /** URL rute dari antrean untuk peluncuran pertama — persis rute yang dulu dibuka tombol itu. */
    private String launchMapsUrl;
    /** Buka Maps + masuk PiP SEKALI pada kesempatan berikutnya (onCreate / onNewIntent). */
    private boolean pendingLaunch;
    /** PiP gagal dimasuki → tetap layar penuh (di belakang Maps) + kartu petunjuk. */
    private boolean pipFailed;
    /** Sedang menuju antrean / menutup diri — jangan masuk PiP otomatis lagi. */
    private boolean leaving;
    private boolean finishScheduled;
    /** Naik tiap intent baru: hasil muat dari intent lama dibuang. */
    private int gen;
    private Snapshot last;

    /** Order yang sudah dipastikan DONE — status final, tak perlu dibaca ulang tiap penyegaran. */
    private final Set<Long> doneIds = Collections.newSetFromMap(new ConcurrentHashMap<Long, Boolean>());

    private final Handler ui = new Handler(Looper.getMainLooper());
    private ExecutorService io;

    private View pipCompact, fullRoot, pipHintCard, btnLanjut;
    private TextView tvPipStop, tvPipName, tvPipGalon, tvPipPay;
    private TextView tvFullStop, tvFullName, tvFullLoc, tvFullGalon, tvFullProducts, tvFullPay, tvFullPayHint;
    private TextView tvFullNext, tvFullNoGeo, tvPipHint;
    private View pipMedia;
    private ImageView ivPipPhoto;
    private WebView webPipMap;
    private TextView tvPipMediaEmpty, tvPipMediaLabel, btnGantiTampilan;
    /** Tampilan jendela melayang yang dipilih kurir (diingat antar-navigasi). */
    private int pipView = DeliveryNavLogic.PIP_VIEW_PHOTO;
    /** Sumber foto yang sedang tampil / kunci peta yang sedang termuat — hindari muat ulang tiap 30 dtk. */
    private String shownPhotoSrc, mapKey;
    private String mediaLabel = "";
    /** Baris badge (produk ×jumlah + total) di bawah foto/peta — tampilan bawaan layar terbagi. */
    private android.widget.LinearLayout llMediaChips;
    /** Tombol bulat melayang di atas foto/peta (layar terbagi): ✕ keluar split & ⇆ ganti tampilan. */
    private TextView fabExitSplit, fabCycleView, fabPhotoFix;
    private static final int REQ_FIX_PHOTO = 7711;
    private static final int REQ_FIX_PHOTO_PERM = 7712;
    /** Foto koreksi yang sedang diambil: path berkas + pelanggan + tujuan perhentian aktif. */
    private String fixPhotoPath;
    private long fixCustomerId = -1L;
    private String fixDestName;
    private String mediaName = "", mediaProducts = "", mediaTotal = "";
    /** Catatan pesanan untuk pelanggan perhentian aktif (penanda internal dibuang) — badge 📝 di panel. */
    private String mediaNote = "";
    /** Panel catatan lengkap yang sedang tampil (hilang sendiri setelah 10 dtk). */
    private TextView noteOverlay;
    /** Maps baru saja diluncurkan berdampingan; onPause dalam jendela ini = HP menolak layar terbagi. */
    private long splitAttemptAt = 0L;
    /** Tampilan FOTO sedang menampilkan peta karena lokasi belum punya foto. */
    private boolean photoShowingMap = false;
    /** 📥 Pita peringatan galon kembali di sekitar rute (PickupNearbyMonitor); ketuk = "📥 Ambil". */
    private TextView tvPickupNearby;
    private boolean pickupBlinkDark;
    private final Runnable pickupListener = this::renderPickupBanner;
    private final Runnable pickupBlink = new Runnable() {
        @Override
        public void run() {
            if (tvPickupNearby == null || tvPickupNearby.getVisibility() != View.VISIBLE) return;
            pickupBlinkDark = !pickupBlinkDark;
            tvPickupNearby.setBackgroundColor(pickupBlinkDark ? PICKUP_BG_DARK : PICKUP_BG);
            ui.postDelayed(this, PICKUP_BLINK_MS);
        }
    };

    private final Runnable refreshTick = new Runnable() {
        @Override
        public void run() {
            refresh();
            ui.postDelayed(this, REFRESH_MS);
        }
    };

    private final Runnable launchRunnable = this::launchNow;

    private final Runnable finishRunnable = () -> {
        leaving = true;
        disableAutoEnter();
        finishAndRemoveTask();
    };

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent != null ? intent.getAction() : null;
            if (ACTION_OPEN_QUEUE.equals(action)) {
                openQueueAndClose();
            } else if (ACTION_SWITCH_VIEW.equals(action)) {
                cycleView();
            } else if (SyncEngine.ACTION_SYNCED.equals(action)) {
                refresh();
            }
        }
    };

    // =====================================================================================
    // Pintu masuk dari DeliveryQueueActivity
    // =====================================================================================

    /**
     * Navigasi RIT: buka jendela melayang yang lalu membuka {@code mapsUrl} di Google Maps.
     * @param ritIds  id lokal SEMUA perhentian rit bertitik peta, urutan rit (Maps hanya 10 pertama;
     *                jendela melayang tetap memantau sampai habis)
     * @return false → jendela melayang tak dipakai (PiP tak didukung/dimatikan, tak ada aplikasi
     *         peta, atau gagal diluncurkan) — pemanggil membuka Maps langsung seperti dulu.
     */
    static boolean launchRit(Activity from, long[] ritIds, String mapsUrl) {
        if (ritIds == null || ritIds.length == 0 || mapsUrl == null) return false;
        if (!canOpen(from, routeIntent(from, mapsUrl, true))) return false;
        Intent i = new Intent(from, NavigationPipActivity.class)
                .putExtra(EXTRA_TRX_IDS, ritIds)
                .putExtra(EXTRA_MAPS_URL, mapsUrl)
                .putExtra(EXTRA_SINGLE, false);
        return launch(from, i);
    }

    /** Navigasi SATU order (Preview / panel mode terpandu) — sama, untuk satu tujuan. */
    static boolean launchSingle(Activity from, long trxId, double lat, double lng) {
        if (trxId <= 0 || !DeliveryNavLogic.hasGeo(lat, lng)) return false;
        Intent i = new Intent(from, NavigationPipActivity.class)
                .putExtra(EXTRA_TRX_IDS, new long[]{trxId})
                .putExtra(EXTRA_SINGLE, true)
                .putExtra(EXTRA_LAT, lat)
                .putExtra(EXTRA_LNG, lng);
        return launch(from, i);
    }

    private static boolean launch(Activity from, Intent i) {
        if (retargetPinned(i)) return true;
        // Panel dibuka LAYAR PENUH di task-nya sendiri (menutup antrean), lalu panel itu membuka Maps
        // BERDAMPINGAN → layar terbagi berisi Maps + panel ringkas ini saja (antrean tak ikut).
        try {
            from.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Jendela sedang MELAYANG → arahkan ulang DI TEMPAT (perhentian baru + buka Maps dari sini),
     * tanpa startActivity. Memulai ulang activity di task yang ter-pin membuat SystemUI MEMPERBESAR
     * jendelanya (onActivityRestartAttempt → expandPip/expandLeavePip, ±300 ms animasi sebelum
     * onResume): tiap tekan berkedip membesar-mengecil, dan di HP lambat Maps bisa terbuka saat
     * jendela masih membesar sehingga ringkasan tertinggal layar penuh DI BELAKANG Maps. Dipanggil
     * di thread UI (klik di antrean), sama dengan thread instansnya.
     *
     * @return true = sudah ditangani (Maps dibuka, atau gagal dengan toast "Tidak ada aplikasi peta").
     */
    private static boolean retargetPinned(Intent i) {
        NavigationPipActivity live = sLive != null ? sLive.get() : null;
        if (live == null || live.isFinishing() || live.isDestroyed()) return false;
        boolean pinned;
        try {
            pinned = live.isInPictureInPictureMode();
        } catch (RuntimeException e) {
            pinned = false;
        }
        if (!pinned) return false;   // layar penuh / PiP gagal → startActivity biasa (onNewIntent + onResume)
        live.adoptTarget(i);
        live.pendingLaunch = false;
        live.ui.removeCallbacks(live.launchRunnable);
        live.pipFailed = false;
        live.refresh();
        if (!live.openMaps(true)) {
            live.leaving = true;
            live.disableAutoEnter();
            live.finishAndRemoveTask();
        }
        return true;
    }

    // =====================================================================================
    // Maps — dipakai jendela melayang DAN jalur cadangan antrean
    // =====================================================================================

    /** Rute banyak titik: aplikasi Google Maps bila terpasang, selain itu penangan VIEW apa pun. */
    static Intent routeIntent(Context ctx, String url, boolean newTask) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(DeliveryNavLogic.MAPS_PACKAGE);
        if (i.resolveActivity(ctx.getPackageManager()) == null) {
            i.setPackage(null);
        }
        if (newTask) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    /** Satu tujuan: google.navigation (langsung belokan-demi-belokan), cadangan pin peta web. */
    static Intent singleNavIntent(Context ctx, double lat, double lng, boolean newTask) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(DeliveryNavLogic.navigationUri(lat, lng)))
                .setPackage(DeliveryNavLogic.MAPS_PACKAGE);
        if (i.resolveActivity(ctx.getPackageManager()) == null) {
            i = new Intent(Intent.ACTION_VIEW, Uri.parse(DeliveryNavLogic.webPinUrl(lat, lng)));
        }
        if (newTask) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    private static boolean canOpen(Context ctx, Intent i) {
        try {
            return i.resolveActivity(ctx.getPackageManager()) != null;
        } catch (Exception e) {
            return false;
        }
    }

    /** Buka peta; "Tidak ada aplikasi peta" bila gagal. */
    static boolean startMaps(Context ctx, Intent i) {
        try {
            ctx.startActivity(i);
            return true;
        } catch (Exception e) {
            Toast.makeText(ctx, "Tidak ada aplikasi peta", Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    // =====================================================================================
    // Ketersediaan PiP
    // =====================================================================================

    /** HP mendukung PiP (Android Go / RAM kecil sering tidak). */
    static boolean isPipSupported(Context ctx) {
        try {
            return ctx.getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);
        } catch (Exception e) {
            return false;
        }
    }

    /** Pengguna TIDAK mematikan "Gambar-dalam-gambar" untuk aplikasi ini (Setelan › Akses khusus). */
    @SuppressWarnings("deprecation")
    static boolean isPipAllowedByUser(Context ctx) {
        try {
            AppOpsManager ops = (AppOpsManager) ctx.getSystemService(Context.APP_OPS_SERVICE);
            if (ops == null) return true;
            int mode = Build.VERSION.SDK_INT >= 29
                    ? ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_PICTURE_IN_PICTURE, Process.myUid(), ctx.getPackageName())
                    : ops.checkOpNoThrow(AppOpsManager.OPSTR_PICTURE_IN_PICTURE, Process.myUid(), ctx.getPackageName());
            return mode != AppOpsManager.MODE_IGNORED && mode != AppOpsManager.MODE_ERRORED;
        } catch (Exception e) {
            return true;   // tak bisa memastikan → coba saja; enterPictureInPictureMode yang memutuskan
        }
    }

    static boolean isPipUsable(Context ctx) {
        return isPipSupported(ctx) && isPipAllowedByUser(ctx);
    }

    /**
     * Petunjuk SEKALI (per pemasangan) saat PiP tak bisa dipakai — Maps tetap dibuka, ringkasan
     * perhentian saja yang tak melayang. Toast teks tetap tampil walau Maps sudah di depan.
     */
    static void showPipHintOnce(Context ctx) {
        if (isPipUsable(ctx)) return;
        try {
            SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (p.getBoolean(KEY_HINT_SHOWN, false)) return;
            p.edit().putBoolean(KEY_HINT_SHOWN, true).apply();
        } catch (Exception ignored) {
        }
        Toast.makeText(ctx, pipHintText(ctx), Toast.LENGTH_LONG).show();
    }

    private static String pipHintText(Context ctx) {
        if (!isPipSupported(ctx)) {
            return "HP ini tidak mendukung jendela melayang (Picture-in-Picture) — ringkasan perhentian "
                    + "hanya tampil di aplikasi.";
        }
        return "Jendela melayang DAMIU POS dimatikan. Aktifkan: Setelan › Aplikasi › DAMIU POS › "
                + "Gambar-dalam-gambar (Picture-in-picture).";
    }

    // =====================================================================================
    // Siklus hidup
    // =====================================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_navigation_pip);
        bindViews();
        sLive = new WeakReference<>(this);
        // 📥 Pita galon kembali di sekitar rute mengikuti peringatan PickupNearbyMonitor.
        PickupNearbyMonitor.setUiListener(pickupListener);
        io = Executors.newSingleThreadExecutor();
        // Dibuat ulang: pakai sasaran TERAKHIR (retargetPinned/onNewIntent), bukan Intent peluncuran awal.
        boolean restored = savedInstanceState != null && savedInstanceState.containsKey(EXTRA_TRX_IDS);
        readIntent(restored ? new Intent().putExtras(savedInstanceState) : getIntent());
        // Navigasi mulai → monitor aktif (setelah tujuan panel ini terbit — tak diperingatkan untuk dirinya).
        PickupNearbyMonitor.recheck();
        // Dibuat ULANG (proses dibunuh saat melayang): kurir sudah di Maps — jangan dibuka lagi.
        pendingLaunch = savedInstanceState == null;

        IntentFilter f = new IntentFilter();
        f.addAction(ACTION_OPEN_QUEUE);
        f.addAction(ACTION_SWITCH_VIEW);
        f.addAction(SyncEngine.ACTION_SYNCED);   // sinkron menarik perubahan (mis. Selesai dari web)
        ContextCompat.registerReceiver(this, receiver, f, ContextCompat.RECEIVER_NOT_EXPORTED);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // Layar penuh → kembali MELAYANG (navigasi masih berjalan); PiP tak bisa → tutup.
                if (!isInPictureInPictureMode() && enterPip()) {
                    pipFailed = false;
                    return;
                }
                leaving = true;
                disableAutoEnter();
                finishAndRemoveTask();
            }
        });

        applyMode(isInPictureInPictureMode());
        refresh();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Tombol Navigasi ditekan lagi (mis. setelah menandai Selesai) saat jendela ini TIDAK
        // melayang (layar penuh di belakang Maps / PiP gagal) → instans singleTask yang sama dipakai
        // ulang dengan rit/order baru. Yang sedang melayang sudah ditangani retargetPinned.
        adoptTarget(intent);
        pendingLaunch = true;
        refresh();
        // onResume menyusul (task dibawa ke depan / jendela diperbesar sistem) dan meluncurkan.
        // Cadangan HANYA bila ternyata masih melayang — lihat PINNED_RESTART_FALLBACK_MS & launchNow.
        if (isInPictureInPictureMode()) scheduleLaunch(PINNED_RESTART_FALLBACK_MS);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        long[] arr = new long[ids.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = ids.get(i);
        out.putLongArray(EXTRA_TRX_IDS, arr);
        out.putBoolean(EXTRA_SINGLE, single);
        out.putString(EXTRA_MAPS_URL, launchMapsUrl);
        out.putDouble(EXTRA_LAT, fallbackLat);
        out.putDouble(EXTRA_LNG, fallbackLng);
    }

    /** Ganti sasaran (rit / order) dari Intent baru; hasil muat milik sasaran lama dibuang. */
    private void adoptTarget(Intent intent) {
        setIntent(intent);
        readIntent(intent);
        gen++;
        last = null;
        leaving = false;
        finishScheduled = false;
        ui.removeCallbacks(finishRunnable);
    }

    @Override
    protected void onStart() {
        super.onStart();
        ui.removeCallbacks(refreshTick);
        ui.postDelayed(refreshTick, REFRESH_MS);
        renderPickupBanner();
        restartPickupBlink();
    }

    @Override
    protected void onResume() {
        super.onResume();
        leaving = false;
        // Pulang dari Setelan (petunjuk PiP) / Maps: nyalakan lagi auto-melayang (Android 12+).
        updateParams(true);
        refresh();
        if (pendingLaunch) scheduleLaunch(LAUNCH_DELAY_MS);
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Saat melayang activity hanya PAUSED (tetap terlihat) — onStop berarti benar-benar tak
        // terlihat, jadi penyegaran berkala boleh berhenti.
        ui.removeCallbacks(refreshTick);
        ui.removeCallbacks(pickupBlink);
    }

    @Override
    protected void onDestroy() {
        if (sLive != null && sLive.get() == this) sLive = null;
        PickupNearbyMonitor.clearUiListener(pickupListener);
        if (sLive == null) {
            sLiveIds = Collections.emptySet();
            // Panel ditutup → jangan terus melaporkan perhentian aktif lama sebagai "sedang dituju" (LocationReporter
            // kembali ke perhentian pertama rit menurut urutan server).
            new SettingsDao(DatabaseHelper.getInstance(getApplicationContext()))
                    .set(com.crowja.damiupos.sync.LocationReporter.KEY_NAV_ACTIVE, "-1");
        }
        PickupNearbyMonitor.recheck();   // navigasi selesai → monitor berhenti bila tak ada rit berjalan
        ui.removeCallbacksAndMessages(null);
        try {
            unregisterReceiver(receiver);
        } catch (Exception ignored) {
        }
        if (io != null) io.shutdownNow();
        if (webPipMap != null) {
            try {
                webPipMap.destroy();
            } catch (Exception ignored) {
            }
        }
        super.onDestroy();
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        // Android 12+ memakai setAutoEnterEnabled; versi lama: Home / pindah aplikasi dari layar
        // penuh → kembali melayang.
        if (Build.VERSION.SDK_INT < 31 && !leaving && !isInPictureInPictureMode() && enterPip()) {
            pipFailed = false;
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip, @NonNull Configuration newConfig) {
        super.onPictureInPictureModeChanged(inPip, newConfig);
        if (!inPip && getLifecycle().getCurrentState() == Lifecycle.State.CREATED) {
            // Ditutup lewat ✕ jendela melayang (bukan diperbesar): selesai, jangan tertinggal
            // tersembunyi di task-nya sendiri.
            leaving = true;
            finishAndRemoveTask();
            return;
        }
        applyMode(inPip);
        refresh();
    }

    // =====================================================================================
    // Masuk PiP + buka Maps
    // =====================================================================================

    private void readIntent(Intent intent) {
        ids.clear();
        long[] arr = intent != null ? intent.getLongArrayExtra(EXTRA_TRX_IDS) : null;
        if (arr != null) {
            for (long id : arr) {
                if (id > 0 && !ids.contains(id)) ids.add(id);
            }
        }
        single = intent != null && intent.getBooleanExtra(EXTRA_SINGLE, false);
        launchMapsUrl = intent != null ? intent.getStringExtra(EXTRA_MAPS_URL) : null;
        fallbackLat = intent != null ? intent.getDoubleExtra(EXTRA_LAT, 0.0) : 0.0;
        fallbackLng = intent != null ? intent.getDoubleExtra(EXTRA_LNG, 0.0) : 0.0;
        publishLiveIds();
    }

    private void publishLiveIds() {
        Set<Long> now = Collections.unmodifiableSet(new java.util.HashSet<>(ids));
        if (now.equals(sLiveIds)) return;
        sLiveIds = now;
        PickupNearbyMonitor.recheck();   // tujuan navigasi berubah → kandidat lokal disaring ulang
    }

    private void scheduleLaunch(long delayMs) {
        ui.removeCallbacks(launchRunnable);
        ui.postDelayed(launchRunnable, delayMs);
    }

    private void launchNow() {
        if (!pendingLaunch || isFinishing() || isDestroyed()) return;
        boolean inPip = isInPictureInPictureMode();
        if (!inPip && !getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
            // Sedang diperbesar / dibawa ke depan tapi belum RESUMED: enterPictureInPictureMode pasti
            // ditolak (→ kartu petunjuk palsu, lalu Maps menutupi layar penuh ini). pendingLaunch
            // dibiarkan — onResume yang meluncurkan.
            return;
        }
        pendingLaunch = false;
        if (!inPip) {
            // LAYAR TERBAGI (bawaan): Maps diluncurkan BERDAMPINGAN dengan panel ini. Panel TIDAK masuk
            // PiP — isinya (foto/peta + badge) tampil di bagian layarnya sendiri. HP yang menolak
            // layar terbagi (Maps menutup penuh) → onPause → cadangan jendela melayang (PiP).
            splitAttemptAt = System.currentTimeMillis();
            updateParams(false);   // jangan auto-PiP saat Maps muncul — kita yang memutuskan di onPause
            applyMode(false);
            if (!openMaps(true, true)) {
                leaving = true;
                disableAutoEnter();
                finishAndRemoveTask();
            }
            return;
        }
        if (!openMaps(true)) {
            // Tak ada aplikasi peta → jendela melayang tanpa navigasi tak ada gunanya.
            leaving = true;
            disableAutoEnter();
            finishAndRemoveTask();
            return;
        }
        if (pipFailed) showPipHintOnce(this);
    }

    /** Masuk PiP; false bila tak didukung / dimatikan / ditolak sistem — TIDAK pernah crash. */
    private boolean enterPip() {
        if (!isPipUsable(this)) return false;
        try {
            return enterPictureInPictureMode(buildParams(true));
        } catch (RuntimeException e) {
            // IllegalStateException (activity tak mendukung / keadaan tak sah), IllegalArgumentException
            // (rasio di luar batas perangkat), atau keanehan OEM — perlakukan sebagai "PiP tak bisa".
            return false;
        }
    }

    private PictureInPictureParams buildParams(boolean autoEnter) {
        PictureInPictureParams.Builder b = new PictureInPictureParams.Builder()
                .setAspectRatio(new Rational(16, 9));
        List<RemoteAction> actions = pipActions();
        if (!actions.isEmpty()) b.setActions(actions);
        if (Build.VERSION.SDK_INT >= 31) {
            // Home dari layar penuh → otomatis melayang lagi.
            b.setAutoEnterEnabled(autoEnter);
            // Isi teks, bukan video: cross-fade saat diubah ukurannya lebih rapi daripada diregang.
            b.setSeamlessResizeEnabled(false);
        }
        return b.build();
    }

    /**
     * Aksi di menu jendela melayang: "Ganti tampilan" (Detail → Foto lokasi → Peta) dan "Buka DAMIU"
     * → antrean di depan + jendela ini ditutup. Isi jendela melayang tak bisa diketuk (sentuhan
     * hanya memunculkan menu ini), jadi pergantian tampilan WAJIB lewat aksi.
     */
    private List<RemoteAction> pipActions() {
        List<RemoteAction> out = new ArrayList<>();
        try {
            Intent sw = new Intent(ACTION_SWITCH_VIEW).setPackage(getPackageName());
            PendingIntent spi = PendingIntent.getBroadcast(this, 7802, sw,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            out.add(new RemoteAction(Icon.createWithResource(this, R.drawable.ic_pip_switch_view),
                    "Ganti tampilan", "Ganti tampilan: detail, foto lokasi, peta", spi));
        } catch (Exception ignored) {
        }
        try {
            Intent i = new Intent(ACTION_OPEN_QUEUE).setPackage(getPackageName());
            PendingIntent pi = PendingIntent.getBroadcast(this, 7801, i,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            out.add(new RemoteAction(Icon.createWithResource(this, R.drawable.ic_pip_open_app),
                    "Buka DAMIU", "Buka antrean DAMIU POS", pi));
        } catch (Exception ignored) {
        }
        return out;
    }

    /** Matikan auto-PiP sebelum sengaja pergi (ke antrean / Setelan / selesai) supaya tak berkedip melayang. */
    private void disableAutoEnter() {
        updateParams(false);
    }

    /** Perbarui parameter PiP (aksi + auto-melayang Android 12+) — diam bila PiP tak bisa dipakai. */
    private void updateParams(boolean autoEnter) {
        if (Build.VERSION.SDK_INT < 31 || !isPipUsable(this)) return;
        try {
            setPictureInPictureParams(buildParams(autoEnter));
        } catch (RuntimeException ignored) {
        }
    }

    /**
     * @param fromLaunchExtras true = peluncuran pertama: rute PERSIS kiriman antrean (data segar
     *                         mungkin belum termuat). false = "Lanjut Navigasi": perhentian tersisa.
     */
    private boolean openMaps(boolean fromLaunchExtras) {
        return openMaps(fromLaunchExtras, false);
    }

    private boolean openMaps(boolean fromLaunchExtras, boolean adjacent) {
        Snapshot s = last;
        Intent i;
        if (single) {
            double lat = fallbackLat, lng = fallbackLng;
            if (!fromLaunchExtras && s != null && s.active != null && DeliveryPlanner.hasGeo(s.active)) {
                lat = DeliveryPlanner.lat(s.active);
                lng = DeliveryPlanner.lng(s.active);
            }
            if (!DeliveryNavLogic.hasGeo(lat, lng)) return false;
            i = singleNavIntent(this, lat, lng, true);
        } else {
            String url = fromLaunchExtras || s == null ? launchMapsUrl : s.routeUrl;
            if (url == null && s != null && !fromLaunchExtras) {
                Toast.makeText(this, "Tidak ada perhentian tersisa", Toast.LENGTH_SHORT).show();
                return false;
            }
            if (url == null) return false;
            i = routeIntent(this, url, true);
        }
        if (adjacent && Build.VERSION.SDK_INT >= 24) i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
        return startMaps(this, i);
    }

    /** "🧭 Lanjut Navigasi" (layar penuh): melayang lagi + Maps untuk perhentian tersisa. */
    private void continueNavigation() {
        boolean split = !isInPictureInPictureMode() && isSplitScreen();
        boolean inPip = split || isInPictureInPictureMode() || enterPip();
        pipFailed = !inPip;
        applyMode(!split && inPip);
        // Layar terbagi: Maps ke sisi seberang (atas); selain itu perilaku PiP lama.
        if (openMaps(false, split)) {
            if (pipFailed) showPipHintOnce(this);
        }
    }

    /** "📋 Kembali ke Antrian" / aksi PiP "Buka DAMIU": antrean ke depan, jendela ini ditutup. */
    private void openQueueAndClose() {
        if (isSplitScreen()) {
            exitSplitToQueue();
            return;
        }
        leaving = true;
        disableAutoEnter();
        Intent q = new Intent(this, DeliveryQueueActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        try {
            startActivity(q);
        } catch (Exception ignored) {
        }
        finishAndRemoveTask();
    }

    private void openPipSettings() {
        leaving = true;
        disableAutoEnter();
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null)));
        } catch (Exception e) {
            Toast.makeText(this, "Setelan tidak dapat dibuka", Toast.LENGTH_SHORT).show();
        }
    }

    // =====================================================================================
    // Data
    // =====================================================================================

    /** Hasil satu kali muat (thread latar) — dirender utuh di thread UI. */
    private static final class Snapshot {
        List<Long> order = new ArrayList<>();
        Transaction active;
        Transaction next;
        int k, n;
        boolean finished;
        int pendingCount;
        int noGeoCount;
        String routeUrl;
        String products = "";
        /** Uang di pintu perhentian aktif (cashback & hutang lama) — sama dgn popup Detail/Preview antrean. */
        DoorMoney money;
        /** Leg checkout yang BUKAN pintu tagih hutang lama: di mana hutang itu ditagih; "" bila tak relevan. */
        String debtElsewhere = "";
        /** Pengingat tagih leg checkout ("" untuk order biasa) — sama dgn popup antrean. */
        String legHint = "";
        /** Lokasi tujuan aktif belum punya foto SENDIRI → Selesai wajib foto dulu. */
        boolean destPhotoMissing;
        /** Foto lokasi tujuan perhentian aktif: URL server ATAU path lokal (null = tak ada). */
        String photoUrl, photoLocal;
        /** Titik perhentian tersisa (untuk peta), termasuk yang aktif. */
        List<double[]> stops = new ArrayList<>();
    }

    private void refresh() {
        if (io == null || io.isShutdown()) return;
        final List<Long> order = new ArrayList<>(ids);
        final boolean singleMode = single;
        final int g = gen;
        final Context app = getApplicationContext();
        try {
            io.execute(() -> {
                Snapshot s;
                try {
                    s = load(app, order, singleMode);
                } catch (Exception e) {
                    s = null;   // DB sibuk/terkunci — coba lagi pada penyegaran berikutnya
                }
                final Snapshot fs = s;
                ui.post(() -> {
                    if (fs == null || g != gen || isDestroyed()) return;
                    apply(fs);
                });
            });
        } catch (Exception ignored) {
            // RejectedExecutionException saat sedang ditutup
        }
    }

    private Snapshot load(Context app, List<Long> order, boolean singleMode) {
        DatabaseHelper db = DatabaseHelper.getInstance(app);
        TransactionDao dao = new TransactionDao(db);
        // Antrian Saya + Pesanan Terbuka (PENDING) dengan koordinat efektif & lokasi tujuan terisi.
        Map<Long, Transaction> queued = new HashMap<>();
        for (Transaction t : dao.getDeliveryQueue()) {
            queued.put(t.getId(), t);
        }
        Set<Long> running = singleMode ? Collections.<Long>emptySet()
                : new SettingsDao(db).getDeliveryRunningTrxIds();

        List<Long> list = new ArrayList<>(order);
        if (!singleMode) {
            // Order yang MASUK rit setelah navigasi dimulai ("Tambah ke rit") ikut dipantau di ekor.
            for (Long id : running) {
                Transaction t = queued.get(id);
                if (!list.contains(id) && t != null && DeliveryPlanner.hasGeo(t)) list.add(id);
            }
            // Urutan perhentian yang BELUM diantar mengikuti nomor rute server TERBARU (delivery_seq), bukan urutan saat
            // navigasi dimulai: server menyusun ulang rit tiap kurir bergerak / isi rit berubah. Dulu panel tetap menuju
            // perhentian lama — kasus FAIQ 2026-11-27: berdiri di depan Soto Sawah, panel & peta masih menuju Ika Sulis
            // (#1 jam 08:55, sudah #9 di urutan server). Yang sudah selesai/keluar tetap di depan (hitungan progres).
            List<Transaction> runRows = new ArrayList<>();
            for (Long id : list) {
                Transaction t = queued.get(id);
                if (t != null && running.contains(id) && DeliveryPlanner.hasGeo(t)) runRows.add(t);
            }
            boolean hasSeq = false;
            for (Transaction t : runRows) if (t.getDeliverySeq() > 0) hasSeq = true;
            if (hasSeq && runRows.size() > 1) {
                Set<Long> runIds = new java.util.HashSet<>();
                for (Transaction t : runRows) runIds.add(t.getId());
                List<Long> reordered = new ArrayList<>();
                for (Long id : list) if (!runIds.contains(id)) reordered.add(id);
                for (Transaction t : DeliveryPlanner.runRouteOrder(runRows)) reordered.add(t.getId());
                list = reordered;
            }
        }

        List<StopState> states = new ArrayList<>(list.size());
        List<Transaction> rows = new ArrayList<>(list.size());
        for (Long id : list) {
            Transaction t = queued.get(id);
            // Rit: masih anggota rit berjalan (dihentikan/dilepas = bukan perhentian lagi) dan
            // bertitik peta (yang tanpa titik tak pernah masuk rute Maps).
            boolean pending = t != null && (singleMode || (DeliveryPlanner.hasGeo(t) && running.contains(id)));
            if (!pending && singleMode && t == null) {
                // Satu order di luar Antrian Saya (mis. Preview antrean Tertunda): masih menunggu
                // diantar selama statusnya PENDING/TERTUNDA — koordinat tetap dari Intent.
                Transaction fresh = dao.getById(id);
                if (fresh != null && TransactionDao.isQueuedForDelivery(fresh.getDeliveryStatus())) {
                    t = fresh;
                    pending = true;
                }
            }
            if (pending) {
                states.add(StopState.PENDING);
            } else if (doneIds.contains(id)) {
                states.add(StopState.DONE);
            } else {
                Transaction fresh = dao.getById(id);
                if (fresh != null && Transaction.DELIVERY_DONE.equals(fresh.getDeliveryStatus())) {
                    doneIds.add(id);
                    states.add(StopState.DONE);
                } else {
                    states.add(StopState.GONE);
                }
            }
            rows.add(t);
        }

        Snapshot s = new Snapshot();
        s.order = list;
        int a = DeliveryNavLogic.activeIndex(states);
        s.active = a >= 0 ? rows.get(a) : null;
        new SettingsDao(db).set(com.crowja.damiupos.sync.LocationReporter.KEY_NAV_ACTIVE,
                String.valueOf(s.active != null ? s.active.getId() : -1L));
        int nx = DeliveryNavLogic.nextPendingIndex(states, a);
        s.next = a >= 0 && nx >= 0 ? rows.get(nx) : null;
        s.k = DeliveryNavLogic.progressNumber(states);
        s.n = DeliveryNavLogic.trackedCount(states);
        s.finished = DeliveryNavLogic.isRitFinished(states);

        List<double[]> pts = new ArrayList<>();
        for (int i = 0; i < states.size(); i++) {
            Transaction t = rows.get(i);
            if (states.get(i) == StopState.PENDING && t != null && DeliveryPlanner.hasGeo(t)) {
                pts.add(new double[]{DeliveryPlanner.lat(t), DeliveryPlanner.lng(t)});
            }
        }
        s.pendingCount = pts.size();
        s.stops = pts;
        // Navigasi PER TITIK (owner 2026-10-18): Maps hanya diberi perhentian AKTIF. Setelah ditandai
        // Selesai, antrean menyusun ulang sisa rute (terpendek + prioritas web terbaru) lalu meluncurkan
        // navigasi ke titik berikutnya — bukan satu rute 10 tujuan yang urutannya beku.
        if (!singleMode && s.active != null && DeliveryPlanner.hasGeo(s.active)) {
            List<double[]> one = new ArrayList<>();
            one.add(new double[]{DeliveryPlanner.lat(s.active), DeliveryPlanner.lng(s.active)});
            s.routeUrl = DeliveryNavLogic.buildDirUrl(one, true);
        } else {
            s.routeUrl = DeliveryNavLogic.buildDirUrl(pts, true);
        }

        if (!singleMode) {
            for (Long id : running) {
                Transaction t = queued.get(id);
                if (t != null && !DeliveryPlanner.hasGeo(t)) s.noGeoCount++;
            }
        }
        if (s.active != null) {
            s.products = productLine(db, s.active);
            loadDoorMoney(db, s.active, s);
            resolvePhoto(db, s.active, s);
        }
        return s;
    }

    /**
     * Yang DITAGIH di pintu perhentian aktif: total_harga − saldo cashback yang sudah memotongnya +
     * hutang lama yang ditagih di pintu ini. Dibaca lewat helper yang SAMA dengan popup Detail /
     * Preview antrean (cashbackSummaryText / debtSummaryText), jadi kurir tak melihat dua angka berbeda.
     */
    private static void loadDoorMoney(DatabaseHelper db, Transaction t, Snapshot s) {
        DeliveryQueueActivity.PriorDebt pd = DeliveryQueueActivity.priorDebtFor(db, t);
        // Saldo cashback + saldo komisi, dengan nama saldonya (order reseller: "saldo komisi").
        s.money = DeliveryQueueActivity.doorMoneyFor(db, t, pd);
        if (pd.amount > 0 && !pd.here() && pd.door != null) {
            s.debtElsewhere = CheckoutStrukText.oldDebtElsewhereLine(pd.door, DeliveryNavLogic.rupiah(pd.amount));
        }
        s.legHint = DeliveryQueueActivity.checkoutCollectHint(t);
    }

    /**
     * Foto lokasi TUJUAN — cermin Preview antrean (showQueuePreview): foto lokasi yang namanya cocok
     * dengan tujuan order menang, lalu foto rumah pelanggan. Tujuan reseller: tanpa cadangan (foto
     * rumah afiliasi bukan tujuannya).
     */
    private static void resolvePhoto(DatabaseHelper db, Transaction t, Snapshot s) {
        if (t.isResellerDestination() || t.getCustomerId() <= 0) return;
        Customer c = new CustomerDao(db).getByIdMerged(t.getCustomerId());
        if (c == null) return;
        // Gerbang Selesai memakai foto LOKASI TUJUAN (tampilan boleh jatuh ke foto rumah, gerbang tidak).
        s.destPhotoMissing = !c.hasPhotoForDest(t.getDeliveryDestName())
                && !com.crowja.damiupos.db.DestPhotoMemo.recentlyTaken(t.getCustomerId(), t.getDeliveryDestName());
        String dn = clean(t.getDeliveryDestName());
        if (!dn.isEmpty() && c.getLocations() != null) {
            for (Customer.Location l : c.getLocations()) {
                if (l == null || !dn.equalsIgnoreCase(clean(l.name))) continue;
                String p = clean(l.photo);
                if (p.isEmpty() && l.photos != null && !l.photos.isEmpty()) p = clean(l.photos.get(0));
                if (p.startsWith("http")) {
                    s.photoUrl = p;
                    return;
                }
                if (!p.isEmpty() && new java.io.File(p).exists()) {
                    s.photoLocal = p;
                    return;
                }
                break;
            }
        }
        String lp = clean(c.getPhotoPath());
        if (!lp.isEmpty() && new java.io.File(lp).exists()) {
            s.photoLocal = lp;
            return;
        }
        String u = clean(c.getPhotoUrl());
        if (u.startsWith("http")) s.photoUrl = u;
    }

    /** "MIN ×2 · RO ×1" — slug produk (cermin kapsul kartu antrean), cadangan nama dipotong. */
    private static String productLine(DatabaseHelper db, Transaction t) {
        List<TransactionItem> items = t.getItems();
        if (items == null || items.isEmpty()) return "";
        Map<String, Product> byName = new HashMap<>();
        try {
            for (Product p : new ProductDao(db).getAll()) {
                String k = normName(p.getName());
                if (!k.isEmpty()) byName.put(k, p);
            }
        } catch (Exception ignored) {
        }
        List<String> labels = new ArrayList<>();
        List<Integer> qtys = new ArrayList<>();
        for (TransactionItem it : items) {
            if (it == null) continue;
            Product p = byName.get(normName(it.productName));
            String slug = p != null ? p.getSlug() : null;
            String label;
            if (slug != null && !slug.trim().isEmpty()) {
                label = slug.trim();
            } else {
                String nm = it.productName != null ? it.productName.trim() : "";
                label = nm.isEmpty() ? "Galon" : (nm.length() <= 10 ? nm : nm.substring(0, 10).trim() + "…");
            }
            labels.add(label);
            qtys.add(it.jumlah);
        }
        return DeliveryNavLogic.productSummary(labels, qtys);
    }

    private static String normName(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ").toLowerCase(Locale.getDefault());
    }

    // =====================================================================================
    // Tampilan
    // =====================================================================================

    private void bindViews() {
        pipCompact = findViewById(R.id.pipCompact);
        fullRoot = findViewById(R.id.fullRoot);
        pipHintCard = findViewById(R.id.pipHintCard);
        btnLanjut = findViewById(R.id.btnLanjutNavigasi);
        tvPipStop = findViewById(R.id.tvPipStop);
        tvPipName = findViewById(R.id.tvPipName);
        tvPipGalon = findViewById(R.id.tvPipGalon);
        tvPipPay = findViewById(R.id.tvPipPay);
        tvFullStop = findViewById(R.id.tvFullStop);
        tvFullName = findViewById(R.id.tvFullName);
        tvFullLoc = findViewById(R.id.tvFullLoc);
        tvFullGalon = findViewById(R.id.tvFullGalon);
        tvFullProducts = findViewById(R.id.tvFullProducts);
        tvFullPay = findViewById(R.id.tvFullPay);
        tvFullPayHint = findViewById(R.id.tvFullPayHint);
        tvFullNext = findViewById(R.id.tvFullNext);
        tvFullNoGeo = findViewById(R.id.tvFullNoGeo);
        tvPipHint = findViewById(R.id.tvPipHint);
        tvPickupNearby = findViewById(R.id.tvPickupNearby);
        if (tvPickupNearby != null) tvPickupNearby.setOnClickListener(v -> onPickupBannerTap());
        btnLanjut.setOnClickListener(v -> continueNavigation());
        View btnSelesaiTitik = findViewById(R.id.btnSelesaiTitik);
        if (btnSelesaiTitik != null) btnSelesaiTitik.setOnClickListener(v -> completeActiveStop());
        View btnLewatiTitik = findViewById(R.id.btnLewatiTitik);
        if (btnLewatiTitik != null) btnLewatiTitik.setOnClickListener(v -> skipActiveStop());
        View btnGagalTitik = findViewById(R.id.btnGagalTitik);
        if (btnGagalTitik != null) btnGagalTitik.setOnClickListener(v -> failActiveStop());
        View btnModeKeliling = findViewById(R.id.btnModeKelilingTitik);
        if (btnModeKeliling != null) {
            btnModeKeliling.setOnClickListener(v -> startActivity(new Intent(this, IderModeActivity.class)));
        }
        View btnUpdateFoto = findViewById(R.id.btnUpdateFotoTitik);
        if (btnUpdateFoto != null) btnUpdateFoto.setOnClickListener(v -> updateActiveStopPhoto());
        findViewById(R.id.btnKembaliAntrian).setOnClickListener(v -> openQueueAndClose());
        findViewById(R.id.btnPipSettings).setOnClickListener(v -> openPipSettings());
        tvPipName.setText("Memuat…");
        pipMedia = findViewById(R.id.pipMedia);
        ivPipPhoto = findViewById(R.id.ivPipPhoto);
        webPipMap = findViewById(R.id.webPipMap);
        tvPipMediaEmpty = findViewById(R.id.tvPipMediaEmpty);
        tvPipMediaLabel = findViewById(R.id.tvPipMediaLabel);
        btnGantiTampilan = findViewById(R.id.btnGantiTampilan);
        btnGantiTampilan.setOnClickListener(v -> cycleView());
        // Ganti tampilan kini HANYA lewat tombol panah melayang (owner 2026-10-18): ketukan & cubitan
        // di foto/peta dipakai untuk zoom/geser dengan jari.
        setupPhotoZoom();
        try {
            pipView = DeliveryNavLogic.sanitizePipView(
                    getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_PIP_VIEW, DeliveryNavLogic.PIP_VIEW_PHOTO));
        } catch (Exception ignored) {
        }
        try {
            android.webkit.WebSettings ws = webPipMap.getSettings();
            ws.setJavaScriptEnabled(true);
            ws.setDomStorageEnabled(true);
            ws.setUserAgentString(MapTiles.userAgent());
        } catch (Exception ignored) {
        }
    }

    private void applyMode(boolean inPip) {
        boolean detail = pipView == DeliveryNavLogic.PIP_VIEW_DETAIL;
        // Layar terbagi (split screen di samping Maps): tampilan Foto/Peta juga berlaku di sini —
        // panel media mengisi bagiannya; ketuk panel = ganti tampilan (sampai kembali ke Detail).
        boolean split = !inPip && isSplitScreen();
        boolean media = !detail && (inPip || split);
        pipCompact.setVisibility(inPip && detail ? View.VISIBLE : View.GONE);
        pipMedia.setVisibility(media ? View.VISIBLE : View.GONE);
        pipMedia.setClickable(split);
        btnGantiTampilan.setText("🔄 Tampilan: " + DeliveryNavLogic.pipViewLabel(pipView));
        renderMedia();
        fullRoot.setVisibility(inPip || media ? View.GONE : View.VISIBLE);
        boolean showHint = !inPip && (pipFailed || !isPipUsable(this));
        pipHintCard.setVisibility(showHint ? View.VISIBLE : View.GONE);
        if (showHint) {
            tvPipHint.setText(isPipUsable(this)
                    ? "Jendela melayang tidak bisa dibuka saat ini. Ringkasan perhentian tetap ada di layar ini."
                    : pipHintText(this));
        }
        renderPickupBanner();
    }

    // =====================================================================================
    // 📥 Galon kembali di sekitar rute (PickupNearbyMonitor)
    // =====================================================================================

    /**
     * Pita oranye BERKEDIP di atas wujud mana pun (melayang / layar terbagi / layar penuh) selama ada
     * peringatan galon kembali: "📥 Galon kembali dekat: {nama} · {d} m". Ringkas (22 dp saat melayang),
     * isi panel turun setinggi pita supaya tak ada yang tertutup (✕/⇆ layar terbagi, judul layar penuh).
     */
    private void renderPickupBanner() {
        if (tvPickupNearby == null || isDestroyed()) return;
        PickupNearbyLogic.Alert a = PickupNearbyMonitor.currentAlert();
        boolean inPip;
        try {
            inPip = isInPictureInPictureMode();
        } catch (RuntimeException e) {
            inPip = false;
        }
        int h = 0;
        if (a != null) {
            h = Math.round((inPip ? 22 : 44) * getResources().getDisplayMetrics().density);
            tvPickupNearby.setText(PickupNearbyLogic.bannerText(a.cand.name, a.distanceM));
            tvPickupNearby.setContentDescription("Galon kembali dekat: " + a.cand.name + ". Ketuk untuk mengambil.");
            android.view.ViewGroup.LayoutParams lp = tvPickupNearby.getLayoutParams();
            if (lp != null && lp.height != h) {
                lp.height = h;
                tvPickupNearby.setLayoutParams(lp);
            }
            if (tvPickupNearby.getVisibility() != View.VISIBLE) {
                tvPickupNearby.setVisibility(View.VISIBLE);
                restartPickupBlink();
            }
        } else if (tvPickupNearby.getVisibility() != View.GONE) {
            tvPickupNearby.setVisibility(View.GONE);
            ui.removeCallbacks(pickupBlink);
        }
        for (View v : new View[]{pipCompact, pipMedia, fullRoot}) {
            if (v == null || !(v.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)) continue;
            android.view.ViewGroup.MarginLayoutParams mlp = (android.view.ViewGroup.MarginLayoutParams) v.getLayoutParams();
            if (mlp.topMargin != h) {
                mlp.topMargin = h;
                v.setLayoutParams(mlp);
            }
        }
    }

    private void restartPickupBlink() {
        ui.removeCallbacks(pickupBlink);
        if (tvPickupNearby == null || tvPickupNearby.getVisibility() != View.VISIBLE) return;
        pickupBlinkDark = false;
        tvPickupNearby.setBackgroundColor(PICKUP_BG);
        ui.postDelayed(pickupBlink, PICKUP_BLINK_MS);
    }

    /**
     * Ketuk pita = "📥 Ambil": antrean dibuka layar penuh dengan alur Selesai pickup. Sama seperti
     * "✅ Selesai" panel: layar terbagi ditutup DULU (antrean tak boleh ikut masuk ke panel), lalu antrean.
     */
    private void onPickupBannerTap() {
        PickupNearbyLogic.Alert a = PickupNearbyMonitor.currentAlert();
        if (a == null) {
            renderPickupBanner();
            return;
        }
        PickupNearbyMonitor.markActed(this, a.cand.key);
        final Intent q = PickupNearbyMonitor.ambilIntent(this, a.cand, true);
        final Context app = getApplicationContext();
        leaving = true;
        disableAutoEnter();
        if (isSplitScreen()) {
            finishAndRemoveTask();
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    app.startActivity(q);
                } catch (Exception ignored) {
                }
            }, 350L);
            return;
        }
        try {
            startActivity(q);
        } catch (Exception ignored) {
        }
        finishAndRemoveTask();
    }

    private void apply(Snapshot s) {
        last = s;
        for (Long id : s.order) {
            if (!ids.contains(id)) ids.add(id);
        }
        publishLiveIds();
        render(s);
        if (s.active == null) {
            if (!finishScheduled) {
                finishScheduled = true;
                ui.postDelayed(finishRunnable, FINISH_DELAY_MS);
            }
        } else if (finishScheduled) {
            finishScheduled = false;
            ui.removeCallbacks(finishRunnable);
        }
    }

    private void render(Snapshot s) {
        Transaction t = s.active;
        if (t == null) {
            String head = s.finished ? (single ? "Pengiriman selesai ✓" : "Rit selesai ✓") : "Tidak ada perhentian aktif";
            String sub = s.finished ? (single ? "Order sudah ditandai Selesai" : "Semua perhentian sudah diantar")
                    : (single ? "Order tidak ada di antrean lagi" : "Rit dihentikan atau order dipindah");
            tvPipStop.setText(single ? "🧭 Navigasi" : "🧭 Rit");
            tvPipName.setText(head);
            tvPipGalon.setText(sub);
            tvPipPay.setText("");
            tvFullStop.setText("");
            tvFullName.setText(head);
            tvFullLoc.setVisibility(View.GONE);
            tvFullGalon.setText(sub);
            tvFullProducts.setVisibility(View.GONE);
            tvFullPay.setText("");
            tvFullPayHint.setVisibility(View.GONE);
            tvFullNext.setVisibility(View.GONE);
            tvFullNoGeo.setVisibility(View.GONE);
            btnLanjut.setVisibility(View.GONE);
            View rowWizardGone = findViewById(R.id.rowWizard);
            if (rowWizardGone != null) rowWizardGone.setVisibility(View.GONE);
            View btnGagalGone = findViewById(R.id.btnGagalTitik);
            if (btnGagalGone != null) btnGagalGone.setVisibility(View.GONE);
            View btnFotoGone = findViewById(R.id.btnUpdateFotoTitik);
            if (btnFotoGone != null) btnFotoGone.setVisibility(View.GONE);
            mediaLabel = head;
            mediaName = head;
            mediaProducts = "";
            mediaTotal = "";
            mediaNote = "";
            renderMedia();
            return;
        }
        btnLanjut.setVisibility(View.VISIBLE);
        View rowWizard = findViewById(R.id.rowWizard);
        if (rowWizard != null) rowWizard.setVisibility(View.VISIBLE);
        View btnLewati = findViewById(R.id.btnLewatiTitik);
        if (btnLewati != null) btnLewati.setVisibility(!single && s.pendingCount > 1 ? View.VISIBLE : View.GONE);
        View btnGagal = findViewById(R.id.btnGagalTitik);
        if (btnGagal != null) btnGagal.setVisibility(!single && DeliveryQueueActivity.canReportFailed(t) ? View.VISIBLE : View.GONE);
        View btnFoto = findViewById(R.id.btnUpdateFotoTitik);
        if (btnFoto != null) btnFoto.setVisibility(t.getCustomerId() > 0L ? View.VISIBLE : View.GONE);

        String name = t.getCustomerName() != null && !t.getCustomerName().trim().isEmpty()
                ? t.getCustomerName().trim() : "Pelanggan";
        String loc = clean(t.getDeliveryDestName());
        String stop = single ? "🧭 Navigasi" : "Perhentian " + s.k + "/" + s.n;

        boolean pickup = DeliveryPlanner.isPickupOnly(t);
        String galon = (pickup ? "↩ Ambil " : "💧 ") + t.getJumlahGalon() + " galon";

        boolean cashBon = t.getCatatan() != null && t.getCatatan().contains(TransactionDao.CASH_BON_MARKER);
        PayKind kind = DeliveryNavLogic.payKind(t.getTotalHarga(), t.getPaymentMethod(), t.isMarkedLunas(), cashBon);
        DoorMoney money = s.money != null ? s.money : DoorMoney.plain(t.getTotalHarga());
        PayKind shown = DeliveryNavLogic.displayKind(kind, money);
        // Angka = yang DITAGIH di pintu (setelah saldo cashback, + hutang lama pintu ini) — bukan
        // total_harga kotor; rinciannya di layar penuh.
        String pay = "💰 " + DeliveryNavLogic.payLine(kind, money, t.getPaymentMethodLabel());

        // ---- jendela melayang (ringkas) ----
        tvPipStop.setText(loc.isEmpty() ? stop : stop + " · 📍 " + loc);
        tvPipName.setText("👤 " + name);
        // Kapsul produk hanya bila muat pendek — jumlah galon harus tetap besar terbaca; rincian
        // lengkapnya ada di layar penuh.
        String galonWithProducts = galon + " · " + s.products;
        tvPipGalon.setText(!s.products.isEmpty() && galonWithProducts.length() <= 24 ? galonWithProducts : galon);
        tvPipPay.setText(pay);
        tvPipPay.setTextColor(pipPayColor(shown));
        mediaLabel = name + " · " + DeliveryNavLogic.payLine(kind, money, t.getPaymentMethodLabel());
        mediaName = name;
        mediaProducts = s.products != null && !s.products.isEmpty() ? s.products : galon.replace("💧 ", "");
        mediaTotal = DeliveryNavLogic.payLine(kind, money, t.getPaymentMethodLabel());
        String note = ReceiptActivity.customerNote(t.getCatatan());
        mediaNote = note != null ? note.trim() : "";
        renderMedia();

        // ---- layar penuh ----
        tvFullStop.setText(single ? "🧭 Navigasi ke pelanggan" : "Perhentian " + s.k + " dari " + s.n);
        tvFullName.setText("👤 " + name);
        String addr = clean(t.getCustomerAddress());
        if (!loc.isEmpty()) {
            tvFullLoc.setText("📍 " + PickupLocationLogic.destPrefix(pickup) + loc);
            tvFullLoc.setVisibility(View.VISIBLE);
        } else if (!addr.isEmpty()) {
            tvFullLoc.setText("🏠 " + addr);
            tvFullLoc.setVisibility(View.VISIBLE);
        } else {
            tvFullLoc.setVisibility(View.GONE);
        }
        tvFullGalon.setText(galon);
        tvFullProducts.setText(s.products);
        tvFullProducts.setVisibility(s.products.isEmpty() ? View.GONE : View.VISIBLE);
        String fullPay = pay;
        if (kind == PayKind.COLLECT) {
            // Total tagihan jelas: pesanan + hutang lama (dengan tanggalnya) dalam satu baris.
            String cs = DeliveryNavLogic.collectSummary(money, DeliveryQueueActivity.debtDayLabel(DatabaseHelper.getInstance(this), t));
            if (!cs.isEmpty()) fullPay = cs;
        }
        tvFullPay.setText(fullPay);
        tvFullPay.setTextColor(fullPayColor(shown));
        StringBuilder hintSb = new StringBuilder(DeliveryNavLogic.payHint(kind, money));
        // 🧺 Leg checkout: hutang lama ditagih di pintu lain / tagih hanya lokasi ini — kalimat yang
        // sama dengan popup Detail Order & Tandai Selesai.
        for (String extra : new String[]{s.debtElsewhere, s.legHint}) {
            if (extra == null || extra.trim().isEmpty()) continue;
            if (hintSb.length() > 0) hintSb.append('\n');
            hintSb.append(extra.trim());
        }
        String hint = hintSb.toString();
        tvFullPayHint.setText(hint);
        tvFullPayHint.setVisibility(hint.isEmpty() ? View.GONE : View.VISIBLE);

        if (s.next != null) {
            String nn = s.next.getCustomerName() != null ? s.next.getCustomerName().trim() : "";
            tvFullNext.setText("➡ Berikutnya: " + (nn.isEmpty() ? "Pelanggan" : nn));
            tvFullNext.setVisibility(View.VISIBLE);
        } else {
            tvFullNext.setVisibility(View.GONE);
        }
        if (s.noGeoCount > 0) {
            tvFullNoGeo.setText("⚠ " + s.noGeoCount + " order rit belum punya titik peta (tak masuk rute) — cek di antrean.");
            tvFullNoGeo.setVisibility(View.VISIBLE);
        } else {
            tvFullNoGeo.setVisibility(View.GONE);
        }
    }

    // =====================================================================================
    // Tampilan melayang Foto lokasi / Peta
    // =====================================================================================

    /**
     * Layar terbagi: baris badge di bawah foto/peta — nama, kapsul produk ("MIN ×2", "BIO ×1") dan
     * TOTAL tagihan — supaya panel ±¼ layar tetap menjawab "antar apa & tagih berapa".
     */
    /** Dua tombol bulat melayang (pojok kanan atas foto/peta): ✕ keluar split, ⇆ ganti tampilan. */
    private void bindFloatingButtons(boolean show) {
        if (fabExitSplit == null) {
            fabExitSplit = floatingRound("✕", 0xFFB91C1C);
            fabExitSplit.setContentDescription("Keluar dari layar terbagi");
            fabExitSplit.setOnClickListener(v -> exitSplitToQueue());
            fabCycleView = floatingRound("⇆", 0xFF0D47A1);
            fabCycleView.setContentDescription("Ganti tampilan foto / peta / detail");
            fabCycleView.setOnClickListener(v -> cycleView());
            float d = getResources().getDisplayMetrics().density;
            int size = Math.round(48 * d), m = Math.round(10 * d);
            android.widget.FrameLayout.LayoutParams a = new android.widget.FrameLayout.LayoutParams(size, size,
                    android.view.Gravity.TOP | android.view.Gravity.END);
            a.setMargins(m, m, m, m);
            android.widget.FrameLayout.LayoutParams b = new android.widget.FrameLayout.LayoutParams(size, size,
                    android.view.Gravity.TOP | android.view.Gravity.END);
            b.setMargins(m, m + size + m, m, m);
            ((android.widget.FrameLayout) pipMedia).addView(fabExitSplit, a);
            ((android.widget.FrameLayout) pipMedia).addView(fabCycleView, b);
            // 📷 Koreksi foto lokasi: foto baru jadi foto PERTAMA lokasi tujuan, foto lama digeser ke belakang.
            fabPhotoFix = floatingRound("📷", 0xFF0D47A1);
            fabPhotoFix.setContentDescription("Koreksi foto lokasi");
            fabPhotoFix.setOnClickListener(v -> CustomerFormActivity.askQuickCapture(this, this::runFixMode));
            android.widget.FrameLayout.LayoutParams cp = new android.widget.FrameLayout.LayoutParams(size, size,
                    android.view.Gravity.TOP | android.view.Gravity.START);
            cp.setMargins(m, m, m, m);
            ((android.widget.FrameLayout) pipMedia).addView(fabPhotoFix, cp);
        }
        int vis = show ? View.VISIBLE : View.GONE;
        fabExitSplit.setVisibility(photoFullscreen ? View.GONE : vis);
        fabCycleView.setVisibility(photoFullscreen ? View.GONE : vis);
        boolean canFix = last != null && last.active != null && last.active.getCustomerId() > 0
                && !last.active.isResellerDestination();
        fabPhotoFix.setVisibility(photoFullscreen || !canFix ? View.GONE : vis);
        if (show) {
            fabExitSplit.bringToFront();
            fabCycleView.bringToFront();
            fabPhotoFix.bringToFront();
        }
    }

    /** 📷 ketuk: buka kamera (izin dulu bila perlu) untuk foto lokasi perhentian aktif. */
    /** null = tanya soal koordinat sesudah foto (alur wajib foto saat Selesai). */
    private String fixMode;

    private void runFixMode(String mode) {
        if (CustomerFormActivity.QUICK_LOCATION.equals(mode)) {
            openActiveStopForm(mode);
            return;
        }
        fixMode = mode;
        startFixPhoto();
    }

    private void startFixPhoto() {
        Transaction a = last != null ? last.active : null;
        if (a == null || a.getCustomerId() <= 0) return;
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.CAMERA}, REQ_FIX_PHOTO_PERM);
            return;
        }
        try {
            // Kamera in-app "Ambil Foto & Koordinat" (ada tombol Batal; shutter baru aktif saat GPS akurat) —
            // sama dengan alur foto pelanggan, jadi foto koreksi selalu membawa koordinat yang bisa dipercaya.
            fixPhotoPath = "";
            fixCustomerId = a.getCustomerId();
            fixDestName = a.getDeliveryDestName();
            startActivityForResult(new Intent(this, PhotoCoordinateActivity.class), REQ_FIX_PHOTO);
        } catch (Exception e) {
            Toast.makeText(this, "Kamera tidak bisa dibuka.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_FIX_PHOTO_PERM) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) startFixPhoto();
            else Toast.makeText(this, "Izin kamera diperlukan untuk foto lokasi.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_FIX_PHOTO) return;
        fixPhotoPath = null;
        if (resultCode != RESULT_OK || data == null) {
            fixMode = null;
        }
        if (resultCode != RESULT_OK || data == null) {   // Batal → Selesai juga batal (foto wajib)
            if (completeAfterFixPhoto) Toast.makeText(this, "Pesanan belum diselesaikan — foto lokasi wajib.", Toast.LENGTH_LONG).show();
            completeAfterFixPhoto = false;
            return;
        }
        final String path = data.getStringExtra(PhotoCoordinateActivity.EXTRA_PHOTO_PATH);
        if (path == null || !new java.io.File(path).exists()) return;
        final double lat = data.getDoubleExtra(PhotoCoordinateActivity.EXTRA_LAT, 0);
        final double lng = data.getDoubleExtra(PhotoCoordinateActivity.EXTRA_LNG, 0);
        final float acc = (float) data.getDoubleExtra(PhotoCoordinateActivity.EXTRA_ACCURACY, data.getFloatExtra(PhotoCoordinateActivity.EXTRA_ACCURACY, 0f));
        final long cust = fixCustomerId;
        final String dest = fixDestName;
        final String mode = fixMode;
        fixMode = null;
        if ((lat == 0 && lng == 0) || CustomerFormActivity.QUICK_PHOTO.equals(mode)) {
            uploadFixPhoto(path, cust, dest, null);
            return;
        }
        if (mode != null) {
            uploadFixPhoto(path, cust, dest, new double[]{lat, lng});
            return;
        }
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("📍 Simpan koordinat juga?")
                .setMessage("Foto lokasi akan dijadikan foto pertama.\n\nSimpan juga koordinat GPS saat foto diambil sebagai titik lokasi ini?\n"
                        + String.format(java.util.Locale.US, "%.6f, %.6f", lat, lng) + (acc > 0 ? String.format(java.util.Locale.US, " (±%.0f m)", acc) : ""))
                .setCancelable(false)
                .setPositiveButton("Ya, simpan koordinat", (d, w) -> uploadFixPhoto(path, cust, dest, new double[]{lat, lng}))
                .setNegativeButton("Foto saja", (d, w) -> uploadFixPhoto(path, cust, dest, null))
                .show();
    }

    /** Unggah (720p) ke lokasi tujuan dgn prepend=1 → server menjadikannya foto pertama; tampil langsung di panel. */
    private void uploadFixPhoto(String path, long customerId, String destName, double[] coords) {
        Toast.makeText(this, "Mengunggah foto lokasi…", Toast.LENGTH_SHORT).show();
        final Context app = getApplicationContext();
        new Thread(() -> {
            String err = null;
            try {
                DatabaseHelper db = DatabaseHelper.getInstance(app);
                CustomerDao cdao = new CustomerDao(db);
                String custUuid = cdao.getSyncUuidById(customerId);
                Customer c = cdao.getByIdMerged(customerId);
                String locId = "primary";
                String dn = clean(destName);
                if (c != null && c.getLocations() != null) {
                    for (Customer.Location l : c.getLocations()) {
                        if (l != null && !dn.isEmpty() && dn.equalsIgnoreCase(clean(l.name)) && l.id != null && !l.id.isEmpty()) {
                            locId = l.id;
                            break;
                        }
                    }
                }
                if (custUuid == null || custUuid.isEmpty()) throw new IllegalStateException("Pelanggan belum tersinkron.");
                java.io.File tmp = new java.io.File(new java.io.File(path).getParentFile(), "loc_upl_" + System.nanoTime() + ".jpg");
                java.io.File up = com.crowja.damiupos.util.BitmapUtils.compressForUpload(path, tmp, 1280, 85) ? tmp : new java.io.File(path);
                new com.crowja.damiupos.sync.SyncApi(new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(db)))
                        .uploadLocationPhoto(custUuid, locId, up, true, coords);
                if (tmp.exists()) tmp.delete();
            } catch (IllegalStateException e) {
                err = e.getMessage();
            } catch (Exception e) {
                err = "Gagal mengunggah foto — periksa koneksi internet.";
            }
            final String fErr = err;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (fErr != null) {
                    Toast.makeText(this, fErr, Toast.LENGTH_LONG).show();
                    if (completeAfterFixPhoto) {
                        // Sinyal jelek di lokasi: jangan kunci kurir — boleh selesaikan tanpa foto terunggah.
                        completeAfterFixPhoto = false;
                        new androidx.appcompat.app.AlertDialog.Builder(this)
                                .setTitle("Foto gagal diunggah")
                                .setMessage(fErr + "\n\nSelesaikan pesanan tanpa foto lokasi?")
                                .setPositiveButton("Selesaikan saja", (d, w) -> doCompleteActiveStop())
                                .setNegativeButton("Batal", null)
                                .show();
                    }
                    return;
                }
                Toast.makeText(this, "📷 Foto lokasi diperbarui (jadi foto pertama).", Toast.LENGTH_LONG).show();
                com.crowja.damiupos.db.DestPhotoMemo.markTaken(customerId, destName);
                if (last != null) last.destPhotoMissing = false;
                if (last != null) {
                    last.photoLocal = path;
                    last.photoUrl = null;
                    render(last);
                }
                com.crowja.damiupos.sync.SyncScheduler.syncNow(app);
                if (completeAfterFixPhoto) {
                    completeAfterFixPhoto = false;
                    doCompleteActiveStop();
                }
            });
        }).start();
    }

    private TextView floatingRound(String glyph, int fg) {
        TextView tv = new TextView(this);
        tv.setText(glyph);
        tv.setTextSize(22f);
        tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        tv.setTextColor(fg);
        tv.setGravity(android.view.Gravity.CENTER);
        tv.setClickable(true);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(0xF2FFFFFF);
        g.setStroke(Math.round(getResources().getDisplayMetrics().density), 0x33000000);
        tv.setBackground(g);
        tv.setElevation(6 * getResources().getDisplayMetrics().density);
        return tv;
    }

    /**
     * Foto lokasi bisa dicubit (zoom 1–5×) & digeser saat diperbesar; ketuk dua kali = kembali normal.
     * Memakai skala/geser View (bingkai FrameLayout memotongnya), tanpa pustaka tambahan.
     */
    private void setupPhotoZoom() {
        final android.view.ScaleGestureDetector sg = new android.view.ScaleGestureDetector(this,
                new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(android.view.ScaleGestureDetector det) {
                        float sc = Math.max(1f, Math.min(5f, ivPipPhoto.getScaleX() * det.getScaleFactor()));
                        ivPipPhoto.setScaleX(sc);
                        ivPipPhoto.setScaleY(sc);
                        clampPhotoPan();
                        return true;
                    }
                });
        final android.view.GestureDetector gd = new android.view.GestureDetector(this,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(android.view.MotionEvent e) {
                        return true;
                    }

                    @Override
                    public boolean onScroll(android.view.MotionEvent e1, android.view.MotionEvent e2, float dx, float dy) {
                        if (ivPipPhoto.getScaleX() <= 1f) return false;
                        ivPipPhoto.setTranslationX(ivPipPhoto.getTranslationX() - dx);
                        ivPipPhoto.setTranslationY(ivPipPhoto.getTranslationY() - dy);
                        clampPhotoPan();
                        return true;
                    }

                    @Override
                    public boolean onSingleTapConfirmed(android.view.MotionEvent e) {
                        togglePhotoFullscreen();
                        return true;
                    }

                    @Override
                    public boolean onDoubleTap(android.view.MotionEvent e) {
                        resetPhotoZoom();
                        return true;
                    }
                });
        ivPipPhoto.setOnTouchListener((v, ev) -> {
            sg.onTouchEvent(ev);
            gd.onTouchEvent(ev);
            return true;
        });
    }

    /** Ketuk foto = layar penuh foto (utuh, tanpa label/tombol/bar sistem); ketuk lagi = kembali. */
    private boolean photoFullscreen = false;

    private void togglePhotoFullscreen() {
        if (pipMedia == null || isInPictureInPictureMode()) return;
        photoFullscreen = !photoFullscreen;
        android.view.ViewGroup g = (android.view.ViewGroup) pipMedia;
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c == ivPipPhoto) continue;
            if (photoFullscreen) {
                c.setTag(R.id.pipMedia, c.getVisibility());
                c.setVisibility(View.GONE);
            } else if (c.getTag(R.id.pipMedia) instanceof Integer) {
                c.setVisibility((Integer) c.getTag(R.id.pipMedia));
            }
        }
        resetPhotoZoom();
        ivPipPhoto.setScaleType(photoFullscreen ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
        pipMedia.setBackgroundColor(photoFullscreen ? 0xFF000000 : 0x00000000);
        try {
            androidx.core.view.WindowInsetsControllerCompat wc =
                    androidx.core.view.WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            if (photoFullscreen) {
                wc.setSystemBarsBehavior(androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                wc.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars());
            } else {
                wc.show(androidx.core.view.WindowInsetsCompat.Type.systemBars());
            }
        } catch (Exception ignored) {
        }
    }

    private void clampPhotoPan() {
        float sc = ivPipPhoto.getScaleX();
        float maxX = ivPipPhoto.getWidth() * (sc - 1f) / 2f, maxY = ivPipPhoto.getHeight() * (sc - 1f) / 2f;
        ivPipPhoto.setTranslationX(Math.max(-maxX, Math.min(maxX, ivPipPhoto.getTranslationX())));
        ivPipPhoto.setTranslationY(Math.max(-maxY, Math.min(maxY, ivPipPhoto.getTranslationY())));
    }

    private void resetPhotoZoom() {
        if (ivPipPhoto == null) return;
        ivPipPhoto.setScaleX(1f);
        ivPipPhoto.setScaleY(1f);
        ivPipPhoto.setTranslationX(0f);
        ivPipPhoto.setTranslationY(0f);
    }

    private void bindMediaChips(boolean show) {
        if (pipMedia == null) return;
        if (llMediaChips == null) {
            llMediaChips = new android.widget.LinearLayout(this);
            llMediaChips.setOrientation(android.widget.LinearLayout.VERTICAL);
            llMediaChips.setBackgroundColor(0xCC0D47A1);
            int pad = Math.round(6 * getResources().getDisplayMetrics().density);
            llMediaChips.setPadding(pad, pad, pad, pad);
            android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(-1, -2,
                    android.view.Gravity.BOTTOM);
            ((android.widget.FrameLayout) pipMedia).addView(llMediaChips, lp);
        }
        bindFloatingButtons(show);
        if (!show || mediaName.isEmpty()) {
            llMediaChips.setVisibility(View.GONE);
            return;
        }
        llMediaChips.setVisibility(photoFullscreen ? View.GONE : View.VISIBLE);
        llMediaChips.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        // Baris 1: nama pelanggan + tombol keluar dari layar terbagi.
        android.widget.LinearLayout top = new android.widget.LinearLayout(this);
        top.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        top.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView name = new TextView(this);
        name.setText("👤 " + mediaName);
        name.setTextColor(0xFFFFFFFF);
        name.setTextSize(18f);
        name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setLayoutParams(new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(name);
        if (last != null && last.active != null) {
            final Transaction act = last.active;
TextView done = mediaChip("✅ Selesai", 0xFF15803D);
            done.setTextSize(15f);
            done.setClickable(true);
            done.setOnClickListener(v -> completeActiveStop());
            top.addView(done);
            if (!single && last.pendingCount > 1) {
                TextView skip = mediaChip("⏭", 0xFF475569);
                skip.setTextSize(15f);
                skip.setClickable(true);
                skip.setOnClickListener(v -> skipActiveStop());
                top.addView(skip);
            }
            TextView more = mediaChip("⋮", 0xFF475569);
            more.setTextSize(15f);
            more.setClickable(true);
            more.setContentDescription("Menu lainnya");
            more.setOnClickListener(v -> showActiveStopMenu(v, act));
            top.addView(more);
        }
        llMediaChips.addView(top);
        // Badge 📝 catatan SATU baris, font seukuran nominal rupiah; diketuk → catatan lengkap 10 detik.
        if (!mediaNote.isEmpty()) {
            TextView note = mediaChip("📝 " + mediaNote.replace('\n', ' '), 0xFFB45309);
            note.setEllipsize(android.text.TextUtils.TruncateAt.END);
            android.widget.LinearLayout.LayoutParams nlp = new android.widget.LinearLayout.LayoutParams(-1, -2);
            nlp.topMargin = Math.round(6 * d);
            note.setLayoutParams(nlp);
            note.setClickable(true);
            note.setOnClickListener(v -> showNoteOverlay(mediaNote));
            llMediaChips.addView(note);
        }
        // Baris 2: badge produk ×jumlah + TOTAL — BESAR, terbaca sekilas dari motor.
        android.widget.LinearLayout chips = new android.widget.LinearLayout(this);
        chips.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        chips.setGravity(android.view.Gravity.CENTER_VERTICAL);
        chips.setPadding(0, Math.round(6 * d), 0, 0);
        // 🚰 Jenis galon perhentian aktif MENYATU di kapsul produk ("MIN ×2 NON-KRN", pil GalonTypeUi — sama dengan
        // kartu antrean): keran/non-keran/Aqua yang harus diserahkan terbaca sekilas sebelum kurir menurunkan galon.
        // CAMPUR ber-rincian → satu kapsul per (produk, jenis).
        Transaction act = last != null ? last.active : null;
        String gt = act != null && !DeliveryPlanner.isPickupOnly(act) && GalonTypeUi.known(act.getGalonType()) ? act.getGalonType() : null;
        boolean assumed = gt != null && GalonTypeUi.SOURCE_DEFAULT.equals(act.getGalonTypeSource());
        java.util.Map<String, java.util.LinkedHashMap<String, Integer>> spec = GalonTypeUi.CAMPUR.equals(gt)
                ? GalonTypeUi.specBySlug(act.getGalonSpec()) : new java.util.HashMap<>();
        if (!mediaProducts.isEmpty()) {
            for (String part : mediaProducts.split(" · ")) {
                String p = part.trim();
                if (p.isEmpty()) continue;
                int x = p.indexOf(" ×");
                String slug = x >= 0 ? p.substring(0, x) : p;
                java.util.LinkedHashMap<String, Integer> rows = spec.get(slug.trim().toUpperCase(java.util.Locale.US));
                if (rows != null && !rows.isEmpty()) {
                    for (java.util.Map.Entry<String, Integer> r : rows.entrySet()) {
                        chips.addView(mediaChip(GalonTypeUi.tagged(slug + " ×" + r.getValue(), r.getKey(), false, 0xFFFFFFFF), 0xFF1565C0));
                    }
                } else {
                    chips.addView(mediaChip(gt != null ? GalonTypeUi.tagged(p, gt, assumed, 0xFFFFFFFF) : p, 0xFF1565C0));
                }
            }
        } else if (gt != null) {
            chips.addView(mediaChip(GalonTypeUi.emoji(gt) + " " + GalonTypeUi.tag(gt) + (assumed ? "?" : ""), GalonTypeUi.color(gt)));
        }
        if (!mediaTotal.isEmpty()) chips.addView(mediaChip("💰 " + mediaTotal, 0xFF15803D));
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(chips);
        llMediaChips.addView(hs);
    }

    /** Menu ⋮ layar terbagi: Chat WA, Chat Pesanan, Gagal, Ubah Pesanan. */
    private void showActiveStopMenu(View anchor, Transaction act) {
        android.widget.PopupMenu menu = new android.widget.PopupMenu(this, anchor);
        menu.getMenu().add(0, 5, 4, "🧭 Navigasi Ulang");
        if (act.getCustomerPhone() != null && !act.getCustomerPhone().trim().isEmpty()) {
            menu.getMenu().add(0, 1, 0, "📱 Chat WA");
        }
        menu.getMenu().add(0, 2, 1, "💬 Chat Pesanan");
        if (!single && DeliveryQueueActivity.canReportFailed(act)) {
            menu.getMenu().add(0, 3, 2, DeliveryQueueActivity.FAILED_RESCHEDULE_LABEL);
        }
        if (canEditActiveStop(act)) {
            menu.getMenu().add(0, 4, 3, "✏️ Ubah Pesanan");
        }
        menu.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    DeliveryQueueActivity.openWhatsApp(this, act.getCustomerPhone(), "");
                    return true;
                case 2:
                    openOrderChat(act);
                    return true;
                case 3:
                    failActiveStop();
                    return true;
                case 5:
                    openMaps(false, isSplitScreen());
                    return true;
                case 4:
                    DeliveryEditDialog.show(this, act);
                    return true;
                default:
                    return false;
            }
        });
        menu.show();
    }

    /** Gerbang sama dengan menu Ubah di kartu antrean. */
    private boolean canEditActiveStop(Transaction act) {
        if (!"JUAL".equals(act.getType()) || act.hasPendingVoidRequest()) return false;
        DatabaseHelper db = DatabaseHelper.getInstance(this);
        long uid = new com.crowja.damiupos.db.SettingsDao(db).getCurrentUserId();
        if (uid <= 0L) return true;
        com.crowja.damiupos.model.User u = new com.crowja.damiupos.db.UserDao(db).getById(uid);
        return u == null || u.canEditTransactionLimited();
    }

    /**
     * "✅ Selesai" perhentian aktif: antrean dibuka (layar penuh) dan langsung menjalankan alur
     * penyelesaian yang SAMA dengan tombol ✓ di kartu (dialog bayar/foto/struk). Sesudahnya antrean
     * menyusun ulang sisa rute dan meluncurkan navigasi ke titik berikutnya.
     */
    /** Selesai ditekan saat lokasi belum berfoto → foto dulu, lalu penyelesaian dilanjutkan otomatis. */
    private boolean completeAfterFixPhoto = false;

    private void completeActiveStop() {
        // Lokasi tujuan belum punya foto sama sekali → WAJIB foto dulu (kurir sedang di lokasi; foto ini yang dipakai
        // kurir berikutnya mengenali rumahnya). Tujuan reseller / tanpa pelanggan dikecualikan.
        Transaction act = last != null ? last.active : null;
        if (act != null && act.getCustomerId() > 0 && !act.isResellerDestination() && last.destPhotoMissing) {
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("📷 Wajib Foto Lokasi")
                    .setMessage("Lokasi \"" + clean(act.getCustomerName()) + "\" belum punya foto. Ambil foto lokasi dulu "
                            + "(GPS akurat) — pesanan diselesaikan otomatis setelah foto tersimpan.")
                    .setPositiveButton("📷 Ambil Foto", (d, w) -> {
                        completeAfterFixPhoto = true;
                        startFixPhoto();
                    })
                    .setNegativeButton("Batal", null)
                    .show();
            return;
        }
        doCompleteActiveStop();
    }

    private void doCompleteActiveStop() {
        openQueueForActiveStop(DeliveryQueueActivity.EXTRA_COMPLETE_TRX_ID);
    }

    /** "❌ Gagal": dialog alasan + foto ada di layar antrean, navigasi lanjut sesudah terkirim. */
    private void failActiveStop() {
        openQueueForActiveStop(DeliveryQueueActivity.EXTRA_FAIL_TRX_ID);
    }

    /** Kamera foto rumah + koordinat di form pelanggan; sesudah SIMPAN kembali ke panel navigasi ini. */
    private void updateActiveStopPhoto() {
        CustomerFormActivity.askQuickCapture(this, this::openActiveStopForm);
    }

    private void openActiveStopForm(String mode) {
        Transaction a = last != null ? last.active : null;
        if (a == null || a.getCustomerId() <= 0L) {
            Toast.makeText(this, "Tidak ada pelanggan di perhentian ini", Toast.LENGTH_SHORT).show();
            return;
        }
        leaving = true;   // onResume menyalakan lagi auto-melayang
        disableAutoEnter();
        startActivity(CustomerFormActivity.withQuickDest(new Intent(this, CustomerFormActivity.class), a).putExtra("customer_id", a.getCustomerId())
                .putExtra(CustomerFormActivity.EXTRA_QUICK_CAPTURE, mode));
    }

    private void openQueueForActiveStop(String extra) {
        Transaction a = last != null ? last.active : null;
        if (a == null) {
            Toast.makeText(this, "Tidak ada perhentian aktif", Toast.LENGTH_SHORT).show();
            return;
        }
        final long id = a.getId();
        leaving = true;
        disableAutoEnter();
        final Context app = getApplicationContext();
        finishAndRemoveTask();
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                app.startActivity(new Intent(app, DeliveryQueueActivity.class)
                        .putExtra(extra, id)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
            } catch (Exception ignored) {
            }
        }, 350L);
    }

    /** "⏭ Lewati": perhentian aktif dipindah ke paling belakang, navigasi langsung ke titik berikutnya. */
    private void skipActiveStop() {
        Transaction a = last != null ? last.active : null;
        Transaction nx = last != null ? last.next : null;   // perhentian tertunda sesudah yang aktif
        if (a == null || single) return;
        if (nx == null || !DeliveryPlanner.hasGeo(nx)) {
            Toast.makeText(this, "Tidak ada perhentian lain", Toast.LENGTH_SHORT).show();
            return;
        }
        Long id = a.getId();
        if (!ids.remove(id)) return;
        ids.add(id);
        DeliveryQueueActivity.rememberWizardSkip(getApplicationContext(), id);
        refresh();   // async — panel menyusul; Maps langsung diarahkan ke titik berikutnya
        Toast.makeText(this, "⏭ Ke: " + (nx.getCustomerName() != null ? nx.getCustomerName() : "berikutnya"),
                Toast.LENGTH_SHORT).show();
        List<double[]> one = new ArrayList<>();
        one.add(new double[]{DeliveryPlanner.lat(nx), DeliveryPlanner.lng(nx)});
        String url = DeliveryNavLogic.buildDirUrl(one, true);
        if (url == null) return;
        Intent i = routeIntent(this, url, true);
        if (isSplitScreen() && Build.VERSION.SDK_INT >= 24) i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
        startMaps(this, i);
    }

    /**
     * "✕ Keluar Split" / "📋 Kembali ke Antrian": tutup task panel ini DULU (layar terbagi bubar, Maps
     * tetap jalan dan suaranya terus memandu), BARU antrean DAMIU dibuka layar penuh. Urutan
     * sebaliknya membuat antrean ikut masuk ke panel layar terbagi.
     */
    private void exitSplitToQueue() {
        leaving = true;
        disableAutoEnter();
        final Context app = getApplicationContext();
        finishAndRemoveTask();
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                app.startActivity(new Intent(app, DeliveryQueueActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
            } catch (Exception ignored) {
            }
        }, 350L);
    }

    /** Catatan lengkap menutupi foto/peta panel selama 10 detik (ketuk untuk menutup lebih cepat). */
    private void showNoteOverlay(String text) {
        if (pipMedia == null || text == null || text.isEmpty()) return;
        android.widget.FrameLayout host = (android.widget.FrameLayout) pipMedia;
        if (noteOverlay != null) host.removeView(noteOverlay);
        float d = getResources().getDisplayMetrics().density;
        TextView tv = new TextView(this);
        tv.setText("📝 " + text);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(20f);
        tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        tv.setBackgroundColor(0xEE1F2937);
        int pad = Math.round(16 * d);
        tv.setPadding(pad, pad, pad, pad);
        tv.setGravity(android.view.Gravity.CENTER_VERTICAL);
        tv.setOnClickListener(v -> hideNoteOverlay());
        host.addView(tv, new android.widget.FrameLayout.LayoutParams(-1, -1));
        noteOverlay = tv;
        final TextView shown = tv;
        tv.postDelayed(() -> { if (noteOverlay == shown) hideNoteOverlay(); }, 10_000L);
    }

    private void hideNoteOverlay() {
        if (noteOverlay != null && pipMedia != null) ((android.widget.FrameLayout) pipMedia).removeView(noteOverlay);
        noteOverlay = null;
    }

    /** 💬 Chat Pesanan untuk perhentian aktif (butuh uuid sinkron). */
    private void openOrderChat(Transaction t) {
        String uuid = t.getSyncUuid();
        if (uuid == null || uuid.isEmpty()) {
            try {
                uuid = new TransactionDao(DatabaseHelper.getInstance(this)).getSyncUuidById(t.getId());
            } catch (Exception ignored) {
            }
        }
        if (uuid == null || uuid.isEmpty()) {
            Toast.makeText(this, "Transaksi ini belum tersinkron ke server", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent i = new Intent(this, ChatLogActivity.class);
        i.putExtra(ChatLogActivity.EXTRA_MODE, ChatLogActivity.MODE_ORDER);
        i.putExtra(ChatLogActivity.EXTRA_TRANSACTION_UUID, uuid);
        i.putExtra(ChatLogActivity.EXTRA_CUSTOMER_NAME, t.getCustomerName() != null ? t.getCustomerName() : "");
        startActivity(i);
    }

    private TextView mediaChip(CharSequence text, int bg) {
        TextView tv = new TextView(this);
        float d = getResources().getDisplayMetrics().density;
        tv.setText(text);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(20f);
        tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        tv.setMaxLines(1);
        tv.setPadding(Math.round(12 * d), Math.round(5 * d), Math.round(12 * d), Math.round(5 * d));
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(16 * d);
        tv.setBackground(g);
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-2, -2);
        lp.setMarginStart(Math.round(6 * d));
        tv.setLayoutParams(lp);
        return tv;
    }

    /**
     * Layar terbagi SUNGGUHAN (bukan jendela pop-up/freeform). Samsung membuka peluncuran
     * "berdampingan" dari layar penuh sebagai JENDELA POP-UP melayang — isInMultiWindowMode juga
     * true di sana, dan dulu Maps lalu diluncurkan "berdampingan" dari pop-up itu dan tak pernah
     * terbuka. Layar terbagi = jendela selebar layar (potret) atau setinggi layar (lanskap).
     */
    private boolean isSplitScreen() {
        try {
            if (!isInMultiWindowMode()) return false;
        } catch (RuntimeException e) {
            return false;
        }
        return !isFreeformWindow();
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Layar terbagi terbentuk → panel ini TETAP resumed (multi-resume), onPause tak terpanggil.
        // onPause tepat setelah meluncurkan Maps = Maps menutup layar penuh → cadangan PiP.
        if (!leaving && splitAttemptAt > 0 && System.currentTimeMillis() - splitAttemptAt < 4000L) {
            splitAttemptAt = 0L;
            if (!isSplitScreen() && !isInPictureInPictureMode()) {
                boolean ok = enterPip();
                pipFailed = !ok;
                if (ok) applyMode(true);
                else showPipHintOnce(this);
            }
        }
    }

    @Override
    public void onMultiWindowModeChanged(boolean inMultiWindow) {
        super.onMultiWindowModeChanged(inMultiWindow);
        if (inMultiWindow) splitAttemptAt = 0L;
    }

    private boolean isInMultiWindowModeSafe() {
        try {
            return isInMultiWindowMode();
        } catch (RuntimeException e) {
            return false;
        }
    }

    private boolean isFreeformWindow() {
        try {
            android.graphics.Rect win;
            android.graphics.Rect max;
            if (Build.VERSION.SDK_INT >= 30) {
                win = getWindowManager().getCurrentWindowMetrics().getBounds();
                max = getWindowManager().getMaximumWindowMetrics().getBounds();
            } else {
                android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
                getWindowManager().getDefaultDisplay().getRealMetrics(dm);
                max = new android.graphics.Rect(0, 0, dm.widthPixels, dm.heightPixels);
                android.view.View root = getWindow().getDecorView();
                win = new android.graphics.Rect(0, 0, root.getWidth(), root.getHeight());
                if (win.width() == 0) return false;
            }
            return win.width() < max.width() * 0.95f && win.height() < max.height() * 0.95f;
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Override
    public void onMultiWindowModeChanged(boolean inMultiWindow, @NonNull Configuration newConfig) {
        super.onMultiWindowModeChanged(inMultiWindow, newConfig);
        boolean inPip;
        try {
            inPip = isInPictureInPictureMode();
        } catch (RuntimeException e) {
            inPip = false;
        }
        applyMode(inPip);
    }

    /** "Ganti tampilan" (aksi PiP / tombol layar penuh): Detail → Foto lokasi → Peta, diingat. */
    private void cycleView() {
        resetPhotoZoom();
        int next = DeliveryNavLogic.nextPipView(pipView);
        // Foto kosong sudah ditampilkan sebagai PETA → "Peta" berikutnya akan terlihat sama; lompati.
        if (pipView == DeliveryNavLogic.PIP_VIEW_PHOTO && photoShowingMap && next == DeliveryNavLogic.PIP_VIEW_MAP) {
            next = DeliveryNavLogic.nextPipView(next);
        }
        pipView = next;
        try {
            getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_PIP_VIEW, pipView).apply();
        } catch (Exception ignored) {
        }
        boolean inPip;
        try {
            inPip = isInPictureInPictureMode();
        } catch (RuntimeException e) {
            inPip = false;
        }
        applyMode(inPip);
        if (!inPip && !isSplitScreen()) {
            Toast.makeText(this, "Jendela melayang: " + DeliveryNavLogic.pipViewLabel(pipView), Toast.LENGTH_SHORT).show();
        }
    }

    /** Isi panel Foto/Peta dari snapshot terakhir; diam bila tampilan Detail / belum termuat. */
    private void renderMedia() {
        if (pipMedia == null || pipView == DeliveryNavLogic.PIP_VIEW_DETAIL) return;
        Snapshot s = last;
        Transaction t = s != null ? s.active : null;
        boolean split;
        try {
            split = !isInPictureInPictureMode() && isSplitScreen();
        } catch (RuntimeException e) {
            split = false;
        }
        tvPipMediaLabel.setText(split ? mediaLabel + "  ·  ketuk: ganti tampilan" : mediaLabel);
        tvPipMediaLabel.setVisibility(mediaLabel.isEmpty() || split ? View.GONE : View.VISIBLE);
        bindMediaChips(split);
        String photoSrc = s == null ? null : (s.photoUrl != null ? s.photoUrl : s.photoLocal);
        // Tampilan FOTO tapi lokasi ini belum punya foto → tampilkan PETA tujuan (lebih berguna
        // daripada tulisan "Belum ada foto").
        boolean photoFallsBackToMap = pipView == DeliveryNavLogic.PIP_VIEW_PHOTO && t != null
                && photoSrc == null && DeliveryPlanner.hasGeo(t);
        photoShowingMap = photoFallsBackToMap;
        if (pipView == DeliveryNavLogic.PIP_VIEW_PHOTO && !photoFallsBackToMap) {
            webPipMap.setVisibility(View.GONE);
            String src = photoSrc;
            if (t == null || src == null) {
                shownPhotoSrc = null;
                ivPipPhoto.setImageDrawable(null);
                ivPipPhoto.setVisibility(View.GONE);
                tvPipMediaEmpty.setText(s == null ? "Memuat…" : t == null ? "" : "📷 Belum ada foto lokasi");
                tvPipMediaEmpty.setVisibility(View.VISIBLE);
                return;
            }
            tvPipMediaEmpty.setVisibility(View.GONE);
            ivPipPhoto.setVisibility(View.VISIBLE);
            if (!src.equals(shownPhotoSrc)) {
                shownPhotoSrc = src;
                if (src.startsWith("http")) {
                    BitmapUtils.loadIntoView(ivPipPhoto, src, "navpip_" + Integer.toHexString(src.hashCode()));
                } else {
                    ivPipPhoto.setImageBitmap(BitmapUtils.decodeSampled(src, 640, 640));
                }
            }
            return;
        }
        // ---- Peta ----
        ivPipPhoto.setVisibility(View.GONE);
        if (t == null || !DeliveryPlanner.hasGeo(t)) {
            webPipMap.setVisibility(View.GONE);
            tvPipMediaEmpty.setText(s == null ? "Memuat…" : t == null ? "" : "🗺 Titik peta belum ada");
            tvPipMediaEmpty.setVisibility(View.VISIBLE);
            return;
        }
        tvPipMediaEmpty.setVisibility(View.GONE);
        webPipMap.setVisibility(View.VISIBLE);
        double lat = DeliveryPlanner.lat(t), lng = DeliveryPlanner.lng(t);
        StringBuilder stops = new StringBuilder();
        for (double[] p : s.stops) {
            if (p[0] == lat && p[1] == lng) continue;
            if (stops.length() > 0) stops.append(',');
            stops.append('[').append(p[0]).append(',').append(p[1]).append(']');
        }
        double[] me = lastKnownPos(lat, lng);
        boolean splitPane;
        try {
            splitPane = !isInPictureInPictureMode() && isSplitScreen();
        } catch (RuntimeException e) {
            splitPane = false;
        }
        // Tinggi badge di bawah peta (px CSS = dp): pin tujuan tak boleh tertutup baris badge.
        int bottomPad = splitPane ? 150 : 34;
        String banner = photoShowingMap ? "📷 Belum ada foto lokasi — menampilkan peta" : "";
        String key = lat + "," + lng + "|" + stops + "|" + bottomPad + "|" + banner;
        if (!key.equals(mapKey)) {
            mapKey = key;
            webPipMap.loadDataWithBaseURL("https://unpkg.com", mapHtml(lat, lng, stops.toString(), me, bottomPad, banner),
                    "text/html", "utf-8", null);
        } else if (me != null) {
            webPipMap.evaluateJavascript("window.setMe&&setMe(" + me[0] + "," + me[1] + ")", null);
        }
    }

    /** Leaflet statis: tujuan (merah), perhentian lain (abu), posisi kurir (biru) — tanpa interaksi. */
    private static String mapHtml(double lat, double lng, String stops, double[] me, int bottomPad, String banner) {
        return "<!DOCTYPE html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1.0, user-scalable=no'>"
                + "<link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css' />"
                + "<script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>"
                + "<style>html,body,#map{height:100%;margin:0;padding:0;background:#e2e8f0;}"
                + ".leaflet-control-attribution{font-size:6px;}" + MapTiles.BRIGHT_TILE_CSS
                + ".pin{font-size:40px;line-height:40px;filter:drop-shadow(0 2px 2px rgba(0,0,0,.45));}"
                + ".me{width:18px;height:18px;border-radius:50%;background:#2563eb;border:3px solid #fff;"
                + "box-shadow:0 0 0 6px rgba(37,99,235,.25);}"
                + "#banner{position:absolute;top:8px;left:50%;transform:translateX(-50%);z-index:999;"
                + "background:rgba(15,23,42,.8);color:#fff;font:600 13px sans-serif;padding:5px 10px;"
                + "border-radius:14px;white-space:nowrap;}</style>"
                + "</head><body><div id='map'></div>"
                + (banner == null || banner.isEmpty() ? "" : "<div id='banner'>" + banner + "</div>")
                + "<script>"
                + "var map=L.map('map',{zoomControl:false,dragging:true,scrollWheelZoom:false,"
                + "doubleClickZoom:true,touchZoom:true,boxZoom:false,keyboard:false});"
                + "L.tileLayer('" + MapTiles.LEAFLET_URL + "',{maxZoom:19,attribution:'" + MapTiles.ATTRIBUTION + "'}).addTo(map);"
                + "var dest=[" + lat + "," + lng + "];"
                + "[" + stops + "].forEach(function(p){L.circleMarker(p,{radius:5,color:'#fff',weight:1,"
                + "fillColor:'#64748b',fillOpacity:1}).addTo(map);});"
                // PIN tujuan (📍 besar, ujungnya tepat di titik) + titik biru posisi kurir.
                + "L.marker(dest,{zIndexOffset:1000,icon:L.divIcon({className:'',html:'<div class=\"pin\">📍</div>',"
                + "iconSize:[40,40],iconAnchor:[20,38]})}).addTo(map);"
                + "var me=null;var PB=" + bottomPad + ";"
                + "function fit(){if(me){map.fitBounds(L.latLngBounds([dest,me.getLatLng()]),"
                + "{paddingTopLeft:[28,56],paddingBottomRight:[28,PB+16],maxZoom:17});}"
                + "else{map.setView(dest,16,{animate:false});map.panBy([0,Math.round(PB/2)],{animate:false});}}"
                + "function setMe(a,b){if(!me){me=L.marker([a,b],{icon:L.divIcon({className:'',html:'<div class=\"me\"></div>',"
                + "iconSize:[24,24],iconAnchor:[12,12]})}).addTo(map);}else{me.setLatLng([a,b]);}if(!userZoom)fit();}"
                + "fit();" + (me != null ? "setMe(" + me[0] + "," + me[1] + ");" : "")
                // Kurir mencubit/menggeser peta → berhenti menyetel ulang tampilan otomatis (zoom jari bertahan).
                + "var userZoom=false;document.getElementById('map').addEventListener('touchstart',function(){userZoom=true;},{passive:true});"
                + "window.addEventListener('resize',function(){map.invalidateSize();if(!userZoom)fit();});"
                + "</script></body></html>";
    }

    /**
     * Posisi kurir terakhir yang diketahui sistem (Maps sedang bernavigasi → segar). null bila tak ada
     * izin, terlalu basi (> 10 mnt), atau terlalu jauh (> 50 km) dari tujuan sehingga peta jadi kecil.
     */
    private double[] lastKnownPos(double destLat, double destLng) {
        try {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION)
                    != PackageManager.PERMISSION_GRANTED
                    && ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    != PackageManager.PERMISSION_GRANTED) {
                return null;
            }
            android.location.LocationManager lm =
                    (android.location.LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return null;
            android.location.Location best = null;
            for (String p : lm.getProviders(true)) {
                android.location.Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
            if (best == null || System.currentTimeMillis() - best.getTime() > 10 * 60 * 1000L) return null;
            float[] d = new float[1];
            android.location.Location.distanceBetween(best.getLatitude(), best.getLongitude(), destLat, destLng, d);
            if (d[0] > 50_000f) return null;
            return new double[]{best.getLatitude(), best.getLongitude()};
        } catch (Exception e) {
            return null;
        }
    }

    private static String clean(String s) {
        String v = s != null ? s.trim() : "";
        return "null".equalsIgnoreCase(v) ? "" : v;
    }

    /** Warna terang di atas biru tua jendela melayang. */
    private static int pipPayColor(PayKind k) {
        switch (k) {
            case PAID:
                return 0xFF86EFAC;
            case HUTANG:
            case CASH_BON:
                return 0xFFFCA5A5;
            case FREE:
                return 0xFFFFFFFF;
            case COLLECT:
            default:
                return 0xFFFDE047;
        }
    }

    /** Warna gelap di atas kartu putih layar penuh (biru = sama dengan badge TOTAL antrean). */
    private static int fullPayColor(PayKind k) {
        switch (k) {
            case PAID:
                return 0xFF15803D;
            case HUTANG:
            case CASH_BON:
                return 0xFFB91C1C;
            case FREE:
                return 0xFF475569;
            case COLLECT:
            default:
                return 0xFF0369A1;
        }
    }
}
