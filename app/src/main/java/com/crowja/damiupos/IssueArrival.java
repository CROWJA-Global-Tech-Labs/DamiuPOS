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
import com.crowja.damiupos.util.IssueArrivalState;
import com.crowja.damiupos.util.IssueDutyLogic;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Masuk kerja → yang dijanjikan selesai hari ini, dan yang terlewat karena terakhir kerja tidak menekan Pulang, langsung
 * ditampilkan di wizard {@link IssueDutyActivity}.
 *
 * <p>Ditandai saat absen Masuk ({@link #clockedIn}), ditanyakan ke server saat layar utama tampil dan tak ada dialog lain.
 * Server boleh meminta ditanya lagi nanti ({@code again_at}): janji staf yang ternyata tidak datang baru dibagi sesudah jam
 * itu. Tanpa sinyal, dicoba lagi.</p>
 */
final class IssueArrival {

    private static final String KEY = "issue_arrival";
    private static final long POLL_MS = 1_500L;
    private static final long RETRY_MS = 60_000L;

    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static Runnable next;
    private static boolean loading;
    private static long retryAt;

    private IssueArrival() {}

    private static SettingsDao settings(Context ctx) {
        return new SettingsDao(DatabaseHelper.getInstance(ctx));
    }

    private static IssueArrivalState state(Context ctx) {
        return IssueArrivalState.of(settings(ctx).get(KEY, ""), LocationReporter.currentStaffUuid(ctx), System.currentTimeMillis());
    }

    private static void save(Context ctx, IssueArrivalState s) {
        settings(ctx).set(KEY, s.text());
    }

    /** Absen Masuk tercatat (bukan lanjut dari istirahat). */
    static void clockedIn(Context ctx) {
        IssueArrivalState s = state(ctx);
        s.askAt = 1;
        retryAt = 0;
        save(ctx, s);
    }

    /** Semua sudah dijawab. {@code againAt} = kapan server minta ditanya lagi, 0 = tidak perlu. */
    static void done(Context ctx, long againAt) {
        IssueArrivalState s = state(ctx);
        s.askAt = againAt;
        save(ctx, s);
    }

    /** Tanpa sinyal: kerja dulu, lalu ditanyakan lagi begitu tersambung. */
    static void later(Context ctx) {
        retryAt = System.currentTimeMillis() + RETRY_MS;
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
        if (next != null) HANDLER.removeCallbacks(next);
        next = null;
        IssueArrivalState s = state(a);
        if (s.askAt <= 0 || !IssueDutyActivity.needed(a)) return;
        if (!a.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) return;
        long now = System.currentTimeMillis();
        boolean quiet = a.hasWindowFocus() && !armadaFirst(a) && settings(a).getDeliveryRunningTrxIds().isEmpty();
        if (now >= Math.max(s.askAt, retryAt) && quiet && !loading) {
            load(a);
            return;
        }
        next = () -> askIfNeeded(a);
        HANDLER.postDelayed(next, Math.max(POLL_MS, Math.min(RETRY_MS, Math.max(s.askAt, retryAt) - now)));
    }

    /** Dari onPause layar utama. */
    static void pause() {
        if (next != null) HANDLER.removeCallbacks(next);
        next = null;
    }

    private static boolean armadaFirst(Context ctx) {
        SyncSettings cfg = new SyncSettings(settings(ctx));
        return cfg.isDeliveryDevice() && cfg.isArmadaPromptPending();
    }

    private static void load(final AppCompatActivity a) {
        loading = true;
        final Context app = a.getApplicationContext();
        final String staff = LocationReporter.currentStaffUuid(app);
        new Thread(() -> {
            JSONObject res = null;
            boolean old = false;
            try {
                res = new SyncApi(new SyncSettings(settings(app))).issueDuty(staff, SyncApi.DUTY_ARRIVAL);
            } catch (SyncApi.SyncException e) {
                old = e.code == 404;
            } catch (Exception ignored) {   // tanpa sinyal → dicoba lagi
            }
            final JSONObject fRes = res;
            final boolean fOld = old;
            HANDLER.post(() -> {
                loading = false;
                if (staff == null || !staff.equals(LocationReporter.currentStaffUuid(app))) return;
                if (fRes == null && !fOld) {
                    retryAt = System.currentTimeMillis() + RETRY_MS;
                    askIfNeeded(a);
                    return;
                }
                if (fRes == null || count(fRes) == 0) {
                    done(app, fRes == null ? 0 : againAt(fRes));
                    askIfNeeded(a);
                    return;
                }
                // Catatannya baru dihapus setelah semua dijawab, jadi wizard yang terputus ditampilkan lagi.
                boolean here = a.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED) && a.hasWindowFocus();
                if (here) a.startActivity(new Intent(a, IssueDutyActivity.class).putExtra(IssueDutyActivity.EXTRA_REQUIRED, true).putExtra(IssueDutyActivity.EXTRA_MASUK, true));
                else askIfNeeded(a);
            });
        }, "masalah-masuk").start();
    }
}
