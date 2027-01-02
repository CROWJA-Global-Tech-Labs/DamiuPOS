package com.crowja.damiupos;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.sync.LocationReporter;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.util.ArmadaAdvice;

import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * Pilih armada: wajib sesudah login dan saat mode Delivery dinyalakan. Kapasitas armada terpilih
 * menjadi muatan max HP ini. Satu armada boleh dipakai beberapa HP, jadi pemakainya hanya ditampilkan.
 */
final class ArmadaPicker {

    /** Jeda antar percobaan otomatis saat server tak terjangkau, supaya onResume tak mengulang toast. */
    private static final long RETRY_MS = 60_000L;

    private static long lastAttemptAt = 0L;
    private static boolean loading = false;
    private static WeakReference<AlertDialog> openDialog = new WeakReference<>(null);
    private static WeakReference<Activity> openOwner = new WeakReference<>(null);

    private ArmadaPicker() {}

    /** Dipanggil dari onResume layar utama: tampilkan popup wajib bila HP ini masih harus memilih. */
    static void askIfNeeded(Activity a) {
        SettingsDao dao = new SettingsDao(DatabaseHelper.getInstance(a));
        SyncSettings cfg = new SyncSettings(dao);
        if (!cfg.isEnrolled() || !cfg.isDeliveryDevice()) return;
        if (!cfg.isArmadaPromptPending() && !cfg.isArmadaRequired()) return;
        if (dao.isMultiUserEnabled() && dao.getCurrentUserId() <= 0) return;
        // Rit sedang berjalan: muatannya sudah di kendaraan. Tanyakan lagi setelah rit selesai.
        if (!dao.getDeliveryRunningTrxIds().isEmpty()) return;
        long now = System.currentTimeMillis();
        if (now - lastAttemptAt < RETRY_MS) return;
        lastAttemptAt = now;
        show(a, true, null, null);
    }

    /** Ganti armada dari menu; ditolak selama rit berjalan. */
    static void change(Activity a) {
        SettingsDao dao = new SettingsDao(DatabaseHelper.getInstance(a));
        if (!dao.getDeliveryRunningTrxIds().isEmpty()) {
            Toast.makeText(a, "Selesaikan rit yang berjalan sebelum ganti armada.", Toast.LENGTH_LONG).show();
            return;
        }
        show(a, false, null, null);
    }

    /**
     * Menyalakan mode Delivery: {@code onReady} jalan setelah armada dipilih, atau bila cabang belum
     * punya armada. {@code onCancel} jalan bila dibatalkan atau daftar gagal dimuat.
     */
    static void forDeliveryOn(Activity a, Runnable onReady, Runnable onCancel) {
        show(a, false, onReady, onCancel);
    }

    /** Alur pilih armada sedang berjalan (pertanyaan kirim bersama / simpan ke server). Kedaluwarsa 2 menit
     *  supaya dialog yang mati bersama Activity-nya tak mengunci popup selamanya. */
    private static long flowSince = 0L;

    private static void flowStart() { flowSince = System.currentTimeMillis(); }

    private static void flowEnd() { flowSince = 0L; }

    private static boolean isOpen() {
        if (flowSince > 0L && System.currentTimeMillis() - flowSince < 120_000L) return true;
        AlertDialog d = openDialog.get();
        Activity owner = openOwner.get();
        return d != null && d.isShowing() && owner != null && !owner.isFinishing() && !owner.isDestroyed();
    }

