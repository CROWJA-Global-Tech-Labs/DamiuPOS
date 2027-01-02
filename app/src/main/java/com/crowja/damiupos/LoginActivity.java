package com.crowja.damiupos;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.crowja.damiupos.db.AttendanceDao;
import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.db.UserDao;
import com.crowja.damiupos.model.Attendance;
import com.crowja.damiupos.model.User;
import com.crowja.damiupos.sync.SyncSettings;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

/**
 * Layar login multi user: pilih nama + PIN → clock in (absensi IN) →
 * masuk dashboard. Juga dipakai sebagai layar "idle" saat istirahat —
 * user wajib clock in lagi untuk lanjut bekerja.
 */
public class LoginActivity extends AppCompatActivity {

    /** Extra: dibuka karena tombol Istirahat (tampilkan pesan istirahat). */
    public static final String EXTRA_FROM_BREAK = "from_break";

    private static final int REQ_SELFIE_LOGIN = 701;

    private UserDao userDao;
    private SettingsDao settingsDao;
    private List<User> users;
    private User pendingUser; // user yang sudah lolos PIN, menunggu selfie
    private AutoCompleteTextView etUser;
    private ArrayAdapter<String> userAdapter;
    private TextView tvSyncStatus;

    /** Segarkan daftar staf saat sinkron membawa data baru (mis. karyawan baru
     *  ditambahkan admin di dashboard) — langsung bisa dipilih tanpa restart. */
    private final BroadcastReceiver syncReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { reloadUsers(); }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        DatabaseHelper dbHelper = DatabaseHelper.getInstance(this);
        userDao = new UserDao(dbHelper);
        settingsDao = new SettingsDao(dbHelper);

        // Guard: fitur mati atau sudah login → langsung dashboard.
        if (!settingsDao.isMultiUserEnabled() || settingsDao.getCurrentUserId() > 0) {
            goToMain(false);
            return;
        }

        // Failsafe anti terkunci: kalau tidak ada admin, buat admin default
        // (Admin / 00000) supaya owner selalu bisa login & mengatur.
        userDao.ensureDefaultAdmin();

        // Hanya staf yang BOLEH login di perangkat ini (whitelist device_staff_logins dari web);
        // tanpa whitelist = semua staf aktif. Admin selalu disertakan (jaring anti-terkunci).
        String deviceUuid = new com.crowja.damiupos.sync.SyncSettings(settingsDao).getDeviceUuid();
        healWhitelistIfStaffMissing(deviceUuid);
        users = userDao.getActiveForLogin(deviceUuid);
        if (users.isEmpty()) {
            // Sangat tidak mungkin (ensureDefaultAdmin menambah admin aktif),
            // tapi kalau toh kosong, matikan fitur LOKAL saja supaya app tidak
            // terkunci — JANGAN dorong ke dashboard (multiuser_enabled kini
            // dikelola web), agar satu HP rusak tak mematikan login staf se-cabang.
            settingsDao.setMultiUserEnabledLocal(false);
            Toast.makeText(this,
                    "Tidak ada pengguna aktif — fitur multi user dinonaktifkan",
                    Toast.LENGTH_LONG).show();
            goToMain(false);
            return;
        }

        setContentView(R.layout.activity_login);

        TextView tvDepot = findViewById(R.id.tvLoginDepot);
        String depot = settingsDao.getDepotName();
        if (depot != null && !depot.isEmpty()) tvDepot.setText(depot);

