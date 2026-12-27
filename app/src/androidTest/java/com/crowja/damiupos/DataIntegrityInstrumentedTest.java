package com.crowja.damiupos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.content.ContentValues;
import android.content.Context;
import android.content.ContextWrapper;
import android.database.Cursor;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.crowja.damiupos.db.CustomerCashbackDao;
import com.crowja.damiupos.db.CustomerDao;
import com.crowja.damiupos.db.CustomerDebtDao;
import com.crowja.damiupos.db.DatabaseBackupHelper;
import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.ExpenseDao;
import com.crowja.damiupos.db.ResellerWithdrawalDao;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.db.TransactionDao;
import com.crowja.damiupos.model.Customer;
import com.crowja.damiupos.model.Expense;
import com.crowja.damiupos.model.Transaction;
import com.crowja.damiupos.model.TransactionItem;
import com.crowja.damiupos.sync.SyncEngine;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Pencatatan data di SQLite Android sungguhan: buku besar, pemulihan cadangan, dan sinkron melawan server
 * tiruan di dalam uji ini. Databasenya berkas terpisah ("itest_…"), jadi data aplikasi di perangkat tak tersentuh.
 */
@RunWith(AndroidJUnit4.class)
public class DataIntegrityInstrumentedTest {

    /** Konteks yang mengalihkan semua berkas database ke nama berawalan itest_. */
    private static final class IsolatedContext extends ContextWrapper {
        IsolatedContext(Context base) { super(base); }
        @Override public Context getApplicationContext() { return this; }
        @Override public File getDatabasePath(String n) { return super.getDatabasePath(n.startsWith("itest_") ? n : "itest_" + n); }
        @Override public SQLiteDatabase openOrCreateDatabase(String n, int mode, SQLiteDatabase.CursorFactory f) {
            return SQLiteDatabase.openOrCreateDatabase(getDatabasePath(n), f);
        }
        @Override public SQLiteDatabase openOrCreateDatabase(String n, int mode, SQLiteDatabase.CursorFactory f, DatabaseErrorHandler h) {
            return SQLiteDatabase.openOrCreateDatabase(getDatabasePath(n).getPath(), f, h);
        }
    }

    private interface Handler { JSONObject handle(String path, JSONObject body) throws Exception; }

    private Context ctx;
    private DatabaseHelper helper;
    private SQLiteDatabase db;
    private TransactionDao trx;
    private ServerSocket server;
    private volatile Handler handler;

    @Before
    public void setUp() {
        ctx = new IsolatedContext(InstrumentationRegistry.getInstrumentation().getTargetContext());
        DatabaseHelper.resetInstance();
        SQLiteDatabase.deleteDatabase(ctx.getDatabasePath(DatabaseHelper.getDatabaseFileName()));
        open();
    }

    private void open() {
        helper = DatabaseHelper.getInstance(ctx);
        db = helper.getWritableDatabase();
        trx = new TransactionDao(helper);
    }

    @After
    public void tearDown() throws Exception {
        if (server != null) server.close();
        DatabaseHelper.resetInstance();
        SQLiteDatabase.deleteDatabase(ctx.getDatabasePath(DatabaseHelper.getDatabaseFileName()));
    }

    // ------------------------------------------------------------------ pembantu

    private long customer(String name, String phone) {
        Customer c = new Customer();
        c.setName(name);
        c.setPhone(phone);
        long id = new CustomerDao(helper).insert(c);
        assertTrue(id > 0);
        return id;
    }

    private long jual(long customerId, int qty, double price, String tanggal, String pay, String catatan) {
        Transaction t = new Transaction();
        t.setCustomerId(customerId);
        t.setType(Transaction.TYPE_JUAL);
        t.setJumlahGalon(qty);
        t.setHargaPerGalon(price);
        t.setTotalHarga(qty * price);
        t.setTanggal(tanggal);
        t.setPaymentMethod(pay);
        t.setCatatan(catatan);
        t.setItems(new ArrayList<>(Collections.singletonList(new TransactionItem(0, "Galon", qty, price))));
        long id = trx.insert(t);
        assertTrue(id > 0);
        return id;
    }

