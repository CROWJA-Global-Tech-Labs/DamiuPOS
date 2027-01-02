package com.crowja.damiupos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.sync.SyncSettings;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Form Transaksi Baru lama dan ringkas harus menulis baris database yang SAMA untuk isian yang sama.
 * Tiap kasus mengisi kedua form dari data contoh yang sama lewat kolom dan dialog yang dilihat staf, lalu
 * membandingkan isi tabelnya. MENGHAPUS data aplikasi: hanya jalan di emulator yang belum terdaftar.
 */
@RunWith(AndroidJUnit4.class)
public class SaleFormParityTest {

    private static final String TAG = "SaleFormParity";
    private static final String PAY = "#bayar:";
    private static final String SAVE = "#simpan";
    private static final String[] TABLES = {"transactions", "customers", "customer_debts", "customer_refunds",
            "reseller_withdrawals", "expenses", "customer_gifts", "galon_stock", DatabaseHelper.TABLE_PRODUCT_BONUS};

    private final Instrumentation ins = InstrumentationRegistry.getInstrumentation();
    private final UiAutomation ui = ins.getUiAutomation();
    private final Context ctx = ins.getTargetContext();
    private TransactionActivity act;
    private boolean compact;
    private boolean optionsOpened;

    private interface Fill { void run() throws Exception; }