        // Layar istirahat: tampilkan tombol "Lanjut Kerja" 1 ketukan untuk user yang sedang istirahat
        // (clock in lagi TANPA PIN/selfie — shift masih terbuka). PIN tetap tersedia untuk ganti user.
        long breakUid = settingsDao.getBreakUserId();
        User breakUser = breakUid > 0 ? userDao.getById(breakUid) : null;
        if (breakUser != null) {
            MaterialButton btnResume = findViewById(R.id.btnResume);
            btnResume.setText("▶ Lanjut Kerja — " + breakUser.getName());
            btnResume.setVisibility(View.VISIBLE);
            final User bu = breakUser;
            btnResume.setOnClickListener(v -> resumeFromBreak(bu));
            TextView tvInfo = findViewById(R.id.tvLoginInfo);
            tvInfo.setText("⏸ " + breakUser.getName() + " sedang istirahat — tekan Lanjut Kerja, "
                    + "atau login dengan PIN untuk ganti pengguna.");
            tvInfo.setVisibility(View.VISIBLE);
        } else {
            if (breakUid > 0) settingsDao.clearBreakUser();   // user istirahat tak ada lagi → bersihkan
            if (getIntent().getBooleanExtra(EXTRA_FROM_BREAK, false)) {
                TextView tvInfo = findViewById(R.id.tvLoginInfo);
                tvInfo.setText("⏸ Sedang istirahat — clock in lagi untuk melanjutkan bekerja");
                tvInfo.setVisibility(View.VISIBLE);
            }
        }

