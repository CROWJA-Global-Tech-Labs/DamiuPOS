package com.crowja.damiupos;

import android.app.Activity;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.db.UserDao;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncScheduler;
import com.crowja.damiupos.sync.SyncSettings;

import org.json.JSONObject;

/**
 * Staf mengajukan jumlah galon yang SEBENARNYA dipinjam pelanggan. Server mengirimnya ke email
 * laporan untuk persetujuan dan menerimanya otomatis bila 24 jam tak ada tindakan. TIDAK ada
 * perubahan lokal: angka baru tiba lewat sinkron sesudah diterima. Koreksi LANGSUNG tetap milik
 * Admin ({@code CustomerDetailActivity.showKoreksiPinjamDialog}). Cermin {@link DeliveryVoidDialog}.
 */
public final class KoreksiPinjamDialog {

    private KoreksiPinjamDialog() {}

    private static final String SEND = "Kirim untuk Persetujuan";

    public static void show(final Activity act, final String customerUuid, final String customerName,
                            final int shown) {
        if (act == null) return;
        final DatabaseHelper dbh = DatabaseHelper.getInstance(act);
        final SyncSettings cfg = new SyncSettings(new SettingsDao(dbh));
        if (!cfg.isEnrolled()) {
            toast(act, "Perangkat belum terhubung ke server — koreksi perlu persetujuan.");
            return;
        }
        // Kirim dulu transaksi yang belum terunggah, supaya angka server sama dengan yang tampil di sini.
        SyncScheduler.syncNow(act.getApplicationContext());
        if (customerUuid == null || customerUuid.isEmpty()) {
            toast(act, "Pelanggan belum tersinkron ke server. Coba lagi sebentar.");
            return;
        }

        final int pad = (int) (16 * act.getResources().getDisplayMetrics().density);
        final LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad / 2, pad, 0);

        final TextView hint = new TextView(act);
        hint.setText("Hitung galon yang benar-benar ada di " + customerName + ". Catatan sekarang: "
                + shown + " galon.\n\nKoreksi dikirim ke email laporan untuk disetujui, dan diterima "
                + "otomatis bila 24 jam tidak ada tindakan.");
        hint.setTextSize(13f);
        root.addView(hint);

        final EditText qty = new EditText(act);
        qty.setHint("Jumlah galon aktual");
        qty.setInputType(InputType.TYPE_CLASS_NUMBER);
        root.addView(qty);

        final EditText note = new EditText(act);
        note.setHint("Alasan (wajib, min. 5 karakter)…");
        note.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        note.setMinLines(2);
        root.addView(note);
        root.addView(DeliveryVoidDialog.buildQuickReasonRow(act, note, new String[]{
                "Dihitung di tempat pelanggan", "Galon kembali tak tercatat", "Lainnya (jelaskan)"}));

        final ScrollView scroll = new ScrollView(act);
        scroll.addView(root);

        final AlertDialog dialog = new AlertDialog.Builder(act)
                .setTitle("✏️ Koreksi Galon Dipinjam")
                .setView(scroll)
                .setPositiveButton(SEND, null)
                .setNegativeButton("Batal", null)
                .create();

        // Angka yang dibandingkan server; diperbarui bila server menjawab angkanya berbeda.
        final int[] basis = {shown};
        dialog.setOnShowListener(d -> {
            final Button pos = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            pos.setOnClickListener(v -> {
                int target;
                try {
                    target = Integer.parseInt(qty.getText().toString().trim());
                } catch (NumberFormatException e) {
                    target = -1;
                }
                if (target < 0 || target > 100000) {
                    toast(act, "Isi jumlah galon aktual.");
                    return;
                }
                if (target == basis[0]) {
                    toast(act, "Jumlahnya sama dengan catatan — tidak ada yang dikoreksi.");
                    return;
                }
                final String reason = note.getText().toString().trim();
                if (reason.length() < 5) {
                    toast(act, "Isi alasan dulu (min. 5 karakter).");
                    return;
                }
                pos.setEnabled(false);
                pos.setText("Mengirim…");
                dialog.setCancelable(false);
                final Button neg = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
                if (neg != null) neg.setEnabled(false);
                submit(act, dbh, cfg, customerUuid, target, basis, reason, dialog, hint, pos, neg);
            });
        });
        dialog.show();
    }

    private static void submit(final Activity act, final DatabaseHelper dbh, final SyncSettings cfg,
                               final String customerUuid, final int target, final int[] basis,
                               final String reason, final AlertDialog dialog, final TextView hint,
                               final Button pos, final Button neg) {
        new Thread(() -> {
            String okMsg = null;
            String errMsg = null;
            int serverQty = -1;
            try {
                final SettingsDao sdao = new SettingsDao(dbh);
                final long uid = sdao.getCurrentUserId();
                final String uname = sdao.getCurrentUserName();

                JSONObject body = new JSONObject();
                body.put("customer_uuid", customerUuid);
                body.put("qty", target);
                body.put("shown_qty", basis[0]);
                body.put("note", reason);
                if (uname != null && !uname.isEmpty()) body.put("requester_name", uname);
                if (uid > 0) {
                    String reqUuid = new UserDao(dbh).getSyncUuidById(uid);
                    if (reqUuid != null && !reqUuid.isEmpty()) body.put("requester_staff_uuid", reqUuid);
                }
                okMsg = new SyncApi(cfg).proposeGalonCorrection(body)
                        .optString("message", "Koreksi dikirim untuk persetujuan.");
            } catch (SyncApi.SyncException se) {
                errMsg = se.serverMessage();
                if (errMsg == null) errMsg = "Gagal mengirim (kode " + se.code + ").";
                if (se.code == 409) {
                    try {
                        serverQty = new JSONObject(se.body).optInt("server_qty", -1);
                    } catch (Exception ignored) { /* pesan umum sudah cukup */ }
                }
            } catch (Exception e) {
                errMsg = "Gagal mengirim — periksa koneksi internet.";
            }

            final String fOk = okMsg;
            final String fErr = errMsg;
            final int fServer = serverQty;
            act.runOnUiThread(() -> {
                if (act.isFinishing() || act.isDestroyed()) return;
                if (fOk != null) {
                    toast(act, fOk);
                    dialog.dismiss();
                    return;
                }
                toast(act, fErr);
                if (fServer >= 0) {
                    // Tampilkan angka server di dialog; tekan Kirim lagi = tetap ajukan terhadap angka itu.
                    basis[0] = fServer;
                    hint.setText(fErr + "\n\nBila jumlah aktual yang Anda isi sudah benar, tekan \""
                            + SEND + "\" lagi.");
                    SyncScheduler.syncNow(act.getApplicationContext());
                }
                pos.setEnabled(true);
                pos.setText(SEND);
                dialog.setCancelable(true);
                if (neg != null) neg.setEnabled(true);
            });
        }).start();
    }

    private static void toast(Activity act, String msg) {
        Toast.makeText(act, msg, Toast.LENGTH_LONG).show();
    }
}