    @Before
    public void onlyOnFreshEmulator() {
        assumeTrue("hanya emulator", Build.FINGERPRINT.contains("generic") || Build.HARDWARE.contains("ranchu"));
        String base = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(ctx))).getBaseUrl();
        assumeTrue("emulator terdaftar ke server", base.isEmpty() || base.startsWith("http://127.0.0.1"));
        AccessibilityServiceInfo info = ui.getServiceInfo();
        info.flags |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                | AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS;
        ui.setServiceInfo(info);
    }

    // ------------------------------------------------------------------ kasus

    @Test public void tunai() throws Exception {
        same("tunai", jual(1), () -> qty("Mineral Galon", 2), PAY + "Tunai");
        assertFalse("penjualan biasa tak perlu Opsi lain", optionsOpened);
    }

    @Test public void kasbon() throws Exception {
        same("kasbon", jual(1), () -> qty("Bio Galon", 1), PAY + "Hutang");
        assertFalse(optionsOpened);
    }

    @Test public void duaProdukHargaDiubahQris() throws Exception {
        same("dua produk", jual(1), () -> {
            qty("Mineral Galon", 2);
            qty("Bio Galon", 1);
            entry("Bio Galon", R.id.etItemPrice, "7500");
        }, PAY + "QRIS");
        assertFalse(optionsOpened);
    }

    @Test public void ongkirPerGalon() throws Exception {
        same("ongkir per galon", jual(1), () -> {
            qty("Mineral Galon", 2);
            click(R.id.btnOngkirPerGalon);
            set(R.id.etOngkir, "1000");
        }, "Tetap lanjutkan", "Klik sekali lagi untuk lanjut", PAY + "Tunai");
    }

    @Test public void ongkirBorongan() throws Exception {
        same("ongkir borongan", jual(1), () -> {
            qty("Mineral Galon", 2);
            click(R.id.btnOngkirBorongan);
            set(R.id.etOngkir, "5000");
        }, "Tetap lanjutkan", "Klik sekali lagi untuk lanjut", PAY + "Transfer");
    }

    @Test public void wajibOngkirOtomatis() throws Exception {
        same("wajib ongkir", jual(3), () -> qty("Mineral Galon", 2), PAY + "Tunai");
        assertFalse(optionsOpened);
    }

    @Test public void diskon() throws Exception {
        same("diskon", jual(1), () -> {
            qty("Mineral Galon", 2);
            set(R.id.etDiskon, "1500");
        }, PAY + "Tunai");
    }

    @Test public void jualDenganGalonKembali() throws Exception {
        same("jual + kembali", jual(2), () -> {
            qty("Mineral Galon", 3);
            set(R.id.etJumlahKembali, "1");
        }, PAY + "Tunai");
        assertFalse(optionsOpened);
    }

    @Test public void galonKembaliSaja() throws Exception {
        same("galon kembali", kembali(2), () -> set(R.id.etJumlahKembali, "2"), SAVE);
        assertFalse(optionsOpened);
    }

    @Test public void gantiRugi() throws Exception {
        same("ganti rugi", kembali(2), () -> {
            set(R.id.etJumlahKembali, "2");
            click(R.id.btnReturnGantiRugi);
            set(R.id.etHargaGantiRugi, "30000");
            set(R.id.etJumlahRusak, "1");
        }, SAVE);
        assertFalse(optionsOpened);
    }

    @Test public void beliBotol() throws Exception {
        same("beli botol", jual(1), () -> {
            qty("Mineral Galon", 2);
            click(R.id.btnOwnershipBeli);
        }, PAY + "Tunai");
    }

    @Test public void botolSajaTanpaAir() throws Exception {
        same("botol saja", jual(1), () -> qty("Botol Galon", 1), PAY + "Tunai");
    }

    @Test public void botolSendiriCatatanPrioritasReseller() throws Exception {
        same("botol sendiri dll", jual(1), () -> {
            qty("Mineral Galon", 1);
            click(R.id.btnOwnershipBawaSendiri);
            set(R.id.etCatatan, "titip satpam");
            click(R.id.cbPrioritas);
            set(R.id.etPriorityReason, "hajatan");
            click(R.id.cardReseller);
            dialog("Contoh Reseller");
        }, PAY + "Tunai");
    }

    @Test public void hutangLamaDitagih() throws Exception {
        same("tagih hutang", jual(4), () -> qty("Mineral Galon", 1), PAY + "Tunai", "Tagih");
    }

    @Test public void tagihHutangTanpaBarang() throws Exception {
        same("hanya tagih hutang", jual(4), () -> { }, PAY + "Tunai", "Tagih");
    }

    @Test public void cashback() throws Exception {
        same("cashback", jual(5), () -> qty("Mineral Galon", 2), PAY + "Tunai");
        assertFalse(optionsOpened);
    }

    @Test public void saldoKomisi() throws Exception {
        same("saldo komisi", jual(6), () -> {
            qty("Mineral Galon", 1);
            click(R.id.cbUseSaldo);
            set(R.id.etSaldoDipotong, "2000");
        }, PAY + "Tunai");
        assertFalse(optionsOpened);
    }

    @Test public void pencairanKomisiUang() throws Exception {
        same("pencairan", new Intent().putExtra(TransactionActivity.EXTRA_KOMISI_PAYOUT, true)
                .putExtra(TransactionActivity.EXTRA_RESELLER_ID, 6L)
                .putExtra(TransactionActivity.EXTRA_KOMISI_SALDO, 4000.0), () -> set(R.id.etPayoutNominal, "1500"));
    }

    @Test public void promosiGratis() throws Exception {
        same("promosi gratis", new Intent().putExtra(TransactionActivity.EXTRA_PROMOSI, true)
                .putExtra(TransactionActivity.EXTRA_PROMOSI_CUSTOMER_ID, 1L), () -> qty("Mineral Galon", 1), SAVE);
    }

    @Test public void pesananTertunda() throws Exception {
        sameFrom("tertunda", R.id.btnTertunda, jual(1), () -> qty("Mineral Galon", 1), "Lanjutkan", PAY + "Tunai");
    }

    @Test public void simpanDanSelesaikan() throws Exception {
        sameFrom("selesaikan", R.id.btnSimpanMore, jual(1), () -> qty("Mineral Galon", 1),
                "Simpan & Selesaikan", PAY + "Tunai");
        assertFalse(optionsOpened);
    }

    @Test public void tanggalDipilihSendiri() throws Exception {
        // Jangan hari ini: jamnya sama dengan sekarang, jadi tanggal yang hilang tak akan ketahuan.
        String today = ts(0);
        String day = today.startsWith("01", 8) ? "2" : "1";
        same("tanggal", jual(1), () -> {
            qty("Mineral Galon", 1);
            click(R.id.cardDate);
            dialog(day);
            dialog("OK");
            dialog("OK");
        }, PAY + "Tunai");
        assertEquals(0, count("transactions", "_id>100 AND tanggal NOT LIKE '" + today.substring(0, 8) + "0" + day + "%'"));
    }

    @Test public void bonusBeliNGratis1() throws Exception {
        same("bonus", jual(1).putExtra("_bonus", true), () -> qty("Mineral Galon", 2), PAY + "Tunai");
        assertEquals(1, count(DatabaseHelper.TABLE_PRODUCT_BONUS, "1"));
    }

    @Test public void ditugaskanKePerangkatLain() throws Exception {
        same("perangkat lain", jual(1).putExtra("_admin", true), () -> {
            qty("Mineral Galon", 1);
            pickDevice(1);
        }, PAY + "Tunai");
    }

    @Test public void pesananTerbuka() throws Exception {
        same("pesanan terbuka", jual(1).putExtra("_admin", true), () -> {
            qty("Mineral Galon", 1);
            pickDevice(2);
        }, PAY + "Tunai");
    }

    @Test public void bagiKeBeberapaLokasi() throws Exception {
        same("multi lokasi", jual(7).putExtra("_multi", true), () -> {
            dialog("OK");   // info pelanggan multi-lokasi
            qty("Mineral Galon", 2);
            splitToTwo();
        }, PAY + "Tunai");
    }

    // ------------------------------------------------------------------ perilaku khusus form ringkas

    @Test public void ongkirWajibKosong_membukaOpsiDanKolomnya() throws Exception {
        seed(true, false);
        open(jual(3));
        qty("Mineral Galon", 1);
        ins.runOnMainSync(() -> ((EditText) act.findViewById(R.id.etOngkir)).setText(""));
        assertFalse(act.findViewById(R.id.etOngkir).isShown());
        assertTrue(text(R.id.tvSaleOptionsSummary).contains("Ongkir wajib, belum diisi"));
        click(R.id.btnSimpan);
        dialog("Perbaiki dulu");
        waitFor(() -> act.findViewById(R.id.etOngkir).isShown() && act.findViewById(R.id.etOngkir).isFocused());
        closeAll();
    }

    @Test public void hargaBotolNol_membukaOpsiDanKolomnya() throws Exception {
        seed(true, false);
        open(jual(1));
        qty("Mineral Galon", 1);
        ins.runOnMainSync(() -> {
            ((EditText) entryRoot("Botol Galon").findViewById(R.id.etItemQty)).setText("1");
            ((EditText) entryRoot("Botol Galon").findViewById(R.id.etItemPrice)).setText("0");
        });
        click(R.id.btnSimpan);
        View price = entryRoot("Botol Galon").findViewById(R.id.etItemPrice);
        waitFor(() -> price.isShown() && price.isFocused());
        assertEquals(0, count("transactions", "_id>100"));
        closeAll();
    }

    /** HP mematikan aplikasi di latar: perangkat tujuan di bagian terlipat tetap seperti pilihan staf. */
    @Test public void layarDipulihkan_perangkatTujuanTetap() throws Exception {
        seed(true, true);
        open(jual(1));
        pickDevice(1);
        ins.runOnMainSync(() -> act.findViewById(R.id.rowSaleOptions).performClick());
        TransactionActivity first = act;
        ins.runOnMainSync(first::recreate);
        waitFor(() -> resumed(TransactionActivity.class) != null && resumed(TransactionActivity.class) != first);
        act = (TransactionActivity) resumed(TransactionActivity.class);
        assertFalse(act.findViewById(R.id.spinnerAssignDevice).isShown());
        assertTrue(text(R.id.tvSaleOptionsSummary), text(R.id.tvSaleOptionsSummary).contains("Dikerjakan oleh HP Contoh"));
        assertEquals(1, ((android.widget.Spinner) act.findViewById(R.id.spinnerAssignDevice)).getSelectedItemPosition());
        closeAll();
    }

    @Test public void gantiTampilan_bertanyaBilaSudahDiisi() throws Exception {
        seed(true, false);
        open(jual(1));
        ins.runOnMainSync(() -> ((androidx.appcompat.widget.Toolbar) act.findViewById(R.id.toolbar)).showOverflowMenu());
        dialog("Pakai form lama");
        TransactionActivity first = act;
        waitFor(first::isFinishing);
        waitFor(() -> resumed(TransactionActivity.class) != null && resumed(TransactionActivity.class) != first);
        act = (TransactionActivity) resumed(TransactionActivity.class);
        assertEquals(null, act.findViewById(R.id.rowSaleOptions));
        compact = false;
        qty("Mineral Galon", 2);
        ins.runOnMainSync(() -> ((androidx.appcompat.widget.Toolbar) act.findViewById(R.id.toolbar)).showOverflowMenu());
        dialog("Pakai form ringkas");
        dialog("Batal");
        SystemClock.sleep(300);
        assertFalse(act.isFinishing());
        assertEquals("2", ((EditText) entryRoot("Mineral Galon").findViewById(R.id.etItemQty)).getText().toString());
        closeAll();
    }

    // ------------------------------------------------------------------ mesin pembanding

    private static Intent jual(long customer) {
        return new Intent().putExtra("type", "JUAL").putExtra("customer_id", customer);
    }

    private static Intent kembali(long customer) {
        return new Intent().putExtra("type", "KEMBALI").putExtra("customer_id", customer);
    }

    private void same(String name, Intent intent, Fill fill, String... dialogs) throws Exception {
        sameFrom(name, R.id.btnSimpan, intent, fill, dialogs);
    }

    private void sameFrom(String name, int button, Intent intent, Fill fill, String... dialogs) throws Exception {
        String lama = run(false, button, intent, fill, dialogs);
        String baru = run(true, button, intent, fill, dialogs);
        Log.i(TAG, name + " LAMA\n" + lama);
        assertEquals(name, lama, baru);
        assertTrue(name + ": tidak ada yang tersimpan", !lama.equals(before));
        Log.i(TAG, name + " SAMA");
    }

    private String before;

    private String run(boolean compactUi, int button, Intent intent, Fill fill, String... dialogs) throws Exception {
        seed(compactUi, intent.getBooleanExtra("_admin", false));
        if (intent.getBooleanExtra("_multi", false)) allowMulti();
        if (intent.getBooleanExtra("_bonus", false)) {
            new SettingsDao(DatabaseHelper.getInstance(ctx)).set("product_bonus_threshold", "2");
            db().execSQL("UPDATE customers SET bonus_enabled=1 WHERE _id=1");
        }
        before = dump();
        open(intent);
        fill.run();
        click(button);
        for (String d : dialogs) {
            if (d.startsWith(PAY)) {
                String m = d.substring(PAY.length());
                if (!compactUi) { dialog("Lanjut"); dialog(m.equals("Hutang") ? "Hutang (bayar nanti)" : m); }
                else dialog(m);
            } else if (d.equals(SAVE)) {
                dialog(compactUi || !"Jual".equals(jenis()) ? "Simpan" : "Lanjut");   // promosi gratis di form lama
            } else {
                dialog(d);
            }
        }
        TransactionActivity a = act;
        waitFor(a::isFinishing);
        String out = dump();
        closeAll();
        return out;
    }

    private String jenis() {
        com.google.android.material.button.MaterialButtonToggleGroup g = act.findViewById(R.id.toggleType);
        return g.getCheckedButtonId() == R.id.btnTypeJual ? "Jual" : "Kembali";
    }

    private void open(Intent extras) throws Exception {
        optionsOpened = false;
        Intent i = new Intent(extras).setClassName(ctx, TransactionActivity.class.getName())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        // Bukan startActivitySync: form lama berkedip terus, jadi layarnya tak pernah "diam".
        ctx.startActivity(i);
        waitFor(() -> resumed(TransactionActivity.class) != null);
        act = (TransactionActivity) resumed(TransactionActivity.class);
        assertEquals("tata letak", compact, act.findViewById(R.id.rowSaleOptions) != null);
    }

    private void closeAll() {
        ins.runOnMainSync(() -> {
            for (Stage s : new Stage[]{Stage.RESUMED, Stage.PAUSED, Stage.STARTED, Stage.STOPPED, Stage.CREATED}) {
                for (Activity a : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(s)) a.finish();
            }
        });
        SystemClock.sleep(400);
    }

    private Activity resumed(Class<?> type) {
        Activity[] out = {null};
        Runnable r = () -> {
            for (Activity a : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)) {
                if (type.isInstance(a)) out[0] = a;
            }
        };
        ins.runOnMainSync(r);
        return out[0];
    }

    private interface Cond { boolean ok() throws Exception; }

    private static void waitFor(Cond c) throws Exception {
        long until = SystemClock.uptimeMillis() + 8000;
        while (!c.ok()) {
            if (SystemClock.uptimeMillis() > until) throw new AssertionError("waktu habis menunggu layar");
            SystemClock.sleep(80);
        }
        SystemClock.sleep(150);
    }

    /** Seperti staf: kolom yang terlipat hanya bisa dicapai dengan membuka "Opsi lain". */
    private void reach(View v) {
        if (v.isShown()) return;
        if (compact && !act.findViewById(R.id.boxSaleOptions).isShown()) {
            optionsOpened = true;
            ins.runOnMainSync(() -> act.findViewById(R.id.rowSaleOptions).performClick());
            SystemClock.sleep(120);
        }
        assertTrue("tidak terlihat: " + ctx.getResources().getResourceEntryName(v.getId()), v.isShown());
    }

    private void click(int id) {
        View v = act.findViewById(id);
        reach(v);
        ins.runOnMainSync(v::performClick);
        SystemClock.sleep(120);
    }

    private void set(int id, String value) {
        EditText v = act.findViewById(id);
        reach(v);
        ins.runOnMainSync(() -> v.setText(value));
        SystemClock.sleep(120);
    }

    private String text(int id) {
        return ((TextView) act.findViewById(id)).getText().toString();
    }

    private void entry(String product, int id, String value) {
        EditText v = entryRoot(product).findViewById(id);
        reach(v);
        ins.runOnMainSync(() -> v.setText(value));
        SystemClock.sleep(120);
    }

    /** Lewat tombol tambah. */
    private void qty(String product, int n) {
        View plus = entryRoot(product).findViewById(R.id.btnItemPlus);
        reach(plus);
        for (int i = 0; i < n; i++) ins.runOnMainSync(plus::performClick);
        SystemClock.sleep(120);
    }

    private View entryRoot(String product) {
        List<View> names = new ArrayList<>();
        collect(act.getWindow().getDecorView(), R.id.tvItemName, names);
        for (View n : names) {
            if (!((TextView) n).getText().toString().contains(product)) continue;
            View v = n;
            while (v.findViewById(R.id.etItemQty) == null) v = (View) v.getParent();
            return v;
        }
        throw new AssertionError("produk tidak ada: " + product);
    }

    private static void collect(View v, int id, List<View> out) {
        if (v.getId() == id) out.add(v);
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collect(((ViewGroup) v).getChildAt(i), id, out);
        }
    }

    private void pickDevice(int pos) throws Exception {
        android.widget.Spinner sp = act.findViewById(R.id.spinnerAssignDevice);
        reach(sp);
        ins.runOnMainSync(() -> sp.setSelection(pos));
        SystemClock.sleep(120);
    }

    /** Lembar pembagian: lokasi kedua diisi satu galon lewat tombol tambah pertamanya, lalu terapkan. */
    private void splitToTwo() throws Exception {
        ins.runOnMainSync(() -> {
            try {
                java.lang.reflect.Method def = TransactionActivity.class.getDeclaredMethod("buildDefaultParts");
                def.setAccessible(true);
                @SuppressWarnings("unchecked")
                List<com.crowja.damiupos.checkout.CheckoutPart> parts =
                        (List<com.crowja.damiupos.checkout.CheckoutPart>) def.invoke(act);
                parts.get(1).setQty(1, 1);
                java.lang.reflect.Method on = TransactionActivity.class.getDeclaredMethod("setSplitMode", boolean.class, List.class);
                on.setAccessible(true);
                on.invoke(act, true, parts);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        SystemClock.sleep(120);
    }

    /** Ketuk teks di dialog / menu teratas (bukan di form). */
    private void dialog(String label) throws Exception {
        long until = SystemClock.uptimeMillis() + 8000;
        while (true) {
            AccessibilityNodeInfo n = inTopWindow(label);
            if (n != null) {
                SystemClock.sleep(650);   // form ringkas mengabaikan ketukan 0,5 detik pertama
                n = inTopWindow(label);
                for (AccessibilityNodeInfo p = n; p != null; p = p.getParent()) {
                    if (p.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        SystemClock.sleep(250);
                        return;
                    }
                }
            }
            if (SystemClock.uptimeMillis() > until) throw new AssertionError("dialog tidak muncul: " + label + topTexts());
            SystemClock.sleep(100);
        }
    }

    /** Tanggal di kalender tidak ikut terjaring pencarian teks bawaan, jadi telusuri satu per satu. */
    private static AccessibilityNodeInfo exact(AccessibilityNodeInfo n, String label) {
        if (n == null) return null;
        if (n.isVisibleToUser() && label.contentEquals(String.valueOf(n.getText()))) return n;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo hit = exact(n.getChild(i), label);
            if (hit != null) return hit;
        }
        return null;
    }

    /** Isi layar saat gagal, supaya sebabnya terbaca dari laporan tes. */
    private String topTexts() {
        StringBuilder sb = new StringBuilder();
        for (AccessibilityWindowInfo w : ui.getWindows()) {
            sb.append("\n[").append(w.getType()).append("] ");
            if (w.getRoot() != null) texts(w.getRoot(), sb);
        }
        return sb.toString();
    }

    private static void texts(AccessibilityNodeInfo n, StringBuilder sb) {
        if (n.getText() != null) sb.append(n.getText()).append(" | ");
        for (int i = 0; i < n.getChildCount(); i++) if (n.getChild(i) != null) texts(n.getChild(i), sb);
    }

    private AccessibilityNodeInfo inTopWindow(String label) {
        for (AccessibilityWindowInfo w : ui.getWindows()) {
            AccessibilityNodeInfo root = w.getType() == AccessibilityWindowInfo.TYPE_APPLICATION ? w.getRoot() : null;
            if (root == null || !ctx.getPackageName().contentEquals(String.valueOf(root.getPackageName()))) continue;
            if (!root.findAccessibilityNodeInfosByViewId(ctx.getPackageName() + ":id/toolbar").isEmpty()) return null;
            // Teks yang sama persis dulu: isi pesan bisa menyebut nama tombolnya juga.
            AccessibilityNodeInfo part = null;
            for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText(label)) {
                if (!n.isVisibleToUser()) continue;   // mis. tanggal di halaman bulan sebelah
                String t = String.valueOf(n.getText());
                if (t.equalsIgnoreCase(label)) return n;
                if (part == null && label.length() > 8 && t.toLowerCase().contains(label.toLowerCase())) part = n;
            }
            return part != null ? part : exact(root, label);
        }
        return null;
    }

    // ------------------------------------------------------------------ data contoh

    private static String ts(int minutesAgo) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                .format(new Date(System.currentTimeMillis() - minutesAgo * 60_000L));
    }

    private SQLiteDatabase db() {
        return DatabaseHelper.getInstance(ctx).getWritableDatabase();
    }

    private void ins(String table, Object... kv) {
        ContentValues v = new ContentValues();
        for (int i = 0; i < kv.length; i += 2) {
            if (kv[i + 1] == null) v.putNull((String) kv[i]);
            else v.put((String) kv[i], String.valueOf(kv[i + 1]));
        }
        assertTrue(table, db().insertOrThrow(table, null, v) > 0);
    }

    private int count(String table, String where) {
        try (Cursor c = db().rawQuery("SELECT COUNT(*) FROM " + table + " WHERE " + where, null)) {
            c.moveToFirst();
            return c.getInt(0);
        }
    }

    private void seed(boolean compactUi, boolean admin) {
        compact = compactUi;
        List<String> tables = new ArrayList<>();
        try (Cursor c = db().rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'"
                + " AND name NOT LIKE 'android_%'", null)) {
            while (c.moveToNext()) tables.add(c.getString(0));
        }
        db().execSQL("PRAGMA foreign_keys=OFF");
        for (String t : tables) db().delete(t, null, null);
        db().delete("sqlite_sequence", null, null);
        db().execSQL("INSERT INTO sqlite_sequence(name,seq) VALUES('transactions',100)");

        SettingsDao sd = new SettingsDao(DatabaseHelper.getInstance(ctx));
        sd.set("wizard_completed", "1");
        sd.set("harga_botol_galon", "35000");
        sd.set(TransactionActivity.K_NEW_SALE_UI, compactUi ? "1" : "0");
        sd.setLastGalonOwnership("PINJAM");
        if (admin) {
            ins("users", "_id", 1, "name", "Contoh Admin", "pin", "x", "role", "admin", "is_active", 1);
            sd.set("current_user_id", "1");
            sd.set("current_user_name", "Contoh Admin");
            sd.set("sync_device_roster", "[{\"uuid\":\"hp2\",\"name\":\"HP Contoh\"}]");
        }
        ins("products", "_id", 1, "name", "Mineral Galon", "slug", "MIN", "harga_jual", 6000, "sync_uuid", "p1", "synced", 1);
        ins("products", "_id", 2, "name", "Bio Galon", "slug", "BIO", "harga_jual", 8000, "sync_uuid", "p2", "synced", 1);
        String[] names = {"Contoh Biasa", "Contoh Pinjam", "Contoh Ongkir", "Contoh Hutang", "Contoh Cashback",
                "Contoh Reseller", "Contoh Dua Lokasi"};
        for (int i = 1; i <= names.length; i++) {
            double lat = -7.05 - i / 500.0, lng = 110.39 + i / 600.0;
            String loc = "[{\"name\":\"Rumah\",\"lat\":" + lat + ",\"lng\":" + lng + (i == 3 || i == 7 ? ",\"ongkir\":1000" : "") + "}"
                    + (i == 7 ? ",{\"name\":\"Toko\",\"lat\":-7.06,\"lng\":110.42,\"ongkir\":2000}" : "") + "]";
            ins("customers", "_id", i, "name", names[i - 1], "phone", "080000000" + i, "address", "Jl. Contoh " + i,
                    "latitude", lat, "longitude", lng, "photo_url", "x", "locations", loc, "created_at", ts(90000),
                    "is_reseller", i == 6 ? 1 : 0, "reseller_since", i == 6 ? ts(80000) : null,
                    "sync_uuid", "c" + i, "synced", 1);
        }
        oldSale(1, 2, 3, 0);
        oldSale(2, 1, 4, 6);   // komisi untuk pelanggan 6
        ins("customer_debts", "customer_id", 4, "kind", "debt", "amount", 10000, "created_at", ts(5000), "sync_uuid", "d1", "synced", 1);
        ins("customer_refunds", "customer_id", 5, "kind", "credit", "amount", 5000, "created_at", ts(5000), "sync_uuid", "r1", "synced", 1);
    }

    private void oldSale(int id, int customer, int galon, int reseller) {
        ins("transactions", "_id", id, "customer_id", customer, "product_id", 1, "type", "JUAL", "jumlah_galon", galon,
                "harga_per_galon", 6000, "total_harga", galon * 6000, "galon_ownership", "PINJAM", "reseller_id", reseller,
                "items_json", "[{\"pid\":1,\"name\":\"Mineral Galon\",\"qty\":" + galon + ",\"price\":6000}]",
                "payment_method", "TUNAI", "delivery_status", "DONE", "tanggal", ts(4000), "created_at", ts(4000),
                "sync_uuid", "t" + id, "synced", 1);
    }

    /** Pembagian lokasi butuh vonis server; alamatnya loopback tanpa layanan, jadi tak pernah menyentuh server. */
    private void allowMulti() {
        SettingsDao sd = new SettingsDao(DatabaseHelper.getInstance(ctx));
        sd.set("sync_base_url", "http://127.0.0.1:9");
        sd.set("sync_token", "uji");
        sd.set("sync_checkout_multi_enabled", "1");
    }

    // ------------------------------------------------------------------ isi tabel, tanpa nilai acak / jam

    private String dump() {
        StringBuilder sb = new StringBuilder();
        Map<String, String> uuids = new LinkedHashMap<>();
        for (String t : TABLES) {
            assertEquals("tabel " + t, 1, count("sqlite_master", "name='" + t + "'"));
            try (Cursor c = db().rawQuery("SELECT * FROM " + t + " ORDER BY rowid", null)) {
                while (c.moveToNext()) {
                    sb.append(t).append(':');
                    for (int i = 0; i < c.getColumnCount(); i++) {
                        if (c.isNull(i)) continue;
                        sb.append(' ').append(c.getColumnName(i)).append('=').append(stable(c.getString(i), uuids));
                    }
                    sb.append('\n');
                }
            }
        }
        sb.append("last_galon_ownership=")
                .append(new SettingsDao(DatabaseHelper.getInstance(ctx)).getLastGalonOwnership()).append('\n');
        return sb.toString();
    }

    private static String stable(String v, Map<String, String> uuids) {
        if (v.matches("[0-9a-fA-F-]{32,36}") || v.matches("[A-Za-z0-9_-]{16,64}") && v.matches(".*\\d.*")) {
            if (!uuids.containsKey(v)) uuids.put(v, "uuid" + (uuids.size() + 1));
            return uuids.get(v);
        }
        if (v.matches("\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d(\\.\\d+)?")) {
            try {
                Calendar now = Calendar.getInstance(), t = Calendar.getInstance();
                t.setTime(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(v));
                long diff = Math.abs(t.getTimeInMillis() - now.getTimeInMillis());
                if (diff < 600_000L) return "SEKARANG";
                // Kolom yang diisi SQLite memakai UTC.
                if (Math.abs(diff - Math.abs(now.getTimeZone().getRawOffset())) < 600_000L) return "SEKARANG-UTC";
                if (diff < 40 * 86_400_000L) {
                    int a = t.get(Calendar.HOUR_OF_DAY) * 60 + t.get(Calendar.MINUTE);
                    int b = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
                    if (Math.abs(a - b) < 10) return v.substring(0, 10) + " JAM-SEKARANG";
                }
                if (v.substring(0, 10).compareTo("2000") > 0 && t.before(now) && diff > 3 * 86_400_000L / 2) return "DULU";
            } catch (Exception ignored) { }
        }
        return v;
    }
}