        etUser = findViewById(R.id.etUser);
        userAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, namesOf(users));
        etUser.setAdapter(userAdapter);

        TextInputEditText etPin = findViewById(R.id.etPin);
        findViewById(R.id.btnLogin).setOnClickListener(v -> {
            String typed = etUser.getText() != null ? etUser.getText().toString().trim() : "";
            if (typed.isEmpty()) {
                etUser.setError("Ketik nama pengguna");
                return;
            }
            User selected = this.resolveTypedUser(typed);
            if (selected == null) {
                etUser.setError("Pengguna tidak ditemukan");
                return;
            }
            String pin = etPin.getText() != null ? etPin.getText().toString().trim() : "";
            if (pin.isEmpty()) {
                etPin.setError("Masukkan PIN");
                return;
            }
            // Staff added on the web dashboard arrive without a PIN — the first PIN entered here
            // becomes theirs (set on first login, as shown on the dashboard).
            if (selected.getPin() == null || selected.getPin().isEmpty()) {
                userDao.setPin(selected.getId(), pin);
                selected.setPin(pin);
                Toast.makeText(this, "PIN dibuat untuk " + selected.getName() + ".", Toast.LENGTH_SHORT).show();
            }
            User auth = userDao.authenticate(selected.getId(), pin);
            if (auth == null) {
                etPin.setError("PIN salah");
                return;
            }
            settingsDao.clearBreakUser();   // login (siapa pun) membatalkan "Lanjut Kerja" yang tertunda
            if (!auth.tracksAttendance()) {
                // Admin & Viewer: login biasa tanpa absensi (tanpa clock in / selfie).
                settingsDao.setCurrentUser(auth.getId(), auth.getName());
                { com.crowja.damiupos.sync.SyncSettings kbCfg = new com.crowja.damiupos.sync.SyncSettings(settingsDao); kbCfg.setArmadaPromptPending(true); kbCfg.setArmadaPartner(""); }
                goToMain(false);
                return;
            }
            // Staf: ambil selfie wajah dulu, baru clock in.
            pendingUser = auth;
            Intent cam = new Intent(this, CameraCaptureActivity.class);
            cam.putExtra(CameraCaptureActivity.EXTRA_LABEL, "Clock In");
            startActivityForResult(cam, REQ_SELFIE_LOGIN);
        });

        // Provisioning langsung dari halaman login: hubungkan / re-provision
        // perangkat ke server online tanpa harus login dulu. Pendaftaran tetap
        // butuh kode/QR provisioning dari admin (Dashboard → Kelola → Provisioning).
        tvSyncStatus = findViewById(R.id.tvSyncStatus);
        findViewById(R.id.btnProvision).setOnClickListener(v ->
                startActivity(new Intent(this, SyncSettingsActivity.class)));
        updateSyncStatus();

        // Pulihkan pendingUser kalau activity sempat di-recreate OS saat selfie
        // di depan — supaya hasil foto tetap tercatat sebagai clock in.
        if (savedInstanceState != null) {
            long savedUid = savedInstanceState.getLong("pending_login_uid", 0);
            if (savedUid > 0) pendingUser = userDao.getById(savedUid);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Sinkronisasi berkelanjutan: nyalakan service polling (jalan terus selama
        // app hidup, termasuk background) + tarik data terbaru, lalu segarkan daftar
        // staf supaya karyawan baru dari dashboard langsung bisa dipilih.
        com.crowja.damiupos.LocationService.ensureOnline(getApplicationContext());
        com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
        reloadUsers();
        updateSyncStatus();   // segarkan status koneksi (mis. setelah kembali dari provisioning)
        IntentFilter f = new IntentFilter(com.crowja.damiupos.sync.SyncEngine.ACTION_SYNCED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(syncReceiver, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(syncReceiver, f);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(syncReceiver); } catch (Exception ignored) {}
    }

    /** Muat ulang daftar saran nama staf aktif — apa yang sudah diketik user dibiarkan apa adanya. */
    private void reloadUsers() {
        if (userDao == null || userAdapter == null || etUser == null) return;
        // Hormati whitelist "boleh login" perangkat ini (sama seperti onCreate) — jangan
        // memunculkan kembali staf yang tak diizinkan saat sinkron membawa data baru.
        String deviceUuid = new com.crowja.damiupos.sync.SyncSettings(settingsDao).getDeviceUuid();
        healWhitelistIfStaffMissing(deviceUuid);
        List<User> fresh = userDao.getActiveForLogin(deviceUuid);
        users = fresh;
        userAdapter.clear();
        userAdapter.addAll(namesOf(fresh));
        userAdapter.notifyDataSetChanged();
    }

    /**
     * Self-healing: kalau whitelist device_staff_logins menyebut staf yang tak dikenal sama sekali
     * di tabel users lokal (mis. cursor sinkronisasi "staff" macet sebelum sampai ke barisnya —
     * kasus RAFI yang whitelisted di dashboard tapi tak pernah muncul di dropdown login), paksa
     * satu tarik-ulang staf dari epoch + sinkron segera. Aman dipanggil berulang: sekali sembuh,
     * hasUnknownWhitelistedStaff berikutnya sudah false sampai staf baru lain kena kasus sama.
     */
    private void healWhitelistIfStaffMissing(String deviceUuid) {
        if (userDao.hasUnknownWhitelistedStaff(deviceUuid)) {
            new com.crowja.damiupos.sync.SyncSettings(settingsDao).forceStaffRepull();
            com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
        }
    }

    private static java.util.List<String> namesOf(List<User> list) {
        java.util.List<String> names = new java.util.ArrayList<>(list.size());
        for (User u : list) names.add(u.getName());
        return names;
    }

    /** Nama yang diketik → User whitelist ini (cocok persis, tanpa besar-kecil huruf/spasi tepi);
     *  null bila tak ada yang cocok. Beberapa staf boleh berbagi nama sama di dunia nyata — yang
     *  pertama dalam daftar whitelist menang, cukup untuk kasus umum satu perangkat per staf. */
    private User resolveTypedUser(String typed) {
        if (users == null) return null;
        for (User u : users) {
            if (u.getName() != null && u.getName().trim().equalsIgnoreCase(typed)) return u;
        }
        return null;
    }

    /** Tampilkan status koneksi server di footer login + sesuaikan label tombol. */
    private void updateSyncStatus() {
        if (tvSyncStatus == null || settingsDao == null) return;
        SyncSettings cfg = new SyncSettings(settingsDao);
        if (cfg.isEnrolled()) {
            String branch = cfg.getBranchName();
            tvSyncStatus.setText(branch != null && !branch.isEmpty()
                    ? "✓ Terhubung ke server — " + branch
                    : "✓ Terhubung ke server");
        } else {
            tvSyncStatus.setText("Perangkat belum terhubung ke server");
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        // Selamatkan user yang menunggu selfie supaya clock in tidak hilang
        // kalau LoginActivity di-kill OS saat kamera di depan.
        if (pendingUser != null) outState.putLong("pending_login_uid", pendingUser.getId());
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SELFIE_LOGIN && pendingUser != null) {
            // Batal eksplisit di peringatan lokasi → jangan clock in, balik ke login.
            if (data != null && data.getBooleanExtra(
                    CameraCaptureActivity.EXTRA_USER_CANCELLED, false)) {
                pendingUser = null;
                return;
            }
            // Foto boleh null (kamera gagal/ditolak) — absensi tetap jalan.
            String photo = data != null
                    ? data.getStringExtra(CameraCaptureActivity.EXTRA_PHOTO_PATH) : null;
            // Vonis area absensi dari layar selfie (alasan sudah ditagih di sana bila di luar radius).
            boolean outOfRadius = data != null
                    && data.getBooleanExtra(CameraCaptureActivity.EXTRA_OUT_OF_RADIUS, false);
            int distanceM = data != null
                    ? data.getIntExtra(CameraCaptureActivity.EXTRA_DISTANCE_M, -1) : -1;
            String radiusReason = data != null
                    ? data.getStringExtra(CameraCaptureActivity.EXTRA_RADIUS_REASON) : null;
            long attId = new AttendanceDao(DatabaseHelper.getInstance(this))
                    .log(pendingUser.getId(), Attendance.EVENT_IN, photo,
                            outOfRadius, distanceM, radiusReason);
            LocationService.stampAttendanceLocation(this, attId);   // GPS clock-in untuk dashboard
            com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());   // absensi real-time
            settingsDao.setCurrentUser(pendingUser.getId(), pendingUser.getName());
            { com.crowja.damiupos.sync.SyncSettings kbCfg = new com.crowja.damiupos.sync.SyncSettings(settingsDao); kbCfg.setArmadaPromptPending(true); kbCfg.setArmadaPartner(""); }
            new SyncSettings(settingsDao).startMissedDuty(pendingUser.getId());   // ditanyakan IssueDutyActivity.askMissed
            // Shift terbuka → service polling tetap aktif (background) sepanjang
            // shift, termasuk saat istirahat, sampai Pulang.
            settingsDao.setShiftActive(true);
            // Jadwalkan pengingat "jam kerja terpenuhi" untuk shift ini
            // (re-arm otomatis menghitung jam kerja sebelum istirahat).
            WorkHoursReminder.schedule(getApplicationContext(), pendingUser.getId());
            Toast.makeText(this, "Selamat bekerja, " + pendingUser.getName() + " 👋",
                    Toast.LENGTH_SHORT).show();
            pendingUser = null;
            goToMain(true);   // staf clock in → MainActivity tampilkan info pending
        }
    }

    /**
     * "Lanjut Kerja" dari istirahat: clock in lagi TANPA PIN/selfie (shift masih terbuka). GPS tetap
     * distempel agar kepatuhan geofence di dashboard terjaga; hanya foto wajah yang dilewati. Login PIN
     * biasa tetap tersedia untuk ganti pengguna.
     */
    private void resumeFromBreak(User user) {
        // Istirahat kemarin yang tak pernah dilanjutkan: shift-nya sudah ditutup otomatis, jadi ini hari kerja baru.
        String[] last = new AttendanceDao(DatabaseHelper.getInstance(this)).lastEventAndLocalDate(user.getId());
        String today = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
        if (last != null && SessionGuard.decide(last[0], last[1], today) != SessionGuard.NONE) {
            new SyncSettings(settingsDao).startMissedDuty(user.getId());
        }
        long attId = new AttendanceDao(DatabaseHelper.getInstance(this))
                .log(user.getId(), Attendance.EVENT_IN, null);   // tanpa selfie pada lanjut cepat
        LocationService.stampAttendanceLocation(this, attId);    // GPS clock-in untuk dashboard/geofence
        com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());   // absensi real-time
        settingsDao.setCurrentUser(user.getId(), user.getName());
        { com.crowja.damiupos.sync.SyncSettings kbCfg = new com.crowja.damiupos.sync.SyncSettings(settingsDao); kbCfg.setArmadaPromptPending(true); kbCfg.setArmadaPartner(""); }
        settingsDao.setShiftActive(true);
        settingsDao.clearBreakUser();
        WorkHoursReminder.schedule(getApplicationContext(), user.getId());
        Toast.makeText(this, "Lanjut bekerja, " + user.getName() + " 👋", Toast.LENGTH_SHORT).show();
        goToMain(true);
    }

    private void goToMain(boolean justClockedInStaff) {
        // Dorong data (absensi, transaksi, dll.) ke server saat login supaya
        // admin selalu melihat data terkini di dashboard web. Tidak ada email.
        com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());

        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}