    private long count(String sql, String... args) {
        try (Cursor c = db.rawQuery(sql, args)) { c.moveToFirst(); return c.getLong(0); }
    }

    private String text(String sql, String... args) {
        try (Cursor c = db.rawQuery(sql, args)) { return c.moveToFirst() ? c.getString(0) : null; }
    }

    // ------------------------------------------------------------------ buku besar

    @Test
    public void hapusPenjualanMembatalkanSemuaYangLahirDarinya() {
        long c = customer("Bu Sari", "0812000001");
        CustomerCashbackDao cashback = new CustomerCashbackDao(helper);
        CustomerDebtDao debt = new CustomerDebtDao(helper);
        cashback.give(c, 6000, "uji", "staf");
        long id = jual(c, 2, 5000, "2026-12-20 09:15:00", "HUTANG", null);
        String uuid = trx.getSyncUuidById(id);
        assertEquals(6000, cashback.spend(c, 6000, uuid, "staf"), 0.01);
        debt.charge(c, 4000, "uji", uuid, "staf");
        // Pasangan galon kembali dalam bentuk yang ditarik dari server (UTC) — waktunya sama, teksnya beda.
        ContentValues k = new ContentValues();
        k.put(DatabaseHelper.COL_CUSTOMER_ID, c);
        k.put(DatabaseHelper.COL_TYPE, Transaction.TYPE_KEMBALI);
        k.put(DatabaseHelper.COL_JUMLAH_GALON, 2);
        k.put(DatabaseHelper.COL_HARGA_PER_GALON, 0);
        k.put(DatabaseHelper.COL_TOTAL_HARGA, 0);
        k.put(DatabaseHelper.COL_CATATAN, "Tukar botol galon");
        java.text.SimpleDateFormat utc = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'.000000Z'", java.util.Locale.US);
        utc.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        k.put(DatabaseHelper.COL_TANGGAL, utc.format(new java.util.Date(com.crowja.damiupos.util.Ts.millis("2026-12-20 09:15:00"))));
        assertTrue(helper.syncInsert(db, DatabaseHelper.TABLE_TRANSACTIONS, k) > 0);

        assertEquals(1, trx.delete(id));
        assertEquals(0, debt.balanceFor(c), 0.01);
        assertEquals(6000, cashback.balanceFor(c), 0.01);
        assertEquals(0, count("SELECT COUNT(*) FROM transactions WHERE customer_id=" + c));
        assertEquals(2, count("SELECT COUNT(*) FROM sync_tombstones WHERE entity='transactions'"));
    }

    @Test
    public void gantiMetodeBayarTidakMenghapusSisaBayarSebagian() {
        long c = customer("Pak Budi", "0812000002");
        CustomerDebtDao debt = new CustomerDebtDao(helper);
        long id = jual(c, 4, 5000, "2026-12-20 10:00:00", "TUNAI", "[BAYAR SEBAGIAN Rp 5.000]");
        debt.charge(c, 15000, "uji", trx.getSyncUuidById(id), "staf");
        trx.updatePaymentMethod(id, "QRIS");
        assertEquals(15000, debt.balanceFor(c), 0.01);
        assertEquals(15000, debt.pay(c, 99000, null, "staf", "lunas"), 0.01);
        assertEquals(0, debt.pay(c, 1000, null, "staf", "lebih"), 0.01);
        assertEquals(0, debt.balanceFor(c), 0.01);
    }

    @Test
    public void selesaiHanyaTercatatSekali() {
        long id = jual(customer("Bu Ani", "0812000003"), 1, 6000, "2026-12-20 11:00:00", "TUNAI", null);
        db.execSQL("UPDATE transactions SET delivery_status='PENDING' WHERE _id=" + id);
        assertTrue(trx.markDelivered(id));
        String at = text("SELECT delivery_done_at FROM transactions WHERE _id=" + id);
        db.execSQL("UPDATE transactions SET synced=1 WHERE _id=" + id);
        assertFalse(trx.markDelivered(id));
        trx.stopDelivery(id);
        assertEquals(at, text("SELECT delivery_done_at FROM transactions WHERE _id=" + id));
        assertEquals("tidak kotor lagi", 1, count("SELECT synced FROM transactions WHERE _id=" + id));
    }

