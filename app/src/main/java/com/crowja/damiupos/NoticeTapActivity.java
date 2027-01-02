package com.crowja.damiupos;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.os.Bundle;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;

/**
 * Tujuan ketukan notifikasi pesan depot, tanpa tampilan. Layar antrean sedang terbuka → aplikasinya dikembalikan ke depan apa adanya
 * (pesannya sudah ada di kartu atas antrean); selain itu, atau kalau shift-nya sudah ditutup, Beranda dibuka seperti biasa, yang
 * menutup layar lain dan meminta login.
 *
 * <p>Diputuskan saat DIKETUK, bukan saat notifikasinya dipasang: di antaranya kurir bisa sudah pindah layar.
 */
public class NoticeTapActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (needsLogin() || !backToQueue()) {
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        }
        finish();
    }

    /** Gerbang yang sama dengan Beranda: layar antrean sendiri tidak memeriksa login. */
    private boolean needsLogin() {
        try { SessionGuard.closeIfEnded(this); } catch (Throwable ignored) {}
        SettingsDao s = new SettingsDao(DatabaseHelper.getInstance(this));
        return s.isMultiUserEnabled() && s.getCurrentUserId() <= 0;
    }

    private boolean backToQueue() {
        try {
            for (ActivityManager.AppTask t : getSystemService(ActivityManager.class).getAppTasks()) {
                ActivityManager.RecentTaskInfo info = t.getTaskInfo();
                if (info != null && info.topActivity != null
                        && DeliveryQueueActivity.class.getName().equals(info.topActivity.getClassName())) {
                    t.moveToFront();
                    return true;
                }
            }
        } catch (RuntimeException ignored) {   // tugasnya keburu hilang → buka Beranda
        }
        return false;
    }
}
