package com.crowja.damiupos.db;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.crowja.damiupos.model.TransactionItem;

/**
 * "Bonus Beli N Gratis 1" — buku besar LOKAL (cermin App\Support\ProductBonus di web, tapi dihitung
 * dari riwayat transaksi PERANGKAT INI saja — sama filosofi dengan sistem poin yang sudah ada,
 * {@see TransactionDao#getTotalJualPointsBasisByCustomer}).
 */
public class ProductBonusDao {

    private final DatabaseHelper dbHelper;

    public ProductBonusDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    public long insert(long customerId, String productName, int qty, long trxId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_PB_CUSTOMER_ID, customerId);
        v.put(DatabaseHelper.COL_PB_PRODUCT_NAME, productName);
        v.put(DatabaseHelper.COL_PB_QTY, qty);
        v.put(DatabaseHelper.COL_PB_TRX_ID, trxId);
        return db.insert(DatabaseHelper.TABLE_PRODUCT_BONUS, null, v);
    }

    /**
     * Unit gratis yang SUDAH diberikan ke pelanggan untuk jenis produk ini, dibaca dari data yang tersinkron:
     * baris "(Bonus)" di transaksinya + gift "Beli N gratis 1" buatan server. Buku besar lokal
     * ({@link #insert}) tak dipakai: ia tak tahu bonus dari HP lain, hilang saat pasang ulang, dan tetap
     * terhitung walau transaksinya sudah dihapus atau dipindah ke pelanggan lain.
     */
    public int alreadyGranted(long customerId, String productName) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        int total = 0;
        try (Cursor c = db.rawQuery(
                "SELECT " + DatabaseHelper.COL_ITEMS_JSON + " FROM " + DatabaseHelper.TABLE_TRANSACTIONS
                        + " WHERE " + DatabaseHelper.COL_CUSTOMER_ID + "=? AND " + DatabaseHelper.COL_TYPE + "='JUAL'",
                new String[]{String.valueOf(customerId)})) {
            while (c.moveToNext()) total += grantedIn(TransactionItem.listFromJson(c.getString(0)), productName);
        }
        try (Cursor c = db.rawQuery(
                "SELECT COALESCE(SUM(" + DatabaseHelper.COL_GIFT_QTY + "),0) FROM " + DatabaseHelper.TABLE_CUSTOMER_GIFTS
                        + " WHERE " + DatabaseHelper.COL_GIFT_CUSTOMER_ID + "=? AND "
                        + DatabaseHelper.COL_GIFT_ITEM_TYPE + "='product' AND "
                        + DatabaseHelper.COL_GIFT_ITEM_NAME + "=? AND "
                        + DatabaseHelper.COL_GIFT_REASON + " LIKE 'Beli % gratis 1'",
                new String[]{String.valueOf(customerId), productName})) {
            if (c.moveToFirst()) total += c.getInt(0);
        }
        return total;
    }

    /** Σ qty baris bonus produk {@code productName} pada satu transaksi. */
    static int grantedIn(java.util.List<TransactionItem> items, String productName) {
        int n = 0;
        for (TransactionItem it : items) {
            if (it.isFreeSuffix() && it.baseName().equals(productName)) n += it.jumlah;
        }
        return n;
    }

    /** Total galon TERBAYAR (price &gt; 0) seumur pelanggan (transaksi PERANGKAT INI saja) untuk
     *  sebuah nama produk — cermin App\Support\ProductBonus::lifetimePaidQty di web. */
    public int lifetimePaidQty(long customerId, String productName) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT " + DatabaseHelper.COL_ITEMS_JSON + " FROM " + DatabaseHelper.TABLE_TRANSACTIONS
                        + " WHERE " + DatabaseHelper.COL_CUSTOMER_ID + "=? AND " + DatabaseHelper.COL_TYPE + "=?",
                new String[]{String.valueOf(customerId), "JUAL"});
        int total = 0;
        while (c.moveToNext()) {
            String json = c.getString(0);
            if (json == null || json.isEmpty()) continue;
            for (TransactionItem it : TransactionItem.listFromJson(json)) {
                if (it.hargaPerGalon > 0 && productName.equals(it.productName)) {
                    total += it.jumlah;
                }
            }
        }
        c.close();
        return total;
    }
}
