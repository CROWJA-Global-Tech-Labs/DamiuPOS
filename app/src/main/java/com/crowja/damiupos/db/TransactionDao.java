package com.crowja.damiupos.db;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.crowja.damiupos.DeliveryPlanner;
import com.crowja.damiupos.model.Attendance;
import com.crowja.damiupos.model.Transaction;
import com.crowja.damiupos.util.PickupDutyStore;
import com.crowja.damiupos.util.ReceiptNo;
import com.crowja.damiupos.util.RunOrderLogic;
import com.crowja.damiupos.util.Ts;
import com.crowja.damiupos.model.TransactionItem;
import com.crowja.damiupos.model.User;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

public class TransactionDao {

    private final DatabaseHelper dbHelper;

    public TransactionDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /**
     * Order ber-"Kirim ke" NAMA lokasi tapi tanpa koordinat tujuan (order web/agen WA/lama) → ambil
     * koordinat lokasi bernama itu dari daftar lokasi pelanggan. Tanpa ini navigasi, jarak & rute
     * jatuh ke koordinat pelanggan = lokasi PERTAMA, padahal tujuan order lokasi lain.
     */
    static void resolveDestByName(Transaction t, String customerLocationsJson) {
        if (t.getDeliveryDestLat() != 0 || t.getDeliveryDestLng() != 0) return;
        String name = t.getDeliveryDestName();
        if (name == null || name.trim().isEmpty() || t.isResellerDestination()) return;
        if (customerLocationsJson == null || customerLocationsJson.isEmpty()) return;
        for (com.crowja.damiupos.model.Customer.Location l : CustomerDao.parseLocations(customerLocationsJson)) {
            if (l != null && l.name != null && name.trim().equalsIgnoreCase(l.name.trim())
                    && (l.lat != 0 || l.lng != 0)) {
                t.setDeliveryDestLat(l.lat);
                t.setDeliveryDestLng(l.lng);
                return;
            }
        }
    }

