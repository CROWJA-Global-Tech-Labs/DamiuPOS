package com.crowja.damiupos.db;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.crowja.damiupos.util.Ts;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * CASHBACK pelanggan (sisi perangkat). Cashback yang diberikan depot disimpan sebagai SALDO dan
 * otomatis ditawarkan sebagai potongan pada pembelian berikutnya.
 *
 * <p>Bentuknya BUKU BESAR, bukan kolom saldo: baris {@code credit} (pemberian — biasanya ditulis
 * operator di web) dan baris {@code usage} (pemakaian — ditulis siapa pun yang memotong, web
 * MAUPUN HP ini). Saldo = Σcredit − Σusage, dipagari 0. Kalau saldo disimpan sebagai satu angka,
 * dua perangkat yang memotong bersamaan akan saling menimpa lewat LWW dan uang pelanggan hilang;
 * dengan buku besar, dua baris pemakaian itu justru menjumlah dengan benar setelah sync.
 * Cermin persis {@code App\Support\CashbackBalance} di server.
 *
 * <p>Baris yang ditulis di sini ditandai kotor ({@code synced=0}) → ikut push berikutnya.
 */
public class CustomerCashbackDao {

    private final DatabaseHelper dbHelper;

    public CustomerCashbackDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /** Satu baris buku besar — dipakai kartu & riwayat di Detail Pelanggan. */
    public static class Entry {
        public long id;
        public String kind;
        public double amount;
        public String reason;
        public String createdAt;
        public String byName;

        public boolean isCredit() {
            return !"usage".equals(kind);
        }
    }

    /**
     * Saldo cashback seorang ORANG (≥ 0) — Σcredit − Σusage SELURUH salinan dedup-nya, dipagari 0
     * SEKALI di akhir (cermin web: {@code CashbackBalance::for(..., mergedUuidsFor(...))}).
     * {@code customerId} = _id lokal salah satu salinan baris customers.
     */
    public double balanceFor(long customerId) {
        if (customerId <= 0) return 0;
        double saldo = 0;
        for (Entry e : historyFor(customerId)) {
            saldo += e.isCredit() ? e.amount : -e.amount;
        }
        return saldo > 0 ? Math.round(saldo * 100d) / 100d : 0;
    }

