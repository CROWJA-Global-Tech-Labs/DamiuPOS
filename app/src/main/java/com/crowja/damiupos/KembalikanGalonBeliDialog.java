package com.crowja.damiupos;

import android.app.Activity;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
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
import com.crowja.damiupos.util.BottleRefund;

import org.json.JSONObject;

import java.util.UUID;

/**
 * Konsumen mengembalikan galon yang dulu DIBELINYA: uangnya dikembalikan sebesar harga belinya dan otomatis masuk
 * Pengeluaran HP ini. Riwayat belinya bisa tercatat di HP lain, jadi sisa & harganya diambil dari server; transaksi
 * Galon Kembali dan pengeluarannya dibuat server lalu turun lewat sinkron. Butuh internet.
 */
public final class KembalikanGalonBeliDialog {

    private KembalikanGalonBeliDialog() {}

    private static final String TITLE = "🍶 Kembalikan Galon Beli";

    public static void show(final Activity act, final String customerUuid, final String customerName,
                            final Runnable onSaved) {
        if (act == null) return;
        final SyncSettings cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(act)));
        if (!cfg.isEnrolled()) {
            toast(act, "Perangkat belum terhubung ke server.");
            return;
        }
        // Penjualan yang belum terunggah ikut dikirim, supaya pembeliannya dikenal server.
        SyncScheduler.syncNow(act.getApplicationContext());
        if (customerUuid == null || customerUuid.isEmpty()) {
            toast(act, "Pelanggan belum tersinkron ke server. Coba lagi sebentar.");
            return;
        }
        final AlertDialog loading = new AlertDialog.Builder(act)
                .setTitle(TITLE)
                .setMessage("Mengambil riwayat pembelian galon…")
                .setNegativeButton("Batal", null)
                .show();
        new Thread(() -> {
            JSONObject res = null;
            String err = null;
            try {
                res = new SyncApi(cfg).bottleReturns(customerUuid);
            } catch (Exception e) {
                err = message(e, "Gagal mengambil data");
            }
            final JSONObject fRes = res;
            final String fErr = err;
            act.runOnUiThread(() -> {
                if (act.isFinishing() || act.isDestroyed() || !loading.isShowing()) return;
                loading.dismiss();
                if (fRes == null) {
                    info(act, fErr);
                } else {
                    showForm(act, cfg, customerUuid, customerName, BottleRefund.from(fRes), onSaved);
                }
            });
        }).start();
    }

    private static void showForm(final Activity act, final SyncSettings cfg, final String customerUuid,
                                 final String customerName, final BottleRefund data, final Runnable onSaved) {
        if (data.available < 1) {
            info(act, data.emptyMessage(customerName));
            return;
        }
        final int pad = (int) (16 * act.getResources().getDisplayMetrics().density);
        final LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad / 2, pad, 0);

        final TextView hint = new TextView(act);
        hint.setText(data.intro(customerName));
        hint.setTextSize(13f);
        root.addView(hint);

        final TextView label = new TextView(act);
        label.setText("Jumlah galon dikembalikan (maksimal " + data.available + ")");
        label.setTextSize(13f);
        label.setPadding(0, pad, 0, 0);
        root.addView(label);

        final EditText qty = new EditText(act);
        qty.setInputType(InputType.TYPE_CLASS_NUMBER);
        qty.setSelectAllOnFocus(true);
        root.addView(qty);

        final TextView total = new TextView(act);
        total.setTextSize(18f);
        total.setTypeface(total.getTypeface(), android.graphics.Typeface.BOLD);
        total.setPadding(0, pad / 2, 0, 0);
        root.addView(total);

        final TextView detail = new TextView(act);
        detail.setTextSize(13f);
        root.addView(detail);

        final EditText note = new EditText(act);
        note.setHint("Catatan (opsional)");
        note.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        root.addView(note);

        final ScrollView scroll = new ScrollView(act);
        scroll.addView(root);

        final AlertDialog dialog = new AlertDialog.Builder(act)
                .setTitle(TITLE)
                .setView(scroll)
                .setPositiveButton("Kembalikan", null)
                .setNegativeButton("Batal", null)
                .create();

        // Satu kunci per layar: kirim ulang sesudah sinyal putus tidak membayar dua kali.
        final String key = UUID.randomUUID().toString();
        dialog.setOnShowListener(d -> {
            final Button pos = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            final Runnable render = () -> {
                int n = parse(qty);
                boolean valid = n >= 1 && n <= data.available;
                total.setText(valid ? "Berikan " + BottleRefund.rp(data.amount(n)) + " ke konsumen" : "Isi 1 sampai " + data.available);
                detail.setText(valid ? data.breakdown(n) : "");
                pos.setEnabled(valid);
            };
            qty.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void afterTextChanged(Editable s) { render.run(); }
            });
            qty.setText(String.valueOf(data.available));
            pos.setOnClickListener(v -> submit(act, cfg, customerUuid, key, parse(qty), data,
                    note.getText().toString().trim(), dialog, qty, onSaved));
        });
        dialog.show();
    }

    private static void submit(final Activity act, final SyncSettings cfg, final String customerUuid, final String key,
                               final int n, final BottleRefund data, final String note, final AlertDialog dialog,
                               final EditText qty, final Runnable onSaved) {
        final Button pos = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        final Button neg = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        pos.setEnabled(false);
        pos.setText("Menyimpan…");
        neg.setEnabled(false);
        qty.setEnabled(false);
        dialog.setCancelable(false);
        new Thread(() -> {
            String ok = null;
            String err = null;
            try {
                final DatabaseHelper dbh = DatabaseHelper.getInstance(act);
                final SettingsDao sdao = new SettingsDao(dbh);
                JSONObject body = new JSONObject();
                body.put("uuid", key);
                body.put("qty", n);
                body.put("shown_amount", data.amount(n));
                if (!note.isEmpty()) body.put("note", note);
                final String uname = sdao.getCurrentUserName();
                if (uname != null && !uname.isEmpty()) body.put("requester_name", uname);
                final long uid = sdao.getCurrentUserId();
                final String staff = uid > 0 ? new UserDao(dbh).getSyncUuidById(uid) : null;
                if (staff != null && !staff.isEmpty()) body.put("requester_staff_uuid", staff);
                ok = new SyncApi(cfg).returnBottles(customerUuid, body).optString("message", "Galon dikembalikan.");
            } catch (Exception e) {
                err = message(e, "Belum tersimpan");
            }
            final String fOk = ok;
            final String fErr = err;
            act.runOnUiThread(() -> {
                if (act.isFinishing() || act.isDestroyed()) return;
                if (fOk != null) {
                    dialog.dismiss();
                    SyncScheduler.syncNow(act.getApplicationContext());
                    info(act, fOk);
                    if (onSaved != null) onSaved.run();
                    return;
                }
                toast(act, fErr);
                pos.setEnabled(true);
                pos.setText("Kembalikan");
                neg.setEnabled(true);
                qty.setEnabled(true);
                dialog.setCancelable(true);
            });
        }).start();
    }

    private static int parse(EditText e) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static String message(Exception e, String prefix) {
        if (e instanceof SyncApi.SyncException) {
            SyncApi.SyncException se = (SyncApi.SyncException) e;
            return se.serverMessage() != null ? se.serverMessage() : prefix + " (kode " + se.code + ").";
        }
        return prefix + ". Periksa koneksi internet, lalu coba lagi.";
    }

    private static void info(Activity act, String msg) {
        new AlertDialog.Builder(act).setTitle(TITLE).setMessage(msg).setPositiveButton("OK", null).show();
    }

    private static void toast(Activity act, String msg) {
        Toast.makeText(act, msg, Toast.LENGTH_LONG).show();
    }
}
