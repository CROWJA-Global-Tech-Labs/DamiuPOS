package com.crowja.damiupos.db;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.crowja.damiupos.model.Customer;
import com.crowja.damiupos.util.Ts;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CustomerDao {

    /**
     * "Sudah Order Ulang" (serah-terima marketing): sembunyikan pelanggan yang ditandai oleh
     * PERANGKAT INI sendiri — {@code handed_over_by_device} == {@code sync_device_uuid} milik
     * perangkat (dibaca murni-SQL dari tabel settings, tanpa wiring context). Di perangkat lain
     * uuid-nya beda sehingga pelanggan tetap tampil; baris & transaksinya TIDAK dihapus (riwayat,
     * laporan, dan guard duplikat-HP tetap utuh) — hanya hilang dari daftar perangkat penanda.
     * Kolom tanpa alias supaya klausa ini bisa dipakai di query ber-join maupun polos.
     */
    private static final String NOT_HANDED_OVER_HERE =
            "(" + DatabaseHelper.COL_HANDED_OVER_BY + " IS NULL OR "
                    + DatabaseHelper.COL_HANDED_OVER_BY + " <> COALESCE((SELECT "
                    + DatabaseHelper.COL_SETTING_VALUE + " FROM " + DatabaseHelper.TABLE_SETTINGS
                    + " WHERE " + DatabaseHelper.COL_SETTING_KEY + "='sync_device_uuid'), ''))";

    private final DatabaseHelper dbHelper;

    public CustomerDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /**
     * Tandai "Sudah Order Ulang" — serah-terima pelanggan dari marketing ke perangkat lain.
     * Mengisi handed_over_at + handed_over_by_device (uuid perangkat ini) lewat syncUpdate
     * (bump edited_at + dirty) sehingga ikut push berikutnya; server lalu memindahkan
     * kepemilikan baris ke 'web' → pelanggan tersinkron ke SEMUA perangkat cabang, sementara
     * daftar di perangkat ini menyembunyikannya ({@link #NOT_HANDED_OVER_HERE}). Offline-first:
     * aman ditandai tanpa jaringan, serah-terima terjadi saat sync berikutnya.
     */
    public void markHandedOver(long customerId, String deviceUuid) {
        markHandedOver(customerId, deviceUuid,
                new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new java.util.Date()));
    }

    /** Tandai "Sudah Order Ulang" dengan waktu order terakhir yang dipilih user (default hari ini).
     *  {@code handedOverAt} = "yyyy-MM-dd HH:mm:ss" waktu lokal. */
    public void markHandedOver(long customerId, String deviceUuid, String handedOverAt) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_HANDED_OVER_AT, handedOverAt);
        v.put(DatabaseHelper.COL_HANDED_OVER_BY, deviceUuid);
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /**
     * "Tandai Bermasalah": detail pelanggan keliru dilaporkan agar owner/admin memperbaiki.
     * Menyetel kolom issue_* + membuka kembali masalah (issue_resolved_at = null). Offline-first:
     * bump edited_at + synced=0 lewat {@link DatabaseHelper#syncUpdate} → terdorong ke server saat
     * sync berikutnya, tersinkron ke web & semua perangkat.
     *
     * @param flags    kategori dipisah koma (phone,coordinate,photo,address,other)
     * @param note     catatan bebas (boleh null/kosong)
     * @param reporter nama pelapor (staf clock-in / perangkat)
     */
    public void markProblematic(long customerId, String flags, String note, String reporter) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new java.util.Date());
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_ISSUE_FLAGS, flags);
        v.put(DatabaseHelper.COL_ISSUE_NOTE, note != null ? note.trim() : "");   // "" bukan null: null tak ter-push
        v.put(DatabaseHelper.COL_ISSUE_REPORTED_AT, now);
        v.put(DatabaseHelper.COL_ISSUE_REPORTED_BY, reporter);
        v.putNull(DatabaseHelper.COL_ISSUE_RESOLVED_AT);   // laporan baru membuka kembali masalah
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /** Tandai masalah pelanggan SUDAH DIPERBAIKI: setel issue_resolved_at (tidak meng-null-kan
     *  laporan — push HP menghapus kolom null → pemberesan takkan tersinkron). Tersinkron. */
    public void markProblemResolved(long customerId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new java.util.Date());
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_ISSUE_RESOLVED_AT, now);
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /** Tandai pelanggan PRIORITAS (utamakan → naik ke atas antrian delivery & follow up). Membuka
     *  kembali bila sebelumnya dibatalkan. Tersinkron dua-arah (syncUpdate bump edited_at). */
    public void markPriority(long customerId, String reason, String by) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new java.util.Date());
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_PRIORITY_AT, now);
        v.put(DatabaseHelper.COL_PRIORITY_REASON, reason != null ? reason.trim() : "");
        v.put(DatabaseHelper.COL_PRIORITY_BY, by);
        v.putNull(DatabaseHelper.COL_PRIORITY_CLEARED_AT);   // penandaan baru mengaktifkan kembali
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /** ✨ Simpan butir Prioritas Dinamis balasan server (setelah hapus butir). Kolom pull-only milik server →
     *  update biasa tanpa menandai baris belum-tersinkron (tak ada yang perlu di-push). */
    public void setDynamicPriorities(long customerId, String json) {
        ContentValues v = new ContentValues();
        if (json == null || json.trim().isEmpty() || "[]".equals(json.trim())) {
            v.putNull(DatabaseHelper.COL_DYNAMIC_PRIORITIES);
        } else {
            v.put(DatabaseHelper.COL_DYNAMIC_PRIORITIES, json);
        }
        dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /** Batalkan status prioritas: setel priority_cleared_at (tidak meng-null-kan penandaan — push HP
     *  menghapus kolom null → pembatalan takkan tersinkron). Tersinkron. */
    public void clearPriority(long customerId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new java.util.Date());
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_PRIORITY_CLEARED_AT, now);
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    // ---------------------------------------------------------------- Kunjungi Urgent

    /**
     * SQL "masih menunggu kunjungan urgent". Dipakai daftar DAN badge supaya keduanya tak bisa
     * berbeda. Cermin Customer::scopeNeedsUrgentVisit di web.
     */
    // Kedua sisi dinormalkan ke waktu lokal dulu ({@link Ts#localExpr}): visit_urgent_at biasanya
    // datang dari server dalam bentuk ISO-UTC ("...T07:40:12.766088Z") sedangkan visit_urgent_done_at
    // ditulis HP dalam waktu lokal ("... 14:40:12"). Dibandingkan mentah, penyelesaian dari HP selalu
    // terbaca lebih TUA daripada penandaan server di tanggal yang sama (spasi < 'T'), sehingga
    // kunjungan yang sudah beres muncul lagi di daftar.
    private static final String WHERE_VISIT_URGENT =
            DatabaseHelper.COL_VISIT_URGENT_AT + " IS NOT NULL AND ("
                    + DatabaseHelper.COL_VISIT_URGENT_DONE_AT + " IS NULL OR "
                    + Ts.localExpr(DatabaseHelper.COL_VISIT_URGENT_DONE_AT) + " < "
                    + Ts.localExpr(DatabaseHelper.COL_VISIT_URGENT_AT) + ")";

    /** Tandai "Kunjungi Urgent" dari HP (admin lewat Follow Up). Tersinkron dua-arah. */
    public void markVisitUrgent(long customerId, String by) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new java.util.Date());
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_VISIT_URGENT_AT, now);
        v.put(DatabaseHelper.COL_VISIT_URGENT_BY, by);
        // Penandaan BARU otomatis mengungguli penyelesaian lama (done_at jadi lebih tua), jadi
        // kolom done sengaja TIDAK disentuh — meng-null-kannya justru takkan tersinkron.
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /** Tandai kunjungan urgent SUDAH dilakukan: setel done_at (bukan meng-null-kan penandaan —
     *  push HP menghapus kolom null → penyelesaian takkan tersinkron). Tersinkron. */
    public void markVisitUrgentDone(long customerId, String reason) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new java.util.Date());
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_VISIT_URGENT_DONE_AT, now);
        // Alasan ikut tersinkron: jurnal "Riwayat Perubahan" web-only, jadi server yang mengubah
        // kolom ini jadi entri riwayat + notifikasi lonceng. Tanpa ini alasan lapangan hilang.
        v.put(DatabaseHelper.COL_VISIT_URGENT_DONE_REASON,
                reason != null && !reason.trim().isEmpty() ? reason.trim() : null);
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /**
     * Berapa pelanggan yang masih menunggu kunjungan urgent — angka badge.
     *
     * Dihitung per ORANG (grup dedup nomor HP), bukan per baris: pelanggan yang sama bisa punya
     * beberapa salinan lintas perangkat, dan menghitung baris akan melipatgandakan badge-nya.
     * Yang tanpa nomor dihitung per baris (tak ada kunci untuk menyatukan).
     */
    public int countVisitUrgent() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT COUNT(*) FROM (SELECT 1 FROM " + DatabaseHelper.TABLE_CUSTOMERS
                + " WHERE " + WHERE_VISIT_URGENT
                + " GROUP BY CASE WHEN " + DatabaseHelper.COL_PHONE + " IS NULL OR "
                + DatabaseHelper.COL_PHONE + "='' THEN " + DatabaseHelper.COL_ID
                + " ELSE " + DatabaseHelper.COL_PHONE + " END)";
        try (android.database.Cursor c = db.rawQuery(sql, null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    /**
     * Jumlah galon PINJAMAN TERAKHIR (JUAL ber-galon pinjam paling baru, transaksi di HP ini) di antara
     * baris-baris pelanggan {@code ids} (salinan satu orang). 0 = tak ada catatan di HP ini.
     */
    public int lastBorrowQty(java.util.Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) return 0;
        StringBuilder in = new StringBuilder();
        for (Long id : ids) {
            if (id == null) continue;
            if (in.length() > 0) in.append(',');
            in.append(id.longValue());
        }
        if (in.length() == 0) return 0;
        String ld = "(CASE WHEN tanggal LIKE '%Z' THEN datetime(tanggal,'localtime') ELSE tanggal END)";
        String sql = "SELECT jumlah_galon FROM " + DatabaseHelper.TABLE_TRANSACTIONS
                + " WHERE customer_id IN (" + in + ") AND type='JUAL' AND jumlah_galon > 0"
                + " AND COALESCE(galon_ownership,'PINJAM')='PINJAM'"
                + " AND COALESCE(delivery_status,'')<>'TERTUNDA'"
                + " ORDER BY " + ld + " DESC LIMIT 1";
        try (android.database.Cursor c = dbHelper.getReadableDatabase().rawQuery(sql, null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    /** id baris pelanggan yang masih menunggu kunjungan urgent (definisi sama dengan daftar & badge). */
    public java.util.Set<Long> getVisitUrgentIds() {
        java.util.Set<Long> out = new java.util.HashSet<>();
        String sql = "SELECT " + DatabaseHelper.COL_ID + " FROM " + DatabaseHelper.TABLE_CUSTOMERS
                + " WHERE " + WHERE_VISIT_URGENT;
        try (android.database.Cursor c = dbHelper.getReadableDatabase().rawQuery(sql, null)) {
            while (c.moveToNext()) out.add(c.getLong(0));
        } catch (Exception ignored) {
        }
        return out;
    }

    /** Satu transaksi "berjalan hari ini" untuk tombol kedip Mode Keliling. */
    public static final class TodayTrx {
        public long id;
        public long customerId;
        public String type;          // JUAL | KEMBALI
        public int galon;
        public String status;        // delivery_status (boleh null = tanpa antar)
        public String time;          // HH:mm lokal
    }

    /**
     * Transaksi pelanggan yang BERJALAN HARI INI di perangkat ini: tanggalnya hari ini (kalender lokal)
     * ATAU pengantarannya masih PENDING. Tanggal ISO-UTC ("…Z", hasil sinkron) dinormalkan ke lokal dulu.
     * Kunci = id baris pelanggan.
     */
    public Map<Long, java.util.List<TodayTrx>> getTodayTrx() {
        Map<Long, java.util.List<TodayTrx>> out = new java.util.HashMap<>();
        String ld = "(CASE WHEN t.tanggal LIKE '%Z' THEN datetime(t.tanggal,'localtime') ELSE t.tanggal END)";
        String sql = "SELECT t." + DatabaseHelper.COL_TRX_ID + ", t.customer_id, t.type, t.jumlah_galon, t.delivery_status, "
                + "strftime('%H:%M'," + ld + ") FROM " + DatabaseHelper.TABLE_TRANSACTIONS + " t"
                + " WHERE t.customer_id IS NOT NULL AND t.type IN ('JUAL','KEMBALI')"
                + " AND (date(" + ld + ") = date('now','localtime') OR COALESCE(t.delivery_status,'')='PENDING')"
                + " ORDER BY " + ld;
        try (android.database.Cursor c = dbHelper.getReadableDatabase().rawQuery(sql, null)) {
            while (c.moveToNext()) {
                TodayTrx t = new TodayTrx();
                t.id = c.getLong(0);
                t.customerId = c.getLong(1);
                t.type = c.getString(2);
                t.galon = c.getInt(3);
                t.status = c.isNull(4) ? null : c.getString(4);
                t.time = c.isNull(5) ? "" : c.getString(5);
                java.util.List<TodayTrx> l = out.get(t.customerId);
                if (l == null) {
                    l = new java.util.ArrayList<>();
                    out.put(t.customerId, l);
                }
                l.add(t);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    /** Semua pelanggan yang masih menunggu kunjungan urgent, yang terbaru ditandai lebih dulu. */
    public java.util.List<Customer> getVisitUrgent() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        java.util.List<Customer> out = new java.util.ArrayList<>();
        // Satu tabel saja, jadi nama kolom tak perlu di-alias — WHERE_VISIT_URGENT dipakai apa
        // adanya supaya daftar dan badge benar-benar memakai definisi yang sama.
        String sql = "SELECT * FROM " + DatabaseHelper.TABLE_CUSTOMERS
                + " WHERE " + WHERE_VISIT_URGENT
                + " ORDER BY " + DatabaseHelper.COL_VISIT_URGENT_AT + " DESC";
        try (android.database.Cursor cur = db.rawQuery(sql, null)) {
            while (cur.moveToNext()) out.add(cursorToCustomer(cur));
        } catch (Exception ignored) {}
        return out;
    }

    /**
     * Nilai kolom teks tersinkron yang boleh DIKOSONGKAN. Push melewati kolom NULL (server lalu
     * mempertahankan nilai lamanya dan pull berikutnya mengembalikannya), jadi "dikosongkan" harus
     * ditulis sebagai string kosong: server menyimpannya sebagai NULL, pembaca lokal menganggapnya kosong.
     */
    static String clearable(String s) {
        return s == null ? "" : s;
    }

    /**
     * Catatan Order yang dikosongkan ditulis "" HANYA bila memang ada catatan lokal yang dihapus. Lokal yang
     * masih NULL bisa berarti catatan web belum tertarik — menulis "" di situ akan menghapusnya di server.
     */
    private void putOrderNote(ContentValues v, long customerId, String note) {
        String n = note != null ? note.trim() : "";
        if (n.isEmpty()) {
            try (Cursor c = dbHelper.getReadableDatabase().query(DatabaseHelper.TABLE_CUSTOMERS,
                    new String[]{DatabaseHelper.COL_ORDER_NOTE}, DatabaseHelper.COL_ID + "=?",
                    new String[]{String.valueOf(customerId)}, null, null, null)) {
                if (!c.moveToFirst() || c.isNull(0)) return;
            }
        }
        v.put(DatabaseHelper.COL_ORDER_NOTE, n);
    }

    /** Ubah Catatan Order (instruksi pengiriman tetap) dari popup Detail Pelanggan. Tersinkron
     *  dua-arah — cermin CustomerFormActivity.save() (kosong → "", lihat {@link #clearable}). */
    public void updateOrderNote(long customerId, String note) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        putOrderNote(v, customerId, note);
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /** Koreksi manual "Galon Dipinjam" (offset di atas hitungan transaksi) — tersinkron seperti dari web. */
    public void updateGalonPinjamAdjust(long customerId, int adjust) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_GALON_PINJAM_ADJUST, adjust);
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /**
     * Pelanggan ini ditandai BERHENTI LANGGANAN (server menulis alasan "Berhenti langganan — ..." di
     * followup_exclude_reason lewat WaOptOut, tersinkron ke HP) dan masih tercatat memegang galon?
     * Mengembalikan galon yang tercatat (saldo gabungan orangnya), 0 bila tak berlaku.
     */
    public int stoppedGalonHeld(long customerId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String reason = null;
        try (Cursor c = db.rawQuery("SELECT " + DatabaseHelper.COL_FOLLOWUP_EXCLUDE_REASON
                + " FROM " + DatabaseHelper.TABLE_CUSTOMERS + " WHERE " + DatabaseHelper.COL_ID + "=? AND "
                + DatabaseHelper.COL_FOLLOWUP_EXCLUDED_AT + " IS NOT NULL",
                new String[]{String.valueOf(customerId)})) {
            if (c.moveToFirst()) reason = c.getString(0);
        }
        if (reason == null || !reason.startsWith("Berhenti langganan")) return 0;
        Customer merged = getByIdMerged(customerId);
        return merged == null ? 0 : Math.max(0, merged.getSaldoGalon());
    }

    /**
     * Setel galon dipinjam orang ini ke 0 (offset di salinan ini = offset lama − saldo gabungan),
     * tersinkron seperti koreksi web. Penanda berhenti langganan sudah ada (syarat stoppedGalonHeld).
     * @return galon yang dikoreksi
     */
    public int zeroGalonForStopped(long customerId) {
        int held = stoppedGalonHeld(customerId);
        Customer own = getById(customerId);
        if (held > 0 && own != null) {
            updateGalonPinjamAdjust(customerId, own.getGalonPinjamAdjust() - held);
        }
        return held;
    }

    public long insert(Customer customer) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_NAME, customer.getName());
        values.put(DatabaseHelper.COL_PHONE, customer.getPhone());
        values.put(DatabaseHelper.COL_ADDRESS, customer.getAddress());
        values.put(DatabaseHelper.COL_ORDER_NOTE, customer.getOrderNote());
        values.put(DatabaseHelper.COL_PHOTO_PATH, customer.getPhotoPath());
        values.put(DatabaseHelper.COL_LATITUDE, customer.getLatitude());
        values.put(DatabaseHelper.COL_LONGITUDE, customer.getLongitude());
        values.put(DatabaseHelper.COL_IS_RESELLER, customer.isReseller() ? 1 : 0);
        values.put(DatabaseHelper.COL_WAJIB_ONGKIR, customer.isWajibOngkir() ? 1 : 0);
        values.put(DatabaseHelper.COL_KOMISI_ADD_TO_PRICE, customer.isKomisiAddToPrice() ? 1 : 0);
        values.put(DatabaseHelper.COL_LINKED_RESELLER_UUID, customer.getLinkedResellerUuid());
        if (customer.getDeliveredByAgent() != null) {
            values.put(DatabaseHelper.COL_DELIVERED_BY_AGENT, customer.getDeliveredByAgent() ? 1 : 0);
        }
        values.put(DatabaseHelper.COL_CUST_ASSIGN_DEVICE, customer.getAssignedDeviceUuid());
        values.put(DatabaseHelper.COL_GALON_PINJAM_ADJUST, customer.getGalonPinjamAdjust());
        putProductPrices(values, customer);
        putLocations(values, customer);
        putPhones(values, customer);
        if (customer.getResellerSince() != null) {
            values.put(DatabaseHelper.COL_RESELLER_SINCE, customer.getResellerSince());
        }
        // "Didaftarkan oleh": atribusi pencatat = operator yang sedang clock-in di perangkat ini
        // (didenormalisasi namanya, cermin transactions.created_by_name). Disinkron agar dashboard
        // menampilkan pencatatnya walau pelanggan belum bertransaksi. HANYA saat insert (buat).
        String operator = new SettingsDao(dbHelper).getCurrentUserName();
        if (operator != null && !operator.isEmpty()) {
            values.put(DatabaseHelper.COL_CUST_CREATED_BY, operator);
        }
        // Tanggal daftar custom (default DB = now kalau tidak di-set).
        if (customer.getCreatedAt() != null && !customer.getCreatedAt().isEmpty()) {
            values.put(DatabaseHelper.COL_CREATED_AT, customer.getCreatedAt());
        }
        return dbHelper.syncInsert(db, DatabaseHelper.TABLE_CUSTOMERS, values);
    }

    public int update(Customer customer) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_NAME, customer.getName());
        values.put(DatabaseHelper.COL_PHONE, customer.getPhone());
        values.put(DatabaseHelper.COL_ADDRESS, customer.getAddress());
        putOrderNote(values, customer.getId(), customer.getOrderNote());
        values.put(DatabaseHelper.COL_PHOTO_PATH, customer.getPhotoPath());
        values.put(DatabaseHelper.COL_LATITUDE, customer.getLatitude());
        values.put(DatabaseHelper.COL_LONGITUDE, customer.getLongitude());
        values.put(DatabaseHelper.COL_IS_RESELLER, customer.isReseller() ? 1 : 0);
        values.put(DatabaseHelper.COL_WAJIB_ONGKIR, customer.isWajibOngkir() ? 1 : 0);
        values.put(DatabaseHelper.COL_KOMISI_ADD_TO_PRICE, customer.isKomisiAddToPrice() ? 1 : 0);
        values.put(DatabaseHelper.COL_LINKED_RESELLER_UUID, clearable(customer.getLinkedResellerUuid()));
        if (customer.getDeliveredByAgent() != null) {
            values.put(DatabaseHelper.COL_DELIVERED_BY_AGENT, customer.getDeliveredByAgent() ? 1 : 0);
        }
        values.put(DatabaseHelper.COL_CUST_ASSIGN_DEVICE, customer.getAssignedDeviceUuid());
        // galon_pinjam_adjust SENGAJA tak ditulis di sini: form pelanggan membangun Customer baru
        // (adjust 0), jadi menulisnya menghapus koreksi "Galon Dipinjam". Penulisnya hanya
        // updateGalonPinjamAdjust().
        putProductPrices(values, customer);
        putLocations(values, customer);
        putPhones(values, customer);
        if (customer.getResellerSince() != null) {
            values.put(DatabaseHelper.COL_RESELLER_SINCE, customer.getResellerSince());
        }
        if (customer.getCreatedAt() != null && !customer.getCreatedAt().isEmpty()) {
            values.put(DatabaseHelper.COL_CREATED_AT, customer.getCreatedAt());
        }
        return dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, values,
                DatabaseHelper.COL_ID + "=?",
                new String[]{String.valueOf(customer.getId())});
    }

    public int delete(long id) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return dbHelper.syncDelete(db, DatabaseHelper.TABLE_CUSTOMERS, "customers",
                DatabaseHelper.COL_ID + "=?",
                new String[]{String.valueOf(id)}, deleterName(), deleterDevice());
    }

    /** Nama operator yang sedang login (atribusi penghapusan); kosong utk mode single-user. */
    private String deleterName() {
        return new SettingsDao(dbHelper).getCurrentUserName();
    }

    /** Uuid perangkat ini (atribusi penghapusan) — server memetakannya ke nama perangkat. */
    private String deleterDevice() {
        return new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(dbHelper)).getDeviceUuid();
    }

    /**
     * Hapus banyak pelanggan dalam satu transaksi SQLite. ON DELETE
     * CASCADE di FK transactions.customer_id akan menghapus transaksi
     * terkait juga.
     *
     * @return jumlah row yang terhapus
     */
    /** Yang ikut hilang dari HP saat pelanggannya dihapus (CASCADE) atau kehilangan pemiliknya. */
    private static final String[][] OWNED_ROWS = {
            {DatabaseHelper.TABLE_TRANSACTIONS, DatabaseHelper.COL_CUSTOMER_ID},
            {DatabaseHelper.TABLE_RESELLER_WD, DatabaseHelper.COL_WD_CUSTOMER_ID},
            {DatabaseHelper.TABLE_CUSTOMER_DEBTS, DatabaseHelper.COL_DEBT_CUSTOMER_ID},
            {DatabaseHelper.TABLE_CUSTOMER_REFUNDS, DatabaseHelper.COL_CASHBACK_CUSTOMER_ID},
            {DatabaseHelper.TABLE_CUSTOMER_GIFTS, DatabaseHelper.COL_GIFT_CUSTOMER_ID},
    };

    /**
     * Pelanggan di {@code ids} yang masih punya catatan BELUM TERKIRIM. Menghapusnya sekarang melenyapkan catatan
     * itu dari HP sebelum server pernah menerimanya. HP yang tak tersambung server tak punya "terkirim" → kosong.
     */
    public java.util.Set<Long> idsWithUnsentRows(java.util.Collection<Long> ids) {
        java.util.Set<Long> out = new java.util.HashSet<>();
        if (ids == null || ids.isEmpty()
                || !new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(dbHelper)).isEnrolled()) return out;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        for (String[] t : OWNED_ROWS) {
            try (Cursor c = db.rawQuery("SELECT DISTINCT " + t[1] + " FROM " + t[0] + " WHERE "
                    + DatabaseHelper.COL_SYNCED + "=0", null)) {
                while (c.moveToNext()) if (ids.contains(c.getLong(0))) out.add(c.getLong(0));
            }
        }
        return out;
    }

    public int deleteMany(java.util.Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) return 0;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        StringBuilder placeholders = new StringBuilder();
        String[] args = new String[ids.size()];
        int i = 0;
        for (Long id : ids) {
            if (i > 0) placeholders.append(',');
            placeholders.append('?');
            args[i++] = String.valueOf(id);
        }
        return dbHelper.syncDelete(db, DatabaseHelper.TABLE_CUSTOMERS, "customers",
                DatabaseHelper.COL_ID + " IN (" + placeholders + ")",
                args, deleterName(), deleterDevice());
    }

    /** Cari pelanggan LOKAL dari sync_uuid server — dipakai baris "Antrian Perangkat Lain" (Tab 2
     *  Antrian Delivery), yang datang sebagai JSON server tanpa customer_id lokal. Pelanggan
     *  disinkron branch-wide (lihat project_damiupos_customers_branch_wide) jadi salinannya SUDAH
     *  ADA di perangkat ini pun order-nya milik perangkat lain. null bila belum tersinkron. */
    public Customer getBySyncUuid(String uuid) {
        if (uuid == null || uuid.isEmpty()) return null;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT " + DatabaseHelper.COL_ID + " FROM " + DatabaseHelper.TABLE_CUSTOMERS
                + " WHERE " + DatabaseHelper.COL_SYNC_UUID + "=? LIMIT 1", new String[]{uuid});
        long id = -1;
        if (c.moveToFirst()) id = c.getLong(0);
        c.close();
        return id > 0 ? getById(id) : null;
    }

    public Customer getById(long id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT c.*, " +
                "COALESCE(SUM(CASE WHEN t.type='JUAL' AND COALESCE(t.galon_ownership,'PINJAM')='PINJAM' THEN MAX(0, t.jumlah_galon - COALESCE(t.botol_qty,0)) ELSE 0 END),0) AS galon_keluar, " +
                "COALESCE(SUM(CASE WHEN t.type='KEMBALI' THEN t.jumlah_galon ELSE 0 END),0) AS galon_kembali, " +
                "COALESCE(SUM(CASE WHEN t.type='JUAL' THEN t.jumlah_galon ELSE 0 END),0) AS galon_total_ordered, " +
                "MIN(CASE WHEN t.type='JUAL' THEN t.tanggal END) AS first_jual, " +
                "COUNT(t._id) AS total_trx " +
                "FROM customers c " +
                "LEFT JOIN transactions t ON c._id = t.customer_id " +
                "WHERE c._id = ? " +
                "GROUP BY c._id";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(id)});
        Customer customer = null;
        if (cursor.moveToFirst()) {
            customer = cursorToCustomer(cursor);
        }
        cursor.close();
        return customer;
    }

    /** Lokasi semua salinan pelanggan bernomor sama yang punya catatan penyelesaian (terbaru diedit dulu) —
     *  dipakai {@link com.crowja.damiupos.util.CompletionNote} bila salinan milik order belum pernah mengisinya. */
    public java.util.List<java.util.List<Customer.Location>> getCompletionNoteCopies(String phone) {
        java.util.List<java.util.List<Customer.Location>> out = getCompletionNoteCopies().get(canonicalPhone(phone));
        return out != null ? out : new ArrayList<>();
    }

    /** Semua salinan bercatatan sekaligus, per nomor kanonik — untuk layar yang mengikat banyak pesanan. */
    public java.util.Map<String, java.util.List<java.util.List<Customer.Location>>> getCompletionNoteCopies() {
        java.util.Map<String, java.util.List<java.util.List<Customer.Location>>> out = new java.util.HashMap<>();
        Cursor cursor = dbHelper.getReadableDatabase().rawQuery(
                "SELECT " + DatabaseHelper.COL_PHONE + ", " + DatabaseHelper.COL_LOCATIONS
                        + " FROM " + DatabaseHelper.TABLE_CUSTOMERS
                        + " WHERE " + DatabaseHelper.COL_LOCATIONS + " LIKE '%completion_note%'"
                        + " ORDER BY " + DatabaseHelper.COL_EDITED_AT + " DESC", null);
        while (cursor.moveToNext()) {
            String key = canonicalPhone(cursor.getString(0));
            if (key.isEmpty()) continue;
            java.util.List<Customer.Location> list = parseLocations(cursor.getString(1));
            if (list == null) continue;
            if (!out.containsKey(key)) out.put(key, new ArrayList<>());
            out.get(key).add(list);
        }
        cursor.close();
        return out;
    }

    /**
     * Satu pelanggan DENGAN agregat gabungan lintas-perangkat (jumlah transaksi/galon/konsumsi
     * dijumlah dari SEMUA salinan orang ini di cabang) + label perangkat asal — supaya Detail
     * menampilkan angka yang SAMA PERSIS dengan dashboard web & antar perangkat. Untuk salinan
     * milik perangkat ini dipakai agregat lokal (lebih segar), salinan lain pakai agregat server.
     */
    public Customer getByIdMerged(long id) {
        Customer base = getById(id);
        if (base == null) return null;
        String key = dedupKey(base);
        java.util.List<Customer> group = new ArrayList<>();
        boolean hasBase = false;
        // Query BERTARGET (bukan scan semua pelanggan) + NOT_HANDED_OVER_HERE — sumber grup yang
        // SAMA dengan daftar, jadi total di Detail = total di kartu daftar (tak ada "info berbeda").
        for (Customer c : groupCandidates(base)) {
            if (dedupKey(c).equals(key)) {
                group.add(c);
                if (c.getId() == base.getId()) hasBase = true;
            }
        }
        if (!hasBase) group.add(base);   // base sendiri harus terhitung (mis. bila ter-handover di sini)
        applyMergedAggregates(base, group);
        return base;
    }

    /**
     * Jumlah ORDER JUAL lokal (alias {@code jual_orders}) — cermin COUNT(DISTINCT COALESCE(checkout_uuid,
     * uuid)) server: semua leg checkout multi-lokasi = SATU order; salinan lokal kembar satu baris
     * tersinkron (sync_uuid sama) juga satu. Sengaja TIDAK ditempel ke {@link #AGG_COLS}: COUNT
     * DISTINCT di tiap query daftar pelanggan mahal di HP lama, sedangkan angkanya hanya perlu saat
     * menyimpan transaksi ({@link #effectiveJualOrders}).
     */
    static final String JUAL_ORDERS_COL =
            "COUNT(DISTINCT CASE WHEN t.type='JUAL' THEN COALESCE(NULLIF(t." + DatabaseHelper.COL_CHECKOUT_UUID
            + ",''), t." + DatabaseHelper.COL_SYNC_UUID + ", CAST(t._id AS TEXT)) END) AS jual_orders ";

    /**
     * Jumlah ORDER JUAL EFEKTIF pelanggan (salinan {@code customerId} ini saja, se-altitude dengan
     * customer_uuid persis di web) — dasar "🔁 order kembali PERTAMA" (== 1 sebelum order baru
     * disimpan): max(order lokal, srv_jual_orders server). Beda dari {@code Customer.effectiveTrx()}
     * yang menghitung BARIS (KEMBALI & tiap leg checkout ikut terhitung), sehingga pelanggan yang
     * order pertamanya checkout 2 lokasi tetap dikenali sebagai order kembali pertama berikutnya.
     *
     * <p>srv_jual_orders NULL = server belum pernah mengirim agg_jual_orders (server lama, atau baris
     * pelanggan belum ditarik ulang) → angka server dijatuhkan ke srv_trx (hitungan baris lama) supaya
     * order di perangkat lain tetap terlihat; lebih baik terlewat memprioritaskan daripada salah.
     * Pelanggan tak ditemukan → 0.
     */
    public int effectiveJualOrders(long customerId) {
        if (customerId <= 0) return 0;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT c." + DatabaseHelper.COL_SRV_JUAL_ORDERS + ", c." + DatabaseHelper.COL_SRV_TRX + ", "
                + JUAL_ORDERS_COL
                + "FROM customers c LEFT JOIN transactions t ON c._id = t.customer_id "
                + "WHERE c._id = ? GROUP BY c._id";
        try (Cursor c = db.rawQuery(query, new String[]{String.valueOf(customerId)})) {
            if (!c.moveToFirst()) return 0;
            Integer srvOrders = c.isNull(0) ? null : c.getInt(0);
            int srvTrx = c.isNull(1) ? 0 : c.getInt(1);
            return effectiveJualOrders(c.getInt(2), srvOrders, srvTrx);
        }
    }

    /** Aturan murni {@link #effectiveJualOrders(long)} — diuji di JVM. */
    static int effectiveJualOrders(int localOrders, Integer srvJualOrders, int srvTrx) {
        int srv = srvJualOrders != null ? srvJualOrders : srvTrx;
        return Math.max(Math.max(0, localOrders), Math.max(0, srv));
    }

    /** Kolom agregat pelanggan dari LEFT JOIN transactions LOKAL — dipakai bersama beberapa query. */
    private static final String AGG_COLS =
            "COALESCE(SUM(CASE WHEN t.type='JUAL' AND COALESCE(t.galon_ownership,'PINJAM')='PINJAM' THEN MAX(0, t.jumlah_galon - COALESCE(t.botol_qty,0)) ELSE 0 END),0) AS galon_keluar, " +
            "COALESCE(SUM(CASE WHEN t.type='KEMBALI' THEN t.jumlah_galon ELSE 0 END),0) AS galon_kembali, " +
            "COALESCE(SUM(CASE WHEN t.type='JUAL' THEN t.jumlah_galon ELSE 0 END),0) AS galon_total_ordered, " +
            "MIN(CASE WHEN t.type='JUAL' THEN t.tanggal END) AS first_jual, " +
            "COUNT(t._id) AS total_trx ";

    /** Kandidat grup dedup dari {@code base} — superset KECIL (kecocokan longgar via ekor nomor /
     *  nama) yang di-JOIN agregat + NOT_HANDED_OVER_HERE, lalu disaring tepat by dedupKey pemanggil.
     *  Menghindari scan seluruh pelanggan tiap buka Detail. */
    private java.util.List<Customer> groupCandidates(Customer base) {
        String digits = base.getPhone() == null ? "" : base.getPhone().replaceAll("\\D+", "");
        String where; String[] args;
        if (!digits.isEmpty()) {
            String tail = digits.length() > 7 ? digits.substring(digits.length() - 7) : digits;
            // Nomor bisa tersimpan berformat ("0812-3456-7890"): cocokkan tanpa pemisahnya.
            where = "REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(c." + DatabaseHelper.COL_PHONE
                    + ",' ',''),'-',''),'.',''),'(',''),')','') LIKE ?";
            args = new String[]{"%" + tail + "%"};
        } else {
            String name = base.getName() == null ? "" : base.getName().trim();
            where = "LOWER(TRIM(c." + DatabaseHelper.COL_NAME + ")) = LOWER(?)";
            args = new String[]{name};
        }
        java.util.List<Customer> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT c.*, " + AGG_COLS
                + "FROM customers c LEFT JOIN transactions t ON c._id = t.customer_id "
                + "WHERE (" + where + ") AND " + NOT_HANDED_OVER_HERE + " GROUP BY c._id";
        Cursor cur = db.rawQuery(query, args);
        while (cur.moveToNext()) list.add(cursorToCustomer(cur));
        cur.close();
        return list;
    }

    /**
     * Satukan salinan lintas-perangkat jadi satu baris + JUMLAHKAN agregatnya (galon/transaksi/
     * konsumsi) & kumpulkan tag perangkat asal — dipakai daftar Pelanggan MAUPUN pemilih pelanggan
     * di Transaksi Baru, supaya kartunya identik. Wakil = salinan MILIK perangkat ini bila ada
     * (transaksi lokal menempel di situ), jika tidak yang muncul pertama. Urutan dipertahankan.
     */
    public static List<Customer> dedupeForDisplay(List<Customer> list) {
        LinkedHashMap<String, List<Customer>> groups = new LinkedHashMap<>();
        for (Customer c : list) {
            groups.computeIfAbsent(dedupKey(c), k -> new ArrayList<>()).add(c);
        }
        List<Customer> out = new ArrayList<>();
        for (List<Customer> group : groups.values()) {
            Customer rep = group.get(0);
            for (Customer m : group) {
                if (m.isMine()) { rep = m; break; }   // utamakan salinan milik perangkat ini
            }
            applyMergedAggregates(rep, group);
            out.add(rep);
        }
        return out;
    }

    /**
     * Saldo komisi EFEKTIF seorang reseller = Σ srv_saldo seluruh salinan dedup-nya (angka
     * ResellerSaldo server, lintas SEMUA perangkat — identik dashboard). Fallback rumus lokal
     * (komisi lokal − net pencairan) hanya saat belum provisioning/offline-only, karena
     * kalkulator lokal tak melihat transaksi perangkat lain.
     */
    public double mergedResellerSaldo(long customerId, boolean online) {
        Customer base = getById(customerId);
        if (base == null) return 0;
        String key = dedupKey(base);
        double srv = 0, earned = 0, net = 0;
        ResellerWithdrawalDao wd = new ResellerWithdrawalDao(dbHelper);
        for (Customer c : groupCandidates(base)) {
            if (!dedupKey(c).equals(key)) continue;
            srv += c.getSrvSaldo() - wd.pendingNet(c.getId());   // pencairan yang belum sampai server
            if (!online) {
                earned += ResellerKomisiCalculator.hitung(dbHelper, c).totalKomisi;
                net += wd.getTotalWithdrawn(c.getId());
            }
        }
        return online ? srv : (earned - net);
    }

    /**
     * {@code _id} SELURUH salinan lokal orang yang sama (grup dedup {@link #dedupKey}), base selalu
     * ikut. Dipakai buku besar HUTANG & CASHBACK supaya angkanya di HP identik dengan dashboard.
     *
     * <p>Web menjumlah hutang lintas SELURUH grup dedup
     * ({@code CustomerController::mergedUuidsFor} → {@code DebtBalance::for}); tanpa ini HP hanya
     * menjumlah SATU salinan, sehingga orang yang punya beberapa salinan (hasil pendaftaran di
     * lebih dari satu perangkat) DIJAMIN tampil beda antara HP dan web.
     */
    /** Pelanggan terafiliasi seorang reseller, satu entri per orang; tautan boleh menunjuk salinan mana pun. */
    public List<Customer> getAffiliates(long resellerId) {
        java.util.Set<String> uuids = new java.util.HashSet<>();
        for (Long id : mergedGroupIds(resellerId)) {
            String u = getSyncUuidById(id);
            if (u != null && !u.isEmpty()) uuids.add(u);
        }
        List<Customer> out = new ArrayList<>();
        for (Customer c : getAll()) {
            if (c.getLinkedResellerUuid() != null && uuids.contains(c.getLinkedResellerUuid())) out.add(c);
        }
        return dedupeByIdentity(out);
    }

    /** Pasang atau lepas tautan reseller di SEMUA salinan orang ini; null = lepas. Ikut tersinkron. */
    public void setLinkedResellerForPerson(long customerId, String resellerUuid) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        for (Long id : mergedGroupIds(customerId)) {
            ContentValues v = new ContentValues();
            v.put(DatabaseHelper.COL_LINKED_RESELLER_UUID, clearable(resellerUuid));
            dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v, DatabaseHelper.COL_ID + "=?",
                    new String[]{String.valueOf(id)});
        }
    }

    public java.util.List<Long> mergedGroupIds(long customerId) {
        java.util.List<Long> ids = new ArrayList<>();
        if (customerId <= 0) return ids;
        Customer base = getById(customerId);
        if (base == null) { ids.add(customerId); return ids; }
        String key = dedupKey(base);
        boolean hasBase = false;
        for (Customer c : groupCandidates(base)) {
            if (!dedupKey(c).equals(key)) continue;
            ids.add(c.getId());
            if (c.getId() == base.getId()) hasBase = true;
        }
        // Base sendiri harus terhitung walau tersaring NOT_HANDED_OVER_HERE (pola getByIdMerged).
        if (!hasBase) ids.add(base.getId());
        return ids;
    }

    /** Lokasi salinan LAIN orang yang sama (terbaru diedit dulu), untuk titik jemput saat salinan ini belum
     *  punya lokasi. Hanya dibaca: jangan ditempel ke Customer, nanti ikut tersimpan & tersinkron. */
    public java.util.List<java.util.List<Customer.Location>> getLocationsOfOtherCopies(long customerId) {
        java.util.List<java.util.List<Customer.Location>> out = new ArrayList<>();
        java.util.List<Long> ids = mergedGroupIds(customerId);
        ids.remove(Long.valueOf(customerId));
        Customer base = ids.isEmpty() ? null : getById(customerId);
        if (base == null) return out;
        Cursor cur = dbHelper.getReadableDatabase().rawQuery(
                "SELECT * FROM " + DatabaseHelper.TABLE_CUSTOMERS
                        + " WHERE " + DatabaseHelper.COL_ID + " IN (" + android.text.TextUtils.join(",", ids) + ")"
                        + " ORDER BY " + DatabaseHelper.COL_EDITED_AT + " DESC", null);
        while (cur.moveToNext()) {
            Customer copy = cursorToCustomer(cur);
            if (copy.getLocations() != null && com.crowja.damiupos.util.PickupLocationLogic.mayBorrow(
                    base.getPhone(), base.getName(), copy.getName())) out.add(copy.getLocations());
        }
        cur.close();
        return out;
    }

    /**
     * Galon promosi GRATIS efektif seorang pelanggan LINTAS PERANGKAT = Σ per salinan dedup-nya
     * max(hitungan lokal, srv_promo_galon). Transaksi akuisisi promo tercatat di HP MARKETING —
     * grup dedup tanpa salinan lokal pemilik transaksi itu dihitung 0 oleh
     * {@link TransactionDao#getFreePromoGalon} dan "Tarik Galon Promosi" salah menolak.
     * srv_promo_galon (agg server, pull-only) menutupnya; max PER SALINAN — bukan lokal+srv —
     * karena angka server sudah mencakup transaksi lokal yang terpush; lokal hanya menang saat
     * ada akuisisi baru yang belum tersinkron.
     */
    public int mergedPromoGalon(long customerId) {
        Customer base = getById(customerId);
        if (base == null) return 0;
        String key = dedupKey(base);
        TransactionDao tdao = new TransactionDao(dbHelper);
        int total = 0;
        boolean hasBase = false;
        for (Customer c : groupCandidates(base)) {
            if (!dedupKey(c).equals(key)) continue;
            total += Math.max(tdao.getFreePromoGalon(c.getId()), c.getSrvPromoGalon());
            if (c.getId() == base.getId()) hasBase = true;
        }
        // Base sendiri harus terhitung walau tersaring NOT_HANDED_OVER_HERE (pola getByIdMerged).
        if (!hasBase) total += Math.max(tdao.getFreePromoGalon(base.getId()), base.getSrvPromoGalon());
        return total;
    }

    /**
     * Pasangan {@link #mergedPromoGalon}: galon promosi yang SUDAH DITARIK lintas perangkat =
     * Σ per salinan dedup max(KEMBALI bermarker LOKAL, srv_promo_pulled). Kedua sisi "remaining"
     * (diberikan − sudah ditarik) WAJIB se-altitude: promo lintas perangkat + pulled lokal-saja
     * membuat perangkat lain — atau perangkat ini sendiri saat wakil grupnya berganti salinan —
     * menawarkan tarik-ulang galon yang sudah ditarik (double-pull, stok Galon Kembali menggelembung
     * fiktif). Penarikan offline serentak di dua perangkat sebelum sync tetap mungkin (batas
     * inheren offline-first), tapi begitu KEMBALI-nya terpush semua perangkat melihat angkanya.
     */
    public int mergedPromoPulledGalon(long customerId) {
        Customer base = getById(customerId);
        if (base == null) return 0;
        String key = dedupKey(base);
        TransactionDao tdao = new TransactionDao(dbHelper);
        int total = 0;
        boolean hasBase = false;
        for (Customer c : groupCandidates(base)) {
            if (!dedupKey(c).equals(key)) continue;
            total += Math.max(tdao.getPromoPulledGalon(c.getId()), c.getSrvPromoPulled());
            if (c.getId() == base.getId()) hasBase = true;
        }
        if (!hasBase) total += Math.max(tdao.getPromoPulledGalon(base.getId()), base.getSrvPromoPulled());
        return total;
    }

    /**
     * Kandidat Daftar Kunjungan (marketing): SEMUA pelanggan cabang kecuali "Umum" & yang
     * diserahterimakan perangkat ini. Tiap baris membawa agregat lokal + {@code local_last_jual}
     * (MAX tanggal JUAL transaksi LOKAL) — pemanggil menggabungkannya dengan srv_last_jual
     * (lintas perangkat) + handed_over_at per grup dedup, lalu memfilter/mengurut di Java
     * (lihat VisitListActivity). Tidak dibatasi is_mine: kunjungan menyasar pelanggan cabang.
     */
    public List<Customer> getVisitCandidates() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT c.*, " +
                "COALESCE(SUM(CASE WHEN t.type='JUAL' AND COALESCE(t.galon_ownership,'PINJAM')='PINJAM' THEN MAX(0, t.jumlah_galon - COALESCE(t.botol_qty,0)) ELSE 0 END),0) AS galon_keluar, " +
                "COALESCE(SUM(CASE WHEN t.type='KEMBALI' THEN t.jumlah_galon ELSE 0 END),0) AS galon_kembali, " +
                "COALESCE(SUM(CASE WHEN t.type='JUAL' THEN t.jumlah_galon ELSE 0 END),0) AS galon_total_ordered, " +
                "COUNT(t._id) AS total_trx, " +
                // Order terakhir LOKAL: pesanan TERTUNDA dikecualikan (cermin agregat server &
                // web lastJualSubquery); tanggal ISO-UTC ("…Z") dinormalkan ke waktu lokal dulu
                // supaya MAX string tak salah pilih antar format campuran (bug mixed-tz).
                "MAX(CASE WHEN t.type='JUAL' AND COALESCE(t.delivery_status,'')<>'TERTUNDA' " +
                "    THEN (CASE WHEN t.tanggal LIKE '%Z' " +
                "          THEN COALESCE(datetime(t.tanggal,'localtime'), t.tanggal) " +
                "          ELSE t.tanggal END) END) AS local_last_jual " +
                "FROM " + DatabaseHelper.TABLE_CUSTOMERS + " c " +
                "LEFT JOIN " + DatabaseHelper.TABLE_TRANSACTIONS + " t ON c._id = t.customer_id " +
                "WHERE c.name <> ? AND " + NOT_HANDED_OVER_HERE + " " +
                "GROUP BY c._id";
        Cursor cursor = db.rawQuery(query, new String[]{UMUM_NAME});
        List<Customer> out = new ArrayList<>();
        while (cursor.moveToNext()) out.add(cursorToCustomer(cursor));
        cursor.close();
        return out;
    }

    /** Bahan prediksi order kembali per pelanggan (transaksi JUAL LOKAL, pesanan TERTUNDA dikecualikan). */
    public static final class ReorderStats {
        public double galonJual;
        public String firstJual;    // "yyyy-MM-dd HH:mm:ss" jam dinding lokal
        public String lastJual;
        public double lastDayQty;   // total galon pada HARI beli terakhir (cermin fu_last_qty Follow Up)
    }

    /**
     * Mode Keliling: {@link ReorderStats} semua pelanggan dalam SATU pindaian transaksi JUAL, dilipat di
     * Java (bukan subquery per pelanggan seperti Follow Up — daftar ini memuat seluruh cabang sekaligus).
     * Tanggal ISO-UTC ("…Z") dinormalkan ke waktu lokal dulu (bug mixed-tz).
     */
    public java.util.Map<Long, ReorderStats> getReorderStats() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cur = db.rawQuery("SELECT customer_id, jumlah_galon, "
                + "(CASE WHEN tanggal LIKE '%Z' THEN COALESCE(datetime(tanggal,'localtime'), tanggal) ELSE tanggal END) AS tgl "
                + "FROM " + DatabaseHelper.TABLE_TRANSACTIONS + " "
                + "WHERE type='JUAL' AND customer_id > 0 AND COALESCE(delivery_status,'')<>'TERTUNDA' "
                + "AND tanggal IS NOT NULL", null);
        java.util.Map<Long, ReorderStats> out = new java.util.HashMap<>();
        while (cur.moveToNext()) {
            String tgl = cur.getString(2);
            if (tgl == null || tgl.length() < 10) continue;
            long id = cur.getLong(0);
            double qty = cur.getDouble(1);
            ReorderStats s = out.get(id);
            if (s == null) {
                s = new ReorderStats();
                out.put(id, s);
            }
            s.galonJual += qty;
            if (s.firstJual == null || tgl.compareTo(s.firstJual) < 0) s.firstJual = tgl;
            String day = tgl.substring(0, 10);
            String lastDay = s.lastJual != null ? s.lastJual.substring(0, 10) : null;
            if (lastDay == null || day.compareTo(lastDay) > 0) {
                s.lastJual = tgl;
                s.lastDayQty = qty;
            } else if (day.equals(lastDay)) {
                s.lastDayQty += qty;
                if (tgl.compareTo(s.lastJual) > 0) s.lastJual = tgl;
            }
        }
        cur.close();
        return out;
    }

    /** Tandai/batalkan "Sudah Dikunjungi" (Daftar Kunjungan). LOKAL perangkat ini saja —
     *  update polos TANPA syncUpdate (tidak menyentuh edited_at/synced → tak pernah di-push). */
    public int setVisited(long id, boolean visited) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        if (visited) {
            v.put(DatabaseHelper.COL_VISITED_AT, new java.text.SimpleDateFormat(
                    "yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(new java.util.Date()));
        } else {
            v.putNull(DatabaseHelper.COL_VISITED_AT);
        }
        return db.update(DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(id)});
    }

    /** Hapus SEMUA tanda "Sudah Dikunjungi" (mulai putaran kunjungan baru). Lokal saja. */
    public int clearAllVisited() {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.putNull(DatabaseHelper.COL_VISITED_AT);
        return db.update(DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_VISITED_AT + " IS NOT NULL", null);
    }

    /** {@link #parseMillis} untuk mencari MAX (order TERAKHIR): kosong/gagal parse → Long.MIN_VALUE
     *  (parseMillis memakai MAX_VALUE karena didesain untuk MIN first-order). */
    public static long parseMillisOrMin(String s) {
        long v = parseMillis(s);
        return v == Long.MAX_VALUE ? Long.MIN_VALUE : v;
    }

    /** Nomor kanonik untuk banding duplikat — PEKA kode negara: digit saja, lalu
     *  "08xx" ≡ "+62 8xx" ≡ "62 8xx" ≡ "8xx" semuanya → "628xx". Kosong bila tanpa digit. */
    /**
     * Bagian NASIONAL sebuah kata kunci bila ia nomor (≥3 digit setelah +62/62/0 dibuang), else null.
     * Cermin App\Support\Phone::searchDigits di server: "0813-2155-9518", "+62 813 2155 9518",
     * "81321559518" semuanya jadi "81321559518".
     */
    public static String phoneSearchDigits(String keyword) {
        String d = keyword == null ? "" : keyword.replaceAll("\\D+", "");
        if (d.startsWith("62")) {
            d = d.substring(2);
            if (d.startsWith("0")) d = d.substring(1);
        } else if (d.startsWith("0")) {
            d = d.substring(1);
        }
        return d.length() >= 3 ? d : null;
    }

    /** Versi in-memory (cermin Phone::matches server): nomor tersimpan format apa pun cocok dengan
     *  kata kunci nomor ber-strip/spasi/+62. False bila kata kunci bukan nomor. */
    public static boolean phoneMatches(String stored, String keyword) {
        String national = phoneSearchDigits(keyword);
        if (national == null || stored == null) return false;
        return stored.replaceAll("\\D+", "").contains(national);
    }

    /** Kolom nomor tanpa pemisah (spasi - . ( ) +) — cermin Phone::sqlDigits server. Pemisah JSON
     *  kolom `phones` (tanda kutip/koma) SENGAJA dibiarkan supaya dua nomor tak tersambung. */
    static String sqlDigits(String column) {
        String expr = column;
        for (String ch : new String[]{" ", "-", ".", "(", ")", "+"}) {
            expr = "REPLACE(" + expr + ", '" + ch + "', '')";
        }
        return expr;
    }

    /**
     * Kunci kanonik "62…" — didelegasikan ke {@link com.crowja.damiupos.util.PhoneUtils#canonical}
     * (cermin Phone::canonical server) supaya HP & server SEPAKAT soal awalan "00", sisa "0" setelah
     * 62 ("62 0821…"), dan pemisah. Dulu algoritma sendiri → "62 0821…" jadi "620821…" dan "0062…"
     * jadi "62062…" sehingga lolos dari guard duplikat. Tanpa digit → "".
     */
    public static String canonicalPhone(String phone) {
        String national = com.crowja.damiupos.util.PhoneUtils.canonical(phone);
        return national.isEmpty() ? "" : "62" + national;
    }

    /**
     * Pelanggan pertama yang nomornya SAMA secara kanonik ({@link #canonicalPhone} — peka
     * +62/62/0). Memindai SEMUA salinan lokal (termasuk milik perangkat lain & yang sudah
     * di-handover) — dipakai guard anti-duplikat saat menambah pelanggan baru. Null bila tak ada.
     */
    public Customer findByPhoneCanonical(String phone) {
        return findByPhoneCanonical(phone, -1);
    }

    /**
     * Seperti {@link #findByPhoneCanonical(String)} tetapi MELEWATI pelanggan {@code excludeId}
     * (dirinya sendiri saat mode Edit; -1 = tak ada yang dikecualikan).
     *
     * <p>Satu implementasi dengan varian batch {@link #findByPhonesCanonical} (daftar berisi satu nomor)
     * supaya semantik keduanya tak bisa melenceng.
     */
    public Customer findByPhoneCanonical(String phone, long excludeId) {
        if (phone == null) return null;
        java.util.Map<String, Customer> hits = findByPhonesCanonical(java.util.Collections.singletonList(phone), excludeId);
        return hits.get(phone);
    }

    /**
     * Varian BATCH: cari pemegang lokal untuk SEMUA {@code phones} dalam SATU lintasan tabel
     * pelanggan (dulu satu pemindaian penuh per nomor, diulang tiap save() masuk-ulang). Semantik per
     * nomor sama persis dengan {@link #findByPhoneCanonical(String, long)} lama: kanonik peka
     * +62/62/0, memeriksa {@code phone} + {@code phones}, melewati {@code excludeId}, dan
     * mengutamakan salinan MILIK perangkat ini.
     *
     * <p>Prefilter dilakukan di Java atas deret DIGIT kolom {@code phone}/{@code phones} (bukan LIKE
     * pada kolom mentah): nomor tersimpan dengan pemisah — "0821-4231-9379", "+62 821 4231 9379",
     * "(0821) 4231 9379", hasil tarik dari server apa adanya — tadi tak pernah terambil karena 7 digit
     * terakhir tak berurutan di kolom mentah. Hanya kolom ringan (_id, phone, phones) yang dipindai
     * (digit tiap baris dihitung sekali untuk semua nomor); baris lengkap dimuat HANYA untuk kandidat
     * (sekali per baris, dipakai bersama semua nomor), lalu diverifikasi {@link #matchesCanonical}.
     *
     * @return peta nomor-yang-diberikan (string apa adanya) → pemegang; nomor tanpa pemegang/tanpa
     *         digit tak ada di peta. Tak pernah null.
     */
    public java.util.Map<String, Customer> findByPhonesCanonical(java.util.List<String> phones, long excludeId) {
        java.util.Map<String, Customer> out = new java.util.LinkedHashMap<>();
        if (phones == null || phones.isEmpty()) return out;
        java.util.List<String> keys = new ArrayList<>();      // nomor yang diberikan (yang punya digit)
        java.util.List<String> canons = new ArrayList<>();    // "62…"
        java.util.List<String> tails = new ArrayList<>();     // kunci prefilter
        for (String p : phones) {
            String canon = canonicalPhone(p);
            if (canon.isEmpty()) continue;
            keys.add(p);
            canons.add(canon);
            tails.add(com.crowja.damiupos.util.PhoneUtils.matchTail(com.crowja.damiupos.util.PhoneUtils.canonical(p)));
        }
        if (keys.isEmpty()) return out;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        java.util.List<java.util.List<Long>> candidateIds = new ArrayList<>();   // per nomor, urut tabel
        for (int i = 0; i < keys.size(); i++) candidateIds.add(new ArrayList<Long>());
        Cursor scan = db.query(DatabaseHelper.TABLE_CUSTOMERS,
                new String[]{DatabaseHelper.COL_ID, DatabaseHelper.COL_PHONE, DatabaseHelper.COL_PHONES},
                null, null, null, null, null);
        try {
            while (scan.moveToNext()) {
                long id = scan.getLong(0);
                if (id == excludeId) continue;
                String p = scan.isNull(1) ? null : scan.getString(1);
                String ps = scan.isNull(2) ? null : scan.getString(2);
                for (int idx : com.crowja.damiupos.util.PhoneUtils.prefilterHits(p, ps, tails)) {
                    candidateIds.get(idx).add(id);
                }
            }
        } finally {
            scan.close();
        }
        java.util.Map<Long, Customer> loaded = new java.util.HashMap<>();   // baris kandidat dimuat sekali
        for (int i = 0; i < keys.size(); i++) {
            Customer hit = null;
            for (long id : candidateIds.get(i)) {
                Customer cand;
                if (loaded.containsKey(id)) {
                    cand = loaded.get(id);
                } else {
                    Cursor c = db.query(DatabaseHelper.TABLE_CUSTOMERS, null,
                            DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(id)},
                            null, null, null);
                    cand = c.moveToFirst() ? cursorToCustomer(c) : null;
                    c.close();
                    loaded.put(id, cand);
                }
                if (cand == null || !matchesCanonical(cand, canons.get(i))) continue;   // cocok SALAH SATU nomor pelanggan
                // Utamakan salinan MILIK perangkat ini (transaksi lokal menempel di situ — selaras
                // dedupeForDisplay); salinan perangkat lain hanya fallback bila tak ada yang lokal.
                if (hit == null || (cand.isMine() && !hit.isMine())) hit = cand;
                if (cand.isMine()) break;
            }
            if (hit != null) out.put(keys.get(i), hit);
        }
        return out;
    }

    /** True bila SALAH SATU nomor pelanggan == $canon (sudah dikanonikkan). Memeriksa daftar
     *  {@code phones} DAN skalar {@code phone} — baris dari sinkron bisa menyisakan skalar yang tak
     *  ada di daftar (drift), dan nomor itu tetap milik pelanggan ini. */
    public static boolean matchesCanonical(Customer c, String canon) {
        if (canon == null || canon.isEmpty()) return false;
        for (String p : c.getPhonesOrDefault()) {
            if (canonicalPhone(p).equals(canon)) return true;
        }
        return c.getPhone() != null && canonicalPhone(c.getPhone()).equals(canon);
    }

    /**
     * Himpunan kunci kanonik ("62…") SEMUA nomor (utama + tambahan) seluruh pelanggan lokal — untuk
     * pencocokan massal (impor kontak) tanpa memindai tabel sekali per kontak.
     */
    public java.util.Set<String> allCanonicalPhones() {
        java.util.Set<String> out = new java.util.HashSet<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.query(DatabaseHelper.TABLE_CUSTOMERS,
                new String[]{DatabaseHelper.COL_PHONE, DatabaseHelper.COL_PHONES},
                null, null, null, null, null);
        while (c.moveToNext()) {
            String p = c.isNull(0) ? null : c.getString(0);
            if (p != null) {
                String k = canonicalPhone(p);
                if (!k.isEmpty()) out.add(k);
            }
            java.util.List<String> list = c.isNull(1) ? null : parsePhones(c.getString(1));
            if (list != null) {
                for (String s : list) {
                    String k = canonicalPhone(s);
                    if (!k.isEmpty()) out.add(k);
                }
            }
        }
        c.close();
        return out;
    }

    /**
     * SEMUA pelanggan yang NAMANYA sama (case-insensitive, spasi dinormalisasi) — dipakai bubble
     * "+ Trx" mencocokkan judul chat WA (kontak TERSIMPAN menampilkan nama, dan kontak yang disimpan
     * aplikasi ini memakai nama DB apa adanya → cocok persis). Mengembalikan LIST karena DB branch-wide
     * bisa memuat beberapa ORANG BERBEDA bernama sama (nomor beda) — pemanggil yang memutuskan wakil /
     * ambiguitas. Kosong bila tak ada.
     */
    public java.util.List<Customer> findAllByNameNormalized(String name) {
        java.util.List<Customer> out = new java.util.ArrayList<>();
        String needle = normalizeName(name);
        if (needle.isEmpty()) return out;
        String firstWord = needle.split(" ")[0];
        // LIKE SQLite hanya case-fold ASCII → prefilter (scan kecil) hanya untuk kata ASCII; nama
        // non-ASCII (mis. "Émile") full-scan supaya tak salah "tak ditemukan". equals Java jaga presisi.
        boolean ascii = firstWord.matches("\\p{ASCII}+");
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.query(DatabaseHelper.TABLE_CUSTOMERS, null,
                ascii ? DatabaseHelper.COL_NAME + " LIKE ?" : null,
                ascii ? new String[]{"%" + firstWord + "%"} : null,
                null, null, null);
        while (c.moveToNext()) {
            Customer cand = cursorToCustomer(c);
            if (normalizeName(cand.getName()).equals(needle)) out.add(cand);
        }
        c.close();
        return out;
    }

    private static String normalizeName(String s) {
        return s == null ? "" : s.trim().toLowerCase().replaceAll("\\s+", " ");
    }

    /** Kunci dedup identik server & daftar: nomor (digit, 08→62) → "ph:"; kosong → nama
     *  ternormalisasi "nm:"; dua-duanya kosong → "id:" (tak pernah digabung). */
    public static String dedupKey(Customer c) {
        String digits = c.getPhone() == null ? "" : c.getPhone().replaceAll("\\D+", "");
        if (!digits.isEmpty()) {
            if (digits.startsWith("0")) digits = "62" + digits.substring(1);
            return "ph:" + digits;
        }
        String name = c.getName() == null ? "" : c.getName().trim().toLowerCase().replaceAll("\\s+", " ");
        return name.isEmpty() ? "id:" + c.getId() : "nm:" + name;
    }

    /**
     * Runtuhkan salinan lintas-perangkat dengan identitas sama ({@link #dedupKey}: nomor ternormalisasi,
     * fallback nama) menjadi SATU entri per orang. Untuk picker (Tautkan ke Reseller, Reseller Afiliasi
     * di Transaksi Baru) supaya orang yang sama tak muncul dua kali. Wakil = salinan milik perangkat ini
     * ({@link Customer#isMine()}) bila ada; selain itu yang pertama. Urutan input (mis. komisi DESC) dijaga.
     */
    public static List<Customer> dedupeByIdentity(List<Customer> list) {
        java.util.LinkedHashMap<String, Customer> rep = new java.util.LinkedHashMap<>();
        for (Customer c : list) {
            String k = dedupKey(c);
            Customer cur = rep.get(k);
            if (cur == null || (!cur.isMine() && c.isMine())) rep.put(k, c);
        }
        return new ArrayList<>(rep.values());
    }

    /** Parse tanggal (lokal "yyyy-MM-dd HH:mm:ss" ATAU ISO UTC "…Z") ke epoch millis INSTAN yang
     *  benar — supaya MIN first-order antar salinan berformat campuran memilih instan yang benar-
     *  benar paling awal (bukan sekadar banding string, yang menggeser baris UTC ~7 jam lebih awal
     *  dan menggelembungkan konsumsi gl/hr). MAX_VALUE bila kosong/gagal parse. */
    /** SimpleDateFormat mahal dibuat & tak thread-safe → satu instance per thread, dipakai ulang
     *  (dedupeForDisplay memanggil parseMillis ~1× per pelanggan; tanpa ini ~1300 alokasi/load). */
    private static final ThreadLocal<java.text.SimpleDateFormat> DT_FMT =
            new ThreadLocal<java.text.SimpleDateFormat>() {
                @Override protected java.text.SimpleDateFormat initialValue() {
                    return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US);
                }
            };
    private static final java.util.TimeZone UTC_TZ = java.util.TimeZone.getTimeZone("UTC");

    private static long parseMillis(String s) {
        return Ts.millis(s);
    }

    /**
     * Jumlahkan agregat EFEKTIF (lokal untuk salinan sendiri, server untuk salinan perangkat lain)
     * seluruh anggota grup ke {@code rep} + kumpulkan label perangkat asal (tag). Meniru dashboard
     * web ({@code collapseDuplicates}) yang menjumlah lintas salinan satu orang.
     */
    public static void applyMergedAggregates(Customer rep, java.util.List<Customer> group) {
        int ordered = 0, borrowed = 0, kembali = 0, held = 0, trx = 0, adjust = 0, srvTrxSum = 0;
        String firstJual = null;
        long firstMs = Long.MAX_VALUE;
        java.util.LinkedHashSet<String> labels = new java.util.LinkedHashSet<>();
        for (Customer m : group) {
            ordered  += m.effectiveOrdered();
            borrowed += m.effectiveBorrowed();
            kembali  += m.effectiveKembali();
            held     += m.heldBeforeAdjust();   // server, atau floor-0 lokal bila server srvTrx==0 (belum sinkron)
            trx      += m.effectiveTrx();
            adjust   += m.getGalonPinjamAdjust();
            srvTrxSum += m.getSrvTrx();   // gerbang heldBeforeAdjust() di rep: >0 kalau SALAH SATU salinan sudah dikenal server
            String fj = m.effectiveFirstJual();
            long ms = parseMillis(fj);
            if (ms < firstMs) { firstMs = ms; firstJual = fj; }
            if (m.getOriginLabel() != null && !m.getOriginLabel().isEmpty()) labels.add(m.getOriginLabel());
        }
        rep.setGalonTotalOrdered(ordered);
        rep.setGalonKeluar(borrowed);
        rep.setGalonKembali(kembali);
        rep.setSrvHeld(held);             // getSaldoGalon() = srvHeld + adjust → "Galon Dipinjam" merged
        rep.setSrvTrx(srvTrxSum);
        // `held` di atas SUDAH floor-then-sum yang benar (per anggota, lokal-atau-server); galonKeluar/
        // galonKembali/srvTrx BARU SAJA ditimpa jadi total grup demi field lain (stat "galon keluar"
        // dll.), bukan bahan floor-0 lagi — tandai supaya heldBeforeAdjust() TIDAK menghitung ulang
        // Math.max(0, galonKeluar-galonKembali) dari nilai yang sudah bukan itu maknanya lagi.
        rep.setHeldFinalized(true);
        rep.setTotalTransaksi(trx);
        rep.setGalonPinjamAdjust(adjust);
        rep.setFirstOrderDate(firstJual);   // getKonsumsiPerHari() memakai ordered + firstJual gabungan
        rep.setOriginLabels(new ArrayList<>(labels));

        // Tautan reseller (auto-afiliasi) bisa tersimpan di SALINAN mana pun orang ini — mis.
        // di-set dari HP lain pada salinan perangkatnya. Angkat ke wakil supaya badge "TERAFILIASI"
        // di daftar & detail benar walau salinan yang tampil bukan yang memegang tautan.
        if (rep.getLinkedResellerUuid() == null || rep.getLinkedResellerUuid().isEmpty()) {
            for (Customer m : group) {
                if (m.getLinkedResellerUuid() != null && !m.getLinkedResellerUuid().isEmpty()) {
                    rep.setLinkedResellerUuid(m.getLinkedResellerUuid());
                    break;
                }
            }
        }

        // Override penugasan perangkat (di-set web) juga bisa menempel di SALINAN mana pun orang ini
        // (per-uuid saat pull). Angkat ke wakil supaya filter "Wilayah Saya" & default perangkat
        // transaksi menghormati override walau salinan yang tampil bukan yang memegangnya.
        if (rep.getAssignedDeviceUuid() == null || rep.getAssignedDeviceUuid().isEmpty()) {
            for (Customer m : group) {
                if (m.getAssignedDeviceUuid() != null && !m.getAssignedDeviceUuid().isEmpty()) {
                    rep.setAssignedDeviceUuid(m.getAssignedDeviceUuid());
                    break;
                }
            }
        }

        // Lokasi WAJIB ONGKIR bisa tercatat di salinan mana pun (mis. lokasi "Kantor" ditambahkan
        // dari HP lain). Angkat sebagai flag DISPLAY-ONLY — sengaja TIDAK menyalin daftar lokasi
        // milik salinan lain ke wakil: daftar itu ikut ter-push saat pelanggan diedit dan akan
        // menimpa lokasi asli. Badge cukup butuh "ada atau tidak".
        if (!rep.hasWajibOngkirLocation()) {
            for (Customer m : group) {
                if (m.hasWajibOngkirLocation()) { rep.setWajibOngkirMerged(true); break; }
            }
        }

        // Nama gabungan lintas-perangkat: orang yang sama bisa bernama beda di tiap perangkat
        // (mis. "Hanny Taman Sentosa" vs "Bp Okky"). Tampilkan SEMUA nama unik "NAMA1 / NAMA2" —
        // nama wakil dulu, sisanya menyusul; pembandingan case-insensitive (beda huruf besar/kecil
        // bukan nama berbeda). Mirror dashboard web (CustomerController::distinctNames).
        java.util.LinkedHashMap<String, String> uniqNames = new java.util.LinkedHashMap<>();
        addDistinctName(uniqNames, rep.getName());
        for (Customer m : group) addDistinctName(uniqNames, m.getName());
        rep.setMergedNameCount(uniqNames.size());
        rep.setDisplayName(android.text.TextUtils.join(" / ", uniqNames.values()));

        // Nomor HP juga digabung lintas salinan (nomor wakil dulu → phones[0] tetap utama), supaya
        // Detail tak kehilangan nomor kedua yang tersimpan di salinan lain dari orang yang sama.
        java.util.LinkedHashMap<String, String> uniqPhones = new java.util.LinkedHashMap<>();
        for (String p : rep.getPhonesOrDefault()) addDistinctPhone(uniqPhones, p);
        for (Customer m : group) for (String p : m.getPhonesOrDefault()) addDistinctPhone(uniqPhones, p);
        if (!uniqPhones.isEmpty()) rep.setPhones(new java.util.ArrayList<>(uniqPhones.values()));
    }

    /** Tambahkan nama ke peta nama-unik (kunci = ternormalisasi lowercase+rapikan spasi), pertahankan
     *  kapitalisasi asli & urutan kemunculan pertama; abaikan null/kosong. */
    private static void addDistinctName(java.util.LinkedHashMap<String, String> map, String nm) {
        if (nm == null) return;
        String t = nm.trim();
        if (t.isEmpty()) return;
        String key = t.toLowerCase().replaceAll("\\s+", " ");
        if (!map.containsKey(key)) map.put(key, t);
    }

    /** Tambahkan nomor ke peta nomor-unik (kunci = kanonik +62/62/0); pertahankan format asli &
     *  urutan kemunculan pertama; abaikan null/kosong. */
    private static void addDistinctPhone(java.util.LinkedHashMap<String, String> map, String p) {
        if (p == null) return;
        String t = p.trim();
        if (t.isEmpty()) return;
        String key = canonicalPhone(t);
        if (key.isEmpty()) key = t;   // tanpa digit → apa adanya
        if (!map.containsKey(key)) map.put(key, t);
    }

    public static final int SORT_NAME = 0;
    public static final int SORT_GALON_DESC = 1;
    public static final int SORT_TOTAL_ORDERED = 2; // total galon pernah di-order (semua JUAL)
    public static final int SORT_KONSUMSI = 3;      // konsumsi gl/hr (di-sort di Java)
    public static final int SORT_PINJAM = 4;        // galon sedang dipinjam (saldo)

    /** Bangun klausa ORDER BY dari sortMode. SORT_KONSUMSI di-sort di Java
     *  (butuh pembagian hari) jadi di SQL fallback ke nama. */
    private String orderByClause(int sortMode) {
        switch (sortMode) {
            case SORT_TOTAL_ORDERED:
                return "ORDER BY galon_total_ordered DESC, c.name ASC";
            case SORT_PINJAM:
                // "Galon Dipinjam" = srv_held (saldo berjalan floor-0 server) + koreksi manual — sama
                // dengan getSaldoGalon(); bukan lagi keluar−kembali (keliru 0 untuk pelanggan tukar).
                return "ORDER BY (c." + DatabaseHelper.COL_SRV_HELD + " + c." + DatabaseHelper.COL_GALON_PINJAM_ADJUST + ") DESC, c.name ASC";
            case SORT_GALON_DESC:
                return "ORDER BY galon_keluar DESC, c.name ASC";
            case SORT_KONSUMSI:
            case SORT_NAME:
            default:
                return "ORDER BY c.name ASC";
        }
    }

    public List<Customer> getAll() {
        return getAll(SORT_NAME);
    }

    public List<Customer> getAll(int sortMode) {
        return getAll(sortMode, false);
    }

    /**
     * Varian untuk PENCOCOKAN IDENTITAS (mis. resolve pesanan WhatsApp masuk / lampirkan pesanan
     * ke pelanggan): TANPA filter serah-terima "Sudah Order Ulang". Pelanggan yang disembunyikan
     * dari daftar perangkat ini tetap harus bisa dicocokkan — kalau tidak, order WA-nya gagal
     * match dan operator membuat DUPLIKAT baru (merusak dedup lintas perangkat + guard promosi).
     */
    public List<Customer> getAllForMatching() {
        return getAll(SORT_NAME, true);
    }

    /**
     * Klausa "terdaftar HARI INI" (kalender lokal). Menormalkan created_at campuran —
     * UTC ISO "…Z" (hasil sinkron) vs wall-clock lokal (buatan perangkat) — persis
     * aturan ⭐ BARU di struk ({@code TransactionDao.isNewCustomerOnDay}), supaya
     * daftar "Hanya Pelanggan Hari Ini" marketing cocok dengan badge & poin promosi.
     */
    /** Tanggal DAFTAR pelanggan sebagai DATE lokal. Baris tersinkron menyimpan created_at UTC ISO
     *  ("…Z"), baris device menyimpan wall-clock lokal — normalkan dulu ke localtime supaya filter
     *  "Ditambahkan" (dan "Hari Ini") mengelompokkan keduanya per hari lokal yang benar. */
    private static final String CREATED_LOCAL_DATE =
            "date(CASE WHEN c.created_at LIKE '%Z' THEN datetime(c.created_at,'localtime') "
                    + "ELSE c.created_at END)";

    private static final String REGISTERED_TODAY_LOCAL =
            CREATED_LOCAL_DATE + " = date('now','localtime')";

    /** Pelanggan yang didaftarkan hari ini (lokal) — filter default karyawan marketing. */
    public List<Customer> getRegisteredToday(int sortMode) {
        return getAll(sortMode, false, true);
    }

    /** Pelanggan yang DITAMBAHKAN dalam rentang tanggal lokal [from, to] inklusif (yyyy-MM-dd). */
    public List<Customer> getAllCreatedBetween(int sortMode, String from, String to) {
        return getAll(sortMode, false, false, from, to);
    }

    /** Pencarian dibatasi pelanggan yang DITAMBAHKAN dalam rentang [from, to] inklusif. */
    public List<Customer> searchCreatedBetween(String keyword, int sortMode, String from, String to) {
        return search(keyword, sortMode, false, false, from, to);
    }

    /** Kunci orang (phoneKey, atau "id:"+_id bila tanpa nomor) → jam edit, untuk pelanggan yang DATANYA
     *  diubah hari ini (edited_at lokal hari ini) tapi tidak didaftarkan hari ini. Cermin kartu web. */
    public java.util.Map<String, String> editedTodayKeys() {
        java.util.Map<String, String> out = new java.util.LinkedHashMap<>();
        String ed = "(CASE WHEN c.edited_at LIKE '%Z' THEN datetime(c.edited_at,'localtime') ELSE replace(c.edited_at,'T',' ') END)";
        try (Cursor c = dbHelper.getReadableDatabase().rawQuery("SELECT c._id, c.phone, " + ed + " FROM customers c WHERE "
                + NOT_HANDED_OVER_HERE + " AND date(" + ed + ") = date('now','localtime') AND NOT ("
                + REGISTERED_TODAY_LOCAL + ") ORDER BY " + ed + " DESC", null)) {
            while (c.moveToNext()) {
                String k = phoneKey(c.getString(1));
                if (k == null) k = "id:" + c.getLong(0);
                String t = c.getString(2);
                if (!out.containsKey(k)) out.put(k, t != null && t.length() >= 16 ? t.substring(11, 16) : "");
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    /** Kunci orang yang sama dengan {@link #editedTodayKeys}. */
    public static String personKey(Customer c) {
        String k = phoneKey(c.getPhone());
        return k != null ? k : "id:" + c.getId();
    }

    /** Jumlah pelanggan terdaftar hari ini (lokal) — untuk label "Hanya Pelanggan Hari Ini (N)". */
    public int countRegisteredToday() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM customers c WHERE "
                + NOT_HANDED_OVER_HERE + " AND " + REGISTERED_TODAY_LOCAL, null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    private List<Customer> getAll(int sortMode, boolean includeHandedOver) {
        return getAll(sortMode, includeHandedOver, false);
    }

    private List<Customer> getAll(int sortMode, boolean includeHandedOver, boolean todayOnly) {
        return getAll(sortMode, includeHandedOver, todayOnly, null, null);
    }

    private List<Customer> getAll(int sortMode, boolean includeHandedOver, boolean todayOnly,
                                  String createdFrom, String createdTo) {
        List<Customer> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String orderBy = orderByClause(sortMode);
        StringBuilder where = new StringBuilder();
        List<String> args = new ArrayList<>();
        if (!includeHandedOver) where.append(NOT_HANDED_OVER_HERE);
        if (todayOnly) {
            if (where.length() > 0) where.append(" AND ");
            where.append(REGISTERED_TODAY_LOCAL);
        }
        if (createdFrom != null && createdTo != null) {
            if (where.length() > 0) where.append(" AND ");
            where.append(CREATED_LOCAL_DATE).append(" >= ? AND ")
                    .append(CREATED_LOCAL_DATE).append(" <= ?");
            args.add(createdFrom);
            args.add(createdTo);
        }
        String query = "SELECT c.*, " +
                "COALESCE(SUM(CASE WHEN t.type='JUAL' AND COALESCE(t.galon_ownership,'PINJAM')='PINJAM' THEN MAX(0, t.jumlah_galon - COALESCE(t.botol_qty,0)) ELSE 0 END),0) AS galon_keluar, " +
                "COALESCE(SUM(CASE WHEN t.type='KEMBALI' THEN t.jumlah_galon ELSE 0 END),0) AS galon_kembali, " +
                "COALESCE(SUM(CASE WHEN t.type='JUAL' THEN t.jumlah_galon ELSE 0 END),0) AS galon_total_ordered, " +
                "MIN(CASE WHEN t.type='JUAL' THEN t.tanggal END) AS first_jual, " +
                "COUNT(t._id) AS total_trx " +
                "FROM customers c " +
                "LEFT JOIN transactions t ON c._id = t.customer_id " +
                (where.length() > 0 ? "WHERE " + where + " " : "") +
                "GROUP BY c._id " +
                orderBy;
        Cursor cursor = db.rawQuery(query, args.isEmpty() ? null : args.toArray(new String[0]));
        while (cursor.moveToNext()) {
            list.add(cursorToCustomer(cursor));
        }
        cursor.close();
        return list;
    }

    public List<Customer> search(String keyword) {
        return search(keyword, SORT_NAME);
    }

    public List<Customer> search(String keyword, int sortMode) {
        return search(keyword, sortMode, false);
    }

    /** Pencarian untuk pencocokan identitas — lihat {@link #getAllForMatching()}. */
    public List<Customer> searchForMatching(String keyword) {
        return search(keyword, SORT_NAME, true);
    }

    /** Pencarian dibatasi pelanggan yang terdaftar hari ini (lokal) — mode marketing. */
    public List<Customer> searchRegisteredToday(String keyword, int sortMode) {
        return search(keyword, sortMode, false, true);
    }

    private List<Customer> search(String keyword, int sortMode, boolean includeHandedOver) {
        return search(keyword, sortMode, includeHandedOver, false);
    }

    private List<Customer> search(String keyword, int sortMode, boolean includeHandedOver,
                                  boolean todayOnly) {
        return search(keyword, sortMode, includeHandedOver, todayOnly, null, null);
    }

    private List<Customer> search(String keyword, int sortMode, boolean includeHandedOver,
                                  boolean todayOnly, String createdFrom, String createdTo) {
        List<Customer> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String orderBy = orderByClause(sortMode);
        String like = "%" + keyword + "%";
        List<String> args = new ArrayList<>();
        args.add(like);
        args.add(like);
        args.add(like);
        args.add(like);
        String phoneDigits = phoneSearchDigits(keyword);
        if (phoneDigits != null) {
            args.add("%" + phoneDigits + "%");
            args.add("%" + phoneDigits + "%");
        }
        String dateClause = "";
        if (createdFrom != null && createdTo != null) {
            dateClause = "AND " + CREATED_LOCAL_DATE + " >= ? AND " + CREATED_LOCAL_DATE + " <= ? ";
            args.add(createdFrom);
            args.add(createdTo);
        }
        String query = "SELECT c.*, " +
                "COALESCE(SUM(CASE WHEN t.type='JUAL' AND COALESCE(t.galon_ownership,'PINJAM')='PINJAM' THEN MAX(0, t.jumlah_galon - COALESCE(t.botol_qty,0)) ELSE 0 END),0) AS galon_keluar, " +
                "COALESCE(SUM(CASE WHEN t.type='KEMBALI' THEN t.jumlah_galon ELSE 0 END),0) AS galon_kembali, " +
                "COALESCE(SUM(CASE WHEN t.type='JUAL' THEN t.jumlah_galon ELSE 0 END),0) AS galon_total_ordered, " +
                "MIN(CASE WHEN t.type='JUAL' THEN t.tanggal END) AS first_jual, " +
                "COUNT(t._id) AS total_trx " +
                "FROM customers c " +
                "LEFT JOIN transactions t ON c._id = t.customer_id " +
                "WHERE (c.name LIKE ? OR c.phone LIKE ? OR c.address LIKE ? OR c." + DatabaseHelper.COL_PHONES + " LIKE ?" +
                (phoneDigits != null ? " OR " + sqlDigits("c." + DatabaseHelper.COL_PHONE) + " LIKE ?"
                        + " OR " + sqlDigits("c." + DatabaseHelper.COL_PHONES) + " LIKE ?" : "") + ") " +
                (includeHandedOver ? "" : "AND " + NOT_HANDED_OVER_HERE + " ") +
                (todayOnly ? "AND " + REGISTERED_TODAY_LOCAL + " " : "") +
                dateClause +
                "GROUP BY c._id " +
                orderBy;
        Cursor cursor = db.rawQuery(query, args.toArray(new String[0]));
        while (cursor.moveToNext()) {
            list.add(cursorToCustomer(cursor));
        }
        cursor.close();
        return list;
    }

    /** Total galon yang masih beredar di semua pelanggan */
    /**
     * "Galon Beredar" DEPOT (galon fisik yang sedang dipegang konsumen) — Σ saldo per pelanggan.
     *
     * <p>Memakai {@code srv_held + galon_pinjam_adjust}: saldo berjalan yang DIPAGARI DI 0 per
     * pelanggan, dihitung server lintas SEMUA perangkat (sama dengan "Galon Dipinjam" di detail
     * pelanggan, kartu web, dan {@code App\Support\GalonHeld}). JANGAN kembali ke
     * {@code Σ(JUAL) − Σ(KEMBALI)} atas tabel transaksi lokal — itu salah DUA kali:
     * <ol>
     *   <li>transaksi TIDAK branch-wide (tiap HP hanya menyimpan transaksinya sendiri + web), jadi
     *       angkanya beda-beda tiap perangkat padahal ini besaran depot;</li>
     *   <li>selisih mentah menyerap saldo NEGATIF pelanggan yang mengembalikan lebih banyak dari
     *       yang dipinjam, sehingga total depot ikut terpotong (di produksi: 521 vs 896 yang benar).</li>
     * </ol>
     * Baris pelanggan sendiri branch-wide, jadi hasilnya sama di semua perangkat — sama seperti
     * badge "Stok" di kartu ini yang memang sudah memakai angka server.
     */
    public int getTotalGalonBeredar() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        // Pelanggan yang diserahterimakan perangkat ini tetap dihitung: galonnya masih beredar di depot.
        Cursor cursor = db.rawQuery(
                "SELECT COALESCE(SUM(MAX(COALESCE(" + DatabaseHelper.COL_SRV_HELD + ",0) + "
                        + "COALESCE(" + DatabaseHelper.COL_GALON_PINJAM_ADJUST + ",0), 0)),0) "
                        + "FROM customers", null);
        int total = 0;
        if (cursor.moveToFirst()) {
            total = cursor.getInt(0);
        }
        cursor.close();
        return total;
    }

    /** Top customers by purchase count, for reports */
    public List<Customer> getTopCustomers(int limit) {
        List<Customer> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT c.*, " +
                "COALESCE(SUM(CASE WHEN t.type='JUAL' AND COALESCE(t.galon_ownership,'PINJAM')='PINJAM' THEN MAX(0, t.jumlah_galon - COALESCE(t.botol_qty,0)) ELSE 0 END),0) AS galon_keluar, " +
                "COALESCE(SUM(CASE WHEN t.type='KEMBALI' THEN t.jumlah_galon ELSE 0 END),0) AS galon_kembali, " +
                "COUNT(CASE WHEN t.type='JUAL' THEN 1 END) AS total_trx " +
                "FROM customers c " +
                "LEFT JOIN transactions t ON c._id = t.customer_id " +
                "WHERE " + NOT_HANDED_OVER_HERE + " " +
                "GROUP BY c._id " +
                "HAVING total_trx > 0 " +
                "ORDER BY galon_keluar DESC " +
                "LIMIT ?";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(limit)});
        while (cursor.moveToNext()) {
            list.add(cursorToCustomer(cursor));
        }
        cursor.close();
        return list;
    }

    /** Apakah SUDAH ada pelanggan dengan nomor ini — kanonik (peka +62/62/0/00 & pemisah) dan
     *  memeriksa nomor utama MAUPUN tambahan. Dulu: LIKE 8 digit terakhir pada skalar `phone` saja,
     *  jadi nomor tambahan pelanggan lain terimpor lagi sebagai pelanggan baru. */
    public boolean existsByPhone(String phone) {
        if (phone == null || phone.isEmpty()) return false;
        return findByPhoneCanonical(phone) != null;
    }

    /**
     * Return customers whose last JUAL transaction is older than `days` days ago,
     * ordered by longest-inactive first. Each Customer carries galonKeluar/galonKembali
     * and createdAt is overloaded with the last purchase date for convenience.
     *
     * <p>Isolated to customers ORIGINALLY REGISTERED on this device ({@code is_mine=1}) — Follow
     * Up is a per-perangkat task list (staf ini yang menindaklanjuti pelanggannya sendiri), tidak
     * seperti daftar Pelanggan yang branch-wide. Pelanggan dari perangkat/web lain tidak muncul di
     * sini walau tersinkron ke HP ini.
     */
    /** Kelonggaran setelah galon terakhir diperkirakan habis (prediksi order kembali). */
    public static final int FOLLOWUP_ALLOWANCE_DAYS = 1;
    /** Pagar atas prediksi — data aneh tak boleh menyembunyikan pelanggan berbulan-bulan. */
    public static final int FOLLOWUP_MAX_PREDICTED_DAYS = 90;

    /**
     * Ambang follow-up DINAMIS per pelanggan: masa PALING LAMA antara pengaturan fixed dan
     * prediksi order kembali dari rate konsumsinya + 1 hari kelonggaran:
     *   rate = total galon JUAL ÷ hari(first_jual → last_jual)  (rentang beli AKTIF — bukan
     *          first→sekarang, yang makin mengecil saat pelanggan absen → ambang memanjang terus),
     *   prediksi = galon HARI beli terakhir ÷ rate + 1 (dibulatkan ke atas, dipagari 90 hari).
     * Sekali beli (rentang 0) → belum ada rate → fixed. CERMIN App\Support\FollowUpDue di web —
     * jaga keduanya selaras.
     */
    public static int followUpThresholdDays(int fixedDays, double galonTotal,
                                            String firstJual, String lastJual, double lastQty) {
        if (galonTotal <= 0 || lastQty <= 0 || firstJual == null || lastJual == null) return fixedDays;
        long span = daysBetweenDates(firstJual, lastJual);
        if (span < 1) return fixedDays;
        double rate = galonTotal / span;
        if (rate <= 0) return fixedDays;
        int predicted = (int) Math.ceil(lastQty / rate) + FOLLOWUP_ALLOWANCE_DAYS;
        return Math.max(fixedDays, Math.min(predicted, FOLLOWUP_MAX_PREDICTED_DAYS));
    }

    /** Rate konsumsi galon/hari (total galon JUAL ÷ rentang beli aktif), 0 bila tak terukur. */
    public static double followUpDailyRate(double galonTotal, String firstJual, String lastJual) {
        if (galonTotal <= 0 || firstJual == null || lastJual == null) return 0;
        long span = daysBetweenDates(firstJual, lastJual);
        if (span < 1) return 0;
        return galonTotal / span;
    }

    /** Perkiraan tanggal ("yyyy-MM-dd") pelanggan seharusnya order lagi = hari beli terakhir +
     *  ⌈galon terakhir ÷ rate konsumsi⌉, atau null bila rate tak terukur. Cermin web (FollowUpDue). */
    public static String followUpReorderDay(double galonTotal, String firstJual, String lastJual, double lastQty) {
        double rate = followUpDailyRate(galonTotal, firstJual, lastJual);
        if (rate <= 0 || lastQty <= 0 || lastJual == null || lastJual.length() < 10) return null;
        int daysToEmpty = (int) Math.ceil(lastQty / rate);
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            java.util.Calendar cal = java.util.Calendar.getInstance();
            cal.setTime(f.parse(lastJual.substring(0, 10)));
            cal.add(java.util.Calendar.DAY_OF_MONTH, daysToEmpty);
            return f.format(cal.getTime());
        } catch (Exception e) {
            return null;
        }
    }

    /** Selisih hari (level tanggal) antara dua timestamp "yyyy-MM-dd…". 0 bila tak terparse. */
    private static long daysBetweenDates(String a, String b) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            java.util.Date da = f.parse(a.substring(0, 10));
            java.util.Date dz = f.parse(b.substring(0, 10));
            if (da == null || dz == null) return 0;
            return Math.abs(dz.getTime() - da.getTime()) / 86400000L;
        } catch (Exception e) {
            return 0;
        }
    }

    public List<Customer> getFollowUpCandidates(int days) {
        return getFollowUpCandidates(days, null);
    }

    /** "?,?,?" sebanyak {@code n} — dipakai klausa SQL IN(...) dgn jumlah argumen dinamis. */
    private static String placeholders(int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(i > 0 ? ",?" : "?");
        return sb.toString();
    }

    /** Semua nilai Kecamatan (hasil reverse-geocode server) yang punya minimal satu pelanggan —
     *  dipakai mengisi dialog filter "Wilayah Administratif" di CustomerListActivity. */
    public List<String> getDistinctKecamatan() { return distinctColumn(DatabaseHelper.COL_KECAMATAN); }

    /** Semua nilai Desa (hasil reverse-geocode server) yang punya minimal satu pelanggan. */
    public List<String> getDistinctDesa() { return distinctColumn(DatabaseHelper.COL_DESA); }

    private List<String> distinctColumn(String col) {
        List<String> out = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT DISTINCT " + col
                + " FROM " + DatabaseHelper.TABLE_CUSTOMERS
                + " WHERE " + col + " IS NOT NULL AND " + col + " <> '' AND " + NOT_HANDED_OVER_HERE
                + " ORDER BY " + col + " COLLATE NOCASE ASC", null);
        while (cursor.moveToNext()) out.add(cursor.getString(0));
        cursor.close();
        return out;
    }

    /** Semua label perangkat asal ({@code origin_label}) yang punya minimal satu pelanggan —
     *  dipakai mengisi dialog filter "Perangkat" di FollowUpActivity. Terurut alfabet. */
    public List<String> getDistinctCustomerOrigins() { return distinctColumn(DatabaseHelper.COL_ORIGIN_LABEL); }

    /** @param originLabels null/kosong = SEMUA asal perangkat (default); selain itu hanya
     *  pelanggan ber-{@code origin_label} salah satu dari set ini yang masuk daftar — dipakai
     *  filter checkbox "Perangkat" di FollowUpActivity (default semua tercentang = perilaku sama
     *  dengan tanpa filter). */
    public List<Customer> getFollowUpCandidates(int days, java.util.Set<String> originLabels) {
        List<Customer> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String cutoff = cutoffTimestamp(days);
        boolean filterOrigin = originLabels != null && !originLabels.isEmpty();
        // Filter by last_jual < cutoff (string compare works because tanggal is
        // stored in ISO "yyyy-MM-dd HH:mm:ss" format which is lexicographically
        // sortable). Avoids SQLite julianday() quirks across devices.
        // Exclude the special "Umum" walk-in customer — they have no phone
        // and shouldn't be followed up.
        String query = "SELECT c.*, " +
                "COALESCE(SUM(CASE WHEN t.type='JUAL' AND COALESCE(t.galon_ownership,'PINJAM')='PINJAM' THEN MAX(0, t.jumlah_galon - COALESCE(t.botol_qty,0)) ELSE 0 END),0) AS galon_keluar, " +
                "COALESCE(SUM(CASE WHEN t.type='KEMBALI' THEN t.jumlah_galon ELSE 0 END),0) AS galon_kembali, " +
                "COUNT(t._id) AS total_trx, " +
                "MAX(CASE WHEN t.type='JUAL' THEN t.tanggal END) AS last_jual, " +
                // Bahan ambang DINAMIS (prediksi konsumsi — lihat followUpThresholdDays):
                "COALESCE(SUM(CASE WHEN t.type='JUAL' THEN t.jumlah_galon ELSE 0 END),0) AS fu_galon_jual, " +
                "MIN(CASE WHEN t.type='JUAL' THEN t.tanggal END) AS fu_first_jual, " +
                "(SELECT COALESCE(SUM(t2.jumlah_galon),0) FROM transactions t2 " +
                "  WHERE t2.customer_id=c._id AND t2.type='JUAL' AND date(t2.tanggal) = " +
                "   (SELECT date(MAX(t3.tanggal)) FROM transactions t3 " +
                "     WHERE t3.customer_id=c._id AND t3.type='JUAL')) AS fu_last_qty " +
                "FROM customers c " +
                "LEFT JOIN transactions t ON c._id = t.customer_id " +
                // Follow Up itu cabang-luas (siapa pun staf boleh diingatkan follow up pelanggan mana
                // pun) — BUKAN filter "Hanya Pelanggan Saya" (is_mine, opsional di Daftar Pelanggan).
                // is_mine=1 HANYA true untuk pelanggan yang DIDAFTARKAN dari perangkat ini sendiri
                // (lihat SyncController::is_mine di server), jadi mensyaratkannya di sini membuat
                // daftar Follow Up kosong di HP mana pun yang jarang mendaftarkan pelanggan baru
                // (kurir, admin, HP baru diprovisioning) walau ada banyak pelanggan cabang yang
                // sudah lama tak beli.
                "WHERE c.name <> ? AND " + NOT_HANDED_OVER_HERE
                // Afiliasi reseller tak di-follow up depot (resellernya yang mengurus). Cermin
                // FollowUpList::base di server (halaman web, agen, WA Follow Up otomatis).
                + " AND (c." + DatabaseHelper.COL_LINKED_RESELLER_UUID + " IS NULL OR c."
                + DatabaseHelper.COL_LINKED_RESELLER_UUID + " = '')"
                + (filterOrigin ? " AND c." + DatabaseHelper.COL_ORIGIN_LABEL + " IN ("
                        + placeholders(originLabels.size()) + ")" : "") + " " +
                "GROUP BY c._id " +
                // Masuk daftar bila: (a) ditandai MANUAL dari web (terlepas riwayat beli), ATAU
                // (b) belum beli ≥ N hari — kecuali sudah di-"Remove", KECUALI beli lagi setelahnya.
                "HAVING c." + DatabaseHelper.COL_FOLLOWUP_MANUAL_AT + " IS NOT NULL " +
                "   OR (last_jual IS NOT NULL AND date(last_jual) < date(?) " +
                "       AND (c." + DatabaseHelper.COL_FOLLOWUP_EXCLUDED_AT + " IS NULL " +
                "            OR last_jual > c." + DatabaseHelper.COL_FOLLOWUP_EXCLUDED_AT + ")) " +
                // Entri manual di atas (terbaru dulu), lalu yang paling lama tidak beli.
                "ORDER BY (c." + DatabaseHelper.COL_FOLLOWUP_MANUAL_AT + " IS NULL), " +
                "         c." + DatabaseHelper.COL_FOLLOWUP_MANUAL_AT + " DESC, last_jual ASC";
        List<String> args = new ArrayList<>();
        args.add(UMUM_NAME);
        if (filterOrigin) args.addAll(originLabels);
        args.add(cutoff);
        Cursor cursor = db.rawQuery(query, args.toArray(new String[0]));
        while (cursor.moveToNext()) {
            // Ambang DINAMIS: HAVING di atas (aturan fixed) adalah SUPERSET-nya — pelanggan masuk
            // daftar hanya setelah melewati masa PALING LAMA antara fixed dan prediksi konsumsi.
            // Entri MANUAL tak terpengaruh (selalu tampil). Cermin filter web (FollowUpDue).
            int idxManual = cursor.getColumnIndex(DatabaseHelper.COL_FOLLOWUP_MANUAL_AT);
            boolean manual = idxManual >= 0 && !cursor.isNull(idxManual);
            int idxLast = cursor.getColumnIndex("last_jual");
            String lastJual = idxLast >= 0 ? cursor.getString(idxLast) : null;

            // Order terakhir EFEKTIF = paling baru antara transaksi LOKAL, srv_last_jual (order
            // terakhir lintas SEMUA perangkat menurut server) dan handed_over_at. WAJIB: transaksi
            // TIDAK branch-wide — HP ini tak menyimpan penjualan HP lain, jadi tanpa penggabungan ini
            // pelanggan yang barusan dilayani rekan tetap dianggap "lama tak beli" dan daftar Follow
            // Up jadi berbeda-beda tiap perangkat. Cermin Daftar Kunjungan (VisitListActivity).
            // Dibandingkan dalam MILIDETIK (bukan string): nilai server bisa berformat UTC-ISO
            // sedangkan tanggal lokal jam dinding perangkat — banding teks akan salah sehari.
            int idxSrvLj = cursor.getColumnIndex(DatabaseHelper.COL_SRV_LAST_JUAL);
            String srvLastJual = idxSrvLj >= 0 ? cursor.getString(idxSrvLj) : null;
            int idxHandedAt = cursor.getColumnIndex(DatabaseHelper.COL_HANDED_OVER_AT);
            String handedAt = idxHandedAt >= 0 ? cursor.getString(idxHandedAt) : null;
            long msLocal = parseMillisOrMin(lastJual);
            long msSrv = parseMillisOrMin(srvLastJual);
            long msHanded = parseMillisOrMin(handedAt);
            long msEff = Math.max(msLocal, Math.max(msSrv, msHanded));
            if (msEff > msLocal && msEff != Long.MIN_VALUE) {
                // DIFORMAT ULANG ke jam dinding perangkat — JANGAN oper string server apa adanya:
                // nilainya bisa UTC-ISO, sementara kartu ("Terakhir beli") & ambang memakai pola
                // lokal "yyyy-MM-dd HH:mm:ss" → tanggalnya bisa meleset sehari.
                lastJual = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                        .format(new java.util.Date(msEff));
            }
            // Sudah order (di perangkat MANA PUN) dalam N hari → bukan kandidat follow-up.
            if (!manual && msEff != Long.MIN_VALUE && msEff >= cutoffMillis(days)) {
                continue;
            }

            double galonTotal = cursor.getDouble(cursor.getColumnIndexOrThrow("fu_galon_jual"));
            String firstJual = cursor.getString(cursor.getColumnIndexOrThrow("fu_first_jual"));
            double lastQty = cursor.getDouble(cursor.getColumnIndexOrThrow("fu_last_qty"));
            if (!manual && lastJual != null && lastJual.length() >= 10) {
                int threshold = followUpThresholdDays(days, galonTotal, firstJual, lastJual, lastQty);
                if (threshold > days
                        && lastJual.substring(0, 10).compareTo(cutoffTimestamp(threshold)) >= 0) {
                    continue;   // galon terakhirnya diprediksi belum habis → belum waktunya follow-up
                }
            }
            Customer c = cursorToCustomer(cursor);
            if (idxLast >= 0) {
                c.setCreatedAt(lastJual); // overloaded: last purchase ts
            }
            // Info prediksi order kembali (dari konsumsi galon/hari) untuk ditampilkan di kartu.
            c.setFollowUpReorderDay(followUpReorderDay(galonTotal, firstJual, lastJual, lastQty));
            c.setFollowUpRate(followUpDailyRate(galonTotal, firstJual, lastJual));
            list.add(c);
        }
        cursor.close();
        return list;
    }

    /**
     * "Remove" pelanggan dari daftar Follow Up dengan alasan (wajib). Disimpan
     * sebagai timestamp + alasan; pelanggan otomatis muncul lagi kalau beli
     * setelah ini ({@link #getFollowUpCandidates}).
     */
    public void excludeFromFollowUp(long customerId, String reason) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        android.content.ContentValues v = new android.content.ContentValues();
        v.put(DatabaseHelper.COL_FOLLOWUP_EXCLUDED_AT,
                new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new java.util.Date()));
        v.put(DatabaseHelper.COL_FOLLOWUP_EXCLUDE_REASON, reason);
        // Follow-up MANUAL (ditandai dari dashboard) TIDAK dikontrol followup_excluded_at —
        // getFollowUpCandidates memasukkannya selama followup_manual_at terisi. Jadi saat
        // "Hapus", kosongkan juga flag manual + catatannya supaya benar-benar keluar dari
        // daftar, dan perubahan ini ter-sinkron balik ke dashboard (LWW edited_at).
        v.putNull(DatabaseHelper.COL_FOLLOWUP_MANUAL_AT);
        v.putNull(DatabaseHelper.COL_FOLLOWUP_NOTE);
        // syncUpdate: bumps edited_at + dirty so the exclusion shares across the branch.
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /**
     * Kosongkan photo_url (URL foto di server) supaya foto baru di-upload ulang.
     * Dipakai saat foto pelanggan diganti; MediaUploader jalan sebelum push, jadi
     * URL di dashboard tetap mutakhir. Baris sudah dirty dari update() sebelumnya.
     */
    public void clearPhotoUrl(long customerId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        android.content.ContentValues v = new android.content.ContentValues();
        v.put(DatabaseHelper.COL_PHOTO_URL, "");
        db.update(DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /** Update HANYA flag "komisi ke harga jual" (tanpa menyentuh field lain). */
    public void setKomisiAddToPrice(long customerId, boolean value) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        android.content.ContentValues v = new android.content.ContentValues();
        v.put(DatabaseHelper.COL_KOMISI_ADD_TO_PRICE, value ? 1 : 0);
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /** Tandai pelanggan baru saja di-follow-up (kirim pesan WA). */
    public void markFollowedUp(long customerId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        android.content.ContentValues v = new android.content.ContentValues();
        v.put(DatabaseHelper.COL_LAST_FOLLOWUP_AT,
                new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new java.util.Date()));
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v,
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /** Pelanggan yang di-follow-up pada tanggal {@code date} ("yyyy-MM-dd"). */
    public List<Customer> getFollowedUpOn(String date) {
        List<Customer> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(DatabaseHelper.TABLE_CUSTOMERS, null,
                "date(" + DatabaseHelper.COL_LAST_FOLLOWUP_AT + ")=?",
                new String[]{date}, null, null,
                DatabaseHelper.COL_NAME + " COLLATE NOCASE ASC");
        while (cursor.moveToNext()) list.add(cursorToCustomer(cursor));
        cursor.close();
        return list;
    }

    /** Count of customers needing follow-up. Delegates to {@link #getFollowUpCandidates} so the
     *  badge SELALU sama dengan isi daftar — termasuk ambang DINAMIS prediksi konsumsi yang
     *  disaring di Java (SQL COUNT terpisah akan drift begitu ada filter pasca-query). */
    public int countFollowUpCandidates(int days) {
        return getFollowUpCandidates(days).size();
    }

    /**
     * Return the cutoff as a DATE-only string "yyyy-MM-dd" (device local).
     * Follow-up uses {@code date(last_jual) < date(cutoff)} so a customer who
     * re-orders today (last_jual = today) is ALWAYS delisted — even if the
     * stored timestamp has a time component that would otherwise sort after a
     * datetime cutoff. Comparing dates avoids the edge case where last_jual and
     * cutoff fall on the same calendar day but differ by hours.
     */
    private String cutoffTimestamp(int days) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -days);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime());
    }

    /**
     * {@link #cutoffTimestamp} dalam MILIDETIK (awal hari batas, waktu perangkat) — dipakai
     * membandingkan order terakhir EFEKTIF (gabungan lokal + server) yang formatnya bisa
     * berbeda-beda (UTC-ISO vs jam dinding lokal), sehingga banding teks tak bisa dipakai.
     */
    private long cutoffMillis(int days) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -days);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    public int getTotalCustomers() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT COUNT(*) FROM customers WHERE " + NOT_HANDED_OVER_HERE, null);
        int count = 0;
        if (cursor.moveToFirst()) {
            count = cursor.getInt(0);
        }
        cursor.close();
        return count;
    }

    /** Jumlah pelanggan baru yang dibuat dalam rentang tanggal (inklusif). */
    public int getCountCreatedBetween(String startDate, String endDate) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT COUNT(*) FROM customers WHERE date(" + DatabaseHelper.COL_CREATED_AT
                        + ") >= ? AND date(" + DatabaseHelper.COL_CREATED_AT + ") <= ?",
                new String[]{startDate, endDate});
        int count = 0;
        if (cursor.moveToFirst()) {
            count = cursor.getInt(0);
        }
        cursor.close();
        return count;
    }

    /** Reserved name for walk-in / unnamed customers. */
    public static final String UMUM_NAME = "Umum";

    /**
     * Returns the special "Umum" walk-in customer, creating one if it
     * doesn't exist yet. Used when the cashier doesn't want to record
     * a specific customer (drop-in / no-name sale).
     */
    public Customer getOrCreateUmum() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT _id FROM customers WHERE name = ? LIMIT 1",
                new String[]{UMUM_NAME});
        long umumId = -1;
        if (cursor.moveToFirst()) {
            umumId = cursor.getLong(0);
        }
        cursor.close();
        if (umumId == -1) {
            Customer u = new Customer();
            u.setName(UMUM_NAME);
            u.setPhone("");
            u.setAddress("");
            u.setPhotoPath("");
            u.setLatitude(0);
            u.setLongitude(0);
            umumId = insert(u);
        }
        return getById(umumId);
    }

    // ==========================================================================
    // Hapus Duplikat — bahan untuk DuplicateMerge (peleburannya di server)
    // ==========================================================================

    /** Kunci grup dari nomor HP: 9 digit terakhir (samakan variasi awalan 0/62/+62).
     *  null = nomor kosong/terlalu pendek (tidak bisa di-dedupe). Package-visible: dipakai juga
     *  {@link CustomerGiftDao} untuk mencocokkan gift lintas salinan pelanggan (Salsa #1/#2). */
    static String phoneKey(String phone) {
        if (phone == null) return null;
        String d = phone.replaceAll("[^0-9]", "");
        if (d.length() < 7) return null;
        return d.length() > 9 ? d.substring(d.length() - 9) : d;
    }

    /** Semua pelanggan untuk {@link DuplicateMerge#plan}. {@code pushed} juga menuntut transaksi, hutang,
     *  cashback & gift-nya terkirim: baris yang tertinggal di salinan kalah hilang saat salinan itu dihapus. */
    public List<DuplicateMerge.Row> duplicateRows() {
        StringBuilder pending = new StringBuilder("c." + DatabaseHelper.COL_SYNCED + " = 1");
        for (String[] t : new String[][]{
                {DatabaseHelper.TABLE_TRANSACTIONS, DatabaseHelper.COL_CUSTOMER_ID},
                {DatabaseHelper.TABLE_CUSTOMER_DEBTS, DatabaseHelper.COL_DEBT_CUSTOMER_ID},
                {DatabaseHelper.TABLE_CUSTOMER_REFUNDS, DatabaseHelper.COL_CASHBACK_CUSTOMER_ID},
                {DatabaseHelper.TABLE_CUSTOMER_GIFTS, DatabaseHelper.COL_GIFT_CUSTOMER_ID}}) {
            pending.append(" AND c.").append(DatabaseHelper.COL_ID).append(" NOT IN (SELECT ").append(t[1])
                    .append(" FROM ").append(t[0]).append(" WHERE ").append(DatabaseHelper.COL_SYNCED)
                    .append(" = 0 AND ").append(t[1]).append(" IS NOT NULL)");
        }
        String q = "SELECT c." + DatabaseHelper.COL_ID + ", c." + DatabaseHelper.COL_SYNC_UUID
                + ", c." + DatabaseHelper.COL_NAME + ", c." + DatabaseHelper.COL_PHONE
                + ", c." + DatabaseHelper.COL_LATITUDE + ", c." + DatabaseHelper.COL_LONGITUDE
                + ", c." + DatabaseHelper.COL_PHOTO_PATH + ", c." + DatabaseHelper.COL_PHOTO_URL
                + ", COALESCE(t.n, 0), (" + pending + ") "
                + "FROM " + DatabaseHelper.TABLE_CUSTOMERS + " c "
                + "LEFT JOIN (SELECT " + DatabaseHelper.COL_CUSTOMER_ID + " AS cid, COUNT(*) AS n FROM "
                + DatabaseHelper.TABLE_TRANSACTIONS + " GROUP BY " + DatabaseHelper.COL_CUSTOMER_ID
                + ") t ON t.cid = c." + DatabaseHelper.COL_ID;
        List<DuplicateMerge.Row> rows = new ArrayList<>();
        try (Cursor c = dbHelper.getReadableDatabase().rawQuery(q, null)) {
            while (c.moveToNext()) {
                DuplicateMerge.Row r = new DuplicateMerge.Row();
                r.id = c.getLong(0);
                r.uuid = c.getString(1);
                r.name = c.getString(2);
                r.phone = c.getString(3);
                r.geo = c.getDouble(4) != 0 || c.getDouble(5) != 0;
                r.photo = hasText(c.getString(6)) || hasText(c.getString(7));
                r.trx = c.getInt(8);
                r.pushed = c.getInt(9) == 1;
                rows.add(r);
            }
        }
        return rows;
    }

    private static boolean hasText(String s) { return s != null && !s.trim().isEmpty(); }

    /** Lepas sufiks " #N" di akhir nama (kalau ada) + rapikan spasi → nama dasar.
     *  Mis. "AYU  LAUNDRY #2" dan "AYU LAUNDRY" sama-sama jadi "AYU LAUNDRY". */
    static String stripNameSuffix(String name) {
        if (name == null) return "";
        return name.replaceAll("\\s*#\\d+\\s*$", "").trim().replaceAll("\\s+", " ");
    }

    /**
     * Beri nomor pada pelanggan yang BERBAGI nama sama (mis. satu usaha dengan
     * beberapa nomor HP berbeda) menjadi "Nama #1", "Nama #2", … berurutan (urut id).
     * Nama unik dibiarkan apa adanya; "Umum" dilewati. Membandingkan nama dasar
     * (tanpa sufiks " #N") sehingga aman dijalankan berulang. Perubahan tersinkron
     * ke dashboard.
     *
     * @return jumlah pelanggan yang namanya diubah.
     */
    public int numberDuplicateNames() {
        return numberDuplicateNames(java.util.Collections.<Long>emptySet());
    }

    /** {@code skip} = id salinan yang sedang dilebur: belum hilang dari HP, jangan ikut dihitung. */
    public int numberDuplicateNames(java.util.Set<Long> skip) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();

        Map<String, List<Long>> idsByKey = new LinkedHashMap<>();
        Map<String, String> baseByKey = new HashMap<>();    // casing kanonik (id terkecil)
        Map<Long, String> currentName = new HashMap<>();
        Cursor c = db.query(DatabaseHelper.TABLE_CUSTOMERS,
                new String[]{DatabaseHelper.COL_ID, DatabaseHelper.COL_NAME},
                null, null, null, null, DatabaseHelper.COL_ID + " ASC");
        try {
            while (c.moveToNext()) {
                long id = c.getLong(0);
                String name = c.getString(1);
                if (skip.contains(id)) continue;
                if (name == null || UMUM_NAME.equalsIgnoreCase(name.trim())) continue;
                String base = stripNameSuffix(name);
                if (base.isEmpty()) continue;
                String key = base.toLowerCase(Locale.ROOT);
                List<Long> ids = idsByKey.get(key);
                if (ids == null) { ids = new ArrayList<>(); idsByKey.put(key, ids); }
                ids.add(id);
                if (!baseByKey.containsKey(key)) baseByKey.put(key, base);
                currentName.put(id, name);
            }
        } finally { c.close(); }

        int renamed = 0;
        db.beginTransaction();
        try {
            for (Map.Entry<String, List<Long>> e : idsByKey.entrySet()) {
                List<Long> ids = e.getValue();
                if (ids.size() < 2) continue;
                String base = baseByKey.get(e.getKey());
                for (int i = 0; i < ids.size(); i++) {
                    long id = ids.get(i);
                    String target = base + " #" + (i + 1);
                    if (!target.equals(currentName.get(id))) {
                        ContentValues v = new ContentValues();
                        v.put(DatabaseHelper.COL_NAME, target);
                        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMERS, v,
                                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(id)});
                        renamed++;
                    }
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return renamed;
    }

    /** Tulis harga khusus per produk sebagai JSON { product_uuid: harga }. Kosong/null = clear,
     *  ditulis "" (bukan NULL) supaya penghapusan harga khusus ikut terkirim — lihat {@link #clearable}. */
    private void putProductPrices(ContentValues values, Customer customer) {
        java.util.Map<String, Double> map = customer.getProductPrices();
        if (map == null || map.isEmpty()) {
            values.put(DatabaseHelper.COL_PRODUCT_PRICES, "");
            return;
        }
        try {
            org.json.JSONObject o = new org.json.JSONObject();
            for (java.util.Map.Entry<String, Double> e : map.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    o.put(e.getKey(), e.getValue().doubleValue());
                }
            }
            values.put(DatabaseHelper.COL_PRODUCT_PRICES, o.length() > 0 ? o.toString() : "");
        } catch (org.json.JSONException ex) {
            // Gagal menyusun JSON: biarkan nilai tersimpan apa adanya daripada menghapus harga khusus.
        }
    }

    /**
     * Tulis multi-lokasi sebagai JSON array [{name,lat,lng,wajib_ongkir}] (entri pertama = utama)
     * + mirror kompatibilitas: locations[0] → latitude/longitude/wajib_ongkir menimpa nilai
     * legacy yang sudah di-put pemanggil. SELALU menulis string — daftar null/kosong → literal
     * "[]" (BUKAN null): push sinkron meniadakan kolom null, jadi clear yang ditulis null tidak
     * pernah sampai ke server dan lokasi lama "hidup lagi" di perangkat lain. Baris sentinel
     * (0,0) (koordinat belum di-set) di-drop dan TIDAK pernah di-mirror ke latitude/longitude.
     */
    private void putLocations(ContentValues values, Customer customer) {
        org.json.JSONArray arr = new org.json.JSONArray();
        Customer.Location first = null;
        java.util.List<Customer.Location> list = customer.getLocations();
        if (list != null) {
            // Nama wajib UNIK per pelanggan (cermin gerbang Customer::saving di server): nama kosong →
            // nama default BEBAS berikutnya ("Kediaman", "Kediaman 2", …), bukan selalu "Kediaman", dan
            // kembaran yang lolos (form sudah memblokirnya) diberi akhiran angka yang sama dengan
            // server. Dihitung atas baris yang benar-benar ditulis.
            java.util.List<Customer.Location> kept = new ArrayList<>();
            java.util.List<String> keptNames = new ArrayList<>();
            for (Customer.Location l : list) {
                if (l == null || (l.lat == 0 && l.lng == 0)) continue; // (0,0) = belum ditandai
                kept.add(l);
                keptNames.add(l.name);
            }
            java.util.List<String> names = com.crowja.damiupos.util.LocationNames.unique(keptNames);
            for (int i = 0; i < kept.size(); i++) {
                Customer.Location l = kept.get(i);
                try {
                    org.json.JSONObject o = new org.json.JSONObject();
                    // Id stabil (cermin web) — dikunci ke nama berkas koleksi foto; tanpa ini,
                    // menambah/hapus baris lain akan menggeser foto yang sudah diunggah ke lokasi lain.
                    if (l.id != null && !l.id.trim().isEmpty()) o.put("id", l.id.trim());
                    o.put("name", names.get(i));
                    o.put("lat", l.lat);
                    o.put("lng", l.lng);
                    o.put("wajib_ongkir", l.wajibOngkir);
                    // Round-trip tarif ongkir per lokasi milik server (HP tak mengeditnya) — tanpa ini
                    // push edit pelanggan menghapus tarif tiap lokasinya di server.
                    if (l.ongkir != null && !l.ongkir.isNaN()) o.put("ongkir", l.ongkir.doubleValue());
                    // Harga per lokasi — SELALU dikirim (termasuk {} = sengaja dikosongkan) supaya
                    // server bisa membedakannya dari APK lama yang tak mengenal kunci ini.
                    org.json.JSONObject prices = new org.json.JSONObject();
                    if (l.prices != null) {
                        for (java.util.Map.Entry<String, Double> e : l.prices.entrySet()) {
                            if (e.getKey() != null && !e.getKey().trim().isEmpty() && e.getValue() != null
                                    && !e.getValue().isNaN() && e.getValue() >= 0) {
                                prices.put(e.getKey().trim(), e.getValue().doubleValue());
                            }
                        }
                    }
                    o.put("prices", prices);
                    if (l.completionNote != null) o.put("completion_note", l.completionNote);
                    // Round-trip foto per-lokasi apa adanya — kalau di-drop, edit pelanggan (web ATAU
                    // HP, keduanya bisa mengubah koleksi sekarang) akan menghapus foto lokasi saat
                    // push balik.
                    if (l.photo != null && !l.photo.trim().isEmpty()) {
                        o.put("photo", l.photo.trim());
                    }
                    if (l.photos != null && !l.photos.isEmpty()) {
                        org.json.JSONArray photos = new org.json.JSONArray();
                        for (String p : l.photos) {
                            if (p != null && !p.trim().isEmpty()) photos.put(p.trim());
                        }
                        if (photos.length() > 0) o.put("photos", photos);
                    }
                    arr.put(o);
                    if (first == null) first = l;
                } catch (org.json.JSONException ignored) { }
            }
        }
        values.put(DatabaseHelper.COL_LOCATIONS, arr.toString());
        if (first != null) {
            values.put(DatabaseHelper.COL_LATITUDE, first.lat);
            values.put(DatabaseHelper.COL_LONGITUDE, first.lng);
            values.put(DatabaseHelper.COL_WAJIB_ONGKIR, first.wajibOngkir ? 1 : 0);
        }
        // list kosong/null → nilai legacy dari model (sudah di-put pemanggil) dibiarkan.
    }

    /** Parse JSON array multi-lokasi → List&lt;Location&gt;. Null/kosong/invalid → null.
     *  Baris (0,0) di-drop (sentinel koordinat belum di-set); wajib_ongkir toleran
     *  boolean maupun angka 0/1 (format web). Nama dijamin UNIK, cermin Customer::locationsOrDefault
     *  di server: nama kosong → nama default BEBAS berikutnya ("Kediaman", "Kediaman 2", …) dan baris
     *  lama yang TERLANJUR kembar (dua "Kediaman", sebelum backfill server sampai ke HP ini) langsung
     *  terbaca "Kediaman" / "Kediaman 2" — sama persis dengan web, jadi form tak terblokir dan pemilih
     *  lokasi tak pernah menampilkan dua nama kembar. */
    public static java.util.List<Customer.Location> parseLocations(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            org.json.JSONArray arr = new org.json.JSONArray(json);
            java.util.List<Customer.Location> list = new ArrayList<>();
            java.util.List<String> rawNames = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                double lat = o.optDouble("lat", 0);
                double lng = o.optDouble("lng", 0);
                if (Double.isNaN(lat)) lat = 0;
                if (Double.isNaN(lng)) lng = 0;
                if (lat == 0 && lng == 0) continue;
                // isNull() dulu — optString() mengembalikan STRING "null" untuk JSON null.
                String name = o.isNull("name") ? "" : o.optString("name", "").trim();
                rawNames.add(name);   // dirapikan jadi unik setelah loop (butuh semua nama)
                boolean wajib = o.optBoolean("wajib_ongkir", false)
                        || o.optInt("wajib_ongkir", 0) != 0;
                Customer.Location loc = new Customer.Location(name, lat, lng, wajib);
                if (o.has("ongkir") && !o.isNull("ongkir")) {
                    double ongkir = o.optDouble("ongkir", Double.NaN);
                    if (!Double.isNaN(ongkir)) loc.ongkir = ongkir;
                }
                String id = o.isNull("id") ? "" : o.optString("id", "").trim();
                if (!id.isEmpty() && !"null".equalsIgnoreCase(id)) loc.id = id;
                if (!o.isNull("completion_note")) loc.completionNote = o.optString("completion_note", "").trim();
                // Harga per lokasi {product_uuid: harga}; nilai kosong/non-angka/negatif diabaikan
                // (= ikut harga pelanggan), cermin Customer::normalizePriceMap di server.
                org.json.JSONObject pricesObj = o.optJSONObject("prices");
                if (pricesObj != null) {
                    java.util.Iterator<String> keys = pricesObj.keys();
                    while (keys.hasNext()) {
                        String k = keys.next();
                        if (k == null || k.trim().isEmpty() || pricesObj.isNull(k)) continue;
                        double v = pricesObj.optDouble(k, Double.NaN);
                        if (!Double.isNaN(v) && v >= 0) loc.prices.put(k.trim(), v);
                    }
                }
                // optString() mengembalikan STRING "null" untuk JSON null (jebakan org.json) — nilai
                // itu ikut terdorong balik ke server sebagai {"photo":"null"}, membuat web memasang
                // tag "Foto" tanpa foto DAN memblokir fallback ke foto pelanggan. isNull() dulu.
                String photo = o.isNull("photo") ? "" : o.optString("photo", "").trim();
                if (!photo.isEmpty() && !"null".equalsIgnoreCase(photo)) loc.photo = photo;
                // Koleksi foto (maks 5, diunggah lewat web) — 'photos' menang; 'photo' tunggal
                // legacy jadi fallback satu-elemen bila koleksi belum ada (baris lama/HP versi lama).
                org.json.JSONArray photosArr = o.optJSONArray("photos");
                if (photosArr != null) {
                    for (int j = 0; j < photosArr.length() && loc.photos.size() < 5; j++) {
                        String p = photosArr.isNull(j) ? "" : photosArr.optString(j, "").trim();
                        if (!p.isEmpty() && !"null".equalsIgnoreCase(p)) loc.photos.add(p);
                    }
                }
                if (loc.photos.isEmpty() && loc.photo != null) loc.photos.add(loc.photo);
                list.add(loc);
            }
            java.util.List<String> names = com.crowja.damiupos.util.LocationNames.unique(rawNames);
            for (int i = 0; i < list.size(); i++) list.get(i).name = names.get(i);
            return list.isEmpty() ? null : list;
        } catch (org.json.JSONException e) {
            return null;
        }
    }

    /** Serialize daftar NOMOR HP → JSON array (dedup by nomor kanonik, urutan dijaga) + CERMIN
     *  skalar `phone` = nomor UTAMA (phones[0]). Model tak menyetel phones (null) → biarkan skalar
     *  `phone` dari pemanggil (back-compat jalur simpan lama). Daftar kosong → "[]" (bukan null)
     *  supaya penghapusan ikut tersinkron (push meniadakan kolom null). */
    private void putPhones(ContentValues values, Customer customer) {
        java.util.List<String> list = customer.getPhones();
        if (list == null) {
            return;   // jalur lama hanya set `phone` skalar → jangan sentuh
        }
        org.json.JSONArray arr = new org.json.JSONArray();
        String primary = null;
        java.util.LinkedHashSet<String> seen = new java.util.LinkedHashSet<>();
        for (String p : list) {
            if (p == null) continue;
            String t = p.trim();
            if (t.isEmpty()) continue;
            String k = canonicalPhone(t);
            if (k.isEmpty()) k = t;
            if (seen.contains(k)) continue;
            seen.add(k);
            arr.put(t);
            if (primary == null) primary = t;
        }
        values.put(DatabaseHelper.COL_PHONES, arr.toString());
        // Cermin nomor utama. Daftar KOSONG → "" (bukan null): push meniadakan kolom null, jadi null
        // akan bikin penghapusan nomor tak terkirim ke server + nomor lama "bangkit" saat pull ulang.
        values.put(DatabaseHelper.COL_PHONE, primary != null ? primary : "");
    }

    /** Parse JSON array NOMOR HP → List&lt;String&gt;. Null/kosong/invalid → null. */
    public static java.util.List<String> parsePhones(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            org.json.JSONArray arr = new org.json.JSONArray(json);
            java.util.List<String> list = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "").trim();
                if (!s.isEmpty()) list.add(s);
            }
            return list.isEmpty() ? null : list;
        } catch (org.json.JSONException e) {
            return null;
        }
    }

    /** Parse JSON { product_uuid: harga } → Map. Null/kosong/invalid → null. */
    private static java.util.Map<String, Double> parseProductPrices(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            org.json.JSONObject o = new org.json.JSONObject(json);
            java.util.Map<String, Double> map = new java.util.HashMap<>();
            java.util.Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                if (!o.isNull(k)) map.put(k, o.optDouble(k));
            }
            return map.isEmpty() ? null : map;
        } catch (org.json.JSONException e) {
            return null;
        }
    }

    private Customer cursorToCustomer(Cursor cursor) {
        Customer c = new Customer();
        c.setId(cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_ID)));
        c.setName(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_NAME)));
        c.setPhone(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_PHONE)));
        // Multi-nomor (getColumnIndex, bukan OrThrow: tak semua query select kolom ini). Null → model
        // sintesis [phone] via getPhonesOrDefault.
        int idxPhones = cursor.getColumnIndex(DatabaseHelper.COL_PHONES);
        if (idxPhones >= 0 && !cursor.isNull(idxPhones)) c.setPhones(parsePhones(cursor.getString(idxPhones)));
        c.setAddress(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_ADDRESS)));
        int idxOrderNote = cursor.getColumnIndex(DatabaseHelper.COL_ORDER_NOTE);
        if (idxOrderNote >= 0 && !cursor.isNull(idxOrderNote)) c.setOrderNote(cursor.getString(idxOrderNote));
        c.setPhotoPath(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_PHOTO_PATH)));
        c.setLatitude(cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_LATITUDE)));
        c.setLongitude(cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_LONGITUDE)));
        c.setCreatedAt(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_CREATED_AT)));
        // Kolom agregat (galon_keluar/kembali/total_trx) hanya ada di query yang
        // menghitungnya (getAll/getResellers). Query polos seperti getFollowedUpOn
        // (SELECT *) tidak punya — baca dengan guard supaya tidak crash.
        int idxKeluar = cursor.getColumnIndex("galon_keluar");
        if (idxKeluar >= 0) c.setGalonKeluar(cursor.getInt(idxKeluar));
        int idxKembali = cursor.getColumnIndex("galon_kembali");
        if (idxKembali >= 0) c.setGalonKembali(cursor.getInt(idxKembali));
        int idxTotalTrx = cursor.getColumnIndex("total_trx");
        if (idxTotalTrx >= 0) c.setTotalTransaksi(cursor.getInt(idxTotalTrx));
        int idxTotalOrdered = cursor.getColumnIndex("galon_total_ordered");
        if (idxTotalOrdered >= 0) c.setGalonTotalOrdered(cursor.getInt(idxTotalOrdered));
        int idxFirstJual = cursor.getColumnIndex("first_jual");
        if (idxFirstJual >= 0 && !cursor.isNull(idxFirstJual)) {
            c.setFirstOrderDate(cursor.getString(idxFirstJual));
        }
        int idxPhotoUrl = cursor.getColumnIndex(DatabaseHelper.COL_PHOTO_URL);
        if (idxPhotoUrl >= 0 && !cursor.isNull(idxPhotoUrl)) {
            c.setPhotoUrl(cursor.getString(idxPhotoUrl));
        }
        // Agregat server lintas-perangkat (pull-only) + label perangkat asal.
        int idxSrvTrx = cursor.getColumnIndex(DatabaseHelper.COL_SRV_TRX);
        if (idxSrvTrx >= 0) c.setSrvTrx(cursor.getInt(idxSrvTrx));
        int idxSrvOrd = cursor.getColumnIndex(DatabaseHelper.COL_SRV_ORDERED);
        if (idxSrvOrd >= 0) c.setSrvOrdered(cursor.getInt(idxSrvOrd));
        int idxSrvBor = cursor.getColumnIndex(DatabaseHelper.COL_SRV_BORROWED);
        if (idxSrvBor >= 0) c.setSrvBorrowed(cursor.getInt(idxSrvBor));
        int idxSrvKmb = cursor.getColumnIndex(DatabaseHelper.COL_SRV_KEMBALI);
        if (idxSrvKmb >= 0) c.setSrvKembali(cursor.getInt(idxSrvKmb));
        int idxSrvHeld = cursor.getColumnIndex(DatabaseHelper.COL_SRV_HELD);
        if (idxSrvHeld >= 0) c.setSrvHeld(cursor.getInt(idxSrvHeld));
        int idxSrvFj = cursor.getColumnIndex(DatabaseHelper.COL_SRV_FIRST_JUAL);
        if (idxSrvFj >= 0 && !cursor.isNull(idxSrvFj)) c.setSrvFirstJual(cursor.getString(idxSrvFj));
        int idxOrigin = cursor.getColumnIndex(DatabaseHelper.COL_ORIGIN_LABEL);
        if (idxOrigin >= 0 && !cursor.isNull(idxOrigin)) c.setOriginLabel(cursor.getString(idxOrigin));
        int idxQuickOrder = cursor.getColumnIndex(DatabaseHelper.COL_QUICK_ORDER_LINK);
        if (idxQuickOrder >= 0 && !cursor.isNull(idxQuickOrder)) c.setQuickOrderLink(cursor.getString(idxQuickOrder));
        int idxDesa = cursor.getColumnIndex(DatabaseHelper.COL_DESA);
        if (idxDesa >= 0 && !cursor.isNull(idxDesa)) c.setDesa(cursor.getString(idxDesa));
        int idxKecamatan = cursor.getColumnIndex(DatabaseHelper.COL_KECAMATAN);
        if (idxKecamatan >= 0 && !cursor.isNull(idxKecamatan)) c.setKecamatan(cursor.getString(idxKecamatan));
        int idxSrvSaldo = cursor.getColumnIndex(DatabaseHelper.COL_SRV_SALDO);
        if (idxSrvSaldo >= 0) c.setSrvSaldo(cursor.getDouble(idxSrvSaldo));
        int idxSrvPromo = cursor.getColumnIndex(DatabaseHelper.COL_SRV_PROMO_GALON);
        if (idxSrvPromo >= 0) c.setSrvPromoGalon(cursor.getInt(idxSrvPromo));
        int idxSrvPromoPulled = cursor.getColumnIndex(DatabaseHelper.COL_SRV_PROMO_PULLED);
        if (idxSrvPromoPulled >= 0) c.setSrvPromoPulled(cursor.getInt(idxSrvPromoPulled));
        int idxReseller = cursor.getColumnIndex(DatabaseHelper.COL_IS_RESELLER);
        if (idxReseller >= 0) c.setReseller(cursor.getInt(idxReseller) == 1);
        // Kolom v75 — defensif (getColumnIndex, bukan OrThrow): perangkat yang belum upgrade DB /
        // query lama tanpa kolom ini tak boleh crash.
        int idxBonusEnabled = cursor.getColumnIndex(DatabaseHelper.COL_CUST_BONUS_ENABLED);
        if (idxBonusEnabled >= 0) c.setBonusEnabled(cursor.getInt(idxBonusEnabled) == 1);
        int idxWajibOngkir = cursor.getColumnIndex(DatabaseHelper.COL_WAJIB_ONGKIR);
        if (idxWajibOngkir >= 0) c.setWajibOngkir(cursor.getInt(idxWajibOngkir) == 1);
        int idxSince = cursor.getColumnIndex(DatabaseHelper.COL_RESELLER_SINCE);
        if (idxSince >= 0 && !cursor.isNull(idxSince)) {
            c.setResellerSince(cursor.getString(idxSince));
        }
        int idxAddPrice = cursor.getColumnIndex(DatabaseHelper.COL_KOMISI_ADD_TO_PRICE);
        if (idxAddPrice >= 0) c.setKomisiAddToPrice(cursor.getInt(idxAddPrice) == 1);
        int idxLinkedR = cursor.getColumnIndex(DatabaseHelper.COL_LINKED_RESELLER_UUID);
        if (idxLinkedR >= 0 && !cursor.isNull(idxLinkedR)) {
            String linked = cursor.getString(idxLinkedR);
            // "" = tautan dilepas (ditulis begitu agar ikut terkirim) → sama dengan tak tertaut.
            c.setLinkedResellerUuid(linked == null || linked.trim().isEmpty() ? null : linked);
        }
        int idxByAgent = cursor.getColumnIndex(DatabaseHelper.COL_DELIVERED_BY_AGENT);
        if (idxByAgent >= 0 && !cursor.isNull(idxByAgent)) c.setDeliveredByAgent(cursor.getInt(idxByAgent) == 1);
        int idxAssignDev = cursor.getColumnIndex(DatabaseHelper.COL_CUST_ASSIGN_DEVICE);
        if (idxAssignDev >= 0 && !cursor.isNull(idxAssignDev)) c.setAssignedDeviceUuid(cursor.getString(idxAssignDev));
        int idxPinjamAdj = cursor.getColumnIndex(DatabaseHelper.COL_GALON_PINJAM_ADJUST);
        if (idxPinjamAdj >= 0 && !cursor.isNull(idxPinjamAdj)) c.setGalonPinjamAdjust(cursor.getInt(idxPinjamAdj));
        int idxMine = cursor.getColumnIndex(DatabaseHelper.COL_IS_MINE);
        c.setMine(idxMine < 0 || cursor.isNull(idxMine) || cursor.getInt(idxMine) == 1);
        int idxPrices = cursor.getColumnIndex(DatabaseHelper.COL_PRODUCT_PRICES);
        if (idxPrices >= 0 && !cursor.isNull(idxPrices)) {
            c.setProductPrices(parseProductPrices(cursor.getString(idxPrices)));
        }
        int idxAffPrices = cursor.getColumnIndex(DatabaseHelper.COL_AFFILIATE_PRICES);
        if (idxAffPrices >= 0 && !cursor.isNull(idxAffPrices)) {
            c.setAffiliatePrices(parseProductPrices(cursor.getString(idxAffPrices)));
        }
        int idxKomisi = cursor.getColumnIndex("komisi_galon");
        if (idxKomisi >= 0) c.setKomisiGalon(cursor.getInt(idxKomisi));
        int idxNote = cursor.getColumnIndex(DatabaseHelper.COL_FOLLOWUP_NOTE);
        if (idxNote >= 0 && !cursor.isNull(idxNote)) c.setFollowupNote(cursor.getString(idxNote));
        int idxLastFu = cursor.getColumnIndex(DatabaseHelper.COL_LAST_FOLLOWUP_AT);
        if (idxLastFu >= 0 && !cursor.isNull(idxLastFu)) c.setLastFollowupAt(cursor.getString(idxLastFu));
        int idxManualFu = cursor.getColumnIndex(DatabaseHelper.COL_FOLLOWUP_MANUAL_AT);
        if (idxManualFu >= 0 && !cursor.isNull(idxManualFu)) c.setFollowupManualAt(cursor.getString(idxManualFu));
        int idxHanded = cursor.getColumnIndex(DatabaseHelper.COL_HANDED_OVER_AT);
        if (idxHanded >= 0 && !cursor.isNull(idxHanded)) c.setHandedOverAt(cursor.getString(idxHanded));
        // Daftar Kunjungan: order terakhir lintas perangkat (server) + lokal + tanda dikunjungi
        // + pencatat. Semua dibaca dengan guard — hanya query tertentu yang memuatnya.
        int idxSrvLj = cursor.getColumnIndex(DatabaseHelper.COL_SRV_LAST_JUAL);
        if (idxSrvLj >= 0 && !cursor.isNull(idxSrvLj)) c.setSrvLastJual(cursor.getString(idxSrvLj));
        int idxLocalLj = cursor.getColumnIndex("local_last_jual");
        if (idxLocalLj >= 0 && !cursor.isNull(idxLocalLj)) c.setLocalLastJual(cursor.getString(idxLocalLj));
        int idxVisited = cursor.getColumnIndex(DatabaseHelper.COL_VISITED_AT);
        if (idxVisited >= 0 && !cursor.isNull(idxVisited)) c.setVisitedAt(cursor.getString(idxVisited));
        int idxCreatedBy = cursor.getColumnIndex(DatabaseHelper.COL_CUST_CREATED_BY);
        if (idxCreatedBy >= 0 && !cursor.isNull(idxCreatedBy)) c.setCreatedByName(cursor.getString(idxCreatedBy));
        // "Tandai Bermasalah": kolom issue_* (guard — hanya query SELECT c.* yang memuatnya).
        int idxIsFlags = cursor.getColumnIndex(DatabaseHelper.COL_ISSUE_FLAGS);
        if (idxIsFlags >= 0 && !cursor.isNull(idxIsFlags)) c.setIssueFlags(cursor.getString(idxIsFlags));
        int idxIsNote = cursor.getColumnIndex(DatabaseHelper.COL_ISSUE_NOTE);
        if (idxIsNote >= 0 && !cursor.isNull(idxIsNote)) c.setIssueNote(cursor.getString(idxIsNote));
        int idxIsRepAt = cursor.getColumnIndex(DatabaseHelper.COL_ISSUE_REPORTED_AT);
        if (idxIsRepAt >= 0 && !cursor.isNull(idxIsRepAt)) c.setIssueReportedAt(cursor.getString(idxIsRepAt));
        int idxIsRepBy = cursor.getColumnIndex(DatabaseHelper.COL_ISSUE_REPORTED_BY);
        if (idxIsRepBy >= 0 && !cursor.isNull(idxIsRepBy)) c.setIssueReportedBy(cursor.getString(idxIsRepBy));
        int idxIsResAt = cursor.getColumnIndex(DatabaseHelper.COL_ISSUE_RESOLVED_AT);
        if (idxIsResAt >= 0 && !cursor.isNull(idxIsResAt)) c.setIssueResolvedAt(cursor.getString(idxIsResAt));
        // Pelanggan Prioritas: kolom priority_* (guard — hanya query SELECT c.* yang memuatnya).
        int idxPrAt = cursor.getColumnIndex(DatabaseHelper.COL_PRIORITY_AT);
        if (idxPrAt >= 0 && !cursor.isNull(idxPrAt)) c.setPriorityAt(cursor.getString(idxPrAt));
        int idxPrReason = cursor.getColumnIndex(DatabaseHelper.COL_PRIORITY_REASON);
        if (idxPrReason >= 0 && !cursor.isNull(idxPrReason)) c.setPriorityReason(cursor.getString(idxPrReason));
        int idxPrBy = cursor.getColumnIndex(DatabaseHelper.COL_PRIORITY_BY);
        if (idxPrBy >= 0 && !cursor.isNull(idxPrBy)) c.setPriorityBy(cursor.getString(idxPrBy));
        int idxPrCleared = cursor.getColumnIndex(DatabaseHelper.COL_PRIORITY_CLEARED_AT);
        if (idxPrCleared >= 0 && !cursor.isNull(idxPrCleared)) c.setPriorityClearedAt(cursor.getString(idxPrCleared));
        int idxDynPr = cursor.getColumnIndex(DatabaseHelper.COL_DYNAMIC_PRIORITIES);
        if (idxDynPr >= 0 && !cursor.isNull(idxDynPr)) c.setDynamicPriorities(cursor.getString(idxDynPr));
        // Kunjungi Urgent: kolom visit_urgent_* (guard sama — hanya query SELECT c.* yang memuatnya).
        int idxVuAt = cursor.getColumnIndex(DatabaseHelper.COL_VISIT_URGENT_AT);
        if (idxVuAt >= 0 && !cursor.isNull(idxVuAt)) c.setVisitUrgentAt(cursor.getString(idxVuAt));
        int idxVuBy = cursor.getColumnIndex(DatabaseHelper.COL_VISIT_URGENT_BY);
        if (idxVuBy >= 0 && !cursor.isNull(idxVuBy)) c.setVisitUrgentBy(cursor.getString(idxVuBy));
        int idxVuDone = cursor.getColumnIndex(DatabaseHelper.COL_VISIT_URGENT_DONE_AT);
        if (idxVuDone >= 0 && !cursor.isNull(idxVuDone)) c.setVisitUrgentDoneAt(cursor.getString(idxVuDone));
        // Multi-lokasi + lazy synthesis (hanya di MODEL, tidak dipersist pembaca): baris legacy
        // tanpa kolom locations tapi punya koordinat → satu entri "Kediaman" membawa flag
        // wajib ongkir legacy, supaya semua pemakai cukup melihat getLocations().
        java.util.List<Customer.Location> locs = null;
        int idxLocs = cursor.getColumnIndex(DatabaseHelper.COL_LOCATIONS);
        // Kolom TERISI (termasuk "[]") ≠ kolom NULL: "[]" = daftar SENGAJA dikosongkan — jangan
        // disintesis ulang dari mirror lat/lng yang bisa basi (mis. hasil "Gabung Pelanggan" web
        // yang menyalin koordinat tanpa menyentuh locations); kalau tidak, HP menampilkan lokasi
        // hantu lalu mem-push-nya balik saat pelanggan diedit. Sintesis "Kediaman" hanya untuk
        // baris legacy yang kolomnya benar-benar NULL (cermin gerbang `locations === null` di web).
        boolean locsColPresent = idxLocs >= 0 && !cursor.isNull(idxLocs);
        if (locsColPresent) {
            locs = parseLocations(cursor.getString(idxLocs));
        }
        if (!locsColPresent && (locs == null || locs.isEmpty()) && c.hasCoordinates()) {
            locs = new ArrayList<>();
            locs.add(new Customer.Location(Customer.DEFAULT_LOCATION_NAME,
                    c.getLatitude(), c.getLongitude(), c.isWajibOngkir()));
        }
        if (locs != null) c.setLocations(locs);
        return c;
    }

    /**
     * Semua reseller beserta {@code komisi_galon} = total galon JUAL sejak
     * {@code reseller_since}. Saldo komisi rupiah dihitung caller:
     * komisi_galon × rate − total pencairan (lihat ResellerWithdrawalDao).
     */
    /** sync_uuid pelanggan (identitas lintas-perangkat) untuk id lokal — dipakai menyimpan tautan reseller. */
    public String getSyncUuidById(long id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.query(DatabaseHelper.TABLE_CUSTOMERS, new String[]{DatabaseHelper.COL_SYNC_UUID},
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(id)}, null, null, null);
        String uuid = (c.moveToFirst() && !c.isNull(0)) ? c.getString(0) : null;
        c.close();
        return uuid;
    }

    /** sync_uuid banyak pelanggan sekaligus (id lokal → uuid; yang tak ada / tanpa uuid tak dimuat) —
     *  satu kueri per 500 id, bukan satu per baris (dialog Broadcast WA Masalah). */
    public Map<Long, String> getSyncUuidsByIds(java.util.Collection<Long> ids) {
        Map<Long, String> out = new HashMap<>();
        if (ids == null || ids.isEmpty()) return out;
        List<Long> list = new ArrayList<>(new java.util.LinkedHashSet<>(ids));
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        for (int i = 0; i < list.size(); i += 500) {
            List<Long> chunk = list.subList(i, Math.min(list.size(), i + 500));
            StringBuilder ph = new StringBuilder();
            String[] args = new String[chunk.size()];
            for (int j = 0; j < chunk.size(); j++) {
                if (j > 0) ph.append(',');
                ph.append('?');
                args[j] = String.valueOf(chunk.get(j));
            }
            Cursor c = db.query(DatabaseHelper.TABLE_CUSTOMERS, new String[]{DatabaseHelper.COL_ID, DatabaseHelper.COL_SYNC_UUID},
                    DatabaseHelper.COL_ID + " IN (" + ph + ")", args, null, null, null);
            try {
                while (c.moveToNext()) {
                    if (!c.isNull(1)) out.put(c.getLong(0), c.getString(1));
                }
            } finally {
                c.close();
            }
        }
        return out;
    }

    /** id lokal pelanggan untuk sebuah sync_uuid (resolusi tautan reseller → afiliasi). -1 bila tak ada. */
    public long getIdBySyncUuid(String uuid) {
        if (uuid == null || uuid.isEmpty()) return -1;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.query(DatabaseHelper.TABLE_CUSTOMERS, new String[]{DatabaseHelper.COL_ID},
                DatabaseHelper.COL_SYNC_UUID + "=?", new String[]{uuid}, null, null, null);
        long id = c.moveToFirst() ? c.getLong(0) : -1;
        c.close();
        return id;
    }

    /** Nama pelanggan/reseller untuk sebuah sync_uuid (resolusi tautan reseller → tampilan).
     *  null bila tak ada padanan (mis. reseller belum tersinkron ke perangkat ini). */
    public String nameBySyncUuid(String uuid) {
        if (uuid == null || uuid.isEmpty()) return null;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.query(DatabaseHelper.TABLE_CUSTOMERS, new String[]{DatabaseHelper.COL_NAME},
                DatabaseHelper.COL_SYNC_UUID + "=?", new String[]{uuid}, null, null, null, "1");
        String name = (c.moveToFirst() && !c.isNull(0)) ? c.getString(0) : null;
        c.close();
        return name;
    }

    public List<Customer> getResellers() {
        List<Customer> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT c.*, " +
                "COALESCE(SUM(CASE WHEN t.type='JUAL' AND COALESCE(t.galon_ownership,'PINJAM')='PINJAM' THEN MAX(0, t.jumlah_galon - COALESCE(t.botol_qty,0)) ELSE 0 END),0) AS galon_keluar, " +
                "COALESCE(SUM(CASE WHEN t.type='KEMBALI' THEN t.jumlah_galon ELSE 0 END),0) AS galon_kembali, " +
                "COUNT(t._id) AS total_trx, " +
                // Galon basis komisi: transaksi JUAL yg di-afiliasikan ke reseller
                // ini (reseller_id) maupun pembelian langsung tanpa afiliasi
                // (customer_id). Subquery agar tidak terikat join customer_id.
                // 🍶 Galon AIR saja — pesanan botol saja tak menghasilkan komisi (bukan air minum).
                "COALESCE((SELECT SUM(" + TransactionDao.waterGalonSql("t2") + ") " +
                "    FROM " + DatabaseHelper.TABLE_TRANSACTIONS + " t2 " +
                "    WHERE t2." + DatabaseHelper.COL_TYPE + "='JUAL' " +
                "      AND (t2." + DatabaseHelper.COL_TRX_RESELLER_ID + " = c._id " +
                "           OR (t2." + DatabaseHelper.COL_CUSTOMER_ID + " = c._id " +
                "               AND COALESCE(t2." + DatabaseHelper.COL_TRX_RESELLER_ID + ",0)=0)) " +
                "      AND (c." + DatabaseHelper.COL_RESELLER_SINCE + " IS NULL " +
                "           OR t2." + DatabaseHelper.COL_TANGGAL + " >= c." + DatabaseHelper.COL_RESELLER_SINCE + ") " +
                "      AND COALESCE(t2." + DatabaseHelper.COL_CATATAN + ",'') NOT LIKE '%[JUAL BOTOL KOSONG]%'" +
                "),0) AS komisi_galon " +
                "FROM customers c " +
                "LEFT JOIN transactions t ON c._id = t.customer_id " +
                "WHERE c." + DatabaseHelper.COL_IS_RESELLER + " = 1 " +
                "AND " + NOT_HANDED_OVER_HERE + " " +
                "GROUP BY c._id " +
                "ORDER BY komisi_galon DESC, c.name ASC";
        Cursor cursor = db.rawQuery(query, null);
        while (cursor.moveToNext()) {
            list.add(cursorToCustomer(cursor));
        }
        cursor.close();
        return list;
    }

    // ----------------------------------------------------------- Pelanggan Promosi

    /** Satu baris layar "Pelanggan Promosi": pelanggan baru yang diberi galon GRATIS pada hari
     *  daftarnya (akuisisi tercatat DI PERANGKAT INI), plus tanggal PEMBELIAN pertamanya. */
    public static class PromoRow {
        public long id;
        public String uuid;        // sync_uuid — dibutuhkan untuk memanggil endpoint /intro-wa (branch-wide)
        public String name;
        public String phone;
        public String promoDay;    // "yyyy-MM-dd" — kapan promosi diberikan
        public int galon;          // galon gratis yang diberikan
        public String repeatDay;   // "yyyy-MM-dd" ORDER KEMBALI (hari > akuisisi), null = belum
        public int days;           // jeda hari akuisisi → order kembali (hanya valid bila repeatDay != null)
        public boolean paidAtAcq;  // akuisisi BERBAYAR yang beli di hari akuisisi tapi belum order kembali
        public boolean introWaSent; // "Kirim WA Perkenalan" pernah dikirim (server-authoritative)
    }

    /**
     * Kohort promo galon gratis perangkat ini: pelanggan dengan JUAL Rp 0 pada hari daftarnya
     * (transaksi akuisisi ada di DB lokal — otomatis hanya pelanggan yang diakuisisi di sini),
     * promo dalam [startDay..endDay] ("yyyy-MM-dd"; null = tanpa batas). Konversi = pembelian
     * berbayar pertama di hari lebih baru: pakai agg server ({@code srv_first_paid}, lintas
     * perangkat — pembelian biasanya terjadi di HP depot) DAN fallback transaksi berbayar lokal,
     * diambil yang paling awal. Pelanggan yang sudah diserahterimakan ("Sudah Order Ulang")
     * TETAP tampil — layar ini justru memantau keberhasilan konversinya. Pencairan komisi
     * ([PENCAIRAN KOMISI], JUAL Rp 0 sistem) dikecualikan dari akuisisi.
     */
    public java.util.List<PromoRow> getPromoCustomers(String startDay, String endDay, String search) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT c." + DatabaseHelper.COL_ID + ", c." + DatabaseHelper.COL_NAME
                + ", c." + DatabaseHelper.COL_PHONE
                + ", substr(" + Ts.localExpr("c." + DatabaseHelper.COL_CREATED_AT) + ",1,10) AS reg_day"
                + ", substr(MIN(CASE WHEN t." + DatabaseHelper.COL_TOTAL_HARGA + "=0"
                + "   AND substr(" + Ts.localExpr("t." + DatabaseHelper.COL_TANGGAL) + ",1,10)=substr(" + Ts.localExpr("c." + DatabaseHelper.COL_CREATED_AT) + ",1,10)"
                + "   THEN " + Ts.localExpr("t." + DatabaseHelper.COL_TANGGAL) + " END),1,10) AS promo_day"
                + ", COALESCE(SUM(CASE WHEN t." + DatabaseHelper.COL_TOTAL_HARGA + "=0"
                + "   AND substr(" + Ts.localExpr("t." + DatabaseHelper.COL_TANGGAL) + ",1,10)=substr(" + Ts.localExpr("c." + DatabaseHelper.COL_CREATED_AT) + ",1,10)"
                + "   THEN t." + DatabaseHelper.COL_JUMLAH_GALON + " ELSE 0 END),0) AS galon"
                + ", MIN(CASE WHEN t." + DatabaseHelper.COL_TOTAL_HARGA + ">0"
                + "   AND substr(" + Ts.localExpr("t." + DatabaseHelper.COL_TANGGAL) + ",1,10)>substr(" + Ts.localExpr("c." + DatabaseHelper.COL_CREATED_AT) + ",1,10)"
                // Order TERTUNDA (dijeda dari web) bukan konversi — selaras agg server & halaman web.
                + "   AND COALESCE(t." + DatabaseHelper.COL_DELIVERY_STATUS + ",'')<>'TERTUNDA'"
                + "   THEN substr(" + Ts.localExpr("t." + DatabaseHelper.COL_TANGGAL) + ",1,10) END) AS local_repeat"
                + ", c." + DatabaseHelper.COL_SRV_FIRST_PAID
                + ", c." + DatabaseHelper.COL_SRV_PROMO_GALON
                + ", c." + DatabaseHelper.COL_SRV_PROMO_PAID
                + ", c." + DatabaseHelper.COL_SYNC_UUID
                + ", c." + DatabaseHelper.COL_INTRO_WA_SENT_AT
                // LEFT JOIN: pelanggan yang galon promosinya tercatat di PERANGKAT LAIN tak punya
                // transaksi lokal — tetap harus muncul lewat srv_promo_galon (agg server). Hari promo
                // efektif = hari daftar (promo diberi saat akuisisi) bila tak ada baris lokal.
                + " FROM " + DatabaseHelper.TABLE_CUSTOMERS + " c"
                + " LEFT JOIN " + DatabaseHelper.TABLE_TRANSACTIONS + " t ON t." + DatabaseHelper.COL_CUSTOMER_ID + "=c." + DatabaseHelper.COL_ID
                + "   AND t." + DatabaseHelper.COL_TYPE + "='JUAL'"
                + "   AND COALESCE(t." + DatabaseHelper.COL_CATATAN + ",'') NOT LIKE '%[PENCAIRAN KOMISI]%'"
                + (search != null && !search.trim().isEmpty()
                    ? " WHERE (c." + DatabaseHelper.COL_NAME + " LIKE ? OR c." + DatabaseHelper.COL_PHONE + " LIKE ?)" : "")
                + " GROUP BY c." + DatabaseHelper.COL_ID
                // Kohort promo = ada galon gratis di hari daftar (lokal) ATAU agg server > 0
                // (gratis lintas-perangkat) ATAU akuisisi BERBAYAR-marketing (srv_promo_paid).
                + " HAVING (promo_day IS NOT NULL OR c." + DatabaseHelper.COL_SRV_PROMO_GALON + " > 0"
                + "   OR c." + DatabaseHelper.COL_SRV_PROMO_PAID + " > 0)"
                + (startDay != null ? " AND COALESCE(promo_day, reg_day) >= ?" : "")
                + (endDay != null ? " AND COALESCE(promo_day, reg_day) <= ?" : "")
                + " ORDER BY COALESCE(promo_day, reg_day) DESC, c." + DatabaseHelper.COL_NAME + " ASC";
        java.util.List<String> argList = new java.util.ArrayList<>();
        if (search != null && !search.trim().isEmpty()) {
            String like = "%" + search.trim() + "%";
            argList.add(like);
            argList.add(like);
        }
        if (startDay != null) argList.add(startDay);
        if (endDay != null) argList.add(endDay);
        String[] args = argList.isEmpty() ? null : argList.toArray(new String[0]);
        java.util.List<PromoRow> out = new java.util.ArrayList<>();
        try (Cursor c = db.rawQuery(sql, args)) {
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US);
            while (c.moveToNext()) {
                PromoRow r = new PromoRow();
                r.id = c.getLong(0);
                r.name = c.getString(1);
                r.phone = c.getString(2);
                String regDay = c.getString(3);
                String promoDayLocal = c.isNull(4) ? null : c.getString(4);
                int galonLocal = c.getInt(5);
                String localRepeat = c.isNull(6) ? null : c.getString(6);
                String srvPaid = c.isNull(7) ? null : c.getString(7);
                int srvPromoGalon = c.getInt(8);
                int srvPromoPaid = c.getInt(9);
                r.uuid = c.isNull(10) ? null : c.getString(10);
                r.introWaSent = !c.isNull(11);
                // Hari promo efektif = hari galon-gratis lokal, atau hari daftar bila promonya
                // hanya terlihat dari agg server (transaksi di perangkat lain). Galon akuisisi =
                // bagian GRATIS (lokal bila ada, else server) + bagian BERBAYAR-marketing (server).
                r.promoDay = promoDayLocal != null ? promoDayLocal : regDay;
                r.galon = (galonLocal > 0 ? galonLocal : srvPromoGalon) + srvPromoPaid;
                // ORDER KEMBALI (konversi sejati) = pembelian berbayar pertama di hari LEBIH BARU
                // dari akuisisi — yang PALING AWAL antara transaksi lokal & agg server (srv sudah
                // strictly-after dari server). Berlaku untuk akuisisi gratis MAUPUN berbayar.
                String srvLocal = Ts.local(srvPaid);
                if (srvLocal.isEmpty() && srvPaid != null) srvLocal = srvPaid;
                String srvDay = srvLocal.length() >= 10 ? srvLocal.substring(0, 10) : null;
                if (srvDay != null && regDay != null && srvDay.compareTo(regDay) <= 0) srvDay = null;   // defensif
                String repeat = localRepeat;
                if (srvDay != null && (repeat == null || srvDay.compareTo(repeat) < 0)) repeat = srvDay;
                r.repeatDay = repeat;
                if (repeat != null && r.promoDay != null) {
                    try {
                        long ms = fmt.parse(repeat).getTime() - fmt.parse(r.promoDay).getTime();
                        r.days = (int) (ms / (24L * 60 * 60 * 1000));
                    } catch (Exception ignored) { r.days = 0; }
                }
                // Akuisisi BERBAYAR (srv_promo_paid>0) yang membeli saat akuisisi tapi BELUM order
                // kembali → "langsung beli saat akuisisi" (cermin web paid_at_acq), bukan "belum".
                r.paidAtAcq = repeat == null && srvPromoPaid > 0;
                out.add(r);
            }
        }
        return out;
    }

    /** Kandidat badge "WA Perkenalan": koordinat utk uji wilayah di pemanggil (0/0 = tanpa titik). */
    public static class IntroPendingRow {
        public long id;
        public String name;
        public double lat, lng;
        /** Dibutuhkan menu WA Perkenalan (badge hanya perlu id/koordinat). */
        public String uuid;      // untuk endpoint server penyusun pesan
        public String phone;
        public String promoDay;  // tanggal akuisisi promo (token {tanggal}); null = pakai tgl daftar
        public String createdAt;
        /** Alokasi perangkat pelanggan ini (assigned_device_uuid); kosong = belum dialokasikan. */
        public String assignedDevice;
        /** Stempel "WA Perkenalan sudah dikirim" — kolom SERVER (promo_intro_wa_sent_at), sumber
         *  yang SAMA dengan kolom "WA Perkenalan" di laporan Pelanggan Promosi web. Null = belum. */
        public String introSentAt;
    }

    /**
     * Pelanggan PROMOSI (kohort = HAVING yang sama dgn {@link #getPromoCustomers}: galon gratis
     * lokal di hari daftar ATAU srv_promo_galon>0 ATAU srv_promo_paid>0) yang BELUM pernah dikirim
     * WA Perkenalan (promo_intro_wa_sent_at NULL — stempel server-authoritative, pull-only; turun
     * begitu perangkat mana pun mengirim). Tanpa batas tanggal — badge menghitung SEMUA yang
     * tertunggak. Uji wilayah dilakukan pemanggil (butuh konfigurasi zona dari SyncSettings).
     */
    public java.util.List<IntroPendingRow> getPromoIntroPending() {
        return introRows(true);
    }

    /**
     * Kohort yang SAMA, tapi memuat yang SUDAH dikirim juga (stempel ikut terisi) — dipakai layar
     * WA Perkenalan untuk menampilkan dua kelompok sekaligus.
     *
     * <p>SENGAJA method terpisah, bukan mengendurkan {@link #getPromoIntroPending}: method itu
     * memberi makan angka LENCANA di dashboard dan notifikasi sync, yang keduanya harus tetap
     * berarti "belum disapa". Melonggarkannya akan membuat lencana ikut menghitung pelanggan yang
     * sudah disapa — persis yang tidak diinginkan.
     */
    public java.util.List<IntroPendingRow> getPromoIntroAll() {
        return introRows(false);
    }

    private java.util.List<IntroPendingRow> introRows(boolean pendingOnly) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT c." + DatabaseHelper.COL_ID + ", c." + DatabaseHelper.COL_NAME
                + ", c." + DatabaseHelper.COL_LATITUDE + ", c." + DatabaseHelper.COL_LONGITUDE
                + ", c." + DatabaseHelper.COL_SYNC_UUID + ", c." + DatabaseHelper.COL_PHONE
                + ", c." + DatabaseHelper.COL_CREATED_AT
                + ", c." + DatabaseHelper.COL_INTRO_WA_SENT_AT
                + ", c." + DatabaseHelper.COL_CUST_ASSIGN_DEVICE
                + ", substr(MIN(CASE WHEN t." + DatabaseHelper.COL_TOTAL_HARGA + "=0"
                + "   AND substr(" + Ts.localExpr("t." + DatabaseHelper.COL_TANGGAL) + ",1,10)=substr(" + Ts.localExpr("c." + DatabaseHelper.COL_CREATED_AT) + ",1,10)"
                + "   THEN " + Ts.localExpr("t." + DatabaseHelper.COL_TANGGAL) + " END),1,10) AS promo_day"
                // ORDER KEMBALI (konversi) — definisi PERSIS sama dengan layar Pelanggan Promosi &
                // laporan web: pembelian BERBAYAR pertama di hari LEBIH BARU dari hari daftar,
                // TERTUNDA tak dihitung. Dipakai untuk mengeluarkan pelanggan yang sudah order ulang
                // dari antrean perkenalan.
                + ", MIN(CASE WHEN t." + DatabaseHelper.COL_TOTAL_HARGA + ">0"
                + "   AND substr(" + Ts.localExpr("t." + DatabaseHelper.COL_TANGGAL) + ",1,10)>substr(" + Ts.localExpr("c." + DatabaseHelper.COL_CREATED_AT) + ",1,10)"
                + "   AND COALESCE(t." + DatabaseHelper.COL_DELIVERY_STATUS + ",'')<>'TERTUNDA'"
                + "   THEN substr(" + Ts.localExpr("t." + DatabaseHelper.COL_TANGGAL) + ",1,10) END) AS local_repeat"
                + " FROM " + DatabaseHelper.TABLE_CUSTOMERS + " c"
                + " LEFT JOIN " + DatabaseHelper.TABLE_TRANSACTIONS + " t ON t." + DatabaseHelper.COL_CUSTOMER_ID + "=c." + DatabaseHelper.COL_ID
                + "   AND t." + DatabaseHelper.COL_TYPE + "='JUAL'"
                + "   AND COALESCE(t." + DatabaseHelper.COL_CATATAN + ",'') NOT LIKE '%[PENCAIRAN KOMISI]%'"
                + (pendingOnly ? " WHERE c." + DatabaseHelper.COL_INTRO_WA_SENT_AT + " IS NULL" : "")
                + " GROUP BY c." + DatabaseHelper.COL_ID
                + " HAVING (promo_day IS NOT NULL OR c." + DatabaseHelper.COL_SRV_PROMO_GALON + " > 0"
                + "   OR c." + DatabaseHelper.COL_SRV_PROMO_PAID + " > 0)"
                // Pelanggan yang SUDAH ORDER ULANG tak perlu disapa lagi — perkenalan itu untuk yang
                // belum kembali. Hanya menyaring sisi "BELUM dikirim": yang sudah dikirim tetap
                // tampil sebagai riwayat walau kemudian ia order ulang. Konversinya dilihat dari DUA
                // sumber, sama seperti layar Pelanggan Promosi: transaksi berbayar LOKAL dan agregat
                // server srv_first_paid (pembelian biasanya terjadi di HP depot, bukan di sini).
                + " AND NOT (c." + DatabaseHelper.COL_INTRO_WA_SENT_AT + " IS NULL AND ("
                + "     local_repeat IS NOT NULL"
                + "     OR (c." + DatabaseHelper.COL_SRV_FIRST_PAID + " IS NOT NULL"
                + "         AND substr(" + Ts.localExpr("c." + DatabaseHelper.COL_SRV_FIRST_PAID) + ",1,10)"
                + "             > substr(" + Ts.localExpr("c." + DatabaseHelper.COL_CREATED_AT) + ",1,10))))"
                // BELUM dikirim lebih dulu (yang paling lama menunggu di atas), lalu yang SUDAH
                // (paling baru dikirim di atas) — urutan yang sama dipakai layar untuk memisahkan
                // kedua kelompoknya, jadi tak ada penyortiran kedua di sisi Java.
                + " ORDER BY (c." + DatabaseHelper.COL_INTRO_WA_SENT_AT + " IS NOT NULL) ASC,"
                + " CASE WHEN c." + DatabaseHelper.COL_INTRO_WA_SENT_AT + " IS NULL"
                + "   THEN COALESCE(promo_day, substr(" + Ts.localExpr("c." + DatabaseHelper.COL_CREATED_AT) + ",1,10)) END ASC,"
                + " c." + DatabaseHelper.COL_INTRO_WA_SENT_AT + " DESC,"
                + " c." + DatabaseHelper.COL_ID + " ASC";
        java.util.List<IntroPendingRow> out = new java.util.ArrayList<>();
        try (Cursor c = db.rawQuery(sql, null)) {
            while (c.moveToNext()) {
                IntroPendingRow r = new IntroPendingRow();
                r.id = c.getLong(0);
                r.name = c.getString(1);
                r.lat = c.isNull(2) ? 0 : c.getDouble(2);
                r.lng = c.isNull(3) ? 0 : c.getDouble(3);
                r.uuid = c.getString(4);
                r.phone = c.getString(5);
                r.createdAt = c.getString(6);
                r.introSentAt = c.getString(7);
                r.assignedDevice = c.getString(8);
                r.promoDay = c.getString(9);
                out.add(r);
            }
        }
        return out;
    }
}