    @Test
    public void pencairanKomisiMengurangiSaldoTepatSekali() {
        long c = customer("Reseller", "0812000004");
        db.execSQL("UPDATE customers SET srv_saldo=50000 WHERE _id=" + c);
        Expense e = new Expense();
        e.setName("Pencairan komisi");
        e.setAmount(20000);
        long exp = new ExpenseDao(helper).insert(e);
        assertTrue(exp > 0);
        ResellerWithdrawalDao dao = new ResellerWithdrawalDao(helper);
        long wd = dao.insert(c, ResellerWithdrawalDao.TYPE_UANG, 0, 20000, "uji", exp);
        assertEquals(20000, dao.pendingNet(c), 0.01);
        dao.onPushed(db, text("SELECT sync_uuid FROM reseller_withdrawals WHERE _id=" + wd));
        db.execSQL("UPDATE reseller_withdrawals SET synced=1");
        assertEquals(0, dao.pendingNet(c), 0.01);
        assertEquals(30000, count("SELECT srv_saldo FROM customers WHERE _id=" + c));
        assertEquals(1, dao.delete(wd));
        assertEquals(50000, count("SELECT srv_saldo FROM customers WHERE _id=" + c));
        assertEquals(0, count("SELECT COUNT(*) FROM expenses"));
    }

    @Test
    public void pencairanAirMemotongSaldoDanKembaliSaatDihapus() {
        long c = customer("Reseller Air", "0812000014");
        db.execSQL("UPDATE customers SET srv_saldo=50000 WHERE _id=" + c);
        ResellerWithdrawalDao dao = new ResellerWithdrawalDao(helper);
        long sale = jual(c, 5, 0, "2026-12-26 09:00:00", "TUNAI", "[PENCAIRAN KOMISI] 5 galon (nilai Rp 30.000)");
        long wd = dao.insertForSale(c, ResellerWithdrawalDao.TYPE_AIR, 5, 30000, "uji", trx.getSyncUuidById(sale));
        assertEquals(20000, new CustomerDao(helper).mergedResellerSaldo(c, true), 0.01);
        dao.onPushed(db, text("SELECT sync_uuid FROM reseller_withdrawals WHERE _id=" + wd));
        db.execSQL("UPDATE reseller_withdrawals SET synced=1");
        assertEquals(20000, new CustomerDao(helper).mergedResellerSaldo(c, true), 0.01);
        trx.delete(sale);
        assertEquals(0, count("SELECT COUNT(*) FROM reseller_withdrawals"));
        assertEquals(50000, new CustomerDao(helper).mergedResellerSaldo(c, true), 0.01);
        assertEquals("server ikut diberi tahu", 1,
                count("SELECT COUNT(*) FROM sync_tombstones WHERE entity='reseller_withdrawals'"));
    }

    @Test
    public void hapusSatuLokasiCheckoutMengembalikanBagiannyaSaja() {
        long c = customer("Reseller Checkout", "0812000015");
        db.execSQL("UPDATE customers SET srv_saldo=50000 WHERE _id=" + c);
        ResellerWithdrawalDao dao = new ResellerWithdrawalDao(helper);
        CustomerDao cust = new CustomerDao(helper);
        long rumah = jual(c, 2, 6000, "2026-12-26 09:00:00", "TUNAI", "[SALDO KOMISI Rp 12.000]");
        long kedai = jual(c, 1, 6000, "2026-12-26 09:00:00", "TUNAI", "[SALDO KOMISI Rp 3.000]");
        db.execSQL("UPDATE transactions SET checkout_uuid='co-1', checkout_size=2, checkout_seq=1 WHERE _id=" + rumah);
        db.execSQL("UPDATE transactions SET checkout_uuid='co-1', checkout_size=2, checkout_seq=2 WHERE _id=" + kedai);
        dao.insertForSale(c, ResellerWithdrawalDao.TYPE_UANG, 0, 15000, "uji", trx.getSyncUuidById(rumah));
        dao.insert(c, ResellerWithdrawalDao.TYPE_UANG, 0, 1000, "pencairan lain", 0);
        assertEquals(34000, cust.mergedResellerSaldo(c, true), 0.01);

        trx.delete(rumah);
        assertEquals(46000, cust.mergedResellerSaldo(c, true), 0.01);
        trx.delete(kedai);
        assertEquals("pencairan lain tak tersentuh", 49000, cust.mergedResellerSaldo(c, true), 0.01);
    }

