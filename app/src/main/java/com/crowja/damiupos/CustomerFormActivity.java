package com.crowja.damiupos;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.exifinterface.media.ExifInterface;

import com.crowja.damiupos.db.CustomerDao;
import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.model.Customer;
import com.google.android.material.textfield.TextInputEditText;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class CustomerFormActivity extends AppCompatActivity {

    /** Caller bisa baca id pelanggan baru lewat data.getLongExtra(EXTRA_NEW_CUSTOMER_ID, -1) */
    public static final String EXTRA_NEW_CUSTOMER_ID = "new_customer_id";

    /** Dibuka dari "Input Promosi Galon": setelah simpan pelanggan BARU, lanjut ke Transaksi
     *  Baru mode Promosi (toggle Gratis/Berbayar) untuk pelanggan tsb. */
    public static final String EXTRA_PROMOSI_FLOW = "promosi_flow";

    private static final int REQUEST_CAMERA = 100;
    /** Workflow gabungan "Ambil Foto & Koordinat" (kamera live + GPS gate). */
    private static final int REQUEST_PHOTO_COORD = 106;
    private static final int REQUEST_PERMISSION_CAMERA = 101;
    private static final int REQUEST_PERMISSION_LOCATION = 102;
    private static final int REQUEST_PICK_MAP = 103;
    private static final int REQUEST_PERMISSION_CONTACTS = 104;
    private static final int REQUEST_PICK_GALLERY = 105;
    /** Kamera untuk foto KOLEKSI per-lokasi (beda dari REQUEST_CAMERA = foto rumah tunggal). */
    private static final int REQUEST_CAMERA_LOCATION = 107;
    /** Galeri untuk foto KOLEKSI per-lokasi (pelanggan tersimpan) — hasilnya diunggah seperti foto kamera. */
    private static final int REQUEST_PICK_GALLERY_LOCATION = 118;
    private static final int REQUEST_PERMISSION_CAMERA_LOCATION = 108;

    /** Prefill mode buat-baru (caller: bubble "+ Trx" saat pelanggan chat WA belum terdaftar). */
    public static final String EXTRA_PREFILL_NAME = "prefill_name";
    /** Pelanggan baru dari Detail Reseller: langsung tertaut ke reseller ini (sync uuid). */
    public static final String EXTRA_PREFILL_LINKED_RESELLER = "prefill_linked_reseller";
    /** Dibuka dari gerbang "Wajib Lengkapi Data" saat Selesai di Antrian Delivery: langsung jalankan
     *  {@link #QUICK_PHOTO_COORD} (kamera foto rumah + koordinat) atau {@link #QUICK_LOCATION} (GPS lokasi utama). */
    public static final String EXTRA_QUICK_CAPTURE = "quick_capture";
    public static final String QUICK_PHOTO_COORD = "photo_coord";
    public static final String QUICK_LOCATION = "location";
    public static final String QUICK_PHOTO = "photo";
    /** Lokasi tujuan order (nama + koordinat) — quick capture menulis ke lokasi ITU, bukan selalu lokasi
     *  utama. Tanpa ini, update foto/lokasi saat mengantar ke lokasi kedua menimpa lokasi pertama. */
    public static final String EXTRA_QUICK_DEST_NAME = "quick_dest_name";
    public static final String EXTRA_QUICK_DEST_LAT = "quick_dest_lat";
    public static final String EXTRA_QUICK_DEST_LNG = "quick_dest_lng";

    /** Pasang lokasi tujuan order ke intent quick capture. */
    public static Intent withQuickDest(Intent i, com.crowja.damiupos.model.Transaction t) {
        if (t == null) return i;
        return i.putExtra(EXTRA_QUICK_DEST_NAME, t.getDeliveryDestName())
                .putExtra(EXTRA_QUICK_DEST_LAT, t.getDeliveryDestLat())
                .putExtra(EXTRA_QUICK_DEST_LNG, t.getDeliveryDestLng());
    }

    /** Pilihan Update: foto saja, lokasi saja, atau keduanya; onPick menerima salah satu QUICK_*. */
    static void askQuickCapture(android.app.Activity act, java.util.function.Consumer<String> onPick) {
        String[] modes = {QUICK_PHOTO, QUICK_LOCATION, QUICK_PHOTO_COORD};
        new androidx.appcompat.app.AlertDialog.Builder(act).setTitle("Update Foto & Lokasi")
                .setItems(new String[]{"📷 Update foto saja", "📍 Update lokasi saja", "📷📍 Update foto & lokasi"},
                        (d, which) -> onPick.accept(modes[which]))
                .setNegativeButton("Batal", null).show();
    }

    private boolean quickPhotoOnly;
    /** Baris lokasi sasaran quick capture (lokasi tujuan order); null = lokasi utama. */
    private LocationRow quickTargetRow;
    public static final String EXTRA_PREFILL_PHONE = "prefill_phone";
    public static final String EXTRA_PREFILL_ADDRESS = "prefill_address";
    public static final String EXTRA_PREFILL_LAT = "prefill_lat";
    public static final String EXTRA_PREFILL_LNG = "prefill_lng";
    /** Dibuka dari wizard Bereskan Masalah: staf tidak di rumah pelanggan, jadi foto & koordinat menyusul saat diantar,
     *  dan pelanggan yang sudah ada dikembalikan ke pemanggil. */
    public static final String EXTRA_DATA_LATER = "customer_data_later";

    /** Id pelanggan yang baru di-insert, dipakai untuk setResult */
    private long lastInsertedId = -1;

    private String pendingContactName;
    private String pendingContactPhone;
    /** Nomol WA yang di-prefill bubble "+ Trx" apa adanya (bisa non-08). Bila field telp masih
     *  persis nilai ini saat simpan, guard format 08 dikecualikan (nomor WA asli tak boleh hilang). */
    private String waPrefillPhone;

    private TextInputEditText etNama, etTelepon, etAlamat, etCatatanOrder;
    /** Nomor HP TAMBAHAN (opsional) — satu orang bisa punya beberapa nomor. etTelepon = nomor utama. */
    private android.widget.LinearLayout llPhonesExtra;
    private final java.util.List<android.widget.EditText> extraPhoneRows = new java.util.ArrayList<>();
    private android.widget.LinearLayout llHargaProduk;
    private final java.util.List<PriceRow> priceRows = new ArrayList<>();
    /** Baris harga yang DIKETIK pengguna sendiri — tak ditimpa harga dasar reseller. */
    private final java.util.Set<TextInputEditText> userEditedPrices = new java.util.HashSet<>();
    private boolean applyingResellerPrices = false;
    private ImageView ivFotoRumah;

    /** Satu baris harga per produk pada form (kunci = product uuid). */
    private static final class PriceRow {
        final String uuid;
        final TextInputEditText et;
        final double def;   // harga standar produk — pembanding "override vs ikut standar" saat simpan
        PriceRow(String uuid, TextInputEditText et, double def) { this.uuid = uuid; this.et = et; this.def = def; }
    }
    private CustomerDao customerDao;
    private long editId = -1;
    /** Marketing & operator (staf/SPV) → wajib foto + koordinat saat input pelanggan baru. */
    private boolean requirePhotoCoord = false;

    private String currentPhotoPath;
    /** Photo path loaded when editing — used to detect a photo change (→ re-upload). */
    private String originalPhotoPath;
    /** Path foto VALID terakhir — restore saat kamera dibatalkan / galeri gagal, supaya
     *  currentPhotoPath tidak menggantung di file temp 0-byte (yang bisa menghapus foto lama). */
    private String lastGoodPhotoPath;

    /** Satu baris lokasi pada form (multi-lokasi; baris PERTAMA = lokasi utama). */
    private final class LocationRow {
        final View view;
        final TextInputEditText etName;
        final com.google.android.material.textfield.TextInputLayout tilName;
        final TextView tvCoord;
        final com.google.android.material.button.MaterialButton btnGps, btnPeta, btnMaps, btnGmapsLink, btnHitungOngkir;
        final com.google.android.material.checkbox.MaterialCheckBox cbWajib;
        final TextView tvHitungOngkir;
        final TextInputEditText etOngkir;
        final TextInputEditText etNote;
        /** Catatan penyelesaian saat form dibuka (null = belum pernah ada). */
        String note;
        final com.google.android.material.button.MaterialButton btnOngkirDefault;
        final android.widget.ProgressBar pb;
        final android.widget.LinearLayout llFoto;
        double lat, lng;
        /** Id stabil lokasi — kunci nama berkas koleksi foto (lihat Customer.Location#id). */
        String id;
        /** Koleksi foto lokasi (URL server, maks 5) — bisa diedit langsung di form ini. */
        final java.util.List<String> photos = new java.util.ArrayList<>();
        /** Tarif ongkir lokasi saat form dibuka (null = belum diatur) — nilai akhirnya dibaca dari
         *  etOngkir saat simpan (lihat {@link #rowOngkir}). */
        Double ongkir;
        /** Seksi lipat "Harga khusus lokasi ini": header (jumlah harga diatur) + satu kolom per produk. */
        final TextView tvHargaHeader;
        final android.widget.LinearLayout llHarga, llHargaRows;
        final java.util.List<LocPriceField> priceFields = new java.util.ArrayList<>();
        /** Harga lokasi untuk produk yang TAK punya kolom di HP ini (produk belum tersinkron / tanpa
         *  uuid lokal) — dibawa apa adanya saat simpan supaya tak terhapus diam-diam. */
        final java.util.Map<String, Double> hiddenPrices = new java.util.LinkedHashMap<>();
        boolean hargaExpanded;

        LocationRow(View v) {
            view = v;
            etName = v.findViewById(R.id.etLokasiNama);
            tilName = v.findViewById(R.id.tilLokasiNama);
            etNote = v.findViewById(R.id.etCatatanSelesaiRow);
            tvCoord = v.findViewById(R.id.tvLokasiKoordinat);
            btnGps = v.findViewById(R.id.btnLokasiSaatIni);
            btnPeta = v.findViewById(R.id.btnPilihPetaRow);
            btnMaps = v.findViewById(R.id.btnBukaMapsRow);
            btnGmapsLink = v.findViewById(R.id.btnPakaiGmapsRow);
            cbWajib = v.findViewById(R.id.cbWajibOngkirRow);
            btnHitungOngkir = v.findViewById(R.id.btnHitungOngkirRow);
            tvHitungOngkir = v.findViewById(R.id.tvHitungOngkirRow);
            etOngkir = v.findViewById(R.id.etOngkirRow);
            btnOngkirDefault = v.findViewById(R.id.btnOngkirDefaultRow);
            pb = v.findViewById(R.id.pbLokasiAkurasiRow);
            llFoto = v.findViewById(R.id.llLokasiFoto);
            tvHargaHeader = v.findViewById(R.id.tvLokasiHargaHeader);
            llHarga = v.findViewById(R.id.llLokasiHarga);
            llHargaRows = v.findViewById(R.id.llLokasiHargaRows);
        }
    }

    /** Satu kolom harga khusus LOKASI untuk satu produk (kunci = product uuid). Kosong = tak ada
     *  harga lokasi → ikut harga pelanggan, lalu harga standar. */
    private static final class LocPriceField {
        final String uuid;
        final TextInputEditText et;
        final TextView tvSumber;
        final double std;   // harga standar produk — fallback terakhir untuk petunjuk kolom
        LocPriceField(String uuid, TextInputEditText et, TextView tvSumber, double std) {
            this.uuid = uuid; this.et = et; this.tvSumber = tvSumber; this.std = std;
        }
    }

    private android.widget.LinearLayout llLokasi;
    private final java.util.List<LocationRow> locationRows = new ArrayList<>();
    /** true = error "nama lokasi sudah dipakai" sedang tampil → ketikan/hapus baris/koordinat
     *  memvalidasi ulang langsung supaya error hilang begitu namanya dibereskan. */
    private boolean locationNameErrorsShown;
    /** Baris yang meluncurkan picker peta — hasil onActivityResult diarahkan ke sini. */
    private LocationRow pendingMapRow;
    /** Baris yang meluncurkan pencarian GPS "Lokasi Saat Ini" (juga baris tertunda
     *  saat menunggu izin lokasi) — update pencarian & commit diarahkan ke sini. */
    private LocationRow searchRow;
    /** Baris yang meluncurkan kamera foto koleksi lokasi (juga baris tertunda saat menunggu
     *  izin kamera) — hasil onActivityResult diunggah ke baris ini. */
    private LocationRow pendingPhotoRow;
    /** Path file sementara foto koleksi lokasi yang sedang diambil (beda dari currentPhotoPath
     *  = foto rumah tunggal). */
    private String pendingLocationPhotoPath;

    // --- Pencarian koordinat GPS akurat (Lokasi Saat Ini) ---
    /** Akurasi maksimal (meter) yang diterima sebelum koordinat dianggap valid. */
    private static final float REQUIRED_ACCURACY_M = 5f;
    /** Batas tunggu sebelum menawarkan opsi pakai-koordinat-terbaik / coba lagi / batal. */
    private static final long LOCATION_TIMEOUT_MS = 60_000L;
    private LocationManager locationManager;
    private LocationListener activeLocationListener;
    private android.os.Handler locationTimeoutHandler;
    private Runnable locationTimeoutRunnable;
    private boolean searchingLocation = false;
    /** Fix terbaik sejauh ini SELAMA pencarian — belum di-commit ke baris lokasi
     *  supaya "Batal" tidak menimpa koordinat pelanggan yang sudah tersimpan (edit). */
    private double searchLat, searchLng;
    private float searchAccuracy = Float.MAX_VALUE;

    private com.google.android.material.checkbox.MaterialCheckBox cbReseller;
    private com.google.android.material.checkbox.MaterialCheckBox cbKomisiAddToPrice;
    /** resellerSince existing dari DB (kalau edit) — dipertahankan kalau tetap reseller. */
    private String existingResellerSince;
    /** Tautan reseller: sync_uuid reseller rujukan (Transaksi Baru auto-pilih afiliasi). Null = tak ditautkan. */
    private com.google.android.material.button.MaterialButton btnLinkedReseller;
    private String linkedResellerUuid;
    /** "Ditangani Reseller" (customers.delivered_by_agent) — hanya tampil bila tautan reseller terisi. */
    private com.google.android.material.checkbox.MaterialCheckBox cbDeliveredByAgent;
    /** Muncul saat pelanggan dijadikan/ditautkan reseller — checked (default) melewati kewajiban
     *  foto+koordinat pelanggan baru (requirePhotoCoord) untuk pelanggan reseller/terafiliasi. */
    private com.google.android.material.checkbox.MaterialCheckBox cbSkipPhotoCoordReseller;

    private String selectedCreatedAt; // tanggal daftar terpilih (yyyy-MM-dd HH:mm:ss)
    private final SimpleDateFormat dbDateFmt =
            new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
    private final SimpleDateFormat displayDateFmt =
            new SimpleDateFormat("d MMM yyyy", new Locale("id", "ID"));
    private com.google.android.material.button.MaterialButton btnTanggalDaftar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customer_form);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        customerDao = new CustomerDao(DatabaseHelper.getInstance(this));

        // Marketing & operator (staf/SPV) wajib melengkapi foto rumah + koordinat saat input
        // pelanggan BARU. Admin & mode single-user (owner) dikecualikan.
        com.crowja.damiupos.db.SettingsDao sess = new com.crowja.damiupos.db.SettingsDao(DatabaseHelper.getInstance(this));
        long uid = sess.getCurrentUserId();
        com.crowja.damiupos.model.User cur = uid > 0
                ? new com.crowja.damiupos.db.UserDao(DatabaseHelper.getInstance(this)).getById(uid) : null;
        requirePhotoCoord = cur != null && (cur.isMarketing() || cur.isStaf() || cur.isSpv())
                && !getIntent().getBooleanExtra(EXTRA_DATA_LATER, false);

        etNama = findViewById(R.id.etNama);
        etTelepon = findViewById(R.id.etTelepon);
        etAlamat = findViewById(R.id.etAlamat);
        etCatatanOrder = findViewById(R.id.etCatatanOrder);
        llHargaProduk = findViewById(R.id.llHargaProduk);
        ivFotoRumah = findViewById(R.id.ivFotoRumah);
        llLokasi = findViewById(R.id.llLokasi);
        findViewById(R.id.btnTambahLokasi).setOnClickListener(v -> addLocationRowWithDefaultName());
        llPhonesExtra = findViewById(R.id.llPhonesExtra);
        findViewById(R.id.btnAddPhone).setOnClickListener(v -> addPhoneRow(""));

        // Reseller + sub-opsi "Tambahkan Komisi ke Harga Air Minum"
        // (hanya tampil saat "Jadikan Reseller" dicentang).
        cbReseller = findViewById(R.id.cbReseller);
        cbKomisiAddToPrice = findViewById(R.id.cbKomisiAddToPrice);
        cbKomisiAddToPrice.setVisibility(cbReseller.isChecked() ? View.VISIBLE : View.GONE);
        cbReseller.setOnCheckedChangeListener((b, checked) -> {
            cbKomisiAddToPrice.setVisibility(checked ? View.VISIBLE : View.GONE);
            // Default ON: saat pelanggan dijadikan reseller, komisi-ke-harga ikut aktif.
            cbKomisiAddToPrice.setChecked(checked);
            updateSkipPhotoCoordVisibility();
        });

        // Tautan Reseller: reseller rujukan pelanggan → Transaksi Baru auto-pilih afiliasi ke reseller ini.
        btnLinkedReseller = findViewById(R.id.btnLinkedReseller);
        btnLinkedReseller.setOnClickListener(v -> showLinkedResellerPicker());
        cbDeliveredByAgent = findViewById(R.id.cbDeliveredByAgent);
        cbSkipPhotoCoordReseller = findViewById(R.id.cbSkipPhotoCoordReseller);

        // Check if editing existing customer
        editId = getIntent().getLongExtra("customer_id", -1);
        // Pelanggan BARU: batasi input telp ke angka saja, maks 13 digit (tuntunan format 08…, 9–13).
        // Mode edit dilewati — setText nomor lama berformat lain (mis. "+62…") jangan sampai terpotong.
        if (editId == -1) {
            // Prefill dari bubble "+ Trx": pelanggan chat WA belum terdaftar → nomor/nama terisi.
            String preName = getIntent().getStringExtra(EXTRA_PREFILL_NAME);
            String prePhone = getIntent().getStringExtra(EXTRA_PREFILL_PHONE);
            prePhone = prePhone != null ? prePhone.trim() : null;
            // Nomor WA bisa non-08 (landline / luar negeri, mis. "02150938888" / "6591234567").
            // Untuk prefill non-08 JANGAN pasang filter angka/13-digit — kalau tidak, nomornya
            // terpotong/terblokir; simpan apa adanya seperti mode edit (guard save juga dikecualikan).
            boolean prefillNon08 = prePhone != null && !prePhone.isEmpty()
                    && !(prePhone.matches("\\d{9,13}") && prePhone.startsWith("08"));
            if (!prefillNon08) {
                etTelepon.setKeyListener(
                        android.text.method.DigitsKeyListener.getInstance("0123456789"));
                etTelepon.setFilters(new android.text.InputFilter[]{
                        new android.text.InputFilter.LengthFilter(13)});
            }
            if (preName != null && !preName.trim().isEmpty()) etNama.setText(preName.trim());
            if (prePhone != null && !prePhone.isEmpty()) {
                etTelepon.setText(prePhone);
                waPrefillPhone = prePhone;
            }
        }
        if (editId != -1) {
            toolbar.setTitle(R.string.edit_pelanggan);
            Customer customer = customerDao.getById(editId);
            if (customer != null) {
                etNama.setText(customer.getName());
                // Nomor utama = phones[0]; nomor tambahan → baris repeater.
                java.util.List<String> ph = customer.getPhonesOrDefault();
                etTelepon.setText(ph.isEmpty() ? "" : ph.get(0));
                for (int i = 1; i < ph.size(); i++) addPhoneRow(ph.get(i));
                etAlamat.setText(customer.getAddress());
                etCatatanOrder.setText(customer.getOrderNote());
                if (customer.getCreatedAt() != null && !customer.getCreatedAt().isEmpty()) {
                    selectedCreatedAt = customer.getCreatedAt();
                }
                // Reseller state existing
                cbReseller.setChecked(customer.isReseller());
                cbKomisiAddToPrice.setChecked(customer.isKomisiAddToPrice());
                existingResellerSince = customer.getResellerSince();
                linkedResellerUuid = customer.getLinkedResellerUuid();
                cbDeliveredByAgent.setChecked(Boolean.TRUE.equals(customer.getDeliveredByAgent()));
                updateLinkedResellerLabel();
                // Harga khusus per produk (override tersimpan; produk tanpa override → kosong = standar).
                buildProductPriceRows(customer);

                // Tampilkan foto rumah: utamakan FILE LOKAL; bila tak ada (pelanggan tersinkron dari
                // perangkat lain — foto hanya ada sebagai photo_url di server), UNDUH & tampilkan dari
                // URL supaya kotak foto tidak blank saat mengedit pelanggan lintas-perangkat. Ini murni
                // untuk TAMPILAN — currentPhotoPath TIDAK diubah, jadi save() tak menganggapnya foto
                // baru (tak meng-clear photo_url / tak re-upload).
                boolean shownLocal = false;
                if (customer.getPhotoPath() != null && !customer.getPhotoPath().isEmpty()) {
                    currentPhotoPath = customer.getPhotoPath();
                    originalPhotoPath = currentPhotoPath;
                    lastGoodPhotoPath = currentPhotoPath;
                    File photoFile = new File(currentPhotoPath);
                    if (photoFile.exists()) {
                        ivFotoRumah.setImageBitmap(loadRotatedBitmap(currentPhotoPath));
                        shownLocal = true;
                    }
                }
                if (!shownLocal && customer.getPhotoUrl() != null && !customer.getPhotoUrl().isEmpty()) {
                    loadFotoRumahFromUrl(customer.getPhotoUrl());
                }

                // Multi-lokasi: DAO sudah lazy-synthesize "Kediaman" dari koordinat legacy.
                buildLocationRows(customer);
            }
        } else {
            // Pelanggan baru → satu baris harga per produk, prefill harga standar (bisa diedit).
            buildProductPriceRows(null);
            buildLocationRows(null);
        }

        // Alur gabungan: satu tombol menangkap foto rumah + koordinat lokasi utama sekaligus
        // (kamera live, shutter aktif hanya saat akurasi GPS ≤ 10 m). "Galeri" tetap sebagai
        // cadangan foto-saja; koordinat granular per-lokasi tetap lewat tombol di tiap baris.
        findViewById(R.id.btnFoto).setOnClickListener(v -> takePhotoAndCoordinate());
        findViewById(R.id.btnPickGallery).setOnClickListener(v -> pickFromGallery());
        findViewById(R.id.btnSimpan).setOnClickListener(v -> save());

        // --- Tanggal Daftar (default hari ini) ---
        btnTanggalDaftar = findViewById(R.id.btnTanggalDaftar);
        if (selectedCreatedAt == null || selectedCreatedAt.isEmpty()) {
            selectedCreatedAt = dbDateFmt.format(new Date());
        }
        updateTanggalButton();
        btnTanggalDaftar.setOnClickListener(v -> showDatePicker());

        if (cbReseller == null) cbReseller = findViewById(R.id.cbReseller);

        // Pelanggan BARU: wajib input & validasi NOMOR HP dulu — form baru terbuka setelah lolos.
        // Kalau nomor sudah terdaftar, tawarkan langsung ke pelanggan itu (buat transaksi / batal)
        // alih-alih melanjutkan input duplikat.
        if (editId == -1) {
            String preLinked = getIntent().getStringExtra(EXTRA_PREFILL_LINKED_RESELLER);
            if (preLinked != null && !preLinked.isEmpty()) {
                linkedResellerUuid = preLinked;
                updateLinkedResellerLabel();
            }
            prefillFromIssue();
            String phone = getIntent().getStringExtra(EXTRA_PREFILL_PHONE);
            if (!getIntent().getBooleanExtra(EXTRA_DATA_LATER, false) || phone == null || !passPhoneGate(phone)) showPhoneGateDialog(phone);
        }

        // Gerbang "Wajib Lengkapi Data" (Antrian Delivery): langsung buka kamera/GPS — staf tinggal SIMPAN.
        String quick = getIntent().getStringExtra(EXTRA_QUICK_CAPTURE);
        if (editId != -1 && savedInstanceState == null && quick != null) {
            findViewById(R.id.btnSimpan).post(() -> {
                if (isFinishing() || isDestroyed()) return;
                LocationRow target = resolveQuickTarget();
                if (target != null && !locationRows.isEmpty() && target != locationRows.get(0)) {
                    // Lokasi tujuan BUKAN lokasi utama: foto masuk koleksi lokasi itu, koordinat ke baris itu.
                    quickTargetRow = target;
                    String nm = target.etName.getText() != null ? target.etName.getText().toString().trim() : "";
                    if (QUICK_LOCATION.equals(quick)) getLocation(target);
                    else if (QUICK_PHOTO.equals(quick)) addLocationPhotoClicked(target);
                    else takePhotoAndCoordinate();
                    Toast.makeText(this, "Update untuk lokasi \"" + nm + "\". Setelah terisi, ketuk SIMPAN.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                if (QUICK_PHOTO.equals(quick)) {
                    quickPhotoOnly = true;
                    takePhotoAndCoordinate();
                } else if (QUICK_PHOTO_COORD.equals(quick)) {
                    takePhotoAndCoordinate();
                } else if (QUICK_LOCATION.equals(quick) && !locationRows.isEmpty()) {
                    getLocation(locationRows.get(0));
                }
                Toast.makeText(this, "Setelah foto/lokasi terisi, ketuk SIMPAN.", Toast.LENGTH_LONG).show();
            });
        }
    }

    /**
     * Gerbang wajib sebelum form pelanggan baru bisa diisi: minta nomor HP, validasi, lalu cek
     * duplikat (kanonik, peka +62/62/0 — {@link com.crowja.damiupos.db.CustomerDao#canonicalPhone}).
     * Non-cancelable — staf tidak bisa melewati form kosong tanpa nomor valid; tombol "Batal"
     * eksplisit menutup activity ini.
     */
    private void showPhoneGateDialog(String prefill) {
        View wrap = android.view.LayoutInflater.from(this).inflate(R.layout.dialog_phone_gate, null);
        com.google.android.material.textfield.TextInputLayout til = wrap.findViewById(R.id.tilPhoneGate);
        com.google.android.material.textfield.TextInputEditText et = wrap.findViewById(R.id.etPhoneGate);
        if (prefill != null && !prefill.trim().isEmpty()) et.setText(prefill.trim());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Nomor HP Pelanggan")
                .setView(wrap)
                .setCancelable(false)
                .setPositiveButton("Lanjut", null)   // override di bawah — cegah auto-dismiss saat invalid
                .setNegativeButton("Batal", (d, w) -> finish())
                .create();
        dialog.setOnShowListener(dlg -> {
            android.widget.Button btn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btn.setOnClickListener(v -> {
                String raw = et.getText() != null ? et.getText().toString().trim() : "";
                if (raw.isEmpty()) {
                    til.setError("Nomor HP wajib diisi");
                    return;
                }
                if (!isValidPhoneNumber(raw)) {
                    til.setError("Nomor HP tidak valid");
                    return;
                }
                // Normalisasi (buang pemisah/+62) SEBELUM masuk ke kolom form: kolom itu berfilter
                // 13 karakter, jadi "0856-6666-1234" (14 karakter, 12 digit) dulu terpotong diam-diam
                // dan guard duplikat memeriksa nomor yang salah. save() menormalisasi dengan cara sama.
                String norm = com.crowja.damiupos.util.PhoneUtils.toLocal08(raw);
                if (norm.length() > 13) {
                    til.setError("Nomor HP maksimal 13 digit");
                    return;
                }
                til.setError(null);
                Customer dup = customerDao.findByPhoneCanonical(raw);
                if (dup != null) {
                    dialog.dismiss();
                    showExistingCustomerDialog(dup, raw);
                    return;
                }
                // Lolos — isi nomor (sudah bersih) ke form & buka form pelanggan baru.
                etTelepon.setText(norm);
                dialog.dismiss();
            });
        });
        dialog.show();
    }

    /** Nomor dari wizard sudah pasti (nomor WA-nya sendiri), jadi tak ditanyakan lagi bila sah. */
    private boolean passPhoneGate(String raw) {
        String norm = com.crowja.damiupos.util.PhoneUtils.toLocal08(raw);
        if (!isValidPhoneNumber(raw) || norm.length() > 13) return false;
        Customer dup = customerDao.findByPhoneCanonical(raw);
        if (dup != null) showExistingCustomerDialog(dup, norm);
        else etTelepon.setText(norm);
        return true;
    }

    private void prefillFromIssue() {
        String address = getIntent().getStringExtra(EXTRA_PREFILL_ADDRESS);
        if (address != null && !address.trim().isEmpty()) etAlamat.setText(address.trim());
        double lat = getIntent().getDoubleExtra(EXTRA_PREFILL_LAT, 0), lng = getIntent().getDoubleExtra(EXTRA_PREFILL_LNG, 0);
        if ((lat != 0 || lng != 0) && !locationRows.isEmpty()) {
            LocationRow row = locationRows.get(0);
            row.lat = lat;
            row.lng = lng;
            updateKoordinatDisplay(row);
        }
    }

    /** Validasi ringan nomor HP Indonesia: digit saja (setelah dibersihkan), panjang wajar. */
    private static boolean isValidPhoneNumber(String raw) {
        String digits = raw.replaceAll("\\D+", "");
        if (digits.length() < 9) return false;
        String canon = com.crowja.damiupos.db.CustomerDao.canonicalPhone(raw);
        return canon.length() >= 10 && canon.length() <= 15;
    }

    /**
     * Nomor sudah terdaftar — tampilkan siapa pemiliknya. "Buat Transaksi" mengembalikan pelanggan
     * ini ke pemanggil (bila dibuka dari pemilih pelanggan Transaksi Baru → auto-terpilih di sana)
     * atau langsung membuka Transaksi Baru untuknya; "Ganti Nomor" kembali ke gerbang; "Batal"
     * menutup form ini tanpa menambah apa pun.
     */
    private void showExistingCustomerDialog(Customer existing, String triedPhone) {
        String msg = "Nomor " + triedPhone + " sudah terdaftar atas nama:\n\n• "
                + (existing.getName() != null ? existing.getName() : "(tanpa nama)")
                + "\n\nBuat transaksi untuk pelanggan ini, atau periksa kembali nomornya.";
        new AlertDialog.Builder(this)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setTitle("⚠️ Pelanggan Sudah Ada")
                .setCancelable(false)
                .setMessage(msg)
                .setPositiveButton("Buat Transaksi", (d, w) -> {
                    android.content.ComponentName caller = getCallingActivity();
                    if (caller != null && (TransactionActivity.class.getName().equals(caller.getClassName())
                            || getIntent().getBooleanExtra(EXTRA_DATA_LATER, false))) {
                        // Dibuka dari pemilih pelanggan Transaksi Baru → kembalikan sebagai hasil
                        // "pelanggan baru" supaya TransactionActivity auto-memilihnya (lihat
                        // TransactionActivity.onActivityResult REQUEST_NEW_CUSTOMER).
                        setResult(RESULT_OK, new Intent()
                                .putExtra(EXTRA_NEW_CUSTOMER_ID, existing.getId()));
                    } else {
                        startActivity(new Intent(this, TransactionActivity.class)
                                .putExtra("customer_id", existing.getId()));
                    }
                    finish();
                })
                .setNeutralButton("Ganti Nomor", (d, w) -> showPhoneGateDialog(null))
                .setNegativeButton("Batal", (d, w) -> finish())
                .show();
    }

    /** Bangun ulang baris lokasi dari model (DAO sudah lazy-synthesize "Kediaman" dari
     *  koordinat legacy). Pelanggan baru / tanpa lokasi → satu baris kosong "Kediaman". */
    private void buildLocationRows(Customer existing) {
        llLokasi.removeAllViews();
        locationRows.clear();
        java.util.List<Customer.Location> locs = existing != null ? existing.getLocations() : null;
        if (locs != null && !locs.isEmpty()) {
            for (Customer.Location l : locs) addLocationRow(l);
        } else {
            addLocationRow(null);
            // Pelanggan LAMA tanpa baris lokasi (koordinat belum diisi — lokasi tanpa koordinat
            // memang dibuang saat simpan) TETAP punya preferensi ongkir di kolom skalar. Ikuti nilai
            // tersimpan itu, jangan pakai default "baru" — kalau tidak, form MENAMPILKAN Wajib Ongkir
            // yang tak ada di database, sementara Transaksi Baru membaca nilai aslinya → terlihat
            // seperti "wajib ongkir tidak berfungsi", padahal formnya yang keliru.
            if (existing != null && !locationRows.isEmpty()) {
                locationRows.get(0).cbWajib.setChecked(existing.isWajibOngkir());
            }
        }
        // Kartu Foto Rumah disembunyikan (foto kini per lokasi), jadi foto rumah LAMA pelanggan
        // (photo_url di server) tak terlihat di mana pun. Cermin Customer::locationsOrDefault di web:
        // lokasi UTAMA tanpa koleksi sendiri jatuh ke foto rumah lama — tampilkan di strip-nya, dan
        // ikut tersimpan ke koleksi lokasi saat Simpan seperti yang dilakukan web.
        if (existing != null && !locationRows.isEmpty()) {
            LocationRow first = locationRows.get(0);
            String legacy = existing.getPhotoUrl() == null ? "" : existing.getPhotoUrl().trim();
            if (first.photos.isEmpty() && legacy.regionMatches(true, 0, "http", 0, 4)) {
                first.photos.add(legacy);
                renderLocationPhotos(first);
            }
        }
        // Data lama yang TERLANJUR kembar (dua "Kediaman", sebelum backfill server sampai ke HP ini)
        // tak perlu ditandai di sini: CustomerDao.parseLocations sudah membacanya unik ("Kediaman" /
        // "Kediaman 2", sama dengan web), jadi edit lain (mis. ganti nomor HP) tetap bisa disimpan.
    }

    /** "+ Tambah Lokasi": baris baru langsung berisi nama default BEBAS berikutnya ("Kediaman 2",
     *  …) supaya lokasi tambahan tak ikut bernama "Kediaman" — nama kembar membuat lokasi itu tak
     *  bisa dipilih lewat nama (agen WA, Kirim Ke). Teks terpilih saat fokus → ketik langsung
     *  menggantinya; chip preset tetap menimpanya. Baris pertama/satu-satunya tetap kosong seperti
     *  biasa (kosong saat simpan = nama default bebas, lihat collectLocations). */
    private void addLocationRowWithDefaultName() {
        java.util.List<String> existingNames = new ArrayList<>();
        for (LocationRow r : locationRows) existingNames.add(locationNameOf(r));
        addLocationRow(null);
        if (existingNames.isEmpty()) return;
        String def = com.crowja.damiupos.util.LocationNames.nextDefault(
                com.crowja.damiupos.util.LocationNames.unique(existingNames));
        LocationRow row = locationRows.get(locationRows.size() - 1);
        row.etName.setText(def);
        row.etName.setSelectAllOnFocus(true);
    }

    private static String locationNameOf(LocationRow r) {
        return r.etName.getText() != null ? r.etName.getText().toString() : "";
    }

    /**
     * Nama lokasi wajib UNIK per pelanggan — cermin aturan server (trim, spasi dirapatkan, tanpa beda
     * huruf besar/kecil; lihat {@link com.crowja.damiupos.util.LocationNames}). Yang dinilai hanya
     * baris yang AKAN tersimpan (punya koordinat); nama kosong tak pernah bentrok (jatuh ke
     * "Kediaman N" bebas). Kemunculan PERTAMA sebuah nama dibiarkan; kemunculan berikutnya diberi
     * error inline + saran nama bebas. Error hanya disentuh bila berubah (tanpa kedip per ketikan).
     *
     * @param focusFirst fokuskan baris bentrok pertama (dipanggil dari Simpan).
     * @return true = semua nama unik.
     */
    private boolean refreshLocationNameErrors(boolean focusFirst) {
        java.util.List<LocationRow> rows = new ArrayList<>();
        java.util.List<String> names = new ArrayList<>();
        for (LocationRow r : locationRows) {
            if (r.lat == 0 && r.lng == 0) continue;   // tak tersimpan → tak dinilai
            rows.add(r);
            names.add(locationNameOf(r));
        }
        java.util.List<Integer> dups = com.crowja.damiupos.util.LocationNames.duplicateIndexes(names);
        java.util.List<String> fixed = dups.isEmpty() ? names
                : com.crowja.damiupos.util.LocationNames.unique(names);
        java.util.Map<LocationRow, String> errors = new java.util.HashMap<>();
        for (int i : dups) {
            errors.put(rows.get(i), "Nama lokasi sudah dipakai — beri nama lain, mis. \""
                    + fixed.get(i) + "\"");
        }
        for (LocationRow r : locationRows) {
            if (r.tilName == null) continue;
            String want = errors.get(r);
            CharSequence have = r.tilName.getError();
            if (want == null) {
                if (have != null) {
                    r.tilName.setError(null);
                    r.tilName.setErrorEnabled(false);   // tanpa ruang kosong sisa error
                }
            } else if (have == null || !want.contentEquals(have)) {
                r.tilName.setError(want);
            }
        }
        locationNameErrorsShown = !dups.isEmpty();
        if (dups.isEmpty()) return true;
        if (focusFirst) rows.get(dups.get(0)).etName.requestFocus();
        return false;
    }

    /** Preset nama lokasi di bawah kolom nama (ketuk = isi kolom). */
    private static final String[] LOCATION_NAME_PRESETS = {"Warung", "Rumah", "Toko", "Kedai Es Teh"};

    /** Tambahkan satu baris lokasi (null = baris kosong, nama diisi staf lewat placeholder/preset). */
    private void addLocationRow(Customer.Location loc) {
        View v = android.view.LayoutInflater.from(this)
                .inflate(R.layout.item_customer_location, llLokasi, false);
        final LocationRow row = new LocationRow(v);
        if (loc != null) {
            row.etName.setText(loc.name);
            row.lat = loc.lat;
            row.lng = loc.lng;
            row.id = loc.id;
            row.ongkir = loc.ongkir;
            row.note = loc.completionNote;
            row.etNote.setText(loc.completionNote);
            if (loc.photos != null) row.photos.addAll(loc.photos);
            // Lokasi TERSIMPAN: hormati nilai aslinya (jangan paksa ke default — pelanggan yang
            // sengaja bebas ongkir tak boleh diam-diam berubah saat formnya dibuka/diedit).
            // Tarif > 0 dari web = wajib ongkir juga (web hanya punya kolom tarif, tanpa centang).
            row.cbWajib.setChecked(loc.wajibOngkir || (loc.ongkir != null && loc.ongkir > 0));
            if (loc.ongkir != null && !loc.ongkir.isNaN()) {
                row.etOngkir.setText(String.valueOf(Math.round(loc.ongkir)));
            } else if (row.cbWajib.isChecked()) {
                row.etOngkir.setText(String.valueOf(Math.round(locationOngkirDefault())));
            }
        } else {
            // Lokasi BARU (pelanggan baru / tambah lokasi): default Wajib Ongkir = AKTIF.
            row.cbWajib.setChecked(true);
            row.etOngkir.setText(String.valueOf(Math.round(locationOngkirDefault())));
            // Nama dibiarkan KOSONG (ada placeholder + preset di bawahnya) — staf memilih/mengetik
            // sendiri; kosong saat simpan jatuh ke nama default BEBAS berikutnya ("Kediaman",
            // "Kediaman 2", … — collectLocations). Tombol "+ Tambah Lokasi" mengisinya di muka
            // (addLocationRowWithDefaultName).
        }
        // Id stabil selalu ada (bahkan baris baru) — foto yang diunggah SEBELUM baris pernah
        // tersimpan tetap perlu nama berkas yang tak bentrok dengan baris lain.
        if (row.id == null || row.id.trim().isEmpty()) {
            row.id = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        }
        com.google.android.material.chip.ChipGroup presets = v.findViewById(R.id.chipgLokasiPreset);
        for (String preset : LOCATION_NAME_PRESETS) {
            com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(
                    this, null, com.google.android.material.R.attr.chipStyle);
            chip.setText(preset);
            chip.setCheckable(false);
            chip.setOnClickListener(x -> {
                row.etName.setText(preset);
                row.etName.setSelection(preset.length());
            });
            presets.addView(chip);
        }
        row.btnGps.setOnClickListener(x -> getLocation(row));
        row.btnPeta.setOnClickListener(x -> pickFromMap(row));
        row.btnMaps.setOnClickListener(x -> openInGoogleMaps(row));
        row.btnGmapsLink.setOnClickListener(x -> showMapsLinkDialog(row));
        row.btnHitungOngkir.setOnClickListener(x -> hitungOngkirForRow(row));
        row.btnOngkirDefault.setOnClickListener(x -> {
            row.etOngkir.setText(String.valueOf(Math.round(locationOngkirDefault())));
            row.cbWajib.setChecked(true);
        });
        // Centang <-> tarif: dicentang tanpa tarif -> isi default; centang dilepas -> tarif 0 (bebas
        // ongkir); tarif > 0 diketik -> otomatis wajib.
        row.cbWajib.setOnCheckedChangeListener((b, checked) -> {
            Double cur = rowOngkir(row);
            if (checked && (cur == null || cur <= 0)) {
                row.etOngkir.setText(String.valueOf(Math.round(locationOngkirDefault())));
            } else if (!checked && cur != null && cur > 0) {
                row.etOngkir.setText("0");
            }
        });
        row.etOngkir.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                Double v = rowOngkir(row);
                if (v != null && v > 0 && !row.cbWajib.isChecked()) row.cbWajib.setChecked(true);
            }
        });
        buildLocationPriceFields(row, loc);
        v.findViewById(R.id.btnHapusLokasi).setOnClickListener(x -> removeLocationRow(row));
        // Error "nama sudah dipakai" hilang begitu namanya dibereskan (tanpa menunggu Simpan lagi).
        row.etName.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                if (locationNameErrorsShown) refreshLocationNameErrors(false);
            }
        });
        llLokasi.addView(v);
        locationRows.add(row);
        updateLocationRowStateSaving();
        updateKoordinatDisplay(row);
        renderLocationPhotos(row);
    }

    /**
     * Android menyimpan-memulihkan isi view per ID saat activity dibuat ulang (rotasi, ganti tema,
     * proses mati saat staf di Maps/galeri). Tiap baris lokasi memakai ID yang SAMA (etLokasiNama,
     * etOngkirRow, cbWajibOngkirRow, …), jadi dengan ≥2 baris isi baris TERAKHIR ditimpakan ke semua
     * baris — nama kembar, ongkir/centang wajib tertukar diam-diam. Pemulihan hanya diizinkan saat
     * barisnya SATU (ketikan staf tetap selamat); selebihnya baris dibangun ulang dari database di
     * onCreate. Kolom harga per produk di dalam baris dipagari terpisah (buildLocationPriceFields).
     */
    private void updateLocationRowStateSaving() {
        boolean single = locationRows.size() <= 1;
        for (LocationRow r : locationRows) r.view.setSaveFromParentEnabled(single);
    }

    /**
     * Seksi "Harga khusus lokasi ini" satu baris lokasi: satu kolom per produk (katalog yang sama
     * dengan Harga Khusus pelanggan), prefill dari Location.prices — kolom kosong = tak ada harga
     * lokasi. Harga tersimpan untuk produk yang tak punya kolom di HP ini disisihkan ke hiddenPrices
     * (ikut tersimpan apa adanya). Seksi terlipat; header menghitung harga yang diatur.
     */
    private void buildLocationPriceFields(LocationRow row, Customer.Location loc) {
        row.llHargaRows.removeAllViews();
        row.priceFields.clear();
        row.hiddenPrices.clear();
        java.util.Map<String, Double> saved = loc != null && loc.prices != null
                ? loc.prices : java.util.Collections.<String, Double>emptyMap();
        java.util.Set<String> shown = new java.util.HashSet<>();
        for (com.crowja.damiupos.model.Product p : formProducts()) {
            String uuid = p.getUuid();
            if (uuid == null || uuid.isEmpty() || !shown.add(uuid)) continue;   // butuh uuid unik sebagai kunci
            View pv = android.view.LayoutInflater.from(this)
                    .inflate(R.layout.item_customer_location_price, row.llHargaRows, false);
            ((TextView) pv.findViewById(R.id.tvLokHargaNama)).setText(p.getName());
            TextInputEditText et = pv.findViewById(R.id.etLokHarga);
            Double v = saved.get(uuid);
            if (v != null && !v.isNaN()) et.setText(fmtPrice(v));
            row.priceFields.add(new LocPriceField(uuid, et, pv.findViewById(R.id.tvLokHargaSumber),
                    p.getHargaJual()));
            et.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void afterTextChanged(android.text.Editable s) {
                    updateLocationPriceHeader(row);
                }
            });
            row.llHargaRows.addView(pv);
        }
        for (java.util.Map.Entry<String, Double> e : saved.entrySet()) {
            if (e.getKey() != null && e.getValue() != null && !shown.contains(e.getKey())) {
                row.hiddenPrices.put(e.getKey(), e.getValue());
            }
        }
        // ID etLokHarga sama di tiap kolom produk → dengan ≥2 produk, pemulihan state Android menimpakan
        // isi kolom TERAKHIR ke semua kolom (seksi terlipat → tak terlihat; Simpan lalu mengirim harga
        // yang salah / "prices":{} yang menghapus). Kolom dibangun ulang dari Location.prices di onCreate.
        if (row.priceFields.size() > 1) for (LocPriceField f : row.priceFields) f.et.setSaveEnabled(false);
        row.tvHargaHeader.setOnClickListener(x -> {
            row.hargaExpanded = !row.hargaExpanded;
            row.llHarga.setVisibility(row.hargaExpanded ? View.VISIBLE : View.GONE);
            updateLocationPriceHeader(row);
        });
        // Katalog produk kosong (belum tersinkron) → tak ada yang bisa diatur; seksi disembunyikan
        // (hiddenPrices tetap terbawa saat simpan).
        boolean any = !row.priceFields.isEmpty();
        row.tvHargaHeader.setVisibility(any ? View.VISIBLE : View.GONE);
        if (!any) row.llHarga.setVisibility(View.GONE);
        refreshLocationPriceHints(row);
        updateLocationPriceHeader(row);
    }

    /** Header seksi harga lokasi: panah lipat/buka + jumlah produk yang diberi harga lokasi. Baris
     *  tanpa koordinat tak ikut tersimpan (collectLocations) → harganya diberi tanda peringatan. */
    private void updateLocationPriceHeader(LocationRow row) {
        int n = 0;
        for (LocPriceField f : row.priceFields) if (parsePriceField(f.et) != null) n++;
        boolean noCoord = row.lat == 0 && row.lng == 0;
        row.tvHargaHeader.setText((row.hargaExpanded ? "▾ " : "▸ ")
                + "Harga khusus lokasi ini (opsional)" + (n > 0 ? " · " + n + " diatur" : "")
                + (n > 0 && noCoord ? " · ⚠ isi koordinat dulu" : ""));
    }

    /**
     * Harga khusus lokasi hanya tersimpan bersama lokasinya, padahal baris TANPA koordinat dibuang
     * collectLocations — harga yang sudah diketik di baris itu akan hilang diam-diam saat Simpan.
     * Cegat di sini: buka seksinya, tandai kolom pertama yang terisi, minta staf mengisi koordinat
     * atau mengosongkan harganya. (Centang Wajib Ongkir diselamatkan ke kolom skalar di save();
     * harga lokasi tak punya tempat setara.)
     *
     * @return true = aman disimpan.
     */
    private boolean checkLocationPricesHaveCoordinates() {
        for (LocationRow r : locationRows) {
            if (r.lat != 0 || r.lng != 0) continue;
            for (LocPriceField f : r.priceFields) {
                if (parsePriceField(f.et) == null) continue;
                if (!r.hargaExpanded) {
                    r.hargaExpanded = true;
                    r.llHarga.setVisibility(View.VISIBLE);
                    updateLocationPriceHeader(r);
                }
                f.et.setError("Lokasi ini belum punya koordinat");
                f.et.requestFocus();
                Toast.makeText(this, "Harga khusus lokasi hanya tersimpan bila lokasinya punya koordinat — "
                        + "isi koordinat lokasi itu dulu, atau kosongkan harganya.", Toast.LENGTH_LONG).show();
                return false;
            }
        }
        return true;
    }

    /** Petunjuk tiap kolom harga lokasi = harga yang berlaku bila kolom dikosongkan (kolom Harga
     *  Khusus pelanggan di form ini bila berisi angka, selain itu harga standar) + keterangan
     *  sumbernya. Dipanggil ulang setiap kolom harga pelanggan berubah. Angka TANPA pemisah ribuan
     *  ("5000", awalan "Rp " dari layout) — petunjuk "5.000" memancing staf mengetik titik, yang
     *  dulu terbaca desimal (Rp5). */
    private void refreshLocationPriceHints(LocationRow row) {
        for (LocPriceField f : row.priceFields) {
            double eff = customerLevelPrice(f.uuid, f.std);
            f.et.setHint(fmtPrice(eff));
            f.tvSumber.setText(Math.abs(eff - f.std) > 0.001
                    ? "Kosong = harga pelanggan" : "Kosong = harga standar");
        }
    }

    private void refreshAllLocationPriceHints() {
        for (LocationRow r : locationRows) refreshLocationPriceHints(r);
    }

    /** Harga pelanggan untuk produk ini menurut kolom Harga Khusus di form (belum tersimpan pun
     *  ikut) — kosong/tak valid = harga standar, sama seperti collectProductPrices. */
    private double customerLevelPrice(String uuid, double std) {
        for (PriceRow r : priceRows) {
            if (r.uuid.equals(uuid)) {
                Double v = parsePriceField(r.et);
                return v != null ? v : r.def;
            }
        }
        return std;
    }

    /** Angka di kolom harga (lihat {@link #parsePrice}); null = kosong / tak valid / negatif. */
    private static Double parsePriceField(android.widget.EditText et) {
        return parsePrice(et.getText() != null ? et.getText().toString() : "");
    }

    /** Teks harga → angka; null = kosong / tak valid / negatif. Koma desimal diterima ("1,5"), tapi
     *  pola pemisah RIBUAN ("15.000", "1.250.000", "12,500") dibaca sebagai ribuan — harga rupiah
     *  tak pernah ber-3 desimal, dan staf lazim mengetik harga seperti tampilan "Rp 15.000". Tanpa
     *  ini "15.000" terbaca Rp15 dan pelanggan/lokasi diam-diam dihargai seribu kali lebih murah. */
    private static Double parsePrice(String raw) {
        String s = raw != null ? raw.trim() : "";
        if (s.isEmpty()) return null;
        s = s.matches("\\d{1,3}([.,]\\d{3})+") ? s.replaceAll("[.,]", "") : s.replace(",", ".");
        try {
            double v = Double.parseDouble(s);
            return (v >= 0 && !Double.isNaN(v) && !Double.isInfinite(v)) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Batas koleksi foto per lokasi (cermin Customer::MAX_LOCATION_PHOTOS di web). */
    private static final int MAX_LOCATION_PHOTOS = 5;

    /** Render ulang strip thumbnail + tombol "+ Foto" satu baris lokasi dari row.photos. */
    private void renderLocationPhotos(LocationRow row) {
        row.llFoto.removeAllViews();
        int thumb = dpToPx(56);
        int margin = dpToPx(4);
        // Pelanggan BARU (belum ada uuid → koleksi lokasi belum bisa diunggah): foto lokasi UTAMA
        // memakai foto rumah lokal (currentPhotoPath) — diunggah MediaUploader setelah simpan,
        // juga saat offline, dan memenuhi wajib foto marketing/staf. Tanpa ini form buntu.
        boolean newPrimary = isNewPrimaryRow(row);
        if (newPrimary && hasLocalHousePhoto()) {
            android.widget.FrameLayout wrap = new android.widget.FrameLayout(this);
            android.widget.LinearLayout.LayoutParams wlp =
                    new android.widget.LinearLayout.LayoutParams(thumb, thumb);
            wlp.setMargins(0, 0, margin, 0);
            wrap.setLayoutParams(wlp);
            ImageView iv = new ImageView(this);
            iv.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(0xFFECECEC);
            Bitmap b = com.crowja.damiupos.util.BitmapUtils.decodeSampled(currentPhotoPath, 200, 200);
            if (b != null) iv.setImageBitmap(b); else iv.setImageResource(android.R.drawable.ic_menu_gallery);
            wrap.addView(iv);
            TextView rm = new TextView(this);
            rm.setText("✕");
            rm.setTextColor(0xFFFFFFFF);
            rm.setTextSize(11f);
            rm.setGravity(android.view.Gravity.CENTER);
            rm.setBackgroundResource(R.drawable.bg_circle);
            rm.getBackground().setTint(0xFFC62828);
            int rmSize = dpToPx(18);
            android.widget.FrameLayout.LayoutParams rlp = new android.widget.FrameLayout.LayoutParams(rmSize, rmSize);
            rlp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;
            rm.setLayoutParams(rlp);
            rm.setOnClickListener(x -> {
                try { new File(currentPhotoPath).delete(); } catch (Exception ignored) {}
                currentPhotoPath = null;
                lastGoodPhotoPath = null;
                renderLocationPhotos(row);
            });
            wrap.addView(rm);
            row.llFoto.addView(wrap);
            return;   // satu foto saat tambah baru; foto lokasi lain bisa ditambah setelah disimpan
        }
        for (int i = 0; i < row.photos.size(); i++) {
            final int idx = i;
            final String url = row.photos.get(i);
            android.widget.FrameLayout wrap = new android.widget.FrameLayout(this);
            android.widget.LinearLayout.LayoutParams wlp =
                    new android.widget.LinearLayout.LayoutParams(thumb, thumb);
            wlp.setMargins(0, 0, margin, 0);
            wrap.setLayoutParams(wlp);

            ImageView iv = new ImageView(this);
            iv.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageResource(android.R.drawable.ic_menu_gallery);
            iv.setBackgroundColor(0xFFECECEC);
            wrap.addView(iv);
            loadLocationThumb(iv, url);

            TextView rm = new TextView(this);
            rm.setText("✕");
            rm.setTextColor(0xFFFFFFFF);
            rm.setTextSize(11f);
            rm.setGravity(android.view.Gravity.CENTER);
            rm.setBackgroundResource(R.drawable.bg_circle);
            rm.getBackground().setTint(0xFFC62828);
            int rmSize = dpToPx(18);
            android.widget.FrameLayout.LayoutParams rlp = new android.widget.FrameLayout.LayoutParams(rmSize, rmSize);
            rlp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;
            rm.setLayoutParams(rlp);
            rm.setOnClickListener(x -> {
                row.photos.remove(idx);
                renderLocationPhotos(row);
            });
            wrap.addView(rm);

            row.llFoto.addView(wrap);
        }
        if (row.photos.size() < MAX_LOCATION_PHOTOS) {
            com.google.android.material.button.MaterialButton add =
                    new com.google.android.material.button.MaterialButton(this,
                            null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            add.setText("+ Foto");
            add.setTextSize(11f);
            add.setAllCaps(false);
            android.widget.LinearLayout.LayoutParams alp = new android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, thumb);
            add.setLayoutParams(alp);
            add.setMinWidth(0);
            add.setMinimumWidth(0);
            add.setOnClickListener(x -> addLocationPhotoClicked(row));
            row.llFoto.addView(add);
        }
    }

    /** Unduh (cache lokal) + tampilkan satu thumbnail koleksi lokasi. */
    private void loadLocationThumb(ImageView iv, String url) {
        final String name = "custloc_" + editId + "_" + Integer.toHexString(url.hashCode()) + ".jpg";
        new Thread(() -> {
            final File f = com.crowja.damiupos.util.BitmapUtils.downloadToCache(
                    getApplicationContext(), url, name);
            final Bitmap b = f != null
                    ? com.crowja.damiupos.util.BitmapUtils.decodeSampled(f.getAbsolutePath(), 300, 300)
                    : null;
            if (f != null && b == null) f.delete();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || b == null) return;
                iv.setImageBitmap(b);
            });
        }).start();
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    /** Tombol "+ Foto" satu baris lokasi: perlu pelanggan TERSIMPAN (uuid sudah ada) dan
     *  kuota belum penuh, lalu minta izin kamera (bila belum) dan ambil foto. */
    private void addLocationPhotoClicked(LocationRow row) {
        if (isNewPrimaryRow(row)) {
            // foto rumah lokal → tampil di strip lokasi utama (lihat renderLocationPhotos)
            chooseLocationPhotoSource(this::takePhoto, this::pickFromGallery);
            return;
        }
        if (editId == -1) {
            Toast.makeText(this, "Simpan pelanggan dulu, baru bisa menambah foto lokasi",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (row.photos.size() >= MAX_LOCATION_PHOTOS) {
            Toast.makeText(this, "Maksimal " + MAX_LOCATION_PHOTOS + " foto per lokasi",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        chooseLocationPhotoSource(() -> {
            pendingPhotoRow = row;
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.CAMERA}, REQUEST_PERMISSION_CAMERA_LOCATION);
                return;
            }
            takeLocationPhoto(row);
        }, () -> {
            pendingPhotoRow = row;
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            try {
                startActivityForResult(Intent.createChooser(i, "Pilih foto lokasi"), REQUEST_PICK_GALLERY_LOCATION);
            } catch (Exception e) {
                Toast.makeText(this, "Tidak ada aplikasi galeri", Toast.LENGTH_SHORT).show();
            }
        });
    }

    /** "+ Foto": pilih sumber — kamera (lensa belakang, wide) atau galeri. */
    private void chooseLocationPhotoSource(Runnable camera, Runnable gallery) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Tambah Foto Lokasi")
                .setItems(new CharSequence[]{"📷 Ambil dari Kamera", "🖼 Pilih dari Galeri"},
                        (d, which) -> (which == 0 ? camera : gallery).run())
                .setNegativeButton("Batal", null)
                .show();
    }

    private void takeLocationPhoto(LocationRow row) {
        File photoFile;
        try {
            photoFile = createLocationImageFile();
        } catch (IOException e) {
            Toast.makeText(this, "Gagal membuat file foto", Toast.LENGTH_SHORT).show();
            return;
        }
        // Kamera dalam-aplikasi: pasti kamera belakang + zoom terkecil (wide bila HP punya).
        pendingPhotoRow = row;
        startActivityForResult(WideCaptureActivity.intent(this, photoFile), REQUEST_CAMERA_LOCATION);
    }

    private File createLocationImageFile() throws IOException {
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        File image = File.createTempFile("LOKASI_" + timeStamp, ".jpg", storageDir);
        pendingLocationPhotoPath = image.getAbsolutePath();
        return image;
    }

    /** Kompres (720p) + unggah foto lokasi yang baru diambil, lalu tempel URL-nya ke row.photos
     *  dan render ulang strip. Sinkron terhadap koneksi saat itu — beda dari foto rumah yang
     *  diunggah belakangan via MediaUploader, koleksi lokasi TIDAK punya jalur pending offline. */
    private void uploadLocationPhoto(LocationRow row, String localPath) {
        if (!locationRows.contains(row)) {
            new File(localPath).delete();
            return;
        }
        Toast.makeText(this, "Mengunggah foto…", Toast.LENGTH_SHORT).show();
        final String customerUuid = customerDao.getSyncUuidById(editId);
        new Thread(() -> {
            String url = null, err = null;
            try {
                File tmp = new File(new File(localPath).getParentFile(),
                        "loc_upl_" + System.nanoTime() + ".jpg");
                File toUpload = com.crowja.damiupos.util.BitmapUtils
                        .compressForUpload(localPath, tmp, 1280, 85) ? tmp : new File(localPath);
                com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(
                        new com.crowja.damiupos.db.SettingsDao(DatabaseHelper.getInstance(this)));
                org.json.JSONObject r = new com.crowja.damiupos.sync.SyncApi(cfg)
                        .uploadLocationPhoto(customerUuid, row.id, toUpload);
                url = r.optString("url", "");
                if (tmp.exists()) tmp.delete();
            } catch (Exception e) {
                err = "Gagal mengunggah foto — periksa koneksi internet.";
            } finally {
                new File(localPath).delete();
            }
            final String fUrl = url, fErr = err;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (fUrl != null && !fUrl.isEmpty()) {
                    if (locationRows.contains(row)) {
                        row.photos.add(fUrl);
                        renderLocationPhotos(row);
                    }
                } else {
                    Toast.makeText(this, fErr != null ? fErr : "Gagal mengunggah foto",
                            Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }

    /** Hapus baris lokasi. Menghapus SEMUA baris = menghapus semua lokasi pelanggan
     *  (tersimpan sebagai "[]" sehingga clear ikut tersinkron). */
    private void removeLocationRow(LocationRow row) {
        if (row == searchRow) {
            stopLocationSearch();
            searchRow = null;
        }
        if (row == pendingMapRow) pendingMapRow = null;
        llLokasi.removeView(row.view);
        locationRows.remove(row);
        updateLocationRowStateSaving();
        if (locationNameErrorsShown) refreshLocationNameErrors(false);   // kembarannya mungkin ikut terhapus
    }

    /** Satu baris "Nomor HP lain": EditText telp + tombol ✕. Nomor tambahan opsional (etTelepon =
     *  nomor utama). Dibangun programatik supaya tak perlu layout baru. */
    private void addPhoneRow(String value) {
        android.widget.LinearLayout row = new android.widget.LinearLayout(this);
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        int dp8 = Math.round(8 * getResources().getDisplayMetrics().density);
        row.setPadding(0, dp8, 0, 0);
        android.widget.EditText et = new android.widget.EditText(this);
        et.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        et.setHint("Nomor lain");
        if (value != null) et.setText(value);
        row.addView(et, new android.widget.LinearLayout.LayoutParams(
                0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        android.widget.ImageButton rm = new android.widget.ImageButton(this);
        rm.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        rm.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        rm.setContentDescription("Hapus nomor ini");
        rm.setOnClickListener(v -> {
            llPhonesExtra.removeView(row);
            extraPhoneRows.remove(et);
        });
        row.addView(rm);
        llPhonesExtra.addView(row);
        extraPhoneRows.add(et);
    }

    /** Nomor HP untuk disimpan: nomor UTAMA (etTelepon) + nomor tambahan non-kosong. Urutan dijaga
     *  (utama dulu); dedup dilakukan DAO (putPhones). Kosong semua → daftar kosong. */
    private java.util.List<String> collectPhones(String primary) {
        // Normalisasi tiap nomor ke format lokal 08XXXX sebelum disimpan (primer + tambahan).
        java.util.List<String> out = new java.util.ArrayList<>();
        String p0 = com.crowja.damiupos.util.PhoneUtils.toLocal08(primary == null ? "" : primary.trim());
        if (!p0.isEmpty()) out.add(p0);
        for (android.widget.EditText et : extraPhoneRows) {
            String v = et.getText() != null ? et.getText().toString().trim() : "";
            String pv = com.crowja.damiupos.util.PhoneUtils.toLocal08(v);
            if (!pv.isEmpty()) out.add(pv);
        }
        return out;
    }

    /**
     * Nomor yang BELUM pernah ada pada pelanggan ini (dibandingkan kanonik, jadi "0812…" ≡
     * "+62 812…"). Hanya nomor baru yang perlu dicek ulang ke WhatsApp — mengecek ulang nomor lama
     * tiap kali staf mengedit alamat/foto akan memunculkan WhatsApp tanpa alasan.
     */
    private java.util.List<String> newPhonesSince(Customer before, java.util.List<String> after) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (after == null) return out;
        java.util.Set<String> old = new java.util.HashSet<>();
        if (before != null && before.getPhones() != null) {
            for (String p : before.getPhones()) {
                String c = com.crowja.damiupos.util.PhoneUtils.canonical(p);
                if (!c.isEmpty()) old.add(c);
            }
        }
        for (String p : after) {
            String c = com.crowja.damiupos.util.PhoneUtils.canonical(p);
            if (!c.isEmpty() && !old.contains(c)) out.add(p);
        }
        return out;
    }

    /** Kumpulan nomor yang SUDAH lolos/dikonfirmasi cek WhatsApp pra-simpan (kunci = gabungan nomor). */
    private String waPrecheckedKey;

    /**
     * Cek nomor BARU ke WhatsApp lewat FREZ WA Bridge sebelum menyimpan. Mengembalikan true bila cek
     * sedang berjalan (save() akan dipanggil ulang sesudahnya). Nomor TIDAK terdaftar → dialog
     * "Perbaiki / Tetap Simpan"; tetap disimpan = pelanggan ditandai bermasalah oleh cek latar
     * belakang, sama seperti web. Bridge tak bisa menjawab (offline, belum diatur) → tak menghalangi.
     */
    private boolean maybeWaPrecheck(java.util.List<String> allPhones) {
        java.util.List<String> targets = editId == -1 ? allPhones
                : newPhonesSince(customerDao.getById(editId), allPhones);
        if (targets == null || targets.isEmpty()) return false;
        String key = android.text.TextUtils.join(",", targets);
        if (key.equals(waPrecheckedKey)) return false;
        com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(
                new com.crowja.damiupos.db.SettingsDao(com.crowja.damiupos.db.DatabaseHelper.getInstance(this)));
        if (!cfg.isEnrolled()) return false;

        final android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
        wait.setMessage("Mengecek nomor di WhatsApp…");
        wait.setCancelable(false);
        wait.show();
        final java.util.List<String> list = new java.util.ArrayList<>(targets);
        new Thread(() -> {
            java.util.List<String> bad = new java.util.ArrayList<>();
            for (String p : list) {
                if (Boolean.FALSE.equals(com.crowja.damiupos.sync.SyncApi.bridgeOnWhatsApp(cfg, p))) bad.add(p);
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                try { wait.dismiss(); } catch (Exception ignored) {}
                waPrecheckedKey = key;
                if (bad.isEmpty()) {
                    save();
                    return;
                }
                new AlertDialog.Builder(this)
                        .setTitle("Nomor tidak terdaftar di WhatsApp")
                        .setMessage("Nomor berikut TIDAK terdaftar di WhatsApp:\n\n• "
                                + android.text.TextUtils.join("\n• ", bad)
                                + "\n\nPeriksa lagi nomornya. Bila tetap disimpan, pelanggan ditandai bermasalah (nomor).")
                        .setPositiveButton("Perbaiki Nomor", (d, w) -> {
                            waPrecheckedKey = null;
                            etTelepon.requestFocus();
                        })
                        .setNegativeButton("Tetap Simpan", (d, w) -> save())
                        .show();
            });
        }).start();
        return true;
    }

    /** Jalankan cek WhatsApp untuk nomor-nomor ini (no-op bila kosong). Tak pernah memblokir simpan
     *  — lihat {@link com.crowja.damiupos.wa.WaNumberCheck}. */
    private void scheduleWaCheck(long customerId, java.util.List<String> phones) {
        if (phones == null || phones.isEmpty()) return;
        com.crowja.damiupos.wa.WaNumberCheck.checkAndFlag(this, customerId, phones);
    }

    /** Kumpulkan lokasi dari baris form (urutan tampilan = urutan simpan; baris pertama
     *  ber-koordinat = lokasi utama). Baris tanpa koordinat (0,0) dilewati; nama kosong
     *  → nama default BEBAS berikutnya ("Kediaman", "Kediaman 2", … — dulu selalu "Kediaman",
     *  sehingga dua baris kosong jadi dua "Kediaman" yang tak bisa dibedakan). Nama terisi yang
     *  kembar sudah diblokir save() lewat refreshLocationNameErrors. Bisa kosong = user menghapus
     *  semua lokasi. */
    private java.util.List<Customer.Location> collectLocations() {
        java.util.List<LocationRow> rows = new ArrayList<>();
        java.util.List<String> names = new ArrayList<>();
        for (LocationRow r : locationRows) {
            if (r.lat == 0 && r.lng == 0) continue;
            rows.add(r);
            names.add(locationNameOf(r));
        }
        java.util.List<String> resolved = com.crowja.damiupos.util.LocationNames.unique(names);
        java.util.List<Customer.Location> out = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            LocationRow r = rows.get(i);
            Customer.Location loc = new Customer.Location(resolved.get(i), r.lat, r.lng, r.cbWajib.isChecked());
            loc.id = r.id;
            loc.ongkir = rowOngkir(r);
            String note = r.etNote.getText() != null ? r.etNote.getText().toString().trim() : "";
            loc.completionNote = note.isEmpty() && r.note == null ? null : note;
            loc.photos.addAll(r.photos);
            loc.photo = r.photos.isEmpty() ? null : r.photos.get(0);
            // Harga khusus lokasi: kolom berisi angka → masuk peta; kosong → tak ada (ikut harga
            // pelanggan / standar). Harga produk tanpa kolom di HP ini dibawa apa adanya.
            loc.prices.putAll(r.hiddenPrices);
            for (LocPriceField f : r.priceFields) {
                Double pv = parsePriceField(f.et);
                if (pv != null) loc.prices.put(f.uuid, pv);
            }
            out.add(loc);
        }
        return out;
    }

    /** Pilih gambar dari galeri (tanpa izin storage; pakai document picker). */
    private void pickFromGallery() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(i, "Pilih foto"), REQUEST_PICK_GALLERY);
        } catch (Exception e) {
            Toast.makeText(this, "Tidak ada aplikasi galeri", Toast.LENGTH_SHORT).show();
        }
    }

    /** Buka workflow "Ambil Foto & Koordinat": foto rumah + koordinat lokasi utama sekaligus. */
    /** Baris lokasi UTAMA (pertama) saat menambah pelanggan baru. */
    private boolean isNewPrimaryRow(LocationRow row) {
        return editId == -1 && !locationRows.isEmpty() && locationRows.get(0) == row;
    }

    private boolean hasLocalHousePhoto() {
        if (currentPhotoPath == null || currentPhotoPath.isEmpty()) return false;
        File f = new File(currentPhotoPath);
        return f.exists() && f.length() > 0;
    }

    /** Segarkan strip foto lokasi utama setelah foto rumah berubah (pelanggan baru). */
    private void refreshNewPrimaryPhotoStrip() {
        if (editId == -1 && !locationRows.isEmpty()) renderLocationPhotos(locationRows.get(0));
    }

    /** Baris lokasi yang cocok dengan tujuan order: nama sama, lalu koordinat terdekat (≤150 m). */
    private LocationRow resolveQuickTarget() {
        if (locationRows.isEmpty()) return null;
        String name = getIntent().getStringExtra(EXTRA_QUICK_DEST_NAME);
        if (name != null && !name.trim().isEmpty()) {
            for (LocationRow r : locationRows) {
                String n = r.etName.getText() != null ? r.etName.getText().toString().trim() : "";
                if (n.equalsIgnoreCase(name.trim())) return r;
            }
        }
        double lat = getIntent().getDoubleExtra(EXTRA_QUICK_DEST_LAT, 0), lng = getIntent().getDoubleExtra(EXTRA_QUICK_DEST_LNG, 0);
        if (lat == 0 && lng == 0) return null;
        LocationRow best = null;
        float bestM = 150f;
        for (LocationRow r : locationRows) {
            if (r.lat == 0 && r.lng == 0) continue;
            float[] d = new float[1];
            android.location.Location.distanceBetween(lat, lng, r.lat, r.lng, d);
            if (d[0] <= bestM) { bestM = d[0]; best = r; }
        }
        return best;
    }

    private void takePhotoAndCoordinate() {
        startActivityForResult(new Intent(this, PhotoCoordinateActivity.class), REQUEST_PHOTO_COORD);
    }

    private void takePhoto() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA}, REQUEST_PERMISSION_CAMERA);
            return;
        }

        File photoFile;
        try {
            photoFile = createImageFile();
        } catch (IOException e) {
            Toast.makeText(this, "Gagal membuat file foto", Toast.LENGTH_SHORT).show();
            return;
        }
        // Kamera dalam-aplikasi: pasti kamera belakang + zoom terkecil (wide bila HP punya) —
        // kamera sistem lewat intent tak bisa dipaksa lensa/zoom-nya.
        startActivityForResult(WideCaptureActivity.intent(this, photoFile), REQUEST_CAMERA);
    }

    private File createImageFile() throws IOException {
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String imageFileName = "RUMAH_" + timeStamp;
        File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        File image = File.createTempFile(imageFileName, ".jpg", storageDir);
        currentPhotoPath = image.getAbsolutePath();
        return image;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CAMERA && resultCode == RESULT_OK) {
            if (currentPhotoPath != null) {
                ivFotoRumah.setImageBitmap(loadRotatedBitmap(currentPhotoPath));
                lastGoodPhotoPath = currentPhotoPath;
                refreshNewPrimaryPhotoStrip();
            }
        } else if (requestCode == REQUEST_CAMERA) {
            // Kamera dibatalkan: createImageFile() sudah terlanjur menimpa currentPhotoPath
            // dengan file temp 0-byte. Tanpa reset, save() menganggapnya "foto baru" →
            // foto lama pelanggan terhapus dari HP + dashboard. Kembalikan path valid terakhir.
            if (currentPhotoPath != null && !currentPhotoPath.equals(lastGoodPhotoPath)) {
                try { new File(currentPhotoPath).delete(); } catch (Exception ignored) {}
            }
            currentPhotoPath = lastGoodPhotoPath;
        } else if (requestCode == REQUEST_CAMERA_LOCATION) {
            LocationRow row = pendingPhotoRow;
            pendingPhotoRow = null;
            if (resultCode == RESULT_OK && row != null && pendingLocationPhotoPath != null) {
                uploadLocationPhoto(row, pendingLocationPhotoPath);
            } else if (pendingLocationPhotoPath != null) {
                // Kamera dibatalkan / gagal — buang file temp 0-byte, tak ada yang diunggah.
                try { new File(pendingLocationPhotoPath).delete(); } catch (Exception ignored) {}
            }
            pendingLocationPhotoPath = null;
        } else if (requestCode == REQUEST_PICK_GALLERY_LOCATION) {
            LocationRow row = pendingPhotoRow;
            pendingPhotoRow = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null && row != null) {
                try {
                    File dest = createLocationImageFile();   // sets pendingLocationPhotoPath
                    String path = pendingLocationPhotoPath;
                    pendingLocationPhotoPath = null;
                    if (com.crowja.damiupos.util.BitmapUtils.copyUriToFile(this, data.getData(), dest)) {
                        uploadLocationPhoto(row, path);
                    } else {
                        try { dest.delete(); } catch (Exception ignored) {}
                        Toast.makeText(this, "Gagal memuat foto dari galeri", Toast.LENGTH_SHORT).show();
                    }
                } catch (IOException e) {
                    Toast.makeText(this, "Gagal menyimpan foto", Toast.LENGTH_SHORT).show();
                }
            }
        } else if (requestCode == REQUEST_PICK_GALLERY && resultCode == RESULT_OK && data != null
                && data.getData() != null) {
            try {
                File dest = createImageFile();   // sets currentPhotoPath
                if (com.crowja.damiupos.util.BitmapUtils.copyUriToFile(this, data.getData(), dest)) {
                    ivFotoRumah.setImageBitmap(loadRotatedBitmap(currentPhotoPath));
                    lastGoodPhotoPath = currentPhotoPath;
                    refreshNewPrimaryPhotoStrip();
                } else {
                    try { dest.delete(); } catch (Exception ignored) {}
                    currentPhotoPath = lastGoodPhotoPath;
                    Toast.makeText(this, "Gagal memuat foto dari galeri", Toast.LENGTH_SHORT).show();
                }
            } catch (IOException e) {
                Toast.makeText(this, "Gagal menyimpan foto", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == REQUEST_PICK_MAP && resultCode == RESULT_OK && data != null) {
            // Arahkan hasil picker ke BARIS yang meluncurkannya (multi-lokasi).
            if (pendingMapRow != null && locationRows.contains(pendingMapRow)) {
                pendingMapRow.lat = data.getDoubleExtra(MapPickerActivity.EXTRA_LATITUDE, 0);
                pendingMapRow.lng = data.getDoubleExtra(MapPickerActivity.EXTRA_LONGITUDE, 0);
                updateKoordinatDisplay(pendingMapRow);
            }
            pendingMapRow = null;
        } else if (requestCode == REQUEST_PHOTO_COORD && resultCode == RESULT_OK && data != null
                && quickTargetRow != null && locationRows.contains(quickTargetRow)) {
            // Quick capture untuk lokasi NON-utama: foto ke koleksi lokasi itu, koordinat ke baris itu.
            LocationRow row = quickTargetRow;
            String path = data.getStringExtra(PhotoCoordinateActivity.EXTRA_PHOTO_PATH);
            if (path != null && !path.isEmpty()) {
                if (row.photos.size() < MAX_LOCATION_PHOTOS) uploadLocationPhoto(row, path);
                else Toast.makeText(this, "Foto lokasi sudah " + MAX_LOCATION_PHOTOS + " — hapus satu dulu", Toast.LENGTH_LONG).show();
            }
            double lat = data.getDoubleExtra(PhotoCoordinateActivity.EXTRA_LAT, 0);
            double lng = data.getDoubleExtra(PhotoCoordinateActivity.EXTRA_LNG, 0);
            if (lat != 0 || lng != 0) {
                row.lat = lat;
                row.lng = lng;
                updateKoordinatDisplay(row);
            }
            Toast.makeText(this, "Foto & koordinat lokasi tujuan terisi", Toast.LENGTH_SHORT).show();
        } else if (requestCode == REQUEST_PHOTO_COORD && resultCode == RESULT_OK && data != null) {
            // Workflow gabungan: set foto rumah + koordinat lokasi UTAMA (baris pertama) sekaligus.
            String path = data.getStringExtra(PhotoCoordinateActivity.EXTRA_PHOTO_PATH);
            if (path != null && !path.isEmpty()) {
                currentPhotoPath = path;
                lastGoodPhotoPath = path;
                ivFotoRumah.setImageBitmap(loadRotatedBitmap(currentPhotoPath));
            }
            double lat = data.getDoubleExtra(PhotoCoordinateActivity.EXTRA_LAT, 0);
            double lng = data.getDoubleExtra(PhotoCoordinateActivity.EXTRA_LNG, 0);
            if (!quickPhotoOnly && (lat != 0 || lng != 0)) {
                if (locationRows.isEmpty()) addLocationRow(null);   // pastikan ada baris utama
                LocationRow primary = locationRows.get(0);
                primary.lat = lat;
                primary.lng = lng;
                updateKoordinatDisplay(primary);
            }
            refreshNewPrimaryPhotoStrip();
            Toast.makeText(this, quickPhotoOnly ? "Foto terisi, koordinat tidak diubah" : "Foto & koordinat lokasi utama tersimpan",
                    Toast.LENGTH_SHORT).show();
        }
    }

    /** Preview foto hemat memori (downsample + RGB_565 + EXIF). */
    private Bitmap loadRotatedBitmap(String photoPath) {
        return com.crowja.damiupos.util.BitmapUtils.decodeSampled(photoPath, 1024, 1024);
    }

    /** Unduh foto rumah dari server (pelanggan lintas-perangkat tanpa file lokal) lalu tampilkan.
     *  Hanya untuk PRATINJAU di form Edit — tidak menyentuh currentPhotoPath, jadi save() tetap
     *  menganggap foto TIDAK berubah (photo_url tak di-clear, tak ada re-upload). */
    private void loadFotoRumahFromUrl(String url) {
        final String name = "custform_" + editId + "_" + Integer.toHexString(url.hashCode()) + ".jpg";
        new Thread(() -> {
            final File f = com.crowja.damiupos.util.BitmapUtils.downloadToCache(
                    getApplicationContext(), url, name);
            final Bitmap b = f != null
                    ? com.crowja.damiupos.util.BitmapUtils.decodeSampled(f.getAbsolutePath(), 1024, 1024)
                    : null;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || b == null) return;
                // Jangan timpa kalau user keburu ambil foto baru sambil menunggu unduhan.
                if (currentPhotoPath == null || currentPhotoPath.equals(originalPhotoPath)) {
                    ivFotoRumah.setImageBitmap(b);
                }
            });
        }).start();
    }

    private void updateKoordinatDisplay(LocationRow row) {
        if (row == null) return;
        if (row.lat != 0 || row.lng != 0) {
            row.tvCoord.setText(String.format(Locale.US, "%.6f, %.6f", row.lat, row.lng));
            row.btnMaps.setVisibility(android.view.View.VISIBLE);
        } else {
            row.tvCoord.setText("Belum ada koordinat");
            row.btnMaps.setVisibility(android.view.View.GONE);
        }
        // Koordinat menentukan baris mana yang tersimpan (dan dinilai keunikan namanya).
        if (locationNameErrorsShown) refreshLocationNameErrors(false);
        updateLocationPriceHeader(row);   // tanda "isi koordinat dulu" ikut muncul/hilang
    }

    private void updateTanggalButton() {
        if (btnTanggalDaftar == null) return;
        try {
            Date d = dbDateFmt.parse(selectedCreatedAt);
            btnTanggalDaftar.setText("Tanggal Daftar: "
                    + (d != null ? displayDateFmt.format(d) : "Hari ini"));
        } catch (Exception e) {
            btnTanggalDaftar.setText("Tanggal Daftar: Hari ini");
        }
    }

    private void showDatePicker() {
        Calendar cal = Calendar.getInstance();
        try {
            Date d = dbDateFmt.parse(selectedCreatedAt);
            if (d != null) cal.setTime(d);
        } catch (Exception ignored) {}
        new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            Calendar picked = Calendar.getInstance();
            picked.set(Calendar.YEAR, year);
            picked.set(Calendar.MONTH, month);
            picked.set(Calendar.DAY_OF_MONTH, dayOfMonth);
            selectedCreatedAt = dbDateFmt.format(picked.getTime());
            updateTanggalButton();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    /** Buka koordinat sebuah baris lokasi di aplikasi Google Maps (intent). */
    private void openInGoogleMaps(LocationRow row) {
        if (row.lat == 0 && row.lng == 0) {
            Toast.makeText(this, "Belum ada koordinat", Toast.LENGTH_SHORT).show();
            return;
        }
        String label = etNama.getText() != null ? etNama.getText().toString().trim() : "";
        String locName = row.etName.getText() != null ? row.etName.getText().toString().trim() : "";
        if (!locName.isEmpty()) label = label.isEmpty() ? locName : label + " — " + locName;
        String uri = "geo:" + row.lat + "," + row.lng + "?q=" + row.lat + "," + row.lng
                + (label.isEmpty() ? "" : "(" + Uri.encode(label) + ")");
        Intent gmaps = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
        gmaps.setPackage("com.google.android.apps.maps");
        if (gmaps.resolveActivity(getPackageManager()) != null) {
            startActivity(gmaps);
        } else {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/maps/search/?api=1&query="
                            + row.lat + "," + row.lng)));
        }
    }

    private void pickFromMap(LocationRow row) {
        pendingMapRow = row;
        Intent intent = new Intent(this, MapPickerActivity.class);
        if (row.lat != 0 || row.lng != 0) {
            intent.putExtra(MapPickerActivity.EXTRA_LATITUDE, row.lat);
            intent.putExtra(MapPickerActivity.EXTRA_LONGITUDE, row.lng);
        }
        startActivityForResult(intent, REQUEST_PICK_MAP);
    }

    /** "Pakai Link Google Maps": dialog tempel link (panjang/pendek) atau teks "lat, lng" →
     *  koordinat baris ini. Cermin popup web (App\Support\MapsLink via /api/maps-link/resolve). */
    private void showMapsLinkDialog(LocationRow row) {
        int pad = dpToPx(20);
        final com.google.android.material.textfield.TextInputEditText input =
                new com.google.android.material.textfield.TextInputEditText(this);
        input.setHint("Tempel link Google Maps atau \"lat, lng\"");
        input.setSingleLine(false);
        input.setMinLines(2);
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, 0);
        box.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Pakai Link Google Maps")
                .setView(box)
                .setPositiveButton("Proses", null)
                .setNegativeButton("Batal", null)
                .create();
        dialog.setOnShowListener(d -> {
            android.widget.Button pos = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            pos.setOnClickListener(v -> {
                String text = input.getText() != null ? input.getText().toString().trim() : "";
                if (text.isEmpty()) {
                    Toast.makeText(this, "Tempel link atau koordinat dulu", Toast.LENGTH_SHORT).show();
                    return;
                }
                resolveMapsLinkForRow(dialog, pos, row, text);
            });
        });
        dialog.show();
    }

    private void resolveMapsLinkForRow(AlertDialog dialog, android.widget.Button pos,
                                        LocationRow row, String text) {
        pos.setEnabled(false);
        pos.setText("Memproses…");
        com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(
                new com.crowja.damiupos.db.SettingsDao(DatabaseHelper.getInstance(this)));
        if (!cfg.isEnrolled()) {
            Toast.makeText(this, "Perangkat belum terhubung ke server.", Toast.LENGTH_LONG).show();
            dialog.dismiss();
            return;
        }
        new Thread(() -> {
            Double lat = null, lng = null;
            String err = null;
            try {
                org.json.JSONObject r = new com.crowja.damiupos.sync.SyncApi(cfg).resolveMapsLink(text);
                lat = r.optDouble("lat", Double.NaN);
                lng = r.optDouble("lng", Double.NaN);
                if (lat.isNaN() || lng.isNaN()) { lat = null; lng = null; err = "Respons server tak berisi koordinat."; }
            } catch (com.crowja.damiupos.sync.SyncApi.SyncException se) {
                try { err = new org.json.JSONObject(se.body).optString("message", null); } catch (Exception ignored) {}
                if (err == null) err = "Gagal memproses link (kode " + se.code + ").";
            } catch (Exception e) {
                err = "Gagal memproses — periksa koneksi internet.";
            }
            final Double fLat = lat, fLng = lng;
            final String fErr = err;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (fLat != null && fLng != null) {
                    row.lat = fLat;
                    row.lng = fLng;
                    updateKoordinatDisplay(row);
                    Toast.makeText(this, "Koordinat terisi dari link Maps", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                } else {
                    Toast.makeText(this, fErr, Toast.LENGTH_LONG).show();
                    pos.setEnabled(true);
                    pos.setText("Proses");
                }
            });
        }).start();
    }

    /** "Hitung Ongkir": jarak tempuh dari titik asal cabang ke koordinat baris ini → tarif tangga
     *  ongkir cabang (server, {@see com.crowja.damiupos.sync.SyncApi#calculateOngkir}). Hanya
     *  menampilkan hasil (jarak + estimasi tarif) untuk membantu keputusan "Wajib Ongkir" —
     *  tak pernah mengubah checkbox-nya sendiri, supaya keputusan tetap di tangan staf. */
    private void hitungOngkirForRow(LocationRow row) {
        if (row.lat == 0 && row.lng == 0) {
            Toast.makeText(this, "Isi koordinat lokasi dulu (GPS / Peta / Link Maps).", Toast.LENGTH_SHORT).show();
            return;
        }
        com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(
                new com.crowja.damiupos.db.SettingsDao(DatabaseHelper.getInstance(this)));
        if (!cfg.isEnrolled()) {
            Toast.makeText(this, "Perangkat belum terhubung ke server.", Toast.LENGTH_LONG).show();
            return;
        }
        row.btnHitungOngkir.setEnabled(false);
        row.tvHitungOngkir.setVisibility(View.VISIBLE);
        row.tvHitungOngkir.setText("Menghitung…");
        final double lat = row.lat, lng = row.lng;
        new Thread(() -> {
            String result = null, err = null;
            try {
                org.json.JSONObject r = new com.crowja.damiupos.sync.SyncApi(cfg).calculateOngkir(lat, lng);
                double km = r.optDouble("km", 0);
                double rate = r.optDouble("rate", 0);
                boolean outOfRange = r.optBoolean("outOfRange", false);
                final double fRate = rate;
                // Sama seperti tombol "Hitung" web: hasilnya langsung mengisi tarif lokasi.
                if (fRate > 0) runOnUiThread(() -> row.etOngkir.setText(String.valueOf(Math.round(fRate))));
                result = String.format(Locale.getDefault(), "%.1f km · Rp %s%s",
                        km, formatRupiah(rate),
                        outOfRange ? " (di luar tangga jarak — konfirmasi ke tim)" : "");
            } catch (com.crowja.damiupos.sync.SyncApi.SyncException se) {
                try { err = new org.json.JSONObject(se.body).optString("message", null); } catch (Exception ignored) {}
                if (err == null) err = "Gagal menghitung ongkir (kode " + se.code + ").";
            } catch (Exception e) {
                err = "Gagal menghitung — periksa koneksi internet.";
            }
            final String fResult = result, fErr = err;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                row.btnHitungOngkir.setEnabled(true);
                row.tvHitungOngkir.setText(fResult != null ? fResult : fErr);
            });
        }).start();
    }

    /** Default Ongkir per Lokasi cabang (tersinkron dari Konfigurasi web; bawaan Rp1.000). */
    private double locationOngkirDefault() {
        return new com.crowja.damiupos.db.SettingsDao(DatabaseHelper.getInstance(this)).getLocationOngkirDefault();
    }

    /** Tarif di kolom "Ongkir/galon" baris ini; null = kosong (belum diatur). */
    private static Double rowOngkir(LocationRow r) {
        String s = r.etOngkir.getText() != null ? r.etOngkir.getText().toString().trim() : "";
        if (s.isEmpty()) return null;
        try { return Double.parseDouble(s); } catch (NumberFormatException e) { return null; }
    }

    private static String formatRupiah(double v) {
        return String.format(Locale.getDefault(), "%,.0f", v).replace(',', '.');
    }

    /**
     * "Lokasi Saat Ini" untuk SATU baris lokasi: tombol ini berperan ganda — mulai
     * pencarian, atau (kalau sedang mencari) membatalkannya. Koordinat baru HANYA
     * di-commit ke baris peluncur setelah akurasi GPS ≤{@link #REQUIRED_ACCURACY_M}
     * meter tercapai (atau user memilih "Pakai Koordinat Ini" saat timeout) — supaya
     * membatalkan pencarian tidak menimpa koordinat pelanggan yang sudah tersimpan (edit).
     */
    private void getLocation(LocationRow row) {
        if (searchingLocation) {
            boolean sameRow = (row == searchRow);
            LocationRow prev = searchRow;
            stopLocationSearch();
            updateKoordinatDisplay(prev);   // kembalikan tampilan ke koordinat ter-commit
            if (sameRow) return;            // tombol yang sama = batal
        }
        searchRow = row;   // baris peluncur — juga dipakai ulang setelah izin diberikan
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQUEST_PERMISSION_LOCATION);
            return;
        }

        if (locationManager == null) {
            locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        }
        if (locationManager == null) {
            Toast.makeText(this, "Location service tidak tersedia", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            Toast.makeText(this, "Aktifkan GPS untuk mendapat koordinat akurat (≤5m)",
                    Toast.LENGTH_LONG).show();
            return;
        }

        startLocationSearch();
    }

    private void startLocationSearch() {
        final LocationRow row = searchRow;
        if (row == null) return;
        searchingLocation = true;
        searchAccuracy = Float.MAX_VALUE;
        row.pb.setVisibility(View.VISIBLE);
        row.btnGps.setText("Batal Mencari");
        row.btnPeta.setEnabled(false);
        row.tvCoord.setText("Mencari lokasi GPS akurat (≤" + (int) REQUIRED_ACCURACY_M + "m)...");

        activeLocationListener = new LocationListener() {
            @Override
            public void onLocationChanged(@NonNull Location location) {
                searchLat = location.getLatitude();
                searchLng = location.getLongitude();
                searchAccuracy = location.getAccuracy();
                row.tvCoord.setText(String.format(Locale.US,
                        "Mencari... %.6f, %.6f (akurasi ±%.0fm, butuh ≤%dm)",
                        searchLat, searchLng, searchAccuracy, (int) REQUIRED_ACCURACY_M));
                if (searchAccuracy <= REQUIRED_ACCURACY_M) {
                    row.lat = searchLat;
                    row.lng = searchLng;
                    stopLocationSearch();
                    updateKoordinatDisplay(row);
                    Toast.makeText(CustomerFormActivity.this,
                            "Koordinat akurat didapat (±" + Math.round(searchAccuracy) + "m)",
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override public void onProviderEnabled(@NonNull String p) {}

            @Override
            public void onProviderDisabled(@NonNull String p) {
                Toast.makeText(CustomerFormActivity.this, "GPS dimatikan", Toast.LENGTH_SHORT).show();
                stopLocationSearch();
                updateKoordinatDisplay(row);
            }
        };

        try {
            locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER, 1000L, 0f, activeLocationListener, getMainLooper());
        } catch (SecurityException e) {
            Toast.makeText(this, "Permission lokasi ditolak", Toast.LENGTH_SHORT).show();
            stopLocationSearch();
            updateKoordinatDisplay(row);
            return;
        }

        locationTimeoutHandler = new android.os.Handler(getMainLooper());
        locationTimeoutRunnable = this::onLocationSearchTimeout;
        locationTimeoutHandler.postDelayed(locationTimeoutRunnable, LOCATION_TIMEOUT_MS);
    }

    /** Setelah {@link #LOCATION_TIMEOUT_MS} tanpa mencapai akurasi target: tawarkan
     *  pakai fix terbaik yang didapat / coba lagi / batal — jangan menunggu tanpa batas. */
    private void onLocationSearchTimeout() {
        if (!searchingLocation) return;
        final LocationRow row = searchRow;
        boolean haveFix = searchAccuracy < Float.MAX_VALUE;
        stopLocationSearch();
        if (row == null) return;

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("Akurasi GPS Belum Tercapai")
                .setMessage(haveFix
                        ? String.format(Locale.US,
                                "Setelah %d detik, akurasi terbaik yang didapat adalah ±%.0fm "
                                        + "(target ≤%dm).\n\nPastikan berada di ruang terbuka untuk hasil "
                                        + "lebih akurat.",
                                LOCATION_TIMEOUT_MS / 1000, searchAccuracy, (int) REQUIRED_ACCURACY_M)
                        : "Tidak berhasil mendapat sinyal GPS. Pastikan berada di ruang terbuka lalu coba lagi.")
                .setNegativeButton("Coba Lagi", (d, w) -> { searchRow = row; startLocationSearch(); });
        if (haveFix) {
            b.setPositiveButton("Pakai Koordinat Ini", (d, w) -> {
                row.lat = searchLat;
                row.lng = searchLng;
                updateKoordinatDisplay(row);
            });
            b.setNeutralButton("Batal", (d, w) -> updateKoordinatDisplay(row));
        } else {
            b.setPositiveButton("Batal", (d, w) -> updateKoordinatDisplay(row));
        }
        b.setCancelable(false).show();
    }

    /** Hentikan listener + timer + reset UI baris yang sedang mencari. Tidak menyentuh
     *  koordinat baris — pemanggil yang memutuskan apakah fix terakhir di-commit atau dibuang. */
    private void stopLocationSearch() {
        searchingLocation = false;
        if (locationManager != null && activeLocationListener != null) {
            try { locationManager.removeUpdates(activeLocationListener); } catch (Exception ignored) {}
        }
        activeLocationListener = null;
        if (locationTimeoutHandler != null && locationTimeoutRunnable != null) {
            locationTimeoutHandler.removeCallbacks(locationTimeoutRunnable);
        }
        if (searchRow != null) {
            searchRow.pb.setVisibility(View.GONE);
            searchRow.btnGps.setText("Lokasi Saat Ini");
            searchRow.btnPeta.setEnabled(true);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopLocationSearch();
        // Pemeriksaan server yang masih jalan digugurkan + dialog tunggu ditutup di sini: tanpa ini
        // putaran layar membocorkan window dan hasil jaringan yang telat menyentuh activity mati.
        pendingServerCheck.cancel();
        dismissServerWaitDialog();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (requestCode == REQUEST_PERMISSION_CAMERA) {
                takePhoto();
            } else if (requestCode == REQUEST_PERMISSION_LOCATION) {
                // Lanjutkan pencarian untuk baris yang meminta izin (masih tersimpan di searchRow).
                if (searchRow != null && locationRows.contains(searchRow)) getLocation(searchRow);
            } else if (requestCode == REQUEST_PERMISSION_CONTACTS) {
                if (pendingContactName != null && pendingContactPhone != null) {
                    writeContact(pendingContactName, pendingContactPhone);
                    pendingContactName = null;
                    pendingContactPhone = null;
                }
            } else if (requestCode == REQUEST_PERMISSION_CAMERA_LOCATION) {
                if (pendingPhotoRow != null && locationRows.contains(pendingPhotoRow)) {
                    takeLocationPhoto(pendingPhotoRow);
                }
            }
        } else {
            if (requestCode == REQUEST_PERMISSION_CONTACTS) {
                Toast.makeText(this, "Izin kontak ditolak, tidak disimpan ke HP",
                        Toast.LENGTH_SHORT).show();
                finish();
            } else {
                explainDeniedPermission(permissions.length > 0 ? permissions[0] : null);
            }
        }
    }

    /**
     * Izin kamera/lokasi ditolak. Bila sudah "Jangan tanya lagi" (dialog sistem tak muncul lagi —
     * sebelumnya hanya toast "Permission ditolak" tanpa jalan keluar), arahkan ke Pengaturan aplikasi.
     */
    private void explainDeniedPermission(@androidx.annotation.Nullable String permission) {
        boolean camera = android.Manifest.permission.CAMERA.equals(permission);
        String what = camera ? "Kamera" : "Lokasi";
        boolean permanent = permission != null && !ActivityCompat.shouldShowRequestPermissionRationale(this, permission);
        if (!permanent) {
            Toast.makeText(this, "Izin " + what + " ditolak", Toast.LENGTH_SHORT).show();
            return;
        }
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Izin " + what + " Dimatikan")
                .setMessage("Izin " + what + " untuk DAMIU POS sudah ditolak permanen, jadi HP tidak akan "
                        + "menanyakannya lagi.\n\nBuka Pengaturan → Izin → " + what + " → pilih \"Izinkan\", "
                        + "lalu kembali ke sini."
                        + (camera ? "\n\nAtau pakai foto dari Galeri." : ""))
                .setPositiveButton("Buka Pengaturan", (d, w) -> {
                    try {
                        startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.fromParts("package", getPackageName(), null)));
                    } catch (Exception e) {
                        Toast.makeText(this, "Buka Pengaturan → Aplikasi → DAMIU POS → Izin", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    /** Dialog pilih reseller rujukan pelanggan (opsional). Simpan sync_uuid reseller terpilih. */
    private void showLinkedResellerPicker() {
        // Dedup salinan lintas-perangkat (nomor sama) → satu reseller per orang di picker.
        java.util.List<Customer> resellers = CustomerDao.dedupeByIdentity(customerDao.getResellers());
        // Kecualikan diri sendiri (reseller tak bisa ditautkan ke reseller lain).
        java.util.List<Customer> pick = new ArrayList<>();
        for (Customer r : resellers) {
            if (editId == -1 || r.getId() != editId) pick.add(r);
        }
        if (pick.isEmpty()) {
            Toast.makeText(this, "Belum ada reseller di cabang ini.", Toast.LENGTH_SHORT).show();
            return;
        }
        final CharSequence[] items = new CharSequence[pick.size() + 1];
        items[0] = "— Tidak ditautkan —";
        for (int i = 0; i < pick.size(); i++) {
            Customer r = pick.get(i);
            String phone = r.getPhone() != null && !r.getPhone().isEmpty() ? "  ·  " + r.getPhone() : "";
            items[i + 1] = r.getName() + phone;
        }
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Tautkan ke Reseller")
                .setItems(items, (d, w) -> {
                    linkedResellerUuid = (w == 0) ? null : customerDao.getSyncUuidById(pick.get(w - 1).getId());
                    updateLinkedResellerLabel();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    /** Tampilkan nama reseller tertaut di tombol (atau "Tidak ditautkan"). */
    private void updateLinkedResellerLabel() {
        if (btnLinkedReseller == null) return;
        String name = null;
        if (linkedResellerUuid != null && !linkedResellerUuid.isEmpty()) {
            long rid = customerDao.getIdBySyncUuid(linkedResellerUuid);
            if (rid > 0) {
                Customer r = customerDao.getById(rid);
                if (r != null) name = r.getName();
            }
        }
        btnLinkedReseller.setText(name != null ? "Reseller: " + name : "Tidak ditautkan — ketuk untuk pilih reseller");
        updateSkipPhotoCoordVisibility();
        applyResellerDefaultPrices(name);
    }

    /**
     * Pelanggan BARU yang tertaut ke reseller: kolom "Harga Air / Galon per Produk" terisi harga dasar
     * khusus reseller itu (diatur di web → Reseller → Harga Dasar Pelanggan Baru). Produk tanpa harga
     * khusus kembali ke harga standar; kolom yang sudah DIKETIK pengguna tak ditimpa. Hanya pendaftaran
     * baru — pelanggan yang diedit memakai harga tersimpannya.
     */
    private void applyResellerDefaultPrices(String resellerName) {
        if (editId != -1 || priceRows.isEmpty()) return;
        java.util.Map<String, Double> map = null;
        if (linkedResellerUuid != null && !linkedResellerUuid.isEmpty()) {
            long rid = customerDao.getIdBySyncUuid(linkedResellerUuid);
            Customer r = rid > 0 ? customerDao.getById(rid) : null;
            if (r != null) map = r.getAffiliatePrices();
        }
        boolean any = false;
        applyingResellerPrices = true;
        try {
            for (PriceRow row : priceRows) {
                if (userEditedPrices.contains(row.et)) continue;
                Double v = map != null ? map.get(row.uuid) : null;
                row.et.setText(fmtPrice(v != null ? v : row.def));
                if (v != null) any = true;
            }
        } finally {
            applyingResellerPrices = false;
        }
        if (any) {
            Toast.makeText(this, "Harga dasar mengikuti reseller" + (resellerName != null ? " " + resellerName : ""), Toast.LENGTH_SHORT).show();
        }
    }

    /** Tampilkan opsi "Lewati wajib foto & koordinat" saat pelanggan ini dijadikan reseller ATAU
     *  ditautkan ke reseller lain; sembunyikan (+reset checked) selain itu. */
    private void updateSkipPhotoCoordVisibility() {
        if (cbDeliveredByAgent != null) {
            boolean linked = (cbReseller == null || !cbReseller.isChecked())
                    && linkedResellerUuid != null && !linkedResellerUuid.isEmpty();
            cbDeliveredByAgent.setVisibility(linked ? View.VISIBLE : View.GONE);
        }
        if (cbSkipPhotoCoordReseller == null) return;
        boolean relevant = (cbReseller != null && cbReseller.isChecked())
                || (linkedResellerUuid != null && !linkedResellerUuid.isEmpty());
        cbSkipPhotoCoordReseller.setVisibility(relevant ? View.VISIBLE : View.GONE);
        if (!relevant) cbSkipPhotoCoordReseller.setChecked(true);   // reset default utk lain kali muncul
    }

    /** Kumpulan nomor yang SUDAH lolos cek "pemegang aktif" di server (atau server tak bisa
     *  menjawab) — supaya save() lanjutan tak bertanya ulang untuk set nomor yang sama. */
    private String serverPhoneCheckedKey = null;

    /** Kumpulan nomor yang SUDAH lolos cek pemegang aktif LOKAL — save() masuk-ulang setelah tiap
     *  langkah async (server, terhapus, WA) tak memindai tabel pelanggan lagi untuk set yang sama.
     *  Dikosongkan saat ada pemblokiran/pembatalan, jadi percobaan simpan berikutnya memeriksa ulang. */
    private String localPhoneCheckedKey = null;

    /** Status satu pemeriksaan server yang menggantung (dialog "Memeriksa nomor di server…"). */
    private final com.crowja.damiupos.util.PendingServerCheck pendingServerCheck =
            new com.crowja.damiupos.util.PendingServerCheck();
    private androidx.appcompat.app.AlertDialog serverWaitDialog = null;

    /**
     * Tampilkan dialog tunggu server yang BISA DIBATALKAN (Back / ketuk di luar) dan matikan tombol
     * Simpan. Batal = menggugurkan percobaan simpan ini: tombol dinyalakan lagi, hasil jaringan yang
     * telat diabaikan, dan TIDAK PERNAH menyimpan diam-diam (staf mengetuk Simpan lagi bila mau).
     *
     * @return token untuk {@link #finishServerWait(int)}
     */
    private int beginServerWait() {
        final int token = pendingServerCheck.begin();
        final View btnSimpan = findViewById(R.id.btnSimpan);
        if (btnSimpan != null) btnSimpan.setEnabled(false);
        serverWaitDialog = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setMessage("Memeriksa nomor di server…")
                .setCancelable(true)
                .setOnCancelListener(d -> {
                    if (!pendingServerCheck.cancel()) return;
                    serverWaitDialog = null;
                    localPhoneCheckedKey = null;
                    if (btnSimpan != null) btnSimpan.setEnabled(true);
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, "Pemeriksaan dibatalkan — data belum disimpan.",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .create();
        serverWaitDialog.show();
        return token;
    }

    /**
     * Hasil jaringan tiba di UI thread. True = proses hasilnya (token masih berlaku, belum
     * dibatalkan, activity hidup); dialog sudah ditutup dan Simpan dinyalakan lagi. False = abaikan
     * sama sekali (dibatalkan / activity sudah dihancurkan) tanpa menyentuh view.
     */
    private boolean finishServerWait(int token) {
        if (!pendingServerCheck.complete(token)) return false;
        dismissServerWaitDialog();
        if (isFinishing() || isDestroyed()) return false;
        View btnSimpan = findViewById(R.id.btnSimpan);
        if (btnSimpan != null) btnSimpan.setEnabled(true);
        return true;
    }

    private void dismissServerWaitDialog() {
        androidx.appcompat.app.AlertDialog d = serverWaitDialog;
        serverWaitDialog = null;
        if (d != null) {
            try { d.dismiss(); } catch (Exception ignored) {}   // dismiss() tak memicu OnCancelListener
        }
    }

    /**
     * Tanya server ({@code POST /api/customers/phone-check}) apakah nomor yang akan ditambah/diubah sudah
     * dipegang pelanggan aktif lain di cabang ini, lalu lanjutkan save(). Berjalan DI LUAR main thread
     * dengan batas {@link com.crowja.damiupos.sync.SyncApi#PHONE_CHECK_TIMEOUT_SEC} detik; tombol Simpan
     * dimatikan selama menunggu dan dinyalakan lagi apa pun hasilnya (selesai ATAU dibatalkan staf —
     * lihat {@link #beginServerWait}). Bentrok → dialog pemblokir dengan nama pemegang. Belum
     * provisioning / offline / timeout / respons non-2xx → LANJUT (cek lokal sudah jalan; input lapangan
     * tak boleh terkunci jaringan — backstop-nya bendera server saat sinkron).
     */
    private void runServerPhoneCheckThenSave(java.util.List<String> toCheck, String key) {
        com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(
                new com.crowja.damiupos.db.SettingsDao(DatabaseHelper.getInstance(this)));
        if (!cfg.isEnrolled()) {
            serverPhoneCheckedKey = key;
            save();
            return;
        }
        final int token = beginServerWait();
        // Dibaca di main thread (DB lokal kecil) — thread jaringan tak menyentuh DAO.
        final String excludeUuid = editId != -1 ? customerDao.getSyncUuidById(editId) : null;
        final java.util.List<String> numbers = new java.util.ArrayList<>(toCheck);
        new Thread(() -> {
            com.crowja.damiupos.util.PhoneConflictPolicy.ServerResult res;
            try {
                res = new com.crowja.damiupos.sync.SyncApi(cfg).customerPhoneCheck(numbers, excludeUuid);
            } catch (Exception e) {
                res = com.crowja.damiupos.util.PhoneConflictPolicy.unavailable();   // offline/timeout/non-2xx
            }
            final com.crowja.damiupos.util.PhoneConflictPolicy.ServerResult fr = res;
            runOnUiThread(() -> {
                if (!finishServerWait(token)) return;   // dibatalkan / activity dihancurkan → abaikan
                if (fr.verdict == com.crowja.damiupos.util.PhoneConflictPolicy.Verdict.BLOCKED) {
                    localPhoneCheckedKey = null;
                    showDuplicateBlockedDialog(fr.first());
                    return;
                }
                serverPhoneCheckedKey = key;   // FREE atau UNAVAILABLE → lanjut alur simpan normal
                save();
            });
        }).start();
    }

    /** Nomor yang SUDAH lolos cek pelanggan-terhapus di server — supaya save() lanjutan
     *  (dipanggil ulang setelah cek async) tidak berputar memeriksa nomor yang sama lagi. */
    private String deletedCheckedPhone = null;

    /**
     * Popup ❗ pemblokir penambahan pelanggan duplikat. {@code deleted}=true → nomor milik
     * pelanggan yang sudah DIHAPUS dari dashboard (tidak boleh didaftarkan ulang dari HP;
     * pulihkan lewat menu Pelanggan Terhapus di web bila memang diperlukan).
     */
    /** Pemblokir untuk pemegang AKTIF (lokal atau server) — teks dari {@link
     *  com.crowja.damiupos.util.PhoneConflictPolicy#blockedMessage} (beda kalimat untuk Edit vs Tambah,
     *  dan menyebut bila bentrokan tercatat di server). */
    private void showDuplicateBlockedDialog(com.crowja.damiupos.util.PhoneConflictPolicy.Conflict c) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setTitle("⚠️ Pelanggan Sudah Ada")
                .setMessage(com.crowja.damiupos.util.PhoneConflictPolicy.blockedMessage(c, editId != -1))
                .setPositiveButton("MENGERTI", null)
                .show();
    }

    private void showDuplicateBlockedDialog(String existingName, String phone, boolean deleted) {
        String msg = deleted
                ? "Nomor " + phone + " pernah terdaftar sebagai pelanggan yang sudah DIHAPUS " +
                  "dari dashboard.\n\nPenambahan diblokir. Bila pelanggan ini memang harus " +
                  "kembali, pulihkan dari menu \"Pelanggan Terhapus\" di dashboard web."
                : "Nomor " + phone + " sudah terdaftar atas nama:\n\n• "
                  + (existingName != null ? existingName : "(tanpa nama)")
                  + "\n\nPenambahan diblokir — gunakan pelanggan yang sudah ada "
                  + "(cari di daftar Pelanggan), atau perbaiki nomornya bila memang orang berbeda.";
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setTitle("⚠️ Pelanggan Sudah Ada")
                .setMessage(msg)
                .setPositiveButton("MENGERTI", null)
                .show();
    }

    /**
     * Cek ke server apakah nomor ini milik pelanggan yang sudah DIHAPUS di dashboard
     * (endpoint {@code /api/customers/deleted-check} — kanonik +62/62/0, branch-scoped),
     * lalu lanjutkan save() bila lolos. Best-effort: belum provisioning / offline / server
     * error → LANJUT simpan (input lapangan tak boleh terblokir jaringan); duplikat aktif
     * sudah tertangkap oleh cek lokal di atasnya.
     */
    /** Cek server apakah SALAH SATU nomor pelanggan cocok tombstone pelanggan terhapus (semua nomor
     *  dikirim; server mencocokkan phones[]). Key gabungan → re-entry save() tak loop. */
    private void runDeletedCheckThenSave(java.util.List<String> phones) {
        String key = android.text.TextUtils.join(",", phones);
        com.crowja.damiupos.db.SettingsDao sd =
                new com.crowja.damiupos.db.SettingsDao(DatabaseHelper.getInstance(this));
        com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(sd);
        if (!cfg.isEnrolled()) {
            deletedCheckedPhone = key;
            save();
            return;
        }
        final int token = beginServerWait();   // dialog yang sama, juga bisa dibatalkan
        new Thread(() -> {
            boolean deleted = false;
            try {
                org.json.JSONArray arr = new org.json.JSONArray();
                for (String p : phones) arr.put(p);
                org.json.JSONObject r = new com.crowja.damiupos.sync.SyncApi(cfg)
                        .customersDeletedCheck(arr);
                org.json.JSONArray del = r.optJSONArray("deleted");
                deleted = del != null && del.length() > 0;
            } catch (Exception ignored) {
                // Offline/timeout → tidak bisa cek; jangan blokir akuisisi di lapangan.
            }
            boolean fDeleted = deleted;
            runOnUiThread(() -> {
                if (!finishServerWait(token)) return;   // dibatalkan / activity dihancurkan → abaikan
                if (fDeleted) {
                    showDuplicateBlockedDialog(null, phones.isEmpty() ? "" : phones.get(0), true);
                } else {
                    deletedCheckedPhone = key;
                    save();   // lanjut alur simpan normal — semua nomor sudah lolos
                }
            });
        }).start();
    }

    private void save() {
        String nama = etNama.getText() != null ? etNama.getText().toString().trim() : "";
        String telepon = etTelepon.getText() != null ? etTelepon.getText().toString().trim() : "";
        // Normalisasi nomor utama ke format lokal 08XXXX SEBELUM validasi & simpan (mis. "+62 812…",
        // "812…", "62812…" → "0812…"). Nomor kosong tetap dibiarkan kosong. Sinkron dgn PhoneUtils web.
        telepon = com.crowja.damiupos.util.PhoneUtils.toLocal08(telepon);
        String alamat = etAlamat.getText() != null ? etAlamat.getText().toString().trim() : "";

        if (nama.isEmpty()) {
            etNama.setError("Nama wajib diisi");
            etNama.requestFocus();
            return;
        }

        // Nama lokasi wajib UNIK per pelanggan (agen WA & pesanan memilih lokasi lewat NAMA — dua
        // "Kediaman" membuat lokasi kedua tak bisa dipilih) — memblokir kembaran yang DIKETIK staf
        // (data lama yang terlanjur kembar sudah terbaca unik dari DAO, jadi tak pernah terblokir di
        // sini; cermin form web). Dicek SEBELUM cek nomor ke server supaya staf tak menunggu jaringan
        // untuk form yang toh ditolak.
        if (!refreshLocationNameErrors(true)) {
            Toast.makeText(this, "Ada nama lokasi yang kembar — beri nama lain pada lokasi yang ditandai.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        // Harga khusus lokasi di baris TANPA koordinat akan terbuang diam-diam → tolak dulu.
        if (!checkLocationPricesHaveCoordinates()) return;

        // Guard FORMAT nomor telp untuk pelanggan BARU: harus diawali 08, hanya angka, 9–13 digit.
        // (Kosong tetap diperbolehkan = pelanggan tanpa nomor.) Edit tak dipagari agar nomor lama
        // berformat lain — mis. "+62…" hasil sinkron — tak menghalangi simpan.
        if (editId == -1 && !telepon.isEmpty()
                && !telepon.equals(waPrefillPhone)   // nomor WA asli (mis. non-08) dikecualikan
                && (!telepon.matches("\\d{9,13}") || !telepon.startsWith("08"))) {
            etTelepon.setError("Nomor HP harus diawali 08, hanya angka, dan 9–13 digit");
            etTelepon.requestFocus();
            return;
        }

        // Guard anti-duplikat: dibandingkan secara KANONIK, mencakup SEMUA nomor (utama + tambahan) —
        // nomor kedua pun tak boleh bentrok dengan pelanggan lain (kalau bentrok, satu nomor akan
        // me-resolve ke DUA pelanggan → ambiguitas identitas yang dicegah fitur ini). "0812…" ≡
        // "+62 812…" ≡ "62812…" ≡ "0062 812…" dianggap sama.
        // Pelanggan BARU: semua nomor. EDIT: hanya nomor yang BARU/BERUBAH vs yang tersimpan
        // (dirinya sendiri dikecualikan) — pelanggan lama yang sudah terlanjur berbagi nomor tetap
        // bisa disunting alamat/fotonya tanpa dipaksa membereskan nomor dulu.
        java.util.List<String> allPhones = collectPhones(telepon);
        java.util.List<String> beforePhones = null;
        if (editId != -1) {
            Customer stored = customerDao.getById(editId);
            beforePhones = stored != null ? stored.getPhonesOrDefault() : null;
        }
        java.util.List<String> toCheck = com.crowja.damiupos.util.PhoneConflictPolicy
                .numbersToCheck(beforePhones, allPhones, editId == -1);
        if (!toCheck.isEmpty()) {
            // 1) Duplikat AKTIF di database lokal (pelanggan branch-wide, semua salinan perangkat).
            //    Juga menangkap pelanggan buatan HP ini yang belum sempat terkirim. SATU lintasan
            //    tabel untuk semua nomor (findByPhonesCanonical), dan hasil "lolos"-nya diingat per
            //    set nomor supaya save() masuk-ulang (server → terhapus → WA) tak memindai lagi.
            //    Tetap di UI thread: sekali per percobaan simpan, hanya kolom ringan — bukan
            //    pemindaian per nomor per putaran seperti sebelumnya.
            String checkKey = android.text.TextUtils.join(",", toCheck);
            if (!checkKey.equals(localPhoneCheckedKey)) {
                java.util.Map<String, Customer> localHits = customerDao.findByPhonesCanonical(toCheck, editId);
                for (String p : toCheck) {
                    Customer dup = localHits.get(p);
                    if (dup != null) {
                        showDuplicateBlockedDialog(new com.crowja.damiupos.util.PhoneConflictPolicy.Conflict(
                                p, "", dup.getName(), "", dup.getPhone(), "", false));
                        return;
                    }
                }
                localPhoneCheckedKey = checkKey;
            }
            // 2) Tanya SERVER sebelum menyimpan (salinan lokal bisa basi/offline; dua HP bisa
            //    mendaftarkan nomor sama dalam jeda sinkron). Gagal/timeout → lanjut (best-effort).
            if (!checkKey.equals(serverPhoneCheckedKey)) {
                runServerPhoneCheckThenSave(toCheck, checkKey);
                return;
            }
        }
        if (editId == -1 && !allPhones.isEmpty()) {
            // 3) Pelanggan TERHAPUS di dashboard (tombstone) → tanya server (semua nomor), lalu lanjut.
            String phonesKey = android.text.TextUtils.join(",", allPhones);
            if (!phonesKey.equals(deletedCheckedPhone)) {
                runDeletedCheckThenSave(allPhones);
                return;
            }
        }
        // Validasi nomor WhatsApp lewat FREZ WA Bridge SEBELUM menyimpan — save() dipanggil ulang
        // setelah cek selesai (atau langsung lanjut bila Bridge tak bisa menjawab / offline). Sengaja
        // SETELAH cek duplikat: tak ada gunanya menanyai WhatsApp untuk nomor yang akan diblokir.
        if (maybeWaPrecheck(allPhones)) return;

        // Lokasi (multi): baris tanpa koordinat dilewati; entri PERTAMA = lokasi utama.
        java.util.List<Customer.Location> locs = collectLocations();
        Customer.Location primary = locs.isEmpty() ? null : locs.get(0);

        // Marketing & operator (staf/SPV) wajib melengkapi FOTO RUMAH + KOORDINAT saat input pelanggan
        // BARU (akuisisi harus terverifikasi lokasi & foto). Pelanggan lama (edit) tidak diblokir agar
        // tak menyulitkan koreksi. Koordinat yang dicek = lokasi UTAMA (baris pertama ber-koordinat).
        // Pelanggan reseller/terafiliasi: opsi "Lewati wajib foto & koordinat" (tampil hanya saat
        // relevan — lihat updateSkipPhotoCoordVisibility) membebaskan dari kewajiban ini, mengikuti
        // permintaan user bahwa pelanggan terafiliasi reseller tak perlu diverifikasi lokasi fisik.
        boolean skipForReseller = cbSkipPhotoCoordReseller != null
                && cbSkipPhotoCoordReseller.getVisibility() == View.VISIBLE
                && cbSkipPhotoCoordReseller.isChecked();
        if (requirePhotoCoord && editId == -1 && !skipForReseller) {
            boolean hasPhoto = currentPhotoPath != null && !currentPhotoPath.isEmpty()
                    && new File(currentPhotoPath).exists();
            // Kartu Foto Rumah disembunyikan — foto kini diambil per lokasi (Lokasi Pelanggan).
            for (LocationRow r : locationRows) {
                if (!r.photos.isEmpty()) { hasPhoto = true; break; }
            }
            boolean hasCoord = primary != null;
            if (!hasPhoto || !hasCoord) {
                String pesan = !hasPhoto && !hasCoord ? "Wajib ambil FOTO LOKASI dan KOORDINAT pelanggan baru."
                        : (!hasPhoto ? "Wajib ambil FOTO LOKASI pelanggan baru." : "Wajib ambil KOORDINAT pelanggan baru.");
                Toast.makeText(this, pesan, Toast.LENGTH_LONG).show();
                return;
            }
        }

        // Jaga-jaga: path menggantung ke file kosong/hilang (mis. kamera batal, process death)
        // → anggap foto TIDAK berubah, jangan sampai menimpa/menghapus foto lama.
        if (currentPhotoPath != null && !currentPhotoPath.equals(originalPhotoPath)) {
            File cf = new File(currentPhotoPath);
            if (!cf.exists() || cf.length() == 0) currentPhotoPath = originalPhotoPath;
        }

        // Foto baru/diganti → kompres ke 720p (sisi panjang ≤1280, JPEG) SEBELUM disimpan,
        // supaya file yang diunggah ke web kecil & cepat (kamera 12MP ≈ 5–8 MB → ~200 KB).
        if (currentPhotoPath != null && !currentPhotoPath.equals(originalPhotoPath)) {
            compressPhotoTo720p(currentPhotoPath);
        }

        Customer customer = new Customer(nama, telepon, alamat);
        // Baris tersimpan (mode edit): form membangun Customer BARU, jadi nilai yang tak ada kolomnya
        // di form harus disalin dari sini supaya simpan tak diam-diam mengosongkannya.
        Customer existingC = editId != -1 ? customerDao.getById(editId) : null;
        String catatanOrder = etCatatanOrder.getText() != null ? etCatatanOrder.getText().toString().trim() : "";
        customer.setOrderNote(catatanOrder.isEmpty() ? null : catatanOrder);
        // Multi-nomor: nomor utama (etTelepon) + nomor tambahan. DAO (putPhones) mencerminkan
        // phone = phones[0]. Daftar disimpan supaya nomor kedua ikut tersinkron ke web & HP lain.
        customer.setPhones(collectPhones(telepon));
        customer.setPhotoPath(currentPhotoPath);
        customer.setCreatedAt(selectedCreatedAt);
        // Multi-lokasi + mirror kompatibilitas: entri pertama → latitude/longitude/wajib_ongkir
        // legacy (DAO menerapkan mirror yang sama saat menulis kolom; hapus semua lokasi → 0/false).
        customer.setLocations(locs);
        customer.setLatitude(primary != null ? primary.lat : 0);
        customer.setLongitude(primary != null ? primary.lng : 0);
        // Wajib Ongkir = aturan per-PELANGGAN, tak boleh hilang hanya karena belum ada koordinat:
        // collectLocations membuang baris tanpa koordinat, jadi kalau pelanggan belum dipetakan,
        // ambil centang wajib dari baris apa pun (form transaksi memakai scalar ini saat tanpa lokasi).
        boolean wajib = primary != null && primary.wajibOngkir;
        if (primary == null) {
            for (LocationRow r : locationRows) {
                if (r.cbWajib != null && r.cbWajib.isChecked()) { wajib = true; break; }
            }
        }
        customer.setWajibOngkir(wajib);

        // Reseller: kalau dicentang & belum pernah jadi reseller → set since=now.
        // Kalau sudah pernah (edit), pertahankan tanggal lama supaya komisi
        // historis tidak berubah.
        boolean isReseller = cbReseller != null && cbReseller.isChecked();
        customer.setReseller(isReseller);
        // Tautan reseller: reseller sendiri tak boleh ditautkan ke reseller lain (afiliasi = dirinya).
        customer.setLinkedResellerUuid(isReseller ? null : linkedResellerUuid);
        // Hanya ditulis bila dicentang, atau sebelumnya memang punya nilai — null = "tak diketahui", tak ikut dikirim.
        boolean handled = cbDeliveredByAgent != null && cbDeliveredByAgent.isChecked()
                && !isReseller && linkedResellerUuid != null && !linkedResellerUuid.isEmpty();
        // Pembandingnya baris TERSIMPAN (customer di atas baru dibuat, getter-nya selalu null):
        // tanpa itu centang yang dilepas tak pernah tertulis dan pelanggan tetap "diantar agen".
        boolean hadDeliveredByAgent = existingC != null && existingC.getDeliveredByAgent() != null;
        if (handled || hadDeliveredByAgent) customer.setDeliveredByAgent(handled);
        // Komisi-ke-harga hanya berlaku kalau pelanggan reseller.
        customer.setKomisiAddToPrice(isReseller
                && cbKomisiAddToPrice != null && cbKomisiAddToPrice.isChecked());
        if (isReseller) {
            customer.setResellerSince(
                    existingResellerSince != null && !existingResellerSince.isEmpty()
                            ? existingResellerSince
                            : dbDateFmt.format(new Date()));
        } else {
            customer.setResellerSince(existingResellerSince); // simpan utk histori
        }
        // Harga khusus per produk: kumpulkan input → Map (kosong → null = ikut harga produk standar).
        customer.setProductPrices(keepUnlistedPrices(collectProductPrices(), existingC));

        if (editId != -1) {
            customer.setId(editId);
            // Penugasan perangkat (override) diatur dari web (web-authoritative, di-skip saat push).
            // Form HP tak menyuntingnya, jadi salin nilai lama supaya update tak mengosongkannya
            // secara lokal (jadi transaksi memakai default yang benar sampai pull berikutnya).
            if (existingC != null) {
                customer.setAssignedDeviceUuid(existingC.getAssignedDeviceUuid());
            }
            customerDao.update(customer);
            // Nomor BARU/BERUBAH → cek ke WhatsApp di latar belakang; tandai bermasalah bila mati.
            scheduleWaCheck(editId, newPhonesSince(existingC, allPhones));
            // Photo changed → clear the stale server URL so the new file re-uploads
            // (MediaUploader runs before push, so the dashboard URL stays current).
            if (currentPhotoPath != null && !currentPhotoPath.equals(originalPhotoPath)) {
                customerDao.clearPhotoUrl(editId);
                // Foto lama tak lagi direferensikan — hapus supaya storage HP depot
                // (24/7) tidak membengkak oleh file 5–8 MB yang yatim.
                if (originalPhotoPath != null) {
                    try { new File(originalPhotoPath).delete(); } catch (Exception ignored) {}
                }
            }
            // Kirim segera ke web (unggah foto + push baris) tanpa menunggu worker 15-menit.
            com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
            Toast.makeText(this, "Pelanggan berhasil diupdate", Toast.LENGTH_SHORT).show();
            finish();
        } else {
            lastInsertedId = customerDao.insert(customer);
            // Pelanggan baru → semua nomornya dicek ke WhatsApp di latar belakang.
            scheduleWaCheck(lastInsertedId, allPhones);
            // Kirim segera ke web (unggah foto + push baris) tanpa menunggu worker 15-menit.
            com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
            // Caller (mis. TransactionActivity) bisa langsung auto-pick
            // pelanggan yang baru dibuat tanpa harus search ulang.
            if (lastInsertedId > 0) {
                setResult(RESULT_OK, new Intent()
                        .putExtra(EXTRA_NEW_CUSTOMER_ID, lastInsertedId));
            }
            // Alur "Input Promosi Galon": lanjut ke Transaksi Baru mode Promosi untuk pelanggan baru.
            if (getIntent().getBooleanExtra(EXTRA_PROMOSI_FLOW, false) && lastInsertedId > 0) {
                Toast.makeText(this, "Pelanggan baru disimpan — lanjut input galon", Toast.LENGTH_SHORT).show();
                startActivity(new Intent(this, TransactionActivity.class)
                        .putExtra(TransactionActivity.EXTRA_PROMOSI, true)
                        .putExtra(TransactionActivity.EXTRA_PROMOSI_CUSTOMER_ID, lastInsertedId));
                finish();
                return;
            }
            Toast.makeText(this, "Pelanggan berhasil ditambahkan", Toast.LENGTH_SHORT).show();
            // Auto-save to phone contacts (new customers only, with phone number)
            if (!telepon.isEmpty()) {
                saveToContacts(nama, telepon);
                // finish() handled inside contact-save flow
            } else {
                finish();
            }
        }
    }

    /**
     * Kompres foto rumah in-place ke 720p (sisi panjang ≤1280, JPEG q85). Rotasi EXIF
     * ikut di-bake sehingga foto tampil tegak di web. Gagal → file asli dibiarkan;
     * MediaUploader tetap men-downscale saat unggah, jadi foto tidak pernah hilang.
     */
    private void compressPhotoTo720p(String path) {
        try {
            File src = new File(path);
            if (!src.exists() || src.length() == 0) return;
            File tmp = new File(src.getParentFile(), src.getName() + ".720");
            if (com.crowja.damiupos.util.BitmapUtils.compressForUpload(path, tmp, 1280, 85)
                    && tmp.length() > 0) {
                // rename() POSIX mengganti tujuan secara atomik; fallback delete+rename.
                boolean replaced = tmp.renameTo(src) || (src.delete() && tmp.renameTo(src));
                // Buang tmp HANYA kalau file asli masih ada — kalau asli sudah terlanjur
                // terhapus dan rename gagal, tmp adalah satu-satunya salinan foto.
                if (!replaced && src.exists()) tmp.delete();
            } else {
                tmp.delete();
            }
        } catch (Throwable ignored) {
            // Kompresi hanya optimasi — jangan pernah menggagalkan simpan pelanggan.
        }
    }

    /** Bangun satu baris input harga untuk SETIAP produk. Prefill: edit → harga khusus tersimpan
     *  (produk tanpa override dibiarkan kosong = ikut standar); pelanggan baru → harga standar. */
    private void buildProductPriceRows(Customer existing) {
        if (llHargaProduk == null) return;
        llHargaProduk.removeAllViews();
        priceRows.clear();
        java.util.List<com.crowja.damiupos.model.Product> products = formProducts();
        java.util.Map<String, Double> overrides = existing != null ? existing.getProductPrices() : null;
        for (com.crowja.damiupos.model.Product p : products) {
            if (p.getUuid() == null || p.getUuid().isEmpty()) continue;   // butuh uuid sebagai kunci sync
            View row = android.view.LayoutInflater.from(this)
                    .inflate(R.layout.item_customer_product_price, llHargaProduk, false);
            ((TextView) row.findViewById(R.id.tvProdukNama)).setText(p.getName());
            TextInputEditText et = row.findViewById(R.id.etProdukHarga);
            Double ov = overrides != null ? overrides.get(p.getUuid()) : null;
            // SELALU tampilkan harga EFEKTIF (override khusus pelanggan, atau harga standar) — baik
            // saat tambah maupun EDIT — supaya field tidak terlihat kosong. Nilai yang sama dengan
            // harga standar TIDAK disimpan sebagai override (lihat collectProductPrices), jadi
            // pelanggan tanpa penyesuaian tetap ikut harga standar (tak "beku" saat form dibuka).
            et.setText(fmtPrice(ov != null ? ov : p.getHargaJual()));
            // Petunjuk kolom harga per LOKASI = harga pelanggan ini → ikut berubah saat diketik.
            et.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void afterTextChanged(android.text.Editable s) {
                    if (!applyingResellerPrices) userEditedPrices.add(et);
                    refreshAllLocationPriceHints();
                }
            });
            llHargaProduk.addView(row);
            priceRows.add(new PriceRow(p.getUuid(), et, p.getHargaJual()));
        }
        // ID etProdukHarga sama di tiap baris → dengan ≥2 produk, pemulihan state Android (rotasi,
        // proses mati) menimpakan isi kolom TERAKHIR ke semua kolom. Isinya dibangun ulang dari DB di
        // onCreate, jadi cukup matikan pemulihannya (satu produk = aman, ketikan tetap selamat).
        if (priceRows.size() > 1) for (PriceRow r : priceRows) r.et.setSaveEnabled(false);
        refreshAllLocationPriceHints();
    }

    /** Katalog produk form (sekali baca DB) — dipakai baris Harga Khusus pelanggan & harga per lokasi. */
    private java.util.List<com.crowja.damiupos.model.Product> productsCache;

    private java.util.List<com.crowja.damiupos.model.Product> formProducts() {
        if (productsCache == null) {
            productsCache = new com.crowja.damiupos.db.ProductDao(DatabaseHelper.getInstance(this)).getAll();
            if (productsCache == null) productsCache = new ArrayList<>();
        }
        return productsCache;
    }

    /** Kumpulkan harga per produk dari input → Map { uuid: harga }. Kosong → null (ikut standar). */
    private java.util.Map<String, Double> collectProductPrices() {
        java.util.Map<String, Double> map = new java.util.HashMap<>();
        for (PriceRow r : priceRows) {
            // Kosong / tak valid = ikut harga standar. Pemisah ribuan ("15.000") dibaca ribuan —
            // pengurai yang sama dengan petunjuk kolom harga lokasi (parsePrice).
            Double v = parsePriceField(r.et);
            if (v == null) continue;
            // Hanya simpan sebagai override kalau BEDA dari harga standar. Nilai = standar
            // (mis. field ter-prefill dan tidak diubah) dianggap "ikut standar" → tidak
            // membekukan harga pelanggan pada nilai default saat form kebetulan dibuka+disimpan.
            if (Math.abs(v - r.def) > 0.001) map.put(r.uuid, v);
        }
        return map.isEmpty() ? null : map;
    }

    /** Harga khusus yang produknya tak punya baris di form (produk belum tersinkron ke HP ini)
     *  dibawa apa adanya: form hanya boleh mengubah harga yang benar-benar ditampilkannya. */
    private java.util.Map<String, Double> keepUnlistedPrices(java.util.Map<String, Double> typed, Customer existing) {
        java.util.Map<String, Double> saved = existing != null ? existing.getProductPrices() : null;
        if (saved == null || saved.isEmpty()) return typed;
        java.util.Set<String> listed = new java.util.HashSet<>();
        for (PriceRow r : priceRows) listed.add(r.uuid);
        java.util.Map<String, Double> out = typed;
        for (java.util.Map.Entry<String, Double> e : saved.entrySet()) {
            if (e.getKey() == null || e.getValue() == null || listed.contains(e.getKey())) continue;
            if (out == null) out = new java.util.HashMap<>();
            out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    /** Tampilkan harga tanpa ".0" untuk nilai bulat. */
    private static String fmtPrice(double v) {
        if (v == Math.floor(v) && !Double.isInfinite(v)) return String.valueOf((long) v);
        return String.valueOf(v);
    }

    private void saveToContacts(String name, String phone) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) {
            pendingContactName = name;
            pendingContactPhone = phone;
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.WRITE_CONTACTS},
                    REQUEST_PERMISSION_CONTACTS);
            return;
        }
        writeContact(name, phone);
    }

    /**
     * Simpan ke kontak HP lewat {@link com.crowja.damiupos.wa.WaContactEnsure} — SATU implementasi
     * yang sama dipakai penyimpanan otomatis saat transaksi dibuat, jadi keduanya tak bisa
     * menyimpang. Bonusnya: helper itu memakai PhoneLookup, sehingga nomor yang SUDAH ada tidak
     * lagi digandakan (versi lama di sini selalu menyisipkan baris baru).
     */
    private void writeContact(String name, String phone) {
        boolean ok = com.crowja.damiupos.wa.WaContactEnsure.ensure(this, name, phone);
        Toast.makeText(this, ok ? "Disimpan ke kontak HP" : "Gagal simpan ke kontak",
                ok ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
        finish();
    }
}