    /** Seluruh riwayat (terbaru dulu), lintas salinan dedup — se-altitude dengan {@link #balanceFor}. */
    public List<Entry> historyFor(long customerId) {
        List<Entry> out = new ArrayList<>();
        if (customerId <= 0) return out;
        List<Long> ids = new CustomerDao(dbHelper).mergedGroupIds(customerId);
        String[] args = new String[ids.size()];
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            args[i] = String.valueOf(ids.get(i));
            in.append(i == 0 ? "?" : ",?");
        }
        Cursor c = dbHelper.getReadableDatabase().rawQuery(
                "SELECT " + DatabaseHelper.COL_ID + ", " + DatabaseHelper.COL_CASHBACK_KIND + ", " +
                        DatabaseHelper.COL_CASHBACK_AMOUNT + ", " + DatabaseHelper.COL_CASHBACK_REASON + ", " +
                        DatabaseHelper.COL_CREATED_AT + ", " + DatabaseHelper.COL_CASHBACK_BY +
                        " FROM " + DatabaseHelper.TABLE_CUSTOMER_REFUNDS +
                        " WHERE " + DatabaseHelper.COL_CASHBACK_CUSTOMER_ID + " IN (" + in + ")" +
                        " ORDER BY " + DatabaseHelper.COL_ID + " DESC",
                args);
        try {
            while (c.moveToNext()) {
                Entry e = new Entry();
                e.id = c.getLong(0);
                e.kind = c.getString(1);
                e.amount = c.getDouble(2);
                e.reason = c.getString(3);
                e.createdAt = c.getString(4);
                e.byName = c.getString(5);
                out.add(e);
            }
        } finally {
            c.close();
        }
        // Diurut lewat Ts: baris tarikan server ("…T…Z") dan baris lokal beda format.
        Collections.sort(out, (x, y) -> Long.compare(Ts.millis(y.createdAt), Ts.millis(x.createdAt)));
        return out;
    }

    /** Beri cashback (baris 'credit'). */
    public void give(long customerId, double amount, String reason, String byName) {
        if (customerId <= 0 || amount <= 0) return;
        String now = DatabaseHelper.editStamp();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_CASHBACK_CUSTOMER_ID, customerId);
        v.put(DatabaseHelper.COL_CASHBACK_KIND, "credit");
        v.put(DatabaseHelper.COL_CASHBACK_AMOUNT, Math.round(amount * 100d) / 100d);
        if (reason != null && !reason.isEmpty()) v.put(DatabaseHelper.COL_CASHBACK_REASON, reason);
        if (byName != null && !byName.isEmpty()) v.put(DatabaseHelper.COL_CASHBACK_BY, byName);
        v.put(DatabaseHelper.COL_CREATED_AT, now);
        v.put(DatabaseHelper.COL_SYNC_UUID, UUID.randomUUID().toString());
        v.put(DatabaseHelper.COL_EDITED_AT, now);
        v.put(DatabaseHelper.COL_SYNCED, 0);
        dbHelper.getWritableDatabase().insert(DatabaseHelper.TABLE_CUSTOMER_REFUNDS, null, v);
    }

    /** Ubah nominal & alasan sebuah PEMBERIAN. Baris pemakaian tak bisa diubah. */
    public boolean updateCredit(long id, double amount, String reason) {
        if (id <= 0 || amount <= 0) return false;
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_CASHBACK_AMOUNT, Math.round(amount * 100d) / 100d);
        // "" (bukan null): kolom null tak ikut ter-push, alasan yang dikosongkan tak akan sampai server.
        v.put(DatabaseHelper.COL_CASHBACK_REASON, reason == null ? "" : reason);
        return dbHelper.syncUpdate(dbHelper.getWritableDatabase(), DatabaseHelper.TABLE_CUSTOMER_REFUNDS, v,
                creditWhere(), new String[]{String.valueOf(id)}) > 0;
    }

    /** Batalkan sebuah PEMBERIAN (tombstone → ikut terhapus di web & perangkat lain). */
    public boolean cancelCredit(long id) {
        if (id <= 0) return false;
        return dbHelper.syncDelete(dbHelper.getWritableDatabase(), DatabaseHelper.TABLE_CUSTOMER_REFUNDS,
                "customer_refunds", creditWhere(), new String[]{String.valueOf(id)}) > 0;
    }

    private static String creditWhere() {
        return DatabaseHelper.COL_ID + "=? AND IFNULL(" + DatabaseHelper.COL_CASHBACK_KIND + ",'')<>'usage'";
    }

    /**
     * Catat PEMAKAIAN saldo pada sebuah transaksi. Nominal dibatasi saldo yang benar-benar ada
     * (dihitung ulang di sini — jangan percaya angka dari form), lalu baris buku besar ditulis dan
     * ditandai kotor. Mengembalikan nominal yang BENAR-BENAR terpotong (0 = tak ada).
     */
    public double spend(long customerId, double amount, String trxUuid, String byName) {
        if (customerId <= 0 || amount <= 0) return 0;
        // Baca saldo + tulis dalam satu transaksi, supaya saldo yang sama tak terpakai dua kali.
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            double use = spendInTransaction(db, customerId, amount, trxUuid, byName);
            if (use > 0) db.setTransactionSuccessful();
            return use;
        } finally {
            db.endTransaction();
        }
    }

    private double spendInTransaction(SQLiteDatabase db, long customerId, double amount, String trxUuid, String byName) {
        double use = Math.round(Math.min(amount, balanceFor(customerId)) * 100d) / 100d;
        if (use <= 0) return 0;

        String now = DatabaseHelper.editStamp();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_CASHBACK_CUSTOMER_ID, customerId);
        v.put(DatabaseHelper.COL_CASHBACK_KIND, "usage");
        v.put(DatabaseHelper.COL_CASHBACK_AMOUNT, use);
        v.put(DatabaseHelper.COL_CASHBACK_TRX_UUID, trxUuid);
        if (byName != null && !byName.isEmpty()) v.put(DatabaseHelper.COL_CASHBACK_BY, byName);
        v.put(DatabaseHelper.COL_CREATED_AT, now);
        v.put(DatabaseHelper.COL_SYNC_UUID, UUID.randomUUID().toString());
        v.put(DatabaseHelper.COL_EDITED_AT, now);
        v.put(DatabaseHelper.COL_SYNCED, 0);
        return db.insert(DatabaseHelper.TABLE_CUSTOMER_REFUNDS, null, v) > 0 ? use : 0;
    }

    /**
     * Saldo cashback yang DIPAKAI oleh satu transaksi (Σ baris 'usage' bertaut uuid transaksi itu).
     * Dipakai struk (foto & teks WA) untuk mencetak "Dari saldo cashback" + "Sisa dibayar". Dibaca
     * dari buku besar, bukan dari penanda "[CASHBACK Rp X]" pada catatan — penanda bisa hilang bila
     * catatan diedit, sedangkan baris buku besar adalah uangnya sendiri.
     */
    public double usedForTransaction(String trxUuid) {
        if (trxUuid == null || trxUuid.isEmpty()) return 0;
        Cursor c = dbHelper.getReadableDatabase().rawQuery(
                "SELECT SUM(" + DatabaseHelper.COL_CASHBACK_AMOUNT + ") FROM " + DatabaseHelper.TABLE_CUSTOMER_REFUNDS +
                        " WHERE " + DatabaseHelper.COL_CASHBACK_TRX_UUID + "=? AND " +
                        DatabaseHelper.COL_CASHBACK_KIND + "='usage'",
                new String[]{trxUuid});
        double sum = 0;
        try {
            if (c.moveToFirst()) sum = c.getDouble(0);
        } finally {
            c.close();
        }
        return sum > 0 ? Math.round(sum * 100d) / 100d : 0;
    }

    /**
     * Total penjualan dikoreksi turun di bawah cashback yang membayarnya → kelebihannya kembali ke saldo
     * pelanggan (baris pemakaian terbaru dikecilkan dulu, yang jadi 0 di-tombstone). Cermin
     * {@code CashbackBalance::capUsageForTransaction} di web.
     */
    public void capUsageForTransaction(String trxUuid, double cap) {
        double excess = Math.round((usedForTransaction(trxUuid) - Math.max(0, cap)) * 100d) / 100d;
        if (excess <= 0) return;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        List<double[]> rows = new ArrayList<>();   // {id, amount}
        try (Cursor c = db.query(DatabaseHelper.TABLE_CUSTOMER_REFUNDS,
                new String[]{DatabaseHelper.COL_ID, DatabaseHelper.COL_CASHBACK_AMOUNT},
                DatabaseHelper.COL_CASHBACK_TRX_UUID + "=? AND " + DatabaseHelper.COL_CASHBACK_KIND + "='usage'",
                new String[]{trxUuid}, null, null, DatabaseHelper.COL_ID + " DESC")) {
            while (c.moveToNext()) rows.add(new double[]{c.getLong(0), c.getDouble(1)});
        }
        for (double[] r : rows) {
            if (excess <= 0) return;
            double cut = Math.min(r[1], excess);
            double left = Math.round((r[1] - cut) * 100d) / 100d;
            excess = Math.round((excess - cut) * 100d) / 100d;
            String[] id = {String.valueOf((long) r[0])};
            if (left <= 0) {
                dbHelper.syncDelete(db, DatabaseHelper.TABLE_CUSTOMER_REFUNDS, "customer_refunds",
                        DatabaseHelper.COL_ID + "=?", id);
            } else {
                ContentValues v = new ContentValues();
                v.put(DatabaseHelper.COL_CASHBACK_AMOUNT, left);
                dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMER_REFUNDS, v, DatabaseHelper.COL_ID + "=?", id);
            }
        }
    }

    /**
     * Penjualan DIHAPUS → saldo cashback yang membayarnya kembali ke pelanggan. Tombstone, bukan hard delete
     * seperti {@link #revokeForTransaction}: barisnya bisa sudah ter-push. Cermin
     * {@code CashbackBalance::dropUsageForTransaction} di web.
     */
    public void voidUsageForTransaction(String trxUuid) {
        if (trxUuid == null || trxUuid.isEmpty()) return;
        dbHelper.syncDelete(dbHelper.getWritableDatabase(), DatabaseHelper.TABLE_CUSTOMER_REFUNDS,
                "customer_refunds",
                DatabaseHelper.COL_CASHBACK_TRX_UUID + "=? AND " + DatabaseHelper.COL_CASHBACK_KIND + "='usage'",
                new String[]{trxUuid});
    }

    /**
     * Batalkan pemakaian yang terlanjur tercatat untuk sebuah transaksi — dipakai saat pembuatan
     * transaksi GAGAL setelah saldo terpotong, supaya uang pelanggan tak hangus. Baris di-hard
     * delete: ia belum pernah ter-push (masih dirty) pada alur kegagalan itu.
     */
    public void revokeForTransaction(String trxUuid) {
        if (trxUuid == null || trxUuid.isEmpty()) return;
        dbHelper.getWritableDatabase().delete(DatabaseHelper.TABLE_CUSTOMER_REFUNDS,
                DatabaseHelper.COL_CASHBACK_TRX_UUID + "=? AND " + DatabaseHelper.COL_CASHBACK_KIND + "='usage'",
                new String[]{trxUuid});
    }
}
