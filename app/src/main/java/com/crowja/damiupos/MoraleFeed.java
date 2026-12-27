package com.crowja.damiupos;

import android.app.Activity;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.Nullable;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.sync.LocationReporter;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Ringkasan semangat staf ({@code /api/staff/summary}) untuk beranda dan Antrean Saya, disimpan di memori 55 detik supaya
 * berpindah layar tak memanggil server berulang. Server lama (404) berarti kartunya tersembunyi, bukan galat.
 */
final class MoraleFeed {

    interface Listener {
        /** @param summary null = tak ada yang ditampilkan */
        void onSummary(@Nullable JSONObject summary);
    }

    private static final long FRESH_MS = 55_000L;

    private static String key = "";
    private static JSONObject last;
    private static long lastAt;

    private MoraleFeed() {
    }

    /** Beri yang tersimpan seketika, lalu yang baru dari server bila sudah lama. Dipanggil dari thread UI. */
    static void load(Activity a, Listener l) {
        final SyncSettings cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(a)));
        final String staff = cfg.isEnrolled() ? LocationReporter.currentStaffUuid(a) : null;
        if (staff == null || staff.isEmpty()) {
            l.onSummary(null);
            return;
        }
        // Kunci memuat tanggal: "Tim hari ini" dari kemarin tak boleh tampil pagi ini.
        final String k = staff + new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        synchronized (MoraleFeed.class) {
            if (!k.equals(key)) {
                key = k;
                last = null;
                lastAt = 0;
            }
            l.onSummary(last);
            if (lastAt > 0 && SystemClock.elapsedRealtime() - lastAt < FRESH_MS) return;
            lastAt = SystemClock.elapsedRealtime();   // juga saat gagal: sinyal buruk tak boleh memicu panggilan beruntun
        }
        new Thread(() -> {
            JSONObject got = null;
            boolean gone = false;
            try {
                got = new SyncApi(cfg).staffSummary(staff);
            } catch (SyncApi.SyncException e) {
                gone = e.code == 404;
            } catch (Throwable t) {
                Log.w("MoraleFeed", "summary: " + t);
            }
            final JSONObject show;
            synchronized (MoraleFeed.class) {
                if (!k.equals(key)) return;
                if (got != null || gone) last = got;
                show = last;
            }
            a.runOnUiThread(() -> {
                if (!a.isFinishing() && !a.isDestroyed()) l.onSummary(show);
            });
        }, "morale-feed").start();
    }

    /** Sesudah membaca kabar atau mengirim laporan: angka "baru" harus dihitung ulang. */
    static synchronized void expire() {
        lastAt = 0;
    }
}