    @Test
    public void checkoutYangSudahTerkirimDihitungServer() {
        long c = customer("Reseller Terkirim", "0812000016");
        ResellerWithdrawalDao dao = new ResellerWithdrawalDao(helper);
        long rumah = jual(c, 2, 6000, "2026-12-26 09:00:00", "TUNAI", "[SALDO KOMISI Rp 12.000]");
        db.execSQL("UPDATE transactions SET checkout_uuid='co-2', checkout_size=2, checkout_seq=1 WHERE _id=" + rumah);
        dao.insertForSale(c, ResellerWithdrawalDao.TYPE_UANG, 0, 15000, "uji", trx.getSyncUuidById(rumah));
        db.execSQL("UPDATE reseller_withdrawals SET synced=1");
        trx.delete(rumah);
        assertEquals(15000, count("SELECT amount FROM reseller_withdrawals"));
        assertEquals("tidak menimpa hitungan server", 1, count("SELECT synced FROM reseller_withdrawals"));
    }

    @Test
    public void naikVersiMenambahTautanPencairanTanpaKehilanganBaris() {
        long c = customer("Reseller Lama", "0812000017");
        new ResellerWithdrawalDao(helper).insert(c, ResellerWithdrawalDao.TYPE_UANG, 0, 7000, "lama", 0);
        String ddl = text("SELECT sql FROM sqlite_master WHERE name='reseller_withdrawals'");
        db.execSQL("ALTER TABLE reseller_withdrawals RENAME TO wd_baru");
        db.execSQL(ddl.replace("transaction_uuid TEXT, ", ""));
        db.execSQL("INSERT INTO reseller_withdrawals (customer_id,type,amount,created_at) "
                + "SELECT customer_id,type,amount,created_at FROM wd_baru");
        db.execSQL("DROP TABLE wd_baru");
        db.setVersion(116);
        DatabaseHelper.resetInstance();
        open();
        assertEquals(7000, count("SELECT amount FROM reseller_withdrawals WHERE transaction_uuid IS NULL"));
    }

    @Test
    public void setelanYangTidakBerubahTidakMenimpaWeb() {
        SettingsDao s = new SettingsDao(helper);
        s.applySyncedSetting(SettingsDao.KEY_DEPOT_NAME, "Depot Web", "2026-12-20 08:00:00.000000", false);
        s.set(SettingsDao.KEY_DEPOT_NAME, "Depot Web");
        assertTrue(s.getDirtyShared().isEmpty());
        s.set(SettingsDao.KEY_DEPOT_NAME, "Depot HP");
        assertEquals(1, s.getDirtyShared().size());
    }

    @Test
    public void laporanMenghitungGalonAirSaja() {
        long c = customer("Bu Wati", "0812000005");
        String now = DatabaseHelper.nowIso().substring(0, 19);
        long air = jual(c, 3, 6000, now, "TUNAI", null);
        long botol = jual(c, 2, 45000, now, "TUNAI", null);
        db.execSQL("UPDATE transactions SET delivery_status='DONE'");
        db.execSQL("UPDATE transactions SET botol_qty=2 WHERE _id=" + botol);
        assertNotEquals(air, botol);
        assertEquals("3", trx.getMonthlySales(6).get(0)[1]);
        assertEquals("3", trx.getDailySalesThisMonth().get(0)[1]);
        String day = now.substring(0, 10);
        assertEquals(3, trx.getSummaryByDateRange(day, day)[1], 0.01);
        assertEquals(2, trx.getTransaksiHariIni(null));
    }

    // ------------------------------------------------------------------ cadangan

