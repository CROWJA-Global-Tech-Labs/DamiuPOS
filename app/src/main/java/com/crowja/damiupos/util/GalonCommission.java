package com.crowja.damiupos.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.InputType;
import android.widget.EditText;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.db.UserDao;
import com.crowja.damiupos.model.Transaction;
import com.crowja.damiupos.model.User;

/**
 * 💰 Komisi galon kembali (cermin web: Payslip + GalonReturnCommission). Tiap tugas galon kembali berdiri sendiri
 * membawa komisi per galon yang DIBEKUKAN saat dibuat dan dibayar ke yang menyelesaikannya:
 * <ul>
 *   <li>dibuat ADMIN (web / HP ini) → nilai input "Komisi per galon", default = nilai terakhir yang dipakai admin
 *       di HP ini (disimpan, awal Rp 0);</li>
 *   <li>dibuat staf biasa → HP membiarkannya kosong (null); server mengisinya dari Pengaturan Gaji staf itu;</li>
 *   <li>cron Sapu Pelanggan Stale / Agen AI → diisi server.</li>
 * </ul>
 */
public final class GalonCommission {
    private static final String PREFS = "galon_commission";
    private static final String K_LAST = "admin_last_per_galon";

    private GalonCommission() {}

    /** Operator yang sedang login berperan ADMIN? Hanya admin yang mengisi komisi sendiri. */
    public static boolean operatorIsAdmin(Context ctx) {
        try {
            DatabaseHelper db = DatabaseHelper.getInstance(ctx);
            long uid = new SettingsDao(db).getCurrentUserId();
            if (uid <= 0) return false;
            User u = new UserDao(db).getById(uid);
            return u != null && u.isAdmin();
        } catch (Throwable t) {
            return false;
        }
    }

    public static double lastValue(Context ctx) {
        return Math.max(0, ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat(K_LAST, 0f));
    }

    public static void remember(Context ctx, double v) {
        SharedPreferences.Editor e = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        e.putFloat(K_LAST, (float) Math.max(0, v)).apply();
    }

    /** Field angka berisi nilai terakhir (kosong bila 0 supaya hint terlihat). */
    public static EditText newInput(Context ctx) {
        EditText et = new EditText(ctx);
        et.setInputType(InputType.TYPE_CLASS_NUMBER);
        et.setHint("Komisi per galon (Rp)");
        prefill(ctx, et);
        return et;
    }

    public static void prefill(Context ctx, EditText et) {
        double last = lastValue(ctx);
        et.setText(last > 0 ? String.valueOf((long) last) : "0");
    }

    /** Angka dari field (bukan angka/kosong → 0). */
    public static double parse(EditText et) {
        if (et == null) return 0;
        String s = et.getText() == null ? "" : et.getText().toString().replaceAll("[^0-9]", "");
        if (s.isEmpty()) return 0;
        try {
            return Math.min(1_000_000d, Double.parseDouble(s));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** "💰 Komisi Rp 2.000/galon", atau null bila transaksi ini tak berkomisi. */
    public static String label(Transaction t) {
        if (t == null || !Transaction.TYPE_KEMBALI.equals(t.getType())) return null;
        double c = t.commissionPerGalon();
        if (c <= 0) return null;
        return "💰 Komisi " + rupiah(c) + "/galon";
    }

    public static String rupiah(double v) {
        return "Rp " + String.format(java.util.Locale.US, "%,d", Math.round(v)).replace(',', '.');
    }
}