    private static void show(Activity a, boolean mandatory, @Nullable Runnable onReady, @Nullable Runnable onCancel) {
        if (loading || isOpen()) {
            if (onCancel != null) onCancel.run();
            return;
        }
        loading = true;
        final SyncSettings cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(a)));
        new Thread(() -> {
            JSONObject res = null;
            try {
                res = new SyncApi(cfg).armadasWithAdvice(LocationReporter.currentStaffUuid(a));
            } catch (Exception ignored) {
            }
            final JSONObject resF = res;
            a.runOnUiThread(() -> {
                loading = false;
                if (a.isFinishing() || a.isDestroyed()) return;
                JSONArray list = resF != null ? resF.optJSONArray("armadas") : null;
                if (list != null) cfg.setArmadaListJson(list.toString());   // untuk form Pengeluaran Kendaraan
                if (list == null) {
                    Toast.makeText(a, "Daftar armada gagal dimuat. Periksa koneksi.", Toast.LENGTH_LONG).show();
                    if (onCancel != null) onCancel.run();
                } else if (list.length() == 0) {
                    cfg.setArmadaPromptPending(false);
                    cfg.setArmadaRequired(false);
                    if (onReady != null) onReady.run();
                    else if (!mandatory) Toast.makeText(a, "Belum ada armada di cabang ini.", Toast.LENGTH_LONG).show();
                } else {
                    showList(a, cfg, list, resF.optJSONArray("partner_candidates"),
                            resF.optLong("current_id", 0L), resF.optJSONObject("advice"), mandatory, onReady, onCancel);
                }
            });
        }).start();
    }

    private static void showList(Activity a, SyncSettings cfg, JSONArray list, @Nullable JSONArray candidates,
                                 long currentId, @Nullable JSONObject advice, boolean mandatory,
                                 @Nullable Runnable onReady, @Nullable Runnable onCancel) {
        long[] ids = new long[list.length()];
        for (int i = 0; i < ids.length; i++) ids[i] = list.optJSONObject(i).optLong("id");
        // 👍 Saran kendaraan dari server: hanya tulisan di barisnya. Urutan, centang, dan pilihannya tetap.
        final long advised = advice != null ? ArmadaAdvice.shownId(advice.optLong("armada_id", 0L), ids) : 0L;
        CharSequence[] labels = new CharSequence[list.length() + 1];
        for (int i = 0; i < list.length(); i++) {
            labels[i] = label(a, list.optJSONObject(i), currentId, ids[i] == advised && advised > 0
                    ? (advice.isNull("reason") ? "" : advice.optString("reason")) : null);
        }
        labels[list.length()] = (cfg.isArmadaNonDelivery() ? "✓ " : "") + "🚫 Non Delivery\nTidak ikut membantu pengiriman";
        AlertDialog.Builder b = new AlertDialog.Builder(a)
                .setTitle("🚚 Pilih armada yang dipakai")
                .setItems(labels, (d, which) -> {
                    if (which == list.length()) {
                        try {
                            select(a, cfg, new JSONObject().put("id", 0L).put("name", "Non Delivery").put("capacity", 0),
                                    null, null, advised, mandatory, onReady, onCancel);
                        } catch (org.json.JSONException ignored) {
                        }
                    } else {
                        chooseArmada(a, cfg, list.optJSONObject(which), candidates, advised, mandatory, onReady, onCancel);
                    }
                })
                .setCancelable(!mandatory);
        if (!mandatory) {
            b.setNegativeButton("Batal", (d, w) -> { if (onCancel != null) onCancel.run(); });
            b.setOnCancelListener(d -> { if (onCancel != null) onCancel.run(); });
        }
        openDialog = new WeakReference<>(b.show());
        openOwner = new WeakReference<>(a);
    }

    /** @param reason alasan saran untuk armada ini, null = tidak disarankan */
    private static CharSequence label(Activity a, JSONObject o, long currentId, @Nullable String reason) {
        List<String> usedBy = new ArrayList<>();
        JSONArray used = o.optJSONArray("used_by");
        for (int i = 0; used != null && i < used.length(); i++) usedBy.add(used.optString(i));
        String text = ArmadaAdvice.label(o.optString("name"), o.optInt("capacity"), o.optLong("id") == currentId,
                o.optBoolean("shared_delivery", false), usedBy, reason);
        if (reason == null) return text;
        SpannableString s = new SpannableString(text);
        int from = text.length() - ArmadaAdvice.line(reason).length();
        s.setSpan(new StyleSpan(Typeface.BOLD), from, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new ForegroundColorSpan(ContextCompat.getColor(a, R.color.green)), from, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    /**
     * Armada "kirim bersama" (sakelar di web): tanyakan dulu apakah HP ini mengirim bersama operator lain.
     * Ya → pilih operator pasangan, poin galon dibagi berdua. Armada biasa langsung dipilih.
     */
    private static void chooseArmada(Activity a, SyncSettings cfg, JSONObject armada, @Nullable JSONArray candidates,
                                     long advised, boolean mandatory, @Nullable Runnable onReady, @Nullable Runnable onCancel) {
        if (!armada.optBoolean("shared_delivery", false)) {
            select(a, cfg, armada, null, null, advised, mandatory, onReady, onCancel);
            return;
        }
        flowStart();
        final String me = LocationReporter.currentStaffUuid(a);
        final java.util.List<String[]> people = new java.util.ArrayList<>();   // {uuid, nama}
        for (int i = 0; candidates != null && i < candidates.length(); i++) {
            JSONObject c = candidates.optJSONObject(i);
            if (c == null || c.optString("uuid").isEmpty() || c.optString("uuid").equals(me)) continue;
            people.add(new String[]{c.optString("uuid"), c.optString("name")});
        }
        AlertDialog.Builder q = new AlertDialog.Builder(a)
                .setCancelable(false)
                .setTitle("🤝 Kirim bersama?")
                .setMessage("Apakah kamu mengirim bersama operator lain dengan " + armada.optString("name")
                        + "?\n\nJika ya, poin galon pengiriman dibagi berdua dengan operator itu.")
                .setPositiveButton("Ya, pilih operator", (d, w) -> {
                    if (people.isEmpty()) {
                        Toast.makeText(a, "Belum ada operator lain yang bisa dipilih. Mengirim sendiri.", Toast.LENGTH_LONG).show();
                        select(a, cfg, armada, null, null, advised, mandatory, onReady, onCancel);
                        return;
                    }
                    String[] names = new String[people.size()];
                    for (int i = 0; i < names.length; i++) names[i] = people.get(i)[1];
                    new AlertDialog.Builder(a)
                            .setCancelable(false)
                            .setTitle("Kirim bersama siapa?")
                            .setItems(names, (d2, which) -> select(a, cfg, armada, people.get(which)[0],
                                    people.get(which)[1], advised, mandatory, onReady, onCancel))
                            .setNegativeButton("Kembali", (d2, w2) ->
                                    chooseArmada(a, cfg, armada, candidates, advised, mandatory, onReady, onCancel))
                            .show();
                })
                .setNegativeButton("Tidak, sendiri", (d, w) -> select(a, cfg, armada, null, null, advised, mandatory, onReady, onCancel));
        if (!mandatory) {
            q.setNeutralButton("Batal", (d, w) -> { flowEnd(); if (onCancel != null) onCancel.run(); });
        }
        q.show();
    }

    private static void select(Activity a, SyncSettings cfg, JSONObject armada, @Nullable String partnerUuid,
                               @Nullable String partnerName, long advised, boolean mandatory,
                               @Nullable Runnable onReady, @Nullable Runnable onCancel) {
        final String staffUuid = LocationReporter.currentStaffUuid(a);
        flowStart();
        new Thread(() -> {
            boolean ok = false;
            String failMsg = null;
            try {
                JSONObject r = new SyncApi(cfg).selectArmada(armada.optLong("id"), staffUuid, partnerUuid, advised);
                cfg.setMaxLoad(r.optInt("max_load", armada.optInt("capacity")));
                cfg.setArmadaName(armada.optString("name"));
                cfg.setArmadaId(armada.optLong("id"));
                cfg.setArmadaNonDelivery(armada.optLong("id") == 0L);
                cfg.setArmadaPartner(partnerUuid != null && !partnerUuid.isEmpty() && partnerName != null ? partnerName : "");
                cfg.setArmadaRequired(false);
                cfg.setArmadaPromptPending(false);
                ok = true;
            } catch (SyncApi.SyncException se) {
                failMsg = se.serverMessage();
            } catch (Exception ignored) {
            }
            final boolean okF = ok;
            final String failF = failMsg;
            a.runOnUiThread(() -> {
                flowEnd();
                if (a.isFinishing() || a.isDestroyed()) return;
                if (okF) {
                    if (armada.optLong("id") == 0L) {
                        Toast.makeText(a, "Non Delivery: tidak ikut membantu pengiriman.", Toast.LENGTH_LONG).show();
                    } else Toast.makeText(a, "Armada: " + armada.optString("name") + " · "
                            + armada.optInt("capacity") + " galon"
                            + (partnerName != null && partnerUuid != null ? " · bersama " + partnerName : ""),
                            Toast.LENGTH_LONG).show();
                    a.invalidateOptionsMenu();
                    if (onReady != null) onReady.run();
                } else {
                    Toast.makeText(a, failF != null && !failF.isEmpty() ? failF : "Armada gagal disimpan. Periksa koneksi.",
                            Toast.LENGTH_LONG).show();
                    if (mandatory) lastAttemptAt = 0L;
                    if (mandatory) askIfNeeded(a);
                    else if (onCancel != null) onCancel.run();
                }
            });
        }).start();
    }
}