    private File legacyBackup() throws Exception {
        File f = new File(ctx.getCacheDir(), "itest-backup.db");
        try (FileOutputStream out = new FileOutputStream(f)) { DatabaseBackupHelper.exportTo(ctx, out); }
        try (SQLiteDatabase b = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
            b.execSQL("UPDATE transactions SET sync_uuid=NULL");
            b.execSQL("UPDATE customers SET sync_uuid=NULL");
        }
        return f;
    }

    @Test
    public void cadanganLamaDipulihkanDuaKaliTidakMenggandakan() throws Exception {
        long c = customer("Budi", "0812000006");
        jual(c, 1, 1234567.5, "2025-01-02 08:00:00", "TUNAI", null);
        jual(c, 2, 5000, "2025-01-03 08:00:00", "TUNAI", null);
        jual(c, 2, 5000, "2025-01-03 08:00:00", "TUNAI", null);   // kembar, tapi memang dua penjualan
        File f = legacyBackup();
        db.execSQL("DELETE FROM transactions");
        for (int i = 0; i < 2; i++) {
            try (InputStream in = new FileInputStream(f)) {
                DatabaseBackupHelper.importTransactionsForExistingCustomers(ctx, in);
            }
            assertEquals("putaran " + i, 3, count("SELECT COUNT(*) FROM transactions"));
        }
        try (Cursor q = db.rawQuery("SELECT MAX(total_harga) FROM transactions", null)) {
            q.moveToFirst();
            assertEquals(1234567.5, q.getDouble(0), 0.001);
        }
    }

    @Test
    public void namaSamaNomorLainBukanOrangYangSama() throws Exception {
        long c = customer("Budi", "0812000007");
        jual(c, 1, 5000, "2025-01-02 08:00:00", "TUNAI", null);
        File f = legacyBackup();
        db.execSQL("DELETE FROM transactions");
        db.execSQL("UPDATE customers SET phone='0899999999'");
        try (InputStream in = new FileInputStream(f)) {
            DatabaseBackupHelper.ImportResult r = DatabaseBackupHelper.importTransactionsForExistingCustomers(ctx, in);
            assertEquals(0, r.imported);
            assertEquals(1, r.skippedNoCustomer);
        }
    }

    @Test
    public void pilihPelangganMenghormatiYangSudahDihapus() throws Exception {
        long a = customer("Tetap", "0812000011");
        long b = customer("Dipulihkan", "0812000012");
        long dihapus = jual(a, 1, 5000, "2026-12-20 08:00:00", "TUNAI", null);
        jual(b, 2, 5000, "2026-12-20 09:00:00", "TUNAI", null);
        File f = new File(ctx.getCacheDir(), "itest-pick.db");
        try (FileOutputStream out = new FileOutputStream(f)) { DatabaseBackupHelper.exportTo(ctx, out); }
        trx.delete(dihapus);
        new CustomerDao(helper).delete(b);
        assertEquals(0, count("SELECT COUNT(*) FROM transactions"));

        DatabaseBackupHelper.importSelectedCustomers(ctx, f, new java.util.HashSet<>(Arrays.asList(a, b)));
        assertEquals("penjualan yang dihapus staf tetap terhapus", 0, count("SELECT COUNT(*) FROM transactions WHERE total_harga=5000"));
        assertEquals("pelanggan yang dipulihkan membawa penjualannya", 1, count("SELECT COUNT(*) FROM transactions t "
                + "JOIN customers c ON c._id=t.customer_id WHERE c.name='Dipulihkan' AND t.total_harga=10000"));
        assertEquals(0, count("SELECT COUNT(*) FROM sync_tombstones WHERE entity='customers'"));
        assertEquals(1, count("SELECT COUNT(*) FROM sync_tombstones WHERE entity='transactions'"));
    }

    // ------------------------------------------------------------------ sinkron

    private void startServer(Handler h) throws Exception {
        handler = h;
        server = new ServerSocket(0, 20, InetAddress.getByName("127.0.0.1"));
        final ServerSocket ss = server;
        Thread t = new Thread(() -> {
            while (!ss.isClosed()) {
                try (Socket s = ss.accept()) { serve(s); } catch (Exception ignored) { }
            }
        });
        t.setDaemon(true);
        t.start();
        SyncEngine e = new SyncEngine(ctx);
        e.settings().setBaseUrl("http://127.0.0.1:" + ss.getLocalPort());
        e.settings().setToken("uji");
    }

