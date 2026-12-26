package com.crowja.damiupos;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.crowja.damiupos.adapter.CustomerAdapter;
import com.crowja.damiupos.db.CustomerDao;
import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.DuplicateMerge;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.model.Customer;
import com.crowja.damiupos.paywall.PaywallDialogFragment;
import com.google.android.material.button.MaterialButton;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class CustomerListActivity extends AppCompatActivity
        implements CustomerAdapter.OnCustomerClickListener,
                   CustomerAdapter.OnSelectionChangedListener {

    private static final int REQUEST_PERMISSION_CONTACTS = 200;

    private RecyclerView rvCustomers;
    private TextView tvEmpty;
    private EditText etSearch;
    private CustomerAdapter adapter;
    private CustomerDao customerDao;
    private int sortMode = CustomerDao.SORT_NAME;
    private Toolbar toolbar;
    /** Marketing: filter "Hanya Pelanggan Hari Ini" (default AKTIF) — fokus ke akuisisi
     *  hari berjalan; hilangkan centang untuk melihat semua pelanggan. */
    private com.google.android.material.chip.Chip cbHariIni;
    /** Filter "Hanya Pelanggan Saya" (semua role): pelanggan kini branch-wide (semua perangkat),
     *  centang ini untuk fokus ke pelanggan milik perangkat ini saja. Default tak dicentang. */
    private com.google.android.material.chip.Chip cbSaya;
    /** Filter "Hanya Bermasalah" (semua role): tampilkan hanya pelanggan dengan issue aktif. */
    private com.google.android.material.chip.Chip cbBermasalah;
    /** Filter "Hanya Pelanggan Wilayah Saya": pelanggan yang wilayah petanya ditugaskan ke perangkat
     *  ini (config wilayah dari web). Hanya tampil bila perangkat ini punya wilayah tertugas. */
    private com.google.android.material.chip.Chip cbWilayahSaya;
    private boolean marketingUser = false;
    private boolean canDeleteCustomer = true;   // Admin/owner saja boleh hapus pelanggan dari HP
    /** "🔗 Gabungkan" (≥2 dipilih): lebur permanen lintas perangkat lewat server — setara
     *  kewenangan pemilik di web (canDestroy) → HANYA Admin yang login (multi user aktif), cermin
     *  gerbang CustomerMergeController. HP satu-pengguna (pemilik) tak punya identitas staf → server
     *  selalu 403, jadi aksinya disembunyikan (gabung lewat dashboard web). Staf/SPV/Marketing/
     *  Viewer/Pengisian juga tak melihatnya. Butuh sinkronisasi online. */
    private boolean canMergeCustomer = false;
    /** Dari Peta Pelanggan: id terpilih di peta → langsung alur Gabungkan yang sama. */
    public static final String EXTRA_MERGE_IDS = "merge_ids";
    /** Daftar yang SEDANG tampil (sudah dedup per orang) — sumber nama & angka di dialog Gabung. */
    private List<Customer> shownCustomers = new java.util.ArrayList<>();
    /** Filter "Ditambahkan" — rentang tanggal pendaftaran (created_at). Null = semua tanggal.
     *  STATIC (in-memory, level proses): filter TETAP berlaku saat user berpindah-pindah activity
     *  lalu kembali ke daftar pelanggan, dan otomatis BERSIH saat aplikasi di-restart (proses mati).
     *  Sengaja TIDAK disimpan ke SharedPreferences/DB. Clear manual = pilih "Semua Tanggal (Clear)". */
    private com.google.android.material.chip.Chip btnDateRange;
    /** Kepala daftar yang ikut tergulung (cari + chip filter + strip hari ini). */
    private com.google.android.material.appbar.AppBarLayout appBarFilters;
    private static String createdFrom = null;   // yyyy-MM-dd (tanggal lokal)
    private static String createdTo = null;
    private static String createdLabel = "Semua";   // label tombol utk dipulihkan saat kembali
    /** Filter "Wilayah Administratif" (Kecamatan/Desa, hasil reverse-geocode server) — null = tanpa
     *  filter level itu. STATIC seperti createdFrom/To: bertahan antar-kunjungan activity, bersih
     *  saat proses restart. */
    private static String selectedKecamatan = null;
    private static String selectedDesa = null;
    /** Kalau true, toolbar di-switch jadi mode "N dipilih" + menu Hapus. */
    private int selectedCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customer_list);

        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> {
            // Nav klik: kalau lagi selection mode → exit selection dulu,
            // baru tutup activity kalau ditekan sekali lagi.
            if (adapter != null && adapter.isSelectionMode()) {
                adapter.clearSelection();
            } else {
                finish();
            }
        });

        customerDao = new CustomerDao(DatabaseHelper.getInstance(this));

        rvCustomers = findViewById(R.id.rvCustomers);
        tvEmpty = findViewById(R.id.tvEmpty);
        etSearch = findViewById(R.id.etSearch);

        adapter = new CustomerAdapter(this);
        adapter.setOnSelectionChangedListener(this);
        rvCustomers.setLayoutManager(new LinearLayoutManager(this));
        rvCustomers.setHasFixedSize(true);
        rvCustomers.setAdapter(adapter);

        findViewById(R.id.fabAdd).setOnClickListener(v -> tryAddCustomer());

        // Marketing → tampilkan filter "Hanya Pelanggan Hari Ini", default dicentang.
        // (setChecked SEBELUM listener supaya tidak memicu load ganda; onResume yang memuat.)
        SettingsDao sess = new SettingsDao(DatabaseHelper.getInstance(this));
        long uid = sess.getCurrentUserId();
        com.crowja.damiupos.model.User cur = uid > 0
                ? new com.crowja.damiupos.db.UserDao(DatabaseHelper.getInstance(this)).getById(uid)
                : null;
        marketingUser = cur != null && cur.isMarketing();
        // Hapus pelanggan: Admin saja (uid<=0 = mode single-user/owner = boleh). Non-admin: tombol
        // "Hapus" di mode seleksi disembunyikan + aksi di-guard.
        canDeleteCustomer = uid <= 0 || cur == null || cur.canDeleteCustomer();
        // Gabung: lebih ketat dari Hapus — aturan SAMA dengan server (CustomerMergeController):
        // wajib Admin yang login, karena server menggerbang ORANG lewat X-Staff-Uuid. Multi user
        // mati = tak ada yang login = tak ada identitas staf = server pasti 403 → sembunyikan
        // (juga mengabaikan uid basi yang tertinggal saat multi user dimatikan dari web). Sync uuid
        // staf dicek saat aksi dijalankan (bisa baru tersinkron setelah layar ini dibuka).
        canMergeCustomer = new com.crowja.damiupos.sync.SyncSettings(sess).isEnrolled()
                && sess.isMultiUserEnabled() && cur != null && cur.isAdmin();
        cbHariIni = findViewById(R.id.cbHariIni);
        if (marketingUser) {
            cbHariIni.setVisibility(View.VISIBLE);
            // Default dicentang — KECUALI filter "Ditambahkan" (static, lintas-activity) sedang
            // aktif: keduanya memfilter created_at, jadi jangan tampil saling bertentangan.
            cbHariIni.setChecked(createdFrom == null);
            cbHariIni.setOnCheckedChangeListener((b, checked) -> {
                // "Hari Ini" dan rentang "Ditambahkan" sama-sama memfilter created_at → jangan
                // berlaku bersamaan; mengaktifkan "Hari Ini" mereset rentang ke Semua.
                if (checked) clearDateRange();
                loadCustomers(etSearch.getText().toString().trim());
            });
        }

        // "Hanya Pelanggan Saya" — semua role. Pelanggan sekarang branch-wide (tersinkron ke semua
        // perangkat); centang untuk hanya menampilkan milik perangkat ini.
        cbBermasalah = findViewById(R.id.cbBermasalah);
        cbBermasalah.setOnCheckedChangeListener((b, checked) ->
                loadCustomers(etSearch.getText().toString().trim()));
        cbWilayahSaya = findViewById(R.id.cbWilayahSaya);
        cbWilayahSaya.setOnCheckedChangeListener((b, checked) ->
                loadCustomers(etSearch.getText().toString().trim()));
        // Tampilkan filter wilayah hanya bila perangkat ini punya wilayah tertugas di config.
        if (deviceHasWilayah()) cbWilayahSaya.setVisibility(android.view.View.VISIBLE);
        cbSaya = findViewById(R.id.cbSaya);
        cbSaya.setOnCheckedChangeListener((b, checked) ->
                loadCustomers(etSearch.getText().toString().trim()));

        // Filter "Ditambahkan" — rentang tanggal pendaftaran pelanggan (untuk semua role).
        btnDateRange = findViewById(R.id.btnDateRange);
        // Ketukan men-toggle centang chip → pulihkan dulu (centang = rentang aktif), baru buka pemilih.
        btnDateRange.setOnClickListener(v -> { renderDateChip(); pickDateRange(); });
        // Pulihkan tampilan filter yang masih aktif (state static, bertahan lintas-activity).
        renderDateChip();
        setupCollapsingHeader();

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                // Debounce: satukan ketikan cepat → 1 query, bukan 1 query per huruf (berat di HP lama).
                scheduleSearch(s.toString().trim());
            }
        });
    }

    private final android.os.Handler searchHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable pendingSearch;

    private void scheduleSearch(String keyword) {
        if (pendingSearch != null) searchHandler.removeCallbacks(pendingSearch);
        pendingSearch = () -> loadCustomers(keyword);
        searchHandler.postDelayed(pendingSearch, 280);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        searchHandler.removeCallbacksAndMessages(null);   // jangan biarkan debounce menembak activity mati
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadCustomers(etSearch.getText().toString().trim());
        long[] mergeIds = getIntent().getLongArrayExtra(EXTRA_MERGE_IDS);
        if (mergeIds != null) {
            getIntent().removeExtra(EXTRA_MERGE_IDS);
            startMergeFromExtra(mergeIds);
        }
        // Muat ulang begitu sync membawa data baru — terutama tombstone salinan yang barusan
        // dilebur lewat "🔗 Gabungkan" (dan perubahan pelanggan dari web/HP lain).
        android.content.IntentFilter f = new android.content.IntentFilter(
                com.crowja.damiupos.sync.SyncEngine.ACTION_SYNCED);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(syncedReceiver, f, android.content.Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(syncedReceiver, f);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(syncedReceiver); } catch (Throwable ignored) {}
    }

    private final android.content.BroadcastReceiver syncedReceiver = new android.content.BroadcastReceiver() {
        @Override
        public void onReceive(android.content.Context ctx, Intent intent) {
            if (!isFinishing() && !isDestroyed()) loadCustomers(etSearch.getText().toString().trim());
        }
    };

    /**
     * Cek Free tier limit ({@link BuildConfig#FREE_MAX_CUSTOMERS}) sebelum
     * buka form pelanggan baru. Pro user lewat tanpa cek. Free user yang
     * sudah hit limit kena paywall — kalau dia unlock via rewarded ad,
     * form langsung dibuka.
     */
    private void tryAddCustomer() {
        SettingsDao settings = new SettingsDao(DatabaseHelper.getInstance(this));
        if (settings.isProActive()) {
            startActivity(new Intent(this, CustomerFormActivity.class));
            return;
        }
        int total = customerDao.getTotalCustomers();
        if (total < BuildConfig.FREE_MAX_CUSTOMERS) {
            startActivity(new Intent(this, CustomerFormActivity.class));
            return;
        }
        // Hit limit — show paywall
        String reason = "Pengguna Gratis dibatasi " + BuildConfig.FREE_MAX_CUSTOMERS
                + " pelanggan. Upgrade Pro untuk tambah pelanggan tanpa batas.";
        PaywallDialogFragment.show(getSupportFragmentManager(), reason,
                () -> startActivity(new Intent(this, CustomerFormActivity.class)));
    }

    /** Perangkat ini punya wilayah tertugas di config peta? (menentukan tampil-tidaknya filter wilayah). */
    private boolean deviceHasWilayah() {
        try {
            com.crowja.damiupos.sync.SyncSettings cfg =
                    new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
            String myUuid = cfg.getDeviceUuid();
            org.json.JSONArray z = Wilayah.parseZones(cfg.getWilayahZones());
            if (z == null || myUuid == null || myUuid.isEmpty()) return false;
            for (int i = 0; i < z.length(); i++) {
                org.json.JSONObject o = z.optJSONObject(i);
                if (o != null && myUuid.equals(o.optString("device", ""))) return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    private void loadCustomers(String keyword) {
        // Rentang "Ditambahkan" mendahului centang "Hari Ini" (keduanya memfilter created_at).
        boolean rangeActive = createdFrom != null && createdTo != null;
        boolean todayOnly = !rangeActive && marketingUser && cbHariIni != null && cbHariIni.isChecked();
        // Label selalu memuat jumlah pelanggan HARI INI (terlepas dari status centang),
        // supaya marketing tahu capaian akuisisi hari berjalan sekilas pandang.
        if (marketingUser && cbHariIni != null) {
            cbHariIni.setText("✨ Hari Ini (" + customerDao.countRegisteredToday() + ")");
        }
        List<Customer> list;
        if (keyword.isEmpty()) {
            if (rangeActive) list = customerDao.getAllCreatedBetween(sortMode, createdFrom, createdTo);
            else if (todayOnly) list = customerDao.getRegisteredToday(sortMode);
            else list = customerDao.getAll(sortMode);
        } else {
            if (rangeActive) list = customerDao.searchCreatedBetween(keyword, sortMode, createdFrom, createdTo);
            else if (todayOnly) list = customerDao.searchRegisteredToday(keyword, sortMode);
            else list = customerDao.search(keyword, sortMode);
        }
        renderTodayCards(keyword.isEmpty() && !rangeActive && !todayOnly);
        // Dedup tampilan DULU: satukan salinan lintas-perangkat (nomor sama, atau nama bila tanpa
        // nomor) jadi satu baris + JUMLAHKAN agregatnya — wakil = salinan MILIK perangkat ini bila
        // ada. Merge sebelum filter "Hanya Pelanggan Saya" supaya total tidak under-report.
        list = CustomerDao.dedupeForDisplay(list);
        // "Hanya Pelanggan Saya" di level ORANG: rep dipilih mengutamakan salinan sendiri, jadi
        // rep.isMine()==true iff grup punya salinan milik perangkat ini. Tetap tampilkan total penuh.
        if (cbSaya != null && cbSaya.isChecked()) {
            List<Customer> mine = new java.util.ArrayList<>();
            for (Customer c : list) if (c.isMine()) mine.add(c);
            list = mine;
        }
        // Filter "Hanya Bermasalah": sisakan pelanggan dengan issue aktif (hasOpenIssue).
        if (cbBermasalah != null && cbBermasalah.isChecked()) {
            List<Customer> flagged = new java.util.ArrayList<>();
            for (Customer c : list) if (c.hasOpenIssue()) flagged.add(c);
            list = flagged;
        }
        // Filter "Hanya Pelanggan Wilayah Saya": pelanggan yang wilayah petanya (arah dari depot)
        // ditugaskan ke PERANGKAT INI menurut config wilayah web.
        if (cbWilayahSaya != null && cbWilayahSaya.isChecked()) {
            com.crowja.damiupos.sync.SyncSettings cfg =
                    new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
            String center = cfg.getBranchCenter(), zones = cfg.getWilayahZones(), myUuid = cfg.getDeviceUuid();
            List<Customer> mine = new java.util.ArrayList<>();
            for (Customer c : list) {
                // Perangkat EFEKTIF: override per-pelanggan menang atas wilayah otomatis.
                String dev = Wilayah.effectiveDevice(c.getAssignedDeviceUuid(), center, zones,
                        c.getLatitude(), c.getLongitude());
                if (dev != null && dev.equals(myUuid)) mine.add(c);
            }
            list = mine;
        }
        // Filter "Wilayah Administratif" (Kecamatan/Desa, hasil reverse-geocode server).
        if (selectedKecamatan != null) {
            List<Customer> f = new java.util.ArrayList<>();
            for (Customer c : list) if (selectedKecamatan.equals(c.getKecamatan())) f.add(c);
            list = f;
        }
        if (selectedDesa != null) {
            List<Customer> f = new java.util.ArrayList<>();
            for (Customer c : list) if (selectedDesa.equals(c.getDesa())) f.add(c);
            list = f;
        }
        // Konsumsi gl/hr butuh perhitungan hari → sort di Java (DAO balikin urut nama).
        if (sortMode == CustomerDao.SORT_KONSUMSI) {
            java.util.Collections.sort(list, (a, b) ->
                    Double.compare(b.getKonsumsiPerHari(), a.getKonsumsiPerHari()));
        }
        shownCustomers = list;
        adapter.setData(list);

        if (list.isEmpty()) {
            tvEmpty.setText(rangeActive
                    ? "Tidak ada pelanggan ditambahkan pada rentang ini"
                    : todayOnly
                        ? "Belum ada pelanggan baru hari ini"
                        : getString(R.string.belum_ada_pelanggan));
            tvEmpty.setVisibility(View.VISIBLE);
            rvCustomers.setVisibility(View.GONE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            rvCustomers.setVisibility(View.VISIBLE);
        }
        expandHeaderIfStuck();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        rebuildMenu(menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        menu.clear();
        rebuildMenu(menu);
        return super.onPrepareOptionsMenu(menu);
    }

    /** Isi menu berdasarkan apakah lagi selection mode atau normal mode. */
    private void rebuildMenu(Menu menu) {
        if (selectedCount > 0) {
            // Selection mode — "Hapus" hanya untuk Admin/owner; Pilih Semua tetap untuk semua.
            if (canDeleteCustomer) {
                menu.add(0, 101, 0, "Hapus")
                        .setIcon(android.R.drawable.ic_menu_delete)
                        .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
            }
            // "Gabungkan" — minimal 2 terpilih & hanya peran berwenang (Admin/pemilik).
            if (canMergeCustomer && selectedCount >= 2) {
                menu.add(0, 103, 1, "🔗 Gabungkan")
                        .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
            }
            menu.add(0, 102, 2, "Pilih Semua")
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
            // Pilihan bertahan walau kata cari berubah → beri jalan jelas untuk mengosongkannya.
            menu.add(0, 104, 3, com.crowja.damiupos.util.KeepSelection.CLEAR_LABEL)
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
        } else {
            // Normal mode — menu existing
            menu.add(0, 4, 0, "Peta Persebaran")
                    .setIcon(android.R.drawable.ic_dialog_map)
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
            menu.add(0, 2, 1, "Urutkan")
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
            menu.add(0, 1, 2, "Sinkronisasi dari Kontak")
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
            // Dilebur lewat server → gerbangnya sama dengan "Gabungkan".
            if (canMergeCustomer) {
                menu.add(0, 3, 3, "Hapus Duplikat")
                        .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
            }
            String wilayahLabel = "Wilayah Administratif"
                    + (selectedKecamatan != null || selectedDesa != null ? " ●" : "");
            menu.add(0, 5, 4, wilayahLabel)
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == 1) { syncFromContacts(); return true; }
        if (id == 2) { showSortDialog(); return true; }
        if (id == 3) { confirmDedupe(); return true; }
        if (id == 5) { showAdminAreaFilterDialog(); return true; }
        if (id == 4) { startActivity(new Intent(this, CustomerMapActivity.class)); return true; }
        if (id == 101) { confirmDeleteSelected(); return true; }
        if (id == 102) { adapter.selectAll(); return true; }
        if (id == 104) { adapter.clearSelection(); return true; }
        if (id == 103) { startMergeSelected(); return true; }
        return super.onOptionsItemSelected(item);
    }

    private void showSortDialog() {
        final int[] modes = {
                CustomerDao.SORT_NAME,
                CustomerDao.SORT_TOTAL_ORDERED,
                CustomerDao.SORT_KONSUMSI,
                CustomerDao.SORT_PINJAM
        };
        String[] options = {
                "Nama (A-Z)",
                "Total Galon Order (terbanyak)",
                "Konsumsi Tertinggi (gl/hr)",
                "Galon Dipinjam (terbanyak)"
        };
        int checked = 0;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i] == sortMode) { checked = i; break; }
        }
        new AlertDialog.Builder(this)
                .setTitle("Urutkan Pelanggan")
                .setSingleChoiceItems(options, checked, (dialog, which) -> {
                    sortMode = modes[which];
                    loadCustomers(etSearch.getText().toString().trim());
                    dialog.dismiss();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    /** Dialog filter "Wilayah Administratif": 2 dropdown independen (Kecamatan/Desa) dari
     *  hasil reverse-geocode koordinat pelanggan (server) — "Semua" = tanpa filter level itu. */
    private void showAdminAreaFilterDialog() {
        android.widget.LinearLayout root = new android.widget.LinearLayout(this);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad / 2, pad, 0);

        final android.widget.Spinner[] spinners = new android.widget.Spinner[2];
        String[] labels = {"Kecamatan", "Desa"};
        List<List<String>> options = java.util.Arrays.asList(
                customerDao.getDistinctKecamatan(), customerDao.getDistinctDesa());
        String[] current = {selectedKecamatan, selectedDesa};

        for (int i = 0; i < 2; i++) {
            android.widget.TextView label = new android.widget.TextView(this);
            label.setText(labels[i]);
            label.setTextSize(12f);
            label.setPadding(0, pad / 2, 0, 0);
            root.addView(label);

            List<String> opts = new java.util.ArrayList<>();
            opts.add("Semua " + labels[i]);
            opts.addAll(options.get(i));
            android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<>(
                    this, android.R.layout.simple_spinner_item, opts);
            ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            android.widget.Spinner sp = new android.widget.Spinner(this);
            sp.setAdapter(ad);
            int sel = current[i] != null ? opts.indexOf(current[i]) : 0;
            sp.setSelection(Math.max(0, sel));
            root.addView(sp);
            spinners[i] = sp;
        }

        new AlertDialog.Builder(this)
                .setTitle("Wilayah Administratif")
                .setView(root)
                .setPositiveButton("Terapkan", (d, w) -> {
                    selectedKecamatan = spinners[0].getSelectedItemPosition() == 0 ? null
                            : (String) spinners[0].getSelectedItem();
                    selectedDesa = spinners[1].getSelectedItemPosition() == 0 ? null
                            : (String) spinners[1].getSelectedItem();
                    invalidateOptionsMenu();
                    loadCustomers(etSearch.getText().toString().trim());
                })
                .setNeutralButton("Reset", (d, w) -> {
                    selectedKecamatan = null;
                    selectedDesa = null;
                    invalidateOptionsMenu();
                    loadCustomers(etSearch.getText().toString().trim());
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // ==========================================================================
    // Filter "Ditambahkan" (rentang tanggal pendaftaran / created_at)
    // ==========================================================================

    /** Dialog preset rentang tanggal "Ditambahkan" (+ opsi rentang kustom). */
    private void pickDateRange() {
        String[] options = {"Semua Tanggal (Clear)", "Hari Ini", "7 Hari Terakhir",
                "30 Hari Terakhir", "Bulan Ini", "Rentang Kustom..."};
        new AlertDialog.Builder(this)
                .setTitle("Ditambahkan (Tanggal Daftar)")
                .setItems(options, (d, which) -> {
                    Calendar cal = Calendar.getInstance();
                    String today = fmt(cal);
                    switch (which) {
                        case 0: applyDateRange(null, null, "Semua"); break;
                        case 1: applyDateRange(today, today, "Hari Ini"); break;
                        case 2:
                            cal.add(Calendar.DAY_OF_YEAR, -6);
                            applyDateRange(fmt(cal), today, "7 Hari"); break;
                        case 3:
                            cal.add(Calendar.DAY_OF_YEAR, -29);
                            applyDateRange(fmt(cal), today, "30 Hari"); break;
                        case 4:
                            cal.set(Calendar.DAY_OF_MONTH, 1);
                            applyDateRange(fmt(cal), today, "Bulan Ini"); break;
                        case 5: pickCustomRange(); break;
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    /** Rentang kustom: pilih tanggal awal lalu tanggal akhir (dibalik otomatis bila terbalik). */
    private void pickCustomRange() {
        Calendar cal = Calendar.getInstance();
        DatePickerDialog start = new DatePickerDialog(this, (vS, y1, m1, d1) -> {
            Calendar s = Calendar.getInstance();
            s.set(y1, m1, d1);
            String sd = fmt(s);
            DatePickerDialog end = new DatePickerDialog(this, (vE, y2, m2, d2) -> {
                Calendar e = Calendar.getInstance();
                e.set(y2, m2, d2);
                String ed = fmt(e);
                String from = sd, to = ed;
                if (from.compareTo(to) > 0) { String tmp = from; from = to; to = tmp; }
                applyDateRange(from, to, from + " → " + to);
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
            end.setTitle("Tanggal Akhir");
            end.show();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        start.setTitle("Tanggal Awal");
        start.show();
    }

    /** Terapkan rentang (from/to = null → Semua) + segarkan daftar tepat sekali.
     *  State-nya static → tetap berlaku saat user berpindah activity (sampai Clear / app restart). */
    private void applyDateRange(String from, String to, String label) {
        createdFrom = from;
        createdTo = to;
        createdLabel = label;
        renderDateChip();
        // Memilih tanggal via tombol = mengambil alih filter created_at → matikan centang "Hari Ini"
        // (marketing) supaya tak saling menimpa, termasuk saat memilih "Semua" (lihat semua tanggal).
        // setChecked(false) sudah memicu reload (nilai rentang sudah di-set), jadi tak memuat dobel.
        if (marketingUser && cbHariIni != null && cbHariIni.isChecked()) {
            cbHariIni.setChecked(false);
        } else {
            loadCustomers(etSearch.getText().toString().trim());
        }
    }

    /** Reset rentang ke Semua (tanpa reload — pemanggil yang memuat ulang). */
    private void clearDateRange() {
        createdFrom = null;
        createdTo = null;
        createdLabel = "Semua";
        renderDateChip();
    }

    /** Chip "📅 Ditambahkan": label rentang + tercentang (biru) selama rentang aktif. */
    private void renderDateChip() {
        if (btnDateRange == null) return;
        btnDateRange.setText("📅 Ditambahkan: " + (createdLabel != null ? createdLabel : "Semua"));
        btnDateRange.setChecked(createdFrom != null && createdTo != null);
    }

    /** Kepala daftar ikut tergulung bersama daftar, tapi tak bisa diseret sendiri — menyentuh kotak cari
     *  atau menggeser chip tak boleh ikut menggulung kepala. */
    private void setupCollapsingHeader() {
        View v = findViewById(R.id.appBarFilters);
        if (!(v instanceof com.google.android.material.appbar.AppBarLayout)) return;
        appBarFilters = (com.google.android.material.appbar.AppBarLayout) v;
        if (appBarFilters.getLayoutParams() instanceof androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams) {
            com.google.android.material.appbar.AppBarLayout.Behavior b =
                    new com.google.android.material.appbar.AppBarLayout.Behavior();
            b.setDragCallback(new com.google.android.material.appbar.AppBarLayout.Behavior.DragCallback() {
                @Override
                public boolean canDrag(@NonNull com.google.android.material.appbar.AppBarLayout appBarLayout) {
                    return false;
                }
            });
            ((androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams) appBarFilters.getLayoutParams())
                    .setBehavior(b);
        }
    }

    /** Daftar yang kini tak bisa digulir (pendek/kosong) tak akan pernah memunculkan kepala yang sedang
     *  tersembunyi → munculkan sendiri supaya cari & filter tetap terjangkau. */
    private void expandHeaderIfStuck() {
        if (appBarFilters == null || rvCustomers == null) return;
        rvCustomers.post(() -> {
            if (isFinishing() || isDestroyed()) return;
            if (!rvCustomers.canScrollVertically(1) && !rvCustomers.canScrollVertically(-1)) {
                appBarFilters.setExpanded(true, true);
            }
        });
    }

    private String fmt(Calendar c) {
        return String.format(Locale.US, "%04d-%02d-%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    /** Konfirmasi lalu jalankan pembersihan duplikat pelanggan. */
    private void confirmDedupe() {
        if (!canMergeCustomer) return;
        if (mergeStaffUuid() == null) {
            showStaffNotSyncedDialog();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Hapus Duplikat")
                .setMessage("Rapikan daftar pelanggan?\n\n"
                        + "1. Nomor HP SAMA → digabungkan jadi satu (diutamakan yang punya "
                        + "transaksi, koordinat, lalu foto). Transaksi, hutang, cashback, dan gift ikut "
                        + "pindah; sisanya terhapus di semua perangkat dan web.\n\n"
                        + "2. Nama SAMA tapi nomor BERBEDA (mis. satu usaha dua nomor) → "
                        + "diberi nomor \"Nama #1\", \"Nama #2\", … (tidak dihapus).\n\n"
                        + "Butuh internet. Tidak bisa dibatalkan.")
                .setPositiveButton("Rapikan", (d, w) -> runDedupe())
                .setNegativeButton("Batal", null)
                .show();
    }

    /** Sinkron dulu (catatan yang belum terkirim ikut hilang bersama salinannya) → lebur per nomor di
     *  server → sinkron lagi → beri nomor nama yang sama. */
    private void runDedupe() {
        final String staffUuid = mergeStaffUuid();
        if (staffUuid == null) {
            showStaffNotSyncedDialog();
            return;
        }
        final java.util.concurrent.atomic.AtomicBoolean stop = new java.util.concurrent.atomic.AtomicBoolean();
        final AlertDialog progress = new AlertDialog.Builder(this)
                .setTitle("Hapus Duplikat")
                .setMessage("Menyinkronkan data…")
                .setCancelable(false)
                .setNegativeButton("Berhenti", (d, w) -> stop.set(true))
                .show();
        final android.content.Context app = getApplicationContext();
        final String actor = new SettingsDao(DatabaseHelper.getInstance(app)).getCurrentUserName();
        new Thread(() -> {
            String report;
            try {
                report = dedupeInBackground(app, staffUuid, actor, stop, text -> runOnUiThread(() -> {
                    if (progress.isShowing()) progress.setMessage(text);
                }));
            } catch (Exception e) {
                report = "Gagal merapikan — cek daftar pelanggan sebelum mengulang.";
            }
            com.crowja.damiupos.sync.SyncScheduler.syncNow(app);
            final String msg = report;
            runOnUiThread(() -> {
                try { if (progress.isShowing()) progress.dismiss(); } catch (Exception ignored) { }
                if (isFinishing() || isDestroyed()) return;
                loadCustomers(etSearch.getText().toString().trim());
                new AlertDialog.Builder(this)
                        .setTitle("Rapikan Pelanggan")
                        .setMessage(msg)
                        .setPositiveButton("OK", null)
                        .show();
            });
        }).start();
    }

    private interface DedupeStatus { void show(String text); }

    /** Isi {@link #runDedupe} di thread latar. @return laporan untuk pengguna. */
    private String dedupeInBackground(android.content.Context app, String staffUuid, String actor,
                                      java.util.concurrent.atomic.AtomicBoolean stop, DedupeStatus status) {
        com.crowja.damiupos.sync.SyncEngine engine = new com.crowja.damiupos.sync.SyncEngine(app);
        if (!engine.sync().ok) {
            return "Sinkronisasi gagal, jadi belum ada yang digabung. Periksa koneksi internet lalu ulangi.";
        }
        final DuplicateMerge.Plan plan = DuplicateMerge.plan(customerDao.duplicateRows());
        final int total = plan.groups.size();
        final com.crowja.damiupos.sync.SyncApi api = new com.crowja.damiupos.sync.SyncApi(
                new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(DatabaseHelper.getInstance(app))));
        DuplicateMerge.Outcome r = DuplicateMerge.run(plan.groups,
                g -> api.mergeCustomers(g.survivorUuid, g.uuids, true, staffUuid, actor).optInt("merged", 0),
                new DuplicateMerge.Control() {
                    @Override public boolean stopped() { return stop.get(); }
                    @Override public void progress(int i) {
                        status.show("Menggabungkan nomor " + (i + 1) + " dari " + total + "…");
                    }
                    @Override public void waitForQuota() throws InterruptedException {
                        status.show("Server membatasi kecepatan, menunggu sebentar…");
                        for (int i = 0; i < 10 && !stop.get(); i++) Thread.sleep(1000);
                    }
                });

        int renamed = 0;
        if (r.error == null && !r.stopped) {
            if (r.groups > 0) {
                status.show("Menyinkronkan hasil…");
                engine.sync();
            }
            renamed = customerDao.numberDuplicateNames(plan.loserIds);
        }

        StringBuilder sb = new StringBuilder();
        if (r.error != null) {
            sb.append("Berhenti di tengah: ").append(mergeErrorMessage(r.error)).append("\n\n");
        } else if (r.stopped) {
            sb.append("Dihentikan. Yang sudah digabung tetap tergabung.\n\n");
        }
        if (r.deleted > 0) {
            sb.append(r.deleted).append(" pelanggan duplikat (nomor HP sama) digabungkan dari ")
                    .append(r.groups).append(" nomor.\n");
        }
        if (r.skipped > 0) {
            sb.append(r.skipped).append(" nomor dilewati server")
                    .append(r.skipMessage != null ? ": " + r.skipMessage : ".").append("\n");
        }
        if (plan.unsynced > 0) {
            sb.append(plan.unsynced).append(" nomor dilewati karena datanya belum terkirim ke server. ")
                    .append("Sinkronkan lalu ulangi.\n");
        }
        if (renamed > 0) {
            sb.append(renamed).append(" pelanggan bernama sama diberi nomor #1, #2, ….\n");
        }
        return sb.length() == 0 ? "Tidak ada duplikat nomor HP atau nama sama ditemukan." : sb.toString().trim();
    }

    /** Galat gabung (satuan maupun massal) → pesan untuk pengguna. */
    private static String mergeErrorMessage(Exception e) {
        if (!(e instanceof com.crowja.damiupos.sync.SyncApi.SyncException)) {
            return "Gagal menggabungkan — periksa koneksi internet, lalu cek daftar sebelum mengulang.";
        }
        com.crowja.damiupos.sync.SyncApi.SyncException se = (com.crowja.damiupos.sync.SyncApi.SyncException) e;
        String msg = se.serverMessage();
        if (msg != null) return msg;
        return se.code == 403 ? "Anda tidak berwenang menggabungkan pelanggan."
                : se.code == 401 ? "Perangkat tidak lagi terotorisasi — hubungkan ulang di Pengaturan."
                : se.code == 422 ? "Pelanggan terpilih tidak bisa digabung."
                : "Gagal menggabungkan (kode " + se.code + ").";
    }

    private void syncFromContacts() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.READ_CONTACTS}, REQUEST_PERMISSION_CONTACTS);
            return;
        }
        startActivity(new Intent(this, ContactPickerActivity.class));
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSION_CONTACTS) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                syncFromContacts();
            } else {
                Toast.makeText(this, "Permission kontak ditolak", Toast.LENGTH_SHORT).show();
            }
        }
    }

    /** Kartu sorotan seperti web: "Pelanggan Baru Hari Ini" (hijau) & "Diedit Hari Ini" (biru).
     *  Hanya di tampilan default (tanpa cari / filter tanggal). Ketuk nama = buka detail. */
    private void renderTodayCards(boolean show) {
        android.widget.LinearLayout host = findViewById(R.id.llTodayCards);
        if (host == null) return;
        host.removeAllViews();
        if (!show) { host.setVisibility(View.GONE); return; }
        List<Customer> fresh = CustomerDao.dedupeForDisplay(customerDao.getRegisteredToday(sortMode));
        java.util.Map<String, String> edited = customerDao.editedTodayKeys();
        List<Customer> eds = new java.util.ArrayList<>();
        java.util.Map<String, String> edTime = new java.util.HashMap<>();
        if (!edited.isEmpty()) {
            java.util.Map<String, Customer> byKey = new java.util.HashMap<>();
            for (Customer c : CustomerDao.dedupeForDisplay(customerDao.getAll(sortMode))) byKey.put(CustomerDao.personKey(c), c);
            java.util.Set<String> freshKeys = new java.util.HashSet<>();
            for (Customer c : fresh) freshKeys.add(CustomerDao.personKey(c));
            for (java.util.Map.Entry<String, String> e : edited.entrySet()) {
                Customer c = byKey.get(e.getKey());
                if (c == null || freshKeys.contains(e.getKey())) continue;
                eds.add(c);
                edTime.put(e.getKey(), e.getValue());
            }
        }
        if (fresh.isEmpty() && eds.isEmpty()) { host.setVisibility(View.GONE); return; }
        host.setVisibility(View.VISIBLE);
        if (!fresh.isEmpty()) host.addView(todayStrip("🆕 " + fresh.size(), "Pelanggan baru hari ini",
                0xFFF0FDF4, 0xFFBBF7D0, 0xFFDCFCE7, 0xFF065F46, fresh, c -> todayTime(c.getCreatedAt())));
        if (!eds.isEmpty()) host.addView(todayStrip("✏️ " + eds.size(), "Pelanggan diedit hari ini",
                0xFFF0F9FF, 0xFFBAE6FD, 0xFFE0F2FE, 0xFF075985, eds,
                c -> "✏️ " + edTime.get(CustomerDao.personKey(c))));
    }

    private static String todayTime(String iso) {
        if (iso == null || iso.length() < 16) return "";
        if (iso.endsWith("Z")) {
            try {
                java.text.SimpleDateFormat in = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm", java.util.Locale.US);
                in.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                java.util.Date d = in.parse(iso.substring(0, 16));
                return new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(d);
            } catch (Exception ignored) {
            }
        }
        return iso.substring(11, 16);
    }

    /**
     * Satu strip ringkas: lencana kiri tetap (jumlah + "hari ini") + chip pelanggan yang digeser ke samping
     * (nama + 📷/📍; baris 2: nomor · jam). Dulu judul makan satu baris sendiri + chip besar (±2× tingginya).
     */
    private View todayStrip(String count, String desc, int bg, int stroke, int badgeBg, int fg, List<Customer> list,
                            java.util.function.Function<Customer, String> time) {
        float dp = getResources().getDisplayMetrics().density;
        android.widget.LinearLayout strip = new android.widget.LinearLayout(this);
        strip.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        strip.setGravity(android.view.Gravity.CENTER_VERTICAL);
        int p = (int) (4 * dp);
        strip.setPadding(p, p, p, p);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(bg);
        g.setStroke((int) dp, stroke);
        g.setCornerRadius(10 * dp);
        strip.setBackground(g);
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, (int) (4 * dp), 0, 0);
        strip.setLayoutParams(lp);
        strip.setContentDescription(desc);

        TextView badge = new TextView(this);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(count);
        sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, sb.length(), 0);
        int sub = sb.length();
        sb.append("\nhari ini");
        sb.setSpan(new android.text.style.RelativeSizeSpan(0.78f), sub, sb.length(), 0);
        badge.setText(sb);
        badge.setTextColor(fg);
        badge.setTextSize(14);
        badge.setGravity(android.view.Gravity.CENTER);
        badge.setMinWidth((int) (52 * dp));
        int bh = (int) (6 * dp), bv = (int) (3 * dp);
        badge.setPadding(bh, bv, bh, bv);
        android.graphics.drawable.GradientDrawable gb = new android.graphics.drawable.GradientDrawable();
        gb.setColor(badgeBg);
        gb.setCornerRadius(8 * dp);
        badge.setBackground(gb);
        strip.addView(badge);

        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        android.widget.LinearLayout.LayoutParams hl = new android.widget.LinearLayout.LayoutParams(0, -2, 1f);
        hl.setMargins((int) (6 * dp), 0, 0, 0);
        hs.setLayoutParams(hl);
        android.widget.LinearLayout row = new android.widget.LinearLayout(this);
        for (Customer c : list) {
            TextView t = new TextView(this);
            boolean foto = (c.getPhotoUrl() != null && !c.getPhotoUrl().isEmpty())
                    || (c.getPhotoPath() != null && !c.getPhotoPath().isEmpty());
            boolean geo = c.getLatitude() != 0 || c.getLongitude() != 0;
            String phone = c.getPhone() != null && !c.getPhone().isEmpty() ? c.getPhone() : "Tanpa nomor";
            String name = c.getName() == null ? "" : c.getName().trim();
            if (name.length() > 24) name = name.substring(0, 23) + "…";
            android.text.SpannableStringBuilder ct = new android.text.SpannableStringBuilder(name);
            ct.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, ct.length(), 0);
            ct.append(' ').append(foto ? "📷" : "🚫📷").append(geo ? "📍" : "🚫📍");
            int meta = ct.length();
            ct.append("\n").append(phone).append(" · ").append(time.apply(c));
            ct.setSpan(new android.text.style.RelativeSizeSpan(0.92f), meta, ct.length(), 0);
            ct.setSpan(new android.text.style.ForegroundColorSpan(0xFF475569), meta, ct.length(), 0);
            t.setText(ct);
            t.setTextColor(0xFF1E293B);
            t.setTextSize(12);
            t.setMaxLines(2);
            int qh = (int) (8 * dp), qv = (int) (3 * dp);
            t.setPadding(qh, qv, qh, qv);
            android.graphics.drawable.GradientDrawable cg = new android.graphics.drawable.GradientDrawable();
            cg.setColor(0xFFFFFFFF);
            cg.setStroke((int) dp, stroke);
            cg.setCornerRadius(8 * dp);
            t.setBackground(cg);
            android.widget.LinearLayout.LayoutParams cl = new android.widget.LinearLayout.LayoutParams(-2, -2);
            cl.setMargins(0, 0, (int) (6 * dp), 0);
            t.setLayoutParams(cl);
            t.setOnClickListener(v -> onCustomerClick(c));
            row.addView(t);
        }
        hs.addView(row);
        strip.addView(hs);
        return strip;
    }

    @Override
    public void onCustomerClick(Customer customer) {
        Intent intent = new Intent(this, CustomerDetailActivity.class);
        intent.putExtra("customer_id", customer.getId());
        startActivity(intent);
    }

    // ==========================================================================
    // Multi-select + bulk delete
    // ==========================================================================

    @Override
    public void onSelectionChanged(int count) {
        this.selectedCount = count;
        // Update toolbar title + nav icon supaya jelas user lagi di mode mana
        if (count > 0) {
            toolbar.setTitle(com.crowja.damiupos.util.KeepSelection.label(count, adapter.getHiddenSelectedCount()));
            toolbar.setNavigationIcon(android.R.drawable.ic_menu_close_clear_cancel);
        } else {
            toolbar.setTitle(R.string.pelanggan);
            toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        }
        // Refresh menu (Hapus/Pilih Semua vs Urutkan/Sinkronisasi)
        invalidateOptionsMenu();
    }

    private void confirmDeleteSelected() {
        if (!canDeleteCustomer) {   // guard: non-admin tak boleh hapus (mis. via jalur tak terduga)
            Toast.makeText(this, "Hanya Admin yang boleh menghapus pelanggan", Toast.LENGTH_SHORT).show();
            return;
        }
        Set<Long> ids = new java.util.HashSet<>(adapter.getSelectedIds());
        if (ids.isEmpty()) return;
        Set<Long> unsent = customerDao.idsWithUnsentRows(ids);
        if (!unsent.isEmpty()) com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
        ids.removeAll(unsent);
        String skipped = unsent.isEmpty() ? "" : unsent.size() + " pelanggan dilewati karena masih punya catatan yang "
                + "belum terkirim ke server. Sinkron sedang dijalankan; coba lagi sebentar.";
        if (ids.isEmpty()) {
            new AlertDialog.Builder(this).setTitle("Belum bisa dihapus").setMessage(skipped)
                    .setPositiveButton("OK", null).show();
            return;
        }
        int n = ids.size();
        new AlertDialog.Builder(this)
                .setTitle("Hapus Pelanggan")
                .setMessage("Hapus " + n + " pelanggan terpilih beserta riwayat transaksinya? "
                        + "Tindakan ini tidak bisa dibatalkan." + (skipped.isEmpty() ? "" : "\n\n" + skipped))
                .setPositiveButton("Hapus", (d, w) -> {
                    int deleted = customerDao.deleteMany(ids);
                    adapter.clearSelection();
                    loadCustomers(etSearch.getText().toString().trim());
                    Toast.makeText(this, deleted + " pelanggan dihapus",
                            Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // ==========================================================================
    // Gabung Pelanggan ("🔗 Gabungkan") — cermin tombol Gabung di web, dieksekusi SERVER
    // ==========================================================================

    /** Nama dasar "Umum" (tanpa akhiran "#N", huruf besar/kecil & spasi diabaikan) — cermin
     *  CustomerMerge::baseKey di server: pelanggan kios generik tak boleh pernah dilebur. */
    private static boolean isUmumName(String name) {
        if (name == null) return false;
        String base = name.replaceAll("\\s*#\\d+\\s*$", "").trim().replaceAll("\\s+", " ");
        return CustomerDao.UMUM_NAME.equalsIgnoreCase(base);
    }

    /** Baris pelanggan sudah ter-push ke server (synced=1)? Perubahan lokal yang belum terkirim
     *  membuatnya synced=0 lagi sampai sync berikutnya. */
    private boolean isPushed(long customerId) {
        try (android.database.Cursor c = DatabaseHelper.getInstance(this).getReadableDatabase().query(
                DatabaseHelper.TABLE_CUSTOMERS, new String[]{DatabaseHelper.COL_SYNCED},
                DatabaseHelper.COL_ID + "=?", new String[]{String.valueOf(customerId)},
                null, null, null)) {
            return c.moveToFirst() && c.getInt(0) == 1;
        } catch (Exception e) {
            return false;
        }
    }

    /** sync_uuid staf yang login — identitas ORANG yang diminta server (header X-Staff-Uuid).
     *  Null bila tak ada yang login atau baris stafnya belum tersinkron (belum punya uuid). */
    private String mergeStaffUuid() {
        DatabaseHelper db = DatabaseHelper.getInstance(this);
        long uid = new SettingsDao(db).getCurrentUserId();
        if (uid <= 0) return null;
        String u = new com.crowja.damiupos.db.UserDao(db).getSyncUuidById(uid);
        return u == null || u.trim().isEmpty() ? null : u.trim();
    }

    /** Akun Admin yang login belum tersinkron → server tak bisa memverifikasinya (403). Sinkron dulu,
     *  JANGAN kirim permintaan yang pasti ditolak setelah dua dialog konfirmasi. */
    private void showStaffNotSyncedDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Sinkronkan Dulu")
                .setMessage("Akun Anda belum tersinkron ke server, jadi server belum bisa memastikan "
                        + "Anda Admin.\n\nSinkronkan dulu, tunggu sebentar, lalu ulangi Gabungkan.")
                .setPositiveButton("Sinkronkan Sekarang", (d, w) -> {
                    com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
                    Toast.makeText(this, "Sinkronisasi dimulai…", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    /** "🔗 Gabungkan": validasi pilihan (bukan "Umum", semua sudah tersinkron) → dialog pilih data
     *  yang dipertahankan. Server yang mengeksekusi (pindah semua referensi + tombstone salinan
     *  lain), sama dengan tombol Gabung di web — jadi hasilnya identik di semua perangkat. */
    private void startMergeSelected() {
        if (!canMergeCustomer) {   // guard: menu hanya muncul utk peran berwenang
            Toast.makeText(this, "Hanya Admin yang login yang boleh menggabungkan pelanggan — "
                    + "atau gabungkan lewat dashboard web", Toast.LENGTH_LONG).show();
            return;
        }
        // Cek identitas staf SEBELUM dialog: tanpa sync uuid server pasti menolak.
        if (mergeStaffUuid() == null) {
            showStaffNotSyncedDialog();
            return;
        }
        Set<Long> ids = adapter.getSelectedIds();
        // Urutan mengikuti daftar yang tampil (bukan urutan HashSet) supaya mudah dicocokkan;
        // pilihan yang sedang tersembunyi pencarian menyusul dari data lengkap — tetap ikut digabung.
        List<Customer> picked = new java.util.ArrayList<>();
        Set<Long> got = new java.util.HashSet<>();
        for (Customer c : shownCustomers) if (ids.contains(c.getId()) && got.add(c.getId())) picked.add(c);
        if (got.size() < ids.size()) {
            for (Customer c : CustomerDao.dedupeForDisplay(customerDao.getAll(CustomerDao.SORT_NAME))) {
                if (ids.contains(c.getId()) && got.add(c.getId())) picked.add(c);
            }
        }
        startMerge(picked);
    }

    /** Pilihan dari peta: baris dedup yang sama dengan peta, tak terpengaruh filter daftar. */
    private void startMergeFromExtra(long[] raw) {
        Set<Long> ids = new java.util.HashSet<>();
        for (long id : raw) ids.add(id);
        List<Customer> picked = new java.util.ArrayList<>();
        for (Customer c : CustomerDao.dedupeForDisplay(customerDao.getAll(CustomerDao.SORT_NAME))) {
            if (ids.contains(c.getId())) picked.add(c);
        }
        startMerge(picked);
    }

    private void startMerge(List<Customer> picked) {
        if (picked.size() < 2) {
            Toast.makeText(this, "Pilih minimal 2 pelanggan untuk digabung", Toast.LENGTH_SHORT).show();
            return;
        }
        for (Customer c : picked) {
            if (isUmumName(c.getName())) {
                new AlertDialog.Builder(this)
                        .setTitle("Tidak Bisa Digabung")
                        .setMessage("Pelanggan “" + c.getName() + "” tidak boleh digabung — riwayat "
                                + "pembeli umum tiap perangkat harus tetap terpisah. Hilangkan centangnya dulu.")
                        .setPositiveButton("OK", null)
                        .show();
                return;
            }
        }
        // Server hanya mengenal pelanggan yang SUDAH terkirim. Baris tanpa uuid / dengan perubahan
        // lokal yang belum di-push → sinkron dulu: push susulan sesudah lebur bisa menghidupkan
        // lagi salinan yang barusan dihapus server.
        List<String> uuids = new java.util.ArrayList<>();
        List<String> unsynced = new java.util.ArrayList<>();
        for (Customer c : picked) {
            String u = customerDao.getSyncUuidById(c.getId());
            if (u == null || u.isEmpty() || !isPushed(c.getId())) unsynced.add(c.getName());
            else uuids.add(u);
        }
        if (!unsynced.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("Sinkronkan Dulu")
                    .setMessage("Pelanggan berikut belum tersinkron ke server:\n\n• "
                            + android.text.TextUtils.join("\n• ", unsynced)
                            + "\n\nSinkronkan dulu, tunggu sebentar, lalu ulangi Gabungkan.")
                    .setPositiveButton("Sinkronkan Sekarang", (d, w) -> {
                        com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
                        Toast.makeText(this, "Sinkronisasi dimulai…", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("Batal", null)
                    .show();
            return;
        }
        showMergeChoiceDialog(picked, uuids);
    }

    /** Dialog 1/2: "Pertahankan data dari:" (radio, default = transaksi terbanyak) + centang
     *  "Kumpulkan semua nomor HP" + peringatan permanen. {@code uuids} sejajar dengan {@code picked}. */
    private void showMergeChoiceDialog(List<Customer> picked, List<String> uuids) {
        float dp = getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * dp);
        int colPrimary = ContextCompat.getColor(this, R.color.text_primary);
        int colSecondary = ContextCompat.getColor(this, R.color.text_secondary);

        android.widget.LinearLayout root = new android.widget.LinearLayout(this);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.setPadding(pad, pad / 2, pad, pad / 2);

        TextView label = new TextView(this);
        label.setText("Pertahankan data dari:");
        label.setTextColor(colPrimary);
        label.setTextSize(14f);
        label.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        root.addView(label);

        // Default = transaksi terbanyak (seri → galon terbanyak): biasanya salinan "utama".
        int best = 0;
        for (int i = 1; i < picked.size(); i++) {
            Customer a = picked.get(i), b = picked.get(best);
            if (a.getTotalTransaksi() > b.getTotalTransaksi()
                    || (a.getTotalTransaksi() == b.getTotalTransaksi()
                        && a.getGalonTotalOrdered() > b.getGalonTotalOrdered())) {
                best = i;
            }
        }

        final android.widget.RadioGroup group = new android.widget.RadioGroup(this);
        group.setOrientation(android.widget.RadioGroup.VERTICAL);
        int bestId = View.NO_ID;
        for (int i = 0; i < picked.size(); i++) {
            Customer c = picked.get(i);
            android.widget.RadioButton rb = new android.widget.RadioButton(this);
            rb.setId(View.generateViewId());
            rb.setTag(i);
            rb.setTextColor(colPrimary);
            rb.setPadding(rb.getPaddingLeft(), pad / 3, rb.getPaddingRight(), pad / 3);

            android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
            sb.append(c.getName() != null && !c.getName().isEmpty() ? c.getName() : "(tanpa nama)");
            sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                    0, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            int s = sb.length();
            String phone = c.getPhone() != null && !c.getPhone().trim().isEmpty()
                    ? c.getPhone().trim() : "tanpa nomor";
            sb.append("\n").append(phone)
                    .append("  ·  ").append(String.valueOf(c.getTotalTransaksi())).append(" trx")
                    .append("  ·  ").append(String.valueOf(c.getGalonTotalOrdered())).append(" galon");
            List<String> origins = c.getOriginLabels();
            if (origins != null && !origins.isEmpty()) {
                sb.append("\n📱 ").append(android.text.TextUtils.join(" + ", origins));
            } else if (c.isMine()) {
                sb.append("\n📱 Perangkat ini");
            }
            sb.setSpan(new android.text.style.ForegroundColorSpan(colSecondary),
                    s, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.RelativeSizeSpan(0.85f),
                    s, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            rb.setText(sb);
            group.addView(rb);
            if (i == best) bestId = rb.getId();
        }
        if (bestId != View.NO_ID) group.check(bestId);   // check() SETELAH addView — setChecked lebih awal diabaikan grup
        root.addView(group);

        final com.google.android.material.checkbox.MaterialCheckBox cbPhones =
                new com.google.android.material.checkbox.MaterialCheckBox(this);
        cbPhones.setText("Kumpulkan semua nomor HP");
        cbPhones.setTextColor(colPrimary);
        cbPhones.setChecked(true);
        android.widget.LinearLayout.LayoutParams lpCb = new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        lpCb.topMargin = pad / 2;
        root.addView(cbPhones, lpCb);

        TextView hint = new TextView(this);
        hint.setText("Nomor HP pelanggan lain ditambahkan sebagai nomor tambahan pelanggan yang dipertahankan.");
        hint.setTextColor(colSecondary);
        hint.setTextSize(12f);
        root.addView(hint);

        TextView warn = new TextView(this);
        warn.setText("⚠ Tidak bisa dibatalkan. Transaksi & data semua pelanggan terpilih dipindah ke "
                + "pelanggan yang dipertahankan; sisanya terhapus di semua perangkat dan web.");
        warn.setTextColor(ContextCompat.getColor(this, R.color.red));
        warn.setTextSize(13f);
        warn.setPadding(0, pad / 2, 0, 0);
        root.addView(warn);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(root);

        new AlertDialog.Builder(this)
                .setTitle("Gabungkan " + picked.size() + " Pelanggan")
                .setView(scroll)
                .setPositiveButton("Lanjut", (d, w) -> {
                    android.view.View sel = group.findViewById(group.getCheckedRadioButtonId());
                    if (sel == null || !(sel.getTag() instanceof Integer)) return;
                    int idx = (Integer) sel.getTag();
                    confirmMergeFinal(picked.get(idx), uuids.get(idx), uuids, picked.size(),
                            cbPhones.isChecked());
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    /** Dialog 2/2 (destruktif): konfirmasi akhir sebelum dikirim ke server. */
    private void confirmMergeFinal(Customer survivor, String survivorUuid, List<String> uuids,
                                   int count, boolean collectPhones) {
        String name = survivor.getName() != null ? survivor.getName() : "";
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Yakin Gabungkan?")
                .setMessage(count + " pelanggan akan dilebur ke “" + name + "”.\n\n"
                        + "Semua transaksi & data dipindah ke pelanggan ini"
                        + (collectPhones ? ", nomor HP lainnya dikumpulkan" : "")
                        + ". Pelanggan lainnya TERHAPUS di semua perangkat dan web.\n\n"
                        + "Tindakan ini TIDAK BISA dibatalkan.")
                .setPositiveButton("Ya, Gabungkan", (d, w) -> runMerge(survivorUuid, uuids, collectPhones))
                .setNegativeButton("Batal", null)
                .show();
        android.widget.Button pos = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
        if (pos != null) pos.setTextColor(ContextCompat.getColor(this, R.color.red));
    }

    /** Kirim ke server di thread latar (+ indikator proses). Sukses → toast pesan server, keluar mode
     *  seleksi, sync sekarang; salinan yang dilebur hilang saat pull membawa tombstone-nya
     *  (syncedReceiver memuat ulang daftar). */
    private void runMerge(String survivorUuid, List<String> uuids, boolean collectPhones) {
        // Diresolusi ulang di sini (bukan dibawa dari awal): staf bisa berganti/logout di antara dialog.
        final String staffUuid = mergeStaffUuid();
        if (staffUuid == null) {
            showStaffNotSyncedDialog();
            return;
        }
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        box.setGravity(android.view.Gravity.CENTER_VERTICAL);
        box.setPadding(pad * 3 / 2, pad, pad * 3 / 2, pad);
        box.addView(new android.widget.ProgressBar(this));
        TextView msg = new TextView(this);
        msg.setText("Menggabungkan pelanggan…");
        msg.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        msg.setPadding(pad, 0, 0, 0);
        box.addView(msg);
        final AlertDialog progress = new AlertDialog.Builder(this)
                .setView(box)
                .setCancelable(false)
                .show();

        final android.content.Context app = getApplicationContext();
        final String actor = new SettingsDao(DatabaseHelper.getInstance(this)).getCurrentUserName();
        new Thread(() -> {
            String ok = null;
            String err = null;
            boolean maybeApplied = false;   // sukses, atau putus di tengah (server mungkin sudah melebur)
            try {
                com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(
                        new SettingsDao(DatabaseHelper.getInstance(app)));
                org.json.JSONObject r = new com.crowja.damiupos.sync.SyncApi(cfg)
                        .mergeCustomers(survivorUuid, uuids, collectPhones, staffUuid, actor);
                if (r.optBoolean("ok", true)) {
                    ok = r.optString("message", "");
                    if (ok.isEmpty()) ok = r.optInt("merged", uuids.size()) + " pelanggan digabung.";
                    maybeApplied = true;
                } else {
                    err = r.optString("message", "");
                    if (err.isEmpty()) err = "Server menolak penggabungan.";
                }
            } catch (com.crowja.damiupos.sync.SyncApi.SyncException se) {
                err = mergeErrorMessage(se);
            } catch (Exception e) {
                err = mergeErrorMessage(e);
                maybeApplied = true;
            }
            // Tarik hasil lebur (tombstone + transaksi yang dipindah) secepatnya.
            if (maybeApplied) com.crowja.damiupos.sync.SyncScheduler.syncNow(app);

            final String fOk = ok;
            final String fErr = err;
            runOnUiThread(() -> {
                try { if (progress.isShowing()) progress.dismiss(); } catch (Exception ignored) { }
                if (isFinishing() || isDestroyed()) return;
                if (fOk != null) {
                    Toast.makeText(this, fOk, Toast.LENGTH_LONG).show();
                    adapter.clearSelection();
                    loadCustomers(etSearch.getText().toString().trim());
                } else {
                    new AlertDialog.Builder(this)
                            .setTitle("Gagal Menggabungkan")
                            .setMessage(fErr)
                            .setPositiveButton("OK", null)
                            .show();
                }
            });
        }).start();
    }

    @Override
    public void onBackPressed() {
        // Back keluar selection mode dulu, baru tutup activity
        if (adapter != null && adapter.isSelectionMode()) {
            adapter.clearSelection();
            return;
        }
        super.onBackPressed();
    }
}
