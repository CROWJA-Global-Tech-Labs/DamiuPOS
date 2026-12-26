package com.crowja.damiupos;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.exifinterface.media.ExifInterface;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.ExpenseDao;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.model.Expense;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import com.crowja.damiupos.util.CameraIntents;
import com.crowja.damiupos.util.FuelRules;

/**
 * Form tambah/edit pengeluaran:
 * <ul>
 *     <li>Nama pengeluaran (wajib; boleh kosong untuk isi bensin)</li>
 *     <li>Nominal Rupiah (wajib, > 0)</li>
 *     <li>Foto struk via kamera atau galeri (opsional) — disimpan di
 *         {@code getExternalFilesDir(Pictures)/expense_*.jpg}</li>
 *     <li>Catatan multiline (opsional, max 500 char)</li>
 *     <li>Kendaraan: jenis biaya "Bensin" (liter &amp; odometer opsional) atau "Servis &amp; lain"</li>
 * </ul>
 *
 * <p>Re-pakai pola FileProvider + camera dari {@code CustomerFormActivity}.
 */
public class ExpenseFormActivity extends AppCompatActivity {

    public static final String EXTRA_EXPENSE_ID = "expense_id";
    /** true = form baru langsung di Kendaraan + Bensin ("⛽ Catat Bensin"). */
    public static final String EXTRA_FUEL = "fuel";

    private static final int REQUEST_CAMERA = 4201;
    private static final int REQUEST_PICK_IMAGE = 4202;
    private static final int REQUEST_PERMISSION_CAMERA = 4203;
    private static final String STATE_ARMADA_ID = "armada_id";