    private void serve(Socket s) throws Exception {
        InputStream in = s.getInputStream();
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        while (!head.toString("ISO-8859-1").endsWith("\r\n\r\n")) {
            int b = in.read();
            if (b < 0) return;
            head.write(b);
        }
        String h = head.toString("ISO-8859-1");
        int len = 0;
        for (String line : h.split("\r\n")) {
            if (line.toLowerCase(java.util.Locale.ROOT).startsWith("content-length:")) len = Integer.parseInt(line.substring(15).trim());
        }
        byte[] body = new byte[len];
        for (int off = 0; off < len; ) {
            int n = in.read(body, off, len - off);
            if (n < 0) return;
            off += n;
        }
        JSONObject resp = handler.handle(h.split(" ")[1], len > 0 ? new JSONObject(new String(body, StandardCharsets.UTF_8)) : new JSONObject());
        byte[] out = resp.toString().getBytes(StandardCharsets.UTF_8);
        s.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nConnection: close\r\nContent-Length: "
                + out.length + "\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
        s.getOutputStream().write(out);
        s.getOutputStream().flush();
    }

    private static JSONObject row(String uuid, String updatedAt) throws Exception {
        return new JSONObject().put("uuid", uuid).put("edited_at", updatedAt).put("updated_at", updatedAt)
                .put("deleted_at", JSONObject.NULL);
    }

    private static JSONObject cust(String uuid, String name, String at) throws Exception {
        return row(uuid, at).put("name", name).put("phone", "08" + Math.abs(uuid.hashCode()));
    }

    /** Semua baris yang didorong dijawab {@code status}. */
    private static JSONObject ack(JSONObject body, String status) throws Exception {
        JSONObject results = new JSONObject();
        JSONObject ents = body.optJSONObject("entities");
        if (ents != null) for (java.util.Iterator<String> it = ents.keys(); it.hasNext(); ) {
            String e = it.next();
            JSONArray rows = ents.getJSONArray(e), out = new JSONArray();
            for (int i = 0; i < rows.length(); i++) {
                out.put(new JSONObject().put("uuid", rows.getJSONObject(i).getString("uuid")).put("status", status));
            }
            results.put(e, out);
        }
        return new JSONObject().put("results", results).put("server_time", DatabaseHelper.nowIso());
    }

    private static final String END = "2026-12-26 10:00:00.000000|zzz";

    private static JSONObject emptyPull(JSONObject body) throws Exception {
        JSONObject cursors = new JSONObject();
        JSONArray asked = body.getJSONArray("entities");
        for (int i = 0; i < asked.length(); i++) cursors.put(asked.getString(i), END);
        return new JSONObject().put("entities", new JSONObject()).put("cursors", cursors)
                .put("has_more", new JSONObject()).put("server_time", DatabaseHelper.nowIso());
    }

    private SyncEngine.Result sync() {
        SyncEngine.Result r = new SyncEngine(ctx).sync();
        assertTrue("sinkron: " + r.error, r.ok);
        return r;
    }

    @Test
    public void transaksiTidakHilangSaatPelanggannyaDiHalamanBerikut() throws Exception {
        startServer((path, body) -> {
            if (!path.endsWith("/sync/pull")) return ack(body, "created");
            JSONObject r = emptyPull(body);
            String cur = body.getJSONObject("cursors").optString("customers", "");
            boolean page2 = cur.startsWith("2026-12-01");
            if (!cur.equals(END)) {
                r.getJSONObject("entities").put("customers", new JSONArray().put(page2
                        ? cust("c-2", "Dua", "2026-12-02 00:00:00.000000") : cust("c-1", "Satu", "2026-12-01 00:00:00.000000")));
                if (!page2) {
                    r.getJSONObject("cursors").put("customers", "2026-12-01 00:00:00.000000|c-1");
                    r.getJSONObject("has_more").put("customers", true);
                }
            }
            if (!END.equals(body.getJSONObject("cursors").optString("transactions", END))) {
                r.getJSONObject("entities").put("transactions", new JSONArray().put(row("t-1", "2026-12-03 00:00:00.000000")
                        .put("customer_uuid", "c-2").put("type", "JUAL").put("jumlah_galon", 2).put("harga_per_galon", 5000)
                        .put("total_harga", 10000).put("tanggal", "2026-12-03T01:00:00.000000Z")));
            }
            return r;
        });
        sync();
        assertEquals(2, count("SELECT COUNT(*) FROM customers"));
        assertEquals("Dua", text("SELECT c.name FROM transactions t JOIN customers c ON c._id=t.customer_id WHERE t.sync_uuid='t-1'"));
    }