    /**
     * Tugas "📞 Kunjungan Follow Up" di Antrean Saya: KEMBALI 0 galon Rp0 berpenanda {@link Transaction#VISIT_MARKER},
     * PENDING di perangkat ini — ikut rit, rute terpendek & navigasi seperti order "ambil galon". Tak menyentuh
     * penjualan maupun galon dipinjam (0 galon). Selesai → pelanggan ditandai sudah di-follow up.
     */
    public long insertVisitTask(long customerId, String note) {
        Transaction trx = new Transaction();
        trx.setCustomerId(customerId);
        trx.setType(Transaction.TYPE_KEMBALI);
        trx.setJumlahGalon(0);
        trx.setTotalHarga(0);
        trx.setCatatan(Transaction.VISIT_MARKER + (note != null && !note.trim().isEmpty() ? " " + note.trim() : ""));
        long id = insert(trx);
        if (id <= 0) return id;
        ContentValues v = new ContentValues();
        String now = DatabaseHelper.nowIso();
        v.put(DatabaseHelper.COL_DELIVERY_STATUS, Transaction.DELIVERY_PENDING);
        v.put(DatabaseHelper.COL_DELIVERY_QUEUED_AT, now);
        v.put(DatabaseHelper.COL_ORDERED_AT, now);
        v.put(DatabaseHelper.COL_DELIVERY_TOKEN, java.util.UUID.randomUUID().toString().replace("-", ""));
        dbHelper.syncUpdate(dbHelper.getWritableDatabase(), DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(id)});
        return id;
    }

    public long insert(Transaction trx) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_CUSTOMER_ID, trx.getCustomerId());
        values.put(DatabaseHelper.COL_TRX_PRODUCT_ID, trx.getProductId());
        values.put(DatabaseHelper.COL_TYPE, trx.getType());
        values.put(DatabaseHelper.COL_JUMLAH_GALON, trx.getJumlahGalon());
        values.put(DatabaseHelper.COL_HARGA_PER_GALON, trx.getHargaPerGalon());
        values.put(DatabaseHelper.COL_TOTAL_HARGA, trx.getTotalHarga());
        // Jenis galon pilihan staf saat order dibuat: server menerimanya HANYA pada baris baru (sumber "staff").
        if (trx.getGalonType() != null && "staff".equals(trx.getGalonTypeSource())) {
            values.put(DatabaseHelper.COL_GALON_TYPE, trx.getGalonType());
            values.put(DatabaseHelper.COL_GALON_TYPE_SOURCE, "staff");
            if (trx.getGalonSpec() != null) values.put(DatabaseHelper.COL_GALON_SPEC, trx.getGalonSpec());
        }
        // 💰 Komisi galon kembali yang diisi ADMIN (KEMBALI berdiri sendiri). Null = server yang menetapkan.
        if (Transaction.TYPE_KEMBALI.equals(trx.getType()) && trx.getGalonCommission() != null) {
            values.put(DatabaseHelper.COL_GALON_COMMISSION, Math.max(0, trx.getGalonCommission()));
        }
        values.put(DatabaseHelper.COL_ONGKIR, trx.getOngkir());
        values.put(DatabaseHelper.COL_DISKON, trx.getDiskon());
        values.put(DatabaseHelper.COL_ONGKIR_TYPE,
                trx.getOngkirType() != null ? trx.getOngkirType() : Transaction.ONGKIR_PER_GALON);
        values.put(DatabaseHelper.COL_GALON_OWNERSHIP,
                trx.getGalonOwnership() != null ? trx.getGalonOwnership() : Transaction.OWNERSHIP_PINJAM);
        values.put(DatabaseHelper.COL_HARGA_BOTOL, trx.getHargaBotolGalon());
        if (trx.getBotolQty() != null) {
            values.put(DatabaseHelper.COL_BOTOL_QTY, Math.max(0, trx.getBotolQty()));
        }
        if (trx.getPaymentMethod() != null) {
            values.put(DatabaseHelper.COL_PAYMENT_METHOD, trx.getPaymentMethod());
        }
        values.put(DatabaseHelper.COL_TRX_RESELLER_ID, trx.getResellerId());
        String itemsJson = TransactionItem.listToJson(trx.getItems());
        if (itemsJson != null) {
            values.put(DatabaseHelper.COL_ITEMS_JSON, itemsJson);
        }
        if (trx.getCatatan() != null) {
            values.put(DatabaseHelper.COL_CATATAN, trx.getCatatan());
        }
        // Tanggal custom (default DB = datetime now kalau tidak di-set).
        String effectiveTanggal = (trx.getTanggal() != null && !trx.getTanggal().isEmpty())
                ? trx.getTanggal() : DatabaseHelper.nowIso();
        if (trx.getTanggal() != null && !trx.getTanggal().isEmpty()) {
            values.put(DatabaseHelper.COL_TANGGAL, trx.getTanggal());
        }
        // ID transaksi struk (<KODE>-<DDMMYYHHMM>-<5 KARAKTER ACAK A-Z0-9>, lihat ReceiptNo). Hanya
        // JUAL (struk pembelian; KEMBALI tak punya). Dihitung SENDIRI di sini, offline. Suffix acak,
        // bukan counter lokal: counter dulu menghasilkan nomor kembar antar pelanggan. Bila nomor
        // yang sama sudah ada di tabel lokal, diundi ulang (lihat uniqueReceiptNo).
        if (Transaction.TYPE_JUAL.equals(trx.getType())) {
            com.crowja.damiupos.sync.SyncSettings receiptCfg =
                    new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(dbHelper));
            String code = receiptCfg.getReceiptCode();
            if (code == null || code.isEmpty()) code = "DEV";
            String receiptNo = uniqueReceiptNo(db, code, receiptStamp(effectiveTanggal));
            values.put(DatabaseHelper.COL_RECEIPT_NO, receiptNo);
            trx.setReceiptNo(receiptNo);
        }
        // 🧺 Leg checkout multi-lokasi: trio ditulis SEKALI di sini (imutabel sesudahnya), hanya untuk
        // JUAL dan hanya bila UTUH & sah — selain itu kolomnya dibiarkan NULL supaya order biasa tak
        // pernah ikut ter-push sebagai 0 (push membuang kolom null). KEMBALI berpasangan tak distempel.
        if (Transaction.TYPE_JUAL.equals(trx.getType()) && trx.isCheckoutLeg()) {
            values.put(DatabaseHelper.COL_CHECKOUT_UUID, trx.getCheckoutUuid().trim());
            values.put(DatabaseHelper.COL_CHECKOUT_SEQ, trx.getCheckoutSeq());
            values.put(DatabaseHelper.COL_CHECKOUT_SIZE, trx.getCheckoutSize());
        }
        // Resolve operator SEKALI (sebelumnya id/nama/role di-query 5-6× per transaksi).
        SettingsDao sdao = new SettingsDao(dbHelper);
        long operatorUid = sdao.getCurrentUserId();
        User op = operatorUid > 0 ? new UserDao(dbHelper).getById(operatorUid) : null;
        // Atribusi pembuat: operator yang sedang clock-in di perangkat ini (didenormalisasi
        // namanya). created_via dibiarkan NULL = perangkat asal (web view jatuh ke nama
        // perangkat). Disinkron agar dashboard menampilkan "dibuat oleh …".
        String operator = sdao.getCurrentUserName();
        if (operator != null && !operator.isEmpty()) {
            values.put(DatabaseHelper.COL_CREATED_BY_NAME, operator);
        }
        // Antrian Delivery: JUAL masuk antrian PENDING dengan waktu antri = sekarang
        // (real, bukan `tanggal` yang bisa di-backdate). KEMBALI tidak diantrikan.
        // Penjualan oleh MARKETING tidak diantrikan sama sekali: akuisisi di lokasi,
        // air langsung diserahkan (bukan kiriman kurir) → tanpa delivery_status/token,
        // jadi tidak muncul di antrean HP maupun halaman Delivery dashboard web.
        boolean marketing = op != null && op.isMarketing();
        // "Perangkat yang ditugaskan" (marketing/SPV): transaksi ini ditugaskan ke perangkat LAIN.
        // NIAT di-push (assigned_device_uuid) → server merutekan (delivery_device_uuid) + memindah
        // kredit galon/komisi ke staf yang clock-in di perangkat tujuan. Activity mengirim null saat
        // "Perangkat ini" terpilih, jadi di sini non-kosong pasti berarti perangkat lain.
        String assigned = trx.getAssignedDeviceUuid();
        // KEMBALI juga boleh ditugaskan: jadi tugas "AMBIL GALON" di antrean perangkat tujuan
        // (server: pickup_only = KEMBALI PENDING). "Perangkat ini" → KEMBALI tetap langsung selesai.
        boolean isKembali = Transaction.TYPE_KEMBALI.equals(trx.getType());
        boolean assignedElsewhere = (Transaction.TYPE_JUAL.equals(trx.getType()) || isKembali)
                && assigned != null && !assigned.trim().isEmpty();
        if (assignedElsewhere) {
            values.put(DatabaseHelper.COL_ASSIGNED_DEVICE_UUID, assigned.trim());
        }
        // Pesanan Tertunda: staf memilih menjadwalkan lanjut nanti (tombol ⏸, cermin web) — trx sudah
        // membawa delivery_status=TERTUNDA + jadwal lanjut sebelum insert() dipanggil (lihat
        // TransactionActivity). Berlaku APA PUN peran (termasuk marketing), sama seperti web.
        boolean tertundaRequested = Transaction.DELIVERY_TERTUNDA.equals(trx.getDeliveryStatus());
        // JUAL diantrikan sebagai pengiriman bila: Pesanan Tertunda diminta, ATAU bukan akuisisi
        // marketing di lokasi (perilaku lama), ATAU ditugaskan ke perangkat lain (agar perangkat
        // tujuan melihatnya di antrean — termasuk untuk marketing yang menugaskan ke kurir).
        if ((Transaction.TYPE_JUAL.equals(trx.getType()) && (tertundaRequested || !marketing || assignedElsewhere))
                || (isKembali && assignedElsewhere)) {
            if (tertundaRequested) {
                // Diparkir: keluar dari antrian aktif (web & HP memfilter 'PENDING' persis), jadwal
                // lanjut otomatis WAJIB — cermin App\Support\TertundaSchedule::apply di web.
                values.put(DatabaseHelper.COL_DELIVERY_STATUS, Transaction.DELIVERY_TERTUNDA);
                values.put(DatabaseHelper.COL_DELIVERY_TERTUNDA_AT, DatabaseHelper.nowIso());
                values.put(DatabaseHelper.COL_DELIVERY_TERTUNDA_RESUME_AT, trx.getDeliveryTertundaResumeAt());
            } else {
                values.put(DatabaseHelper.COL_DELIVERY_STATUS, Transaction.DELIVERY_PENDING);
            }
            values.put(DatabaseHelper.COL_DELIVERY_QUEUED_AT, DatabaseHelper.nowIso());
            values.put(DatabaseHelper.COL_ORDERED_AT, DatabaseHelper.nowIso());
            // Token link lacak publik (32 hex) → {base}/track/{token}, dikirim ke
            // pelanggan agar bisa memantau progres + lokasi kurir saat diantar.
            values.put(DatabaseHelper.COL_DELIVERY_TOKEN,
                    java.util.UUID.randomUUID().toString().replace("-", ""));
            if (assignedElsewhere) {
                // Route lokal ke perangkat tujuan → langsung hilang dari antrean perangkat ini; setelah
                // perangkat tujuan menarik (server men-set delivery_device_uuid = sama), muncul di sana.
                // JANGAN kreditkan operator perangkat ini: server menurunkan staff_uuid dari staf yang
                // clock-in di perangkat tujuan (kredit galon/komisi pindah).
                values.put(DatabaseHelper.COL_DELIVERY_DEVICE_UUID, assigned.trim());
            } else if (operatorUid > 0) {
                // Operator (kurir) = user yang sedang clock-in; disinkron sebagai staff_uuid
                // supaya halaman lacak menampilkan GPS kurir yang benar.
                values.put(DatabaseHelper.COL_DELIVERY_STAFF_ID, operatorUid);
            }
            putDeliveryDest(values, trx);
            // ⚡ Prioritas pengiriman diminta saat order DIBUAT (toggle "Tandai Prioritas" di
            // Transaksi Baru, cermin DeliveryController::prioritize di web) — ditulis SEKALI di sini;
            // perubahan/pembatalan setelahnya hanya boleh dari web (lihat SyncController::fillColumns
            // yang men-skip kolom ini pada UPDATE, bukan pada baris baru).
            if (trx.isPriorityRequested()) {
                values.put(DatabaseHelper.COL_DELIVERY_PRIORITY_AT, DatabaseHelper.nowIso());
                if (trx.getOrderPriorityReason() != null && !trx.getOrderPriorityReason().trim().isEmpty()) {
                    values.put(DatabaseHelper.COL_DELIVERY_PRIORITY_REASON, trx.getOrderPriorityReason().trim());
                }
                values.put(DatabaseHelper.COL_DELIVERY_PRIORITY_BY,
                        operator != null && !operator.isEmpty() ? operator : "HP");
            }
        } else if (isKembali) {
            putDeliveryDest(values, trx);   // langsung tercatat (tak diantrikan): lokasi penjemputannya tetap disimpan
        }
        // Jaring absensi otomatis: kalau operator (staf yang sedang clock-in) BELUM punya event
        // MASUK hari ini — mis. shift kebawa lewat tengah malam, atau sesi tersambung dari sync
        // tanpa clock-in — catat MASUK otomatis saat transaksi pertamanya. Tanpa ini, staf yang
        // jelas bekerja (punya transaksi + ping GPS) bisa tercatat "tidak absen" di dashboard.
        // Idempoten (sekali per hari) & hanya untuk role ber-absensi (staf/SPV/marketing).
        if (op != null && op.tracksAttendance()) {
            AttendanceDao attDao = new AttendanceDao(dbHelper);
            if (!attDao.hasInToday(operatorUid)) {
                attDao.log(operatorUid, Attendance.EVENT_IN);
            }
        }
        long id = dbHelper.syncInsert(db, DatabaseHelper.TABLE_TRANSACTIONS, values);
        if (id <= 0) return id;   // gagal tersimpan → jangan klaim gift untuk transaksi yang tak ada
        // Gift pelanggan: JUAL untuk pelanggan tersimpan meng-klaim SEMUA gift pending-nya —
        // redeemed_at terisi + struk ditautkan (redeemed_transaction_uuid = sync_uuid transaksi ini)
        // → di-push balik ke server & tampil di struk. Non-JUAL / walk-in (customerId≤0) = no-op.
        // Kunjungan tanpa barang terjual (Rp0 & 0 galon — hanya tagih hutang lama/ambil galon kosong)
        // bukan pembelian: gift tidak ikut terpakai (cermin TransactionController::storePending di web).
        if (Transaction.TYPE_JUAL.equals(trx.getType()) && trx.getCustomerId() > 0
                && (trx.getTotalHarga() > 0 || trx.getJumlahGalon() > 0)) {
            String trxUuid = null;
            try (Cursor uc = db.query(DatabaseHelper.TABLE_TRANSACTIONS,
                    new String[]{DatabaseHelper.COL_SYNC_UUID},
                    DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(id)}, null, null, null)) {
                if (uc.moveToFirst()) trxUuid = uc.getString(0);
            }
            // Order yang masih masuk antrean delivery (PENDING/TERTUNDA) belum sungguh sampai ke
            // pelanggan — gift-nya baru DILEKATKAN, bukan "sungguh diberikan" (lihat CustomerGiftDao).
            // Dibaca dari nilai yang DITULIS: status PENDING diputuskan di atas, tak pernah disetel ke trx.
            boolean queued = isQueuedForDelivery(values.getAsString(DatabaseHelper.COL_DELIVERY_STATUS));
            new CustomerGiftDao(dbHelper).redeemForTransaction(db, trx.getCustomerId(), trxUuid, operator, queued);
        }
        // Jaring pengaman integritas: kalau pelanggan ini belum ada di web dashboard
        // (synced=0 → belum terkonfirmasi terkirim), dorong SELURUH riwayat transaksi
        // miliknya ikut naik bersama datanya — supaya tidak ada transaksi "yatim"
        // (customer_uuid tanpa padanan pelanggan) di dashboard.
        requeueHistoryIfCustomerNotOnDashboard(db, trx.getCustomerId());
        return id;
    }

    /** Lokasi tujuan pengiriman (JUAL) / penjemputan (KEMBALI) terpilih. Hanya ditulis bila di-set —
     *  0/NULL = pakai koordinat pelanggan saat navigasi. */
    private static void putDeliveryDest(ContentValues values, Transaction trx) {
        if (trx.getDeliveryDestName() != null && !trx.getDeliveryDestName().isEmpty()) {
            values.put(DatabaseHelper.COL_DELIVERY_DEST_NAME, trx.getDeliveryDestName());
        }
        if (trx.getDeliveryDestLat() != 0 || trx.getDeliveryDestLng() != 0) {
            values.put(DatabaseHelper.COL_DELIVERY_DEST_LAT, trx.getDeliveryDestLat());
            values.put(DatabaseHelper.COL_DELIVERY_DEST_LNG, trx.getDeliveryDestLng());
        }
    }

    /**
     * Bila pelanggan belum terkonfirmasi ada di dashboard (synced=0), tandai ulang
     * semua transaksinya sebagai dirty (synced=0) TANPA mengubah edited_at — sehingga
     * pada sinkron berikutnya pelanggan + seluruh riwayatnya terkirim, dan
     * last-write-wins server tetap akurat (baris yang sudah ada tidak ditimpa basi).
     */
    private void requeueHistoryIfCustomerNotOnDashboard(SQLiteDatabase db, long customerId) {
        if (customerId <= 0) return;
        boolean onDashboard;
        try (Cursor c = db.query(DatabaseHelper.TABLE_CUSTOMERS,
                new String[]{DatabaseHelper.COL_SYNCED},
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)},
                null, null, null)) {
            onDashboard = c.moveToFirst() && c.getInt(0) == 1;
        }
        if (onDashboard) return;   // sudah ada → alur dirty normal sudah cukup
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_SYNCED, 0);   // edited_at sengaja tidak diubah
        db.update(DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_CUSTOMER_ID + "=?", new String[]{String.valueOf(customerId)});
    }

    /** Undi ulang paling banyak sekian kali bila nomor struk yang terundi sudah dipakai baris lokal. */
    private static final int RECEIPT_MAX_REROLLS = 10;

    private static final SecureRandom RECEIPT_RNG = new SecureRandom();

    /**
     * {@code <KODE>-<ddMMyyHHmm>-<5 karakter acak>} yang belum dipakai baris lokal mana pun. Tabrakan
     * hampir mustahil (36^5 ≈ 60 juta suffix per menit); bila {@link #RECEIPT_MAX_REROLLS} undian
     * ulang pun bertabrakan, kandidat terakhir dipakai saja daripada melempar galat — server lalu
     * menolak nomor kembar saat sinkron dan menerbitkan yang baru (ReceiptNumber::guard).
     */
    private static String uniqueReceiptNo(SQLiteDatabase db, String code, String stamp) {
        String candidate = ReceiptNo.compose(code, stamp, ReceiptNo.randomSuffix(RECEIPT_RNG));
        for (int reroll = 0; reroll < RECEIPT_MAX_REROLLS && receiptNoExists(db, candidate); reroll++) {
            candidate = ReceiptNo.compose(code, stamp, ReceiptNo.randomSuffix(RECEIPT_RNG));
        }
        return candidate;
    }

    private static boolean receiptNoExists(SQLiteDatabase db, String receiptNo) {
        try (Cursor c = db.rawQuery("SELECT 1 FROM " + DatabaseHelper.TABLE_TRANSACTIONS
                + " WHERE " + DatabaseHelper.COL_RECEIPT_NO + "=? LIMIT 1", new String[]{receiptNo})) {
            return c.moveToFirst();
        }
    }

    /** "ddMMyyHHmm" dari tanggal transaksi, waktu LOKAL. Stempel ISO-UTC (berakhiran Z, baris yang ditarik
     *  dari server) dinormalkan ke lokal dulu lewat {@link Ts#local}; tak terurai sama sekali → waktu sekarang.
     *  Cermin Carbon::parse($t->tanggal)->format('dmyHi') di web ({@see App\Support\ReceiptNumber}). */
    private static String receiptStamp(String tanggal) {
        String local = Ts.local(tanggal);
        String stamp = ReceiptNo.stamp(local.isEmpty() ? tanggal : local);
        return stamp != null ? stamp : ReceiptNo.stamp(Ts.local(DatabaseHelper.nowIso()));
    }

    /** _id lokal untuk sebuah sync_uuid transaksi (deep link pesanan); -1 bila belum tersinkron. */
    public long getIdBySyncUuid(String uuid) {
        if (uuid == null || uuid.isEmpty()) return -1;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(DatabaseHelper.TABLE_TRANSACTIONS, new String[]{DatabaseHelper.COL_ID},
                DatabaseHelper.COL_SYNC_UUID + "=?", new String[]{uuid}, null, null, null)) {
            return c.moveToFirst() ? c.getLong(0) : -1;
        }
    }

    /** _id lokal untuk sebuah delivery_token (link lacak publik https://order.airfrez.com/tracking/
     *  <token> yang dikirim ke pelanggan — dipakai ulang staff dari komplain/chat WA sebagai deep
     *  link balik ke order tsb); -1 bila belum tersinkron ke perangkat ini. */
    public long getIdByDeliveryToken(String token) {
        if (token == null || token.isEmpty()) return -1;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(DatabaseHelper.TABLE_TRANSACTIONS, new String[]{DatabaseHelper.COL_ID},
                DatabaseHelper.COL_DELIVERY_TOKEN + "=?", new String[]{token}, null, null, null)) {
            return c.moveToFirst() ? c.getLong(0) : -1;
        }
    }

    /** sync_uuid transaksi (untuk menautkan struk ke gift yang di-klaim); null bila tak ada. */
    public String getSyncUuidById(long id) {
        if (id <= 0) return null;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(DatabaseHelper.TABLE_TRANSACTIONS,
                new String[]{DatabaseHelper.COL_SYNC_UUID},
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? c.getString(0) : null;
        }
    }

    /**
     * sync_uuid order JUAL TERBARU pelanggan ini di HP — Chat Pesanan dipotong per order (jendela order lama
     * berhenti saat order berikutnya mulai), jadi percakapan terbaru ada di order terbaru. null bila tak ada.
     */
    public String getLatestSaleUuidForCustomer(long customerId) {
        if (customerId <= 0) return null;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(DatabaseHelper.TABLE_TRANSACTIONS,
                new String[]{DatabaseHelper.COL_SYNC_UUID},
                DatabaseHelper.COL_CUSTOMER_ID + "=? AND " + DatabaseHelper.COL_TYPE + "=? AND "
                        + DatabaseHelper.COL_SYNC_UUID + " IS NOT NULL AND " + DatabaseHelper.COL_SYNC_UUID + "<>''",
                new String[]{String.valueOf(customerId), Transaction.TYPE_JUAL}, null, null,
                DatabaseHelper.COL_ID + " DESC", "1")) {
            return c.moveToFirst() ? c.getString(0) : null;
        }
    }

    // ----------------------------------------------------------- Antrian Delivery

    /**
     * True bila pelanggan ini DULU diakuisisi lewat promosi galon GRATIS (ada JUAL Rp0 pada hari
     * pendaftarannya) DAN transaksi sekarang adalah ORDER ULANG (hari lebih baru dari hari daftar).
     * Dipakai untuk popup "pelanggan promosi kembali order" setelah transaksi dibuat — sinyal
     * konversi promo (selaras kolom "Order Ulang" di web Promosi Marketing). Murni data lokal
     * (offline-friendly); bila transaksi akuisisinya ada di perangkat lain, popup tidak muncul.
     *
     * @param currentTanggalIso tanggal transaksi yang baru dibuat (ISO/"yyyy-MM-dd…"); null = hari ini
     */
    public boolean isRepeatFromFreePromo(long customerId, String currentTanggalIso) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String regDay = null;
        try (Cursor cc = db.query(DatabaseHelper.TABLE_CUSTOMERS,
                new String[]{DatabaseHelper.COL_CREATED_AT},
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)},
                null, null, null)) {
            if (cc.moveToFirst()) {
                String ca = cc.getString(0);
                ca = pairKey(ca);
                if (ca.length() >= 10) regDay = ca.substring(0, 10);
            }
        }
        if (regDay == null) return false;
        String today = (currentTanggalIso != null && currentTanggalIso.length() >= 10)
                ? pairKey(currentTanggalIso).substring(0, 10)
                : DatabaseHelper.nowIso().substring(0, 10);
        if (today.compareTo(regDay) <= 0) return false;   // hari daftar / sebelumnya = bukan order ulang
        // Akuisisi = ada JUAL GRATIS (total 0) pada hari daftar pelanggan.
        boolean acquiredFree;
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_TRANSACTIONS
                + " WHERE " + DatabaseHelper.COL_CUSTOMER_ID + "=?"
                + " AND " + DatabaseHelper.COL_TYPE + "='" + Transaction.TYPE_JUAL + "'"
                + " AND " + localDate(DatabaseHelper.COL_TANGGAL) + "=?"
                + " AND " + DatabaseHelper.COL_TOTAL_HARGA + "=0",
                new String[]{String.valueOf(customerId), regDay})) {
            acquiredFree = c.moveToFirst() && c.getInt(0) > 0;
        }
        if (!acquiredFree) return false;
        // Tampilkan HANYA saat ORDER ULANG PERTAMA (hari repeat paling awal = hari ini) supaya popup
        // tidak muncul berulang tiap kali pelanggan yang sudah dikonversi order lagi ke depannya.
        try (Cursor c2 = db.rawQuery(
                "SELECT MIN(" + localDate(DatabaseHelper.COL_TANGGAL) + ") FROM "
                + DatabaseHelper.TABLE_TRANSACTIONS
                + " WHERE " + DatabaseHelper.COL_CUSTOMER_ID + "=?"
                + " AND " + DatabaseHelper.COL_TYPE + "='" + Transaction.TYPE_JUAL + "'"
                + " AND " + localDate(DatabaseHelper.COL_TANGGAL) + " > ?",
                new String[]{String.valueOf(customerId), regDay})) {
            String minRepeat = c2.moveToFirst() ? c2.getString(0) : null;
            return today.equals(minRepeat);
        }
    }

    /**
     * Total galon promosi GRATIS yang pernah diberikan ke pelanggan ini: SUM galon JUAL Rp 0
     * pada HARI DAFTAR-nya — bentuk kohort yang sama dengan layar Pelanggan Promosi
     * ({@code CustomerDao.getPromoCustomers}); [PENCAIRAN KOMISI] (JUAL Rp0 sistem) dikecualikan.
     * MURNI DATA LOKAL per satu baris pelanggan — buta terhadap akuisisi yang tercatat di
     * perangkat lain. Untuk angka lintas perangkat (Tarik Galon Promosi) pakai
     * {@code CustomerDao.mergedPromoGalon}, yang menggabungkan ini dengan srv_promo_galon
     * (agg server) se-grup dedup.
     */
    public int getFreePromoGalon(long customerId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT COALESCE(SUM(t." + DatabaseHelper.COL_JUMLAH_GALON + "),0)"
                + " FROM " + DatabaseHelper.TABLE_TRANSACTIONS + " t"
                + " JOIN " + DatabaseHelper.TABLE_CUSTOMERS + " c ON c." + DatabaseHelper.COL_ID
                + "=t." + DatabaseHelper.COL_CUSTOMER_ID
                + " WHERE t." + DatabaseHelper.COL_CUSTOMER_ID + "=?"
                + " AND t." + DatabaseHelper.COL_TYPE + "='" + Transaction.TYPE_JUAL + "'"
                + " AND t." + DatabaseHelper.COL_TOTAL_HARGA + "=0"
                + " AND " + localDate("t." + DatabaseHelper.COL_TANGGAL) + "=" + localDate("c." + DatabaseHelper.COL_CREATED_AT)
                + " AND COALESCE(t." + DatabaseHelper.COL_CATATAN + ",'') NOT LIKE '%[PENCAIRAN KOMISI]%'",
                new String[]{String.valueOf(customerId)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /** Marker catatan KEMBALI hasil penarikan galon promosi (ditulis TarikGalon untuk bagian yang membebani jatah promo). Aman untuk
     *  SQLite LIKE: '[' bukan wildcard (hanya % dan _), dan marker tak mengandung keduanya. */
    public static final String PROMO_PULL_MARKER = "[TARIK GALON PROMOSI]";

    /** Total galon promosi yang SUDAH DITARIK kembali dari pelanggan ini
     *  (KEMBALI bermarker {@link #PROMO_PULL_MARKER}). */
    public int getPromoPulledGalon(long customerId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT COALESCE(SUM(" + DatabaseHelper.COL_JUMLAH_GALON + "),0)"
                + " FROM " + DatabaseHelper.TABLE_TRANSACTIONS
                + " WHERE " + DatabaseHelper.COL_CUSTOMER_ID + "=?"
                + " AND " + DatabaseHelper.COL_TYPE + "='" + Transaction.TYPE_KEMBALI + "'"
                + " AND COALESCE(" + DatabaseHelper.COL_CATATAN + ",'') LIKE '%" + PROMO_PULL_MARKER + "%'",
                new String[]{String.valueOf(customerId)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /** Jumlah order yang masih di antrian (PENDING) — untuk badge dashboard. */
    /** Transaksi yang BELUM terkonfirmasi tersinkron ke server (synced=0) dan lebih tua dari
     *  {@code minAgeMinutes} menit — dipakai untuk peringatan "N transaksi belum tersinkron" di
     *  layar utama. Ambang usia menghindari alarm palsu untuk transaksi yang baru dibuat dan wajar
     *  masih antre sync. Hanya transaksi (bukan tombstone) — yang penting muncul di dashboard. */
    public int countUnsynced(int minAgeMinutes) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_TRANSACTIONS
                        + " WHERE " + DatabaseHelper.COL_SYNCED + "=0"
                        + " AND " + Ts.localExpr(DatabaseHelper.COL_EDITED_AT)
                        + " <= datetime('now','localtime','-" + minAgeMinutes + " minutes')",
                null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /**
     * Kenapa order rit berjalan {@code id} tak lagi ada di antrean HP ini — dari salinan lokal hasil
     * pull. {@code {nama, alasan}}; alasan null = tak bisa dipastikan (baris lokal masih PENDING milik
     * HP ini, mis. hanya tersaring sementara).
     */
    public String[] runGoneReason(long id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT t." + DatabaseHelper.COL_DELIVERY_STATUS + ", t."
                + DatabaseHelper.COL_DELIVERY_TERTUNDA_REASON + ", t." + DatabaseHelper.COL_COMPLETED_BY_NAME
                + ", t." + DatabaseHelper.COL_DELIVERY_DEVICE_UUID + ", t." + DatabaseHelper.COL_DELIVERY_OPEN_DISPATCH_AT
                + ", c." + DatabaseHelper.COL_NAME + " FROM " + DatabaseHelper.TABLE_TRANSACTIONS + " t LEFT JOIN "
                + DatabaseHelper.TABLE_CUSTOMERS + " c ON c." + DatabaseHelper.COL_ID + " = t." + DatabaseHelper.COL_CUSTOMER_ID
                + " WHERE t." + DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(id)})) {
            if (!c.moveToFirst()) return new String[]{"Order", "sudah DIBATALKAN / dihapus"};
            String status = c.getString(0), reason = c.getString(1), by = c.getString(2);
            String dev = c.getString(3), open = c.getString(4), name = c.getString(5);
            name = name != null && !name.trim().isEmpty() ? name.trim() : "Order";
            if (Transaction.DELIVERY_TERTUNDA.equals(status)) {
                return new String[]{name, "DIJADWALKAN ULANG" + (reason != null && !reason.trim().isEmpty() ? " (" + reason.trim() + ")" : "")};
            }
            if (Transaction.DELIVERY_DONE.equals(status)) {
                return new String[]{name, "sudah DISELESAIKAN" + (by != null && !by.trim().isEmpty() ? " oleh " + by.trim() : " pihak lain")};
            }
            if (!Transaction.DELIVERY_PENDING.equals(status)) return new String[]{name, "tidak lagi di antrean"};
            if (dev == null || dev.trim().isEmpty()) {
                return new String[]{name, open != null && !open.trim().isEmpty() ? "DILEPAS jadi Pesanan Terbuka" : null};
            }
            return new String[]{name, "DIPINDAH ke perangkat lain"};
        }
    }

    /**
     * Salin urutan rute hasil server (POST /delivery/optimize, kolom server-authoritative delivery_seq)
     * ke salinan lokal SEKARANG — tanpa menunggu pull — supaya navigasi per titik langsung memakai
     * urutan baru. Update biasa (bukan syncUpdate): tak ditandai kotor; server pun menolak push kolom ini.
     */
    public void cacheDeliverySeq(String syncUuid, int seq) {
        if (syncUuid == null || syncUuid.isEmpty()) return;
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_DELIVERY_SEQ, seq);
        dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_SYNC_UUID + "=?", new String[]{syncUuid});
    }

    /**
     * Simpan (null = lepas) urutan rit yang digeser kurir, beserta nomor rutenya 1..k di HP. Satu transaksi dengan
     * tarikan sinkron ({@code SyncEngine.applyRows} membacanya di dalam transaksinya), jadi nomor lama yang sedang
     * ditarik tak bisa menimpa urutan baru. Nomornya milik server: baris tidak ditandai kotor.
     *
     * @param expectedAt versi yang harus masih tersimpan (0 = belum ada), supaya jawaban server untuk geseran lama
     *                   tidak menimpa yang baru; negatif = tanpa syarat
     * @param number     tulis ulang nomor 1..k
     * @return false = sudah berganti, tak ada yang ditulis
     */
    public boolean saveRunManual(long expectedAt, RunOrderLogic.Manual next, boolean number) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        SettingsDao settings = new SettingsDao(dbHelper);
        db.beginTransaction();
        try {
            if (expectedAt >= 0L && runManualAt(settings) != expectedAt) return false;
            settings.set(SettingsDao.K_DLV_RUN_MANUAL, RunOrderLogic.encode(next));
            if (number && next != null) {
                ContentValues v = new ContentValues();
                for (int i = 0; i < next.ids.size(); i++) {
                    v.put(DatabaseHelper.COL_DELIVERY_SEQ, i + 1);
                    db.update(DatabaseHelper.TABLE_TRANSACTIONS, v, DatabaseHelper.COL_TRX_ID + "=?",
                            new String[]{String.valueOf(next.ids.get(i))});
                }
            }
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    /**
     * 🔄 berhasil: kembali ke rute otomatis. Urutan dari jawabannya langsung ditulis di HP, karena tarikan yang lebih
     * dulu tiba tadi melewati nomor-nomor itu. @return false = kurir sudah menggeser lagi sesudah 🔄 ditekan
     */
    public boolean releaseRunManual(long at, List<String> serverOrder) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            if (!saveRunManual(at, null, false)) return false;
            for (int i = 0; i < serverOrder.size(); i++) cacheDeliverySeq(serverOrder.get(i), i + 1);
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    private static long runManualAt(SettingsDao settings) {
        RunOrderLogic.Manual m = settings.getRunManual();
        return m == null ? 0L : m.at;
    }

    /** Nomor rute yang tersimpan sekarang: id lokal → delivery_seq (0 = tanpa nomor). */
    public java.util.Map<Long, Integer> getDeliverySeqs(java.util.Collection<Long> ids) {
        java.util.Map<Long, Integer> out = new java.util.HashMap<>();
        if (ids == null || ids.isEmpty()) return out;
        try (Cursor c = dbHelper.getReadableDatabase().query(DatabaseHelper.TABLE_TRANSACTIONS,
                new String[]{DatabaseHelper.COL_TRX_ID, DatabaseHelper.COL_DELIVERY_SEQ},
                DatabaseHelper.COL_TRX_ID + " IN (" + android.text.TextUtils.join(",", ids) + ")", null, null, null, null)) {
            while (c.moveToNext()) out.put(c.getLong(0), c.isNull(1) ? 0 : c.getInt(1));
        }
        return out;
    }

    public int countDeliveryQueue() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                // Hitung identitas unik (sync_uuid/delivery_token/_id) supaya badge tidak
                // menggelembung karena salinan lokal duplikat dari satu order tersinkron.
                "SELECT COUNT(DISTINCT COALESCE(" + DatabaseHelper.COL_SYNC_UUID + ", "
                        + DatabaseHelper.COL_DELIVERY_TOKEN + ", CAST(" + DatabaseHelper.COL_TRX_ID
                        + " AS TEXT))) FROM " + DatabaseHelper.TABLE_TRANSACTIONS
                        + " WHERE " + DatabaseHelper.COL_DELIVERY_STATUS + "=?"
                        // Antrian HP ini = order belum di-route (NULL) ATAU di-route ke HP ini.
                        + " AND (" + DatabaseHelper.COL_DELIVERY_DEVICE_UUID + " IS NULL OR "
                        + DatabaseHelper.COL_DELIVERY_DEVICE_UUID + " = COALESCE((SELECT "
                        + DatabaseHelper.COL_SETTING_VALUE + " FROM " + DatabaseHelper.TABLE_SETTINGS
                        + " WHERE " + DatabaseHelper.COL_SETTING_KEY + "='sync_device_uuid'), ''))"
                        // TANPA "Pesanan Terbuka" (open_dispatch terisi & belum diklaim = rute masih
                        // kosong) — itu bukan tanggungan HP ini (tab-nya sendiri), cermin
                        // isOpenDispatch di getDeliveryQueue. Dulu ikut terhitung: kurir yang sudah
                        // "Lepas" ordernya tetap diblokir Pulang & badge menu menunjukkan antrean hantu.
                        + " AND (" + DatabaseHelper.COL_DELIVERY_DEVICE_UUID + " IS NOT NULL OR COALESCE("
                        + DatabaseHelper.COL_DELIVERY_OPEN_DISPATCH_AT + ", '') = '')",
                new String[]{Transaction.DELIVERY_PENDING})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /**
     * Antrian delivery (JUAL PENDING) terlama dulu, lengkap dengan data pelanggan
     * (nama/telepon/koordinat) untuk navigasi. Item terisi dari items_json.
     */
    /**
     * "Riwayat Pengiriman": order yang SUDAH ditandai Selesai, terbaru dulu.
     *
     * <p>Cakupannya PERANGKAT INI saja — transaksi sengaja terisolasi per-perangkat di lapisan sync
     * ({@see com.crowja.damiupos.sync.SyncEngine}), jadi HP ini memang tak pernah memegang baris
     * milik perangkat lain. Layarnya menyatakan batasan itu terang-terangan, bukan menyamarkannya.
     *
     * <p>Dua hal yang beda dari {@link #getDeliveryQueue()} dan disengaja:
     * <ul>
     *   <li>Dedup salinan memakai GROUP BY sekali-jalan, bukan subquery berkorelasi. Di antrian
     *       subquery itu murah (baris PENDING sedikit); di riwayat barisnya bisa ribuan dan
     *       subquery-per-baris terasa berat di HP lama. MIN(_id) membuat SQLite mengambil kolom
     *       polos dari baris yang menang, jadi hasilnya sama.</li>
     *   <li>Urutan memakai {@link Ts#localExpr} atas delivery_done_at. Kolom itu campur bentuk:
     *       ditulis HP sebagai waktu lokal, dan datang dari server sebagai ISO-UTC berakhiran Z.
     *       Mengurutkan teks mentahnya akan mengacak baris asal-HP dengan baris asal-web.</li>
     * </ul>
     *
     * <p>Foto bukti diberi alias eksplisit (proof_path/proof_url): nama kolom photo_path/photo_url
     * dipakai bersama tabel customers, dan tanpa alias getColumnIndex() bisa mengambil milik
     * pelanggan alih-alih milik transaksi.
     *
     * @param limit jumlah maksimum baris (0 / negatif = tanpa batas)
     */
    public List<Transaction> getDeliveryHistory(int limit) {
        List<Transaction> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String doneLocal = Ts.localExpr("t." + DatabaseHelper.COL_DELIVERY_DONE_AT);
        String sql = "SELECT t.*, MIN(t." + DatabaseHelper.COL_TRX_ID + ") AS pick_id, "
                + "c." + DatabaseHelper.COL_NAME + " AS cust_name, "
                + "c." + DatabaseHelper.COL_PHONE + " AS cust_phone, "
                + "c." + DatabaseHelper.COL_ADDRESS + " AS cust_addr, "
                + "c." + DatabaseHelper.COL_LATITUDE + " AS cust_lat, "
                + "c." + DatabaseHelper.COL_LONGITUDE + " AS cust_lng, "
                + "t." + DatabaseHelper.COL_PHOTO_PATH + " AS proof_path, "
                + "t." + DatabaseHelper.COL_PHOTO_URL + " AS proof_url "
                + "FROM " + DatabaseHelper.TABLE_TRANSACTIONS + " t "
                + "LEFT JOIN " + DatabaseHelper.TABLE_CUSTOMERS + " c ON c."
                + DatabaseHelper.COL_ID + " = t." + DatabaseHelper.COL_CUSTOMER_ID + " "
                + "WHERE t." + DatabaseHelper.COL_DELIVERY_STATUS + " = ? "
                + "GROUP BY COALESCE(t." + DatabaseHelper.COL_SYNC_UUID + ", t." + DatabaseHelper.COL_DELIVERY_TOKEN
                + ", CAST(t." + DatabaseHelper.COL_TRX_ID + " AS TEXT)) "
                + "ORDER BY " + doneLocal + " DESC, t." + DatabaseHelper.COL_TRX_ID + " DESC"
                + (limit > 0 ? " LIMIT " + limit : "");
        try (Cursor c = db.rawQuery(sql, new String[]{Transaction.DELIVERY_DONE})) {
            while (c.moveToNext()) {
                Transaction t = new Transaction();
                t.setId(getLong(c, DatabaseHelper.COL_TRX_ID));
                t.setCustomerId(getLong(c, DatabaseHelper.COL_CUSTOMER_ID));
                t.setType(getStr(c, DatabaseHelper.COL_TYPE));
                t.setJumlahGalon((int) getLong(c, DatabaseHelper.COL_JUMLAH_GALON));
                t.setTotalHarga(getDouble(c, DatabaseHelper.COL_TOTAL_HARGA));
                t.setOngkir(getDouble(c, DatabaseHelper.COL_ONGKIR));
                t.setTanggal(getStr(c, DatabaseHelper.COL_TANGGAL));
                t.setCatatan(getStr(c, DatabaseHelper.COL_CATATAN));
                t.setDeliveryStatus(getStr(c, DatabaseHelper.COL_DELIVERY_STATUS));
                t.setDeliveryQueuedAt(getStr(c, DatabaseHelper.COL_DELIVERY_QUEUED_AT));
                t.setDeliveryDoneAt(getStr(c, DatabaseHelper.COL_DELIVERY_DONE_AT));
                t.setDeliveryToken(getStr(c, DatabaseHelper.COL_DELIVERY_TOKEN));
                t.setCompletedByName(getStr(c, DatabaseHelper.COL_COMPLETED_BY_NAME));
                t.setProofPath(getStr(c, "proof_path"));
                t.setProofUrl(getStr(c, "proof_url"));
                mapCheckout(t, c);
                // Tujuan "Kirim ke" — badge leg "🧺 1/2 · Rumah" butuh namanya (layar riwayat lama tak
                // membacanya, jadi order biasa tampil persis seperti dulu).
                t.setDeliveryDestName(getStr(c, DatabaseHelper.COL_DELIVERY_DEST_NAME));
                t.setDeliveryDestLat(getDouble(c, DatabaseHelper.COL_DELIVERY_DEST_LAT));
                t.setDeliveryDestLng(getDouble(c, DatabaseHelper.COL_DELIVERY_DEST_LNG));
                t.setCustomerName(getStr(c, "cust_name"));
                t.setCustomerPhone(getStr(c, "cust_phone"));
                t.setCustomerAddress(getStr(c, "cust_addr"));
                t.setCustomerLat(getDouble(c, "cust_lat"));
                t.setCustomerLng(getDouble(c, "cust_lng"));
                list.add(t);
            }
        } catch (Exception ignored) {
            // Riwayat bersifat informatif; kegagalan baca tak boleh menjatuhkan layar.
        }

        return list;
    }

    /**
     * "⏸ Antrean Tertunda": semua order yang sedang TERTUNDA (belum kembali ke antrian aktif),
     * diurutkan menurut jadwal lanjut otomatis (yang paling dekat dulu). Sumbernya DB LOKAL, sama
     * seperti {@link #getDeliveryHistory} — kolomnya sengaja diambil sepersis mungkin supaya
     * {@code Transaction} yang dihasilkan bisa langsung dipakai untuk preview/detail biasa.
     *
     * <p>Pull transaksi per-perangkat, jadi ini HANYA bagian yang ditarik HP ini (tunda milik HP
     * lain tak pernah sampai). Saat online layar menggabungkannya dengan daftar se-cabang dari
     * server ({@code GET /api/delivery/tertunda}, lihat util.TertundaRows); ini tinggal sumber
     * luring + pemetaan uuid → baris lokal.
     */
    public List<Transaction> getTertundaQueue() {
        List<Transaction> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT t.*, "
                + "c." + DatabaseHelper.COL_NAME + " AS cust_name, "
                + "c." + DatabaseHelper.COL_PHONE + " AS cust_phone, "
                + "c." + DatabaseHelper.COL_ADDRESS + " AS cust_addr, "
                + "c." + DatabaseHelper.COL_LATITUDE + " AS cust_lat, "
                + "c." + DatabaseHelper.COL_LONGITUDE + " AS cust_lng, "
                + "c." + DatabaseHelper.COL_LOCATIONS + " AS cust_locs "
                + "FROM " + DatabaseHelper.TABLE_TRANSACTIONS + " t "
                + "LEFT JOIN " + DatabaseHelper.TABLE_CUSTOMERS + " c ON c."
                + DatabaseHelper.COL_ID + " = t." + DatabaseHelper.COL_CUSTOMER_ID + " "
                + "WHERE t." + DatabaseHelper.COL_DELIVERY_STATUS + " = ? "
                + "GROUP BY COALESCE(t." + DatabaseHelper.COL_SYNC_UUID + ", t." + DatabaseHelper.COL_DELIVERY_TOKEN
                + ", CAST(t." + DatabaseHelper.COL_TRX_ID + " AS TEXT)) "
                // Jadwal lanjut bisa bentuk lokal (tulisan HP) ATAU ISO-UTC (tarikan server) — urut
                // sebagai teks mentah salah (lihat Ts), jadi dinormalkan ke waktu lokal dulu.
                + "ORDER BY " + Ts.localExpr("t." + DatabaseHelper.COL_DELIVERY_TERTUNDA_RESUME_AT) + " ASC, t."
                + DatabaseHelper.COL_TRX_ID + " DESC";
        try (Cursor c = db.rawQuery(sql, new String[]{Transaction.DELIVERY_TERTUNDA})) {
            while (c.moveToNext()) {
                Transaction t = new Transaction();
                t.setId(getLong(c, DatabaseHelper.COL_TRX_ID));
                t.setCustomerId(getLong(c, DatabaseHelper.COL_CUSTOMER_ID));
                t.setType(getStr(c, DatabaseHelper.COL_TYPE));
                t.setJumlahGalon((int) getLong(c, DatabaseHelper.COL_JUMLAH_GALON));
                t.setTotalHarga(getDouble(c, DatabaseHelper.COL_TOTAL_HARGA));
                t.setOngkir(getDouble(c, DatabaseHelper.COL_ONGKIR));
                t.setPaymentMethod(getStr(c, DatabaseHelper.COL_PAYMENT_METHOD));
                t.setTanggal(getStr(c, DatabaseHelper.COL_TANGGAL));
                t.setCatatan(getStr(c, DatabaseHelper.COL_CATATAN));
                t.setDeliveryStatus(getStr(c, DatabaseHelper.COL_DELIVERY_STATUS));
                t.setDeliveryQueuedAt(getStr(c, DatabaseHelper.COL_DELIVERY_QUEUED_AT));
                t.setDeliveryTertundaAt(getStr(c, DatabaseHelper.COL_DELIVERY_TERTUNDA_AT));
                t.setOrderedAt(getStr(c, DatabaseHelper.COL_ORDERED_AT));
                t.setSourceWa(getStr(c, DatabaseHelper.COL_SOURCE_WA));
                t.setDeliveryTertundaResumeAt(getStr(c, DatabaseHelper.COL_DELIVERY_TERTUNDA_RESUME_AT));
                t.setDeliveryTertundaReason(getStr(c, DatabaseHelper.COL_DELIVERY_TERTUNDA_REASON));
                t.setReceiptNo(getStr(c, DatabaseHelper.COL_RECEIPT_NO));
                // Kunci gabung dengan daftar server (uuid) + aturan "baris lokal yang tak dikenal
                // server hanya tampil bila belum terdorong" (TertundaRows.merge).
                t.setSyncUuid(getStr(c, DatabaseHelper.COL_SYNC_UUID));
                t.setSyncPending(getLong(c, DatabaseHelper.COL_SYNCED) == 0);
                t.setDeliveryToken(getStr(c, DatabaseHelper.COL_DELIVERY_TOKEN));
                t.setDeliveryDestName(getStr(c, DatabaseHelper.COL_DELIVERY_DEST_NAME));
                t.setDeliveryDestLat(getDouble(c, DatabaseHelper.COL_DELIVERY_DEST_LAT));
                t.setDeliveryDestLng(getDouble(c, DatabaseHelper.COL_DELIVERY_DEST_LNG));
                resolveDestByName(t, getStr(c, "cust_locs"));
                t.setLastManualEditAt(getStr(c, DatabaseHelper.COL_LAST_MANUAL_EDIT_AT));
                t.setVoidRequestPendingAt(getStr(c, DatabaseHelper.COL_VOID_REQUEST_PENDING_AT));
                t.setComplainedAt(getStr(c, DatabaseHelper.COL_COMPLAINED_AT));
                t.setChatSessionAt(getStr(c, DatabaseHelper.COL_CHAT_SESSION_AT));
                t.setDeliveryProofRequired(getLong(c, DatabaseHelper.COL_DELIVERY_PROOF_REQUIRED) != 0);
                mapGalonType(t, c);
                // 🧺 Leg checkout multi-lokasi — badge k/N di daftar ini juga (tiap leg baris sendiri:
                // ditunda/dilanjutkan per baris, tak ada kaskade ke leg saudara).
                mapCheckout(t, c);
                String itemsJson = getStr(c, DatabaseHelper.COL_ITEMS_JSON);
                if (itemsJson != null) t.setItems(TransactionItem.listFromJson(itemsJson));
                t.setCustomerName(getStr(c, "cust_name"));
                t.setCustomerPhone(getStr(c, "cust_phone"));
                t.setCustomerAddress(getStr(c, "cust_addr"));
                t.setCustomerLat(getDouble(c, "cust_lat"));
                t.setCustomerLng(getDouble(c, "cust_lng"));
                list.add(t);
            }
        } catch (Exception ignored) {
            // Daftar tertunda bersifat informatif; kegagalan baca tak boleh menjatuhkan layar.
        }

        return list;
    }

    /**
     * "Resume" dari Antrean Tertunda: kembalikan order ke antrian aktif (PENDING) SEKARANG, di luar
     * jadwal lanjut otomatisnya. delivery_queued_at digeser ke waktu sekarang supaya posisi
     * antriannya wajar (FIFO) — bukan menyerobot lewat jadwal lama. Ditulis lewat syncUpdate → baris
     * jadi kotor & terdorong ke server pada sinkron berikutnya, sama seperti startDelivery/stopDelivery.
     */
    public void resumeTertunda(long trxId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_DELIVERY_STATUS, Transaction.DELIVERY_PENDING);
        v.put(DatabaseHelper.COL_DELIVERY_QUEUED_AT, DatabaseHelper.nowIso());
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)});
    }

    /**
     * "Jadwalkan Ulang" dari Antrean Tertunda: geser jadwal lanjut otomatis (delivery_tertunda_resume_at)
     * ke waktu baru TANPA mengubah status — order tetap TERTUNDA sampai jadwal barunya tiba.
     */
    public void rescheduleTertunda(long trxId, String resumeAtDb) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_DELIVERY_TERTUNDA_RESUME_AT, resumeAtDb);
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)});
    }

    public List<Transaction> getDeliveryQueue() {
        List<Transaction> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        // ⏰ BATAS ANTAR AKTIF (cermin DeliveryPlanner.deadlineActive & Reports di web): bukan AMBIL GALON,
        // batasnya HARI INI (tanggal lokal — server bisa mengirim ISO-UTC "…Z"), dan level ⚡ > 0
        // (staf ⚡ Batal / turun ke 0 = keluar dari urutan batas antar, sama aturan TOP).
        String dueLocal = Ts.localExpr("t." + DatabaseHelper.COL_DELIVERY_DUE_AT);
        String dlActive = "COALESCE(t." + DatabaseHelper.COL_TYPE + ",'') <> '" + Transaction.TYPE_KEMBALI
                + "' AND COALESCE(t." + DatabaseHelper.COL_DELIVERY_PRIORITY_LEVEL + ",0) > 0"
                + " AND COALESCE(t." + DatabaseHelper.COL_DELIVERY_DUE_AT + ",'') <> ''"
                + " AND date(" + dueLocal + ") = date('now','localtime')";
        // Peringkat = jam berangkat paling lambat (lokal); belum dihitung server → batas − 35 menit
        // (DL_DEFAULT_TRAVEL_MIN + DL_SERVICE_MIN + DL_BUFFER_MIN). Kecil = paling mendesak.
        String dlRank = "COALESCE(NULLIF(" + Ts.localExpr("t." + DatabaseHelper.COL_DELIVERY_DEPART_BY)
                + ",''), datetime(" + dueLocal + ",'-"
                + (DeliveryPlanner.DL_DEFAULT_TRAVEL_MIN + DeliveryPlanner.DL_SERVICE_MIN
                        + DeliveryPlanner.DL_BUFFER_MIN) + " minutes'))";
        String sql = "SELECT t.*, c." + DatabaseHelper.COL_NAME + " AS cust_name, "
                + "c." + DatabaseHelper.COL_PHONE + " AS cust_phone, "
                + "c." + DatabaseHelper.COL_ADDRESS + " AS cust_addr, "
                + "c." + DatabaseHelper.COL_LATITUDE + " AS cust_lat, "
                + "c." + DatabaseHelper.COL_LONGITUDE + " AS cust_lng, "
                + "c." + DatabaseHelper.COL_LOCATIONS + " AS cust_locs, "
                // Foto rumah (lokal ATAU terunggah) — untuk tanda "data belum lengkap" di kartu antrian.
                + "c." + DatabaseHelper.COL_PHOTO_URL + " AS cust_photo, "
                + "c." + DatabaseHelper.COL_PHOTO_PATH + " AS cust_photo_path, "
                // Pelanggan PRIORITAS aktif (cermin Customer.isPriority): ditandai & belum dibatalkan.
                // Dinormalkan ke waktu lokal dulu: priority_at kerap ISO-UTC dari server sedangkan
                // priority_cleared_at ditulis HP dalam waktu lokal ({@link Ts#localExpr}).
                + "(CASE WHEN c." + DatabaseHelper.COL_PRIORITY_AT + " IS NOT NULL AND (c."
                + DatabaseHelper.COL_PRIORITY_CLEARED_AT + " IS NULL OR "
                + Ts.localExpr("c." + DatabaseHelper.COL_PRIORITY_CLEARED_AT) + " < "
                + Ts.localExpr("c." + DatabaseHelper.COL_PRIORITY_AT)
                + ") THEN 1 "
                // ✨ Prioritas Dinamis (butir dari kriteria server) juga = pelanggan prioritas.
                + "WHEN c." + DatabaseHelper.COL_DYNAMIC_PRIORITIES + " IS NOT NULL AND c."
                + DatabaseHelper.COL_DYNAMIC_PRIORITIES + " NOT IN ('', '[]') THEN 1 ELSE 0 END) AS cust_priority, "
                // ⚡ Prioritas PENGIRIMAN ini saja (ditandai operator web) — turunan untuk ORDER BY.
                + "(CASE WHEN t." + DatabaseHelper.COL_DELIVERY_PRIORITY_AT + " IS NOT NULL AND t."
                + DatabaseHelper.COL_DELIVERY_PRIORITY_AT + " <> '' THEN 1 ELSE 0 END) AS ord_priority, "
                // ⏰ Batas antar aktif + peringkatnya (NULL bila tak aktif → tak mengganggu kunci lain).
                + "(CASE WHEN " + dlActive + " THEN 1 ELSE 0 END) AS dl_active, "
                + "(CASE WHEN " + dlActive + " THEN " + dlRank + " END) AS dl_rank, "
                + "(CASE WHEN " + dlActive + " THEN " + dueLocal + " END) AS dl_due "
                + "FROM " + DatabaseHelper.TABLE_TRANSACTIONS + " t "
                + "LEFT JOIN " + DatabaseHelper.TABLE_CUSTOMERS + " c ON c."
                + DatabaseHelper.COL_ID + " = t." + DatabaseHelper.COL_CUSTOMER_ID + " "
                + "WHERE t." + DatabaseHelper.COL_DELIVERY_STATUS + "=? "
                // Antrian HP ini = order belum di-route (NULL) ATAU di-route ke HP ini (Efisiensikan
                // Delivery). Order yang di-route ke HP lain tetap ada lokal (asal) tapi disembunyikan.
                + "AND (t." + DatabaseHelper.COL_DELIVERY_DEVICE_UUID + " IS NULL OR t."
                + DatabaseHelper.COL_DELIVERY_DEVICE_UUID + " = COALESCE((SELECT "
                + DatabaseHelper.COL_SETTING_VALUE + " FROM " + DatabaseHelper.TABLE_SETTINGS
                + " WHERE " + DatabaseHelper.COL_SETTING_KEY + "='sync_device_uuid'), '')) "
                // Dedup salinan lokal dari SATU order tersinkron: identitas = sync_uuid, fallback
                // delivery_token, fallback _id. Tampilkan hanya baris _id terkecil per identitas.
                // Dua order yang benar-benar berbeda punya uuid+token beda → tetap tampil dua-duanya.
                + "AND t." + DatabaseHelper.COL_TRX_ID + " = (SELECT MIN(t2." + DatabaseHelper.COL_TRX_ID
                + ") FROM " + DatabaseHelper.TABLE_TRANSACTIONS + " t2 WHERE t2."
                + DatabaseHelper.COL_DELIVERY_STATUS + " = t." + DatabaseHelper.COL_DELIVERY_STATUS
                + " AND COALESCE(t2." + DatabaseHelper.COL_SYNC_UUID + ", t2." + DatabaseHelper.COL_DELIVERY_TOKEN
                + ", CAST(t2." + DatabaseHelper.COL_TRX_ID + " AS TEXT)) = COALESCE(t."
                + DatabaseHelper.COL_SYNC_UUID + ", t." + DatabaseHelper.COL_DELIVERY_TOKEN
                + ", CAST(t." + DatabaseHelper.COL_TRX_ID + " AS TEXT))) "
                // Urutan antrian = PERSIS Reports::deliveryList di web (owner 2026-10-15: "yang benar
                // urutan web"), dari kunci terkuat:
                //  1) order "AMBIL GALON SAJA" (transaksi KEMBALI dijemput kurir) SELALU paling bawah;
                //  2) ⏰ BATAS ANTAR aktif hari ini, jam berangkat paling lambat terdekat dulu (lalu
                //     batasnya) — owner 2026-10-29 (kasus "Ayam Geprek Sawahan"), di atas ⭐ & ⚡;
                //  3) ⭐ pelanggan prioritas — sengaja DI ATAS ⚡ (keputusan owner 2026-07-27);
                //  4) ⚡ LEVEL prioritas order ("PRIORITAS ×N"), terbesar dulu (ord_priority hanya
                //     cadangan selama level baris lama belum tertarik dari server);
                //  5) di dalam tiap grup, FIFO (delivery_queued_at). Tanpa jarak GPS & tanpa kunci
                //     "terlambat" — web tak memakainya, jadi HP pun tidak.
                + "ORDER BY (CASE WHEN t." + DatabaseHelper.COL_TYPE + "='" + Transaction.TYPE_KEMBALI
                + "' THEN 1 ELSE 0 END) ASC, dl_active DESC, dl_rank ASC, dl_due ASC, cust_priority DESC, COALESCE(t."
                + DatabaseHelper.COL_DELIVERY_PRIORITY_LEVEL + ",0) DESC, ord_priority DESC, "
                + Ts.localExpr("t." + DatabaseHelper.COL_DELIVERY_QUEUED_AT) + " ASC, t."
                + DatabaseHelper.COL_TRX_ID + " ASC";
        try (Cursor c = db.rawQuery(sql, new String[]{Transaction.DELIVERY_PENDING})) {
            while (c.moveToNext()) {
                Transaction t = new Transaction();
                t.setId(getLong(c, DatabaseHelper.COL_TRX_ID));
                t.setCustomerId(getLong(c, DatabaseHelper.COL_CUSTOMER_ID));
                t.setType(getStr(c, DatabaseHelper.COL_TYPE));
                t.setJumlahGalon((int) getLong(c, DatabaseHelper.COL_JUMLAH_GALON));
                t.setTotalHarga(getDouble(c, DatabaseHelper.COL_TOTAL_HARGA));
                t.setOngkir(getDouble(c, DatabaseHelper.COL_ONGKIR));
                t.setPaymentMethod(getStr(c, DatabaseHelper.COL_PAYMENT_METHOD));
                t.setPaymentConfirmedAt(getStr(c, DatabaseHelper.COL_PAYMENT_CONFIRMED_AT));
                t.setPaymentProofUrl(getStr(c, DatabaseHelper.COL_PAYMENT_PROOF_URL));
                t.setGalonOwnership(getStr(c, DatabaseHelper.COL_GALON_OWNERSHIP));
                t.setCatatan(getStr(c, DatabaseHelper.COL_CATATAN));
                t.setDeliveryStatus(getStr(c, DatabaseHelper.COL_DELIVERY_STATUS));
                // Kunci pasangan galon kembali (getReturnedGalonForSale): tanpa ini isian awalnya selalu 0
                // dan "Selesai" menghapus pengembalian yang sudah tercatat.
                t.setTanggal(getStr(c, DatabaseHelper.COL_TANGGAL));
                t.setDeliveryQueuedAt(getStr(c, DatabaseHelper.COL_DELIVERY_QUEUED_AT));
                t.setDeliveryTertundaAt(getStr(c, DatabaseHelper.COL_DELIVERY_TERTUNDA_AT));
                t.setOrderedAt(getStr(c, DatabaseHelper.COL_ORDERED_AT));
                t.setSourceWa(getStr(c, DatabaseHelper.COL_SOURCE_WA));
                t.setDeliveryTertundaResumeAt(getStr(c, DatabaseHelper.COL_DELIVERY_TERTUNDA_RESUME_AT));
                // "Pesanan Terbuka" MASIH terbuka = kolom terisi DAN belum diklaim (delivery_device_uuid
                // masih kosong) — kolom mentahnya sendiri PERMANEN (server tak pernah meng-null-kannya
                // lagi setelah diklaim, lihat Reports::resumeDueTertunda di web), jadi cek dua-duanya di
                // sini persis seperti shapeQueueRow di web (kolom mentah ADA di cursor via SELECT t.*,
                // tapi TIDAK dipetakan ke field Java tersendiri — hanya dipakai sesaat di sini).
                String openAt = getStr(c, DatabaseHelper.COL_DELIVERY_OPEN_DISPATCH_AT);
                String routedTo = getStr(c, DatabaseHelper.COL_DELIVERY_DEVICE_UUID);
                t.setDeliveryOpenDispatchAt((openAt != null && routedTo == null) ? openAt : null);
                // Badge ✏️/🗑️ "sudah pernah diubah" — server-authoritative, dibaca apa adanya.
                t.setLastManualEditAt(getStr(c, DatabaseHelper.COL_LAST_MANUAL_EDIT_AT));
                t.setVoidRequestPendingAt(getStr(c, DatabaseHelper.COL_VOID_REQUEST_PENDING_AT));
                t.setComplainedAt(getStr(c, DatabaseHelper.COL_COMPLAINED_AT));
                t.setChatSessionAt(getStr(c, DatabaseHelper.COL_CHAT_SESSION_AT));
                // Badge "🤝 📷" — foto bukti Selesai wajib per-order (pesanan reseller), pull-only.
                t.setDeliveryProofRequired(getLong(c, DatabaseHelper.COL_DELIVERY_PROOF_REQUIRED) != 0);
                mapGalonType(t, c);
                // Reseller order ini — dipakai preview untuk mencari foto lokasi reseller bila
                // tujuannya "Reseller: …" (lihat DeliveryQueueActivity.resolveResellerDestLocation).
                t.setResellerId(getLong(c, DatabaseHelper.COL_TRX_RESELLER_ID));
                t.setDeliveryToken(getStr(c, DatabaseHelper.COL_DELIVERY_TOKEN));
                // Lokasi tujuan terpilih (multi-lokasi) — SELECT t.* sudah memuatnya.
                t.setDeliveryDestName(getStr(c, DatabaseHelper.COL_DELIVERY_DEST_NAME));
                t.setDeliveryDestLat(getDouble(c, DatabaseHelper.COL_DELIVERY_DEST_LAT));
                t.setDeliveryDestLng(getDouble(c, DatabaseHelper.COL_DELIVERY_DEST_LNG));
                resolveDestByName(t, getStr(c, "cust_locs"));
                // 🧺 Leg checkout multi-lokasi → badge "k/N · tujuan" di kartu antrean (dari baris INI saja).
                mapCheckout(t, c);
                String itemsJson = getStr(c, DatabaseHelper.COL_ITEMS_JSON);
                if (itemsJson != null) t.setItems(TransactionItem.listFromJson(itemsJson));
                t.setCustomerName(getStr(c, "cust_name"));
                t.setCustomerPhone(getStr(c, "cust_phone"));
                // Koordinat pelanggan disisipkan ke item lewat field display.
                t.setCustomerLat(getDouble(c, "cust_lat"));
                t.setCustomerLng(getDouble(c, "cust_lng"));
                t.setCustomerAddress(getStr(c, "cust_addr"));
                t.setCustomerPriority(getLong(c, "cust_priority") == 1);   // badge ⭐ di kartu antrian
                // ⚡ Prioritas pengiriman ini saja (ditandai operator di web) + alasannya.
                // Urutan manual dari Strategi Pengiriman (disusun di web) — dipakai DeliveryPlanner.
                t.setDeliverySeq((int) getLong(c, DatabaseHelper.COL_DELIVERY_SEQ));
                t.setOrderPriorityAt(getStr(c, DatabaseHelper.COL_DELIVERY_PRIORITY_AT));
                t.setPriorityLevel((int) getLong(c, DatabaseHelper.COL_DELIVERY_PRIORITY_LEVEL));
                t.setFailedCount((int) getLong(c, DatabaseHelper.COL_DELIVERY_FAILED_COUNT));   // ❗ Gagal Kirim Nx
                t.setDeliveryNotBefore(getStr(c, DatabaseHelper.COL_DELIVERY_NOT_BEFORE));       // ⏳ kirim mulai
                t.setDeliveryNotBeforeReason(getStr(c, DatabaseHelper.COL_DELIVERY_NOT_BEFORE_REASON));
                t.setOrderPriorityReason(getStr(c, DatabaseHelper.COL_DELIVERY_PRIORITY_REASON));
                t.setOrderPriorityBy(getStr(c, DatabaseHelper.COL_DELIVERY_PRIORITY_BY));
                // ⏰ Batas Antar + jam berangkat paling lambat (server-authoritative, apa adanya).
                t.setDeliveryDueAt(getStr(c, DatabaseHelper.COL_DELIVERY_DUE_AT));
                t.setDeliveryDepartBy(getStr(c, DatabaseHelper.COL_DELIVERY_DEPART_BY));
                t.setDeliveryDueTarget(getLong(c, DatabaseHelper.COL_DELIVERY_DUE_IS_TARGET) != 0);   // 🚰 target, bukan janji
                // Data pelanggan tujuan belum lengkap (foto ATAU koordinat) → kartu antrian ditandai ❗
                // + berkedip. Umum / tanpa customer_id dikecualikan (memang tak berkoordinat/foto).
                String custPhoto = getStr(c, "cust_photo");
                String custPhotoPath = getStr(c, "cust_photo_path");
                boolean hasPhoto = (custPhoto != null && !custPhoto.isEmpty())
                        || (custPhotoPath != null && !custPhotoPath.isEmpty());
                boolean hasCoord = t.getCustomerLat() != 0 || t.getCustomerLng() != 0;
                boolean realCust = t.getCustomerId() > 0
                        && !CustomerDao.UMUM_NAME.equalsIgnoreCase(t.getCustomerName());
                // Foto lokasi TUJUAN (bukan sembarang foto pelanggan) — Customer.hasPhotoForDest.
                boolean destPhoto = hasPhoto;
                if (realCust && !t.isResellerDestination()) {
                    com.crowja.damiupos.model.Customer pc = new com.crowja.damiupos.model.Customer();
                    pc.setPhotoUrl(custPhoto);
                    pc.setPhotoPath(custPhotoPath);
                    pc.setLocations(CustomerDao.parseLocations(getStr(c, "cust_locs")));
                    destPhoto = pc.hasPhotoForDest(t.getDeliveryDestName());
                }
                boolean missing = realCust && !destPhoto && !DestPhotoMemo.recentlyTaken(t.getCustomerId(), t.getDeliveryDestName());
                t.setCustomerNoPhoto(missing);
                t.setDestPhotoMissing(missing && !Transaction.TYPE_KEMBALI.equals(t.getType()));
                t.setCustomerNoCoord(realCust && !hasCoord);
                list.add(t);
            }
        }
        return list;
    }

    /** Tandai order Selesai: status DONE + waktu selesai = sekarang (durasi terhitung). */
    public boolean markDelivered(long trxId) {
        return markDelivered(trxId, false);
    }

    /**
     * Seperti {@link #markDelivered(long)}, tapi bila {@code revokeCredit} true (setting cabang aktif
     * & data pelanggan tak lengkap saat Selesaikan) juga menstempel credit_grace_until =
     * sekarang + 24 jam. Disinkron ke server; server yang mengeluarkan galonnya dari kredit staf
     * setelah tenggang lewat & data masih belum lengkap.
     *
     * <p>Order yang sudah DONE tak ditulis ulang: waktu selesai & nama penyelesai yang pertama adalah
     * faktanya, dan menekan Selesai pada kartu basi tak boleh memindahkannya ke orang/jam lain.
     *
     * @return false bila ordernya sudah selesai atau tak ada lagi di HP ini
     */
    public boolean markDelivered(long trxId, boolean revokeCredit) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            try (Cursor c = db.query(DatabaseHelper.TABLE_TRANSACTIONS,
                    new String[]{DatabaseHelper.COL_DELIVERY_STATUS},
                    DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)}, null, null, null)) {
                if (!c.moveToFirst() || Transaction.DELIVERY_DONE.equals(c.getString(0))) return false;
            }
            writeDelivered(db, trxId, revokeCredit);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        notePickupDuty(trxId);
        return true;
    }

    /**
     * 📥 Galon Kembali Wajib: pesanan antar ini baru selesai → catat untuk ditanyakan (PickupDutyGate) ke staf
     * yang menyelesaikannya. Di sini, bukan di layar antrean, karena "Simpan & Selesaikan" dan leg checkout
     * tak pernah melewati layar itu. Kegagalannya tak boleh menggagalkan Selesai yang sudah tersimpan.
     */
    private void notePickupDuty(long trxId) {
        try {
            SettingsDao sdao = new SettingsDao(dbHelper);
            if (!new com.crowja.damiupos.sync.SyncSettings(sdao).isPickupDutyEnabled()) return;
            Transaction t = getById(trxId);
            if (t == null || !Transaction.TYPE_JUAL.equals(t.getType())) return;
            String uuid = getSyncUuidById(trxId);
            double[] p = destPoint(trxId);
            if (uuid == null || uuid.isEmpty() || p == null) return;
            String staff = new UserDao(dbHelper).getSyncUuidById(sdao.getCurrentUserId());
            PickupDutyStore.Pending d = new PickupDutyStore.Pending();
            d.saleUuid = uuid;
            d.saleName = t.getCustomerName() != null ? t.getCustomerName() : "";
            d.saleGalon = t.getJumlahGalon();
            d.lat = p[0];
            d.lng = p[1];
            d.doneAt = Ts.local(DatabaseHelper.nowIso());
            d.staffUuid = staff != null ? staff : "";
            new PickupDutyStore(sdao).addPending(d);
        } catch (RuntimeException e) {
            android.util.Log.w("TransactionDao", "catatan galon kembali wajib gagal", e);
        }
    }

    /** Jumlah galon order {@code uuid} yang BELUM terkirim ke server; -1 = sudah terkirim / tak ada. */
    public int unsyncedGalon(String uuid) {
        try (Cursor c = dbHelper.getReadableDatabase().query(DatabaseHelper.TABLE_TRANSACTIONS,
                new String[]{DatabaseHelper.COL_JUMLAH_GALON},
                DatabaseHelper.COL_SYNC_UUID + "=? AND " + DatabaseHelper.COL_SYNCED + "=0",
                new String[]{uuid}, null, null, null)) {
            return c.moveToFirst() ? c.getInt(0) : -1;
        }
    }

    /**
     * Titik tujuan antar {lat, lng}: "Kirim ke" terpilih → lokasi bernama itu → koordinat pelanggan (aturan
     * Reports::destCoords di web); null bila tak bertitik. {@link #getById} tak memetakan keduanya.
     */
    public double[] destPoint(long trxId) {
        try (Cursor c = dbHelper.getReadableDatabase().rawQuery("SELECT t.*, c." + DatabaseHelper.COL_LATITUDE
                + " AS cust_lat, c." + DatabaseHelper.COL_LONGITUDE + " AS cust_lng, c."
                + DatabaseHelper.COL_LOCATIONS + " AS cust_locs FROM " + DatabaseHelper.TABLE_TRANSACTIONS + " t LEFT JOIN "
                + DatabaseHelper.TABLE_CUSTOMERS + " c ON c." + DatabaseHelper.COL_ID + " = t."
                + DatabaseHelper.COL_CUSTOMER_ID + " WHERE t." + DatabaseHelper.COL_TRX_ID + "=?",
                new String[]{String.valueOf(trxId)})) {
            if (!c.moveToFirst()) return null;
            Transaction t = new Transaction();
            t.setDeliveryDestName(getStr(c, DatabaseHelper.COL_DELIVERY_DEST_NAME));
            t.setDeliveryDestLat(getDouble(c, DatabaseHelper.COL_DELIVERY_DEST_LAT));
            t.setDeliveryDestLng(getDouble(c, DatabaseHelper.COL_DELIVERY_DEST_LNG));
            resolveDestByName(t, getStr(c, "cust_locs"));
            t.setCustomerLat(getDouble(c, "cust_lat"));
            t.setCustomerLng(getDouble(c, "cust_lng"));
            return DeliveryPlanner.hasGeo(t) ? new double[]{DeliveryPlanner.lat(t), DeliveryPlanner.lng(t)} : null;
        }
    }

    private void writeDelivered(SQLiteDatabase db, long trxId, boolean revokeCredit) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_DELIVERY_STATUS, Transaction.DELIVERY_DONE);
        v.put(DatabaseHelper.COL_DELIVERY_DONE_AT, DatabaseHelper.nowIso());
        // Atribusi penyelesai: kurir yang menandai Selesai (bisa ≠ pembuat order, mis.
        // order disusun admin di web lalu diantar staf ini). Disinkron ke dashboard.
        SettingsDao sdao = new SettingsDao(dbHelper);
        String courier = sdao.getCurrentUserName();
        if (courier != null && !courier.isEmpty()) {
            v.put(DatabaseHelper.COL_COMPLETED_BY_NAME, courier);
        }
        // KREDIT GALON: bila order belum ber-kurir (delivery_staff_id=0, mis. disusun di web saat tak
        // ada yang absen di perangkat) & JUAL, stempel KURIR yang menyelesaikan sebagai delivery_staff_id
        // → disinkron jadi staff_uuid (Ref SyncEngine). Poin penjualan galon jatuh ke staf yang benar-
        // benar mengantar (identitas login HP = kebenaran, walau lupa absen), bukan operator web.
        // Cermin aturan PEMBUATAN: hanya JUAL, non-marketing, user tersinkron; TAK menimpa kredit
        // yang sudah ada (delivery_staff_id>0 = penjual asli). Server tak menimpa (staff_uuid sudah terisi).
        long uid = sdao.getCurrentUserId();
        if (uid > 0) {
            long existingStaff = -1;
            String type = null;
            Cursor c = db.query(DatabaseHelper.TABLE_TRANSACTIONS,
                    new String[]{DatabaseHelper.COL_DELIVERY_STAFF_ID, DatabaseHelper.COL_TYPE},
                    DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)}, null, null, null, "1");
            if (c.moveToFirst()) {
                existingStaff = c.getLong(0);
                type = c.getString(1);
            }
            c.close();
            if (existingStaff <= 0 && Transaction.TYPE_JUAL.equals(type)) {
                UserDao userDao = new UserDao(dbHelper);
                User op = userDao.getById(uid);
                String staffUuid = userDao.getSyncUuidById(uid);   // null = belum tersinkron → jangan atribusi
                if ((op == null || !op.isMarketing()) && staffUuid != null && !staffUuid.isEmpty()) {
                    v.put(DatabaseHelper.COL_DELIVERY_STAFF_ID, uid);
                }
            }
        }
        if (revokeCredit) {
            v.put(DatabaseHelper.COL_CREDIT_GRACE_UNTIL,
                    DatabaseHelper.isoFrom(System.currentTimeMillis() + 24L * 60 * 60 * 1000));
        }
        // Order selesai → stempel "sedang dikerjakan" ikut dimatikan, supaya dashboard tak menyorot
        // order yang sudah kelar (dan tak menyisakan stempel basi bila nanti dibuka lagi).
        v.put(DatabaseHelper.COL_DELIVERY_STARTED_CLEARED_AT, DatabaseHelper.nowIso());
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)});

        // Gift yang dilekatkan ke order ini (lihat CustomerGiftDao) baru SUNGGUH diberikan sekarang —
        // galonnya baru benar-benar sampai ke tangan pelanggan di titik ini, bukan saat ordernya
        // sekadar dibuat/diantre. Cermin App\Support\DeliveryComplete::apply di web.
        String doneTrxUuid = getSyncUuidById(trxId);
        if (doneTrxUuid != null && !doneTrxUuid.isEmpty()) {
            new CustomerGiftDao(dbHelper).finalizeAttachedForTransaction(doneTrxUuid);
        }
        // 📞 Kunjungan Follow Up selesai = pelanggan sudah di-follow up (keluar dari daftar Follow Up).
        Transaction done = getById(trxId);
        if (done != null && done.isVisitTask() && done.getCustomerId() > 0) {
            new CustomerDao(dbHelper).markFollowedUp(done.getCustomerId());
        }
    }

    /** Order yang sudah Selesai jangan ditandai kotor lagi oleh ▶/Kembali yang terlambat. */
    private static final String NOT_DONE =
            "COALESCE(" + DatabaseHelper.COL_DELIVERY_STATUS + ",'')<>'" + Transaction.DELIVERY_DONE + "'";

    /**
     * ▶ JALANKAN pengiriman ini: stempel "sedang dikerjakan" (dashboard menyorot kartunya). Ditulis
     * lewat syncUpdate → baris jadi kotor & terdorong ke server pada sinkron berikutnya.
     *
     * <p>Berhenti ditulis sebagai stempel TERSENDIRI ({@link #stopDelivery}), bukan meng-NULL-kan
     * kolom ini: push HP MEMBUANG kolom bernilai null dari payload, jadi pembatalan yang ditulis
     * sebagai NULL tak akan pernah sampai ke server. Cermin priority_at/priority_cleared_at.</p>
     */
    public void startDelivery(long trxId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_DELIVERY_STARTED_AT, DatabaseHelper.nowIso());
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=? AND " + NOT_DONE, new String[]{String.valueOf(trxId)});
    }

    /**
     * Simpan path lokal foto BUKTI SELESAI (delivery_proof_required). Update POLOS — tanpa bump
     * edited_at/synced: photo_path lokal-saja (tak pernah di-push; MediaUploader membacanya untuk
     * unggah, lalu menstempel photo_url + synced=0 sendiri). markDelivered yang menyusul sudah
     * men-dirty baris utk push status Selesai.
     */
    public void setDeliveryProofPath(long trxId, String path) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_PHOTO_PATH, path);
        db.update(DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)});
    }

    /** Berhenti mengerjakan order ini (tombol Kembali) — stempel penutup; lihat {@link #startDelivery}. */
    public void stopDelivery(long trxId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_DELIVERY_STARTED_CLEARED_AT, DatabaseHelper.nowIso());
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=? AND " + NOT_DONE, new String[]{String.valueOf(trxId)});
    }

    /**
     * Keluarkan order dari rit karena SERVER yang mengubahnya (dijadwalkan ulang / batal / dipindah / selesai
     * pihak lain). Tanpa stempel edit: baris lokal masih versi lama, jadi {@link #stopDelivery} di sini akan
     * mendorong versi lama itu dan membatalkan keputusan server.
     */
    public void dropFromRun(long trxId) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_DELIVERY_STARTED_CLEARED_AT, DatabaseHelper.nowIso());
        dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)});
    }

    /**
     * Cerminkan "Gagal & Jadwalkan Ulang" yang BARU SAJA diterima server ke baris lokal, tanpa menunggu
     * sinkron. Keputusan server, jadi TIDAK ditandai kotor: stempel lokal baru bisa mengalahkan server
     * di LWW dan mengembalikan order ke antrean. Pull berikutnya menimpa dengan nilai server.
     */
    public void mirrorFailedReschedule(long trxId, String resumeAtDb, String reason) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_DELIVERY_STATUS, Transaction.DELIVERY_TERTUNDA);
        v.put(DatabaseHelper.COL_DELIVERY_TERTUNDA_AT, DatabaseHelper.nowIso());
        v.put(DatabaseHelper.COL_DELIVERY_TERTUNDA_RESUME_AT, resumeAtDb);
        v.put(DatabaseHelper.COL_DELIVERY_TERTUNDA_REASON, reason);
        v.putNull(DatabaseHelper.COL_DELIVERY_STARTED_AT);
        v.putNull(DatabaseHelper.COL_DELIVERY_STARTED_CLEARED_AT);
        v.put(DatabaseHelper.COL_DELIVERY_SEQ, 0);
        // synced TIDAK disentuh: baris yang masih menunggu terkirim (mis. galon/harga baru diubah) tetap
        // harus terdorong — memaksanya 1 membuat perubahan itu hilang diam-diam.
        dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)});
    }

    /**
     * Cerminkan klaim "Pesanan Terbuka" (POST /api/delivery/claim) yang BARU SAJA sukses ke baris
     * LOKAL, SEGERA — server yang menyimpan klaim itu sendiri, jadi ini murni cache optimistik supaya
     * order langsung terlihat "milik perangkat ini" (isOpenDispatch()==false, ikut getDeliveryQueue()
     * lewat cabang "= perangkat ini") tanpa menunggu siklus sinkron berikutnya. delivery_device_uuid
     * SERVER-AUTHORITATIVE (di-skip dari push HP) jadi menulisnya lokal di sini aman — pull berikutnya
     * cuma menegaskan ulang nilai yang sama (atau mengoreksi bila klaim ternyata gagal di sela waktu).
     */
    public void markClaimedLocally(long trxId, String deviceUuid) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_DELIVERY_DEVICE_UUID, deviceUuid);
        // Update polos: edited_at baru pada salinan yang mungkin basi akan mengalahkan suntingan web di LWW.
        db.update(DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)});
    }

    private static long getLong(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        return i >= 0 && !c.isNull(i) ? c.getLong(i) : 0;
    }

    private static double getDouble(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        return i >= 0 && !c.isNull(i) ? c.getDouble(i) : 0;
    }

    private static String getStr(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        return i >= 0 ? c.getString(i) : null;
    }

    /** Trio checkout multi-lokasi dari cursor ber-{@code t.*} (kolom absen/NULL → order biasa). */
    private static void mapCheckout(Transaction t, Cursor c) {
        t.setCheckoutUuid(getStr(c, DatabaseHelper.COL_CHECKOUT_UUID));
        t.setCheckoutSeq((int) getLong(c, DatabaseHelper.COL_CHECKOUT_SEQ));
        t.setCheckoutSize((int) getLong(c, DatabaseHelper.COL_CHECKOUT_SIZE));
    }

    /** Jenis galon (server-authoritative) dari cursor ber-{@code t.*} — kolom absen/NULL → null. */
    private static void mapGalonType(Transaction t, Cursor c) {
        t.setGalonType(getStr(c, DatabaseHelper.COL_GALON_TYPE));
        t.setGalonTypeSource(getStr(c, DatabaseHelper.COL_GALON_TYPE_SOURCE));
        t.setGalonSpec(getStr(c, DatabaseHelper.COL_GALON_SPEC));
        int gc = c.getColumnIndex(DatabaseHelper.COL_GALON_COMMISSION);
        t.setGalonCommission(gc >= 0 && !c.isNull(gc) ? c.getDouble(gc) : null);
        t.setGalonCommissionSource(getStr(c, DatabaseHelper.COL_GALON_COMMISSION_SOURCE));
    }

    /**
     * Simpan jenis galon hasil "🚰 Ubah Jenis Galon" (jawaban server) ke baris LOKAL tanpa menandainya
     * kotor/edited_at: kolom ini milik server (push di-skip), jadi cukup cermin agar kartu langsung berubah
     * sebelum pull berikutnya membawa nilai yang sama.
     */
    public void applyGalonTypeLocal(long trxId, String type, String source, String specJson) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_GALON_TYPE, type);
        v.put(DatabaseHelper.COL_GALON_TYPE_SOURCE, source);
        v.put(DatabaseHelper.COL_GALON_SPEC, specJson);
        dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_ID + " = ?", new String[]{String.valueOf(trxId)});
    }

    /**
     * Komplain AKTIF (perlu ditangani): pesanan BELUM selesai (PENDING/Tertunda), ATAU pelanggan menulis lagi SESUDAH
     * pesanan diselesaikan dan sesudah komplain ditandai ditangani (produk tak sesuai, salah lokasi, galon bocor, …).
     * Cermin App\Support\ComplaintWindow::isActive di server.
     */
    public static boolean isComplaintActive(Transaction t) {
        String s = t.getDeliveryStatus();
        boolean pending = Transaction.DELIVERY_PENDING.equals(s) || Transaction.DELIVERY_TERTUNDA.equals(s);
        long resolved = Ts.millisOrMin(t.getComplaintResolvedAt());
        // Pesanan belum selesai: aktif, kecuali sudah ditandai ditangani / dibersihkan admin (aktif lagi bila pelanggan menulis lagi).
        if (pending && resolved == Long.MIN_VALUE) return true;
        long last = Ts.millisOrMin(t.getComplaintLastInboundAt());
        if (last == Long.MIN_VALUE) return false;
        long floor = Math.max(pending ? Long.MIN_VALUE : Ts.millisOrMin(t.getDeliveryDoneAt()), resolved);
        return last > floor;
    }

    /**
     * Badge menu Masalah: komplain aktif + masalah terbuka di perangkat ini (definisi SAMA dengan {@link #isComplaintActive}),
     * ditambah eskalasi grup staf (🤝 [DIJANJIKAN KE TIM] dkk.) yang belum ditandai selesai.
     */
    public int countActiveComplaints() {
        SettingsDao sd = new SettingsDao(dbHelper);
        com.crowja.damiupos.model.User me = new UserDao(dbHelper).getById(sd.getCurrentUserId());
        return getActiveIssues().size() + com.crowja.damiupos.IssueReminder.openStaffEscalationCount(sd,
                com.crowja.damiupos.IssueReminder.hasBranchRole(me));
    }

    /** Komplain aktif + masalah terbuka (digabung per order; catatan masalah menempel di komplain yang sama). */
    public List<Transaction> getActiveIssues() {
        java.util.LinkedHashMap<Long, Transaction> m = new java.util.LinkedHashMap<>();
        for (Transaction t : getComplaintOrders(600)) if (isComplaintActive(t)) m.put(t.getId(), t);
        for (Transaction p : getProblemOrders(600)) {
            Transaction same = m.get(p.getId());
            if (same != null) same.setProblemNote(p.getProblemNote());
            else m.put(p.getId(), p);
        }
        return new ArrayList<>(m.values());
    }

    /** Waktu kegiatan komplain terakhir (pesan masuk terakhir, kalau tak ada saat ditandai) — dasar pengelompokan hari. */
    public static String complaintActivityAt(Transaction t) {
        String last = t.getComplaintLastInboundAt();
        return last != null && !last.trim().isEmpty() ? last : t.getComplainedAt();
    }

    /**
     * Semua pesanan yang pernah dikomplain di perangkat ini, kegiatan terbaru dulu (maks {@code limit}). Aktif/selesai
     * ditentukan pemanggil lewat {@link #isComplaintActive}. Transaksi terisolasi per perangkat di lapisan sync, jadi
     * baris lokal = milik perangkat ini.
     */
    public List<Transaction> getComplaintOrders(int limit) {
        List<Transaction> list = new ArrayList<>();
        String sql = "SELECT t.*, c." + DatabaseHelper.COL_NAME + " AS cust_name, c." + DatabaseHelper.COL_PHONE
                + " AS cust_phone, c." + DatabaseHelper.COL_ADDRESS + " AS cust_addr, c." + DatabaseHelper.COL_LATITUDE
                + " AS cust_lat, c." + DatabaseHelper.COL_LONGITUDE + " AS cust_lng FROM " + DatabaseHelper.TABLE_TRANSACTIONS
                + " t LEFT JOIN " + DatabaseHelper.TABLE_CUSTOMERS + " c ON t." + DatabaseHelper.COL_CUSTOMER_ID
                + " = c." + DatabaseHelper.COL_ID + " WHERE t.type='JUAL' AND COALESCE(t." + DatabaseHelper.COL_COMPLAINED_AT
                + ", '') != '' ORDER BY COALESCE(t." + DatabaseHelper.COL_COMPLAINT_LAST_INBOUND_AT + ", t."
                + DatabaseHelper.COL_COMPLAINED_AT + ") DESC LIMIT " + Math.max(1, limit);
        try (Cursor c = dbHelper.getReadableDatabase().rawQuery(sql, null)) {
            while (c.moveToNext()) {
                Transaction t = cursorToTransaction(c);
                t.setCustomerName(getStr(c, "cust_name"));
                t.setCustomerPhone(getStr(c, "cust_phone"));
                t.setCustomerAddress(getStr(c, "cust_addr"));
                t.setCustomerLat(getDouble(c, "cust_lat"));
                t.setCustomerLng(getDouble(c, "cust_lng"));
                // cursorToTransaction tak memetakan kolom-kolom ini: tanpa itu semua komplain terbaca "Selesai".
                t.setDeliveryStatus(getStr(c, DatabaseHelper.COL_DELIVERY_STATUS));
                t.setDeliveryDoneAt(getStr(c, DatabaseHelper.COL_DELIVERY_DONE_AT));
                t.setComplaintLastInboundAt(getStr(c, DatabaseHelper.COL_COMPLAINT_LAST_INBOUND_AT));
                t.setComplaintResolvedAt(getStr(c, DatabaseHelper.COL_COMPLAINT_RESOLVED_AT));
                list.add(t);
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    /**
     * MASALAH terbuka pada antrean perangkat ini (selain komplain): permintaan void menunggu keputusan, pesanan tertunda
     * (beserta alasannya), dan data pelanggan yang ditandai bermasalah. Hanya order JUAL yang masih PENDING/TERTUNDA;
     * ringkasannya di {@link Transaction#getProblemNote()}. Aktif selama kondisinya ada.
     */
    public List<Transaction> getProblemOrders(int limit) {
        List<Transaction> list = new ArrayList<>();
        // MASALAH = eskalasi AI terkait transaksi (ringkasan dari server, cache IssueReminder.escalations).
        final java.util.Map<String, String> esc = com.crowja.damiupos.IssueReminder.escalations(new SettingsDao(dbHelper));
        if (esc.isEmpty()) return list;
        StringBuilder in = new StringBuilder();
        for (String u : esc.keySet()) {
            if (in.length() > 0) in.append(',');
            in.append('\'').append(u.replace("'", "")).append('\'');
        }
        String sql = "SELECT t.*, c." + DatabaseHelper.COL_NAME + " AS cust_name, c." + DatabaseHelper.COL_PHONE
                + " AS cust_phone, c." + DatabaseHelper.COL_ADDRESS + " AS cust_addr FROM " + DatabaseHelper.TABLE_TRANSACTIONS
                + " t LEFT JOIN " + DatabaseHelper.TABLE_CUSTOMERS + " c ON t." + DatabaseHelper.COL_CUSTOMER_ID
                + " = c." + DatabaseHelper.COL_ID + " WHERE t." + DatabaseHelper.COL_SYNC_UUID + " IN (" + in + ") LIMIT "
                + Math.max(1, limit);
        try (Cursor c = dbHelper.getReadableDatabase().rawQuery(sql, null)) {
            while (c.moveToNext()) {
                Transaction t = cursorToTransaction(c);
                t.setCustomerName(getStr(c, "cust_name"));
                t.setCustomerPhone(getStr(c, "cust_phone"));
                t.setCustomerAddress(getStr(c, "cust_addr"));
                t.setDeliveryStatus(getStr(c, DatabaseHelper.COL_DELIVERY_STATUS));
                t.setDeliveryQueuedAt(getStr(c, DatabaseHelper.COL_DELIVERY_QUEUED_AT));
                t.setDeliveryTertundaAt(getStr(c, DatabaseHelper.COL_DELIVERY_TERTUNDA_AT));
                t.setDeliveryDoneAt(getStr(c, DatabaseHelper.COL_DELIVERY_DONE_AT));
                t.setComplaintLastInboundAt(getStr(c, DatabaseHelper.COL_COMPLAINT_LAST_INBOUND_AT));
                t.setComplaintResolvedAt(getStr(c, DatabaseHelper.COL_COMPLAINT_RESOLVED_AT));
                String sum = esc.get(getStr(c, DatabaseHelper.COL_SYNC_UUID));
                t.setProblemNote(problemNoteOf(sum));
                list.add(t);
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    /** Catatan masalah di kartu dari ringkasan server (satu baris, maks 200 huruf). */
    public static String problemNoteOf(String summary) {
        String sum = summary == null ? "" : summary.replaceAll("\\s+", " ").trim();
        if (sum.length() > 200) sum = sum.substring(0, 200) + "…";
        return "🤖 Eskalasi AI" + (sum.isEmpty() ? "" : ": " + sum);
    }

    /** Cermin lokal penandaan "ditangani" (server-authoritative: tak menandai baris kotor / edited_at). */
    public void setComplaintResolvedLocal(long trxId, String isoUtc) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_COMPLAINT_RESOLVED_AT, isoUtc);
        dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_ID + " = ?", new String[]{String.valueOf(trxId)});
    }

    /** Pembaca kolom per NAMA (absen/NULL → null / 0) — Cursor di produksi, Map di uji JVM. */
    interface ColumnReader {
        String str(String col);
        double dbl(String col);
    }

    private static ColumnReader reader(final Cursor c) {
        return new ColumnReader() {
            @Override public String str(String col) { return getStr(c, col); }
            @Override public double dbl(String col) { return getDouble(c, col); }
        };
    }

    /**
     * Kolom PENGIRIMAN satu leg checkout: status & jadwalnya, tujuan "Kirim ke", perangkat penangan.
     * Dipakai {@link #getByCheckoutUuid} — struk gabungan ("Bayar per lokasi: Rumah Rp8.000 · Kedai
     * Rp15.000") dan "Simpan & Selesaikan" (hanya leg PENDING milik perangkat ini) butuh semuanya.
     *
     * <p>SENGAJA tidak dipasang di {@link #cursorToTransaction}: pemanggil order tunggalnya (daftar
     * transaksi, getById di struk, dst.) selama ini menerima null untuk kolom-kolom ini, dan
     * mengisinya diam-diam mengubah perilaku mereka (badge status di TransactionAdapter, bendera
     * "queued" gift di struk). Perbaikan di sana harus disengaja, bukan efek samping checkout.
     */
    static void mapLegDelivery(Transaction t, ColumnReader r) {
        t.setDeliveryStatus(r.str(DatabaseHelper.COL_DELIVERY_STATUS));
        t.setDeliveryQueuedAt(r.str(DatabaseHelper.COL_DELIVERY_QUEUED_AT));
        t.setDeliveryTertundaAt(r.str(DatabaseHelper.COL_DELIVERY_TERTUNDA_AT));
        t.setDeliveryTertundaResumeAt(r.str(DatabaseHelper.COL_DELIVERY_TERTUNDA_RESUME_AT));
        t.setDeliveryOpenDispatchAt(r.str(DatabaseHelper.COL_DELIVERY_OPEN_DISPATCH_AT));
        t.setDeliveryDoneAt(r.str(DatabaseHelper.COL_DELIVERY_DONE_AT));
        t.setCompletedByName(r.str(DatabaseHelper.COL_COMPLETED_BY_NAME));
        t.setDeliveryDestName(r.str(DatabaseHelper.COL_DELIVERY_DEST_NAME));
        t.setDeliveryDestLat(r.dbl(DatabaseHelper.COL_DELIVERY_DEST_LAT));
        t.setDeliveryDestLng(r.dbl(DatabaseHelper.COL_DELIVERY_DEST_LNG));
        t.setAssignedDeviceUuid(r.str(DatabaseHelper.COL_ASSIGNED_DEVICE_UUID));
        t.setDeliveryDeviceUuid(r.str(DatabaseHelper.COL_DELIVERY_DEVICE_UUID));
    }

    // ----------------------------------------------------------- 🧺 Checkout multi-lokasi

    /**
     * Leg checkout {@code checkoutUuid} yang ADA DI HP INI, urut checkout_seq (leg utama dulu). Hanya
     * JUAL; salinan lokal kembar dari leg yang sama (seq sama) dibuang, yang _id terkecil menang.
     *
     * <p><b>BISA TIDAK LENGKAP.</b> Leg yang dirutekan ke perangkat lain tak pernah ditarik HP ini
     * (pull terisolasi per perangkat). Lengkap HANYA di HP pembuat checkout; HP kurir sering memegang
     * satu leg saja. Jangan dipakai menyimpulkan identitas/jumlah saudara leg (pakai checkout_size)
     * atau mengecualikan hutang saudara (pakai CustomerDebtDao, berbasis customer_debts.checkout_uuid).
     *
     * <p>Tiap leg membawa kolom pengirimannya ({@link #mapLegDelivery}: status, tujuan "Kirim ke",
     * perangkat penangan) — beda dari {@link #getById} yang tak memetakannya.
     */
    public List<Transaction> getByCheckoutUuid(String checkoutUuid) {
        List<Transaction> list = new ArrayList<>();
        if (checkoutUuid == null || checkoutUuid.trim().isEmpty()) return list;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT t.*, c.name AS customer_name, c.phone AS customer_phone, p.name AS product_name, " +
                "c." + DatabaseHelper.COL_LOCATIONS + " AS cust_locs " +
                "FROM transactions t " +
                "JOIN customers c ON t.customer_id = c._id " +
                "LEFT JOIN products p ON t.product_id = p._id " +
                "WHERE t." + DatabaseHelper.COL_CHECKOUT_UUID + " = ? AND t.type = ? " +
                "ORDER BY t." + DatabaseHelper.COL_CHECKOUT_SEQ + " ASC, t._id ASC";
        java.util.Set<Integer> seenSeq = new java.util.HashSet<>();
        try (Cursor cursor = db.rawQuery(query, new String[]{checkoutUuid.trim(), Transaction.TYPE_JUAL})) {
            ColumnReader r = reader(cursor);
            while (cursor.moveToNext()) {
                Transaction t = cursorToTransaction(cursor);
                if (!seenSeq.add(t.getCheckoutSeq())) continue;   // salinan lokal kembar leg yang sama
                mapLegDelivery(t, r);
                // Leg web/agen bisa membawa NAMA tujuan saja → koordinat dari lokasi bernama itu.
                resolveDestByName(t, getStr(cursor, "cust_locs"));
                list.add(t);
            }
        }
        return list;
    }

    /**
     * 🧺 Pintu tagih hutang LAMA untuk leg {@code t} — cermin {@code DebtBalance::oldDebtDoor}, dinilai
     * dari leg yang ADA di HP ini ({@link com.crowja.damiupos.checkout.CheckoutStrukText#oldDebtDoor}:
     * leg ber-seq lebih kecil yang tak dikenal dianggap masih terbuka). Order tunggal → di sini.
     * Dipakai popup Selesai (prefill + "Total harus diterima") dan {@link #applyDeliveryAdjustment}.
     */
    public com.crowja.damiupos.checkout.CheckoutStrukText.DebtDoor oldDebtDoor(Transaction t) {
        if (t == null || !t.isCheckoutLeg()) {
            return com.crowja.damiupos.checkout.CheckoutStrukText.oldDebtDoor(0, 0, null, null);
        }
        List<com.crowja.damiupos.checkout.CheckoutStrukText.Leg> legs = new ArrayList<>();
        for (Transaction s : getByCheckoutUuid(t.getCheckoutUuid())) {
            com.crowja.damiupos.checkout.CheckoutStrukText.Leg l =
                    new com.crowja.damiupos.checkout.CheckoutStrukText.Leg();
            l.seq = s.getCheckoutSeq();
            l.destName = s.getDeliveryDestName();
            l.deliveryStatus = s.getDeliveryStatus();
            legs.add(l);
        }
        return com.crowja.damiupos.checkout.CheckoutStrukText.oldDebtDoor(
                t.getCheckoutSeq(), t.getCheckoutSize(), t.getDeliveryDestName(), legs);
    }

    /**
     * sync_uuid leg checkout yang ADA DI HP INI (urut seq) — termasuk baris yang menanyakannya.
     * LOKAL SAJA, lihat peringatan {@link #getByCheckoutUuid}: cukup untuk struk gabungan di HP
     * pembuat, TIDAK untuk logika uang di pintu kurir.
     */
    public List<String> getCheckoutSiblingUuids(String checkoutUuid) {
        List<String> out = new ArrayList<>();
        if (checkoutUuid == null || checkoutUuid.trim().isEmpty()) return out;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(DatabaseHelper.TABLE_TRANSACTIONS,
                new String[]{DatabaseHelper.COL_SYNC_UUID},
                DatabaseHelper.COL_CHECKOUT_UUID + "=? AND " + DatabaseHelper.COL_TYPE + "=? AND "
                        + DatabaseHelper.COL_SYNC_UUID + " IS NOT NULL",
                new String[]{checkoutUuid.trim(), Transaction.TYPE_JUAL}, null, null,
                DatabaseHelper.COL_CHECKOUT_SEQ + " ASC, " + DatabaseHelper.COL_TRX_ID + " ASC")) {
            while (c.moveToNext()) {
                String u = c.getString(0);
                if (u != null && !u.isEmpty() && !out.contains(u)) out.add(u);
            }
        }
        return out;
    }

    // -- Tanggal: campuran 2 format --
    // tanggal bisa tersimpan sebagai UTC ISO ("…Z", hasil sinkron dari server) ATAU
    // wall-clock LOKAL "yyyy-MM-dd HH:mm:ss" (dibuat langsung di perangkat). Untuk
    // pengelompokan "hari ini"/rentang tanggal, baris UTC HARUS dikonversi ke waktu
    // lokal dulu — kalau tidak, transaksi sore (yang di UTC jatuh ke tanggal kemarin)
    // hilang dari filter "Hari Ini". Baris lokal dibiarkan apa adanya.
    private static String localDt(String col) {
        return "(CASE WHEN " + col + " LIKE '%Z' THEN datetime(" + col + ",'localtime') ELSE " + col + " END)";
    }
    /** date() atas wall-clock lokal kolom tanggal (lihat {@link #localDt}). */
    private static String localDate(String col) { return "date(" + localDt(col) + ")"; }
    /** strftime('%Y-%m') atas wall-clock lokal kolom tanggal. */
    private static String localMonth(String col) { return "strftime('%Y-%m'," + localDt(col) + ")"; }

    /**
     * Nomor order harian per cabang (reset tiap hari): urutan transaksi JUAL ini di antara
     * JUAL pada hari kalender LOKAL yang sama, diurut waktu lokal (tanggal). Aturan yang
     * SAMA dipakai di web dashboard agar nomornya identik. 0 = bukan JUAL / tidak ada.
     */
    public int dailyOrderNo(long trxId) {
        if (trxId <= 0) return 0;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String ld = localDt(DatabaseHelper.COL_TANGGAL);
        String id = DatabaseHelper.COL_TRX_ID;
        String tbl = DatabaseHelper.TABLE_TRANSACTIONS;
        String arg = String.valueOf(trxId);
        String sql = "SELECT COUNT(*) FROM " + tbl + " WHERE type='JUAL'"
                + " AND (SELECT type FROM " + tbl + " WHERE " + id + "=?)='JUAL'"
                + " AND date(" + ld + ") = (SELECT date(" + ld + ") FROM " + tbl + " WHERE " + id + "=?)"
                + " AND " + ld + " <= (SELECT " + ld + " FROM " + tbl + " WHERE " + id + "=?)";
        try (Cursor c = db.rawQuery(sql, new String[]{arg, arg, arg})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /** Jumlah galon AKTUAL yang kembali pada tugas Galon Kembali (KEMBALI) — diisi kurir saat Selesai. */
    public void setPickupQty(long id, int qty) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_JUMLAH_GALON, Math.max(0, qty));
        v.put(DatabaseHelper.COL_EDITED_AT, DatabaseHelper.editStamp());
        v.put(DatabaseHelper.COL_SYNCED, 0);
        dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=? AND " + DatabaseHelper.COL_TYPE + "='" + Transaction.TYPE_KEMBALI + "'",
                new String[]{String.valueOf(id)});
    }

    /**
     * Hapus (void) transaksi beserta semua yang LAHIR darinya — cermin
     * {@code TransactionController::voidTransaction} di web. Server hanya menghapus baris yang tombstone-nya
     * dikirim, jadi hutang, pemakaian cashback & saldo komisi, dan galon kembali berpasangan harus dibatalkan di sini.
     */
    public int delete(long id) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            String trxUuid = getSyncUuidById(id);
            // Penjualannya batal → piutang yang lahir dari penjualan itu ikut batal. Tombstone (bukan
            // hard delete) supaya penghapusannya menyebar ke server & perangkat lain; baris PEMBAYARAN
            // tak disentuh (cicilan yang terlanjur diterima tetap fakta, sisa hutang jatuh ke 0 sendiri).
            new CustomerDebtDao(dbHelper).voidForTransaction(trxUuid);
            // Saldo cashback yang membayarnya kembali ke pelanggan.
            new CustomerCashbackDao(dbHelper).voidUsageForTransaction(trxUuid);
            // Begitu juga saldo komisi reseller (termasuk pencairan berupa air).
            try (Cursor c = db.query(DatabaseHelper.TABLE_TRANSACTIONS,
                    new String[]{DatabaseHelper.COL_CHECKOUT_UUID, DatabaseHelper.COL_CATATAN},
                    DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(id)}, null, null, null)) {
                if (c.moveToFirst()) {
                    new ResellerWithdrawalDao(dbHelper).releaseForSale(db, trxUuid, c.getString(0),
                            com.crowja.damiupos.util.DoorSettlement.saldoKomisiUsed(c.getString(1)));
                }
            }
            // Galon kembali berpasangan: penjualannya batal, pengembaliannya tak boleh tetap terhitung.
            for (long kid : pairedReturnIds(db, id)) {
                dbHelper.syncDelete(db, DatabaseHelper.TABLE_TRANSACTIONS, "transactions",
                        DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(kid)});
            }
            // 🎁 Gift yang baru DILEKATKAN ke penjualan ini dilepas SEBELUM barisnya hilang — tanpa ini
            // gift menunjuk transaksi yang sudah dihapus dan lenyap selamanya dari daftar pending.
            releaseAttachedGifts(db, id, trxUuid);
            int n = dbHelper.syncDelete(db, DatabaseHelper.TABLE_TRANSACTIONS, "transactions",
                    DatabaseHelper.COL_TRX_ID + "=?",
                    new String[]{String.valueOf(id)});
            db.setTransactionSuccessful();
            return n;
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Syarat SQL baris KEMBALI pasangan sebuah JUAL: pelanggan + waktu + penanda catatan. Waktunya
     * dibandingkan sebagai WAKTU LOKAL — salinan yang ditarik dari server berbentuk "…T…Z", sedangkan yang
     * ditulis HP memakai jam dinding, jadi pasangan yang sama bisa berbeda teks.
     * Argumen: customer_id, lalu tanggal JUAL lewat {@link #pairKey}.
     */
    private static final String PAIRED_RETURN_WHERE = DatabaseHelper.COL_CUSTOMER_ID + "=? AND "
            + DatabaseHelper.COL_TYPE + "='" + Transaction.TYPE_KEMBALI + "' AND "
            + Ts.localExpr(DatabaseHelper.COL_TANGGAL) + "=?"
            + " AND (" + DatabaseHelper.COL_CATATAN + "='Tukar botol galon' OR "
            + DatabaseHelper.COL_CATATAN + " LIKE 'Galon kembali dari penjualan%')";

    /** Stempel dalam waktu lokal, bentuk yang dibandingkan {@link Ts#localExpr}; tak terurai → apa adanya. */
    private static String pairKey(String tanggal) {
        String local = Ts.local(tanggal);
        return !local.isEmpty() ? local : (tanggal != null ? tanggal : "");
    }

    /**
     * _id KEMBALI berpasangan milik JUAL {@code jualId}. Kosong bila ada JUAL LAIN pelanggan itu pada detik
     * yang sama: tanpa kunci eksplisit tak bisa dipastikan pengembalian itu milik yang mana.
     */
    private List<Long> pairedReturnIds(SQLiteDatabase db, long jualId) {
        List<Long> ids = new ArrayList<>();
        long customerId = 0;
        String tanggal = "";
        try (Cursor c = db.query(DatabaseHelper.TABLE_TRANSACTIONS,
                new String[]{DatabaseHelper.COL_TYPE, DatabaseHelper.COL_CUSTOMER_ID, DatabaseHelper.COL_TANGGAL},
                DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(jualId)}, null, null, null)) {
            if (c.moveToFirst() && Transaction.TYPE_JUAL.equals(c.getString(0))) {
                customerId = c.getLong(1);
                tanggal = pairKey(c.getString(2));
            }
        }
        if (customerId <= 0 || tanggal.isEmpty()) return ids;
        String[] args = {String.valueOf(customerId), tanggal};
        try (Cursor c = db.rawQuery("SELECT COUNT(DISTINCT COALESCE(" + DatabaseHelper.COL_SYNC_UUID + ","
                + DatabaseHelper.COL_TRX_ID + ")) FROM " + DatabaseHelper.TABLE_TRANSACTIONS + " WHERE "
                + DatabaseHelper.COL_CUSTOMER_ID + "=? AND " + DatabaseHelper.COL_TYPE + "='" + Transaction.TYPE_JUAL
                + "' AND " + Ts.localExpr(DatabaseHelper.COL_TANGGAL) + "=?", args)) {
            if (c.moveToFirst() && c.getInt(0) > 1) return ids;
        }
        try (Cursor c = db.query(DatabaseHelper.TABLE_TRANSACTIONS, new String[]{DatabaseHelper.COL_TRX_ID},
                PAIRED_RETURN_WHERE, args, null, null, DatabaseHelper.COL_TRX_ID)) {
            while (c.moveToNext()) ids.add(c.getLong(0));
        }
        return ids;
    }

    /** Leg saudara kandidat ahli waris gift (lihat {@link #pickGiftHeir}). */
    static final class GiftHeirCandidate {
        final int seq;
        final String uuid;
        final String deliveryStatus;

        GiftHeirCandidate(int seq, String uuid, String deliveryStatus) {
            this.seq = seq;
            this.uuid = uuid;
            this.deliveryStatus = deliveryStatus;
        }
    }

    /**
     * Ahli waris gift leg checkout yang di-void: leg saudara ber-seq TERKECIL yang masih di antrean
     * (PENDING/TERTUNDA) — hanya leg seperti itu yang nanti ditandai Selesai lalu menuntaskan gift-nya
     * (markDelivered → finalizeAttachedForTransaction). Leg yang sudah Selesai/tanpa antrean tak
     * pernah menuntaskannya lagi, jadi bukan ahli waris. Salinan kembar leg yang di-void (sync_uuid
     * sama) dilewati. Null = tak ada → gift kembali pending.
     */
    static String pickGiftHeir(List<GiftHeirCandidate> legs, String voidedUuid) {
        if (legs == null) return null;
        String voided = voidedUuid != null ? voidedUuid.trim() : "";
        GiftHeirCandidate best = null;
        for (GiftHeirCandidate l : legs) {
            if (l == null || l.uuid == null || l.uuid.trim().isEmpty()) continue;
            if (l.uuid.trim().equals(voided)) continue;
            if (!Transaction.DELIVERY_PENDING.equals(l.deliveryStatus)
                    && !Transaction.DELIVERY_TERTUNDA.equals(l.deliveryStatus)) continue;
            if (best == null || l.seq < best.seq) best = l;
        }
        return best != null ? best.uuid.trim() : null;
    }

    /**
     * Nilai pending_transaction_uuid gift terlekat setelah transaksinya di-void: uuid ahli waris
     * (gift CUSTOM ikut pindah ke leg saudara) atau "" = kembali pending. Gift PRODUK selalu kembali
     * pending: wujudnya baris item Rp 0 di leg yang batal, jadi tak bisa "ikut" ke leg lain — popup
     * gift produk menawarkannya lagi di JUAL berikutnya.
     */
    static String giftAttachmentAfterVoid(boolean productGift, String heirUuid) {
        if (productGift || heirUuid == null || heirUuid.trim().isEmpty()) return "";
        return heirUuid.trim();
    }

    /**
     * 🎁 Void penjualan → gift yang DILEKATKAN padanya ({@code pending_transaction_uuid}, belum
     * {@code redeemed_at}) dilepas: leg checkout menyerahkan gift CUSTOM ke ahli warisnya
     * ({@link #pickGiftHeir}, dari leg saudara yang ADA DI HP INI saja); selain itu kembali pending.
     * Gift yang sudah TUNTAS tak disentuh — sudah sungguh diserahkan. Cermin
     * App\Support\Gifts::detachForTransaction di web (critique downstream #5).
     *
     * <p>"Lepas" ditulis sebagai STRING KOSONG, bukan NULL: push HP membuang kolom null (server tak
     * pernah tahu → lekatan lama hidup lagi saat pull), sedangkan "" ikut terkirim lalu menjadi NULL
     * di server lewat middleware global ConvertEmptyStringsToNull. Di HP, "" sudah berarti "belum
     * dilekatkan" (CustomerGiftDao.NOT_ATTACHED). redeemed_by_name ikut dikosongkan saat kembali
     * pending: keputusan pemberiannya ikut batal bersama penjualannya.
     */
    private void releaseAttachedGifts(SQLiteDatabase db, long trxId, String trxUuid) {
        if (trxUuid == null || trxUuid.trim().isEmpty()) return;
        List<long[]> gifts = new ArrayList<>();   // {giftId, 1 = produk}
        try (Cursor c = db.query(DatabaseHelper.TABLE_CUSTOMER_GIFTS,
                new String[]{DatabaseHelper.COL_ID, DatabaseHelper.COL_GIFT_ITEM_TYPE},
                DatabaseHelper.COL_GIFT_PENDING_TRX_UUID + "=? AND (" + DatabaseHelper.COL_GIFT_REDEEMED_AT
                        + " IS NULL OR " + DatabaseHelper.COL_GIFT_REDEEMED_AT + "='')",
                new String[]{trxUuid.trim()}, null, null, null)) {
            while (c.moveToNext()) {
                gifts.add(new long[]{c.getLong(0), "product".equals(c.getString(1)) ? 1 : 0});
            }
        }
        if (gifts.isEmpty()) return;
        String heir = checkoutGiftHeir(db, trxId, trxUuid.trim());
        for (long[] g : gifts) {
            String target = giftAttachmentAfterVoid(g[1] == 1, heir);
            ContentValues v = new ContentValues();
            v.put(DatabaseHelper.COL_GIFT_PENDING_TRX_UUID, target);
            if (target.isEmpty()) v.put(DatabaseHelper.COL_GIFT_REDEEMED_BY, "");
            dbHelper.syncUpdate(db, DatabaseHelper.TABLE_CUSTOMER_GIFTS, v,
                    DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(g[0])});
        }
    }

    /** Ahli waris gift untuk transaksi {@code trxId} bila ia leg checkout; null untuk order biasa. */
    private String checkoutGiftHeir(SQLiteDatabase db, long trxId, String trxUuid) {
        String co = null;
        int seq = 0, size = 0;
        try (Cursor c = db.query(DatabaseHelper.TABLE_TRANSACTIONS,
                new String[]{DatabaseHelper.COL_CHECKOUT_UUID, DatabaseHelper.COL_CHECKOUT_SEQ,
                        DatabaseHelper.COL_CHECKOUT_SIZE},
                DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)}, null, null, null)) {
            if (c.moveToFirst()) {
                co = c.isNull(0) ? null : c.getString(0);
                seq = c.isNull(1) ? 0 : c.getInt(1);
                size = c.isNull(2) ? 0 : c.getInt(2);
            }
        }
        if (!com.crowja.damiupos.checkout.CheckoutConstants.isValidTrio(co, seq, size)) return null;
        List<GiftHeirCandidate> legs = new ArrayList<>();
        try (Cursor c = db.query(DatabaseHelper.TABLE_TRANSACTIONS,
                new String[]{DatabaseHelper.COL_CHECKOUT_SEQ, DatabaseHelper.COL_SYNC_UUID,
                        DatabaseHelper.COL_DELIVERY_STATUS},
                DatabaseHelper.COL_CHECKOUT_UUID + "=? AND " + DatabaseHelper.COL_TYPE + "=? AND "
                        + DatabaseHelper.COL_TRX_ID + "<>?",
                new String[]{co.trim(), Transaction.TYPE_JUAL, String.valueOf(trxId)}, null, null, null)) {
            while (c.moveToNext()) {
                legs.add(new GiftHeirCandidate(c.isNull(0) ? 0 : c.getInt(0), c.getString(1), c.getString(2)));
            }
        }
        return pickGiftHeir(legs, trxUuid);
    }

    /**
     * Timpa catatan transaksi (dipakai untuk menempelkan penanda seperti "[BAYAR HUTANG Rp ...]"
     * SESUDAH barisnya tersimpan — nominal yang benar-benar tercatat baru diketahui setelah DAO
     * memagarinya terhadap sisa hutang). syncUpdate bump edited_at + synced=0 -> LWW ke server.
     */
    public int updateCatatan(long trxId, String catatan) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_CATATAN, catatan != null ? catatan : "");

        return dbHelper.syncUpdate(dbHelper.getWritableDatabase(), DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)});
    }

    /** Edit terbatas (staf operator): ubah metode pembayaran transaksi JUAL. syncUpdate bump edited_at
     *  + synced=0 → LWW ke server & perangkat lain. Nominal/total tidak berubah. */
    /**
     * KOREKSI LAPANGAN saat menyelesaikan order ("Ubah" pada popup konfirmasi Selesai): produk &
     * jumlah aktual, galon kembali, metode bayar, dan Cash Bon. Cermin
     * {@code App\Support\DeliveryFinalize} di web.
     *
     * <p>Total DIHITUNG ULANG dari baris item + ongkir yang sudah tersimpan — angka dari form tak
     * dipercaya. Transaksi KEMBALI berpasangan diselaraskan ke {@code returnQty} memakai aturan
     * pencocokan yang sama dengan {@link #getReturnedGalonForSale} (pelanggan + tanggal PERSIS +
     * penanda catatan), jadi tanggalnya sengaja TIDAK digeser.</p>
     *
     * <p>CASH BON = pintasan "Jumlah Dibayar" = 0 (uang belum diterima sama sekali).</p>
     *
     * <p><b>Jumlah Dibayar (bayar sebagian).</b> {@code paidAmount} boleh {@code null} (jalur lama:
     * HUTANG eksplisit di dropdown = piutang penuh) atau berupa nominal yang BENAR-BENAR diterima
     * sekarang. Bila kurang dari total tagihan — sedikit ATAU nol — selisihnya otomatis dihitung
     * ulang jadi piutang lewat {@link CustomerDebtDao}, dengan nominal SELISIHNYA saja (bukan selalu
     * total penuh). Bagian yang benar-benar diterima tetap tercatat pada metode bayar pilihan
     * operator; total_harga TIDAK dikurangi (piutang adalah cara catat, bukan diskon). Cermin
     * {@code App\Support\DeliveryFinalize} di server.</p>
     *
     * <p>Tagihan penjualan = total − saldo cashback − saldo komisi yang sudah membayarnya
     * ({@link com.crowja.damiupos.util.DoorSettlement}); hutang & penanda dihitung dari situ.</p>
     *
     * @return jumlah baris transaksi yang berubah (0 = transaksi tak ditemukan)
     */
    public int applyDeliveryAdjustment(long trxId, java.util.List<TransactionItem> items, int returnQty,
                                       String paymentMethod, boolean cashBon, Double paidAmount,
                                       String cashBonReason, String byName) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            int n = adjustDelivery(db, trxId, items, returnQty, paymentMethod, cashBon, paidAmount,
                    cashBonReason, byName);
            db.setTransactionSuccessful();
            return n;
        } finally {
            db.endTransaction();
        }
    }

    private int adjustDelivery(SQLiteDatabase db, long trxId, java.util.List<TransactionItem> items, int returnQty,
                               String paymentMethod, boolean cashBon, Double paidAmount,
                               String cashBonReason, String byName) {
        Transaction t = getById(trxId);
        if (t == null) return 0;

        // Item tak dikirim = tak dikoreksi: galon, total, dan kolom botol tersimpan dipakai apa adanya (sama
        // dengan DeliveryFinalize). Menghitung ulang dari baris bisa menggeser angka yang tak diubah siapa pun.
        boolean corrected = items != null && !items.isEmpty();
        if (!corrected) items = t.getItems();
        int galon = 0;      // galon AIR — baris 🍶 botol tak dihitung (kind ikut terbawa lewat fromJson/toJson)
        int bottles = 0;
        double itemTotal = 0;
        if (items != null) {
            for (TransactionItem it : items) {
                if (it == null || it.jumlah <= 0) continue;
                if (it.isBottle()) bottles += it.jumlah;
                else if (!it.isFreeSuffix()) galon += it.jumlah;   // baris "(Bonus)" tak masuk jumlah_galon
                itemTotal += it.getSubtotal();
            }
        }
        // Ongkir Per Galon dikalikan jumlah galon AIR; borongan datar. Aturannya sama dgn saat transaksi
        // dibuat — kalau tidak, mengoreksi jumlah galon diam-diam salah menagih ongkirnya.
        double ongkir = Transaction.ONGKIR_PER_GALON.equals(t.getOngkirType())
                ? t.getOngkir() * galon : t.getOngkir();
        // Baris lama tanpa baris botol: uang botol BELI (harga_botol × galon) dilipat ke total di luar items.
        // Pesanan "[JUAL BOTOL KOSONG]" lama (items kosong) tetap bernilai botolnya.
        int legacyBottles = 0;
        if (bottles <= 0 && t.legacyBottleValue() > 0) {
            legacyBottles = galon > 0 ? galon : t.getJumlahGalon();
            if (galon <= 0) galon = legacyBottles;
        }
        double total = itemTotal + ongkir
                + (legacyBottles > 0 ? Math.max(0, t.getHargaBotolGalon()) * legacyBottles : 0);
        total -= Math.min(Math.max(0, t.getDiskon()), Math.max(0, total));   // diskon tersimpan tetap berlaku
        if (!corrected) total = t.getTotalHarga();

        // CASH BON = pintasan "diterima Rp0". Bila paidAmount tak dikirim sama sekali (jalur lama),
        // jatuh ke perilaku HUTANG-eksplisit: piutang penuh hanya bila dropdown pembayarannya HUTANG.
        Double received = cashBon ? Double.valueOf(0.0) : paidAmount;
        String payment = paymentMethod;
        // HUTANG SEBELUMNYA — tagihan di pintu = penjualan ini + piutang lama, persis seperti yang
        // dicetak di struk. Baris milik transaksi INI dikecualikan supaya tak terhitung dua kali &
        // supaya penekanan "Selesai" berulang menghasilkan angka yang sama. 🧺 Leg checkout: hutang
        // SEGAR leg saudaranya juga bukan "hutang lama" — tiap leg ditagih di pintunya sendiri.
        CustomerDebtDao debtDao = new CustomerDebtDao(dbHelper);
        String trxUuid = getSyncUuidById(trxId);
        double priorDebt = debtDao.balanceExcludingTransaction(t.getCustomerId(), trxUuid,
                t.isCheckoutLeg() ? t.getCheckoutUuid() : null);
        // 🧺 Hutang lama DITAGIH di satu pintu saja (DebtBalance::priorForDoor): di pintu lain tagihannya
        // hanya penjualan lokasi ini — jadi bayar pas subtotal di sana BUKAN "bayar sebagian". priorDebt
        // tetap batas pelunasan sukarela (toOldDebt di bawah), sama dengan $oldDebtCap di web.
        double doorPrior = t.isCheckoutLeg() && !oldDebtDoor(t).here ? 0 : priorDebt;
        CustomerCashbackDao cashbackDao = new CustomerCashbackDao(dbHelper);
        if (corrected) {
            cashbackDao.capUsageForTransaction(trxUuid,
                    total - com.crowja.damiupos.util.DoorSettlement.saldoKomisiUsed(t.getCatatan()));
        }
        // Saldo cashback / saldo komisi yang SUDAH membayar order ini bukan tagihan pintu: uang diterima
        // dibandingkan dengan saleDue (total − saldo), bukan total_harga — total_harga sendiri tetap utuh.
        // ALOKASI: penjualan HARI INI dilunasi lebih dulu, sisanya baru menutup hutang lama. Keputusannya
        // (hutang, penanda, metode bayar) murni di DoorSettlement.settleOrder supaya teruji di JVM.
        com.crowja.damiupos.util.DoorSettlement.Outcome out = com.crowja.damiupos.util.DoorSettlement.settleOrder(
                total, cashbackDao.usedForTransaction(trxUuid), t.getCatatan(),
                doorPrior, priorDebt, received, payment, cashBonReason);
        double owed = out.pay.owed;
        double toOldDebt = out.pay.toOldDebt;
        payment = out.payment;
        String note = out.note;

        ContentValues v = new ContentValues();
        if (corrected) {
            v.put(DatabaseHelper.COL_ITEMS_JSON, TransactionItem.listToJson(items));
            // 🍶 jumlah_galon = galon air (botol saja: qty botol), kolom botol mengikuti baris BOTOL — cermin
            // BottleLine::deriveOnSave server. Baris botol dihapus → botol_qty 0 (push membuang NULL).
            v.put(DatabaseHelper.COL_JUMLAH_GALON, galon > 0 ? galon : bottles);
            if (bottles > 0) {
                v.put(DatabaseHelper.COL_BOTOL_QTY, bottles);
                v.put(DatabaseHelper.COL_HARGA_BOTOL, TransactionItem.bottleUnitPrice(items));
                v.put(DatabaseHelper.COL_GALON_OWNERSHIP,
                        TransactionItem.deriveOwnership(t.getGalonOwnership(), galon, bottles));
            } else if (t.getBotolQty() != null) {
                v.put(DatabaseHelper.COL_BOTOL_QTY, 0);
                v.put(DatabaseHelper.COL_HARGA_BOTOL, 0);
            }
            v.put(DatabaseHelper.COL_TOTAL_HARGA, total);
        }
        if (payment != null && !payment.isEmpty()) v.put(DatabaseHelper.COL_PAYMENT_METHOD, payment);
        v.put(DatabaseHelper.COL_CATATAN, note);
        // Penanda "pernah diubah manual" → badge di antrian web & HP, sama seperti Edit Transaksi.
        v.put(DatabaseHelper.COL_LAST_MANUAL_EDIT_AT, DatabaseHelper.nowIso());
        int n = dbHelper.syncUpdate(db, DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)});

        syncPairedReturn(db, t, returnQty);

        if (received != null) {
            // Nominal yang BENAR — bisa lebih kecil dari total (bayar sebagian), bukan selalu penuh.
            debtDao.syncForTransaction(t.getCustomerId(), trxUuid,
                    owed > 0 ? Transaction.PAY_HUTANG : Transaction.PAY_TUNAI, owed, byName);
            // Kelebihan uang di atas tagihan hari ini = pelunasan HUTANG LAMA. Disetel (bukan
            // ditambah) supaya Selesai yang ditekan berulang tidak menumpuk pembayaran.
            debtDao.syncPaymentForTransaction(t.getCustomerId(), trxUuid, toOldDebt, byName,
                    "Pelunasan hutang lama saat Selesai");
        } else {
            // Jalur lama: `payment` sudah dipaksa HUTANG di atas bila dropdown-nya HUTANG, jadi satu
            // panggilan cukup — syncForTransaction sendiri yang membuat/memperbarui/membuang baris.
            debtDao.syncForTransaction(t.getCustomerId(), trxUuid, payment, owed, byName);
        }
        return n;
    }

    /**
     * Setel HANYA galon kembali berpasangan sebuah JUAL — item, pembayaran, dan hutangnya tak
     * disentuh sama sekali. Dipakai konfirmasi "Galon Kembali" saat order ditandai Selesai, yang
     * cuma menanyakan satu angka; memakai {@link #applyDeliveryAdjustment} untuk itu akan ikut
     * menghitung ulang total & piutang dari isian dialog yang tidak ada di situ.
     */
    public int applyReturnedGalon(long trxId, int returnQty) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        Transaction t = getById(trxId);
        if (t == null) return 0;
        db.beginTransaction();
        try {
            syncPairedReturn(db, t, returnQty);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return 1;
    }

    /** Penanda catatan Cash Bon — harus sama persis dgn App\Support\DeliveryFinalize di server. */
    public static final String CASH_BON_MARKER = "[CASH BON]";

    /**
     * Alasan Cash Bon "pelanggan sedang tidak di tempat" — galon ditinggal, uang tak bisa diterima
     * karena orangnya tak ada. Beda tajam dari "tidak memberikan uang" (orangnya ADA tapi menolak/
     * menunda bayar), jadi penanganannya beda: alasan ini MEWAJIBKAN foto bukti pengiriman lalu
     * memberitahu pelanggan lewat WA. Cermin {@code App\Support\DeliveryFinalize::CASH_BON_REASON_AWAY};
     * string-nya disimpan apa adanya di ekor {@link #CASH_BON_MARKER} pada catatan dan dibaca ulang
     * dari sana untuk mengenali kasus ini.
     */
    public static final String CASH_BON_REASON_AWAY = "Konsumen tidak ada di tempat";

    /** Orangnya ADA, uangnya belum diserahkan (dulu "Konsumen tidak memberikan uang" — diperhalus:
     *  yang dicatat adalah FAKTA uangnya belum masuk, bukan tuduhan ke pelanggan). */
    public static final String CASH_BON_REASON_UNPAID = "Uang belum diterima";

    /** Alasan di luar dua di atas — WAJIB disertai penjelasan bebas yang ikut ditulis ke catatan. */
    public static final String CASH_BON_REASON_OTHER = "Lainnya";

    /** Penanda catatan bayar sebagian — harus sama persis dgn App\Support\DeliveryFinalize di server. */
    public static final String PARTIAL_PAYMENT_MARKER = "[BAYAR SEBAGIAN Rp ";

    /**
     * Selaraskan transaksi KEMBALI berpasangan sebuah JUAL ke {@code qty}: ubah baris pertama yang
     * cocok, buat bila belum ada, atau hapus (tombstone) bila qty jadi 0. Baris berpasangan LAIN
     * tak diutak-atik — tanpa kunci JUAL→KEMBALI eksplisit, menghapusnya bisa menghilangkan
     * pengembalian penjualan lain yang kebetulan setanggal & sepelanggan (cermin alasan yang sama
     * di TransactionController::reconcilePairedReturn pada web).
     */
    private void syncPairedReturn(SQLiteDatabase db, Transaction jual, int qty) {
        if (!Transaction.TYPE_JUAL.equals(jual.getType()) || jual.getCustomerId() <= 0) return;
        String tanggal = jual.getTanggal();
        if (tanggal == null || tanggal.isEmpty()) return;
        qty = Math.max(0, qty);

        String[] args = new String[]{String.valueOf(jual.getCustomerId()), pairKey(tanggal)};

        long existingId = -1;
        Cursor c = db.query(DatabaseHelper.TABLE_TRANSACTIONS, new String[]{DatabaseHelper.COL_TRX_ID},
                PAIRED_RETURN_WHERE, args, null, null, DatabaseHelper.COL_TRX_ID + " ASC", "1");
        try {
            if (c.moveToFirst()) existingId = c.getLong(0);
        } finally {
            c.close();
        }

        if (qty <= 0) {
            if (existingId > 0) delete(existingId);
            return;
        }
        if (existingId > 0) {
            ContentValues kv = new ContentValues();
            kv.put(DatabaseHelper.COL_JUMLAH_GALON, qty);
            dbHelper.syncUpdate(db, DatabaseHelper.TABLE_TRANSACTIONS, kv,
                    DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(existingId)});
            return;
        }
        Transaction kembali = new Transaction();
        kembali.setCustomerId(jual.getCustomerId());
        kembali.setType(Transaction.TYPE_KEMBALI);
        kembali.setJumlahGalon(qty);
        kembali.setCatatan("Tukar botol galon");
        kembali.setTanggal(tanggal);
        insert(kembali);
    }

    public int updatePaymentMethod(long trxId, String method) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            v.put(DatabaseHelper.COL_PAYMENT_METHOD, method);
            int n = dbHelper.syncUpdate(db, DatabaseHelper.TABLE_TRANSACTIONS, v,
                    DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)});
            // Ganti metode bayar ke/dari "HUTANG" mengubah piutang → selaraskan buku besarnya, kalau
            // tidak edit akan meninggalkan piutang hantu (atau menagih penjualan yang sudah dibayar).
            syncDebtForTransaction(db, trxId);
            db.setTransactionSuccessful();
            return n;
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Selaraskan piutang transaksi dengan keadaannya SEKARANG (pelanggan, total, metode, penanda bayar
     * sebagian) — dipanggil sesudah barisnya ditulis. Cermin {@code App\Support\SaleDue::owed} di web.
     */
    private void syncDebtForTransaction(SQLiteDatabase db, long trxId) {
        long customerId = -1;
        double total = 0;
        String catatan = null, method = null;
        Cursor c = db.rawQuery("SELECT " + DatabaseHelper.COL_CUSTOMER_ID + ", "
                        + DatabaseHelper.COL_TOTAL_HARGA + ", " + DatabaseHelper.COL_CATATAN + ", "
                        + DatabaseHelper.COL_PAYMENT_METHOD
                        + " FROM " + DatabaseHelper.TABLE_TRANSACTIONS
                        + " WHERE " + DatabaseHelper.COL_TRX_ID + "=? AND " + DatabaseHelper.COL_TYPE + "='"
                        + Transaction.TYPE_JUAL + "'",
                new String[]{String.valueOf(trxId)});
        try {
            if (!c.moveToFirst()) return;
            customerId = c.getLong(0);
            total = c.getDouble(1);
            catatan = c.isNull(2) ? null : c.getString(2);
            method = c.isNull(3) ? null : c.getString(3);
        } finally {
            c.close();
        }
        // Hutangnya hanya bagian yang BELUM dibayar saldo cashback / saldo komisi — bukan total_harga.
        String uuid = getSyncUuidById(trxId);
        double saldoKomisi = com.crowja.damiupos.util.DoorSettlement.saldoKomisiUsed(catatan);
        CustomerCashbackDao cashbackDao = new CustomerCashbackDao(dbHelper);
        cashbackDao.capUsageForTransaction(uuid, total - saldoKomisi);
        double due = com.crowja.damiupos.util.DoorSettlement.saleDue(total,
                cashbackDao.usedForTransaction(uuid), saldoKomisi);
        double owed = com.crowja.damiupos.util.DoorSettlement.owedNow(due, catatan, method);
        new CustomerDebtDao(dbHelper).syncForTransaction(customerId, uuid,
                owed > 0 ? Transaction.PAY_HUTANG : method, owed, null);
    }

    /** Edit terbatas (staf operator): PINDAHKAN transaksi ke pelanggan lain (ubah "kolom nama
     *  pelanggan"). Cukup ganti customer_id lokal — SyncEngine punya Ref(customer_id → customer_uuid)
     *  yang otomatis me-resolve uuid pelanggan baru saat push, jadi dashboard & perangkat lain ikut
     *  ter-update. syncUpdate bump edited_at + synced=0 → LWW. Nominal/total tidak berubah. */
    public int updateCustomerId(long trxId, long newCustomerId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            // Galon kembali berpasangan ikut pindah (dicari SEBELUM pelanggannya berubah), begitu juga
            // piutangnya — kalau tidak, pelanggan lama tetap ditagih & saldo galon keduanya salah.
            List<Long> paired = pairedReturnIds(db, trxId);
            ContentValues v = new ContentValues();
            v.put(DatabaseHelper.COL_CUSTOMER_ID, newCustomerId);
            int n = dbHelper.syncUpdate(db, DatabaseHelper.TABLE_TRANSACTIONS, v,
                    DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)});
            if (n > 0) {
                for (long kid : paired) {
                    ContentValues kv = new ContentValues();
                    kv.put(DatabaseHelper.COL_CUSTOMER_ID, newCustomerId);
                    dbHelper.syncUpdate(db, DatabaseHelper.TABLE_TRANSACTIONS, kv,
                            DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(kid)});
                }
                syncDebtForTransaction(db, trxId);
            }
            db.setTransactionSuccessful();
            return n;
        } finally {
            db.endTransaction();
        }
    }

    /** Edit terbatas (staf operator): ubah jumlah galon pada transaksi KEMBALI (galon dikembalikan).
     *  Saldo galon pelanggan dihitung dari transaksi, jadi otomatis ikut ter-recompute di server &
     *  perangkat lain setelah sinkron. syncUpdate bump edited_at + synced=0 → LWW. */
    public int updateKembaliGalon(long trxId, int galon) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_JUMLAH_GALON, galon);
        return dbHelper.syncUpdate(db, DatabaseHelper.TABLE_TRANSACTIONS, v,
                DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)});
    }

    /**
     * Terapkan gift PRODUK ke transaksi JUAL yang baru dibuat (dipilih staf di popup struk):
     * simpan ulang daftar item, total, dan jumlah galon sekaligus. syncUpdate bump edited_at +
     * synced=0 → menang LWW dan menyusul ke dashboard. Cermin Gifts::applyProductGift di server.
     */
    public int applyGiftItems(long trxId, java.util.List<com.crowja.damiupos.model.TransactionItem> items,
                              double totalHarga, int jumlahGalon) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_ITEMS_JSON,
                com.crowja.damiupos.model.TransactionItem.listToJson(items));
        v.put(DatabaseHelper.COL_TOTAL_HARGA, totalHarga);
        v.put(DatabaseHelper.COL_JUMLAH_GALON, jumlahGalon);
        db.beginTransaction();
        try {
            int n = dbHelper.syncUpdate(db, DatabaseHelper.TABLE_TRANSACTIONS, v,
                    DatabaseHelper.COL_TRX_ID + "=?", new String[]{String.valueOf(trxId)});
            syncDebtForTransaction(db, trxId);   // total turun → piutangnya ikut turun
            db.setTransactionSuccessful();
            return n;
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Status pengiriman (+ jadwal lanjut TERTUNDA) untuk {@link #getById}. Pembacanya: gift PRODUK di
     * struk &amp; Transaksi Baru (order yang masih antre → gift DILEKATKAN, bukan langsung diberikan),
     * tanggal kampanye order tertunda di struk, dan "Simpan &amp; Selesaikan" (hanya PENDING yang
     * ditandai Selesai). Dulu tak terpetakan sama sekali → semuanya membaca null diam-diam.
     *
     * <p>SENGAJA hanya di getById, BUKAN {@link #cursorToTransaction}: daftar transaksi, histori
     * pelanggan, dan laporan shift (ShiftReporter menyaring PENDING/TERTUNDA) tetap persis seperti
     * sebelumnya — lihat juga catatan {@link #mapLegDelivery}.
     */
    static void mapByIdDelivery(Transaction t, ColumnReader r) {
        t.setDeliveryStatus(r.str(DatabaseHelper.COL_DELIVERY_STATUS));
        t.setDeliveryTertundaResumeAt(r.str(DatabaseHelper.COL_DELIVERY_TERTUNDA_RESUME_AT));
    }

    /**
     * Order masih di antrean delivery (PENDING/TERTUNDA) → gift produknya baru DILEKATKAN; "sungguh
     * diberikan" menunggu Selesai (markDelivered → CustomerGiftDao.finalizeAttachedForTransaction).
     * Null (bukan delivery) / DONE → langsung diberikan.
     */
    public static boolean isQueuedForDelivery(String deliveryStatus) {
        return Transaction.DELIVERY_PENDING.equals(deliveryStatus)
                || Transaction.DELIVERY_TERTUNDA.equals(deliveryStatus);
    }

    /** Get a single transaction by id, or null */
    public Transaction getById(long id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT t.*, c.name AS customer_name, c.phone AS customer_phone, " +
                "p.name AS product_name " +
                "FROM transactions t " +
                "JOIN customers c ON t.customer_id = c._id " +
                "LEFT JOIN products p ON t.product_id = p._id " +
                "WHERE t._id = ? LIMIT 1";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(id)});
        Transaction t = null;
        if (cursor.moveToFirst()) {
            t = cursorToTransaction(cursor);
            mapByIdDelivery(t, reader(cursor));
            int phoneIdx = cursor.getColumnIndex("customer_phone");
            if (phoneIdx >= 0) {
                // We'll stash phone into productName isn't a thing; skip — caller can lookup via CustomerDao
            }
        }
        cursor.close();
        return t;
    }

    /**
     * True when the customer was REGISTERED on the same local day as this transaction → "pelanggan
     * baru / walk-in baru" di struk. Membandingkan {@code customers.created_at} dengan {@code tanggal}
     * transaksi setelah keduanya dinormalkan ke tanggal kalender LOKAL (lihat {@link #localDt}), jadi
     * perilakunya identik untuk baris buatan perangkat (waktu lokal) maupun sinkron web (UTC ISO "…Z").
     *
     * Sengaja TIDAK memakai "transaksi pertama": pelanggan yang didaftarkan minggu lalu lalu baru
     * pertama kali beli hari ini BUKAN pelanggan baru. Aturan berbasis created_at juga konsisten
     * lintas-platform (mirror Transaction::isCustomerNew di web) dan tak bergantung pada apakah seluruh
     * riwayat transaksi pelanggan tersedia di perangkat ini. customerId ≤ 0 (walk-in tanpa simpan) → false.
     */
    public boolean isNewCustomerOnDay(long customerId, String tanggal) {
        if (customerId <= 0 || tanggal == null || tanggal.isEmpty()) return false;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String custDay = localDate("created_at");   // date(localtime(customers.created_at))
        String txDay = "date(CASE WHEN ? LIKE '%Z' THEN datetime(?,'localtime') ELSE ? END)";
        try (Cursor c = db.rawQuery(
                "SELECT " + custDay + " = " + txDay + " FROM customers WHERE _id = ?",
                new String[]{tanggal, tanggal, tanggal, String.valueOf(customerId)})) {
            return c.moveToFirst() && c.getInt(0) == 1;
        }
    }

    /** Info transaksi JUAL terbaru pelanggan pada hari kalender LOKAL ini (untuk gerbang
     *  konfirmasi anti-order-ganda). {@link #deliveryStatus} null/kosong = tidak ada
     *  status delivery (transaksi tunai langsung, dsb). */
    public static class TodayOrderInfo {
        public final String tanggal;
        public final String deliveryStatus;
        public TodayOrderInfo(String tanggal, String deliveryStatus) {
            this.tanggal = tanggal;
            this.deliveryStatus = deliveryStatus;
        }
    }

    /**
     * Transaksi JUAL pelanggan ini yang jatuh pada hari kalender LOKAL ini (lihat {@link #localDate}
     * untuk normalisasi campuran UTC-ISO/lokal), diambil yang PALING BARU. Null bila belum ada JUAL
     * untuk pelanggan ini hari ini. Dipakai gerbang "sudah order hari ini?" sebelum Transaksi Baru.
     */
    public TodayOrderInfo getTodayOrderInfo(long customerId) {
        if (customerId <= 0) return null;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT " + DatabaseHelper.COL_TANGGAL + ", " + DatabaseHelper.COL_DELIVERY_STATUS +
                " FROM " + DatabaseHelper.TABLE_TRANSACTIONS +
                " WHERE type='JUAL' AND " + DatabaseHelper.COL_CUSTOMER_ID + "=?" +
                " AND " + localDate(DatabaseHelper.COL_TANGGAL) + " = date('now','localtime')" +
                " ORDER BY " + localDt(DatabaseHelper.COL_TANGGAL) + " DESC LIMIT 1";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(customerId)})) {
            if (!c.moveToFirst()) return null;
            return new TodayOrderInfo(getStr(c, DatabaseHelper.COL_TANGGAL), getStr(c, DatabaseHelper.COL_DELIVERY_STATUS));
        }
    }

    /**
     * Empty gallons returned alongside a JUAL — summed from the paired KEMBALI row(s) the sale
     * recorded for the same customer at the same tanggal. 0 if none. Matches both markers:
     *   • "Tukar botol galon"            → recorded on the device (TransactionActivity).
     *   • "Galon kembali dari penjualan…" → recorded by the web dashboard (storePending), so a
     *     web-created sale's struk also shows its returned gallons on the phone.
     */
    public int getReturnedGalonForSale(long customerId, String tanggal) {
        if (tanggal == null || tanggal.isEmpty()) return 0;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT COALESCE(SUM(" + DatabaseHelper.COL_JUMLAH_GALON + "), 0) FROM "
                        + DatabaseHelper.TABLE_TRANSACTIONS
                        + " WHERE " + PAIRED_RETURN_WHERE,
                new String[]{String.valueOf(customerId), pairKey(tanggal)});
        int n = 0;
        if (c.moveToFirst()) n = c.getInt(0);
        c.close();
        return n;
    }

    /** Get all transactions for a specific customer, newest first */
    public List<Transaction> getByCustomerId(long customerId) {
        List<Transaction> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT t.*, c.name AS customer_name, c.phone AS customer_phone, p.name AS product_name " +
                "FROM transactions t " +
                "JOIN customers c ON t.customer_id = c._id " +
                "LEFT JOIN products p ON t.product_id = p._id " +
                "WHERE t.customer_id = ? " +
                "ORDER BY " + Ts.localExpr("t.tanggal") + " DESC";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(customerId)});
        while (cursor.moveToNext()) {
            list.add(cursorToTransaction(cursor));
        }
        cursor.close();
        return list;
    }

    /** Get all transactions, newest first */
    public List<Transaction> getAll() {
        List<Transaction> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT t.*, c.name AS customer_name, c.phone AS customer_phone, p.name AS product_name " +
                "FROM transactions t " +
                "JOIN customers c ON t.customer_id = c._id " +
                "LEFT JOIN products p ON t.product_id = p._id " +
                // Urut kronologis konsisten: edited_at (stempel sinkron UTC, tak ter-skew tz),
                // jatuh ke tanggal kalau kosong. tanggal lama hasil sinkron bisa ter-skew.
                "ORDER BY COALESCE(NULLIF(t.edited_at,''), t.tanggal) DESC";
        Cursor cursor = db.rawQuery(query, null);
        while (cursor.moveToNext()) {
            list.add(cursorToTransaction(cursor));
        }
        cursor.close();
        return list;
    }

    /** Get recent transactions (limit) */
    public List<Transaction> getRecent(int limit) {
        List<Transaction> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT t.*, c.name AS customer_name, c.phone AS customer_phone, p.name AS product_name " +
                "FROM transactions t " +
                "JOIN customers c ON t.customer_id = c._id " +
                "LEFT JOIN products p ON t.product_id = p._id " +
                // Urut kronologis konsisten — lihat getAll().
                "ORDER BY COALESCE(NULLIF(t.edited_at,''), t.tanggal) DESC " +
                "LIMIT ?";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(limit)});
        while (cursor.moveToNext()) {
            list.add(cursorToTransaction(cursor));
        }
        cursor.close();
        return list;
    }

    /** Total nilai penjualan (JUAL) untuk customer, sepanjang waktu */
    public double getTotalJualByCustomer(long customerId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT COALESCE(SUM(total_harga),0) FROM transactions " +
                "WHERE type='JUAL' AND customer_id=?";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(customerId)});
        double total = 0;
        if (cursor.moveToFirst()) {
            total = cursor.getDouble(0);
        }
        cursor.close();
        return total;
    }

    /**
     * Ekspresi SQL galon AIR baris JUAL beralias {@code a}: jumlah_galon, kecuali pesanan botol SAJA (satu
     * baris items, botol_qty = jumlah_galon) yang airnya 0. Baris ber-botol campuran sudah menyimpan qty air
     * di jumlah_galon (hook simpan server &amp; HP).
     */
    public static String waterGalonSql(String a) {
        return "(CASE WHEN COALESCE(" + a + "." + DatabaseHelper.COL_BOTOL_QTY + ",0) > 0"
                + " AND " + a + "." + DatabaseHelper.COL_JUMLAH_GALON + " = " + a + "." + DatabaseHelper.COL_BOTOL_QTY
                + " AND COALESCE(" + a + "." + DatabaseHelper.COL_ITEMS_JSON + ",'') NOT LIKE '%},{%'"
                + " THEN 0 ELSE " + a + "." + DatabaseHelper.COL_JUMLAH_GALON + " END)";
    }

    /**
     * Total nilai penjualan (JUAL) untuk customer yang berkontribusi pada program
     * loyalitas. Biaya beli botol galon dikurangi karena menurut ketentuan, pembelian
     * botol dan ganti rugi tidak menambah poin: baris baru = harga_botol × botol_qty (baris 🍶),
     * baris lama (botol_qty NULL) = harga_botol × jumlah_galon.
     * Transaksi KEMBALI (ganti rugi) secara otomatis sudah tidak terhitung karena
     * filter type='JUAL'.
     */
    public double getTotalJualPointsBasisByCustomer(long customerId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT COALESCE(SUM(" +
                "total_harga - COALESCE(harga_botol,0) * COALESCE(" + DatabaseHelper.COL_BOTOL_QTY + ", jumlah_galon)" +
                "),0) FROM transactions " +
                "WHERE type='JUAL' AND customer_id=?";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(customerId)});
        double total = 0;
        if (cursor.moveToFirst()) {
            total = cursor.getDouble(0);
        }
        cursor.close();
        return Math.max(0, total);
    }

    /**
     * Nama produk (jumlah &gt; 0) dari pembelian (JUAL) TERAKHIR pelanggan ini — dipakai Transaksi
     * Baru untuk mengedipkan baris produk yang sama begitu pelanggan dipilih (cermin fitur web
     * "last item blink"; lihat CustomerController::lastPurchasedProductUuids). Transaksi Tertunda
     * dilewati: kalau transaksi terakhirnya Tertunda, yang relevan tetap pembelian terakhir yang
     * SUDAH terjadi. Dicocokkan lewat NAMA (bukan pid) oleh pemanggil — pid device-local, produk
     * bisa direname sejak transaksi lama disimpan.
     */
    /** Tanggal pembelian JUAL terakhir (aturan sama dgn {@link #getLastJualProductNames}); null bila tak ada. */
    public String getLastJualTanggal(long customerId) {
        Cursor cursor = dbHelper.getReadableDatabase().rawQuery("SELECT tanggal FROM transactions " +
                "WHERE type='JUAL' AND customer_id=? AND (delivery_status IS NULL OR delivery_status != ?) " +
                "ORDER BY " + Ts.localExpr("tanggal") + " DESC, _id DESC LIMIT 1",
                new String[]{String.valueOf(customerId), Transaction.DELIVERY_TERTUNDA});
        String t = cursor.moveToFirst() ? cursor.getString(0) : null;
        cursor.close();
        return t;
    }

    public List<String> getLastJualProductNames(long customerId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT items_json FROM transactions " +
                "WHERE type='JUAL' AND customer_id=? " +
                "AND (delivery_status IS NULL OR delivery_status != ?) " +
                "ORDER BY " + Ts.localExpr("tanggal") + " DESC, _id DESC LIMIT 1";
        Cursor cursor = db.rawQuery(query, new String[]{
                String.valueOf(customerId), Transaction.DELIVERY_TERTUNDA});
        List<String> names = new ArrayList<>();
        if (cursor.moveToFirst()) {
            String itemsJson = cursor.getString(0);
            if (itemsJson != null) {
                for (TransactionItem it : TransactionItem.listFromJson(itemsJson)) {
                    if (it.jumlah > 0 && it.productName != null && !it.productName.isEmpty()) {
                        names.add(it.productName);
                    }
                }
            }
        }
        cursor.close();
        return names;
    }

    /**
     * Peta nama lokasi tujuan (delivery_dest_name persis) → jumlah transaksi JUAL yang dikirim ke
     * sana, untuk badge "berapa kali" pada kartu/picker "Kirim ke" di Transaksi Baru. Transaksi
     * tanpa nama tujuan tersimpan (transaksi lama sebelum multi-lokasi, atau non-antar) dihitung
     * TERPISAH lewat kunci {@link #UNNAMED_DEST_KEY} — caller yang menambahkannya ke hitungan
     * lokasi UTAMA (indeks 0), karena sebelum multi-lokasi ada, semua pengiriman memang ke sana.
     */
    public static final String UNNAMED_DEST_KEY = "";

    /** Tarif ongkir Per Galon dari JUAL terakhir pelanggan ke lokasi ini (destName null = lokasi
     *  mana pun) — fallback bila tarif lokasi tak terbawa ke HP. 0 = belum pernah berongkir. */
    public double getLastPerGalonOngkir(long customerId, String destName) {
        String q = "SELECT ongkir FROM transactions WHERE type='JUAL' AND customer_id=? "
                + "AND ongkir_type=? AND ongkir>0"
                + (destName != null ? " AND COALESCE(delivery_dest_name,'')=?" : "")
                + " ORDER BY " + Ts.localExpr("tanggal") + " DESC, _id DESC LIMIT 1";
        String[] args = destName != null
                ? new String[]{String.valueOf(customerId), Transaction.ONGKIR_PER_GALON, destName}
                : new String[]{String.valueOf(customerId), Transaction.ONGKIR_PER_GALON};
        Cursor c = dbHelper.getReadableDatabase().rawQuery(q, args);
        double v = c.moveToFirst() ? c.getDouble(0) : 0;
        c.close();
        return v;
    }

    public java.util.Map<String, Integer> countJualByDeliveryDestName(long customerId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        java.util.Map<String, Integer> map = new java.util.HashMap<>();
        String query = "SELECT COALESCE(delivery_dest_name,''), COUNT(*) FROM transactions " +
                "WHERE type='JUAL' AND customer_id=? GROUP BY COALESCE(delivery_dest_name,'')";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(customerId)});
        while (cursor.moveToNext()) {
            map.put(cursor.getString(0), cursor.getInt(1));
        }
        cursor.close();
        return map;
    }

    /** JUAL yang SUDAH SELESAI (bukan masih menunggu diantar/PENDING atau diparkir/TERTUNDA) —
     *  penjualan tunai di tempat (delivery_status NULL) atau pengiriman yang sudah DONE. */
    private static final String WHERE_COMPLETED_JUAL =
            "(delivery_status IS NULL OR delivery_status = 'DONE')";

    /**
     * Total pendapatan hari ini — hanya transaksi yang SUDAH SELESAI (belum diantar belum terjual).
     *
     * @param staffName bila diisi, HANYA transaksi berstempel {@code created_by_name} sama persis
     *                  (dashboard beranda pada perangkat multi-user, role selain admin/marketing/spv
     *                  — lihat MainActivity#refreshSalesCards); null = semua baris lokal ("HP ini").
     */
    public double getPendapatanHariIni(String staffName) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT COALESCE(SUM(total_harga),0) FROM transactions " +
                "WHERE type='JUAL' AND " + WHERE_COMPLETED_JUAL + " AND "
                + localDate("tanggal") + " = date('now','localtime')"
                + (staffName != null ? " AND created_by_name = ?" : "");
        Cursor cursor = db.rawQuery(query, staffName != null ? new String[]{staffName} : null);
        double total = 0;
        if (cursor.moveToFirst()) {
            total = cursor.getDouble(0);
        }
        cursor.close();
        return total;
    }

    /** Total transaksi hari ini — lihat {@link #getPendapatanHariIni(String)} untuk arti staffName. */
    public int getTransaksiHariIni(String staffName) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT COUNT(*) FROM transactions " +
                "WHERE COALESCE(catatan,'') NOT LIKE '%[PENCAIRAN KOMISI]%' AND "
                + localDate("tanggal") + " = date('now','localtime')"
                + (staffName != null ? " AND created_by_name = ?" : "");
        Cursor cursor = db.rawQuery(query, staffName != null ? new String[]{staffName} : null);
        int count = 0;
        if (cursor.moveToFirst()) {
            count = cursor.getInt(0);
        }
        cursor.close();
        return count;
    }

    /**
     * Semua transaksi JUAL milik satu pelanggan sejak tanggal tertentu
     * (untuk perhitungan komisi reseller). Transaksi botol-kosong
     * ([JUAL BOTOL KOSONG]) ikut ter-return — caller yang memfilter.
     */
    public List<Transaction> getJualByCustomerSince(long customerId, String since) {
        List<Transaction> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String where = "customer_id=? AND type='JUAL'" +
                (since != null && !since.isEmpty() ? " AND " + Ts.localExpr("tanggal") + " >= ?" : "");
        String[] args = since != null && !since.isEmpty()
                ? new String[]{String.valueOf(customerId), pairKey(since)}
                : new String[]{String.valueOf(customerId)};
        Cursor cursor = db.query(DatabaseHelper.TABLE_TRANSACTIONS, null,
                where, args, null, null, "tanggal DESC");
        while (cursor.moveToNext()) {
            list.add(cursorToTransaction(cursor));
        }
        cursor.close();
        return list;
    }

    /**
     * Transaksi JUAL yang menjadi basis komisi seorang reseller, sejak
     * {@code since}. Mencakup dua sumber:
     * <ol>
     *   <li>Transaksi yang di-afiliasikan eksplisit ke reseller ini
     *       ({@code reseller_id = ?}) — penjualan atas rujukan reseller,
     *       walau pembelinya pelanggan lain.</li>
     *   <li>Pembelian langsung oleh reseller sendiri ({@code customer_id = ?})
     *       yang TIDAK punya afiliasi eksplisit — kompatibilitas perilaku lama.</li>
     * </ol>
     * Satu baris tidak akan dihitung dua kali (OR pada level row).
     */
    public List<Transaction> getJualForResellerSince(long resellerId, String since) {
        List<Transaction> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String rid = String.valueOf(resellerId);
        StringBuilder where = new StringBuilder(
                // Tertunda belum jadi penjualan, PENDING sudah — aturan yang sama dengan ResellerSaldo di web.
                "type='JUAL' AND COALESCE(" + DatabaseHelper.COL_DELIVERY_STATUS + ",'')<>'TERTUNDA' AND (" +
                DatabaseHelper.COL_TRX_RESELLER_ID + "=? " +
                "OR (customer_id=? AND COALESCE(" + DatabaseHelper.COL_TRX_RESELLER_ID + ",0)=0))");
        List<String> args = new ArrayList<>();
        args.add(rid);
        args.add(rid);
        if (since != null && !since.isEmpty()) {
            where.append(" AND ").append(Ts.localExpr("tanggal")).append(" >= ?");
            args.add(pairKey(since));
        }
        Cursor cursor = db.query(DatabaseHelper.TABLE_TRANSACTIONS, null,
                where.toString(), args.toArray(new String[0]), null, null, "tanggal DESC");
        while (cursor.moveToNext()) {
            list.add(cursorToTransaction(cursor));
        }
        cursor.close();
        return list;
    }

    /**
     * Total transaksi di bulan kalender saat ini (lokal). Dipakai untuk
     * Free tier limit (BuildConfig.FREE_MAX_TRX_PER_MONTH).
     */
    public int countThisMonth() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT COUNT(*) FROM transactions " +
                "WHERE " + localMonth("tanggal") + " = strftime('%Y-%m','now','localtime')";
        Cursor cursor = db.rawQuery(query, null);
        int count = 0;
        if (cursor.moveToFirst()) {
            count = cursor.getInt(0);
        }
        cursor.close();
        return count;
    }

    /** Total galon terjual hari ini — lihat {@link #getPendapatanHariIni(String)} untuk arti staffName. */
    public int getGalonTerjualHariIni(String staffName) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        // Galon AIR saja: pesanan 🍶 botol saja bukan galon terjual.
        String query = "SELECT COALESCE(SUM(" + waterGalonSql("transactions") + "),0) FROM transactions " +
                "WHERE type='JUAL' AND COALESCE(catatan,'') NOT LIKE '%[PENCAIRAN KOMISI]%' AND "
                + WHERE_COMPLETED_JUAL + " AND "
                + localDate("tanggal") + " = date('now','localtime')"
                + (staffName != null ? " AND created_by_name = ?" : "");
        Cursor cursor = db.rawQuery(query, staffName != null ? new String[]{staffName} : null);
        int count = 0;
        if (cursor.moveToFirst()) {
            count = cursor.getInt(0);
        }
        cursor.close();
        return count;
    }

    /** Get transactions within a date range (inclusive), for export */
    public List<Transaction> getByDateRange(String startDate, String endDate) {
        List<Transaction> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT t.*, c.name AS customer_name, c.phone AS customer_phone, p.name AS product_name " +
                "FROM transactions t " +
                "JOIN customers c ON t.customer_id = c._id " +
                "LEFT JOIN products p ON t.product_id = p._id " +
                "WHERE " + localDate("t.tanggal") + " >= ? AND " + localDate("t.tanggal") + " <= ? " +
                "ORDER BY " + localDt("t.tanggal") + " ASC";
        Cursor cursor = db.rawQuery(query, new String[]{startDate, endDate});
        while (cursor.moveToNext()) {
            Transaction t = cursorToTransaction(cursor);
            // Laporan shift & penjualan air menyaring order yang belum diantar lewat status ini.
            mapByIdDelivery(t, reader(cursor));
            list.add(t);
        }
        cursor.close();
        return list;
    }

    /** {@link #getByDateRange} tanpa order yang belum diantar — populasi yang sama dengan {@link #getSummaryByDateRange}. */
    public List<Transaction> getCompletedByDateRange(String startDate, String endDate) {
        List<Transaction> out = new ArrayList<>();
        for (Transaction t : getByDateRange(startDate, endDate)) {
            String ds = t.getDeliveryStatus();
            if (ds == null || Transaction.DELIVERY_DONE.equals(ds)) out.add(t);
        }
        return out;
    }

    /**
     * Ringkasan penjualan AIR MINUM saja dalam rentang tanggal:
     * {total_galon_air, total_harga_air} — dijumlahkan per item air minum
     * (subtotal = jumlah × harga/galon), TANPA ongkir dan TANPA jual botol galon
     * kosong. Dipakai menghitung "harga rata-rata per galon" lintas jenis air.
     */
    public double[] getWaterSalesByDateRange(String startDate, String endDate) {
        int galon = 0;
        double revenue = 0;
        for (Transaction t : getByDateRange(startDate, endDate)) {
            if (!Transaction.TYPE_JUAL.equals(t.getType())) continue;
            if (t.getCatatan() != null && (t.getCatatan().contains("[JUAL BOTOL KOSONG]")
                    || t.getCatatan().contains("[PENCAIRAN KOMISI]"))) continue;
            // Belum diantar (PENDING) atau ditunda (TERTUNDA) → belum benar-benar "terjual".
            String ds = t.getDeliveryStatus();
            if (ds != null && !Transaction.DELIVERY_DONE.equals(ds)) continue;
            java.util.List<com.crowja.damiupos.model.TransactionItem> items = t.getItems();
            if (items != null && !items.isEmpty()) {
                for (com.crowja.damiupos.model.TransactionItem it : items) {
                    if (it.isBottle()) continue;   // 🍶 botol galon bukan air minum
                    galon += it.jumlah;
                    revenue += it.getSubtotal();
                }
            } else {
                galon += t.getJumlahGalon();
                revenue += t.getJumlahGalon() * t.getHargaPerGalon();
            }
        }
        return new double[]{galon, revenue};
    }

    /** Summary for date range: [total_trx, total_galon_jual, total_galon_kembali, total_pendapatan]
     *  — hanya transaksi yang SUDAH SELESAI (KEMBALI tak berdelivery_status jadi tak terpengaruh). */
    public double[] getSummaryByDateRange(String startDate, String endDate) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT COUNT(*), " +
                "COALESCE(SUM(CASE WHEN type='JUAL' THEN " + waterGalonSql("transactions") + " ELSE 0 END),0), " +
                "COALESCE(SUM(CASE WHEN type='KEMBALI' THEN jumlah_galon ELSE 0 END),0), " +
                "COALESCE(SUM(CASE WHEN type='JUAL' THEN total_harga ELSE 0 END),0) " +
                "FROM transactions " +
                "WHERE " + WHERE_COMPLETED_JUAL + " AND "
                + localDate("tanggal") + " >= ? AND " + localDate("tanggal") + " <= ?";
        Cursor cursor = db.rawQuery(query, new String[]{startDate, endDate});
        double[] result = new double[4];
        if (cursor.moveToFirst()) {
            result[0] = cursor.getDouble(0);
            result[1] = cursor.getDouble(1);
            result[2] = cursor.getDouble(2);
            result[3] = cursor.getDouble(3);
        }
        cursor.close();
        return result;
    }

    /**
     * Get monthly sales data (last N months).
     * Returns array of [month_label, total_galon, total_pendapatan]
     */
    public List<String[]> getMonthlySales(int months) {
        List<String[]> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT " + localMonth("tanggal") + " AS bulan, " +
                "COALESCE(SUM(" + waterGalonSql("transactions") + "),0) AS total_galon, " +
                "COALESCE(SUM(total_harga),0) AS total_pendapatan " +
                "FROM transactions " +
                "WHERE type='JUAL' AND COALESCE(catatan,'') NOT LIKE '%[PENCAIRAN KOMISI]%' AND "
                + WHERE_COMPLETED_JUAL + " AND "
                + localDate("tanggal") + " >= date('now','localtime','-" + months + " months') " +
                "GROUP BY bulan " +
                "ORDER BY bulan ASC";
        Cursor cursor = db.rawQuery(query, null);
        while (cursor.moveToNext()) {
            list.add(new String[]{
                    cursor.getString(0),
                    String.valueOf(cursor.getInt(1)),
                    String.valueOf(cursor.getDouble(2))
            });
        }
        cursor.close();
        return list;
    }

    /** Get daily sales for current month */
    public List<String[]> getDailySalesThisMonth() {
        List<String[]> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String query = "SELECT strftime('%d', " + localDt("tanggal") + ") AS hari, " +
                "COALESCE(SUM(" + waterGalonSql("transactions") + "),0) AS total_galon, " +
                "COALESCE(SUM(total_harga),0) AS total_pendapatan " +
                "FROM transactions " +
                "WHERE type='JUAL' AND COALESCE(catatan,'') NOT LIKE '%[PENCAIRAN KOMISI]%' AND "
                + WHERE_COMPLETED_JUAL + " AND "
                + localMonth("tanggal") + " = strftime('%Y-%m', 'now','localtime') " +
                "GROUP BY hari " +
                "ORDER BY hari ASC";
        Cursor cursor = db.rawQuery(query, null);
        while (cursor.moveToNext()) {
            list.add(new String[]{
                    cursor.getString(0),
                    String.valueOf(cursor.getInt(1)),
                    String.valueOf(cursor.getDouble(2))
            });
        }
        cursor.close();
        return list;
    }

    private Transaction cursorToTransaction(Cursor cursor) {
        Transaction t = new Transaction();
        t.setId(cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TRX_ID)));
        t.setCustomerId(cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_CUSTOMER_ID)));
        int pidIdx = cursor.getColumnIndex(DatabaseHelper.COL_TRX_PRODUCT_ID);
        if (pidIdx >= 0) {
            t.setProductId(cursor.getLong(pidIdx));
        }
        t.setType(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TYPE)));
        t.setJumlahGalon(cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_JUMLAH_GALON)));
        t.setHargaPerGalon(cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_HARGA_PER_GALON)));
        t.setTotalHarga(cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TOTAL_HARGA)));
        int ongkirIdx = cursor.getColumnIndex(DatabaseHelper.COL_ONGKIR);
        if (ongkirIdx >= 0) {
            t.setOngkir(cursor.getDouble(ongkirIdx));
        }
        int diskonIdx = cursor.getColumnIndex(DatabaseHelper.COL_DISKON);
        if (diskonIdx >= 0) {
            t.setDiskon(cursor.getDouble(diskonIdx));
        }
        int ongkirTypeIdx = cursor.getColumnIndex(DatabaseHelper.COL_ONGKIR_TYPE);
        if (ongkirTypeIdx >= 0) {
            String ot = cursor.getString(ongkirTypeIdx);
            if (ot != null && !ot.isEmpty()) t.setOngkirType(ot);
        }
        int ownIdx = cursor.getColumnIndex(DatabaseHelper.COL_GALON_OWNERSHIP);
        if (ownIdx >= 0) {
            String own = cursor.getString(ownIdx);
            if (own != null && !own.isEmpty()) t.setGalonOwnership(own);
        }
        int hbIdx = cursor.getColumnIndex(DatabaseHelper.COL_HARGA_BOTOL);
        if (hbIdx >= 0) {
            t.setHargaBotolGalon(cursor.getDouble(hbIdx));
        }
        int bqIdx = cursor.getColumnIndex(DatabaseHelper.COL_BOTOL_QTY);
        if (bqIdx >= 0 && !cursor.isNull(bqIdx)) {
            t.setBotolQty(cursor.getInt(bqIdx));
        }
        int payIdx = cursor.getColumnIndex(DatabaseHelper.COL_PAYMENT_METHOD);
        if (payIdx >= 0) {
            t.setPaymentMethod(cursor.getString(payIdx));
        }
        int payConfIdx = cursor.getColumnIndex(DatabaseHelper.COL_PAYMENT_CONFIRMED_AT);
        if (payConfIdx >= 0) {
            t.setPaymentConfirmedAt(cursor.getString(payConfIdx));
        }
        int payProofIdx = cursor.getColumnIndex(DatabaseHelper.COL_PAYMENT_PROOF_URL);
        if (payProofIdx >= 0) {
            t.setPaymentProofUrl(cursor.getString(payProofIdx));
        }
        int resIdx = cursor.getColumnIndex(DatabaseHelper.COL_TRX_RESELLER_ID);
        if (resIdx >= 0) {
            t.setResellerId(cursor.getLong(resIdx));
        }
        int itemsIdx = cursor.getColumnIndex(DatabaseHelper.COL_ITEMS_JSON);
        if (itemsIdx >= 0) {
            String itemsJson = cursor.getString(itemsIdx);
            t.setItems(TransactionItem.listFromJson(itemsJson));
        }
        t.setTanggal(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TANGGAL)));
        int editedIdx = cursor.getColumnIndex(DatabaseHelper.COL_EDITED_AT);
        if (editedIdx >= 0) t.setEditedAt(cursor.getString(editedIdx));
        t.setCatatan(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_CATATAN)));
        int receiptNoIdx = cursor.getColumnIndex(DatabaseHelper.COL_RECEIPT_NO);
        if (receiptNoIdx >= 0) t.setReceiptNo(cursor.getString(receiptNoIdx));
        int nameIdx = cursor.getColumnIndex("customer_name");
        if (nameIdx >= 0) {
            t.setCustomerName(cursor.getString(nameIdx));
        }
        int phoneIdx = cursor.getColumnIndex("customer_phone");
        if (phoneIdx >= 0) {
            t.setCustomerPhone(cursor.getString(phoneIdx));
        }
        int prodNameIdx = cursor.getColumnIndex("product_name");
        if (prodNameIdx >= 0) {
            t.setProductName(cursor.getString(prodNameIdx));
        }
        int dtokIdx = cursor.getColumnIndex(DatabaseHelper.COL_DELIVERY_TOKEN);
        if (dtokIdx >= 0) {
            t.setDeliveryToken(cursor.getString(dtokIdx));
        }
        // Badge 😠 Komplain + tombol 💬 Chat Pesanan — sebelumnya complained_at tak pernah dipetakan
        // di sini, jadi daftar transaksi tak pernah tahu order mana yang dikomplain.
        int complainedIdx = cursor.getColumnIndex(DatabaseHelper.COL_COMPLAINED_AT);
        if (complainedIdx >= 0) t.setComplainedAt(cursor.getString(complainedIdx));
        int failedIdx = cursor.getColumnIndex(DatabaseHelper.COL_DELIVERY_FAILED_COUNT);   // ❗ Gagal Kirim Nx
        if (failedIdx >= 0 && !cursor.isNull(failedIdx)) t.setFailedCount(cursor.getInt(failedIdx));
        int chatSessIdx = cursor.getColumnIndex(DatabaseHelper.COL_CHAT_SESSION_AT);
        if (chatSessIdx >= 0) t.setChatSessionAt(cursor.getString(chatSessIdx));
        // Gerbang foto bukti Selesai (DeliveryQueueActivity.doComplete) membaca baris SEGAR lewat
        // getById → flag per-order ini WAJIB terpetakan di sini, bukan hanya di getDeliveryQueue.
        mapGalonType(t, cursor);
        int proofReqIdx = cursor.getColumnIndex(DatabaseHelper.COL_DELIVERY_PROOF_REQUIRED);
        if (proofReqIdx >= 0 && !cursor.isNull(proofReqIdx)) {
            t.setDeliveryProofRequired(cursor.getLong(proofReqIdx) != 0);
        }
        // 🧺 Trio checkout multi-lokasi — getById dipakai struk & dialog Selesai (pengecualian hutang
        // saudara leg), jadi WAJIB terpetakan di sini juga. Sama pola: guard indeks + NULL.
        int coUuidIdx = cursor.getColumnIndex(DatabaseHelper.COL_CHECKOUT_UUID);
        if (coUuidIdx >= 0 && !cursor.isNull(coUuidIdx)) t.setCheckoutUuid(cursor.getString(coUuidIdx));
        int coSeqIdx = cursor.getColumnIndex(DatabaseHelper.COL_CHECKOUT_SEQ);
        if (coSeqIdx >= 0 && !cursor.isNull(coSeqIdx)) t.setCheckoutSeq(cursor.getInt(coSeqIdx));
        int coSizeIdx = cursor.getColumnIndex(DatabaseHelper.COL_CHECKOUT_SIZE);
        if (coSizeIdx >= 0 && !cursor.isNull(coSizeIdx)) t.setCheckoutSize(cursor.getInt(coSizeIdx));
        return t;
    }
}