    private EditText etName, etAmount, etNote, etLiter, etPcs;
    private ImageView ivFoto;
    private com.google.android.material.button.MaterialButtonToggleGroup toggleKategori;
    private View tilName, tilLiter, tilPcs;
    /** 🚚 Armada untuk kategori Kendaraan (wajib). Daftar dari salinan /api/armadas, disegarkan saat online. */
    private com.google.android.material.textfield.TextInputLayout tilArmada;
    private com.google.android.material.textfield.MaterialAutoCompleteTextView actArmada;
    private final java.util.List<Long> armadaIds = new java.util.ArrayList<>();
    private final java.util.List<String> armadaNames = new java.util.ArrayList<>();
    private long selectedArmadaId = 0;
    private SyncSettings syncCfg;
    private ExpenseDao expenseDao;
    private String currentPhotoPath;
    private String originalPhotoPath;   // foto nota saat form dibuka (edit) — utk deteksi penggantian
    /** File tujuan kamera yang sedang terbuka — baru jadi currentPhotoPath bila benar-benar terisi. */
    private String pendingCameraPath;
    private long editingId = 0;
    private com.google.android.material.button.MaterialButtonToggleGroup toggleJenis;
    private com.google.android.material.textfield.TextInputLayout tilFuelLiter, tilOdometer;
    private EditText etFuelLiter, etOdometer;
    private View boxFuel;
    private android.widget.TextView tvPerLiter;
    /** Armada baris yang diedit (0 = baru) — supaya nama otomatis ikut berganti bila armadanya diubah. */
    private long originalArmadaId = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_expense_form);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        expenseDao = new ExpenseDao(DatabaseHelper.getInstance(this));

        etName = findViewById(R.id.etName);
        etAmount = findViewById(R.id.etAmount);
        etNote = findViewById(R.id.etNote);
        etLiter = findViewById(R.id.etLiter);
        etPcs = findViewById(R.id.etPcs);
        ivFoto = findViewById(R.id.ivFotoStruk);
        // Tint abu-abu HANYA untuk ikon placeholder kamera. Jangan taruh app:tint di XML —
        // tint ikut mewarnai setImageBitmap() sehingga foto struk tampil abu-abu solid.
        // showFotoPreview() meng-clear tint ini begitu foto asli dipasang.
        ivFoto.setImageTintList(android.content.res.ColorStateList.valueOf(
                getResources().getColor(R.color.grey_medium)));
        toggleKategori = findViewById(R.id.toggleKategori);
        tilName = findViewById(R.id.tilName);
        tilLiter = findViewById(R.id.tilLiter);
        tilPcs = findViewById(R.id.tilPcs);
        tilArmada = findViewById(R.id.tilArmada);
        actArmada = findViewById(R.id.actArmada);
        toggleJenis = findViewById(R.id.toggleJenis);
        boxFuel = findViewById(R.id.boxFuel);
        tilFuelLiter = findViewById(R.id.tilFuelLiter);
        tilOdometer = findViewById(R.id.tilOdometer);
        etFuelLiter = findViewById(R.id.etFuelLiter);
        etOdometer = findViewById(R.id.etOdometer);
        tvPerLiter = findViewById(R.id.tvPerLiter);
        syncCfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        selectedArmadaId = syncCfg.getArmadaId();   // bawaan: armada yang sedang dipakai HP ini
        actArmada.setOnItemClickListener((parent, view, pos, rowId) -> {
            if (pos >= 0 && pos < armadaIds.size()) selectedArmadaId = armadaIds.get(pos);
            tilArmada.setError(null);
            updateNameHelper();
        });
        toggleJenis.addOnButtonCheckedListener((g, id, checked) -> {
            if (checked) applyCategoryUi(toggleKategori.getCheckedButtonId());
        });
        android.text.TextWatcher preview = new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                tilFuelLiter.setError(null);
                updatePricePreview();
            }
        };
        etAmount.addTextChangedListener(preview);
        etFuelLiter.addTextChangedListener(preview);
        // Input yang relevan tergantung kategori: Air Baku→liter, Segel/Tutup→pcs,
        // Umum→nama. Nama disembunyikan untuk kategori non-Umum.
        toggleKategori.addOnButtonCheckedListener((g, id, checked) -> {
            if (checked) applyCategoryUi(id);
        });

        // Prefill kalau edit mode
        editingId = getIntent().getLongExtra(EXTRA_EXPENSE_ID, 0);
        if (editingId > 0) {
            toolbar.setTitle("Edit Pengeluaran");
            Expense e = expenseDao.getById(editingId);
            if (e != null) {
                etName.setText(e.getName());
                etAmount.setText(String.valueOf(Math.round(e.getAmount())));
                etNote.setText(e.getNote() != null ? e.getNote() : "");
                if (e.isAirBaku()) {
                    toggleKategori.check(R.id.btnKatAirBaku);
                    if (e.getLiters() > 0) etLiter.setText(trimLiters(e.getLiters()));
                } else if (e.isSegel()) {
                    toggleKategori.check(R.id.btnKatSegel);
                    if (e.getPcs() > 0) etPcs.setText(String.valueOf(e.getPcs()));
                } else if (e.isTutup()) {
                    toggleKategori.check(R.id.btnKatTutup);
                    if (e.getPcs() > 0) etPcs.setText(String.valueOf(e.getPcs()));
                } else if (e.isKendaraan()) {
                    toggleKategori.check(R.id.btnKatKendaraan);
                    selectedArmadaId = e.getArmadaId();
                    originalArmadaId = e.getArmadaId();
                    etFuelLiter.setText(FuelRules.editLiters(e.getFuelLiters()));
                    if (e.getOdometerKm() > 0) etOdometer.setText(String.valueOf(e.getOdometerKm()));
                } else {
                    toggleKategori.check(R.id.btnKatUmum);
                }
                // Juga untuk baris non-Kendaraan: "ganti ban" yang dipindah ke Kendaraan jangan jadi Bensin.
                toggleJenis.check(FuelRules.editDefaultsToFuel(e.getCategory(), e.getIsFuel(), e.getName())
                        ? R.id.btnJenisBensin : R.id.btnJenisServis);
                if (e.getPhotoPath() != null && !e.getPhotoPath().isEmpty()) {
                    currentPhotoPath = e.getPhotoPath();
                    originalPhotoPath = currentPhotoPath;   // deteksi ganti foto saat simpan
                    showFotoPreview(loadRotatedBitmap(currentPhotoPath));
                }
            }
        } else if (getIntent().getBooleanExtra(EXTRA_FUEL, false)) {
            toolbar.setTitle("Catat Bensin");
            toggleKategori.check(R.id.btnKatKendaraan);
            toggleJenis.check(R.id.btnJenisBensin);
        }
        // Pilihan armada tidak ikut tersimpan oleh view; tanpa ini rotasi mengembalikan armada awal.
        if (savedInstanceState != null) {
            selectedArmadaId = savedInstanceState.getLong(STATE_ARMADA_ID, selectedArmadaId);
        }
        bindArmadaList();
        refreshArmadaList();
        // Sinkronkan tampilan dengan kategori terpilih (default: Air Baku).
        applyCategoryUi(toggleKategori.getCheckedButtonId());

        findViewById(R.id.btnFoto).setOnClickListener(v -> takePhoto());
        findViewById(R.id.btnPickGallery).setOnClickListener(v -> pickFromGallery());
        findViewById(R.id.btnSimpan).setOnClickListener(v -> save());
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_ARMADA_ID, selectedArmadaId);
    }

    private void takePhoto() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA}, REQUEST_PERMISSION_CAMERA);
            return;
        }
        Intent intent = CameraIntents.preferBackCamera(new Intent(MediaStore.ACTION_IMAGE_CAPTURE));
        if (intent.resolveActivity(getPackageManager()) == null) {
            Toast.makeText(this, "Tidak ada app kamera", Toast.LENGTH_SHORT).show();
            return;
        }
        File photoFile;
        try {
            photoFile = createImageFile();
        } catch (IOException e) {
            Toast.makeText(this, "Gagal membuat file foto: " + e.getMessage(),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        pendingCameraPath = photoFile.getAbsolutePath();
        Uri photoURI = FileProvider.getUriForFile(this,
                getApplicationContext().getPackageName() + ".fileprovider",
                photoFile);
        intent.putExtra(MediaStore.EXTRA_OUTPUT, photoURI);
        startActivityForResult(intent, REQUEST_CAMERA);
    }

    private void pickFromGallery() {
        // ACTION_GET_CONTENT (document/photo picker) — andal di semua versi Android & tanpa izin
        // storage. (ACTION_PICK + setType sebelumnya saling meniadakan data/type → picker gagal.)
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(intent, "Pilih foto"), REQUEST_PICK_IMAGE);
        } catch (Exception ex) {
            Toast.makeText(this, "Tidak dapat membuka galeri", Toast.LENGTH_SHORT).show();
        }
    }

    private File createImageFile() throws IOException {
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String fileName = "EXPENSE_" + timeStamp;
        File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        return File.createTempFile(fileName, ".jpg", storageDir);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSION_CAMERA
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            takePhoto();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CAMERA) {
            String captured = pendingCameraPath;
            pendingCameraPath = null;
            if (captured == null) return;
            if (resultCode == RESULT_OK && new File(captured).length() > 0) {
                currentPhotoPath = captured;
                showFotoPreview(loadRotatedBitmap(currentPhotoPath));
            } else {
                // Batal memotret: buang file kosongnya saja. Foto nota yang sudah ada tetap dipakai —
                // dulu path-nya tertimpa file kosong ini dan foto lama terhapus saat Simpan.
                try { new File(captured).delete(); } catch (Exception ignored) {}
            }
            return;
        }
        if (resultCode != RESULT_OK) return;

        if (requestCode == REQUEST_PICK_IMAGE && data != null) {
            Uri uri = data.getData();
            if (uri == null) return;
            File dest = null;
            try {
                dest = createImageFile();
                copyUriToFile(uri, dest);
                showFotoPreview(loadRotatedBitmap(dest.getAbsolutePath()));
                currentPhotoPath = dest.getAbsolutePath();
            } catch (Exception ex) {
                Toast.makeText(this, "Gagal salin foto: " + ex.getMessage(),
                        Toast.LENGTH_SHORT).show();
                // Foto sebelumnya (bila ada) tetap dipakai; buang salinan yang gagal.
                if (dest != null) dest.delete();
            }
        }
    }

    /**
     * Tampilkan foto struk di preview. Tint placeholder WAJIB di-clear dulu — kalau tidak,
     * bitmap ikut diwarnai tint (SRC_IN) dan tampil sebagai kotak abu-abu solid (bug
     * "foto struk abu-abu"). Bitmap null (decode gagal) → kembali ke ikon placeholder ber-tint.
     */
    private void showFotoPreview(Bitmap photo) {
        if (photo != null) {
            ivFoto.setImageTintList(null);
            ivFoto.setImageBitmap(photo);
        } else {
            ivFoto.setImageTintList(android.content.res.ColorStateList.valueOf(
                    getResources().getColor(R.color.grey_medium)));
            ivFoto.setImageResource(android.R.drawable.ic_menu_camera);
        }
    }

    private void copyUriToFile(Uri src, File dst) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(src);
             OutputStream out = new FileOutputStream(dst)) {
            if (in == null) throw new IOException("Tidak dapat baca foto");
            byte[] buf = new byte[8192];
            int read;
            while ((read = in.read(buf)) > 0) out.write(buf, 0, read);
        }
    }

    /** Atur visibilitas input nama/liter/pcs sesuai kategori terpilih. */
    private void applyCategoryUi(int checkedId) {
        boolean airBaku = checkedId == R.id.btnKatAirBaku;
        boolean pcsCat = checkedId == R.id.btnKatSegel || checkedId == R.id.btnKatTutup;
        boolean needsName = checkedId == R.id.btnKatUmum || checkedId == R.id.btnKatKendaraan;
        boolean kendaraan = checkedId == R.id.btnKatKendaraan;
        boolean fuel = kendaraan && toggleJenis.getCheckedButtonId() == R.id.btnJenisBensin;
        toggleJenis.setVisibility(kendaraan ? View.VISIBLE : View.GONE);
        boxFuel.setVisibility(fuel ? View.VISIBLE : View.GONE);
        tilName.setVisibility(needsName ? View.VISIBLE : View.GONE);
        tilLiter.setVisibility(airBaku ? View.VISIBLE : View.GONE);
        tilPcs.setVisibility(pcsCat ? View.VISIBLE : View.GONE);
        tilArmada.setVisibility(kendaraan ? View.VISIBLE : View.GONE);
        updateNameHelper();
        updatePricePreview();
    }

    private boolean isFuelSelected() {
        return toggleKategori.getCheckedButtonId() == R.id.btnKatKendaraan
                && toggleJenis.getCheckedButtonId() == R.id.btnJenisBensin;
    }

    /** Untuk bensin nama boleh kosong; tampilkan nama otomatis yang akan dipakai. */
    private void updateNameHelper() {
        com.google.android.material.textfield.TextInputLayout til =
                (com.google.android.material.textfield.TextInputLayout) tilName;
        boolean fuel = isFuelSelected();
        til.setHint(fuel ? "Nama (opsional)" : "Nama pengeluaran *");
        til.setHelperText(fuel
                ? "Kosong = " + FuelRules.autoName(syncCfg.armadaNameFor(selectedArmadaId)) : null);
    }

    private void updatePricePreview() {
        String s = FuelRules.pricePreview(etAmount.getText().toString(), etFuelLiter.getText().toString());
        tvPerLiter.setText(s);
        tvPerLiter.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** Isi pilihan armada dari salinan daftar; armada terpasang yang sudah nonaktif tetap bisa dipilih. */
    private void bindArmadaList() {
        armadaIds.clear();
        armadaNames.clear();
        try {
            org.json.JSONArray a = new org.json.JSONArray(syncCfg.getArmadaListJson());
            for (int i = 0; i < a.length(); i++) {
                org.json.JSONObject o = a.optJSONObject(i);
                if (o == null || o.optLong("id") <= 0) continue;
                armadaIds.add(o.optLong("id"));
                armadaNames.add(o.optString("name"));
            }
        } catch (Exception ignored) {
        }
        if (selectedArmadaId > 0 && !armadaIds.contains(selectedArmadaId)) {
            armadaIds.add(selectedArmadaId);
            armadaNames.add(syncCfg.armadaNameFor(selectedArmadaId) + " (nonaktif)");
        }
        actArmada.setSimpleItems(armadaNames.toArray(new String[0]));
        int idx = armadaIds.indexOf(selectedArmadaId);
        actArmada.setText(idx >= 0 ? armadaNames.get(idx) : "", false);
        if (idx < 0) selectedArmadaId = 0;
        updateNameHelper();
    }

    /** Segarkan daftar armada dari server (diam-diam bila offline — salinan lama tetap dipakai). */
    private void refreshArmadaList() {
        new Thread(() -> {
            try {
                org.json.JSONObject r = new SyncApi(syncCfg).armadas();
                org.json.JSONArray list = r != null ? r.optJSONArray("armadas") : null;
                if (list == null) return;
                syncCfg.setArmadaListJson(list.toString());
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (selectedArmadaId <= 0 && editingId <= 0) selectedArmadaId = r.optLong("current_id", 0L);
                    bindArmadaList();
                });
            } catch (Exception ignored) {
            }
        }).start();
    }

    private String categoryFromToggle() {
        int id = toggleKategori.getCheckedButtonId();
        if (id == R.id.btnKatAirBaku) return Expense.CAT_AIR_BAKU;
        if (id == R.id.btnKatSegel) return Expense.CAT_SEGEL;
        if (id == R.id.btnKatTutup) return Expense.CAT_TUTUP;
        if (id == R.id.btnKatKendaraan) return Expense.CAT_KENDARAAN;
        return Expense.CAT_UMUM;
    }

    /** Nama otomatis untuk kategori non-Umum (pakai label kategori). */
    private static String autoName(String category) {
        Expense tmp = new Expense();
        tmp.setCategory(category);
        return tmp.getCategoryLabel();
    }

    private void save() {
        String category = categoryFromToggle();
        boolean isUmum = Expense.CAT_UMUM.equals(category);
        boolean isKendaraan = Expense.CAT_KENDARAAN.equals(category);
        boolean isAirBaku = Expense.CAT_AIR_BAKU.equals(category);
        boolean isPcsCat = Expense.CAT_SEGEL.equals(category) || Expense.CAT_TUTUP.equals(category);

        boolean isFuel = isKendaraan && isFuelSelected();

        // Nama: manual untuk Umum & Kendaraan (service/oli beda-beda); bensin boleh kosong (diisi otomatis
        // sesudah armada dipastikan); kategori lain pakai label kategori.
        String name;
        if (isFuel) {
            name = etName.getText().toString().trim();
        } else if (isUmum || isKendaraan) {
            name = etName.getText().toString().trim();
            if (TextUtils.isEmpty(name)) {
                Toast.makeText(this, "Nama pengeluaran wajib diisi", Toast.LENGTH_SHORT).show();
                etName.requestFocus();
                return;
            }
        } else {
            name = autoName(category);
        }

        String amountStr = etAmount.getText().toString().trim();
        double amount;
        try {
            amount = amountStr.isEmpty() ? 0 : Double.parseDouble(amountStr);
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Nominal tidak valid", Toast.LENGTH_SHORT).show();
            return;
        }
        if (amount <= 0) {
            Toast.makeText(this, "Nominal harus lebih dari 0", Toast.LENGTH_SHORT).show();
            etAmount.requestFocus();
            return;
        }

        double liters = 0;
        int pcs = 0;
        if (isAirBaku) {
            liters = parseAirBakuLiters(etLiter.getText() != null ? etLiter.getText().toString() : "");
            if (liters <= 0) {
                etLiter.setError("Isi jumlah liter air baku");
                etLiter.requestFocus();
                return;
            }
        } else if (isPcsCat) {
            String ps = etPcs.getText() != null ? etPcs.getText().toString().trim() : "";
            try {
                pcs = ps.isEmpty() ? 0 : Integer.parseInt(ps);
            } catch (NumberFormatException ex) {
                pcs = 0;
            }
            if (pcs <= 0) {
                etPcs.setError("Isi jumlah pcs");
                etPcs.requestFocus();
                return;
            }
        }

        // 🚚 Kendaraan wajib menyebut armadanya (bensin/servis kendaraan yang mana).
        if (isKendaraan && selectedArmadaId <= 0) {
            tilArmada.setError(armadaIds.isEmpty()
                    ? "Daftar armada belum termuat. Sambungkan internet lalu buka form ini lagi."
                    : "Pilih armada kendaraan");
            Toast.makeText(this, "Armada wajib dipilih untuk pengeluaran Kendaraan", Toast.LENGTH_SHORT).show();
            return;
        }

        double fuelLiters = 0;
        long odometer = 0;
        if (isFuel) {
            Double l = FuelRules.parseLiters(etFuelLiter.getText().toString());
            if (l == null) {
                tilFuelLiter.setError("Liter harus 0,01 sampai 1000, atau kosongkan");
                etFuelLiter.requestFocus();
                return;
            }
            Long km = FuelRules.parseOdometer(etOdometer.getText().toString());
            if (km == null) {
                tilOdometer.setError("Odometer harus 1 sampai 9999999, atau kosongkan");
                etOdometer.requestFocus();
                return;
            }
            tilOdometer.setError(null);
            fuelLiters = l;
            odometer = km;
            name = FuelRules.resolveName(name, syncCfg.armadaNameFor(selectedArmadaId),
                    originalArmadaId > 0 ? syncCfg.armadaNameFor(originalArmadaId) : null);
        }

        Expense e = editingId > 0 ? expenseDao.getById(editingId) : new Expense();
        if (e == null) e = new Expense();
        // Baris yang baru dipindah ke Kendaraan: liter/odometer kosong berarti memang kosong.
        boolean movedToVehicle = editingId > 0 && !e.isKendaraan();
        e.setName(name);
        e.setAmount(amount);
        e.setPhotoPath(currentPhotoPath);
        e.setNote(etNote.getText().toString().trim());
        e.setCategory(category);
        e.setLiters(liters);
        e.setPcs(pcs);
        e.setArmadaId(isKendaraan ? selectedArmadaId : 0);
        e.setIsFuel(isKendaraan ? Integer.valueOf(isFuel ? 1 : 0) : null);
        e.setFuelLiters(FuelRules.litersToStore(fuelLiters,
                movedToVehicle ? Double.valueOf(0) : e.getStoredFuelLiters()));
        e.setOdometerKm(FuelRules.odometerToStore(odometer,
                movedToVehicle ? Long.valueOf(0) : e.getStoredOdometerKm()));

        if (editingId > 0) {
            if (expenseDao.update(e) <= 0) {
                // Barisnya terhapus lewat sinkron selama form terbuka → tak ada yang tersimpan.
                // Form dibiarkan terbuka supaya isiannya masih bisa disalin.
                Toast.makeText(this, "Pengeluaran ini sudah dihapus. Perubahan TIDAK tersimpan, "
                        + "catat sebagai pengeluaran baru bila masih perlu.", Toast.LENGTH_LONG).show();
                return;
            }
            // Foto nota diganti → kosongkan URL server yang basi supaya file baru di-upload ulang
            // (MediaUploader jalan sebelum push, jadi nota di dashboard tetap mutakhir).
            if (currentPhotoPath != null && !currentPhotoPath.equals(originalPhotoPath)) {
                expenseDao.clearPhotoUrl(editingId);
                // Foto lama tak lagi direferensikan — hapus supaya storage HP tidak membengkak.
                if (originalPhotoPath != null) {
                    try { new File(originalPhotoPath).delete(); } catch (Exception ignored) {}
                }
            }
            Toast.makeText(this, "Pengeluaran diupdate", Toast.LENGTH_SHORT).show();
        } else {
            long id = expenseDao.insert(e);
            if (id > 0) {
                Toast.makeText(this, "Pengeluaran tersimpan", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Gagal menyimpan", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        // Kirim segera ke web (unggah foto nota + push baris) tanpa menunggu worker 15-menit —
        // struk pengeluaran langsung persistent di storage web begitu dibuat dari HP.
        com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
        finish();
    }

    /**
     * Liter air baku dari form; 0 = kosong / tak valid. Pola ribuan ("5.000", "15,000") dibaca sebagai
     * ribuan: liter hanya disimpan 2 desimal, jadi 3 angka di belakang pemisah bukan desimal, dan tanpa
     * ini 5.000 liter tercatat 5 liter. Selain itu pemisah = desimal ("3.5", "3,5", "0.500").
     */
    static double parseAirBakuLiters(String raw) {
        String s = raw != null ? raw.trim() : "";
        if (s.isEmpty()) return 0;
        s = s.matches("[1-9]\\d{0,2}([.,]\\d{3})+") ? s.replaceAll("[.,]", "") : s.replace(',', '.');
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Tampilkan liter tanpa ".0" kalau bulat. */
    private static String trimLiters(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    /** Preview foto hemat memori (downsample + RGB_565 + EXIF). */
    private Bitmap loadRotatedBitmap(String photoPath) {
        return com.crowja.damiupos.util.BitmapUtils.decodeSampled(photoPath, 1024, 1024);
    }
}