    @Test
    public void versiYangDimenangkanServerIkutTurunKeHp() throws Exception {
        long c = customer("Awal", "0812000008");
        String uuid = text("SELECT sync_uuid FROM customers WHERE _id=" + c);
        final boolean[] kalah = {false};
        startServer((path, body) -> {
            if (!path.endsWith("/sync/pull")) {
                JSONObject r = ack(body, kalah[0] ? "kept_server" : "created");
                JSONArray cs = r.getJSONObject("results").optJSONArray("customers");
                if (kalah[0] && cs != null) cs.getJSONObject(0).put("updated_at", "2026-12-20 10:00:00.000000");
                return r;
            }
            JSONObject r = emptyPull(body);
            if (kalah[0] && body.getJSONObject("cursors").optString("customers", "").compareTo("2026-12-20 10:00:00.000000") <= 0) {
                r.getJSONObject("entities").put("customers", new JSONArray().put(cust(uuid, "Versi Web", "2026-12-20 10:00:00.000000")));
            }
            return r;
        });
        sync();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_NAME, "Versi HP");
        helper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v, "_id=?", new String[]{String.valueOf(c)});
        kalah[0] = true;
        sync();
        assertEquals("Versi Web", text("SELECT name FROM customers WHERE _id=" + c));
    }

    @Test
    public void responsTanpaHasilTidakMenandaiTerkirimDanAngkaUtuh() throws Exception {
        long id = jual(customer("Toko", "0812000009"), 1, 1234567.5, "2026-12-20 12:00:00", "TUNAI", null);
        final List<JSONObject> pushed = Collections.synchronizedList(new ArrayList<>());
        final boolean[] ok = {false};
        startServer((path, body) -> {
            if (path.endsWith("/sync/pull")) return emptyPull(body);
            if (path.endsWith("/sync/push")) pushed.add(body);
            return ok[0] ? ack(body, "created") : new JSONObject();
        });
        sync();
        assertEquals(0, count("SELECT synced FROM transactions WHERE _id=" + id));
        assertEquals("1234567.5", pushed.get(0).getJSONObject("entities").getJSONArray("transactions").getJSONObject(0).getString("total_harga"));
        ok[0] = true;
        sync();
        assertEquals(1, count("SELECT synced FROM transactions WHERE _id=" + id));
    }

    @Test
    public void pelangganDihapusDiWebMenungguTransaksinyaTerkirim() throws Exception {
        long c = customer("Lama", "0812000010");
        String uuid = text("SELECT sync_uuid FROM customers WHERE _id=" + c);
        final int[] tahap = {0};
        startServer((path, body) -> {
            if (!path.endsWith("/sync/pull")) return ack(body, tahap[0] == 1 ? "error" : "created");
            JSONObject r = emptyPull(body);
            if (tahap[0] == 1) {
                r.getJSONObject("entities").put("customers", new JSONArray().put(
                        cust(uuid, "Lama", "2026-12-26 11:00:00.000000").put("deleted_at", "2026-12-26 11:00:00.000000")));
            }
            return r;
        });
        sync();
        jual(c, 1, 6000, "2026-12-26 09:00:00", "TUNAI", null);
        tahap[0] = 1;
        sync();
        assertEquals("penjualan yang belum terkirim tetap ada", 1, count("SELECT COUNT(*) FROM transactions"));
        tahap[0] = 2;
        sync();
        assertEquals("sesudah terkirim baru dihapus", 0, count("SELECT COUNT(*) FROM customers"));
        assertEquals(Arrays.asList(0L), Arrays.asList(count("SELECT COUNT(*) FROM transactions")));
    }
}
