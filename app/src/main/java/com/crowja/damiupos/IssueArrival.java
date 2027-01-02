package com.crowja.damiupos;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Lifecycle;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.sync.LocationReporter;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.util.IssueDutyLogic;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Masuk kerja → yang dijanjikan selesai hari ini, dan yang terlewat karena terakhir kerja tidak menekan Pulang, langsung
 * ditampilkan di wizard {@link IssueDutyActivity}.
 *
 * <p>Ditandai saat absen Masuk ({@link #clockedIn}), ditanyakan ke server saat layar utama tampil dan tak ada dialog lain.
 * Tandanya baru dihapus sesudah semua dijawab, jadi wizard yang terputus ditampilkan lagi. Server boleh meminta ditanya lagi
 * nanti ({@code again_at}): janji staf yang ternyata tidak datang baru dibagi sesudah jam itu. Tanpa sinyal, dicoba lagi.</p>
 */
final class IssueArrival {

    private static final long POLL_MS = 1_500L;
    private static final long RETRY_MS = 60_000L;
    /** Jeda sesudah staf memilih "kerja dulu" karena jawabannya tak bisa dimuat atau disimpan. */
    private static final long WORK_FIRST_MS = 10 * 60_000L;

    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static Runnable next;
    private static boolean loading;
    /** Jeda hanya untuk staf ini; rekan yang Masuk sesudahnya di HP yang sama tetap ditanya. */
    private static long pausedUser;
    private static long pausedUntil;

    private IssueArrival() {}

    private static SettingsDao settings(Context ctx) {
        return new SettingsDao(DatabaseHelper.getInstance(ctx));
    }

    /** Absen Masuk tercatat (bukan lanjut dari istirahat hari ini). */
    static void clockedIn(Context ctx, long uid) {
        new SyncSettings(settings(ctx)).startMissedDuty(uid);
    }

    /** Semua sudah dijawab. {@code againAt} = kapan server minta ditanya lagi, 0 = tidak perlu. */
    static void done(Context ctx, long againAt) {
        SyncSettings cfg = new SyncSettings(settings(ctx));
        if (againAt > 0) cfg.setMissedDutyAt(againAt);
        else cfg.clearMissedDuty();
    }

    /** Server tak bisa dihubungi: kerja dulu, lalu ditanyakan lagi. */
    static void later(Context ctx) {
        pause(settings(ctx).getCurrentUserId(), WORK_FIRST_MS);
    }

    private static void pause(long uid, long ms) {
        pausedUser = uid;
        pausedUntil = System.currentTimeMillis() + ms;
    }

    static long againAt(JSONObject res) {
        return res.optLong("again_at", 0) * 1000L;
    }

    /** Yang harus dijawab sekarang; 0 juga bila kewajibannya dimatikan atau servernya belum mengenal wizard Masuk. */
    static int count(JSONObject res) {
        JSONArray a = res.optJSONArray("items");
        return IssueDutyLogic.arrivalCount(res.optString("saat"), res.optBoolean("required", false), a == null ? 0 : a.length());
    }

    /** Dari onResume layar utama. */
    static void askIfNeeded(final AppCompatActivity a) {
        pause();
        final SettingsDao dao = settings(a);
        final SyncSettings cfg = new SyncSettings(dao);
        final long uid = dao.getCurrentUserId();
        if (uid <= 0 || cfg.getMissedDutyUser() != uid || !IssueDutyActivity.needed(a)) return;
        if (!a.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) return;
        long now = System.currentTimeMillis();
        long at = Math.max(cfg.getMissedDutyAt(), pausedUser == uid ? pausedUntil : 0);
        // Rit dimulai sesudah Masuk: jangan menutup layar antar. Sisa rit kemarin yang belum ditutup tak dihitung.
        boolean onTheRoad = IssueDutyLogic.hasNewRun(dao.getDeliveryRunningTrxIds(), cfg.getMissedDutyOldRun());
        boolean armadaFirst = cfg.isDeliveryDevice() && cfg.isArmadaPromptPending();
        if (now >= at && a.hasWindowFocus() && !armadaFirst && !onTheRoad && !loading) {
            load(a, uid);
            return;
        }
        next = () -> askIfNeeded(a);
        HANDLER.postDelayed(next, Math.max(POLL_MS, Math.min(RETRY_MS, at - now)));
    }

    /** Dari onPause layar utama. */
    static void pause() {
        if (next != null) HANDLER.removeCallbacks(next);
        next = null;
    }

    private static void load(final AppCompatActivity a, final long uid) {
        loading = true;
        final Context app = a.getApplicationContext();
        final String staff = LocationReporter.currentStaffUuid(app);
        new Thread(() -> {
            JSONObject res = null;
            boolean old = false;
            try {
                res = new SyncApi(new SyncSettings(settings(app))).issueDuty(staff, SyncApi.DUTY_ARRIVAL);
            } catch (SyncApi.SyncException e) {
                old = IssueDutyLogic.passOnError(e.code);
            } catch (Exception ignored) {   // tanpa sinyal → dicoba lagi
            }
            final JSONObject fRes = res;
            final boolean fOld = old;
            HANDLER.post(() -> {
                loading = false;
                if (settings(app).getCurrentUserId() != uid) return;
                if (fRes == null && !fOld) pause(uid, RETRY_MS);
                else if (fRes == null || count(fRes) == 0) {
                    done(app, fRes == null ? 0 : againAt(fRes));
                    pause(uid, RETRY_MS);   // jam HP bisa lebih cepat dari server
                }
                else if (a.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED) && a.hasWindowFocus()) {
                    a.startActivity(new Intent(a, IssueDutyActivity.class).putExtra(IssueDutyActivity.EXTRA_REQUIRED, true).putExtra(IssueDutyActivity.EXTRA_MASUK, true));
                    return;
                }
                askIfNeeded(a);
            });
        }, "masalah-masuk").start();
    }
}
