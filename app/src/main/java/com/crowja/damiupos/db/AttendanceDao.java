package com.crowja.damiupos.db;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.crowja.damiupos.model.Attendance;
import com.crowja.damiupos.util.Ts;

import java.util.ArrayList;
import java.util.List;

public class AttendanceDao {

    /** Kolom ts sebagai waktu LOKAL — ts campuran dua format (lihat {@link Ts}), jangan dibandingkan mentah. */
    private static final String LOCAL_TS = Ts.localExpr(DatabaseHelper.COL_ATT_TS);

    private final DatabaseHelper dbHelper;

    public AttendanceDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /** Catat event absensi sekarang (timestamp dari SQLite localtime). */
    public long log(long userId, String event) {
        return log(userId, event, null);
    }

    /** Catat event absensi + path foto wajah (nullable). */
    public long log(long userId, String event, String photoPath) {
        return log(userId, event, photoPath, false, -1, null);
    }

    /**
     * Catat event absensi lengkap dengan vonis geofence-nya. Alasan disimpan SEBARIS dengan
     * event-nya (bukan tabel terpisah) supaya ikut terdorong ke server pada push absensi yang
     * sama — bukti alasannya tak pernah terpisah dari absen yang dibelanya.
     *
     * @param outOfRadius true bila event ini di LUAR radius geofence cabang
     * @param distanceM   jarak (meter) dari pusat geofence; &lt; 0 = tak terukur
     * @param reason      alasan yang diketik staf; diabaikan bila absennya di dalam area
     */
    public long log(long userId, String event, String photoPath,
                    boolean outOfRadius, int distanceM, String reason) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_ATT_USER_ID, userId);
        v.put(DatabaseHelper.COL_ATT_EVENT, event);
        if (photoPath != null) v.put(DatabaseHelper.COL_ATT_PHOTO_PATH, photoPath);
        v.put(DatabaseHelper.COL_ATT_OUT_OF_RADIUS, outOfRadius ? 1 : 0);
        if (distanceM >= 0) v.put(DatabaseHelper.COL_ATT_DISTANCE_M, distanceM);
        if (outOfRadius && reason != null && !reason.trim().isEmpty()) {
            v.put(DatabaseHelper.COL_ATT_RADIUS_REASON, reason.trim());
        }
        return dbHelper.syncInsert(db, DatabaseHelper.TABLE_ATTENDANCE, v);
    }

    /**
     * Stamp an attendance event with its GPS location (dipanggil async setelah event dicatat,
     * begitu fix lokasi tersedia). Marks the row dirty so the next sync pushes the coordinates.
     */
    public void setLocation(long attendanceId, double lat, double lng) {
        if (attendanceId <= 0) return;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_ATT_LAT, lat);
        v.put(DatabaseHelper.COL_ATT_LNG, lng);
        dbHelper.syncUpdate(db, DatabaseHelper.TABLE_ATTENDANCE, v,
                DatabaseHelper.COL_ATT_ID + "=?", new String[]{String.valueOf(attendanceId)});
    }

    /**
     * Kosongkan kolom photo_path untuk semua event dalam rentang tanggal
     * (dipanggil setelah foto periode dihapus agar tidak ada path menggantung).
     */
    public void clearPhotoPathsBetween(String startDate, String endDate) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.putNull(DatabaseHelper.COL_ATT_PHOTO_PATH);
        db.update(DatabaseHelper.TABLE_ATTENDANCE, v,
                DatabaseHelper.COL_ATT_TS + ">=? AND " + DatabaseHelper.COL_ATT_TS + "<=?",
                new String[]{startDate + " 00:00:00", endDate + " 23:59:59"});
    }

    /** Foto IN pertama (login) shift berjalan user — null kalau tidak ada. */
    public String getCurrentShiftLoginPhoto(long userId) {
        for (Attendance a : getCurrentShiftEvents(userId)) {
            if (Attendance.EVENT_IN.equals(a.getEvent()) && a.getPhotoPath() != null) {
                return a.getPhotoPath();
            }
        }
        return null;
    }

    /**
     * True bila event TERAKHIR user (urut waktu) adalah OUT → user sudah dipulangkan, termasuk
     * lewat "Pulangkan" di dashboard web (event OUT hasil sync). Dipakai SyncEngine untuk
     * auto-logout sesi di HP. Urutan pakai wall-clock LOKAL karena ts campuran dua format:
     * baris lokal "yyyy-MM-dd HH:mm:ss" vs baris sync web ISO UTC "…Z" (pola yang sama dengan
     * TransactionDao.localDt); tie-break _id supaya deterministik.
     */
    public boolean isLastEventOut(long userId) {
        if (userId <= 0) return false;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String ts = DatabaseHelper.COL_ATT_TS;
        String localTs = "(CASE WHEN " + ts + " LIKE '%Z' THEN datetime(" + ts
                + ",'localtime') ELSE " + ts + " END)";
        try (Cursor c = db.rawQuery(
                "SELECT " + DatabaseHelper.COL_ATT_EVENT + " FROM " + DatabaseHelper.TABLE_ATTENDANCE
                        + " WHERE " + DatabaseHelper.COL_ATT_USER_ID + "=?"
                        + " ORDER BY " + localTs + " DESC, " + DatabaseHelper.COL_ATT_ID + " DESC LIMIT 1",
                new String[]{String.valueOf(userId)})) {
            return c.moveToFirst() && Attendance.EVENT_OUT.equals(c.getString(0));
        }
    }

    /**
     * Event TERAKHIR user + tanggal LOKAL-nya ("yyyy-MM-dd"), urutan sama dengan {@link #isLastEventOut}.
     * Null bila belum ada event. Dipakai {@link com.crowja.damiupos.SessionGuard} (logout otomatis 00:00).
     */
    public String[] lastEventAndLocalDate(long userId) {
        if (userId <= 0) return null;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String ts = DatabaseHelper.COL_ATT_TS;
        String localTs = "(CASE WHEN " + ts + " LIKE '%Z' THEN datetime(" + ts
                + ",'localtime') ELSE " + ts + " END)";
        try (Cursor c = db.rawQuery(
                "SELECT " + DatabaseHelper.COL_ATT_EVENT + ", date(" + localTs + ") FROM " + DatabaseHelper.TABLE_ATTENDANCE
                        + " WHERE " + DatabaseHelper.COL_ATT_USER_ID + "=?"
                        + " ORDER BY " + localTs + " DESC, " + DatabaseHelper.COL_ATT_ID + " DESC LIMIT 1",
                new String[]{String.valueOf(userId)})) {
            return c.moveToFirst() ? new String[]{c.getString(0), c.getString(1)} : null;
        }
    }

    /**
     * Waktu LOKAL awal shift berjalan: event IN pertama SETELAH OUT terakhir.
     * Kalau belum pernah OUT → IN pertama. Null kalau tidak ada IN.
     *
     * <p>"Setelah" diukur dari WAKTU, bukan _id: OUT tulisan web (mis. pulang otomatis 23:59) baru
     * ditarik belakangan sehingga _id-nya lebih besar dari IN pagi ini, dan shift yang sedang
     * berjalan terbaca kosong. _id hanya pemisah untuk event pada detik yang sama.
     */
    public String getCurrentShiftStart(long userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String outTs = "";
        long outId = 0;
        try (Cursor c = db.rawQuery(
                "SELECT " + LOCAL_TS + ", " + DatabaseHelper.COL_ATT_ID + " FROM " + DatabaseHelper.TABLE_ATTENDANCE
                        + " WHERE " + DatabaseHelper.COL_ATT_USER_ID + "=?"
                        + " AND " + DatabaseHelper.COL_ATT_EVENT + "='" + Attendance.EVENT_OUT + "'"
                        + " ORDER BY " + LOCAL_TS + " DESC, " + DatabaseHelper.COL_ATT_ID + " DESC LIMIT 1",
                new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst() && !c.isNull(0)) {
                outTs = c.getString(0);
                outId = c.getLong(1);
            }
        }
        try (Cursor c = db.rawQuery(
                "SELECT " + LOCAL_TS + " FROM " + DatabaseHelper.TABLE_ATTENDANCE
                        + " WHERE " + DatabaseHelper.COL_ATT_USER_ID + "=?"
                        + " AND " + DatabaseHelper.COL_ATT_EVENT + "='" + Attendance.EVENT_IN + "'"
                        + " AND (" + LOCAL_TS + ">? OR (" + LOCAL_TS + "=? AND "
                        + DatabaseHelper.COL_ATT_ID + ">" + outId + "))"
                        + " ORDER BY " + LOCAL_TS + " ASC, " + DatabaseHelper.COL_ATT_ID + " ASC LIMIT 1",
                new String[]{String.valueOf(userId), outTs, outTs})) {
            return c.moveToFirst() ? c.getString(0) : null;
        }
    }

    /** Semua event user dalam shift berjalan (sejak IN pertama setelah OUT terakhir). */
    public List<Attendance> getCurrentShiftEvents(long userId) {
        String start = getCurrentShiftStart(userId);
        if (start == null) return new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.query(DatabaseHelper.TABLE_ATTENDANCE, null,
                DatabaseHelper.COL_ATT_USER_ID + "=? AND " +
                        LOCAL_TS + ">=?",
                new String[]{String.valueOf(userId), start},
                null, null, LOCAL_TS + " ASC, " + DatabaseHelper.COL_ATT_ID + " ASC");
        List<Attendance> out = new ArrayList<>();
        while (c.moveToNext()) out.add(fromCursor(c));
        c.close();
        return out;
    }

    /**
     * Semua event user dalam rentang tanggal LOKAL [startDate 00:00, endDate 23:59:59],
     * urut kronologis. {@code startDate}/{@code endDate} format "yyyy-MM-dd".
     *
     * <p>Disaring & diurutkan lewat {@link #LOCAL_TS}: ts mentah baris asal-web (ISO UTC) jatuh ke
     * tanggal UTC atau terbuang di tepi rentang, dan _id-nya tak mengikuti urutan kejadian.
     */
    public List<Attendance> getEventsByUserBetween(long userId, String startDate, String endDate) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.query(DatabaseHelper.TABLE_ATTENDANCE, null,
                DatabaseHelper.COL_ATT_USER_ID + "=? AND " +
                        LOCAL_TS + ">=? AND " +
                        LOCAL_TS + "<=?",
                new String[]{String.valueOf(userId), startDate + " 00:00:00",
                        endDate + " 23:59:59"},
                null, null, LOCAL_TS + " ASC, " + DatabaseHelper.COL_ATT_ID + " ASC");
        List<Attendance> out = new ArrayList<>();
        while (c.moveToNext()) out.add(fromCursor(c));
        c.close();
        return out;
    }

    /**
     * Apakah user sudah punya event MASUK (IN) bertanggal HARI INI (waktu lokal perangkat)?
     * Dipakai jaring absensi otomatis di TransactionDao: staf yang jelas bekerja (bikin transaksi)
     * tapi belum absen masuk hari ini akan dibuatkan MASUK otomatis. Tanggalnya diambil dari
     * {@link #LOCAL_TS}: MASUK hasil sinkron berupa ISO UTC, jadi absen sebelum 07:00 WIB bertanggal
     * kemarin bila dibaca mentah dan MASUK ganda ikut tercatat.
     */
    public boolean hasInToday(long userId) {
        String today = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                .format(new java.util.Date());
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT 1 FROM " + DatabaseHelper.TABLE_ATTENDANCE +
                        " WHERE " + DatabaseHelper.COL_ATT_USER_ID + "=?" +
                        " AND " + DatabaseHelper.COL_ATT_EVENT + "='" + Attendance.EVENT_IN + "'" +
                        " AND date(" + LOCAL_TS + ")=? LIMIT 1",
                new String[]{String.valueOf(userId), today});
        boolean has = c.moveToFirst();
        c.close();
        return has;
    }

    /** Semua event user, terbaru dulu, dibatasi {@code limit} baris (0 = semua). */
    public List<Attendance> getEventsByUser(long userId, int limit) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.query(DatabaseHelper.TABLE_ATTENDANCE, null,
                DatabaseHelper.COL_ATT_USER_ID + "=?",
                new String[]{String.valueOf(userId)},
                null, null, DatabaseHelper.COL_ATT_ID + " DESC",
                limit > 0 ? String.valueOf(limit) : null);
        List<Attendance> out = new ArrayList<>();
        while (c.moveToNext()) out.add(fromCursor(c));
        c.close();
        return out;
    }

    private Attendance fromCursor(Cursor c) {
        Attendance a = new Attendance();
        a.setId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_ATT_ID)));
        a.setUserId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_ATT_USER_ID)));
        a.setEvent(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_ATT_EVENT)));
        a.setTs(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_ATT_TS)));
        int idxPhoto = c.getColumnIndex(DatabaseHelper.COL_ATT_PHOTO_PATH);
        if (idxPhoto >= 0) a.setPhotoPath(c.getString(idxPhoto));
        int idxOut = c.getColumnIndex(DatabaseHelper.COL_ATT_OUT_OF_RADIUS);
        if (idxOut >= 0) a.setOutOfRadius(c.getInt(idxOut) == 1);
        int idxDist = c.getColumnIndex(DatabaseHelper.COL_ATT_DISTANCE_M);
        if (idxDist >= 0 && !c.isNull(idxDist)) a.setDistanceM(c.getInt(idxDist));
        int idxReason = c.getColumnIndex(DatabaseHelper.COL_ATT_RADIUS_REASON);
        if (idxReason >= 0) a.setRadiusReason(c.getString(idxReason));
        return a;
    }
}
