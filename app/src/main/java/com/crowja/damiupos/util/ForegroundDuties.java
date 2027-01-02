package com.crowja.damiupos.util;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.os.Build;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;

import androidx.appcompat.app.AlertDialog;

import com.crowja.damiupos.LocationService;
import com.crowja.damiupos.WorkHoursReminder;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.sync.OnlineNotifier;
import com.crowja.damiupos.sync.SyncScheduler;
import com.crowja.damiupos.sync.VersionUpdater;

import java.util.List;

/**
 * Kewajiban "layar induk yang hidup lama" yang dipakai bersama {@code MainActivity} dan layar
 * yang menggantikan beranda untuk satu peran ({@code PengisianActivity}). Dulu ditulis langsung di
 * MainActivity — peran yang dialihkan sebelum setContentView diam-diam kehilangan semuanya: gerbang
 * versi dinonaktifkan/update wajib, nyala-ulang service sinkron/online, popup pesan admin, izin
 * notifikasi. Satu tempat supaya layar pengganti berikutnya tak mengulang kelalaian yang sama.
 */
public final class ForegroundDuties {

    private ForegroundDuties() {}

    public static final int REQ_POST_NOTIF = 9311;

    /** Buat channel pengingat jam kerja + minta izin POST_NOTIFICATIONS (API 33+). */
    public static void ensureNotificationAccess(Activity a) {
        WorkHoursReminder.ensureChannel(a);
        if (Build.VERSION.SDK_INT >= 33
                && androidx.core.content.ContextCompat.checkSelfPermission(a,
                        android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            androidx.core.app.ActivityCompat.requestPermissions(a,
                    new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, REQ_POST_NOTIF);
        }
    }

    /** Sekali saat layar induk dibuka: izin notifikasi + sinkron berkala + cek versi baru (hash). */
    public static void onLaunch(Activity a) {
        ensureNotificationAccess(a);
        SyncScheduler.schedulePeriodic(a.getApplicationContext());
        VersionUpdater.checkAndPrompt(a);
    }

    /**
     * Tiap onResume layar induk: gerbang versi dinonaktifkan dari dashboard (murah, baca flag
     * lokal, hormati snooze 1 jam), sinkron sekali, dan hidupkan service
     * polling "online" (config/versi/pesan admin tetap mengalir walau proses sempat mati).
     */
    public static void onResume(Activity a) {
        VersionUpdater.maybePromptBlocked(a);
        SyncScheduler.syncNow(a.getApplicationContext());
        LocationService.ensureOnline(a.getApplicationContext());
    }

    /**
     * Pasang penerima "pesan admin baru" (broadcast {@link OnlineNotifier#ACTION_ADMIN_MESSAGE}).
     * Pasangkan dengan {@code unregisterReceiver} di onPause.
     */
    public static void registerAdminMessageReceiver(Activity a, BroadcastReceiver r) {
        IntentFilter f = new IntentFilter(OnlineNotifier.ACTION_ADMIN_MESSAGE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            a.registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            a.registerReceiver(r, f);
        }
    }

    /**
     * Tampilkan pesan depot yang belum dibaca sebagai popup: satu pesan seperti biasa, beberapa jadi satu dialog dengan jamnya.
     * Pesannya baru dihapus saat OK ditekan, jadi dialog yang tertutup karena hal lain muncul lagi, dan yang sudah ditekan OK
     * di layar lain ikut menutup popup di sini. Aman dipanggil dari broadcast maupun onResume.
     *
     * @param shown popup yang sedang tampil (ditutup dulu, anti-tumpuk)
     * @return dialog yang tampil sekarang, atau null bila tak ada pesan
     */
    public static AlertDialog showPendingAdminMessage(Activity a, SettingsDao settings, AlertDialog shown) {
        return showPendingAdminMessage(a, settings, shown, null);
    }

    /** @param onRead jalan sesudah OK (pesannya sudah dihapus); boleh null */
    public static AlertDialog showPendingAdminMessage(Activity a, SettingsDao settings, AlertDialog shown, Runnable onRead) {
        if (a.isFinishing() || a.isDestroyed() || settings == null) return shown;
        final List<DepotNotices.Notice> list = settings.getPendingAdminMessages();
        final boolean open = shown != null && shown.isShowing();
        if (list.isEmpty()) {
            if (open) shown.dismiss();
            return null;
        }
        long now = System.currentTimeMillis();
        String title = list.size() > 1 ? list.size() + " pesan belum dibaca" : list.get(0).title;
        if (title.isEmpty()) title = "Pesan dari Admin";
        CharSequence message = list.size() > 1 ? noticeLines(list, now) : list.get(0).body;
        // Kembali ke layar ini dengan pesan yang sama: biarkan, jangan berkedip dan kehilangan posisi gulirnya.
        String key = title + "\n" + message;
        if (open && shown.getWindow() != null && key.equals(shown.getWindow().getDecorView().getTag())) return shown;
        if (open) shown.dismiss();
        AlertDialog d = new AlertDialog.Builder(a)
                .setIcon(android.R.drawable.ic_dialog_email)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", (dialog, which) -> {
                    settings.removePendingAdminMessages(list);
                    if (onRead != null) onRead.run();
                })
                .show();
        if (d.getWindow() != null) d.getWindow().getDecorView().setTag(key);
        return d;
    }

    /** "08:12 · Judul" tebal, lalu isinya, per pesan. */
    private static CharSequence noticeLines(List<DepotNotices.Notice> list, long nowMs) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (DepotNotices.Notice n : list) {
            if (sb.length() > 0) sb.append("\n\n");
            int from = sb.length();
            sb.append(DepotNotices.when(n.at, nowMs)).append(n.title.isEmpty() ? "" : " · " + n.title);
            sb.setSpan(new StyleSpan(Typeface.BOLD), from, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (!n.body.isEmpty()) sb.append('\n').append(n.body);
        }
        return sb;
    }
}
