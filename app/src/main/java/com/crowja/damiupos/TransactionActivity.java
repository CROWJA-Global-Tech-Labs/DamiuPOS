package com.crowja.damiupos;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.crowja.damiupos.adapter.CustomerAdapter;
import com.crowja.damiupos.checkout.CheckoutConstants;
import com.crowja.damiupos.checkout.CheckoutPart;
import com.crowja.damiupos.checkout.CheckoutSplitSheet;
import com.crowja.damiupos.db.CustomerDao;
import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.ProductDao;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.db.TransactionDao;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.util.PickupLocationLogic;
import com.crowja.damiupos.util.SaleOptionsSummary;
import com.crowja.damiupos.paywall.PaywallDialogFragment;
import com.crowja.damiupos.model.Customer;
import com.crowja.damiupos.model.Product;
import com.crowja.damiupos.model.Transaction;
import com.crowja.damiupos.model.TransactionItem;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TransactionActivity extends AppCompatActivity {

    /** Form ringkas (activity_transaction_compact: opsi jarang dilipat, total + Simpan menempel di bawah),
     *  setelan HP ini, bawaan MATI. Menu titik tiga. Hitungan & penyimpanan sama untuk kedua tampilan. */
    public static final String K_NEW_SALE_UI = "transaction_new_ui";
    private boolean newSaleUi = false;
    /** Bagian "Opsi lain" form ringkas; null di tampilan lama. */
    private View boxSaleOptions, ivSaleOptions;
    private TextView tvSaleOptionsSummary, tvSaleHeld;
    private LinearLayout boxSaleBottle;
    /** onCreate sudah mengisi semua view & nilai awal, jadi ringkasan boleh dihitung. */
    private boolean saleFormReady = false;
    /** Isi form sesaat setelah dibuka, pembanding "sudah diisi?" saat ganti tampilan. */
    private String saleFormInitial = "";

    /** Intent extra: ParsedOrder JSON (dari OrderInbox). Kalau di-set,
     *  items hasil parser di-prefill ke form transaksi. */
    public static final String EXTRA_INBOX_PARSED_JSON = "inbox_parsed_json";

    /** Intent extra: id baris OrderInbox (Pesanan Terjadwal) sumber transaksi ini. Bila di-set,
     *  inbox ditandai SELESAI (APPROVED) TEPAT saat transaksi JUAL benar-benar tersimpan — jadi
     *  flag selesai mencerminkan "sudah dibuatkan transaksi", bukan sekadar tombol ditekan. */
    public static final String EXTRA_INBOX_ID = "inbox_id";
    /** Pesanan dari wizard Bereskan Masalah: staf tidak di rumah pelanggan, jadi foto & koordinatnya menyusul saat diantar. */
    public static final String EXTRA_DATA_LATER = "customer_data_later";

    /** Intent extra: nama pengirim WA dari OrderInbox. Kalau customer_id
     *  tidak di-set tapi sender_name ada → auto-open customer picker.
     *  Juga di-propagate ke ReceiptActivity supaya share dialog bisa
     *  lookup contacts dgn nama WA (yg mungkin beda dari nama DB). */
    public static final String EXTRA_INBOX_SENDER_NAME = "inbox_sender_name";

    /** Intent extra: nomor pengirim WA dari OrderInbox (yg sudah di-correct
     *  user di confirm-dialog Balas, kalau ada). Override DB customer phone. */
    public static final String EXTRA_INBOX_SENDER_PHONE = "inbox_sender_phone";

    /** Intent extra: id reseller yang langsung di-set sebagai reseller afiliasi
     *  (caller: Detail Reseller → "Buat Transaksi Baru"). */
    public static final String EXTRA_RESELLER_ID = "preset_reseller_id";

    /** Mode "Pencairan Komisi": reuse layar Transaksi Baru sebagai form payout.
     *  Caller: Detail Reseller → "Cairkan Komisi". */
    public static final String EXTRA_KOMISI_PAYOUT = "komisi_payout";
    public static final String EXTRA_KOMISI_SALDO = "komisi_saldo";
    public static final String EXTRA_RESELLER_NAME = "reseller_name";

    /** Mode "Input Promosi Galon": pelanggan baru terkunci + toggle Gratis/Berbayar.
     *  Caller: CustomerFormActivity (alur promosi). */
    /** Tujuan "Kirim ke" langsung dipilih: koordinat salah satu lokasi pelanggan preset ({@code customer_id}).
     *  Modus Ider mengirim titik TERDEKAT dari posisi kurir. Tak cocok dengan lokasi mana pun = tetap lokasi utama. */
    public static final String EXTRA_DEST_LAT = "preset_dest_lat";
    public static final String EXTRA_DEST_LNG = "preset_dest_lng";
    /** Penugasan default = "Perangkat ini" (tanpa auto-route wilayah/override). Mode Keliling: kurir
     *  sedang di depan pelanggan, jadi pesanannya untuk perangkat ini. Pilihan manual tetap bisa. */
    public static final String EXTRA_ASSIGN_SELF = "assign_self";
    /** "Selesai → lanjut berlangganan → Buatkan pesanan sekarang" (Antrian Delivery): tugas Galon Kembali
     *  ber-id ini DIBATALKAN begitu penjualan barunya tersimpan. */
    public static final String EXTRA_CANCEL_PICKUP_ID = "cancel_pickup_trx_id";
    private boolean pickupCancelled = false;

    /** Batalkan tugas Galon Kembali asal (sekali) — hanya bila masih KEMBALI yang menunggu diambil. */
    private void maybeCancelPickup() {
        long pid = getIntent().getLongExtra(EXTRA_CANCEL_PICKUP_ID, -1);
        if (pid <= 0 || pickupCancelled) return;
        if (pendingDoneIds.contains(pid)) return;   // staf memilih "Tandai Selesai" → markPendingDone yang menutupnya
        Transaction p = transactionDao.getById(pid);
        if (p == null || !Transaction.TYPE_KEMBALI.equals(p.getType())
                || !Transaction.DELIVERY_PENDING.equals(p.getDeliveryStatus())) return;
        pickupCancelled = transactionDao.delete(pid) > 0;
    }
    public static final String EXTRA_PROMOSI = "promosi_mode";
    public static final String EXTRA_PROMOSI_CUSTOMER_ID = "promosi_customer_id";
    /** Penanda catatan untuk promosi GRATIS (membedakan dari penjualan biasa). */
    public static final String PROMO_MARKER = "[PROMOSI]";

    /** Cached inbox sender name dari intent — di-pass ke ReceiptActivity. */
    private String forwardedInboxSenderName;

    private MaterialButtonToggleGroup toggleType, toggleOngkirMode, toggleOwnership, toggleReturnMode;
    /** Pelanggan preset (dibuka dari Detail Pelanggan via extra customer_id) berstatus Wajib Ongkir
     *  → default Ongkos Kirim Per Galon, diterapkan SETELAH view ongkir siap (setelah updateOngkirUI). */
    private boolean presetWajibOngkir;
    /** Status Wajib Ongkir pelanggan yang SEDANG terpilih — dipakai guard di toggle ongkir:
     *  memilih "Tanpa" (gratis ongkir) ditolak dengan popup lalu dikembalikan ke Per Galon. */
    private boolean selectedWajibOngkir = false;
    /** Tarif ongkir (Rp/galon) lokasi tujuan TERPILIH dari data server ({@link Customer.Location#ongkir});
     *  0 = tak ada. > 0 → default Per Galon dengan nominal = tarif ini (bukan default Pengaturan) dan
     *  diperlakukan seperti Wajib Ongkir — cermin form Transaksi Baru web. */
    private double selectedOngkirRate = 0;
    /** Ketidakcocokan ongkir sudah dikonfirmasi staf (2 klik) → jangan tanya lagi untuk isian ini.
     *  Direset begitu pelanggan / mode ongkir / nominalnya berubah (lihat resetOngkirAck). */
    private boolean ongkirAcknowledged = false;
    private TextView tvSelectedCustomer, tvTotalHarga, tvEmptyItems;
    private TextView tvSelectedReseller, btnClearReseller, tvSelectedTrxDate;
    private TextInputEditText etJumlahKembali, etOngkir, etCatatan;
    private TextInputEditText etHargaGantiRugi, etJumlahRusak;
    private TextInputLayout tilOngkir, tilJumlahKembali;
    private View ongkirModeContainer, cardCustomer, cardItems, cardOwnership, gantiRugiContainer, returnModeContainer;
    private View cardDate, cardReseller, cardKembali;
    /** 🍶 Baris "Botol Galon" di daftar Jual Air — botol yang DIBELI jadi baris items kind=BOTOL (satu
     *  checkout, satu struk dengan airnya). Menggantikan tab "Jual Botol" & tagihan harga_botol × galon. */
    private EditText etBottleQty, etBottlePrice;
    private MaterialCardView bottleRow;
    /** Jumlah botol sudah diubah staf → "Di Beli" tak lagi menyamakannya dengan jumlah air. */
    private boolean userEditedBottle = false;
    private boolean syncingBottle = false;
    /** Dibuka sebagai "JUAL_BOTOL" (inbox lama) → Jual Air dengan baris botol terisi. */
    private boolean prefillBottleOrder = false;
    /** 💰 Komisi per galon galon kembali — hanya untuk ADMIN (util.GalonCommission). */
    private View tilKomisiGalon;
    private android.widget.EditText etKomisiGalon;
    private boolean komisiAdmin;
    // "Perangkat yang ditugaskan" (staf/marketing/SPV): picker perangkat penangan transaksi (default =
    // perangkat ini). assignUuids paralel dengan item spinner; indeks 0 = null (perangkat sendiri).
    private View cardAssignDevice;
    private android.widget.Spinner spinnerAssignDevice;
    private boolean assignDeviceEligible;
    // STAF & MARKETING: default penugasan = DIRI SENDIRI (tak auto-route ke wilayah); mengalihkan ke
    // perangkat/staf LAIN lewat aksi manual minta konfirmasi YA/BATAL (agar sadar kredit galon/komisi
    // berpindah) — keduanya kurir/penjual perorangan yang membuat order untuk diri sendiri sehari-hari,
    // jadi butuh perlindungan dari salah-pindah kredit tanpa sadar. SPV TIDAK ikut flag ini: peran
    // dispatch/koordinasi SPV memang butuh auto-route wilayah tanpa gerbang konfirmasi (lihat bawah).
    private boolean assignDefaultSelf;
    private boolean assignPresetSelf;        // EXTRA_ASSIGN_SELF: default "Perangkat ini" untuk semua peran
    private boolean assignUserTouched;       // spinner disentuh user (bukan set programatik) → picu konfirmasi
    private int assignAutoPos;               // posisi yang dipilih OTOMATIS dari wilayah (0 = tidak ada)
    private int assignPrevPos;               // posisi terakhir yang menetap (utk revert saat BATAL)
    private boolean suppressAssignConfirm;   // cegah re-entry saat revert programatik
    private final java.util.List<String> assignUuids = new java.util.ArrayList<>();
    /** "Pesanan Terbuka" (lelang): item TERAKHIR picker penugasan — sentinel yang SAMA dengan
     *  dropdown web (App\Http\Controllers\Web\TransactionController::OPEN_DISPATCH_TARGET), BUKAN
     *  uuid perangkat sungguhan. Server (SyncController::applyRow) mencegatnya sebelum blok
     *  terjemahan rute biasa dan menstempel delivery_open_dispatch_at alih-alih merutekan. */
    private static final String OPEN_DISPATCH_TARGET = "__OPEN_DISPATCH__";
    // Koordinat efektif pelanggan terpilih (lokasi tujuan bila ada, else koordinat dasar) → dipakai
    // memilih perangkat wilayah default pada picker penugasan.
    private double selectedWLat, selectedWLng;
    // Override penugasan perangkat pelanggan terpilih (di-set web) — di-cache saat pilih pelanggan
    // (via baca MERGED, jadi override yang menempel di salinan lintas-perangkat ikut terbaca) supaya
    // selectWilayahDefaultDevice tak perlu query ulang tiap dipanggil (termasuk saat roster refresh).
    private String selectedAssignOverride;
    private LinearLayout llItems;

    // --- Mode Input Promosi Galon ---
    private boolean promosiMode = false;
    private MaterialButtonToggleGroup toggleGratisBerbayar;

    // --- Mode Pencairan Komisi (payout) ---
    private boolean payoutMode = false;
    private double payoutSaldo = 0;
    private MaterialButtonToggleGroup togglePayoutType;
    private TextInputEditText etPayoutNominal, etPayoutGalonQty, etPayoutNilai, etPayoutNote;
    private View tilPayoutNominal, layoutPayoutAir;
    private TextView tvPayoutTotal;

    /** Reseller afiliasi terpilih (0 = tidak ada). */
    private long selectedResellerId = 0;
    private String selectedResellerName = "";
    /** Reseller terpilih pakai "Tambahkan Komisi ke Harga Air Minum". */
    private boolean selectedResellerAddToPrice = false;
    /** Override komisi per produk untuk reseller terpilih (fallback rate global). */
    private java.util.Map<Long, Double> selectedResellerRates = new java.util.HashMap<>();
    /** Afiliasi sedang di-set OTOMATIS ke pelanggan reseller itu sendiri (beli untuk dirinya). */
    private boolean autoAffiliateActive = false;

    /** Satu baris entri produk — semua produk DB di-render sekaligus supaya
     *  user mengatur jumlah & harga tanpa menambah item satu per satu. */
    private static class ProductEntry {
        final Product product;
        final EditText etQty;
        final EditText etPrice;
        final MaterialCardView row;
        final TextView tvLastBought;
        ProductEntry(Product p, EditText q, EditText pr, MaterialCardView row, TextView tvLastBought) {
            this.product = p; this.etQty = q; this.etPrice = pr;
            this.row = row; this.tvLastBought = tvLastBought;
        }
    }
    private final List<ProductEntry> productEntries = new ArrayList<>();

    private boolean syncingKembali = false;
    private boolean userEditedKembali = false;
    private boolean syncingOngkir = false;
    private boolean userEditedOngkir = false;

    private CustomerDao customerDao;
    private ProductDao productDao;
    private TransactionDao transactionDao;
    private SettingsDao settingsDao;
    private com.crowja.damiupos.db.ResellerRateDao resellerRateDao;

    private long selectedCustomerId = -1;
    private String selectedCustomerName = "";
    private String selectedCustomerPhone = "";
    /** Galon DIPINJAM pelanggan terpilih (getSaldoGalon) — basis default Galon Kembali = min(jual,
     *  dipinjam) + peringatan bila kembali melebihi. 0 = walk-in / tak ada. */
    private int selectedHeld = 0;
    /** Klik Simpan saat kembali > dipinjam: perlu 2x (peringatan berkedip muncul 2x) baru lanjut. */
    private int returnOverWarnCount = 0;
    /** Harga khusus EFEKTIF pelanggan terpilih { product_uuid: harga } untuk lokasi TUJUAN saat ini
     *  (harga pelanggan ditimpa harga lokasi — {@link #refreshCustomerPrices}). null = harga standar. */
    private java.util.Map<String, Double> selectedCustomerPrices = null;
    /** Baris pelanggan sumber harga khusus (product_prices + prices per lokasi) — baris yang SAMA dengan
     *  sumber daftar lokasi "Kirim ke". null = belum ada pelanggan terpilih. */
    private Customer selectedPriceCustomer = null;

    // --- Multi-lokasi pelanggan → "Kirim ke" (lokasi tujuan pengiriman) ---
    /** Daftar lokasi pelanggan terpilih (entri pertama = utama; kosong = tanpa lokasi). */
    private java.util.List<Customer.Location> selectedLocations = new ArrayList<>();
    /** Nama lokasi → jumlah transaksi JUAL yang dikirim ke sana (badge "Kirim ke"); diisi ulang
     *  tiap pelanggan berganti. Lihat {@link #deliveryCountFor}. */
    private java.util.Map<String, Integer> selectedLocationCounts = new java.util.HashMap<>();
    /** Lokasi tujuan pengiriman TERPILIH — dipersist ke transaksi JUAL (delivery_dest_*). */
    private String selectedDestName;
    private double selectedDestLat, selectedDestLng;
    /** Indeks lokasi tujuan terpilih dalam selectedLocations (0 = utama) — untuk fallback foto rumah. */
    private int selectedDestIndex = 0;
    /** 📥 Lokasi Penjemputan (KEMBALI) — sengaja TERPISAH dari tujuan "Kirim ke" di atas supaya bolak-balik
     *  Jual Air ↔ Galon Kembali tak mengubah tujuan, ongkir, maupun harga JUAL. */
    private java.util.List<Customer.Location> pickupLocations = new ArrayList<>();
    /** Indeks lokasi jemput terpilih dalam pickupLocations; -1 = tak ada yang berkoordinat. */
    private int pickupIndex = -1;
    /** Foto rumah pelanggan terpilih (fallback preview lokasi utama saat lokasi belum punya foto sendiri). */
    private String custPhotoPath, custPhotoUrl;
    private View cardKirimKe;
    private TextView tvSelectedKirimKe, tvKirimKeCoord, tvKirimKeLabel, tvKirimKeGanti, tvKirimKeCount,
            tvLastOrderLine;
    private android.widget.ImageView ivKirimKeThumb;
    /** Pelanggan terakhir yang sudah diberi info multi-lokasi — popup sekali per pelanggan. */
    private long lastLocInfoCustomerId = -1;

    // --- 🧺 Checkout multi-lokasi ("Bagi ke beberapa lokasi") ---
    /** Mode bagi lokasi AKTIF: satu order disimpan sebagai N leg JUAL (satu per lokasi) dalam satu
     *  transaksi DB — lihat {@link #doSaveCheckout}. Form order tunggal (item, Kirim ke, ongkir, galon
     *  kembali, perangkat) disembunyikan; isinya ada di {@link #checkoutParts}. */
    private boolean multiLocMode = false;
    /** Diskon nominal yang dipakai simpan terakhir (dipagari ke total kotor) — ikut ke struk. */
    private double formDiskon = 0;
    private TextInputLayout tilDiskon;
    private TextInputEditText etDiskon;
    /** Bagian per lokasi berkoordinat (termasuk yang 0 galon — hanya bagian bergalon yang jadi leg). */
    private final List<CheckoutPart> checkoutParts = new ArrayList<>();
    private View tvSplitEntry, cardCheckoutParts;
    private LinearLayout llCheckoutParts;
    /** STAF/MARKETING sudah menjawab YA "alihkan ke staf lain" — ditanya SEKALI per checkout. */
    private final boolean[] splitOtherDeviceConfirmed = {false};
    /** Akun MARKETING: mode bagi lokasi disembunyikan (v1 — penjualan marketing tak diantrikan). */
    private boolean splitBlockedForRole = false;
    /** Tanggal transaksi dipilih manual lewat picker — dipakai memberi tahu bila mode bagi lokasi
     *  menaikkan tanggal mundur ke waktu sekarang (lihat CheckoutPart.baseTanggal). */
    private boolean trxDatePickedManually = false;

    // --- Gunakan Saldo Komisi (muncul saat pelanggan = reseller, mode JUAL) ---
    private View cardUseSaldo, layoutSaldoPotong, layoutSaldoBreakdown;
    private boolean cairkanAirApplied = false;
    private com.google.android.material.checkbox.MaterialCheckBox cbUseSaldo;
    // --- Potong Saldo Cashback (semua pelanggan) ---
    private com.google.android.material.card.MaterialCardView cardUseCashback;
    private com.google.android.material.checkbox.MaterialCheckBox cbUseCashback;
    private TextView tvSaldoCashback;
    private View layoutCashbackPotong;
    private com.google.android.material.textfield.TextInputEditText etCashbackDipotong;
    private View layoutCashbackBreakdown;
    private TextView tvDipotongCashback;
    private double cashbackSaldo;   // saldo cashback pelanggan terpilih
    /** Nominal cashback sudah diketik staf → tak lagi mengikuti tagihan (lihat syncCashbackDipotong). */
    private boolean userEditedCashback = false;
    private boolean syncingCashback = false;
    /** Sama, untuk nominal saldo komisi. */
    private boolean userEditedSaldo = false;
    private boolean syncingSaldo = false;
    private TextView tvSaldoKomisi, tvSisaBayar, tvDipotongSaldo;
    private TextInputEditText etSaldoDipotong;
    private double resellerSaldo = 0;   // saldo komisi pelanggan reseller terpilih
    private double lastJualTotal = 0;   // total JUAL terkini (untuk hitung sisa bayar)

    // --- ⚡ Tandai Prioritas (order langsung MAUPUN Pesanan Tertunda) ---
    private View cardPrioritas;
    private com.google.android.material.checkbox.MaterialCheckBox cbPrioritas;
    private View layoutPriorityReason;
    private TextInputEditText etPriorityReason;

    // Tanggal+waktu transaksi terpilih (yyyy-MM-dd HH:mm:ss). Default = sekarang.
    // Berlaku untuk Jual Air, Galon Kembali, dan Jual Botol.
    private String selectedTrxDate;
    private final SimpleDateFormat trxDbFmt =
            new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
    // Card tanggal sempit (30% lebar) → tampil 2 baris: tanggal lalu jam.
    private final SimpleDateFormat trxDateOnlyFmt =
            new SimpleDateFormat("d MMM yyyy", new Locale("id", "ID"));
    private final SimpleDateFormat trxTimeOnlyFmt =
            new SimpleDateFormat("HH:mm", new Locale("id", "ID"));

    // Pesanan Tertunda: diminta via tombol ⏸ (bukan Simpan biasa) — trySave()/doSave() membaca flag
    // ini untuk menandai delivery_status=TERTUNDA + jadwal lanjut, cermin web (App\Support\TertundaSchedule).
    private android.view.View btnTertunda;
    private boolean tertundaRequested = false;
    // "Simpan & Selesaikan" (menu ⋮ samping Simpan): konfirmasi sama, lalu order langsung DONE.
    private boolean completeAfterSave = false;
    private String tertundaResumeAtDb;   // format trxDbFmt — dipakai juga sbg selectedTrxDate (tanggal ikut jadwal)
    /** Transaksi/pencairan sedang atau sudah ditulis: ketuk ganda & dialog yang bertumpuk tak boleh
     *  mencatatnya dua kali. Dilepas hanya bila simpannya GAGAL (berhasil = layar ini ditutup). */
    private boolean savingTrx = false;

    private final List<TransactionItem> items = new ArrayList<>();
    /** 🚰 Jenis galon pilihan staf saat membuat order (null = bawaan Keran, tidak dikirim sebagai pilihan). */
    private String galonTypePick;
    private String galonSpecPick;
    private TextView tvGalonTypeRow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Akun Viewer tidak boleh membuat transaksi — blok dari SEMUA entry
        // point (dashboard, detail pelanggan, detail reseller, inbox WA).
        DatabaseHelper dbGuard = DatabaseHelper.getInstance(this);
        SettingsDao sGuard = new SettingsDao(dbGuard);
        // Gate absensi: multiuser aktif tapi belum ada yang clock-in (mis. flag multiuser baru
        // tersinkron dari dashboard tanpa login) → paksa login dulu. Mencegah transaksi "tanpa
        // staf" (delivery_staff_id=0) sekaligus memastikan ada absensi masuk. Cermin MainActivity.
        if (sGuard.isMultiUserEnabled() && sGuard.getCurrentUserId() <= 0) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        if (sGuard.isMultiUserEnabled() && sGuard.getCurrentUserId() > 0) {
            com.crowja.damiupos.model.User cur =
                    new com.crowja.damiupos.db.UserDao(dbGuard).getById(sGuard.getCurrentUserId());
            if (cur != null && !cur.canCreateTransaction()) {
                Toast.makeText(this, cur.isMarketing()
                                ? "Akun Marketing hanya dapat melakukan Promosi"
                                : cur.isPengisian()
                                ? "Akun Pengisian tidak dapat membuat transaksi"
                                : "Akun Viewer tidak dapat membuat transaksi",
                        Toast.LENGTH_LONG).show();
                finish();
                return;
            }
        }

        newSaleUi = "1".equals(sGuard.get(K_NEW_SALE_UI, "0"));
        setContentView(newSaleUi ? R.layout.activity_transaction_compact : R.layout.activity_transaction);
        if (newSaleUi) setupCompactForm();

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        DatabaseHelper dbHelper = DatabaseHelper.getInstance(this);
        customerDao = new CustomerDao(dbHelper);
        productDao = new ProductDao(dbHelper);
        transactionDao = new TransactionDao(dbHelper);
        settingsDao = new SettingsDao(dbHelper);
        resellerRateDao = new com.crowja.damiupos.db.ResellerRateDao(dbHelper);
        // 🧺 Bagi ke beberapa lokasi: disembunyikan untuk akun MARKETING (v1) — penjualan marketing
        // tidak diantrikan kecuali ditugaskan/tertunda (TransactionDao.insert), leg-nya bisa hilang dari antrean.
        if (settingsDao.getCurrentUserId() > 0) {
            com.crowja.damiupos.model.User splitUser =
                    new com.crowja.damiupos.db.UserDao(dbHelper).getById(settingsDao.getCurrentUserId());
            splitBlockedForRole = splitUser != null && splitUser.isMarketing();
        }

        toggleType = findViewById(R.id.toggleType);
        tvSelectedCustomer = findViewById(R.id.tvSelectedCustomer);

        // Tanggal transaksi — default sekarang (card di samping pilih pelanggan)
        cardDate = findViewById(R.id.cardDate);
        tvSelectedTrxDate = findViewById(R.id.tvSelectedTrxDate);
        selectedTrxDate = trxDbFmt.format(new Date());
        updateTanggalTrxButton();
        cardDate.setOnClickListener(v -> showTrxDateTimePicker());

        tvTotalHarga = findViewById(R.id.tvTotalHarga);
        etJumlahKembali = findViewById(R.id.etJumlahKembali);
        etOngkir = findViewById(R.id.etOngkir);
        etCatatan = findViewById(R.id.etCatatan);
        addGalonTypeRow();
        tilOngkir = findViewById(R.id.tilOngkir);
        tilDiskon = findViewById(R.id.tilDiskon);
        etDiskon = findViewById(R.id.etDiskon);
        tilJumlahKembali = findViewById(R.id.tilJumlahKembali);
        toggleOngkirMode = findViewById(R.id.toggleOngkirMode);
        ongkirModeContainer = findViewById(R.id.ongkirModeContainer);
        cardCustomer = findViewById(R.id.cardCustomer);
        cardItems = findViewById(R.id.cardItems);
        cardKembali = findViewById(R.id.cardKembali);
        llItems = findViewById(R.id.llItems);
        tvEmptyItems = findViewById(R.id.tvEmptyItems);
        gantiRugiContainer = findViewById(R.id.gantiRugiContainer);
        tilKomisiGalon = findViewById(R.id.tilKomisiGalon);
        etKomisiGalon = findViewById(R.id.etKomisiGalon);
        komisiAdmin = com.crowja.damiupos.util.GalonCommission.operatorIsAdmin(this);
        if (komisiAdmin && etKomisiGalon != null) com.crowja.damiupos.util.GalonCommission.prefill(this, etKomisiGalon);
        returnModeContainer = findViewById(R.id.returnModeContainer);
        toggleReturnMode = findViewById(R.id.toggleReturnMode);
        etHargaGantiRugi = findViewById(R.id.etHargaGantiRugi);
        etJumlahRusak = findViewById(R.id.etJumlahRusak);
        cardOwnership = findViewById(R.id.cardOwnership);
        toggleOwnership = findViewById(R.id.toggleOwnership);

        // "Kirim ke" (multi-lokasi): kartu pilih lokasi tujuan pengiriman — tampil hanya
        // saat JUAL & pelanggan punya >1 lokasi (updateKirimKeCard). KEMBALI: "Lokasi Penjemputan".
        cardKirimKe = findViewById(R.id.cardKirimKe);
        tvSelectedKirimKe = findViewById(R.id.tvSelectedKirimKe);
        tvKirimKeCoord = findViewById(R.id.tvKirimKeCoord);
        tvKirimKeLabel = findViewById(R.id.tvKirimKeLabel);
        tvKirimKeGanti = findViewById(R.id.tvKirimKeGanti);
        tvKirimKeCount = findViewById(R.id.tvKirimKeCount);
        tvLastOrderLine = findViewById(R.id.tvLastOrderLine);
        ivKirimKeThumb = findViewById(R.id.ivKirimKeThumb);
        cardKirimKe.setOnClickListener(v -> {
            if (isKembaliSelected() && !hasPickupLocation()) openCustomerLocationForm();
            else showKirimKePicker();
        });
        // 🧺 "Bagi ke beberapa lokasi": pintu masuk di bawah kartu Kirim ke + kartu ringkasan saat aktif
        // (keduanya membuka lembar pembagian). Visibilitas: refreshSplitEntry / applySplitVisibility.
        tvSplitEntry = findViewById(R.id.tvSplitEntry);
        cardCheckoutParts = findViewById(R.id.cardCheckoutParts);
        llCheckoutParts = findViewById(R.id.llCheckoutParts);
        tvSplitEntry.setOnClickListener(v -> openSplitSheet());
        cardCheckoutParts.setOnClickListener(v -> openSplitSheet());

        // Prefill ganti rugi price from settings (default 35.000)
        etHargaGantiRugi.setText(String.valueOf((long) settingsDao.getHargaBotolGalon()));

        // Restore last ownership state
        String lastOwnership = settingsDao.getLastGalonOwnership();
        if (Transaction.OWNERSHIP_BELI.equals(lastOwnership)) {
            toggleOwnership.check(R.id.btnOwnershipBeli);
        } else {
            toggleOwnership.check(R.id.btnOwnershipPinjam);
        }

        toggleOwnership.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                // "Di Beli" = botol ikut dibeli sejumlah airnya → baris 🍶 Botol Galon diisi (masih bisa diubah).
                if (checkedId == R.id.btnOwnershipBeli) {
                    userEditedBottle = false;
                    syncBottleToWater();
                } else if (!userEditedBottle && etBottleQty != null && parseIntOr(etBottleQty, 0) > 0) {
                    setBottleQty(0, false);   // isian otomatis "Di Beli" dilepas; isian staf sendiri tetap
                }
                updateOwnershipUI();
                updateTotal();
            }
        });

        toggleOngkirMode.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            // Pelanggan "Wajib Ongkir": opsi "Tanpa" (gratis ongkir) ditolak — beri tahu staf
            // lewat popup, lalu kembalikan pilihan ke Per Galon. Borongan tetap boleh (berbayar).
            // Dikecualikan saat Promosi GRATIS: pemberian gratis di lokasi memang tanpa ongkir,
            // jadi "Tanpa" boleh meng-override status Wajib Ongkir (lihat applyPromosiPricing).
            if (checkedId == R.id.btnOngkirNone && selectedWajibOngkir && isJualSelected()
                    && !(promosiMode && isPromosiGratis())) {
                new AlertDialog.Builder(this)
                        .setTitle("⚠️ Wajib Ongkir")
                        .setMessage("Lokasi tujuan ini wajib ongkir (punya tarif ongkir) — ongkos kirim tidak "
                                + "boleh gratis. Pilihan dikembalikan ke Per Galon.")
                        .setPositiveButton("OK", null)
                        .setOnDismissListener(d -> toggleOngkirMode.check(R.id.btnOngkirPerGalon))
                        .show();
                return;
            }
            updateOngkirUI();
        });

        toggleReturnMode.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                updateReturnModeUI();
                updateTotal();
            }
        });

        // Pre-select type from intent
        String type = getIntent().getStringExtra("type");
        if (Transaction.TYPE_KEMBALI.equals(type)) {
            toggleType.check(R.id.btnTypeKembali);
        } else if ("JUAL_BOTOL".equals(type)) {
            // Tab "Jual Botol" sudah tiada: botol dibeli = baris 🍶 Botol Galon di Jual Air.
            prefillBottleOrder = true;
        }

        long preCustomerId = getIntent().getLongExtra("customer_id", -1);
        if (preCustomerId != -1) {
            Customer c = customerDao.getById(preCustomerId);
            if (c != null) {
                resetSplitMode();   // 🧺 pembagian lokasi milik pelanggan lain tak pernah terbawa
                selectedCustomerId = c.getId();
                selectedCustomerName = c.getName();
                selectedCustomerPhone = c.getPhone();
                // Multi-lokasi: dest default = lokasi utama; selectedWajibOngkir mengikuti
                // flag lokasi TERPILIH (guard "Tanpa" ongkir aktif juga di jalur preset).
                // Harga khusus efektif (pelanggan + lokasi utama) ikut dihitung di dalamnya;
                // diterapkan ke baris produk oleh applyResellerPricing() setelah buildProductEntries.
                applyCustomerLocations(c);
                presetWajibOngkir = selectedWajibOngkir;
                tvSelectedCustomer.setText(c.getName());
                maybeWarnIncompleteCustomer(c);
                maybeWarnPendingGift(c);
                maybeWarnDuplicateOrderToday(c);
                // WAJIB juga di jalur preset ini — bukan cuma di applySelectedCustomer. Jalur inilah
                // yang dipakai hampir semua pintu masuk "Transaksi Baru untuk pelanggan X" (Follow
                // Up, Detail Pelanggan, Inbox, bubble WA, deep-link). Tanpa ini serverGuard tetap
                // null selamanya di jalur tersebut → popup "sudah ada di antrian" TAK PERNAH muncul
                // dan gerbang "sudah order hari ini" jatuh ke data lokal yang terisolasi
                // per-perangkat — persis kasus lintas-perangkat yang jadi alasan fitur ini ada.
                highlightLastPurchasedItems(c);
                fetchOrderInsightsAsync(c);
            }
        }
        // Kalau dari Inbox & user sudah correct nomor di Balas confirm-dialog,
        // override DB phone dengan nomor yg di-confirm itu. Supaya struk + share
        // pakai nomor yg benar2 sesuai chat WA pelanggan.
        String inboxPhone = getIntent().getStringExtra(EXTRA_INBOX_SENDER_PHONE);
        if (inboxPhone != null && !inboxPhone.trim().isEmpty()) {
            selectedCustomerPhone = inboxPhone.trim();
        }
        // Default untuk Umum: jumlah kembali = 0, ownership = Botol Sendiri
        // (override XML default "1" dan last-saved ownership; galon keluar/masuk
        // tidak dicatat untuk Pelanggan Umum)
        if (isUmumCustomer()) {
            syncingKembali = true;
            etJumlahKembali.setText("0");
            syncingKembali = false;
            toggleOwnership.check(R.id.btnOwnershipBawaSendiri);
        }
        // Sinkronkan visibility opsi ownership + tipe dengan pelanggan terpilih
        // (Umum: tanpa "Di Pinjam" & tanpa tipe "Galon Kembali")
        updateOwnershipButtonsForCustomer();

        toggleType.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            updateTypeUI();
            refreshGalonTypeRow();
            selectWilayahDefaultDevice();
            // Gerbang anti-order-ganda hanya berlaku untuk JUAL, dan dijalankan saat pelanggan
            // DIPILIH — kalau jenisnya baru diubah ke JUAL SETELAH memilih pelanggan, keduanya
            // sudah terlewat. Jalankan ulang di sini (anti-spam menjaga agar tak dobel bila tadi
            // memang sudah tampil). Web tak punya masalah ini: gerbangnya dicek saat submit.
            if (checkedId == R.id.btnTypeJual && selectedCustomerId > 0) {
                Customer sel = customerDao.getById(selectedCustomerId);
                if (sel != null) {
                    maybeWarnPendingGift(sel);   // "Ya" yang ditolak saat Galon Kembali → tawarkan lagi
                    maybeWarnDuplicateOrderToday(sel);
                }
                maybeWarnOpenQueueOrder();
            }
        });

        cardCustomer.setOnClickListener(v -> showCustomerPicker());

        // Reseller afiliasi (opsional) — hanya relevan untuk transaksi JUAL.
        cardReseller = findViewById(R.id.cardReseller);
        tvSelectedReseller = findViewById(R.id.tvSelectedReseller);
        btnClearReseller = findViewById(R.id.btnClearReseller);
        cardReseller.setOnClickListener(v -> showResellerPicker());
        setupAssignDeviceCard();   // "Perangkat yang ditugaskan" (staf/marketing/SPV)
        btnClearReseller.setOnClickListener(v -> {
            selectedResellerId = 0;
            selectedResellerName = "";
            selectedResellerAddToPrice = false;
            selectedResellerRates = new java.util.HashMap<>();
            autoAffiliateActive = false;
            applyResellerPricing(); // kembalikan harga ke normal
            updateResellerLabel();
        });
        updateResellerLabel();

        TextWatcher calcWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { updateTotal(); }
        };
        etOngkir.addTextChangedListener(calcWatcher);
        etDiskon.addTextChangedListener(calcWatcher);
        etHargaGantiRugi.addTextChangedListener(calcWatcher);
        etJumlahKembali.addTextChangedListener(calcWatcher);
        etJumlahRusak.addTextChangedListener(calcWatcher);

        setupUseSaldoCard();
        setupUseCashbackCard();
        setupPrioritasCard();

        etOngkir.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (!syncingOngkir) {
                    userEditedOngkir = true;
                    ongkirAcknowledged = false;   // nominal diubah → konfirmasi lama gugur
                }
            }
        });

        etJumlahKembali.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (!syncingKembali) {
                    userEditedKembali = true;
                    returnOverWarnCount = 0;   // nilai diedit → reset gerbang peringatan
                }
            }
        });

        // Simpan biasa SELALU membatalkan niat Tertunda dari percobaan sebelumnya yang gagal
        // validasi (mis. "Pilih pelanggan dulu") — tombol terakhir yang ditekan yang menang.
        findViewById(R.id.btnSimpan).setOnClickListener(v -> {
            tertundaRequested = false;
            completeAfterSave = false;
            resetPendingDone();
            trySave();
        });
        findViewById(R.id.btnSimpanMore).setOnClickListener(v -> {
            android.widget.PopupMenu m = new android.widget.PopupMenu(this, v);
            m.getMenu().add(0, 1, 0, newSaleUi ? "Simpan & Selesaikan" : "✅ Simpan & Selesaikan");
            if (newSaleUi && btnTertunda.getVisibility() == View.VISIBLE) m.getMenu().add(0, 2, 1, "Tunda pesanan");
            m.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 2) { showTertundaScheduleDialog(); return true; }
                // Foto bukti WAJIB (perangkat ini ditandai di dashboard, atau setelan cabang) →
                // "Simpan & Selesaikan" melompati kamera, jadi tak boleh dipakai: simpan biasa, lalu
                // selesaikan dari Antrian Delivery (gerbang fotonya ada di sana).
                if (new SyncSettings(settingsDao).isDeviceProofRequired() || settingsDao.isDeliveryProofRequired()) {
                    new AlertDialog.Builder(this)
                            .setTitle("📷 Wajib Foto Bukti")
                            .setMessage("Perangkat ini wajib memotret bukti pengiriman setiap menyelesaikan "
                                    + "pesanan, jadi \"Simpan & Selesaikan\" tidak tersedia.\n\n"
                                    + "Simpan pesanannya, lalu tandai Selesai dari Antrian Delivery — "
                                    + "kamera terbuka untuk foto bukti.")
                            .setPositiveButton("Simpan", (d, w) -> {
                                tertundaRequested = false;
                                completeAfterSave = false;
                                resetPendingDone();
                                trySave();
                            })
                            .setNegativeButton("Batal", null)
                            .show();
                    return true;
                }
                tertundaRequested = false;
                completeAfterSave = true;
                resetPendingDone();
                trySave();
                return true;
            });
            m.show();
        });
        btnTertunda = findViewById(R.id.btnTertunda);
        btnTertunda.setOnClickListener(v -> showTertundaScheduleDialog());

        // Render semua jenis air sebagai baris entri (jumlah + harga per pcs).
        buildProductEntries();
        // Terapkan harga air khusus pelanggan (bila Transaksi Baru dibuka dengan pelanggan terpilih).
        applyResellerPricing();

        // Pre-set reseller afiliasi kalau dibuka dari Detail Reseller.
        prefillResellerFromIntent();

        // Prefill items dari ParsedOrder kalau intent extra di-set
        // (caller: OrderInboxActivity.approve())
        String parsedJson = getIntent().getStringExtra(EXTRA_INBOX_PARSED_JSON);
        if (parsedJson != null && !parsedJson.isEmpty()) {
            prefillItemsFromInbox(parsedJson);
        }

        // Auto-open customer picker kalau dari Inbox tapi customer belum
        // ter-pilih (auto-match parser gagal). Berikan toast hint dgn
        // nama sender supaya user tahu siapa yg harus dipilih.
        String inboxSender = getIntent().getStringExtra(EXTRA_INBOX_SENDER_NAME);
        forwardedInboxSenderName = inboxSender; // simpan untuk dipass ke Receipt
        if (selectedCustomerId == -1 && inboxSender != null && !inboxSender.isEmpty()) {
            // Tampilkan label sementara di card pelanggan supaya user tahu
            // ini dari WA tapi belum match
            tvSelectedCustomer.setText("WA: " + inboxSender + " — pilih pelanggan");
            Toast.makeText(this, "Pilih pelanggan untuk pesanan dari " + inboxSender,
                    Toast.LENGTH_LONG).show();
            // Open picker setelah layout settle (post ke main handler)
            tvSelectedCustomer.post(this::showCustomerPicker);
        }
        // Pesanan "beli botol" (inbox lama JUAL_BOTOL) tanpa jumlah → minimal 1 botol di baris 🍶.
        if (prefillBottleOrder && etBottleQty != null && parseIntOr(etBottleQty, 0) <= 0) {
            setBottleQty(1, true);
        }

        onEntriesChanged();
        updateTypeUI();
        updateOngkirUI();
        // Pelanggan preset Wajib Ongkir → default Per Galon (setelah view ongkir siap, override default XML).
        // Hanya untuk JUAL (ongkir tak relevan di KEMBALI).
        if (isJualSelected() && presetWajibOngkir) toggleOngkirMode.check(R.id.btnOngkirPerGalon);
        // Auto-fill "Jumlah Botol Galon Kembali" berdasarkan total qty items
        // (default behavior — pelanggan setor botol kosong sejumlah botol
        // baru yg dibawa). Untuk Umum/Beli/Botol Sendiri: di-skip via
        // updateOwnershipUI yg hide field-nya.
        syncKembaliToTotalJumlah();
        updateTotal();
        refreshUseSaldoCard();   // tampilkan kartu saldo kalau pelanggan prefilled = reseller
        // Setelah baris produk & ongkir siap: tujuan "Kirim ke" dari pemanggil (Modus Ider).
        applyPresetDestination();

        // Mode Pencairan Komisi: setelah semua setup jual selesai, alihkan layar ini
        // menjadi form payout (sembunyikan kartu jual, tampilkan kartu pencairan).
        maybeEnterPayoutMode();
        // Mode Input Promosi Galon: pelanggan baru terkunci + toggle Gratis/Berbayar.
        maybeEnterPromosiMode();
        saleFormReady = true;
        saleFormInitial = saleFormSnapshot();
        refreshSaleOptions();
    }

    // --- Form ringkas ---

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, newSaleUi ? "Pakai form lama" : "Pakai form ringkas")
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() != 1) return super.onOptionsItemSelected(item);
        if (saleFormSnapshot().equals(saleFormInitial)) {
            switchSaleUi();
        } else {
            new AlertDialog.Builder(this)
                    .setTitle("Ganti tampilan form?")
                    .setMessage("Isian transaksi ini belum disimpan dan akan hilang.")
                    .setPositiveButton("Ganti, hapus isian", (d, w) -> switchSaleUi())
                    .setNegativeButton("Batal", null)
                    .show();
        }
        return true;
    }

    /** Dibuka ulang dari intent yang sama (bukan recreate: state lama akan terbaca sebagai ketikan staf). */
    private void switchSaleUi() {
        settingsDao.set(K_NEW_SALE_UI, newSaleUi ? "0" : "1");
        // Mulai dulu baru tutup: dari layar yang sudah finish, Android memaksa NEW_TASK dan form bisa tak terbuka.
        startActivity(new Intent(getIntent()).setFlags(0));
        finish();
        overridePendingTransition(0, 0);
    }

    /** Jalankan isian otomatis dari server; form yang belum disentuh staf tetap dihitung belum diisi. */
    private void applyServerDefaults(Runnable apply) {
        boolean untouched = saleFormReady && saleFormSnapshot().equals(saleFormInitial);
        apply.run();
        if (untouched) saleFormInitial = saleFormSnapshot();
    }

    /** Spinner di dalam "Opsi lain" yang terlipat tak memulihkan pilihannya sendiri (tak pernah di-layout). */
    @Override
    protected void onSaveInstanceState(android.os.Bundle out) {
        super.onSaveInstanceState(out);
        if (newSaleUi && assignDeviceEligible) out.putString("sale_assign_uuid", selectedAssignUuid());
    }

    @Override
    protected void onRestoreInstanceState(android.os.Bundle in) {
        super.onRestoreInstanceState(in);
        if (!newSaleUi) return;
        int pos = spinnerAssignDevice != null ? assignUuids.indexOf(in.getString("sale_assign_uuid")) : -1;
        if (pos > 0) spinnerAssignDevice.setSelection(pos);
        refreshSaleOptions();
    }

    /** Semua isian form sebagai teks, hanya untuk dibandingkan. */
    private String saleFormSnapshot() {
        StringBuilder sb = new StringBuilder();
        for (ProductEntry pe : productEntries) sb.append(pe.etQty.getText()).append('x').append(pe.etPrice.getText()).append('|');
        EditText[] fields = {etBottleQty, etBottlePrice, etJumlahKembali, etHargaGantiRugi, etJumlahRusak, etKomisiGalon,
                etOngkir, etDiskon, etCatatan, etPriorityReason, etSaldoDipotong, etCashbackDipotong,
                etPayoutNominal, etPayoutGalonQty, etPayoutNilai, etPayoutNote};
        for (EditText et : fields) sb.append(et != null ? et.getText() : "").append('|');
        MaterialButtonToggleGroup[] toggles = {toggleType, toggleOngkirMode, toggleOwnership, toggleReturnMode,
                toggleGratisBerbayar, togglePayoutType};
        for (MaterialButtonToggleGroup t : toggles) sb.append(t != null ? t.getCheckedButtonId() : 0).append('|');
        sb.append(cbPrioritas != null && cbPrioritas.isChecked()).append(cbUseSaldo != null && cbUseSaldo.isChecked())
                .append(cbUseCashback != null && cbUseCashback.isChecked()).append('|');
        return sb.append(selectedCustomerId).append('|').append(selectedResellerId).append('|').append(selectedDestIndex)
                .append('|').append(pickupIndex).append('|').append(selectedAssignUuid()).append('|').append(galonTypePick)
                .append(galonSpecPick).append('|').append(trxDatePickedManually).append(multiLocMode)
                .append(confirmedProductGiftId).toString();
    }

    private void setupCompactForm() {
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        boxSaleOptions = findViewById(R.id.boxSaleOptions);
        ivSaleOptions = findViewById(R.id.ivSaleOptions);
        tvSaleOptionsSummary = findViewById(R.id.tvSaleOptionsSummary);
        tvSaleHeld = findViewById(R.id.tvSaleHeld);
        boxSaleBottle = findViewById(R.id.boxSaleBottle);
        findViewById(R.id.rowSaleOptions).setOnClickListener(v ->
                openSaleOptions(boxSaleOptions.getVisibility() != View.VISIBLE));
        openSaleOptions(false);
        findViewById(R.id.btnKembaliMinus).setOnClickListener(v -> {
            int q = parseIntOr(etJumlahKembali, 0);
            if (q > 0) etJumlahKembali.setText(String.valueOf(q - 1));
        });
        findViewById(R.id.btnKembaliPlus).setOnClickListener(v ->
                etJumlahKembali.setText(String.valueOf(parseIntOr(etJumlahKembali, 0) + 1)));
        TextWatcher w = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { refreshSaleOptions(); }
        };
        for (int id : new int[]{R.id.etCatatan, R.id.etPriorityReason, R.id.etKomisiGalon}) {
            ((EditText) findViewById(id)).addTextChangedListener(w);
        }
    }

    private void openSaleOptions(boolean open) {
        boxSaleOptions.setVisibility(open ? View.VISIBLE : View.GONE);
        ivSaleOptions.setRotation(open ? 270f : 90f);
        androidx.core.view.ViewCompat.setStateDescription(findViewById(R.id.rowSaleOptions), open ? "Terbuka" : "Terlipat");
    }

    /** Form ringkas: buka "Opsi lain" bila kolomnya ada di dalam, gulir ke sana, fokuskan kolom isian. */
    private void revealSaleField(View target) {
        if (!newSaleUi || target == null) return;
        for (Object p = target.getParent(); p instanceof View; p = ((View) p).getParent()) {
            if (p == boxSaleOptions) { openSaleOptions(true); break; }
        }
        target.post(() -> {
            if (target instanceof EditText) target.requestFocus();
            android.graphics.Rect area = new android.graphics.Rect(0, -dp(64), target.getWidth(), target.getHeight() + dp(64));
            target.requestRectangleOnScreen(area, true);
        });
    }

    /** Isian "Opsi lain" yang akan ikut tersimpan. */
    private SaleOptionsSummary.Facts saleOptionFacts() {
        SaleOptionsSummary.Facts f = new SaleOptionsSummary.Facts();
        f.jual = isJualSelected();
        f.multiLoc = multiLocMode;
        f.freePromo = promosiMode && isPromosiGratis();
        f.ongkirType = getSelectedOngkirType();
        f.ongkir = parseDoubleOr(etOngkir, 0);
        f.ongkirTotal = currentOngkirTotal();
        f.ongkirRequired = selectedWajibOngkir;
        f.diskon = diskonActive() ? lastJualDiskon : 0;
        f.ownership = getSelectedOwnership();
        f.water = getTotalJumlah();
        f.umum = isUmumCustomer();
        f.bottles = TransactionItem.bottleQty(items);
        f.bottlePrice = TransactionItem.bottleUnitPrice(items);
        f.reseller = selectedResellerId > 0 ? selectedResellerName : null;
        // Dibagi ke beberapa lokasi: jenis Campur dan tanggal mundur tidak ikut disimpan.
        f.galonType = galonTypePick == null || multiLocMode && GalonTypeUi.CAMPUR.equals(galonTypePick) ? null
                : GalonTypeUi.CAMPUR.equals(galonTypePick) ? "Campur" : GalonTypeUi.label(galonTypePick);
        f.priority = cbPrioritas != null && cbPrioritas.isChecked();
        f.priorityReason = etPriorityReason != null && etPriorityReason.getText() != null
                ? etPriorityReason.getText().toString() : null;
        String dev = assignDeviceEligible ? selectedAssignUuid() : null;
        f.device = dev == null ? null : OPEN_DISPATCH_TARGET.equals(dev) ? "semua staf (Pesanan Terbuka)" : deviceLabelFor(dev);
        boolean mundur = multiLocMode && selectedTrxDate != null
                && selectedTrxDate.compareTo(trxDbFmt.format(new Date())) < 0;
        f.pickedDate = trxDatePickedManually && !mundur && tvSelectedTrxDate != null
                ? tvSelectedTrxDate.getText().toString().replace('\n', ' ') : null;
        f.komisiPerGalon = komisiAdmin && etKomisiGalon != null
                ? com.crowja.damiupos.util.GalonCommission.parse(etKomisiGalon) : 0;
        f.note = etCatatan.getText() != null ? etCatatan.getText().toString() : null;
        return f;
    }

    /** Segarkan judul "Opsi lain" & keterangan galon dipinjam (form ringkas saja). */
    private void refreshSaleOptions() {
        if (!newSaleUi || !saleFormReady || payoutMode) return;
        SaleOptionsSummary.Facts facts = saleOptionFacts();
        java.util.List<SaleOptionsSummary.Item> list = SaleOptionsSummary.items(facts);
        tvSaleOptionsSummary.setText(SaleOptionsSummary.line(list, facts));
        tvSaleOptionsSummary.setTextColor(androidx.core.content.ContextCompat.getColor(this,
                SaleOptionsSummary.anyWarn(list) ? R.color.gj_danger_text
                        : list.isEmpty() ? R.color.gj_text_tertiary : R.color.gj_on_primary_container));
        tvSaleOptionsSummary.setTypeface(null, list.isEmpty()
                ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD);
        boxSaleBottle.setVisibility(multiLocMode ? View.GONE : View.VISIBLE);
        tvSaleHeld.setText(selectedCustomerId > 0 && !isUmumCustomer()
                ? "Dipinjam pelanggan: " + selectedHeld : "Botol kosong yang diterima");
    }

    /**
     * Form ringkas: periksa dan pilih cara bayar dalam SATU dialog (pengganti "Konfirmasi Transaksi" lalu
     * "Metode Pembayaran"). Isian "Opsi lain" yang belum disebut di rincian ikut ditulis.
     *
     * @param pay           false = tak ada pembayaran (Galon Kembali, promosi gratis): satu tombol Simpan, cb(null)
     * @param withoutHutang true = tanpa pilihan Hutang (kunjungan tanpa barang)
     */
    private void showSaleConfirm(SpannableStringBuilder msg, boolean pay, boolean withoutHutang, OnPayment cb) {
        String rest = SaleOptionsSummary.confirmLine(SaleOptionsSummary.items(saleOptionFacts()));
        if (!rest.isEmpty()) msg.append("\n\n").append(rest);
        boolean tunda = tertundaRequested && tertundaResumeAtDb != null;
        String title = tunda ? "Periksa, lalu tunda pesanan" : completeAfterSave ? "Periksa, lalu simpan dan selesaikan"
                : "Periksa, lalu simpan";
        if (tunda && tvSelectedTrxDate != null) {
            msg.append("\nDilanjutkan ").append(tvSelectedTrxDate.getText().toString().replace('\n', ' '));
        }
        View v = getLayoutInflater().inflate(R.layout.dialog_sale_confirm, null);
        ((TextView) v.findViewById(R.id.tvSaleConfirmMessage)).setText(msg);
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle(title).setView(v)
                .setNegativeButton("Ubah lagi", null).create();
        // Ketukan kedua pada Simpan (ketuk ganda) tak boleh mengenai cara bayar yang baru muncul.
        final long[] shownAt = {Long.MAX_VALUE};
        dlg.setOnShowListener(d -> shownAt[0] = android.os.SystemClock.uptimeMillis());
        int[] ids = {R.id.btnPayTunai, R.id.btnPayQris, R.id.btnPayTransfer, R.id.btnPayHutang, R.id.btnSaleConfirmSave};
        String[] methods = {Transaction.PAY_TUNAI, Transaction.PAY_QRIS, Transaction.PAY_TRANSFER, Transaction.PAY_HUTANG, null};
        for (int i = 0; i < ids.length; i++) {
            final String method = methods[i];
            v.findViewById(ids[i]).setOnClickListener(b -> {
                if (!dlg.isShowing() || android.os.SystemClock.uptimeMillis() - 500 < shownAt[0]) return;
                dlg.dismiss();
                cb.onPick(method);
            });
        }
        v.findViewById(R.id.boxSalePay).setVisibility(pay ? View.VISIBLE : View.GONE);
        v.findViewById(R.id.btnPayHutang).setVisibility(withoutHutang ? View.GONE : View.VISIBLE);
        v.findViewById(R.id.btnSaleConfirmSave).setVisibility(pay ? View.GONE : View.VISIBLE);
        dlg.show();
    }

    /** Aktifkan mode Promosi kalau dibuka dengan EXTRA_PROMOSI (dari alur Input Promosi Galon). */
    private void maybeEnterPromosiMode() {
        if (!getIntent().getBooleanExtra(EXTRA_PROMOSI, false)) return;
        long custId = getIntent().getLongExtra(EXTRA_PROMOSI_CUSTOMER_ID, 0);
        Customer c = custId > 0 ? customerDao.getById(custId) : null;
        if (c == null) { Toast.makeText(this, "Pelanggan tidak valid", Toast.LENGTH_SHORT).show(); finish(); return; }
        promosiMode = true;
        // Promosi = galon dipinjamkan ke pelanggan baru, bukan jual botol → baris 🍶 disembunyikan.
        if (bottleRow != null) {
            setBottleQty(0, false);
            bottleRow.setVisibility(View.GONE);
        }

        // Pelanggan BARU terpilih & dikunci (tak bisa diganti — ini akuisisi pelanggan baru).
        selectedCustomerId = c.getId();
        selectedCustomerName = c.getName();
        selectedCustomerPhone = c.getPhone();
        // Kartu "Kirim ke" disembunyikan di mode ini → tujuan default = lokasi UTAMA (aturan sama).
        selectedPriceCustomer = c;
        refreshCustomerPrices();
        tvSelectedCustomer.setText(c.getName()
                + (c.getPhone() != null && !c.getPhone().isEmpty() ? " · " + c.getPhone() : ""));
        maybeWarnIncompleteCustomer(c);   // akuisisi baru: foto + koordinat wajib lengkap
        maybeWarnPendingGift(c);
        cardCustomer.setOnClickListener(null);
        cardCustomer.setClickable(false);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Input Promosi Galon — " + selectedCustomerName);
        }

        // Toggle Gratis/Berbayar (default Gratis). Gratis → semua harga 0; Berbayar → harga normal.
        View promosiCard = findViewById(R.id.cardPromosiMode);
        if (promosiCard != null) promosiCard.setVisibility(View.VISIBLE);
        toggleGratisBerbayar = findViewById(R.id.toggleGratisBerbayar);
        if (toggleGratisBerbayar != null) {
            toggleGratisBerbayar.addOnButtonCheckedListener((g, id, checked) -> { if (checked) applyPromosiPricing(); });
            if (toggleGratisBerbayar.getCheckedButtonId() == View.NO_ID) {
                toggleGratisBerbayar.check(R.id.btnPromosiGratis);
            }
        }
        applyResellerPricing();   // pastikan harga pelanggan/standar dulu
        applyPromosiPricing();
        // Pelanggan promosi = pelanggan baru → tidak punya galon depot untuk ditukar;
        // pastikan default "Botol Galon Kembali" 0 meskipun qty sudah ter-prefill.
        syncKembaliToTotalJumlah();
        // Promosi = akuisisi di lokasi (bukan kiriman kurir) → kartu "Kirim ke" disembunyikan.
        updateKirimKeCard();
    }

    /** True kalau toggle promosi di posisi Gratis (default). */
    private boolean isPromosiGratis() {
        return toggleGratisBerbayar == null
                || toggleGratisBerbayar.getCheckedButtonId() != R.id.btnPromosiBerbayar;
    }

    /** Gratis → kunci semua harga ke 0; Berbayar → kembalikan harga normal & bisa diedit. */
    private void applyPromosiPricing() {
        boolean gratis = isPromosiGratis();
        if (!gratis) applyResellerPricing();   // restore harga pelanggan/standar
        for (ProductEntry pe : productEntries) {
            if (gratis) {
                pe.etPrice.setText("0");
                pe.etPrice.setEnabled(false);
            } else {
                pe.etPrice.setEnabled(true);
            }
        }
        // Promo GRATIS = pemberian langsung di lokasi (kartu "Kirim ke" disembunyikan) → ongkir ikut
        // digratiskan: paksa "Tanpa" agar total benar-benar Rp 0, meski pelanggan Wajib Ongkir
        // (guard di toggle ongkir mengecualikan mode ini). Berbayar → ongkir mengikuti pilihan normal.
        if (gratis && toggleOngkirMode != null
                && toggleOngkirMode.getCheckedButtonId() != R.id.btnOngkirNone) {
            toggleOngkirMode.check(R.id.btnOngkirNone);   // memicu updateOngkirUI() → ongkir 0
        }
        updateTotal();
    }

    /** Aktifkan mode payout kalau dibuka dengan EXTRA_KOMISI_PAYOUT. */
    private void maybeEnterPayoutMode() {
        if (!getIntent().getBooleanExtra(EXTRA_KOMISI_PAYOUT, false)) return;
        long resellerId = getIntent().getLongExtra(EXTRA_RESELLER_ID, 0);
        if (resellerId <= 0) { Toast.makeText(this, "Reseller tidak valid", Toast.LENGTH_SHORT).show(); finish(); return; }
        payoutMode = true;
        payoutSaldo = getIntent().getDoubleExtra(EXTRA_KOMISI_SALDO, 0);

        // Reseller = penerima pencairan (dipakai sbg "pelanggan" transaksi AIR).
        Customer reseller = customerDao.getById(resellerId);
        selectedCustomerId = resellerId;
        selectedCustomerName = reseller != null ? reseller.getName()
                : getIntent().getStringExtra(EXTRA_RESELLER_NAME);
        if (selectedCustomerName == null) selectedCustomerName = "Reseller";
        selectedCustomerPhone = reseller != null ? reseller.getPhone() : null;
        selectedResellerId = 0; // bukan transaksi afiliasi

        // Sembunyikan semua kartu jual; tampilkan kartu pencairan.
        int[] hide = {R.id.cardType, R.id.rowCustomerDate, R.id.cardReseller, R.id.cardKirimKe,
                R.id.tvSplitEntry, R.id.cardCheckoutParts, R.id.cardAssignDevice,
                R.id.cardItems, R.id.cardOwnership, R.id.cardKembali,
                R.id.cardDetails, R.id.cardUseSaldo, R.id.cardTotal};
        for (int id : hide) { View v = findViewById(id); if (v != null) v.setVisibility(View.GONE); }
        findViewById(R.id.cardPayout).setVisibility(View.VISIBLE);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Pencairan Komisi — " + selectedCustomerName);
        }

        TextView tvReseller = findViewById(R.id.tvPayoutReseller);
        TextView tvSaldo = findViewById(R.id.tvPayoutSaldo);
        togglePayoutType = findViewById(R.id.togglePayoutType);
        tilPayoutNominal = findViewById(R.id.tilPayoutNominal);
        etPayoutNominal = findViewById(R.id.etPayoutNominal);
        layoutPayoutAir = findViewById(R.id.layoutPayoutAir);
        etPayoutGalonQty = findViewById(R.id.etPayoutGalonQty);
        etPayoutNilai = findViewById(R.id.etPayoutNilai);
        tvPayoutTotal = findViewById(R.id.tvPayoutTotal);
        etPayoutNote = findViewById(R.id.etPayoutNote);

        NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
        tvReseller.setText("Cairkan untuk: " + selectedCustomerName);
        tvSaldo.setText("Saldo tersedia: Rp " + nf.format(Math.round(payoutSaldo)));

        // Prefill nilai/galon dari harga jual produk pertama (kalau ada).
        List<Product> products = productDao.getAll();
        if (!products.isEmpty()) etPayoutNilai.setText(String.valueOf(Math.round(products.get(0).getHargaJual())));

        com.google.android.material.button.MaterialButton btnSimpan = findViewById(R.id.btnSimpan);
        findViewById(R.id.btnSimpanMore).setVisibility(View.GONE);   // payout: tak ada "Selesaikan"
        btnSimpan.setText("Cairkan");

        togglePayoutType.addOnButtonCheckedListener((g, checkedId, isChecked) -> {
            if (!isChecked) return;
            if (checkedId == R.id.btnPayoutAir) {
                // "Air Minum": pencairan diproses lewat layar Transaksi Baru (pilih produk asli),
                // jadi kosongkan + sembunyikan form galon & kartu total di panel ini, dan ubah
                // tombol jadi "Cairkan Sebagai Air Minum" (navigate, bukan simpan langsung).
                etPayoutGalonQty.setText("");
                etPayoutNilai.setText("");
                tvPayoutTotal.setText("");
                layoutPayoutAir.setVisibility(View.GONE);
                tilPayoutNominal.setVisibility(View.GONE);
                btnSimpan.setText("Cairkan Sebagai Air Minum");
            } else {
                layoutPayoutAir.setVisibility(View.GONE);
                tilPayoutNominal.setVisibility(View.VISIBLE);
                btnSimpan.setText("Cairkan");
            }
        });

        TextWatcher airWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                int qty = parseIntOr(etPayoutGalonQty, 0);
                double nilai = parseDoubleOr(etPayoutNilai, 0);
                tvPayoutTotal.setText("Total dipotong: Rp " + nf.format(Math.round(qty * nilai)));
            }
        };
        etPayoutGalonQty.addTextChangedListener(airWatcher);
        etPayoutNilai.addTextChangedListener(airWatcher);
        airWatcher.afterTextChanged(null);

        btnSimpan.setOnClickListener(v -> {
            if (togglePayoutType.getCheckedButtonId() == R.id.btnPayoutAir) {
                // Cairkan sebagai air minum → buka Transaksi Baru dengan reseller sebagai pelanggan
                // (nama pelanggan sudah terisi, saldonya langsung dipakai). UANG tetap disimpan di sini.
                startActivity(new Intent(this, TransactionActivity.class)
                        .putExtra("customer_id", selectedCustomerId)
                        .putExtra("use_saldo", true));
                finish();
            } else {
                trySavePayout();
            }
        });
    }

    /** Simpan pencairan komisi (hybrid): AIR = transaksi galon (gratis, potong stok lewat
     *  riwayat jual), UANG = pengeluaran depot. Keduanya catat reseller_withdrawal + buka struk. */
    private void trySavePayout() {
        if (savingTrx) return;   // ketuk ganda "Cairkan" → jangan catat pengeluaran + pencairan dua kali
        // Saldo dari Intent = angka saat Detail Reseller dibuka; bisa sudah dicairkan / dipakai membayar
        // order sejak itu → baca ulang tepat sebelum menulis (rumus yang sama dengan layar itu).
        boolean online = new com.crowja.damiupos.sync.SyncSettings(settingsDao).isEnrolled();
        payoutSaldo = customerDao.mergedResellerSaldo(selectedCustomerId, online);
        if (payoutSaldo <= 0) { Toast.makeText(this, "Saldo komisi belum ada untuk dicairkan", Toast.LENGTH_SHORT).show(); return; }
        NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
        boolean air = togglePayoutType.getCheckedButtonId() == R.id.btnPayoutAir;
        String note = etPayoutNote.getText() != null ? etPayoutNote.getText().toString().trim() : "";
        com.crowja.damiupos.db.ResellerWithdrawalDao wdDao =
                new com.crowja.damiupos.db.ResellerWithdrawalDao(DatabaseHelper.getInstance(this));

        Intent r = new Intent(this, ReceiptActivity.class);
        r.putExtra(ReceiptActivity.EXTRA_IS_KOMISI_PAYOUT, true);
        r.putExtra(ReceiptActivity.EXTRA_RESELLER_NAME, selectedCustomerName);
        r.putExtra(ReceiptActivity.EXTRA_CUSTOMER_NAME, selectedCustomerName);
        r.putExtra(ReceiptActivity.EXTRA_CUSTOMER_PHONE, selectedCustomerPhone);
        r.putExtra(ReceiptActivity.EXTRA_CUSTOMER_ID, selectedCustomerId);
        r.putExtra(ReceiptActivity.EXTRA_SALDO_BEFORE, payoutSaldo);

        if (air) {
            int qty = parseIntOr(etPayoutGalonQty, 0);
            double nilai = parseDoubleOr(etPayoutNilai, 0);
            double total = qty * nilai;
            if (qty <= 0) { etPayoutGalonQty.setError("Minimal 1 galon"); return; }
            if (nilai <= 0) { etPayoutNilai.setError("Nilai per galon wajib diisi"); return; }
            if (total > payoutSaldo) { etPayoutGalonQty.setError("Melebihi saldo (Rp " + nf.format(Math.round(payoutSaldo)) + ")"); return; }

            // Transaksi galon (gratis, dibayar dari komisi) — masuk riwayat, ditandai marker.
            Transaction trx = new Transaction();
            trx.setCustomerId(selectedCustomerId);
            trx.setType(Transaction.TYPE_JUAL);
            trx.setJumlahGalon(qty);
            trx.setHargaPerGalon(0);
            trx.setTotalHarga(0);
            trx.setOngkir(0);
            trx.setOngkirType(Transaction.ONGKIR_NONE);
            trx.setGalonOwnership(Transaction.OWNERSHIP_BAWA_SENDIRI); // tak ada botol keluar
            if (selectedTrxDate != null) trx.setTanggal(selectedTrxDate);
            List<Product> products = productDao.getAll();
            if (!products.isEmpty()) {
                Product p = products.get(0);
                List<TransactionItem> its = new ArrayList<>();
                its.add(new TransactionItem(p.getId(), p.getName(), qty, 0));
                trx.setItems(its);
                trx.setProductId(p.getId());
            }
            String catatan = "[PENCAIRAN KOMISI] " + qty + " galon (nilai Rp " + nf.format(Math.round(total)) + ")";
            if (!note.isEmpty()) catatan += " — " + note;
            trx.setCatatan(catatan);
            // Satu transaksi DB: air keluar tanpa potongan saldo (atau sebaliknya) membuat komisi terbayar dua kali.
            savingTrx = true;
            View btnCairkanAir = findViewById(R.id.btnSimpan);
            btnCairkanAir.setEnabled(false);
            Exception airFailure = null;
            android.database.sqlite.SQLiteDatabase airDb = DatabaseHelper.getInstance(this).getWritableDatabase();
            try {
                airDb.beginTransaction();
                try {
                    long trxId = transactionDao.insert(trx);
                    long wdId = trxId > 0 ? wdDao.insertForSale(selectedCustomerId,
                            com.crowja.damiupos.db.ResellerWithdrawalDao.TYPE_AIR, qty, total, note,
                            transactionDao.getSyncUuidById(trxId)) : -1;
                    if (wdId <= 0) throw new IllegalStateException("baris pencairan air tidak tertulis");
                    airDb.setTransactionSuccessful();
                } finally {
                    airDb.endTransaction();
                }
            } catch (Exception e) {
                airFailure = e;
            }
            if (airFailure != null) {
                savingTrx = false;
                btnCairkanAir.setEnabled(true);
                android.util.Log.e("TransactionActivity", "trySavePayout air gagal", airFailure);
                Toast.makeText(this, "Pencairan gagal disimpan — tidak ada yang tercatat. Coba lagi.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());

            r.putExtra(ReceiptActivity.EXTRA_PAYOUT_TYPE, "AIR");
            r.putExtra(ReceiptActivity.EXTRA_PAYOUT_GALON, qty);
            r.putExtra(ReceiptActivity.EXTRA_PAYOUT_NILAI, nilai);
            r.putExtra(ReceiptActivity.EXTRA_PAYOUT_AMOUNT, total);
            r.putExtra(ReceiptActivity.EXTRA_SALDO_AFTER, payoutSaldo - total);
            Toast.makeText(this, "Dicairkan " + qty + " galon air (Rp " + nf.format(Math.round(total)) + ")", Toast.LENGTH_LONG).show();
        } else {
            double nominal = parseDoubleOr(etPayoutNominal, 0);
            if (nominal <= 0) { etPayoutNominal.setError("Nominal wajib diisi"); return; }
            if (nominal > payoutSaldo) { etPayoutNominal.setError("Melebihi saldo (Rp " + nf.format(Math.round(payoutSaldo)) + ")"); return; }

            // Pencairan tunai = pengeluaran depot + reseller_withdrawal.
            String expName = "Komisi Reseller" + (selectedCustomerName != null && !selectedCustomerName.isEmpty() ? " - " + selectedCustomerName : "");
            String expNote = "[PENCAIRAN KOMISI] Pencairan komisi reseller (uang tunai)" + (!note.isEmpty() ? " — " + note : "");
            // Keduanya dalam SATU transaksi DB: pengeluaran tanpa pencairan (atau sebaliknya) membuat kas &
            // saldo komisi tak lagi cocok.
            savingTrx = true;
            View btnCairkan = findViewById(R.id.btnSimpan);
            btnCairkan.setEnabled(false);
            Exception failure = null;
            android.database.sqlite.SQLiteDatabase db = DatabaseHelper.getInstance(this).getWritableDatabase();
            try {
                db.beginTransaction();
                try {
                    long expId = new com.crowja.damiupos.db.ExpenseDao(DatabaseHelper.getInstance(this))
                            .insert(new com.crowja.damiupos.model.Expense(expName, nominal, null, expNote));
                    long wdId = expId > 0 ? wdDao.insert(selectedCustomerId,
                            com.crowja.damiupos.db.ResellerWithdrawalDao.TYPE_UANG, 0, nominal, note, expId) : -1;
                    if (wdId <= 0) throw new IllegalStateException("baris pencairan tidak tertulis");
                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
            } catch (Exception e) {
                failure = e;
            }
            if (failure != null) {
                savingTrx = false;
                btnCairkan.setEnabled(true);
                android.util.Log.e("TransactionActivity", "trySavePayout gagal", failure);
                Toast.makeText(this, "Pencairan gagal disimpan — tidak ada yang tercatat. Coba lagi.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());

            r.putExtra(ReceiptActivity.EXTRA_PAYOUT_TYPE, "UANG");
            r.putExtra(ReceiptActivity.EXTRA_PAYOUT_AMOUNT, nominal);
            r.putExtra(ReceiptActivity.EXTRA_SALDO_AFTER, payoutSaldo - nominal);
            Toast.makeText(this, "Dicairkan Rp " + nf.format(Math.round(nominal)), Toast.LENGTH_LONG).show();
        }
        startActivity(r);
        finish();
    }

    /**
     * Tambahkan items hasil parser AI/regex dari OrderInbox ke form
     * transaksi. Match nama produk parser ke produk DB:
     * <ol>
     *   <li>Exact match (case-insensitive)</li>
     *   <li>Substring match (mis. "RO" → produk "Aqua RO 19L")</li>
     * </ol>
     * Item yang tidak match produk DB di-skip — user bisa tambah manual.
     */
    private void prefillItemsFromInbox(String parsedJson) {
        com.crowja.damiupos.wa.ParsedOrder parsed =
                com.crowja.damiupos.wa.ParsedOrder.fromJson(parsedJson);
        if (parsed.items.isEmpty()) return;

        List<Product> all = productDao.getAll();
        int matched = 0;
        int unmatched = 0;
        boolean bottleOrder = com.crowja.damiupos.wa.ParsedOrder.TYPE_JUAL_BOTOL.equals(parsed.type);
        int bottleQty = 0;
        for (com.crowja.damiupos.wa.ParsedOrder.Item it : parsed.items) {
            if (it.qty <= 0 || it.product == null || it.product.isEmpty()) continue;
            // 🍶 Botol galon (nama botol, atau seluruh isi pesanan JUAL_BOTOL lama) → baris botol, bukan air.
            if (bottleOrder || TransactionItem.isBottleName(it.product)) {
                bottleQty += it.qty;
                matched++;
                continue;
            }
            Product match = findProductForLabel(it.product, all);
            // Set jumlah pada baris entri produk yang cocok. Harga dibiarkan
            // pakai default produk (sudah ter-prefill saat build).
            if (match != null && applyQtyToEntry(match.getId(), it.qty)) {
                matched++;
            } else {
                unmatched++;
            }
        }

        if (bottleQty > 0) setBottleQty(bottleQty, true);
        if (matched > 0) userEditedKembali = false;

        if (unmatched > 0) {
            String msg = all.isEmpty()
                    ? "Belum ada Jenis Air di DB — atur item manual setelah menambah produk."
                    : unmatched + " item dari pesanan tidak cocok dengan Jenis Air — atur jumlahnya manual.";
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        }
    }

    /** Set jumlah (pcs) pada baris entri produk dengan id tertentu. */
    private boolean applyQtyToEntry(long productId, int qty) {
        for (ProductEntry pe : productEntries) {
            if (pe.product.getId() == productId) {
                pe.etQty.setText(String.valueOf(qty));
                return true;
            }
        }
        return false;
    }

    /**
     * Cari produk DB yang cocok dengan label parsed.
     * Strategi: exact (case-insensitive) → substring keduanya arah.
     */
    private static Product findProductForLabel(String label, List<Product> all) {
        if (label == null) return null;
        String needle = label.trim().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) return null;
        // "Botol Galon" bukan jenis air — jangan dicocokkan ke produk ber-nama "Galon" (substring).
        if (TransactionItem.isBottleName(label)) return null;
        // 1. Exact match
        for (Product p : all) {
            if (p.getName() != null && p.getName().equalsIgnoreCase(label)) {
                return p;
            }
        }
        // 2. Produk DB nama-nya contains label (mis. label "RO" → "Aqua RO 19L")
        for (Product p : all) {
            if (p.getName() != null
                    && p.getName().toLowerCase(Locale.ROOT).contains(needle)) {
                return p;
            }
        }
        // 3. Sebaliknya: label contains nama produk DB
        for (Product p : all) {
            if (p.getName() == null) continue;
            String pn = p.getName().toLowerCase(Locale.ROOT);
            if (!pn.isEmpty() && needle.contains(pn)) return p;
        }
        return null;
    }

    private void updateTypeUI() {
        boolean isJual = isJualSelected();
        // 🧺 Bagi ke beberapa lokasi hanya untuk Jual Air → pindah ke jenis lain mematikannya (form
        // order tunggal dipulihkan oleh cabang di bawah).
        if (multiLocMode && !isJual) {
            multiLocMode = false;
            checkoutParts.clear();
            splitOtherDeviceConfirmed[0] = false;
            Toast.makeText(this, "🧺 Pembagian lokasi dibatalkan — hanya untuk Jual Air", Toast.LENGTH_SHORT).show();
        }
        if (isJual) {
            cardItems.setVisibility(View.VISIBLE);
            cardKembali.setVisibility(View.VISIBLE);
            tilJumlahKembali.setHint("Jumlah Botol Galon Kembali");
            ongkirModeContainer.setVisibility(View.VISIBLE);
            returnModeContainer.setVisibility(View.GONE);
            gantiRugiContainer.setVisibility(View.GONE);
            cardOwnership.setVisibility(View.VISIBLE);
            updateOngkirUI();
            updateOwnershipUI();
        } else {
            cardItems.setVisibility(View.GONE);
            cardKembali.setVisibility(View.VISIBLE);
            tilJumlahKembali.setHint("Jumlah Botol Galon Kembali");
            tilOngkir.setVisibility(View.GONE);
            ongkirModeContainer.setVisibility(View.GONE);
            returnModeContainer.setVisibility(View.VISIBLE);
            cardOwnership.setVisibility(View.GONE);
            updateReturnModeUI();
        }
        // Reseller afiliasi hanya relevan untuk transaksi JUAL air.
        if (cardReseller != null) {
            cardReseller.setVisibility(isJual ? View.VISIBLE : View.GONE);
        }
        if (tilKomisiGalon != null) {
            tilKomisiGalon.setVisibility(komisiAdmin && !isJual ? View.VISIBLE : View.GONE);
        }
        // ⚡ Tandai Prioritas: JUAL air saja (cermin doSave() yang hanya menstempelnya untuk isJual).
        // Reset centang saat disembunyikan — checkbox TETAP hidup di memori walau View-nya GONE, jadi
        // tanpa ini centangan dari mode JUAL bisa "menempel" senyap ke KEMBALI berikutnya.
        if (cardPrioritas != null) {
            cardPrioritas.setVisibility(isJual ? View.VISIBLE : View.GONE);
            if (!isJual && cbPrioritas != null && cbPrioritas.isChecked()) {
                cbPrioritas.setChecked(false);
            }
        }
        updateKirimKeCard();     // "Kirim ke" untuk JUAL, "Lokasi Penjemputan" untuk KEMBALI
        refreshUseSaldoCard();   // "Gunakan Saldo Komisi" hanya untuk JUAL
        // "Perangkat yang ditugaskan" hanya untuk JUAL air & role staf/marketing/SPV (bukan pencairan komisi).
        // 🧺 Mode bagi lokasi: perangkat dipilih PER LOKASI di lembar pembagian, bukan di kartu ini.
        if (cardAssignDevice != null) {
            boolean kembali = toggleType.getCheckedButtonId() == R.id.btnTypeKembali;
            cardAssignDevice.setVisibility((isJual || kembali) && assignDeviceEligible && !payoutMode
                    && !multiLocMode ? View.VISIBLE : View.GONE);
        }
        // Pesanan Tertunda: JUAL air saja (KEMBALI tak diantrikan di HP sama sekali —
        // tak ada antrian aktif untuk "ditunda"), bukan mode payout/promosi (akuisisi di lokasi).
        if (btnTertunda != null) {
            btnTertunda.setVisibility(isJual && !payoutMode && !promosiMode ? View.VISIBLE : View.GONE);
        }
        applySplitVisibility();
        updateTotal();
        refreshSaleOptions();
    }

    /** "Perangkat yang ditugaskan" (staf/marketing/SPV): siapkan picker perangkat penangan. Item 0 =
     *  "Perangkat ini" (tanpa penugasan). Hanya untuk role staf/marketing/SPV; visibilitas kartu
     *  diatur updateTypeUI (JUAL saja). */
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private void setupAssignDeviceCard() {
        cardAssignDevice = findViewById(R.id.cardAssignDevice);
        spinnerAssignDevice = findViewById(R.id.spinnerAssignDevice);
        if (cardAssignDevice == null || spinnerAssignDevice == null) return;

        com.crowja.damiupos.model.User cur = settingsDao.getCurrentUserId() > 0
                ? new com.crowja.damiupos.db.UserDao(DatabaseHelper.getInstance(this)).getById(settingsDao.getCurrentUserId())
                : null;
        // ADMIN ikut boleh menargetkan perangkat penangan (permintaan owner 2026-08-27): dia yang
        // membagi pesanan dari kantor. Staf tetap dipertahankan — kemampuan lama, tak ada yang minta
        // dicabut.
        assignDeviceEligible = cur != null
                && (cur.isAdmin() || cur.isMarketing() || cur.isSpv() || cur.isStaf());
        // assignDefaultSelf = perlu KONFIRMASI saat mengalihkan ke staf lain, karena kredit galon /
        // komisi ikut berpindah dan role ini biasanya mencatat untuk dirinya sendiri. Admin & SPV
        // SENGAJA tidak masuk: bagi mereka menugaskan ke perangkat lain justru pekerjaan normal,
        // jadi popup konfirmasi tiap kali cuma jadi gangguan.
        assignDefaultSelf = cur != null && (cur.isMarketing() || cur.isStaf());
        assignPresetSelf = getIntent().getBooleanExtra(EXTRA_ASSIGN_SELF, false);
        if (!assignDeviceEligible) {
            cardAssignDevice.setVisibility(View.GONE);
            return;
        }
        populateAssignSpinner();
        // Visibilitas awal (updateTypeUI awal berjalan sebelum eligibility diset saat onCreate).
        cardAssignDevice.setVisibility((isJualSelected() || toggleType.getCheckedButtonId() == R.id.btnTypeKembali)
                && !payoutMode ? View.VISIBLE : View.GONE);

        // Konfirmasi alih-penugasan (MARKETING): sentuhan menandai AKSI USER; setSelection programatik
        // (populate / roster refresh) TIDAK. Saat user memilih perangkat/staf LAIN (pos>0) → popup YA/BATAL.
        assignPrevPos = spinnerAssignDevice.getSelectedItemPosition();
        spinnerAssignDevice.setOnTouchListener((v, ev) -> { assignUserTouched = true; return false; });
        spinnerAssignDevice.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                refreshSaleOptions();
                if (suppressAssignConfirm) { suppressAssignConfirm = false; assignPrevPos = pos; return; }
                boolean isOpenDispatch = pos > 0 && pos < assignUuids.size()
                        && OPEN_DISPATCH_TARGET.equals(assignUuids.get(pos));
                if (assignUserTouched && isOpenDispatch) {
                    // Murni informasional (bukan "alih ke staf lain" — tak ada staf spesifik di sini).
                    assignUserTouched = false;
                    assignPrevPos = pos;
                    showOpenDispatchExplainer();
                } else if (assignUserTouched && assignDefaultSelf && pos > 0) {
                    assignUserTouched = false;
                    confirmAssignToOtherStaff(pos);
                } else {
                    assignUserTouched = false;
                    assignPrevPos = pos;
                }
            }

            @Override public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });

        refreshAssignRosterAsync();   // segarkan roster dari server (best-effort) untuk first-run
    }

    /** Konfirmasi MARKETING mengalihkan penugasan transaksi ke perangkat/staf LAIN (bukan diri sendiri):
     *  YA menetapkan pilihan; BATAL mengembalikan ke pilihan semula — agar kredit galon/komisi tidak
     *  berpindah tanpa disadari. */
    private void confirmAssignToOtherStaff(final int pos) {
        final int fromPos = assignPrevPos;
        String staffLabel = String.valueOf(spinnerAssignDevice.getItemAtPosition(pos));
        new AlertDialog.Builder(this)
                .setTitle("Alihkan Penugasan ke Staf Lain?")
                .setMessage("Transaksi ini akan DITUGASKAN ke \"" + staffLabel + "\" — bukan kamu sendiri.\n\n"
                        + "Kredit galon & komisi transaksi ini akan masuk ke sana, bukan ke kamu. Lanjutkan?")
                .setCancelable(false)
                .setPositiveButton("YA", (d, w) -> assignPrevPos = pos)
                .setNegativeButton("BATAL", (d, w) -> {
                    suppressAssignConfirm = true;
                    spinnerAssignDevice.setSelection(fromPos);   // kembalikan ke pilihan semula
                })
                .show();
    }

    /** Penjelasan "Pesanan Terbuka" (lelang) — tampil begitu operator MEMILIH opsi ini di picker
     *  penugasan. Murni informasional; operator boleh mengganti pilihan lagi kapan saja sebelum simpan. */
    private void showOpenDispatchExplainer() {
        new AlertDialog.Builder(this)
                .setTitle("🎲 Pesanan Terbuka (Lelang)")
                .setMessage("Order ini tidak diarahkan ke satu perangkat. Semua staf yang mencentang "
                        + "\"Antrian Perangkat Lain\" di HP-nya akan melihatnya berkedip di antrian delivery "
                        + "dengan stopwatch berjalan.\n\n"
                        + "Staf mana pun boleh menekan \"Ambil Alih\" untuk mengklaimnya — begitu diklaim, "
                        + "order langsung hilang dari layar staf lain dan masuk antrian staf yang mengklaim.")
                .setPositiveButton("Mengerti", null)
                .show();
    }

    /** Isi spinner dari roster cache (/api/me). Pertahankan pilihan uuid saat ini bila masih ada
     *  (dipanggil ulang setelah refresh async). Perangkat sendiri tak diulang (sudah = "Perangkat ini"). */
    private void populateAssignSpinner() {
        if (spinnerAssignDevice == null) return;
        assignUserTouched = false;   // setSelection di bawah = programatik, jangan picu konfirmasi
        SyncSettings cfg = new SyncSettings(settingsDao);
        String myUuid = cfg.getDeviceUuid();
        String prev = selectedAssignUuid();   // pertahankan pilihan lintas repopulate

        assignUuids.clear();
        java.util.List<String> labels = new java.util.ArrayList<>();
        assignUuids.add(null);                 // item 0 = perangkat ini (tanpa penugasan)
        labels.add("Perangkat ini");
        try {
            org.json.JSONArray arr = new org.json.JSONArray(cfg.getDeviceRoster());
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject d = arr.optJSONObject(i);
                if (d == null) continue;
                String uuid = d.optString("uuid", "");
                String name = d.optString("name", "Perangkat");
                if (uuid.isEmpty() || uuid.equals(myUuid)) continue;
                assignUuids.add(uuid);
                labels.add(name);
            }
        } catch (Exception ignored) {}
        // "Pesanan Terbuka" (lelang): TANPA perangkat tujuan spesifik — staf perangkat mana pun
        // (yang mencentang "Antrian Perangkat Lain") boleh mengklaimnya via "Ambil Alih".
        assignUuids.add(OPEN_DISPATCH_TARGET);
        labels.add("🎲 Pesanan Terbuka (Lelang)");

        android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, labels);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerAssignDevice.setAdapter(ad);
        int keep = prev != null ? assignUuids.indexOf(prev) : 0;
        spinnerAssignDevice.setSelection(keep >= 0 ? keep : 0);
        refreshSaleOptions();
    }

    /** Default picker ke perangkat WILAYAH pelanggan terpilih. Hanya bila picker masih di posisi 0
     *  (belum dipilih manual) → hormati pilihan manual. Diam bila tanpa config/koordinat, atau
     *  wilayah = perangkat ini (default "Perangkat ini" sudah benar). */
    private void selectWilayahDefaultDevice() {
        if (!assignDeviceEligible || spinnerAssignDevice == null) return;
        // Ambil galon saja tak pernah diarahkan otomatis ke perangkat wilayah — batalkan pilihan otomatis tadi.
        if (toggleType.getCheckedButtonId() == R.id.btnTypeKembali) {
            if (assignAutoPos > 0 && spinnerAssignDevice.getSelectedItemPosition() == assignAutoPos) {
                spinnerAssignDevice.setSelection(0);
                refreshSaleOptions();
            }
            assignAutoPos = 0;
            return;
        }
        // STAF & MARKETING: default penugasan = DIRI SENDIRI — jangan auto-route ke perangkat
        // wilayah/override. Mereka memilih perangkat/staf lain secara SADAR (lewat picker +
        // konfirmasi), bukan otomatis. SPV tetap auto-route (peran dispatch/koordinasi tim).
        if (assignDefaultSelf || assignPresetSelf) return;
        if (spinnerAssignDevice.getSelectedItemPosition() != 0) return;   // sudah dipilih manual
        SyncSettings cfg = new SyncSettings(settingsDao);
        // Override penugasan pelanggan (di-set web) MENGALAHKAN wilayah; kalau kosong, pakai wilayah
        // dari koordinat. Override berlaku walau pelanggan belum berkoordinat. Nilainya sudah di-cache
        // (MERGED) saat pelanggan dipilih — tak perlu query ulang di sini.
        String override = selectedAssignOverride;
        String dev;
        if (override != null && !override.trim().isEmpty()) {
            dev = override.trim();
        } else {
            if (selectedWLat == 0 && selectedWLng == 0) return;   // tanpa koordinat & tanpa override
            dev = Wilayah.deviceForCoord(cfg.getBranchCenter(), cfg.getWilayahZones(), selectedWLat, selectedWLng);
        }
        if (dev == null || dev.equals(cfg.getDeviceUuid())) return;
        int idx = assignUuids.indexOf(dev);
        if (idx > 0) {
            assignAutoPos = idx;
            spinnerAssignDevice.setSelection(idx);
            refreshSaleOptions();
        }
    }

    /** uuid perangkat yang sedang dipilih di picker, atau null (= "Perangkat ini"). */
    // ---- Konfirmasi "di luar wilayah" saat order dikirim ke perangkat LAIN yang tak menerima wilayahnya ----
    private boolean regionConfirmed = false;

    /**
     * Pesan konfirmasi bila perangkat tujuan $target TIDAK menerima wilayah titik ini (wilayah sendiri + "Wilayah
     * tambahan" dari roster /me → accepts_wilayah_of); null bila tak perlu tanya (diri sendiri, Pesanan Terbuka,
     * wilayah tak diketahui, atau roster lama tanpa data itu).
     */
    private String regionMismatchMessage(String target, double lat, double lng) {
        if (target == null || target.trim().isEmpty() || OPEN_DISPATCH_TARGET.equals(target)) return null;
        SyncSettings cfg = new SyncSettings(settingsDao);
        if (target.equals(cfg.getDeviceUuid())) return null;
        String owner = (selectedAssignOverride != null && !selectedAssignOverride.trim().isEmpty())
                ? selectedAssignOverride.trim()
                : Wilayah.deviceForCoord(cfg.getBranchCenter(), cfg.getWilayahZones(), lat, lng);
        if (owner == null || owner.isEmpty() || owner.equals(target)) return null;
        try {
            org.json.JSONArray arr = new org.json.JSONArray(cfg.getDeviceRoster());
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject o = arr.optJSONObject(i);
                if (o == null || !target.equals(o.optString("uuid"))) continue;
                org.json.JSONArray acc = o.optJSONArray("accepts_wilayah_of");
                if (acc == null) return null;   // roster lama → tak bisa menilai
                for (int k = 0; k < acc.length(); k++) if (owner.equals(acc.optString(k))) return null;
                String name = o.optString("name", "perangkat tujuan");
                return "Order ini di luar wilayah " + name + ". Tetap kirim ke " + name + "?";
            }
        } catch (Exception ignored) { }
        return null;
    }

    private void confirmRegionThen(String message, Runnable proceed) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("📍 Di luar wilayah")
                .setMessage(message)
                .setPositiveButton("Ya, kirim", (d, w) -> { regionConfirmed = true; proceed.run(); })
                .setNegativeButton("Batal", (d, w) -> revealSaleField(multiLocMode ? null : cardAssignDevice))
                .show();
    }

    private String selectedAssignUuid() {
        if (spinnerAssignDevice == null) return null;
        int pos = spinnerAssignDevice.getSelectedItemPosition();
        return pos > 0 && pos < assignUuids.size() ? assignUuids.get(pos) : null;
    }

    /** Segarkan roster perangkat cabang dari /api/me di background (best-effort), lalu isi ulang
     *  spinner — supaya perangkat cabang yang baru enroll ikut muncul tanpa menunggu heartbeat. */
    private void refreshAssignRosterAsync() {
        final SyncSettings cfg = new SyncSettings(settingsDao);
        if (!cfg.isEnabled()) return;
        new Thread(() -> {
            try {
                org.json.JSONObject r = new com.crowja.damiupos.sync.SyncApi(cfg).me();
                org.json.JSONArray devices = r.optJSONArray("devices");
                // Wilayah: cache pusat cabang + sektor agar default perangkat mengikuti wilayah pelanggan.
                org.json.JSONObject bc = r.optJSONObject("branch_center");
                cfg.setBranchCenter(bc != null ? bc.toString() : "");
                cfg.setWilayahZones(Wilayah.zonesFromMe(r));
                // 🧺 Gerbang checkout multi-lokasi dari /me yang SAMA (aturan = OnlineTasks.refreshConfig)
                // → layar ini memakai vonis server terbaru, tak menunggu siklus /me 15 menit.
                boolean coOn = SyncSettings.parseCheckoutMultiEnabled(r.opt("checkout_multi_enabled"));
                String coWhy = SyncSettings.parseCheckoutMultiBlocker(r.opt("checkout_multi_blocker"));
                if (coOn != cfg.isCheckoutMultiEnabled() || !coWhy.equals(cfg.getCheckoutMultiBlocker())) {
                    cfg.setCheckoutMultiEnabled(coOn);
                    cfg.setCheckoutMultiBlocker(coWhy);
                    runOnUiThread(this::refreshSplitEntry);
                }
                if (devices != null) {
                    cfg.setDeviceRoster(devices.toString());
                    runOnUiThread(() -> applyServerDefaults(() -> { populateAssignSpinner(); selectWilayahDefaultDevice(); }));
                }
            } catch (Throwable ignored) {}
        }).start();
    }

    private boolean isGantiRugiSelected() {
        return toggleReturnMode.getCheckedButtonId() == R.id.btnReturnGantiRugi;
    }

    private void updateReturnModeUI() {
        gantiRugiContainer.setVisibility(isGantiRugiSelected() ? View.VISIBLE : View.GONE);
    }

    private boolean isBeliSelected() {
        return toggleOwnership.getCheckedButtonId() == R.id.btnOwnershipBeli;
    }

    private boolean isBawaSendiriSelected() {
        return toggleOwnership.getCheckedButtonId() == R.id.btnOwnershipBawaSendiri;
    }

    /** Resolve current toggle into the canonical OWNERSHIP_* constant. */
    private String getSelectedOwnership() {
        int id = toggleOwnership.getCheckedButtonId();
        if (id == R.id.btnOwnershipBeli) return Transaction.OWNERSHIP_BELI;
        if (id == R.id.btnOwnershipBawaSendiri) return Transaction.OWNERSHIP_BAWA_SENDIRI;
        return Transaction.OWNERSHIP_PINJAM;
    }

    private void updateOwnershipUI() {
        // Harga botol kini di baris 🍶 Botol Galon (daftar Jual Air) — "Di Beli" hanya mengisinya.
        // "Jumlah Botol Galon Kembali" hanya relevan untuk mode PINJAM —
        //   - PINJAM: pelanggan harus kembalikan botol → field perlu
        //   - BELI:   pelanggan beli botol langsung → tidak ada yg dikembalikan
        //   - BOTOL SENDIRI: pelanggan pakai botol sendiri → tidak ada yg dikembalikan
        if (isJualSelected()) {
            boolean hideKembali = !isPinjamSelected();
            // 🧺 Mode bagi lokasi: galon kembali diisi per lokasi di lembar pembagian.
            cardKembali.setVisibility(hideKembali || multiLocMode ? View.GONE : View.VISIBLE);
            if (hideKembali) {
                syncingKembali = true;
                etJumlahKembali.setText("0");
                syncingKembali = false;
                userEditedKembali = false;
            }
        }
    }

    /** True kalau toggle ownership saat ini = "Di Pinjam". */
    private boolean isPinjamSelected() {
        return toggleOwnership.getCheckedButtonId() == R.id.btnOwnershipPinjam;
    }

    /** Pengaman Umum: "Di Pinjam" tidak pernah lolos untuk Pelanggan Umum (galon keluar/masuk
     *  tidak dicatat) — dipetakan ke "Botol Sendiri". Pelanggan lain lewat apa adanya. */
    private String umumSafeOwnership(String ownership) {
        return isUmumCustomer() && Transaction.OWNERSHIP_PINJAM.equals(ownership)
                ? Transaction.OWNERSHIP_BAWA_SENDIRI : ownership;
    }

    /**
     * Sinkronkan opsi ownership & tipe transaksi dengan pelanggan terpilih.
     *
     * <p>Pelanggan UMUM: galon keluar/masuk TIDAK dicatat — "Di Pinjam" disembunyikan
     * (pindah paksa ke "Botol Sendiri" bila sedang terpilih) dan tipe "Galon Kembali"
     * disembunyikan (pindah paksa ke "Jual Air" bila sedang terpilih). Tersisa
     * "Di Beli"/"Botol Sendiri" (+ baris 🍶 Botol Galon) — penjualan murni tanpa pencatatan
     * galon beredar. Pelanggan terdaftar: semua opsi tampil.
     */
    private void updateOwnershipButtonsForCustomer() {
        View btnPinjam = findViewById(R.id.btnOwnershipPinjam);
        View btnBawaSendiri = findViewById(R.id.btnOwnershipBawaSendiri);
        View btnKembaliType = findViewById(R.id.btnTypeKembali);
        boolean umum = isUmumCustomer();
        if (umum) {
            if (isPinjamSelected()) toggleOwnership.check(R.id.btnOwnershipBawaSendiri);
            if (toggleType.getCheckedButtonId() == R.id.btnTypeKembali) {
                toggleType.check(R.id.btnTypeJual);
            }
        }
        btnPinjam.setVisibility(umum ? View.GONE : View.VISIBLE);
        btnBawaSendiri.setVisibility(View.VISIBLE);
        if (btnKembaliType != null) {
            btnKembaliType.setVisibility(umum ? View.GONE : View.VISIBLE);
        }
    }

    /** Baris "🚰 Jenis galon" tepat di atas Catatan — opsional, hanya untuk JUAL. */
    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void addGalonTypeRow() {
        try {
            android.view.View til = (android.view.View) etCatatan.getParent().getParent();
            android.view.ViewGroup box = (android.view.ViewGroup) til.getParent();
            tvGalonTypeRow = new TextView(this);
            tvGalonTypeRow.setTextSize(14f);
            tvGalonTypeRow.setPadding(dp(12), dp(12), dp(12), dp(12));
            tvGalonTypeRow.setTextColor(0xFF0F5132);
            tvGalonTypeRow.setBackgroundResource(android.R.drawable.dialog_holo_light_frame);
            tvGalonTypeRow.setOnClickListener(v -> pickGalonType());
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(8);
            if (newSaleUi) {
                tvGalonTypeRow.setBackgroundResource(0);
                tvGalonTypeRow.setTextSize(16f);
                tvGalonTypeRow.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.gj_text_primary));
                tvGalonTypeRow.setPadding(0, 0, 0, 0);
                tvGalonTypeRow.setMinHeight(dp(48));
                tvGalonTypeRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
            }
            box.addView(tvGalonTypeRow, box.indexOfChild(til), lp);
            refreshGalonTypeRow();
        } catch (Exception ignored) {
            tvGalonTypeRow = null;
        }
    }

    private void refreshGalonTypeRow() {
        if (tvGalonTypeRow == null) return;
        tvGalonTypeRow.setVisibility(isJualSelected() ? android.view.View.VISIBLE : android.view.View.GONE);
        String label;
        if (galonTypePick == null) {
            label = "Keran (bawaan)";
        } else if (GalonTypeUi.CAMPUR.equals(galonTypePick)) {
            label = galonSpecPick != null && !galonSpecPick.isEmpty()
                    ? GalonTypeUi.summary(galonTypePick, "staff", galonSpecPick) : "Campur";
        } else {
            label = GalonTypeUi.label(galonTypePick);
        }
        if (newSaleUi) {
            SpannableStringBuilder sb = new SpannableStringBuilder("Jenis galon: " + label);
            appendStyled(sb, "   Ubah ›", androidx.core.content.ContextCompat.getColor(this, R.color.gj_primary), true, 1f);
            tvGalonTypeRow.setText(sb);
        } else {
            tvGalonTypeRow.setText("🚰 Jenis galon: " + label + "  ·  ketuk untuk ubah (opsional)");
        }
        refreshSaleOptions();
    }

    /** Jumlah galon berbayar per slug produk di keranjang (Campur wajib cocok dengan ini). */
    private java.util.LinkedHashMap<String, Integer> currentSlugQty() {
        java.util.LinkedHashMap<String, Integer> m = new java.util.LinkedHashMap<>();
        com.crowja.damiupos.db.ProductDao pd = new com.crowja.damiupos.db.ProductDao(DatabaseHelper.getInstance(this));
        for (TransactionItem it : items) {
            if (it == null || it.jumlah <= 0 || it.isBottle()) continue;   // 🍶 botol bukan jenis galon air
            String slug = null;
            com.crowja.damiupos.model.Product p = it.productId > 0 ? pd.getById(it.productId) : null;
            if (p != null && p.getSlug() != null && !p.getSlug().trim().isEmpty()) slug = p.getSlug().trim();
            if (slug == null) slug = it.productName != null && !it.productName.isEmpty() ? it.productName : "Produk";
            m.merge(slug, it.jumlah, Integer::sum);
        }
        return m;
    }

    private void pickGalonType() {
        java.util.LinkedHashMap<String, Integer> q = currentSlugQty();
        GalonTypePicker.show(this, "pesanan ini", q, galonTypePick, galonSpecPick, (type, spec) -> {
            galonTypePick = type;
            galonSpecPick = spec;
            refreshGalonTypeRow();
        });
    }

    /** Campur dengan rincian yang tak lagi cocok dengan keranjang (item diubah sesudah memilih) → tanpa rincian. */
    private String effectiveGalonSpec() {
        if (!GalonTypeUi.CAMPUR.equals(galonTypePick) || galonSpecPick == null) return null;
        java.util.Map<String, java.util.LinkedHashMap<String, Integer>> bySlug = GalonTypeUi.specBySlug(galonSpecPick);
        java.util.LinkedHashMap<String, Integer> want = currentSlugQty();
        if (bySlug.size() != want.size()) return null;
        for (java.util.Map.Entry<String, Integer> e : want.entrySet()) {
            java.util.LinkedHashMap<String, Integer> have = bySlug.get(e.getKey().trim().toUpperCase(java.util.Locale.US));
            if (have == null) return null;
            int sum = 0;
            for (int v : have.values()) sum += v;
            if (sum != e.getValue()) return null;
        }
        return galonSpecPick;
    }

    private boolean isJualSelected() {
        return toggleType.getCheckedButtonId() == R.id.btnTypeJual;
    }

    private boolean isKembaliSelected() {
        return toggleType.getCheckedButtonId() == R.id.btnTypeKembali;
    }

    private String getSelectedOngkirType() {
        int id = toggleOngkirMode.getCheckedButtonId();
        if (id == R.id.btnOngkirNone) return Transaction.ONGKIR_NONE;
        if (id == R.id.btnOngkirBorongan) return Transaction.ONGKIR_BORONGAN;
        return Transaction.ONGKIR_PER_GALON;
    }

    private void updateOngkirUI() {
        // Mode ongkir berubah → total ongkir berubah, konfirmasi ketidakcocokan yang lama gugur.
        ongkirAcknowledged = false;
        String mode = getSelectedOngkirType();
        if (Transaction.ONGKIR_NONE.equals(mode)) {
            tilOngkir.setVisibility(View.GONE);
            userEditedOngkir = false;
        } else {
            tilOngkir.setVisibility(View.VISIBLE);
            if (Transaction.ONGKIR_BORONGAN.equals(mode)) {
                tilOngkir.setHint(newSaleUi ? "Ongkos kirim borongan" : "Ongkos Kirim Borongan");
                userEditedOngkir = false;
                applyBoronganDefault();
            } else {
                tilOngkir.setHint(newSaleUi ? "Ongkos kirim per galon" : "Ongkos Kirim / Botol Galon");
                userEditedOngkir = false;
                // Tarif lokasi tujuan menang atas tarif default Pengaturan.
                double defaultOngkir = selectedOngkirRate > 0
                        ? selectedOngkirRate : settingsDao.getDefaultOngkir();
                syncingOngkir = true;
                etOngkir.setText(defaultOngkir > 0
                        ? String.valueOf((long) defaultOngkir) : "");
                syncingOngkir = false;
            }
        }
        // 🧺 Mode bagi lokasi: ongkir diatur per lokasi — nominal order tunggal tetap tersembunyi
        // walau mode ongkirnya diubah programatik (mis. tarif dari order-insights server).
        if (multiLocMode) tilOngkir.setVisibility(View.GONE);
        updateTotal();
    }

    /** Galon AIR di keranjang (baris 🍶 botol tidak dihitung — ongkir per galon, borongan, kembali). */
    private int getTotalJumlah() {
        return TransactionItem.waterQty(items);
    }

    private void applyBoronganDefault() {
        double defaultOngkir = settingsDao.getDefaultOngkir();
        double borongan = getTotalJumlah() * defaultOngkir;
        syncingOngkir = true;
        etOngkir.setText(borongan > 0 ? String.valueOf((long) borongan) : "");
        syncingOngkir = false;
    }

    /** Diskon berlaku? Hanya JUAL satu lokasi yang bukan promosi gratis (cermin form web). */
    private boolean diskonActive() {
        return isJualSelected() && !multiLocMode
                && !(promosiMode && isPromosiGratis());
    }

    /** Diskon nominal dari form, dipagari 0 … total kotor (sama dgn TransactionController::clampDiskon). */
    private double diskonFor(double gross) {
        if (etDiskon == null || !diskonActive()) return 0;
        double d = parseDoubleOr(etDiskon, 0);
        return Math.max(0, Math.min(d, Math.max(0, gross)));
    }

    private void updateTotal() {
        hitungTotal();
        refreshSaleOptions();
    }

    /** Diskon yang dipotong di total terakhir, untuk ringkasan "Opsi lain". */
    private double lastJualDiskon = 0;

    private void hitungTotal() {
        if (tilDiskon != null) tilDiskon.setVisibility(diskonActive() ? View.VISIBLE : View.GONE);
        if (!isJualSelected()) {
            // KEMBALI mode
            NumberFormat nfK = NumberFormat.getInstance(new Locale("id", "ID"));
            if (!isGantiRugiSelected()) {
                // Dikembalikan: tidak ada biaya, total selalu 0
                tvTotalHarga.setText("Rp 0");
                return;
            }
            // Ganti rugi: total = jumlah_rusak * harga ganti rugi
            double harga = parseDoubleOr(etHargaGantiRugi, 0);
            int jumlahKembali = parseIntOr(etJumlahKembali, 0);
            int jumlahRusak = parseIntOr(etJumlahRusak, -1);
            if (jumlahRusak < 0) jumlahRusak = jumlahKembali;
            if (jumlahRusak > jumlahKembali) jumlahRusak = jumlahKembali;
            double total = harga * jumlahRusak;
            tvTotalHarga.setText("Rp " + nfK.format(total));
            return;
        }
        if (multiLocMode) {
            updateCheckoutTotal();   // 🧺 Σ total tiap lokasi (rumus order tunggal per bagian)
            return;
        }
        double subtotal = 0;
        for (TransactionItem it : items) subtotal += it.getSubtotal();

        double ongkir = 0;
        String ongkirStr = etOngkir.getText() != null
                ? etOngkir.getText().toString().trim() : "";
        if (!ongkirStr.isEmpty()) {
            try { ongkir = Double.parseDouble(ongkirStr); } catch (NumberFormatException ignored) {}
        }
        String mode = getSelectedOngkirType();
        double total;
        if (Transaction.ONGKIR_BORONGAN.equals(mode)) {
            total = subtotal + ongkir;
        } else if (Transaction.ONGKIR_NONE.equals(mode)) {
            total = subtotal;
        } else {
            total = subtotal + ongkir * getTotalJumlah();
        }
        // Botol yang dibeli sudah di subtotal (baris 🍶 Botol Galon) — tak ada lagi harga_botol × galon.
        lastJualDiskon = diskonFor(total);
        total -= lastJualDiskon;
        NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
        tvTotalHarga.setText("Rp " + nf.format(total));
        lastJualTotal = total;
        updateSisaBayar();
    }

    // --- ⚡ Tandai Prioritas ---

    private void setupPrioritasCard() {
        cardPrioritas = findViewById(R.id.cardPrioritas);
        cbPrioritas = findViewById(R.id.cbPrioritas);
        layoutPriorityReason = findViewById(R.id.layoutPriorityReason);
        etPriorityReason = findViewById(R.id.etPriorityReason);
        if (cbPrioritas == null) return;
        cbPrioritas.setOnCheckedChangeListener((b, checked) -> {
            layoutPriorityReason.setVisibility(checked ? View.VISIBLE : View.GONE);
            refreshSaleOptions();
        });
    }

    // --- Gunakan Saldo Komisi (pelanggan reseller) ---

    private void setupUseSaldoCard() {
        cardUseSaldo = findViewById(R.id.cardUseSaldo);
        cbUseSaldo = findViewById(R.id.cbUseSaldo);
        tvSaldoKomisi = findViewById(R.id.tvSaldoKomisi);
        layoutSaldoPotong = findViewById(R.id.layoutSaldoPotong);
        etSaldoDipotong = findViewById(R.id.etSaldoDipotong);
        tvSisaBayar = findViewById(R.id.tvSisaBayar);
        layoutSaldoBreakdown = findViewById(R.id.layoutSaldoBreakdown);
        tvDipotongSaldo = findViewById(R.id.tvDipotongSaldo);

        cbUseSaldo.setOnCheckedChangeListener((b, checked) -> {
            layoutSaldoPotong.setVisibility(checked ? View.VISIBLE : View.GONE);
            // Isi otomatis: potong secukupnya untuk menutup total (di dalam updateSisaBayar).
            if (checked && etSaldoDipotong.length() == 0) userEditedSaldo = false;
            updateSisaBayar();
        });
        etSaldoDipotong.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (syncingSaldo) return;
                userEditedSaldo = true;
                updateSisaBayar();
            }
        });
        etSaldoDipotong.setSaveEnabled(false);   // isian pulihan state akan terbaca sebagai ketikan staf
    }

    /** Sama dengan {@link #syncCashbackDipotong}: ikuti tagihan terkini sampai staf mengetik nominalnya sendiri. */
    private void syncSaldoDipotong() {
        if (cbUseSaldo == null || etSaldoDipotong == null || !cbUseSaldo.isChecked() || userEditedSaldo) return;
        String isi = String.valueOf(Math.max(0, Math.round(Math.min(lastJualTotal, resellerSaldo))));
        if (etSaldoDipotong.getText() != null && isi.equals(etSaldoDipotong.getText().toString())) return;
        syncingSaldo = true;
        etSaldoDipotong.setText(isi);
        syncingSaldo = false;
    }

    /** Hitung saldo komisi pelanggan terpilih & tampilkan kartu (hanya JUAL + reseller). */
    private void refreshUseSaldoCard() {
        if (cardUseSaldo == null) return;
        boolean custIsReseller = false;
        resellerSaldo = 0;
        Customer c = selectedCustomerId > 0 ? customerDao.getById(selectedCustomerId) : null;
        if (c != null && c.isReseller()) {
            custIsReseller = true;
            // Saldo gabungan server-otoritatif (lintas perangkat, = dashboard); fallback lokal offline.
            boolean online = new com.crowja.damiupos.sync.SyncSettings(settingsDao).isEnrolled();
            resellerSaldo = Math.max(0, customerDao.mergedResellerSaldo(selectedCustomerId, online));
        }
        // Reseller beli untuk DIRINYA sendiri → afiliasi otomatis = dirinya: harga reseller (komisi
        // ke harga bila aktif) berlaku, dan komisi masuk ke saldonya (reseller_id = pelanggan ini).
        // Selektor "Reseller Afiliasi" disembunyikan; pelanggan non-reseller → selektor tampil normal.
        if (cardReseller != null) {
            boolean showAfil = !payoutMode && isJualSelected() && !custIsReseller;
            cardReseller.setVisibility(showAfil ? View.VISIBLE : View.GONE);
            if (custIsReseller) {
                // Reseller beli untuk dirinya → afiliasi = dirinya sendiri.
                if (selectedResellerId != selectedCustomerId) {
                    applyAutoAffiliate(c);
                }
            } else {
                // Pelanggan biasa: kalau punya TAUTAN reseller → auto-pilih reseller rujukannya sbg afiliasi.
                long linkedId = (c != null && c.getLinkedResellerUuid() != null && !c.getLinkedResellerUuid().isEmpty())
                        ? customerDao.getIdBySyncUuid(c.getLinkedResellerUuid()) : -1;
                Customer linked = linkedId > 0 ? customerDao.getById(linkedId) : null;
                if (linked != null && linked.isReseller()) {
                    if (selectedResellerId != linkedId) applyAutoAffiliate(linked);
                } else if (autoAffiliateActive) {
                    // Ganti ke pelanggan tanpa reseller & tanpa tautan → batalkan auto-afiliasi (jangan timpa pilihan manual).
                    selectedResellerId = 0;
                    selectedResellerName = "";
                    selectedResellerAddToPrice = false;
                    selectedResellerRates = new java.util.HashMap<>();
                    autoAffiliateActive = false;
                    applyResellerPricing();
                    updateResellerLabel();
                }
            }
        }
        // Kartu "Potong Saldo Cashback": SEMUA pelanggan (mode JUAL) yang punya saldo cashback.
        // Auto-tercentang — cashback memang dimaksudkan langsung memotong pembelian berikutnya;
        // operator tetap bisa melepasnya bila pelanggan minta saldonya disimpan dulu.
        cashbackSaldo = 0;
        if (cardUseCashback != null) {
            if (!payoutMode && isJualSelected() && selectedCustomerId > 0) {
                cashbackSaldo = new com.crowja.damiupos.db.CustomerCashbackDao(DatabaseHelper.getInstance(this))
                        .balanceFor(selectedCustomerId);
            }
            if (cashbackSaldo > 0) {
                NumberFormat nfr = NumberFormat.getInstance(new Locale("id", "ID"));
                tvSaldoCashback.setText("Saldo cashback tersedia: Rp " + nfr.format(Math.round(cashbackSaldo))
                        + " — otomatis dipotong dari tagihan ini.");
                cardUseCashback.setVisibility(View.VISIBLE);
                if (cbUseCashback != null && !cbUseCashback.isChecked()) cbUseCashback.setChecked(true);
            } else {
                if (cbUseCashback != null) cbUseCashback.setChecked(false);
                if (etCashbackDipotong != null) {
                    syncingCashback = true;
                    etCashbackDipotong.setText("");
                    syncingCashback = false;
                }
                userEditedCashback = false;   // isian dikosongkan → berikutnya ikut tagihan lagi
                cardUseCashback.setVisibility(View.GONE);
            }
        }

        // Kartu "Gunakan Saldo Komisi": pelanggan reseller (mode JUAL) dengan saldo > 0.
        boolean eligibleSaldo = !payoutMode && isJualSelected() && custIsReseller && resellerSaldo > 0;
        if (eligibleSaldo) {
            NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
            tvSaldoKomisi.setText("Saldo komisi tersedia: Rp " + nf.format(Math.round(resellerSaldo)));
            cardUseSaldo.setVisibility(View.VISIBLE);
            // Dari "Cairkan" berupa air: saldonya langsung dipakai, tak menunggu staf mencentang.
            if (!cairkanAirApplied && getIntent().getBooleanExtra("use_saldo", false)
                    && getIntent().getLongExtra("customer_id", -1) == selectedCustomerId) {
                cairkanAirApplied = true;
                cbUseSaldo.setChecked(true);
            }
        } else {
            if (cbUseSaldo != null) cbUseSaldo.setChecked(false);
            userEditedSaldo = false;
            cardUseSaldo.setVisibility(View.GONE);
        }
        updateSisaBayar();
    }

    /** Jadikan reseller r afiliasi OTOMATIS (self-afiliasi / tautan reseller pelanggan): harga
     *  reseller berlaku & komisi masuk ke saldonya. Ditandai autoAffiliateActive → bisa dibalik. */
    private void applyAutoAffiliate(Customer r) {
        selectedResellerId = r.getId();
        selectedResellerName = r.getName();
        selectedResellerAddToPrice = r.isKomisiAddToPrice();
        selectedResellerRates = resellerRateDao.getRates(r.getId());
        autoAffiliateActive = true;
        applyResellerPricing();
        updateResellerLabel();
    }

    /** Kartu "Potong Saldo Cashback" — cermin kartu saldo komisi, tapi berlaku untuk SEMUA
     *  pelanggan dan tercentang otomatis saat pelanggan bersaldo dipilih. */
    private void setupUseCashbackCard() {
        cardUseCashback = findViewById(R.id.cardUseCashback);
        cbUseCashback = findViewById(R.id.cbUseCashback);
        tvSaldoCashback = findViewById(R.id.tvSaldoCashback);
        layoutCashbackPotong = findViewById(R.id.layoutCashbackPotong);
        etCashbackDipotong = findViewById(R.id.etCashbackDipotong);
        layoutCashbackBreakdown = findViewById(R.id.layoutCashbackBreakdown);
        tvDipotongCashback = findViewById(R.id.tvDipotongCashback);
        if (cbUseCashback == null) return;
        etCashbackDipotong.setSaveEnabled(false);   // isian pulihan state akan terbaca sebagai ketikan staf

        cbUseCashback.setOnCheckedChangeListener((b, checked) -> {
            layoutCashbackPotong.setVisibility(checked ? View.VISIBLE : View.GONE);
            // Dicentang ulang dengan isian kosong → isi otomatis lagi (di dalam updateSisaBayar).
            if (checked && etCashbackDipotong.length() == 0) userEditedCashback = false;
            updateSisaBayar();
        });
        etCashbackDipotong.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (syncingCashback) return;
                userEditedCashback = true;
                updateSisaBayar();
            }
        });
    }

    /**
     * Isi "dipotong" cashback mengikuti tagihan TERKINI selama staf belum mengetik nominalnya sendiri.
     * Dulu hanya diisi sekali saat kotaknya tercentang — pelanggan dipilih sebelum jumlah galon diketik,
     * tagihannya masih Rp 0, jadi yang tercatat potongan Rp 0 padahal labelnya "otomatis dipotong".
     */
    private void syncCashbackDipotong() {
        if (cbUseCashback == null || etCashbackDipotong == null) return;
        if (!cbUseCashback.isChecked() || userEditedCashback) return;
        long v = Math.max(0, Math.round(Math.min(lastJualTotal - saldoDipotong(), cashbackSaldo)));
        String isi = String.valueOf(v);
        if (etCashbackDipotong.getText() != null && isi.equals(etCashbackDipotong.getText().toString())) return;
        syncingCashback = true;
        etCashbackDipotong.setText(isi);
        syncingCashback = false;
    }

    /** Rupiah yang benar-benar dipotong dari saldo CASHBACK — SISA total sesudah saldo komisi,
     *  supaya dua potongan tak pernah menjumlah melebihi tagihan. */
    private double cashbackDipotong() {
        if (cbUseCashback == null || !cbUseCashback.isChecked()) return 0;
        double v = parseDoubleOr(etCashbackDipotong, 0);
        if (v < 0) v = 0;
        if (v > cashbackSaldo) v = cashbackSaldo;
        double sisa = Math.max(0, lastJualTotal - saldoDipotong());
        if (v > sisa) v = sisa;
        return v;
    }

    /** Rupiah yang benar-benar dipotong dari saldo komisi (dibatasi saldo & total order). */
    private double saldoDipotong() {
        if (cbUseSaldo == null || !cbUseSaldo.isChecked()) return 0;
        double v = parseDoubleOr(etSaldoDipotong, 0);
        if (v < 0) v = 0;
        if (v > resellerSaldo) v = resellerSaldo;
        if (v > lastJualTotal) v = lastJualTotal;
        return v;
    }

    private void updateSisaBayar() {
        if (layoutSaldoBreakdown == null) return;
        syncSaldoDipotong();      // dulu saldo komisi, cashback menutup sisanya
        syncCashbackDipotong();
        // Rincian potongan (saldo komisi &/atau saldo cashback) ditampilkan di DALAM kartu Total.
        boolean pakaiSaldo = cbUseSaldo != null && cbUseSaldo.isChecked();
        double dipotong = pakaiSaldo ? saldoDipotong() : 0;
        double dipotongCashback = cashbackDipotong();
        double sisa = Math.max(0, lastJualTotal - dipotong - dipotongCashback);
        NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
        if (tvDipotongSaldo != null) tvDipotongSaldo.setText("− Rp " + nf.format(Math.round(dipotong)));
        if (tvDipotongCashback != null) tvDipotongCashback.setText("− Rp " + nf.format(Math.round(dipotongCashback)));
        if (tvSisaBayar != null) tvSisaBayar.setText("Rp " + nf.format(Math.round(sisa)));
        if (layoutCashbackBreakdown != null) {
            layoutCashbackBreakdown.setVisibility(dipotongCashback > 0 ? View.VISIBLE : View.GONE);
        }
        layoutSaldoBreakdown.setVisibility((pakaiSaldo || dipotongCashback > 0) ? View.VISIBLE : View.GONE);
    }

    // --- Items UI ---

    /**
     * Render satu baris entri untuk SETIAP jenis air di DB (nama + harga per
     * pcs + stepper jumlah −/+). Harga di-prefill dari harga jual produk;
     * jumlah default 0. Perubahan apa pun → {@link #onEntriesChanged()}.
     */
    private void buildProductEntries() {
        llItems.removeAllViews();
        productEntries.clear();
        List<Product> products = productDao.getAll();
        for (Product p : products) {
            MaterialCardView row = (MaterialCardView) LayoutInflater.from(this)
                    .inflate(newSaleUi ? R.layout.item_product_entry_compact : R.layout.item_product_entry, llItems, false);
            TextView tvDot = row.findViewById(R.id.tvItemDot);
            TextView tvName = row.findViewById(R.id.tvItemName);
            TextView tvLastBought = row.findViewById(R.id.tvItemLastBought);
            final EditText etQty = row.findViewById(R.id.etItemQty);
            final EditText etPrice = row.findViewById(R.id.etItemPrice);
            View btnMinus = row.findViewById(R.id.btnItemMinus);
            View btnPlus = row.findViewById(R.id.btnItemPlus);

            tvName.setText(p.getName());
            try {
                tvDot.setTextColor(p.getColor() != null && !p.getColor().isEmpty()
                        ? Color.parseColor(p.getColor()) : Color.parseColor("#1565C0"));
            } catch (Exception e) {
                tvDot.setTextColor(Color.parseColor("#1565C0"));
            }
            // Set nilai awal SEBELUM pasang watcher supaya tidak memicu
            // onEntriesChanged saat inisialisasi.
            etQty.setText("0");
            etPrice.setText(String.valueOf((long) p.getHargaJual()));
            // ID kolom sama di tiap baris → pemulihan state Android menimpakan isi baris TERAKHIR ke semua
            // baris (jumlah & harga produk lain tersimpan salah). Jangan disimpan ke state.
            etQty.setSaveEnabled(false);
            etPrice.setSaveEnabled(false);

            TextWatcher w = new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void afterTextChanged(Editable s) { onEntriesChanged(); }
            };
            etQty.addTextChangedListener(w);
            etPrice.addTextChangedListener(w);

            btnMinus.setOnClickListener(v -> {
                int q = parseIntOr(etQty, 0);
                if (q > 0) etQty.setText(String.valueOf(q - 1));
            });
            btnPlus.setOnClickListener(v -> etQty.setText(String.valueOf(parseIntOr(etQty, 0) + 1)));

            llItems.addView(row);
            productEntries.add(new ProductEntry(p, etQty, etPrice, row, tvLastBought));
        }
        tvEmptyItems.setVisibility(products.isEmpty() ? View.VISIBLE : View.GONE);
        buildBottleEntry();

        // Peringatan "Kasus B": jenis galon ganda (nama dobel) akibat upgrade dari versi
        // lama — katalog lokal ber-uuid beda dari katalog web, jadi sinkron menampilkannya
        // dobel. Rapikan (hapus duplikat) dari dashboard web.
        TextView tvDup = findViewById(R.id.tvDupJenisWarning);
        if (tvDup != null) {
            java.util.List<String> dups = productDao.getDuplicateJenisNames();
            if (!dups.isEmpty()) {
                tvDup.setText("⚠ Jenis galon ganda terdeteksi: "
                        + android.text.TextUtils.join(", ", dups)
                        + ".\nPilih dengan teliti, lalu rapikan (hapus duplikat) dari dashboard web.");
                tvDup.setVisibility(View.VISIBLE);
            } else {
                tvDup.setVisibility(View.GONE);
            }
        }
    }

    /**
     * Baris 🍶 Botol Galon di bawah jenis air: stepper jumlah + harga per botol (default Parameter Bisnis
     * harga_botol_galon, bisa diubah). Jumlah &gt; 0 → baris items {"kind":"BOTOL","name":"Botol Galon"} —
     * satu checkout & satu struk dengan airnya (dulu tab "Jual Botol" = transaksi + struk terpisah).
     */
    private void buildBottleEntry() {
        bottleRow = (MaterialCardView) LayoutInflater.from(this)
                .inflate(newSaleUi ? R.layout.item_product_entry_compact : R.layout.item_product_entry, llItems, false);
        TextView tvDot = bottleRow.findViewById(R.id.tvItemDot);
        TextView tvName = bottleRow.findViewById(R.id.tvItemName);
        etBottleQty = bottleRow.findViewById(R.id.etItemQty);
        etBottlePrice = bottleRow.findViewById(R.id.etItemPrice);
        tvDot.setTextColor(Color.parseColor("#6D4C41"));
        tvName.setText(com.crowja.damiupos.checkout.CheckoutPart.BOTTLE_LABEL);
        etBottleQty.setText("0");
        etBottlePrice.setText(String.valueOf((long) settingsDao.getHargaBotolGalon()));
        etBottleQty.setSaveEnabled(false);     // id-nya sama dengan baris jenis air (lihat buildProductEntries)
        etBottlePrice.setSaveEnabled(false);
        etBottleQty.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (!syncingBottle) userEditedBottle = true;
                onEntriesChanged();
            }
        });
        etBottlePrice.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { onEntriesChanged(); }
        });
        bottleRow.findViewById(R.id.btnItemMinus).setOnClickListener(v -> {
            int q = parseIntOr(etBottleQty, 0);
            if (q > 0) etBottleQty.setText(String.valueOf(q - 1));
        });
        bottleRow.findViewById(R.id.btnItemPlus).setOnClickListener(v ->
                etBottleQty.setText(String.valueOf(parseIntOr(etBottleQty, 0) + 1)));
        // Form ringkas: baris botol bersama pilihan Pinjam/Beli/Sendiri di "Opsi lain".
        if (boxSaleBottle != null) {
            boxSaleBottle.removeAllViews();
            boxSaleBottle.addView(bottleRow);
        } else {
            llItems.addView(bottleRow);
        }
    }

    /** Set jumlah botol (programatik); {@code asUserChoice} = dianggap pilihan staf (tak disamakan air lagi). */
    private void setBottleQty(int qty, boolean asUserChoice) {
        if (etBottleQty == null) return;
        syncingBottle = !asUserChoice;
        etBottleQty.setText(String.valueOf(Math.max(0, qty)));
        syncingBottle = false;
        if (asUserChoice) userEditedBottle = true;
    }

    /** "Di Beli": jumlah botol = jumlah air, selama staf belum mengubah baris botol sendiri. */
    private void syncBottleToWater() {
        if (etBottleQty == null || userEditedBottle || !isBeliSelected()) return;
        int water = 0;
        for (ProductEntry pe : productEntries) water += Math.max(0, parseIntOr(pe.etQty, 0));
        if (parseIntOr(etBottleQty, 0) != water) setBottleQty(water, false);
    }

    /**
     * Bangun ulang {@link #items} dari semua baris entri dengan jumlah > 0 (air dulu, lalu 🍶 botol),
     * lalu sinkronkan jumlah kembali / ongkir borongan / total.
     */
    private void onEntriesChanged() {
        syncBottleToWater();   // memicu onEntriesChanged lagi bila jumlahnya berubah — aman, idempoten
        items.clear();
        for (ProductEntry pe : productEntries) {
            int qty = parseIntOr(pe.etQty, 0);
            if (qty <= 0) continue;
            double price = parseDoubleOr(pe.etPrice, 0);
            items.add(new TransactionItem(pe.product.getId(), pe.product.getName(), qty, price));
        }
        int bottles = etBottleQty != null ? parseIntOr(etBottleQty, 0) : 0;
        if (bottles > 0) items.add(TransactionItem.bottle(bottles, parseDoubleOr(etBottlePrice, 0)));
        syncKembaliToTotalJumlah();
        if (Transaction.ONGKIR_BORONGAN.equals(getSelectedOngkirType()) && !userEditedOngkir) {
            applyBoronganDefault();
        }
        updateTotal();
    }

    private void syncKembaliToTotalJumlah() {
        if (!userEditedKembali) {
            syncingKembali = true;
            // Pelanggan "Umum" (walk-in) jarang punya botol galon untuk ditukar, dan
            // Input Promosi Galon selalu untuk PELANGGAN BARU (belum pernah pegang galon
            // depot) — keduanya default 0 botol kembali, bukan auto-match jumlah jual.
            // Default = min(galon jual, galon DIPINJAM pelanggan) — tak pernah default melebihi stok
            // dipinjam. Umum/promosi/walk-in → 0. Tetap editable (userEditedKembali).
            int def = (isUmumCustomer() || promosiMode || selectedCustomerId <= 0)
                    ? 0
                    : Math.min(getTotalJumlah(), Math.max(0, selectedHeld));
            etJumlahKembali.setText(String.valueOf(def));
            syncingKembali = false;
        }
    }

    private boolean isUmumCustomer() {
        return CustomerDao.UMUM_NAME.equals(selectedCustomerName);
    }

    /** Kedipkan view (peringatan tegas) beberapa kali via alpha animation. */
    private void blinkView(android.view.View v) {
        if (v == null) return;
        if (newSaleUi) { revealSaleField(v); return; }   // tanpa kedip; pesannya sudah di Toast
        android.view.animation.AlphaAnimation a = new android.view.animation.AlphaAnimation(1f, 0.15f);
        a.setDuration(280);
        a.setRepeatCount(5);
        a.setRepeatMode(android.view.animation.Animation.REVERSE);
        v.startAnimation(a);
    }

    /** Kedipkan view TERUS-MENERUS (badge "Terakhir dibeli" / "Nx dikirim") — beda dari
     *  {@link #blinkView} yang berhenti sendiri, dipakai untuk sorotan yang harus tetap
     *  menyala selama badge-nya tampil. Panggil {@code v.clearAnimation()} sebelum GONE-kan
     *  view supaya animasinya tak tetap "berjalan" di latar begitu view disembunyikan lalu
     *  dipakai ulang untuk pelanggan lain. */
    private void blinkViewForever(android.view.View v) {
        if (v == null || newSaleUi) return;
        android.view.animation.AlphaAnimation a = new android.view.animation.AlphaAnimation(1f, 0.3f);
        a.setDuration(500);
        a.setRepeatCount(android.view.animation.Animation.INFINITE);
        a.setRepeatMode(android.view.animation.Animation.REVERSE);
        v.startAnimation(a);
    }

    /**
     * Kedipkan BORDER kartu baris "↩ Terakhir dibeli" — kuning, TERUS-MENERUS, selama badge-nya
     * tampil. Beda dari {@link #blinkViewForever}: itu meng-alpha-fade SELURUH isi view (cocok utk
     * badge kecil), tapi dipakai untuk seluruh baris item akan membuat teks & input harga/jumlah
     * ikut pudar berulang — mengganggu saat staf coba mengetik. Hanya BORDER-nya yang berkedip
     * (isi baris tetap 100% terbaca), cermin pola kedip ⚡ prioritas kartu antrian delivery.
     */
    private void startLastBoughtBlink(MaterialCardView card) {
        stopLastBoughtBlink(card);
        if (newSaleUi) { card.setStrokeColor(Color.parseColor("#FBC02D")); return; }
        android.animation.ValueAnimator anim = android.animation.ValueAnimator.ofArgb(
                Color.TRANSPARENT, Color.parseColor("#FBC02D"));
        anim.setDuration(600);
        anim.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        anim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        anim.addUpdateListener(com.crowja.damiupos.util.LowPowerBlink.stepped(4, a -> card.setStrokeColor((int) a.getAnimatedValue())));
        anim.start();
        // Animator disimpan sbg tag (kunci = id child tetap yang dipunyai kartu ini) supaya bisa
        // dibatalkan saat pelanggan ganti (productEntries dibangun ulang, tapi baris lama bisa saja
        // masih berkedip di latar bila tak dihentikan lebih dulu — animator TAK berhenti sendiri
        // seperti View.clearAnimation() pada AlphaAnimation).
        card.setTag(R.id.tvItemLastBought, anim);
    }

    private void stopLastBoughtBlink(MaterialCardView card) {
        Object tag = card.getTag(R.id.tvItemLastBought);
        if (tag instanceof android.animation.ValueAnimator) {
            ((android.animation.ValueAnimator) tag).cancel();
            card.setTag(R.id.tvItemLastBought, null);
        }
        card.setStrokeColor(Color.TRANSPARENT);
    }

    /** Update label card reseller afiliasi + visibility tombol "Hapus". */
    private void updateResellerLabel() {
        if (tvSelectedReseller == null) return;
        if (selectedResellerId > 0 && selectedResellerName != null
                && !selectedResellerName.isEmpty()) {
            tvSelectedReseller.setText(selectedResellerName
                    + (selectedResellerAddToPrice ? "  ·  komisi masuk ke harga" : ""));
            btnClearReseller.setVisibility(View.VISIBLE);
        } else {
            tvSelectedReseller.setText("Tidak ada");
            btnClearReseller.setVisibility(View.GONE);
        }
        refreshSaleOptions();
    }

    /**
     * Dialog pilih reseller afiliasi untuk transaksi ini. Reseller terpilih
     * mendapat komisi atas transaksi JUAL ini (lihat ResellerKomisiCalculator).
     */
    private void showResellerPicker() {
        // Dedup salinan lintas-perangkat (nomor sama) → satu reseller per orang di picker.
        List<Customer> resellers = CustomerDao.dedupeByIdentity(customerDao.getResellers());
        if (resellers.isEmpty()) {
            Toast.makeText(this,
                    "Belum ada reseller. Tandai pelanggan sebagai reseller di menu Reseller.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        final CharSequence[] names = new CharSequence[resellers.size()];
        for (int i = 0; i < resellers.size(); i++) {
            Customer r = resellers.get(i);
            String phone = r.getPhone() != null && !r.getPhone().isEmpty()
                    ? "  -  " + r.getPhone() : "";
            names[i] = r.getName() + phone;
        }
        new AlertDialog.Builder(this)
                .setTitle("Pilih Reseller Afiliasi")
                .setItems(names, (d, w) -> {
                    Customer r = resellers.get(w);
                    selectedResellerId = r.getId();
                    selectedResellerName = r.getName();
                    selectedResellerAddToPrice = r.isKomisiAddToPrice();
                    selectedResellerRates = resellerRateDao.getRates(r.getId());
                    autoAffiliateActive = false;   // pilihan afiliasi manual, bukan self-afiliasi otomatis
                    applyResellerPricing();
                    updateResellerLabel();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    /**
     * Set harga tiap baris produk sesuai reseller terpilih. Kalau reseller pakai
     * "Tambahkan Komisi ke Harga", harga = harga jual + komisi (override per
     * produk dari {@link com.crowja.damiupos.db.ResellerRateDao}, fallback rate
     * global {@link SettingsDao#getResellerKomisi()}). Tanpa flag / tanpa reseller
     * → kembali ke harga jual normal. Menimpa harga yang sempat diubah manual.
     */
    private void applyResellerPricing() {
        double globalRate = settingsDao.getResellerKomisi();
        for (ProductEntry pe : productEntries) {
            // Harga dasar = harga khusus lokasi tujuan → harga khusus pelanggan (sudah dilebur di
            // selectedCustomerPrices oleh refreshCustomerPrices) → harga jual produk.
            double price = unitPrice(pe.product, selectedCustomerPrices, globalRate);
            pe.etPrice.setText(String.valueOf((long) price));
        }
        // setText memicu watcher → onEntriesChanged → updateTotal.
        // 🧺 Mode bagi lokasi: reseller/harga berubah → harga tiap lokasi ikut dihitung ulang (sama
        // seperti baris order tunggal: menimpa harga yang sempat diubah manual).
        if (multiLocMode) repriceCheckoutParts();
    }

    /**
     * Harga per pcs produk {@code p}: harga khusus {@code overrides} (lokasi → pelanggan, lihat
     * Customer.priceOverridesFor) atau harga jual, + komisi reseller (override per produk, fallback
     * {@code globalRate}) bila reseller terpilih memakai komisi-ke-harga. SATU rumus untuk baris order
     * tunggal maupun tiap lokasi checkout ({@link CheckoutPart#unitPrice}).
     */
    private double unitPrice(Product p, java.util.Map<String, Double> overrides, double globalRate) {
        Double custOverride = overrides != null ? overrides.get(p.getUuid()) : null;
        boolean addKomisi = selectedResellerAddToPrice && selectedResellerId > 0;
        return CheckoutPart.unitPrice(p.getHargaJual(), custOverride, addKomisi,
                addKomisi ? selectedResellerRates.get(p.getId()) : null, globalRate);
    }

    /**
     * Kalau dibuka dari Detail Reseller (EXTRA_RESELLER_ID), langsung set reseller
     * afiliasi terpilih + terapkan harga (kalau reseller pakai komisi-ke-harga).
     */
    private void prefillResellerFromIntent() {
        long preResellerId = getIntent().getLongExtra(EXTRA_RESELLER_ID, 0);
        if (preResellerId <= 0) return;
        Customer r = customerDao.getById(preResellerId);
        if (r == null || !r.isReseller()) return;
        selectedResellerId = r.getId();
        selectedResellerName = r.getName();
        selectedResellerAddToPrice = r.isKomisiAddToPrice();
        selectedResellerRates = resellerRateDao.getRates(r.getId());
        autoAffiliateActive = false;   // afiliasi eksplisit dari intent, bukan self-afiliasi otomatis
        applyResellerPricing();
        updateResellerLabel();
    }

    private static final int REQUEST_NEW_CUSTOMER = 5101;

    /** Kembali dari Edit Pelanggan (atau layar lain) → lokasi yang baru ditambahkan langsung terpakai untuk
     *  penjemputan. Hanya keadaan KEMBALI yang dimuat ulang; isian form lain & tujuan JUAL tak disentuh. */
    @Override
    protected void onResume() {
        super.onResume();
        if (selectedCustomerId <= 0 || payoutMode || promosiMode) return;
        Customer c = customerDao.getById(selectedCustomerId);
        if (c == null) return;
        Customer.Location before = pickupLocation();
        setPickupLocations(c);
        int keep = PickupLocationLogic.indexOfSame(pickupLocations, before);
        if (keep >= 0) pickupIndex = keep;
        if (isKembaliSelected()) {
            custPhotoPath = c.getPhotoPath();
            custPhotoUrl = c.getPhotoUrl();
            updateKirimKeCard();
        }
    }

    private void showCustomerPicker() {
        View dialogView = LayoutInflater.from(this)
                .inflate(R.layout.dialog_select_customer, null);
        RecyclerView rvCustomers = dialogView.findViewById(R.id.rvCustomers);
        EditText etSearch = dialogView.findViewById(R.id.etSearchCustomer);
        View btnPickUmum = dialogView.findViewById(R.id.btnPickUmum);
        View btnPickNew = dialogView.findViewById(R.id.btnPickNew);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.pilih_pelanggan)
                .setView(dialogView)
                .setNegativeButton(R.string.batal, null)
                .create();

        // Mode KEMBALI: hanya pelanggan yang sudah pernah pinjam botol
        // yang masuk akal untuk mengembalikan. Sembunyikan tombol cepat
        // "Pelanggan Umum" dan "Pelanggan Baru" — paksa user pilih dari
        // daftar pelanggan eksisting.
        if (!isJualSelected()) {
            View quickPickRow = dialogView.findViewById(R.id.quickPickRow);
            View quickPickDivider = dialogView.findViewById(R.id.quickPickDivider);
            quickPickRow.setVisibility(View.GONE);
            quickPickDivider.setVisibility(View.GONE);
        }

        CustomerAdapter adapter = new CustomerAdapter(customer -> {
            dialog.dismiss();
            // Baris "Umum" bisa juga muncul di daftar/hasil cari → tetap lewati gerbang konfirmasi.
            if (CustomerDao.UMUM_NAME.equals(customer.getName())) {
                confirmUmumSelection(customer);
            } else {
                applySelectedCustomer(customer);
            }
        });
        rvCustomers.setLayoutManager(new LinearLayoutManager(this));
        rvCustomers.setAdapter(adapter);
        // Kartu pemilih SAMA dengan daftar Pelanggan: dedup lintas-perangkat + agregat gabungan
        // (total galon / transaksi / konsumsi) + tag foto/koordinat & perangkat asal.
        adapter.setData(CustomerDao.dedupeForDisplay(customerDao.getAll()));

        btnPickUmum.setOnClickListener(v -> {
            dialog.dismiss();
            Customer umum = customerDao.getOrCreateUmum();
            if (umum != null) confirmUmumSelection(umum);
        });

        btnPickNew.setOnClickListener(v -> {
            // Buka form pelanggan baru. Setelah simpan, onActivityResult
            // akan auto-pick pelanggan yang baru saja dibuat.
            dialog.dismiss();
            startActivityForResult(
                    new Intent(this, CustomerFormActivity.class),
                    REQUEST_NEW_CUSTOMER);
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                String k = s.toString().trim();
                adapter.setData(CustomerDao.dedupeForDisplay(
                        k.isEmpty() ? customerDao.getAll() : customerDao.search(k)));
            }
        });
        dialog.show();
    }

    /**
     * Gerbang TEGAS sebelum "Pelanggan Umum" benar-benar terpilih: staf harus MEMASTIKAN
     * konsumen datang sendiri ke kios DAN memakai galon miliknya sendiri — karena untuk
     * Pelanggan Umum galon keluar/masuk TIDAK dicatat (opsi "Di Pinjam" & Galon Kembali
     * dinonaktifkan). Batal → kembali ke pemilih pelanggan.
     */
    private void confirmUmumSelection(Customer umum) {
        playIncompleteAlertSound();   // penekanan: alarm nyaring, sama dengan warning data pelanggan
        new AlertDialog.Builder(this)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setTitle("⚠️ PELANGGAN UMUM — PASTIKAN!")
                .setCancelable(false)
                .setMessage("Sebelum lanjut, PASTIKAN dua hal ini:\n\n"
                        + "1️⃣  Konsumen DATANG SENDIRI ke kios/depot (bukan pesan-antar).\n\n"
                        + "2️⃣  Konsumen memakai GALON MILIKNYA SENDIRI.\n\n"
                        + "Untuk Pelanggan Umum, galon keluar/masuk TIDAK dicatat — opsi "
                        + "\"Di Pinjam\" dan Galon Kembali dinonaktifkan.\n\n"
                        + "Jika konsumen meminjam botol depot atau minta diantar, daftarkan "
                        + "sebagai pelanggan lewat \"Pelanggan Baru\".")
                .setPositiveButton("YA, SAYA PASTIKAN", (d, w) -> applySelectedCustomer(umum))
                .setNegativeButton("BATAL", (d, w) -> showCustomerPicker())
                .show();
    }

    /**
     * Sentralkan semua perubahan UI yang harus terjadi setelah user
     * memilih pelanggan (regular, Umum, atau pelanggan yang baru dibuat).
     */
    private void applySelectedCustomer(Customer c) {
        // 🧺 Ganti pelanggan → pembagian lokasi pelanggan LAMA dibuang, form order tunggal kembali.
        resetSplitMode();
        // Nominal cashback yang diketik & jawaban "pesanan masih menunggu" milik pelanggan LAMA.
        if (c.getId() != selectedCustomerId) { userEditedCashback = false; userEditedSaldo = false; }
        pendingDoneIds.clear();
        pendingOrderAcked = false;
        selectedCustomerId = c.getId();
        selectedCustomerName = c.getName();
        selectedCustomerPhone = c.getPhone() != null ? c.getPhone() : "";
        // Multi-lokasi: dest default = lokasi UTAMA; selectedWajibOngkir mengikuti flag lokasi
        // TERPILIH (fallback flag pelanggan legacy). Lokasi wajib-ongkir → default Ongkos Kirim
        // = Per Galon (opsi "Tanpa" dijaga popup di listener toggle). Cek tombol memicu listener
        // → updateOngkirUI() yang mengisi nominal ongkir default. Hanya untuk JUAL.
        // applyCustomerLocations juga menghitung harga khusus efektif (pelanggan + lokasi tujuan).
        applyCustomerLocations(c);
        applyResellerPricing();   // harga item ikut harga khusus pelanggan/lokasi (+ komisi bila ada)
        if (isJualSelected() && selectedWajibOngkir) applyPerGalonDefault();
        else if (isJualSelected() && toggleOngkirMode.getCheckedButtonId() == R.id.btnOngkirPerGalon) {
            updateOngkirUI();   // pelanggan tanpa tarif → nominal kembali ke default, bukan tarif pelanggan sebelumnya
        }
        tvSelectedCustomer.setText(c.getName());
        userEditedKembali = false;
        // Pelanggan Umum → ownership default = Botol Sendiri (konsumen memakai galon
        // miliknya sendiri; galon keluar/masuk tidak dicatat untuk Umum)
        if (isUmumCustomer()) {
            toggleOwnership.check(R.id.btnOwnershipBawaSendiri);
        }
        syncKembaliToTotalJumlah();
        updateOwnershipButtonsForCustomer();
        updateOwnershipUI();
        refreshUseSaldoCard();   // pelanggan baru terpilih → cek apakah reseller
        // Ganti pelanggan → vonis server milik pelanggan LAMA tak berlaku lagi. Wajib dibuang di
        // sini, kalau tidak gerbang di bawah (dan gerbang sebelum simpan) memakai jawaban basi.
        serverGuard = null;
        serverGuardCustomerId = -1;
        lastOpenQueueWarnOrderId = -1;
        lastDuplicateWarnCustomerId = -1;
        saveDupAcknowledged = false;   // persetujuan "tetap simpan" milik pelanggan LAMA
        maybeWarnIncompleteCustomer(c);
        maybeWarnPendingGift(c);
        maybeWarnDuplicateOrderToday(c);
        highlightLastPurchasedItems(c);
        fetchOrderInsightsAsync(c);
    }

    /**
     * Kedipkan BORDER kuning baris "Item Penjualan" (terus-menerus, selama tampil) untuk produk
     * yang ada di pembelian (JUAL) TERAKHIR pelanggan ini + tempel badge "↩ Terakhir dibeli" di
     * samping nama produknya — cermin fitur web (lihat [[project_damiupos_last_item_blink]]).
     * Sumber LOKAL (instan, aman offline); {@link #fetchOrderInsightsAsync} menimpanya dengan data
     * SE-CABANG begitu server membalas — lihat doc-nya untuk alasannya (sync per-perangkat terisolasi).
     */
    private void highlightLastPurchasedItems(Customer c) {
        if (c == null || c.getId() <= 0) {
            applyLastPurchasedNames(java.util.Collections.emptyList(), null);
            return;
        }
        applyLastPurchasedNames(transactionDao.getLastJualProductNames(c.getId()),
                transactionDao.getLastJualTanggal(c.getId()));
    }

    /**
     * Terapkan daftar nama produk "terakhir dibeli" ke baris Item Penjualan — dipanggil dari sumber
     * LOKAL ({@link #highlightLastPurchasedItems}) maupun balasan SERVER ({@link #fetchOrderInsightsAsync}),
     * jadi idempoten & aman dipanggil ulang (reset dulu tiap kali). Dicocokkan lewat NAMA produk
     * (trim + case-insensitive), bukan pid: pid lokal-perangkat, dan produk bisa direname sejak
     * transaksi lama disimpan.
     */
    /** "↩ Terakhir dibeli Kam, 1 Okt · 2 hari lalu" — hari dihitung per tanggal kalender lokal. */
    private static String lastBoughtLabel(String tanggal) {
        long ms = com.crowja.damiupos.util.Ts.millis(tanggal);
        if (tanggal == null || tanggal.isEmpty() || ms == Long.MAX_VALUE) return "↩ Terakhir dibeli";
        java.util.Calendar a = java.util.Calendar.getInstance();
        a.setTimeInMillis(ms);
        java.util.Calendar b = java.util.Calendar.getInstance();
        for (java.util.Calendar k : new java.util.Calendar[]{a, b}) {
            k.set(java.util.Calendar.HOUR_OF_DAY, 0); k.set(java.util.Calendar.MINUTE, 0);
            k.set(java.util.Calendar.SECOND, 0); k.set(java.util.Calendar.MILLISECOND, 0);
        }
        long days = Math.round((b.getTimeInMillis() - a.getTimeInMillis()) / 86_400_000.0);
        String ago = days <= 0 ? "hari ini" : days + " hari lalu";
        return "↩ Terakhir dibeli " + new java.text.SimpleDateFormat("EEE, d MMM",
                new java.util.Locale("id", "ID")).format(new java.util.Date(ms)) + " · " + ago;
    }

    private void applyLastPurchasedNames(java.util.List<String> lastNames, String lastTanggal) {
        for (ProductEntry pe : productEntries) {
            if (pe.tvLastBought != null) {
                pe.tvLastBought.clearAnimation();
                pe.tvLastBought.setVisibility(View.GONE);
            }
            stopLastBoughtBlink(pe.row);
        }
        if (lastNames.isEmpty()) return;
        java.util.Set<String> normalized = new java.util.HashSet<>();
        for (String n : lastNames) normalized.add(n.trim().toLowerCase(java.util.Locale.ROOT));
        for (ProductEntry pe : productEntries) {
            String pname = pe.product.getName();
            if (pname == null || !normalized.contains(pname.trim().toLowerCase(java.util.Locale.ROOT))) continue;
            startLastBoughtBlink(pe.row);   // border kartu berkedip kuning TERUS-MENERUS
            if (pe.tvLastBought != null) {
                pe.tvLastBought.setText(lastBoughtLabel(lastTanggal));
                pe.tvLastBought.setVisibility(View.VISIBLE);
                blinkViewForever(pe.tvLastBought);   // badge-nya sendiri tetap berkedip selama tampil
            }
        }
    }

    /**
     * Segarkan "↩ Terakhir dibeli" + badge "Kirim ke" dari SERVER (SE-CABANG) begitu balasannya
     * tiba — query lokal ({@link #highlightLastPurchasedItems}, {@link #applyCustomerLocations})
     * sering KOSONG untuk pelanggan yang biasa order lewat HP staf LAIN: sync transaksi per-perangkat
     * SENGAJA terisolasi (SyncEngine — HP hanya menyimpan transaksi buatannya sendiri + dari web),
     * beda dari fitur web yang membaca langsung dari DB server. Lokal dipakai lebih dulu sebagai
     * tampilan instan (aman offline); balasan ini MENIMPA — tapi HANYA bila pelanggan terpilih belum
     * berganti sejak permintaan ini dikirim (jaga balapan ganti-pelanggan cepat).
     */
    private void fetchOrderInsightsAsync(Customer c) {
        if (c == null || c.getId() <= 0) return;
        com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(settingsDao);
        if (!cfg.isEnrolled()) return;
        final long targetCustomerId = c.getId();
        final String uuid = customerDao.getSyncUuidById(targetCustomerId);
        if (uuid == null || uuid.isEmpty()) return;
        new Thread(() -> {
            org.json.JSONObject res;
            try {
                res = new com.crowja.damiupos.sync.SyncApi(cfg).orderInsights(uuid);
            } catch (Exception ignored) {
                return;   // best-effort — biarkan hasil lokal (bila ada) tetap tampil
            }
            final java.util.List<String> lastItems = new java.util.ArrayList<>();
            org.json.JSONArray arr = res.optJSONArray("last_jual_items");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    String n = arr.optString(i, null);
                    if (n != null && !n.isEmpty()) lastItems.add(n);
                }
            }
            org.json.JSONObject lo = res.optJSONObject("last_order");
            final String lastTanggal = lo == null || lo.isNull("tanggal") ? null : lo.optString("tanggal");
            // Ongkir Per Galon order terakhir SE-CABANG (order HP lain tak ada di DB lokal).
            final double lastPerGalon = lo != null && "per_galon".equals(lo.optString("ongkir_type"))
                    ? lo.optDouble("ongkir", 0) : 0;
            final String lastDest = lo == null || lo.isNull("dest") ? "" : lo.optString("dest");
            final java.util.Map<String, Integer> counts = new java.util.HashMap<>();
            org.json.JSONObject dc = res.optJSONObject("delivery_counts");
            if (dc != null) {
                java.util.Iterator<String> keys = dc.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    counts.put(k, dc.optInt(k, 0));
                }
            }
            // isNull() dulu, BUKAN optString(key, null) langsung: org.json bawaan Android mengubah
            // nilai JSON null jadi string literal "null" lewat optString, bukan Java null — customer
            // tanpa order terakhir (last_order_line: null di server) akan salah menampilkan teks "null".
            final String lastOrderLine = res.isNull("last_order_line") ? null : res.optString("last_order_line");

            // Vonis anti-order-ganda se-cabang (lihat OrderGuardVerdict). Kunci ini tak ada pada
            // server lama → verdict tetap null dan HP jatuh ke cek lokal seperti sebelumnya.
            final OrderGuardVerdict verdict = new OrderGuardVerdict();
            org.json.JSONObject ot = res.optJSONObject("ordered_today");
            if (ot != null) {
                verdict.todayStatus = ot.isNull("delivery_status") ? null : ot.optString("delivery_status");
                verdict.todayTanggal = ot.isNull("tanggal") ? null : ot.optString("tanggal");
                verdict.todayResumesToday = ot.optBoolean("resumes_today", false);
            }
            org.json.JSONObject oo = res.optJSONObject("open_order");
            if (oo != null) {
                verdict.openOrderId = oo.optLong("id", -1);
                verdict.openStatus = oo.isNull("delivery_status") ? null : oo.optString("delivery_status");
                verdict.openResumeAt = oo.isNull("resume_at") ? null : oo.optString("resume_at");
                verdict.openResumesToday = oo.optBoolean("resumes_today", false);
            }

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (selectedCustomerId != targetCustomerId) return;   // pelanggan sudah berganti
                serverGuard = verdict;
                serverGuardCustomerId = targetCustomerId;
                // Server melihat lebih banyak daripada DB lokal → jalankan ulang kedua gerbang
                // dengan data yang sudah lengkap (cek lokal saat memilih tadi bisa saja bersih).
                maybeWarnOpenQueueOrder();
                // Cek lokal saat memilih tadi bisa saja bersih (order dibuat perangkat lain) —
                // jalankan ulang dengan vonis se-cabang. Anti-spam menjaga agar tak dobel.
                Customer again = customerDao.getById(targetCustomerId);
                if (again != null) maybeWarnDuplicateOrderToday(again);
                applyLastPurchasedNames(lastItems, lastTanggal);
                String curDest = selectedDestName != null ? selectedDestName : "";
                Customer.Location curLoc = selectedDestIndex >= 0 && selectedDestIndex < selectedLocations.size()
                        ? selectedLocations.get(selectedDestIndex) : null;
                if (lastPerGalon > 0 && selectedOngkirRate <= 0 && lastDest.equals(curDest)
                        && Customer.Location.historyRateAllowed(curLoc)) {
                    selectedOngkirRate = lastPerGalon;
                    selectedWajibOngkir = true;
                    if (isJualSelected() && !(promosiMode && isPromosiGratis())) applyServerDefaults(this::applyPerGalonDefault);
                }
                selectedLocationCounts = counts;
                updateKirimKeCard();
                if (tvLastOrderLine != null) {
                    if (lastOrderLine != null && !lastOrderLine.isEmpty()) {
                        tvLastOrderLine.setText(lastOrderLine);
                        tvLastOrderLine.setVisibility(View.VISIBLE);
                    } else {
                        tvLastOrderLine.setVisibility(View.GONE);
                    }
                }
            });
        }).start();
    }

    /**
     * Muat multi-lokasi pelanggan terpilih: dest default = lokasi UTAMA (entri pertama),
     * {@code selectedWajibOngkir} mengikuti flag lokasi TERPILIH — fallback flag pelanggan
     * legacy bila tanpa lokasi. Dipanggil dari {@code applySelectedCustomer} DAN jalur
     * preset {@code customer_id}; pergantian lokasi lewat picker "Kirim ke" me-re-derive
     * flag lagi ({@link #showKirimKePicker}).
     */
    private void applyCustomerLocations(Customer c) {
        selectedHeld = c != null ? Math.max(0, c.getSaldoGalon()) : 0;   // galon dipinjam pelanggan
        returnOverWarnCount = 0;                                          // ganti pelanggan → reset gerbang
        selectedLocations = (c != null && c.getLocations() != null)
                ? new ArrayList<>(c.getLocations()) : new ArrayList<>();
        setPickupLocations(c);
        // Instan (lokal, aman offline) — fetchOrderInsightsAsync (dipanggil dari applySelectedCustomer)
        // menimpanya dengan hitungan SE-CABANG begitu server membalas.
        selectedLocationCounts = c != null && c.getId() > 0
                ? transactionDao.countJualByDeliveryDestName(c.getId()) : new java.util.HashMap<>();
        // Tanpa sumber lokal (server-only) — sembunyikan dulu, biar tak menampilkan info pelanggan
        // SEBELUMNYA sesaat sebelum fetchOrderInsightsAsync membalas untuk pelanggan yang baru ini.
        if (tvLastOrderLine != null) tvLastOrderLine.setVisibility(View.GONE);
        selectedDestIndex = 0;
        // Foto rumah pelanggan = fallback preview lokasi UTAMA (cermin locationsOrDefault web).
        custPhotoPath = c != null ? c.getPhotoPath() : null;
        custPhotoUrl = c != null ? c.getPhotoUrl() : null;
        Customer.Location primary = selectedLocations.isEmpty() ? null : selectedLocations.get(0);
        if (primary != null) {
            selectedDestName = primary.name;
            selectedDestLat = primary.lat;
            selectedDestLng = primary.lng;
            selectedOngkirRate = rateOf(primary);
            // Tarif lokasi 0 yang disimpan = gratis ongkir; riwayat hanya untuk lokasi tanpa tarif.
            if (selectedOngkirRate <= 0 && c != null && !primary.hasRate()) selectedOngkirRate = transactionDao.getLastPerGalonOngkir(c.getId(), primary.name);
            selectedWajibOngkir = primary.wajibOngkir || selectedOngkirRate > 0;
            ongkirAcknowledged = false;   // pelanggan/lokasi lain → status berbeda, tanya lagi
        } else {
            selectedDestName = null;
            selectedDestLat = 0;
            selectedDestLng = 0;
            selectedOngkirRate = c != null ? transactionDao.getLastPerGalonOngkir(c.getId(), null) : 0;
            selectedWajibOngkir = (c != null && c.isWajibOngkir()) || selectedOngkirRate > 0;
            ongkirAcknowledged = false;
        }
        // Harga khusus efektif untuk tujuan default (lokasi utama). Pemanggil yang menerapkannya ke
        // baris produk (applyResellerPricing) — di jalur preset baris produk belum dibangun di sini.
        selectedPriceCustomer = c;
        refreshCustomerPrices();
        updateKirimKeCard();
        // Koordinat efektif untuk wilayah: lokasi tujuan terpilih bila ada, else koordinat dasar
        // pelanggan → default perangkat penugasan mengikuti wilayah pelanggan.
        selectedWLat = (selectedDestLat != 0 || selectedDestLng != 0) ? selectedDestLat : (c != null ? c.getLatitude() : 0);
        selectedWLng = (selectedDestLat != 0 || selectedDestLng != 0) ? selectedDestLng : (c != null ? c.getLongitude() : 0);
        // Cache override penugasan sekali di sini — pakai varian MERGED supaya override yang tersimpan
        // di salinan lintas-perangkat orang yang sama ikut terbaca (bukan hanya salinan wakil).
        Customer mergedSel = selectedCustomerId > 0 ? customerDao.getByIdMerged(selectedCustomerId) : null;
        selectedAssignOverride = mergedSel != null ? mergedSel.getAssignedDeviceUuid() : null;
        selectWilayahDefaultDevice();
        maybeShowMultiLocationInfo(c);
    }

    /**
     * Berapa kali orderan JUAL sudah dikirim ke lokasi {@code idx} dalam {@link #selectedLocations}
     * (dari {@link #selectedLocationCounts}, diisi {@code applyCustomerLocations}). Lokasi UTAMA
     * (indeks 0) mewarisi transaksi lama tanpa nama tujuan tersimpan — sebelum multi-lokasi ada,
     * semua pengiriman memang ke sana.
     */
    private int deliveryCountFor(int idx) {
        if (idx < 0 || idx >= selectedLocations.size()) return 0;
        String name = selectedLocations.get(idx).name;
        String key = name != null ? name : "";
        Integer named = selectedLocationCounts.get(key);
        int n = named != null ? named : 0;
        if (idx == 0 && !key.isEmpty()) {
            Integer unnamed = selectedLocationCounts.get(com.crowja.damiupos.db.TransactionDao.UNNAMED_DEST_KEY);
            if (unnamed != null) n += unnamed;
        }
        return n;
    }

    /** Isi pilihan lokasi jemput: default lokasi UTAMA, atau lokasi pertama yang berkoordinat. Pelanggan
     *  lama yang hanya punya koordinat dasar sudah dibuatkan lokasi "Kediaman" oleh CustomerDao. Salinan ini
     *  belum punya lokasi → pakai lokasi salinan lain orang yang sama, seperti server. */
    private void setPickupLocations(Customer c) {
        java.util.List<Customer.Location> own = c != null ? c.getLocations() : null;
        pickupLocations = PickupLocationLogic.choices(own, c != null && PickupLocationLogic.defaultIndex(own) < 0
                ? customerDao.getLocationsOfOtherCopies(c.getId()) : null);
        pickupIndex = PickupLocationLogic.defaultIndex(pickupLocations);
    }

    /** Lokasi jemput terpilih, atau null bila pelanggan belum punya lokasi berkoordinat. */
    private Customer.Location pickupLocation() {
        return pickupIndex >= 0 && pickupIndex < pickupLocations.size() ? pickupLocations.get(pickupIndex) : null;
    }

    private boolean hasPickupLocation() {
        return PickupLocationLogic.usable(pickupLocation());
    }

    /** Buka Edit Pelanggan untuk menambah lokasi; daftar lokasi dimuat ulang di {@link #onResume}. */
    private void openCustomerLocationForm() {
        if (selectedCustomerId <= 0) return;
        startActivity(new Intent(this, CustomerFormActivity.class)
                .putExtra("customer_id", selectedCustomerId));
    }

    /** Penjemputan oleh kurir tanpa lokasi → tahan simpan. Isian form tetap utuh. */
    private void showPickupLocationMissing() {
        new AlertDialog.Builder(this)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setTitle("Lokasi Penjemputan Belum Ada")
                .setMessage("Pelanggan \"" + selectedCustomerName + "\" belum punya lokasi, jadi kurir tidak tahu "
                        + "harus menjemput galon di mana.\n\nTambahkan lokasi pelanggan dulu, lalu simpan lagi. "
                        + "Isian transaksi ini tidak hilang.")
                .setPositiveButton("Tambah Lokasi", (d, w) -> openCustomerLocationForm())
                .setNegativeButton("Batal", null)
                .show();
    }

    /** Kartu "Kirim ke" tampil saat JUAL & pelanggan punya lokasi, atau sebagai "Lokasi Penjemputan" saat
     *  KEMBALI (disembunyikan di mode payout/promosi). Label = nama lokasi terpilih. */
    /** Jarak tempuh + waktu perjalanan darat dari cabang (OSRM di server, di-cache server) per koordinat. */
    private final java.util.Map<String, String> routeInfoByCoord = new java.util.HashMap<>();
    private final java.util.Set<String> routeInfoPending = new java.util.HashSet<>();

    private void fetchRouteInfo(String coord, double lat, double lng) {
        com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(settingsDao);
        if (!cfg.isEnrolled() || !routeInfoPending.add(coord)) return;
        new Thread(() -> {
            String label = null;
            try {
                org.json.JSONObject r = new com.crowja.damiupos.sync.SyncApi(cfg).calculateOngkir(lat, lng);
                double km = r.optDouble("km", Double.NaN);
                if (!Double.isNaN(km)) {
                    boolean driving = "driving".equals(r.optString("method"));
                    label = (driving ? "🚗 " : "📏 ") + String.format(java.util.Locale.US, "%.1f", km).replace('.', ',') + " km"
                            + (r.isNull("minutes") || !r.has("minutes") ? (driving ? "" : " (garis lurus)")
                               : " · ±" + r.optInt("minutes") + " mnt");
                }
            } catch (Exception ignored) {
            }
            final String fl = label;
            runOnUiThread(() -> {
                routeInfoPending.remove(coord);
                if (fl == null || isFinishing() || isDestroyed()) return;
                routeInfoByCoord.put(coord, fl);
                updateKirimKeCard();
            });
        }).start();
    }

    private void updateKirimKeCard() {
        if (cardKirimKe == null) return;
        if (isKembaliSelected()) {
            updatePickupCard();
            return;
        }
        // Tampil untuk JUAL bila pelanggan punya >=1 lokasi berkoordinat. Single-lokasi = preview
        // saja (tak ada yang bisa dipilih); multi = preview + picker "Ganti". Disembunyikan di
        // mode payout/promosi.
        boolean multi = selectedLocations.size() > 1;
        // 🧺 Mode bagi lokasi: kartu ringkasan pembagian menggantikan kartu ini.
        boolean show = !payoutMode && !promosiMode
                && isJualSelected() && selectedLocations.size() >= 1 && !multiLocMode;
        cardKirimKe.setVisibility(show ? View.VISIBLE : View.GONE);
        refreshSplitEntry();
        refreshSaleOptions();   // lokasi lain → status wajib ongkirnya ikut ganti
        if (tvSelectedKirimKe != null) {
            tvSelectedKirimKe.setText(selectedDestName != null && !selectedDestName.isEmpty()
                    ? selectedDestName : "—");
        }
        if (tvKirimKeCount != null) {
            int cnt = deliveryCountFor(selectedDestIndex);
            tvKirimKeCount.clearAnimation();
            if (cnt > 0) {
                tvKirimKeCount.setText(newSaleUi ? "· " + cnt + "x dikirim" : cnt + "×");
                tvKirimKeCount.setVisibility(View.VISIBLE);
                blinkViewForever(tvKirimKeCount);
            } else {
                tvKirimKeCount.setVisibility(View.GONE);
            }
        }
        if (!show) return;
        // Single = "Lokasi Pengiriman" (preview murni, klik mati); multi = "Kirim ke" + "Ganti ›".
        if (tvKirimKeLabel != null) tvKirimKeLabel.setText(multi ? "Kirim ke" : "Lokasi Pengiriman");
        if (tvKirimKeGanti != null) {
            tvKirimKeGanti.setText("Ganti ›");
            tvKirimKeGanti.setVisibility(multi ? View.VISIBLE : View.GONE);
        }
        cardKirimKe.setClickable(multi);
        // Preview lokasi tujuan terpilih: koordinat + foto (foto lokasi sendiri, atau foto rumah
        // pelanggan untuk lokasi utama). Tap thumbnail → foto layar penuh.
        Customer.Location sel = (selectedDestIndex >= 0 && selectedDestIndex < selectedLocations.size())
                ? selectedLocations.get(selectedDestIndex) : null;
        bindDestCoord(selectedDestLat, selectedDestLng);
        if (ivKirimKeThumb != null) {
            loadLocationThumb(ivKirimKeThumb, locationPhotoSource(sel, selectedDestIndex == 0), true);
        }
    }

    /** Baris koordinat + jarak tempuh pada kartu lokasi (JUAL & KEMBALI). */
    private void bindDestCoord(double lat, double lng) {
        if (tvKirimKeCoord == null) return;
        boolean hasCoord = lat != 0 || lng != 0;
        String coord = String.format(java.util.Locale.US, "%.5f, %.5f", lat, lng);
        String route = hasCoord ? routeInfoByCoord.get(coord) : null;
        if (newSaleUi && route != null) tvKirimKeCoord.setText(route);   // angka koordinat tak dibaca staf
        else tvKirimKeCoord.setText(hasCoord ? coord + (route != null ? '\n' + route : "") : "Koordinat belum diisi");
        if (hasCoord && route == null) fetchRouteInfo(coord, lat, lng);
    }

    /** Kartu yang sama untuk Galon Kembali: "Lokasi Penjemputan" (tanpa badge jumlah pengiriman). Pelanggan
     *  tanpa lokasi berkoordinat tetap ditampilkan — ketuk kartu membuka Edit Pelanggan. */
    private void updatePickupCard() {
        boolean show = !payoutMode && !promosiMode && selectedCustomerId > 0 && !isUmumCustomer();
        cardKirimKe.setVisibility(show ? View.VISIBLE : View.GONE);
        refreshSplitEntry();
        if (tvKirimKeCount != null) {
            tvKirimKeCount.clearAnimation();
            tvKirimKeCount.setVisibility(View.GONE);
        }
        if (!show) return;
        Customer.Location loc = pickupLocation();
        boolean has = PickupLocationLogic.usable(loc);
        boolean multi = has && pickupLocations.size() > 1;
        if (tvKirimKeLabel != null) tvKirimKeLabel.setText(PickupLocationLogic.CARD_LABEL);
        if (tvSelectedKirimKe != null) {
            tvSelectedKirimKe.setText(!has ? "⚠️ Belum ada lokasi"
                    : loc.name != null && !loc.name.isEmpty() ? loc.name : Customer.DEFAULT_LOCATION_NAME);
        }
        if (tvKirimKeGanti != null) {
            tvKirimKeGanti.setText(has ? "Ganti ›" : "Tambah ›");
            tvKirimKeGanti.setVisibility(multi || !has ? View.VISIBLE : View.GONE);
        }
        cardKirimKe.setClickable(multi || !has);
        if (has) bindDestCoord(loc.lat, loc.lng);
        else if (tvKirimKeCoord != null) tvKirimKeCoord.setText("Ketuk untuk menambah lokasi pelanggan");
        if (ivKirimKeThumb != null) {
            loadLocationThumb(ivKirimKeThumb, has ? locationPhotoSource(loc, pickupIndex == 0) : null, true);
        }
    }

    /** Info SEKALI per pelanggan (per sesi layar): pelanggan multi-lokasi → ingatkan staf
     *  memastikan lokasi pengiriman lewat kartu "Kirim ke". */
    private void maybeShowMultiLocationInfo(Customer c) {
        if (c == null || payoutMode || promosiMode) return;
        if (selectedLocations.size() <= 1 || !isJualSelected()) return;
        if (c.getId() == lastLocInfoCustomerId) return;
        lastLocInfoCustomerId = c.getId();
        // Nama lokasi UTAMA (default) yang sungguh dipakai — selectedDestName sudah diisi dari
        // selectedLocations.get(0).name oleh applyCustomerLocations() sebelum method ini dipanggil.
        String defaultLocName = selectedDestName != null && !selectedDestName.isEmpty()
                ? selectedDestName : "lokasi utama";
        // 🧺 Pelanggan yang bisa dibagi (≥ 2 lokasi berkoordinat): tawarkan juga pembagian sekaligus.
        boolean splittable = canSplit();
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("📍 Pelanggan Multi-Lokasi")
                .setMessage("Pelanggan \"" + c.getName() + "\" punya " + selectedLocations.size()
                        + " lokasi. Pastikan lokasi pengiriman pada kartu \"Kirim ke\" sudah "
                        + "benar (default: " + defaultLocName + ")."
                        + (splittable ? "\n\nPesan untuk beberapa lokasi sekaligus? Pakai \"🧺 Bagi ke "
                                + "beberapa lokasi\" — tiap lokasi jadi pengiriman sendiri." : ""))
                .setPositiveButton("OK", null);
        if (splittable) b.setNeutralButton("🧺 Bagi lokasi", (d, w) -> openSplitSheet());
        b.show();
    }

    /** Picker lokasi tujuan pengiriman. Tiap pergantian me-RE-DERIVE selectedWajibOngkir
     *  dari lokasi terpilih + re-apply default Ongkos Kirim Per Galon bila wajib. */
    private void showKirimKePicker() {
        final boolean pickup = isKembaliSelected();
        if ((pickup ? pickupLocations : selectedLocations).size() <= 1) return;
        // Picker kaya: tiap baris menampilkan thumbnail foto + nama + koordinat + badge Wajib Ongkir,
        // jadi staf bisa MENGINTIP foto & lokasi sambil memilih (bukan cuma daftar nama).
        final android.widget.ListView lv = new android.widget.ListView(this);
        final KirimKeAdapter adapter = new KirimKeAdapter(pickup);
        lv.setAdapter(adapter);
        lv.setDivider(null);
        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(pickup ? PickupLocationLogic.CARD_LABEL : "Kirim ke")
                .setView(lv)
                .setNegativeButton("Batal", null)
                .create();
        lv.setOnItemClickListener((parent, view, pos, id) -> {
            if (!pickup) {
                selectDestLocation(pos);
            } else if (PickupLocationLogic.usable(adapter.locs.get(pos))) {
                // onResume bisa memuat ulang pickupLocations selagi dialog ini terbuka → cari lagi baris yang diketuk.
                int now = PickupLocationLogic.indexOfSame(pickupLocations, adapter.locs.get(pos));
                if (now >= 0) {
                    pickupIndex = now;
                    updateKirimKeCard();
                } else {
                    Toast.makeText(this, "Lokasi ini sudah dihapus. Pilih lagi.", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(this, "Koordinat lokasi ini belum diisi", Toast.LENGTH_SHORT).show();
                return;
            }
            dlg.dismiss();
        });
        dlg.show();
    }

    /** {@link #EXTRA_DEST_LAT}/{@link #EXTRA_DEST_LNG} → pilih lokasi pelanggan preset yang koordinatnya sama
     *  (5 desimal ≈ 1 m, cermin Customer::coordKey web) lewat jalur picker biasa. Lokasi utama (indeks 0) = sudah default. */
    private void applyPresetDestination() {
        if (selectedCustomerId <= 0 || !getIntent().hasExtra(EXTRA_DEST_LAT)) return;
        String want = String.format(Locale.US, "%.5f,%.5f",
                getIntent().getDoubleExtra(EXTRA_DEST_LAT, 0), getIntent().getDoubleExtra(EXTRA_DEST_LNG, 0));
        for (int i = 1; i < selectedLocations.size(); i++) {
            Customer.Location l = selectedLocations.get(i);
            if (want.equals(String.format(Locale.US, "%.5f,%.5f", l.lat, l.lng))) {
                pickupIndex = i;   // pindah ke Galon Kembali → titik yang sama
                selectDestLocation(i);
                return;
            }
        }
    }

    /** Terapkan lokasi tujuan terpilih (indeks di selectedLocations) + re-derive flag Wajib Ongkir
     *  dari lokasi terpilih (guard "Tanpa" ongkir ikut lokasi baru) + refresh kartu preview. */
    private void selectDestLocation(int idx) {
        if (idx < 0 || idx >= selectedLocations.size()) return;
        Customer.Location l = selectedLocations.get(idx);
        selectedDestIndex = idx;
        selectedDestName = l.name;
        selectedDestLat = l.lat;
        selectedDestLng = l.lng;
        selectedOngkirRate = rateOf(l);
        if (selectedOngkirRate <= 0 && selectedCustomerId > 0 && !l.hasRate()) selectedOngkirRate = transactionDao.getLastPerGalonOngkir(selectedCustomerId, l.name);
        selectedWajibOngkir = l.wajibOngkir || selectedOngkirRate > 0;
        ongkirAcknowledged = false;   // ganti lokasi tujuan → status wajib ongkirnya ikut ganti
        if (isJualSelected() && selectedWajibOngkir) applyPerGalonDefault();
        else if (isJualSelected() && toggleOngkirMode.getCheckedButtonId() == R.id.btnOngkirPerGalon) {
            updateOngkirUI();   // lokasi tanpa tarif → nominal kembali ke default, bukan tarif lokasi sebelumnya
        }
        repriceForDestination();   // harga khusus lokasi tujuan baru (bila beda dari lokasi sebelumnya)
        updateKirimKeCard();
    }

    /**
     * Hitung ulang {@link #selectedCustomerPrices} = harga khusus pelanggan ditimpa harga khusus
     * LOKASI TUJUAN ({@link Customer#priceOverridesFor}) — aturan yang SAMA dengan server/web/agen.
     * Tujuan = lokasi "Kirim ke" terpilih; bila belum ada (atau namanya bukan milik pelanggan ini)
     * dan pelanggan punya lokasi → lokasi UTAMA. Pelanggan tanpa lokasi = harga pelanggan saja.
     * Hanya menghitung peta — penerapan ke baris produk tetap lewat applyResellerPricing().
     */
    private void refreshCustomerPrices() {
        Customer src = selectedPriceCustomer;
        if (src == null) {
            selectedCustomerPrices = null;
            return;
        }
        String dest = selectedDestName;
        if (src.locationNamed(dest) == null) {
            Customer.Location primary = src.getPrimaryLocation();
            dest = primary != null ? primary.name : null;
        }
        selectedCustomerPrices = src.priceOverridesFor(dest);
    }

    /**
     * Tujuan pengiriman berganti → harga khusus efektif dihitung ulang. Baris produk HANYA ditimpa
     * bila petanya memang berubah (lokasi lama & baru punya harga berbeda) — pelanggan tanpa harga
     * per lokasi tetap seperti dulu (ganti "Kirim ke" tak menyentuh harga yang sudah diedit manual).
     * Bila berubah, perilakunya sama dengan ganti reseller: harga ditulis ulang (+ komisi bila ada).
     */
    private void repriceForDestination() {
        java.util.Map<String, Double> before = selectedCustomerPrices;
        refreshCustomerPrices();
        if (java.util.Objects.equals(before, selectedCustomerPrices)) return;
        if (promosiMode) applyPromosiPricing();   // Gratis tetap 0; Berbayar → harga lokasi baru
        else applyResellerPricing();
        Toast.makeText(this, "💲 Harga mengikuti lokasi \""
                + (selectedDestName != null ? selectedDestName : "") + "\"", Toast.LENGTH_SHORT).show();
    }

    /** Tarif ongkir lokasi (Rp/galon) dari server; 0 bila tak ada. */
    private static double rateOf(Customer.Location l) {
        return l != null ? l.rate() : 0;
    }

    /** Lokasi tujuan wajib ongkir / bertarif → Ongkos Kirim = Per Galon dengan nominal tarif
     *  lokasinya. Bila Per Galon SUDAH terpilih, check() tak memicu listener, jadi nominalnya
     *  diisi ulang langsung lewat updateOngkirUI(). */
    private void applyPerGalonDefault() {
        if (toggleOngkirMode.getCheckedButtonId() == R.id.btnOngkirPerGalon) updateOngkirUI();
        else toggleOngkirMode.check(R.id.btnOngkirPerGalon);
    }

    /** Sumber foto preview untuk sebuah lokasi: foto lokasi sendiri bila ada; untuk lokasi UTAMA
     *  yang belum punya foto, jatuh ke foto rumah pelanggan (path lokal → URL server). null = tak ada. */
    private String locationPhotoSource(Customer.Location l, boolean isPrimary) {
        if (l != null && l.photo != null && !l.photo.trim().isEmpty()) return l.photo.trim();
        if (isPrimary) {
            // Foto rumah: pakai file lokal HANYA bila benar-benar ada; kalau hilang (storage dipangkas
            // / DB di-import dari perangkat lain, photo_url terisi tapi file lokal tak ada) jatuh ke URL
            // server — cermin CustomerDetailActivity.loadPhoto, supaya thumbnail tidak jadi placeholder abu.
            if (custPhotoPath != null && !custPhotoPath.isEmpty()
                    && new java.io.File(custPhotoPath).exists()) {
                return custPhotoPath;
            }
            if (custPhotoUrl != null && !custPhotoUrl.isEmpty()) return custPhotoUrl;
        }
        return null;
    }

    /** Muat thumbnail lokasi ke ImageView. File lokal langsung; URL http diunduh ke cache di
     *  background. Tag view = sumber, jadi set async diabaikan bila view sudah dipakai ulang untuk
     *  sumber lain (aman untuk daur-ulang baris ListView). allowZoom → tap membuka foto layar penuh. */
    private void loadLocationThumb(final android.widget.ImageView iv, final String source,
            final boolean allowZoom) {
        if (iv == null) return;
        iv.setTag(source);
        iv.setImageResource(android.R.drawable.ic_menu_gallery);
        iv.setOnClickListener(null);
        if (source == null || source.isEmpty()) return;
        final boolean isUrl = source.startsWith("http://") || source.startsWith("https://");
        if (!isUrl) {
            java.io.File f = new java.io.File(source);
            if (f.exists()) {
                try {
                    iv.setImageBitmap(com.crowja.damiupos.util.BitmapUtils
                            .decodeSampled(source, 256, 256));
                    if (allowZoom) iv.setOnClickListener(v -> showFullScreenLocationPhoto(source));
                } catch (Exception ignored) { }
            }
            return;
        }
        final String name = "loc_" + Integer.toHexString(source.hashCode()) + ".jpg";
        new Thread(() -> {
            final java.io.File f = com.crowja.damiupos.util.BitmapUtils.downloadToCache(
                    getApplicationContext(), source, name);
            final android.graphics.Bitmap b = f != null
                    ? com.crowja.damiupos.util.BitmapUtils.decodeSampled(f.getAbsolutePath(), 256, 256)
                    : null;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || b == null) return;
                if (!source.equals(iv.getTag())) return;   // view dipakai ulang → abaikan
                iv.setImageBitmap(b);
                if (allowZoom) iv.setOnClickListener(v -> showFullScreenLocationPhoto(f.getAbsolutePath()));
            });
        }).start();
    }

    /** Foto lokasi layar penuh (dialog hitam, tap untuk tutup) — mirror CustomerDetailActivity. */
    private void showFullScreenLocationPhoto(String path) {
        android.graphics.Bitmap bmp = com.crowja.damiupos.util.BitmapUtils.decodeForScreen(this, path);
        if (bmp == null) {
            Toast.makeText(this, "Foto tidak dapat dimuat", Toast.LENGTH_SHORT).show();
            return;
        }
        android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setImageBitmap(bmp);
        iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        iv.setBackgroundColor(android.graphics.Color.BLACK);
        iv.setAdjustViewBounds(true);
        final android.app.Dialog dialog = new android.app.Dialog(this,
                android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.setContentView(iv, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        iv.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    /** Adapter picker "Kirim ke": baris = thumbnail foto + nama (+ "utama") + koordinat + badge.
     *  Lokasi Penjemputan memakai baris yang sama tanpa badge ongkir & jumlah pengiriman. */
    private class KirimKeAdapter extends android.widget.BaseAdapter {
        private final boolean pickup;
        private final java.util.List<Customer.Location> locs;

        KirimKeAdapter(boolean pickup) {
            this.pickup = pickup;
            this.locs = pickup ? pickupLocations : selectedLocations;
        }

        @Override public int getCount() { return locs.size(); }

        @Override public Object getItem(int i) { return locs.get(i); }

        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View convertView, android.view.ViewGroup parent) {
            View row = convertView != null ? convertView
                    : getLayoutInflater().inflate(R.layout.item_kirim_ke_location, parent, false);
            Customer.Location l = locs.get(i);
            android.widget.ImageView thumb = row.findViewById(R.id.ivLocThumb);
            TextView nm = row.findViewById(R.id.tvLocName);
            TextView coord = row.findViewById(R.id.tvLocCoord);
            TextView badge = row.findViewById(R.id.tvLocBadge);
            TextView count = row.findViewById(R.id.tvLocCount);
            String name = (l.name == null || l.name.isEmpty()) ? Customer.DEFAULT_LOCATION_NAME : l.name;
            nm.setText(name + (i == 0 ? " (utama)" : ""));
            boolean hasCoord = l.lat != 0 || l.lng != 0;
            coord.setText(hasCoord
                    ? String.format(java.util.Locale.US, "%.5f, %.5f", l.lat, l.lng)
                    : "Koordinat belum diisi");
            double rate = rateOf(l);
            badge.setText(rate > 0
                    ? "🚚 Ongkir Rp" + NumberFormat.getInstance(new Locale("id", "ID")).format((long) rate) + "/galon"
                    : "🚚 Wajib Ongkir");
            badge.setVisibility(!pickup && (l.wajibOngkir || rate > 0) ? View.VISIBLE : View.GONE);
            int cnt = pickup ? 0 : deliveryCountFor(i);
            if (count != null) {
                count.clearAnimation();
                if (cnt > 0) {
                    count.setText(cnt + "× dikirim");
                    count.setVisibility(View.VISIBLE);
                    blinkViewForever(count);
                } else {
                    count.setVisibility(View.GONE);
                }
            }
            loadLocationThumb(thumb, locationPhotoSource(l, i == 0), false);
            return row;
        }
    }

    /** ID pelanggan terakhir yang sudah diperingatkan — supaya popup tidak spam
     *  saat pelanggan yang sama dipilih ulang dalam satu sesi transaksi. */
    private long lastIncompleteWarnCustomerId = -1;

    /** ID pelanggan terakhir yang gift-nya sudah diberitahukan (anti-spam popup gift). */
    private long lastGiftWarnCustomerId = -1;
    /** Gift PRODUK yang dikonfirmasi "Ya" di popup saat pelanggan dipilih — -1 = tak ada/ditolak.
     *  Dibaca doSave() untuk menambahkan barisnya (Rp0) ke transaksi yang sedang disusun, lalu
     *  diklaim/dilekatkan setelah transaksi tersimpan. Direset setiap kali pelanggan berganti. */
    private long confirmedProductGiftId = -1;
    /** Objek gift yang sama dengan {@link #confirmedProductGiftId} — dicache di sini supaya doSave()
     *  tak perlu query ulang qty/nama itemnya. Null bila confirmedProductGiftId ≤ 0. */
    private com.crowja.damiupos.db.CustomerGiftDao.Gift pendingConfirmedGift;

    /** Gerbang konfirmasi 2x-ketuk "sudah order hari ini": ID pelanggan yang sedang
     *  "diarmed" (ketukan pertama sudah terjadi) + waktunya, supaya ketukan kedua
     *  harus datang cukup cepat setelah yang pertama (bukan tak sengaja lama kemudian). */
    private long pendingDuplicateOrderConfirmCustomerId = -1;
    private long pendingDuplicateOrderConfirmArmedAt = 0;
    private static final long DUPLICATE_ORDER_CONFIRM_WINDOW_MS = 5000;

    /**
     * Vonis anti-order-ganda SE-CABANG dari server (order-insights). WAJIB dari server: tabel
     * transaksi di HP terisolasi per-perangkat, jadi order yang dibuat kurir lain atau lewat
     * dashboard TAK PERNAH punya baris lokal di sini — justru kasus yang paling ingin dicegah.
     * null = belum/ tak ada jawaban (offline) → hanya cek lokal yang berlaku.
     */
    private OrderGuardVerdict serverGuard = null;
    /** Pelanggan yang {@link #serverGuard} ini miliki — jaga dari balasan basi saat ganti pelanggan. */
    private long serverGuardCustomerId = -1;
    /** Order antrian yang popup-nya sudah ditampilkan (anti-spam saat pelanggan dipilih ulang). */
    private long lastOpenQueueWarnOrderId = -1;
    /** Pelanggan yang popup "sudah order hari ini"-nya sudah tampil. Gerbang ini dijalankan DUA kali
     *  (cek lokal saat memilih, lalu ulang saat vonis server tiba) — tanpa ini popupnya dobel. */
    private long lastDuplicateWarnCustomerId = -1;

    /** Vonis anti-order-ganda untuk satu pelanggan (lihat App\Support\DuplicateOrderGuard di web). */
    private static final class OrderGuardVerdict {
        String todayStatus;        // DONE/PENDING/TERTUNDA/DIRECT, null = belum order hari ini
        String todayTanggal;       // "Y-m-d H:i:s"
        boolean todayResumesToday;
        long openOrderId = -1;     // -1 = tak ada order yang belum selesai
        String openStatus;
        String openResumeAt;
        boolean openResumesToday;
    }

    /**
     * Pelanggan terpilih punya GIFT pending. Dua bentuk:
     *  - CUSTOM (gelas dll.) — tak berwujud item, tetap auto-klaim saat transaksi JUAL disimpan
     *    (TransactionDao.insert) → dialog INFORMATIF saja (OK).
     *  - PRODUK — berwujud baris item, jadi butuh KEPUTUSAN staf: dialog KONFIRMASI Ya/Tidak.
     *    "Ya" menyimpan pilihannya di {@link #confirmedProductGiftId}, dibaca doSave() untuk
     *    menambahkan barisnya (Rp0) ke transaksi yang SEDANG disusun — cermin popup yang sama di
     *    web (Konfirmasi Ya di form transaksi baru, App\Support\Gifts::applyProductGift).
     *    HANYA gift produk PERTAMA yang ditawarkan di sini; sisanya (bila >1) tetap ditawarkan lagi
     *    lewat popup append/discount di layar struk setelah transaksi tersimpan
     *    (ReceiptActivity#maybeOfferProductGift) — gift yang sudah dikonfirmasi di sini otomatis
     *    tak ditawarkan ulang di sana (statusnya sudah berubah begitu barisnya tertulis).
     *    Pelanggan Umum/walk-in dilewati.
     */
    /** Ongkir galon gift produk yang dikonfirmasi "Ya" ({@link com.crowja.damiupos.checkout.GiftOngkir}); 0 tanpa gift. */
    private double confirmedGiftOngkir(String ongkirType, double rate) {
        if (confirmedProductGiftId <= 0 || pendingConfirmedGift == null) return 0;
        return com.crowja.damiupos.checkout.GiftOngkir.of(ongkirType, rate, pendingConfirmedGift.qty);
    }

    private void maybeWarnPendingGift(Customer c) {
        // Pelanggan yang SAMA dipilih ulang: popup tak muncul lagi (anti-spam), jadi jawaban "Ya" yang
        // tadi harus tetap berlaku — dulu dihapus diam-diam dan gift-nya tak ikut tersimpan.
        if (c != null && c.getId() > 0 && !isUmumCustomer() && c.getId() == lastGiftWarnCustomerId) return;
        confirmedProductGiftId = -1;
        pendingConfirmedGift = null;
        if (c == null || c.getId() <= 0 || isUmumCustomer()) {
            lastGiftWarnCustomerId = -1;   // kembali ke pelanggan bergift → ditanya lagi
            return;
        }
        java.util.List<com.crowja.damiupos.db.CustomerGiftDao.Gift> gifts =
                new com.crowja.damiupos.db.CustomerGiftDao(DatabaseHelper.getInstance(this))
                        .pendingForCustomer(c.getId());
        if (gifts.isEmpty()) { lastGiftWarnCustomerId = -1; return; }
        lastGiftWarnCustomerId = c.getId();

        com.crowja.damiupos.db.CustomerGiftDao.Gift firstProduct = null;
        StringBuilder customSb = new StringBuilder();
        for (com.crowja.damiupos.db.CustomerGiftDao.Gift g : gifts) {
            if (g.isProduct()) {
                if (firstProduct == null) firstProduct = g;
                continue;
            }
            customSb.append("• ").append(g.label());
            if (g.reason != null && !g.reason.isEmpty()) customSb.append(" — ").append(g.reason);
            customSb.append('\n');
        }

        if (firstProduct != null) {
            final com.crowja.damiupos.db.CustomerGiftDao.Gift chosen = firstProduct;
            StringBuilder msg = new StringBuilder();
            msg.append(chosen.qty).append(" pcs ").append(chosen.itemName);
            if (chosen.reason != null && !chosen.reason.isEmpty()) msg.append(" — ").append(chosen.reason);
            msg.append("\n\nTambahkan sebagai baris gratis (Rp0) ke transaksi ini sekarang?");
            if (customSb.length() > 0) {
                msg.append("\n\nPelanggan ini juga punya gift lain (otomatis tercatat diberikan "
                        + "saat transaksi JUAL disimpan):\n").append(customSb);
            }
            new AlertDialog.Builder(this)
                    .setIcon(android.R.drawable.ic_dialog_info)
                    .setTitle("🎁 Pelanggan Punya Gift")
                    .setMessage(msg.toString())
                    .setPositiveButton("Ya, Tambahkan", (d, w) -> {
                        if (!isJualSelected()) {
                            // Galon Kembali tak punya baris item: gift-nya akan tercatat "diberikan"
                            // tanpa barangnya pernah keluar → tawarkan lagi saat Jual Air dipilih.
                            lastGiftWarnCustomerId = -1;
                            Toast.makeText(this, "Gift hanya bisa ikut transaksi Jual Air — ditawarkan lagi saat Jual Air dipilih.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        confirmedProductGiftId = chosen.localId;
                        pendingConfirmedGift = chosen;
                        Toast.makeText(this, "🎁 " + chosen.label() + " akan ditambahkan otomatis (Rp0) ke transaksi ini.",
                                Toast.LENGTH_LONG).show();
                    })
                    .setNegativeButton("Nanti Saja", null)
                    .show();
            return;
        }

        new AlertDialog.Builder(this)
                .setIcon(android.R.drawable.ic_dialog_info)
                .setTitle("🎁 Pelanggan Dapat Gift!")
                .setMessage("Berikan hadiah berikut kepada \"" + c.getName() + "\" saat transaksi ini:\n\n"
                        + customSb + "\nGift akan otomatis tercatat diberikan saat transaksi JUAL disimpan.")
                .setPositiveButton("OK", null)
                .show();
    }

    /**
     * Popup perintah (⚠ + suara nyaring) saat pelanggan yang order BELUM punya foto
     * rumah dan/atau koordinat: karyawan diminta melengkapinya di tempat, supaya
     * dashboard (peta persebaran + foto rumah) tidak bolong. Pelanggan Umum
     * (walk-in) dilewati. "Punya foto" = file lokal ATAU photo_url server, jadi
     * pelanggan hasil sinkron perangkat lain tidak salah diperingatkan.
     */
    private void maybeWarnIncompleteCustomer(Customer c) {
        if (c == null || isUmumCustomer() || getIntent().getBooleanExtra(EXTRA_DATA_LATER, false)) return;
        boolean noPhoto = !c.hasPhoto();
        boolean noCoord = !c.hasCoordinates();
        if (!noPhoto && !noCoord) { lastIncompleteWarnCustomerId = -1; return; }
        if (c.getId() == lastIncompleteWarnCustomerId) return;
        lastIncompleteWarnCustomerId = c.getId();

        StringBuilder missing = new StringBuilder();
        if (noPhoto) missing.append("• Belum ada FOTO rumah\n");
        if (noCoord) missing.append("• KOORDINAT lokasi belum ditandai\n");

        playIncompleteAlertSound();
        new AlertDialog.Builder(this)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setTitle("⚠️ Lengkapi Data Pelanggan!")
                .setMessage("Pelanggan \"" + c.getName() + "\" belum lengkap:\n\n"
                        + missing
                        + "\nSegera FOTO rumah dan/atau TANDAI koordinat pelanggan ini "
                        + "sebelum meninggalkan lokasi.")
                .setPositiveButton("LENGKAPI SEKARANG", (d, w) ->
                        startActivity(new Intent(this, CustomerFormActivity.class)
                                .putExtra("customer_id", c.getId())))
                .setNegativeButton("NANTI", null)
                .show();
    }

    /**
     * Gerbang anti-order-ganda: kalau pelanggan ini SUDAH punya transaksi JUAL hari ini
     * (baik yang sudah SELESAI maupun yang masih tertunda/dalam antrean delivery), staf
     * harus KETUK "Lanjutkan" DUA KALI (dalam {@link #DUPLICATE_ORDER_CONFIRM_WINDOW_MS})
     * sebelum boleh membuat transaksi kedua untuk pelanggan yang sama — mencegah order
     * ganda tak sengaja. Pelanggan Umum (walk-in, tanpa histori per-pelanggan) dilewati.
     */
    /**
     * Popup "⚠️ Pelanggan Sudah Ada di Antrian" — cermin popup web dengan nama yang sama. Muncul
     * saat pelanggan terpilih masih punya order PENDING/TERTUNDA yang BELUM diselesaikan, APA PUN
     * tanggalnya (beda dari gerbang "sudah order hari ini" yang dibatasi hari ini).
     *
     * <p>Sengaja TIDAK memblokir: operator kadang memang harus membuat order kedua. Tujuannya
     * memastikan ini bukan order ganda — sama seperti di web, tombol keduanya hanya menutup.
     * Sumber datanya vonis server ({@link #serverGuard}); tak ada padanan lokal karena antrian HP
     * hanya memuat PENDING milik perangkat ini sendiri (TERTUNDA pun tak masuk).</p>
     */
    private void maybeWarnOpenQueueOrder() {
        if (serverGuard == null || serverGuardCustomerId != selectedCustomerId) return;
        if (serverGuard.openOrderId <= 0 || isUmumCustomer()) return;
        // HANYA untuk penjualan — cermin gerbang web (fType === 'JUAL'). Galon Kembali / Jual Botol
        // untuk pelanggan yang tadi pagi order justru hal yang WAJAR, bukan indikasi order ganda.
        if (!isJualSelected()) return;
        // Anti-spam: satu order cukup diperingatkan sekali per sesi transaksi.
        if (lastOpenQueueWarnOrderId == serverGuard.openOrderId) return;
        lastOpenQueueWarnOrderId = serverGuard.openOrderId;

        String detail;
        if (Transaction.DELIVERY_TERTUNDA.equals(serverGuard.openStatus)) {
            detail = serverGuard.openResumesToday
                    ? "Order itu DITUNDA dan dijadwalkan lanjut HARI INI"
                    : "Order itu DITUNDA"
                        + (serverGuard.openResumeAt != null && serverGuard.openResumeAt.length() >= 16
                            ? ", dijadwalkan lanjut " + serverGuard.openResumeAt.substring(0, 16)
                            : "");
        } else {
            detail = "Order itu masih DALAM ANTREAN delivery";
        }

        new AlertDialog.Builder(this)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setTitle("⚠️ Pelanggan Sudah Ada di Antrian")
                .setMessage("\"" + selectedCustomerName + "\" sudah punya order yang belum "
                        + "diselesaikan.\n\n" + detail + ".\n\n"
                        + "Pastikan ini bukan order ganda — order sebelumnya belum diselesaikan.")
                .setPositiveButton("Tutup, Lanjutkan Buat Order", null)
                .setNegativeButton("Buka Antrian", (d, w) ->
                        startActivity(new android.content.Intent(this, DeliveryQueueActivity.class)))
                .show();
    }

    private void maybeWarnDuplicateOrderToday(Customer c) {
        if (c == null || c.getId() <= 0 || isUmumCustomer()) return;
        if (!isJualSelected()) return;   // lihat alasan di maybeWarnOpenQueueOrder()
        com.crowja.damiupos.db.TransactionDao.TodayOrderInfo info =
                transactionDao.getTodayOrderInfo(c.getId());
        // Vonis server MENDAHULUI baris lokal: transaksi HP terisolasi per-perangkat, jadi order
        // yang dibuat kurir lain / dashboard tak punya baris lokal sama sekali. Bila server sudah
        // menjawab untuk pelanggan INI, pakai jawabannya (termasuk saat lokal kosong).
        if (serverGuard != null && serverGuardCustomerId == c.getId()) {
            info = serverGuard.todayStatus == null ? null
                    : new com.crowja.damiupos.db.TransactionDao.TodayOrderInfo(
                            serverGuard.todayTanggal, serverGuard.todayStatus);
        }
        if (info == null) return;
        if (lastDuplicateWarnCustomerId == c.getId()) return;   // sudah diperingatkan sesi ini
        lastDuplicateWarnCustomerId = c.getId();
        // Pelanggan lain terpilih sejak ketukan pertama → lupakan arming lama.
        if (pendingDuplicateOrderConfirmCustomerId != c.getId()) {
            pendingDuplicateOrderConfirmCustomerId = -1;
        }

        String statusLabel;
        if (Transaction.DELIVERY_DONE.equals(info.deliveryStatus)) {
            statusLabel = "sudah SELESAI diantar";
        } else if (Transaction.DELIVERY_PENDING.equals(info.deliveryStatus)) {
            statusLabel = "masih DALAM ANTREAN delivery";
        } else if ("TERTUNDA".equals(info.deliveryStatus)) {
            statusLabel = "berstatus TERTUNDA";
        } else {
            statusLabel = "sudah tercatat";
        }
        String jam = "";
        if (info.tanggal != null && info.tanggal.length() >= 16) {
            jam = " pukul " + info.tanggal.substring(11, 16);
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setTitle("⚠️ Pelanggan Sudah Order Hari Ini")
                .setCancelable(false)
                .setMessage("\"" + c.getName() + "\" sudah membuat transaksi JUAL hari ini" + jam
                        + " (" + statusLabel + ").\n\n"
                        + "Yakin ingin membuat transaksi BARU lagi untuk pelanggan yang sama? "
                        + "Ketuk \"Lanjutkan\" dua kali untuk memastikan.")
                .setNegativeButton("BATAL", (d, w) -> {
                    pendingDuplicateOrderConfirmCustomerId = -1;
                    showCustomerPicker();
                })
                .setPositiveButton("LANJUTKAN", null)
                .create();
        dialog.setOnShowListener(d -> {
            android.widget.Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positive.setOnClickListener(v -> {
                long now = System.currentTimeMillis();
                boolean armed = pendingDuplicateOrderConfirmCustomerId == c.getId()
                        && (now - pendingDuplicateOrderConfirmArmedAt) <= DUPLICATE_ORDER_CONFIRM_WINDOW_MS;
                if (armed) {
                    pendingDuplicateOrderConfirmCustomerId = -1;
                    dialog.dismiss();
                } else {
                    pendingDuplicateOrderConfirmCustomerId = c.getId();
                    pendingDuplicateOrderConfirmArmedAt = now;
                    positive.setText("KETUK SEKALI LAGI");
                }
            });
        });
        dialog.show();
    }

    /** Nada alarm default (stream ALARM = nyaring, tidak ikut volume media);
     *  dibatasi 4 detik untuk nada alarm yang panjang/looping. */
    private void playIncompleteAlertSound() {
        try {
            android.net.Uri uri = android.media.RingtoneManager.getDefaultUri(
                    android.media.RingtoneManager.TYPE_ALARM);
            if (uri == null) {
                uri = android.media.RingtoneManager.getDefaultUri(
                        android.media.RingtoneManager.TYPE_NOTIFICATION);
            }
            if (uri == null) return;
            final android.media.MediaPlayer mp = new android.media.MediaPlayer();
            mp.setAudioAttributes(new android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            mp.setDataSource(this, uri);
            mp.prepare();
            mp.start();
            new android.os.Handler(getMainLooper()).postDelayed(() -> {
                try { mp.stop(); } catch (Exception ignored) {}
                try { mp.release(); } catch (Exception ignored) {}
            }, 4000);
        } catch (Exception ignored) {
            // Suara hanya penekanan — popup tetap tampil walau audio gagal.
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_NEW_CUSTOMER && resultCode == RESULT_OK && data != null) {
            long newId = data.getLongExtra(CustomerFormActivity.EXTRA_NEW_CUSTOMER_ID, -1);
            if (newId > 0) {
                Customer c = customerDao.getById(newId);
                // Pelanggan baru yang dinamai persis "Umum" = bucket walk-in → tetap lewat
                // gerbang konfirmasi TEGAS (jangan lolos lewat jalur Pelanggan Baru).
                if (c != null && CustomerDao.UMUM_NAME.equals(c.getName())) confirmUmumSelection(c);
                else if (c != null) applySelectedCustomer(c);
            }
        }
    }

    /**
     * Cek Free tier monthly limit ({@link BuildConfig#FREE_MAX_TRX_PER_MONTH})
     * sebelum simpan. Pro lewat tanpa cek. Hit limit → paywall, kalau unlock
     * via rewarded ad, save() langsung diretry.
     */
    /**
     * Total ongkir sesuai isian form SAAT INI — cermin perhitungan di updateTotal()/doSave():
     * Per Galon = nominal × jumlah galon, Borongan = nominal apa adanya, Tanpa = 0.
     */
    private double currentOngkirTotal() {
        String mode = getSelectedOngkirType();
        if (Transaction.ONGKIR_NONE.equals(mode)) return 0;
        double v = 0;
        String s = etOngkir.getText() != null ? etOngkir.getText().toString().trim() : "";
        if (!s.isEmpty()) {
            try { v = Double.parseDouble(s); } catch (NumberFormatException ignored) {}
        }
        if (Transaction.ONGKIR_BORONGAN.equals(mode)) return v;
        int galon = getTotalJumlah();   // galon AIR — 🍶 botol tak kena ongkir per galon
        if (galon <= 0 && TransactionItem.bottleQty(items) > 0) return 0;   // botol saja: per galon = Rp 0 (pakai Borongan)
        return v * Math.max(1, galon);
    }

    /**
     * Gerbang "ongkir tidak cocok dengan status pelanggan", diperiksa SAAT TRANSAKSI DIBUAT.
     *
     * <p>Popup di toggle ongkir hanya menangkap satu jalan masuk (staf menekan "Tanpa"). Ketidak-
     * cocokan juga terbentuk lewat jalan lain: pelanggan dipilih SETELAH mode diatur, nominal ongkir
     * dikosongkan manual saat mode masih Per Galon, atau transaksi dibuka dari pintasan. Karena itu
     * pemeriksaannya dipasang di jalur simpan — sekali, untuk semua jalan masuk. Dua arah: wajib
     * ongkir tapi Rp 0, dan bebas ongkir tapi ditagih.</p>
     *
     * <p>Tombol lanjut sengaja butuh DUA klik agar keputusannya sadar, bukan refleks menutup popup.</p>
     *
     * @return true bila boleh lanjut; false bila popup dibuka (lanjut lewat {@code onProceed}).
     */
    private boolean ongkirGate(Runnable onProceed) {
        if (ongkirAcknowledged) return true;
        if (!isJualSelected()) return true;              // JUAL_BOTOL & KEMBALI tak punya ongkir
        if (selectedCustomerId == -1) return true;       // belum ada pelanggan → belum ada statusnya
        // Promosi GRATIS memang pemberian tanpa ongkir — bukan ketidakcocokan (lihat applyPromosiPricing).
        if (promosiMode && isPromosiGratis()) return true;
        // 🧺 Bagi ke beberapa lokasi: dicek PER LOKASI (status wajib ongkir milik lokasinya sendiri).
        if (multiLocMode) return checkoutOngkirGate(onProceed);

        final double total = currentOngkirTotal();
        final boolean missing = selectedWajibOngkir && total <= 0;
        final boolean unexpected = !selectedWajibOngkir && total > 0;
        if (!missing && !unexpected) return true;

        NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
        String msg = missing
                ? "Pelanggan ini ditandai \"Wajib Ongkir\", tetapi transaksi ini TANPA ONGKIR (Rp 0)."
                : "Pelanggan ini TIDAK ditandai Wajib Ongkir, tetapi transaksi ini dikenakan ongkir Rp "
                        + nf.format(Math.round(total)) + ".";
        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(missing ? "⚠️ Pelanggan Wajib Ongkir" : "⚠️ Pelanggan Bebas Ongkir")
                .setMessage(msg + "\n\nPerbaiki dulu, atau tekan \"Tetap lanjutkan\" DUA KALI "
                        + "untuk melanjutkan dengan keputusan Anda.")
                .setNegativeButton("Perbaiki dulu", (d, w) -> revealSaleField(
                        tilOngkir.getVisibility() == View.VISIBLE ? etOngkir : ongkirModeContainer))
                .setPositiveButton("Tetap lanjutkan", null)   // listener dipasang manual di bawah
                .create();
        // Listener dipasang SETELAH show(): listener bawaan selalu menutup dialog pada klik pertama,
        // padahal klik pertama di sini hanya menegaskan.
        dlg.setOnShowListener(d -> {
            final int[] clicks = {0};
            final android.widget.Button go = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
            go.setOnClickListener(v -> {
                if (++clicks[0] < 2) {
                    go.setText("Klik sekali lagi untuk lanjut");
                    return;
                }
                ongkirAcknowledged = true;
                dlg.dismiss();
                onProceed.run();
            });
        });
        dlg.show();
        return false;
    }

    private void trySave() {
        refreshTrxDateToNow();   // kartu tanggal ikut waktu simpan (juga sisa jadwal Tertunda yang dibatalkan)
        // Pelanggan masih punya pesanan MENUNGGU di antrean HP ini → tanya "sekalian Selesai?" dulu.
        if (!pendingOrderGate(this::trySave)) return;
        // Ongkir tak cocok dgn status pelanggan → popup; simpan diteruskan dari dalam popup.
        if (!ongkirGate(this::trySave)) return;
        // Order ganda: periksa ULANG ke server tepat sebelum menyimpan; simpan diteruskan dari
        // dalam popup, pola yang sama dengan ongkirGate di atas.
        if (!duplicateOrderSaveGate(this::trySave)) return;

        SettingsDao settingsCheck = new SettingsDao(DatabaseHelper.getInstance(this));
        if (settingsCheck.isProActive()) {
            save();
            return;
        }
        int monthly = transactionDao.countThisMonth();
        // 🧺 Bagi ke beberapa lokasi menulis SATU transaksi per lokasi → kuota dihitung per leg.
        int adding = multiLocMode ? Math.max(1, CheckoutPart.active(checkoutParts).size()) : 1;
        if (monthly + adding <= BuildConfig.FREE_MAX_TRX_PER_MONTH) {
            save();
            return;
        }
        String reason = "Pengguna Gratis dibatasi " + BuildConfig.FREE_MAX_TRX_PER_MONTH
                + " transaksi/bulan. Upgrade Pro untuk transaksi tanpa batas.";
        PaywallDialogFragment.show(getSupportFragmentManager(), reason, this::save);
    }

    /** Vonis order-ganda yang SUDAH disetujui operator pada percobaan simpan ini (lihat
     *  {@link #duplicateOrderSaveGate}). Direset tiap kali pelanggan berganti. */
    private boolean saveDupAcknowledged = false;

    /**
     * Gerbang order-ganda TEPAT SEBELUM SIMPAN — tanya ulang ke server, jangan percaya vonis lama.
     *
     * <p>Kenapa perlu: dua popup yang sudah ada ({@link #maybeWarnDuplicateOrderToday} dan
     * {@link #maybeWarnOpenQueueOrder}) berjalan saat pelanggan DIPILIH, dan vonisnya diambil sekali
     * lalu disimpan di memori. Kalau perangkat LAIN membuat order untuk pelanggan yang sama di
     * antara "memilih" dan "menyimpan", vonis itu sudah basi dan tak ada yang memeriksanya lagi.
     * Persis begitu order ganda "mas gandung" 31 Agt 2026 lolos: order pertama masuk server 11:48,
     * form di perangkat kedua sudah terbuka sejak sebelum itu, lalu disimpan 11:53 tanpa
     * pemeriksaan ulang. Web tak punya celah ini karena gerbangnya dicek saat submit.
     *
     * <p>Sifatnya tetap MEMPERINGATKAN, bukan memblokir — order kedua yang sah memang kadang perlu
     * dibuat, jadi konfirmasinya ketuk-dua-kali seperti popup saudaranya.
     *
     * <p>Gagal menghubungi server = LANJUT menyimpan. Kurir di lapangan tak boleh kehilangan
     * transaksi karena sinyal jelek; gerbang ini menambah lapisan, bukan menggantikan kerja offline.
     *
     * @return true bila boleh lanjut simpan sekarang; false bila ditahan (dilanjutkan dari popup)
     */
    /** Sudah ditanya sekali untuk simpan ini (Ya/Simpan Saja) — jangan tanya ulang saat trySave dipanggil lagi. */
    private boolean pendingOrderAcked = false;
    /** Pesanan menunggu yang disetujui "Tandai Selesai" — baru ditandai SESUDAH transaksi barunya
     *  tersimpan, supaya batal di dialog berikutnya tak meninggalkannya berstatus Selesai. */
    private final List<Long> pendingDoneIds = new ArrayList<>();

    /** Tombol simpan ditekan lagi → persetujuan "Tandai Selesai" yang belum dijalankan ditanya ulang. */
    private void resetPendingDone() {
        if (pendingDoneIds.isEmpty()) return;
        pendingDoneIds.clear();
        pendingOrderAcked = false;
    }

    /** Jalankan "Tandai Selesai" yang disetujui — dipanggil hanya sesudah transaksi baru TERSIMPAN. */
    private void markPendingDone() {
        for (Long id : pendingDoneIds) {
            // Bisa sudah selesai / dibatalkan lewat sinkron selagi dialog terbuka → cek ulang statusnya.
            Transaction q = transactionDao.getById(id);
            if (q != null && TransactionDao.isQueuedForDelivery(q.getDeliveryStatus())) {
                transactionDao.markDelivered(id);
            }
        }
        pendingDoneIds.clear();
    }

    /**
     * Kasus "Wedangan Emon" (2026-10-19): RAFI mengantar lalu hanya mencatat "Tukar botol galon" tanpa
     * menekan Selesai pada pesanannya; pesanan tetap menunggu, dialihkan ke ADHI yang mengantar LAGI.
     * Saat staf menyimpan transaksi untuk pelanggan yang masih punya pesanan menunggu di antrean HP ini,
     * tanyakan: tandai pesanan itu Selesai sekalian? ("Simpan Saja" = memang order lain.)
     *
     * @return true bila boleh lanjut simpan; false bila ditahan (dilanjutkan dari dialog)
     */
    private boolean pendingOrderGate(Runnable again) {
        if (pendingOrderAcked) return true;
        if (selectedCustomerId <= 0 || isUmumCustomer() || promosiMode) return true;
        final java.util.List<Transaction> pend = new ArrayList<>();
        try {
            for (Transaction q : transactionDao.getDeliveryQueue()) {
                if (q != null && q.getCustomerId() == selectedCustomerId && !q.isOpenDispatch()) pend.add(q);
            }
        } catch (Exception e) {
            return true;   // jangan pernah menghalangi simpan karena pemeriksaan gagal
        }
        if (pend.isEmpty()) return true;

        StringBuilder sb = new StringBuilder("\"").append(selectedCustomerName).append("\" masih punya pesanan MENUNGGU di Antrian Delivery HP ini:").append("\n").append("\n");
        for (Transaction q : pend) {
            sb.append("• ").append(q.getJumlahGalon()).append(" galon").append(q.getDeliveryQueuedAt() != null ? " · masuk " + com.crowja.damiupos.util.Ts.hm(q.getDeliveryQueuedAt()) : "").append("\n");
        }
        sb.append("\n").append("Kalau pesanan itu SUDAH kamu antar sekarang, tandai Selesai sekalian supaya kurir lain tidak mengantarnya lagi dan uangnya tercatat di kamu.");
        boolean proofRequired = new SyncSettings(settingsDao).isDeviceProofRequired() || settingsDao.isDeliveryProofRequired();
        AlertDialog.Builder b = new AlertDialog.Builder(this).setCancelable(false)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setTitle("⚠️ Pesanan Pelanggan Ini Masih Menunggu")
                .setMessage(sb.toString())
                .setNegativeButton("Batal", null)
                .setNeutralButton("Order lain, simpan saja", (d, w) -> { pendingDoneIds.clear(); pendingOrderAcked = true; again.run(); });
        if (proofRequired) {
            // Perangkat wajib foto bukti → Selesai hanya dari Antrian Delivery (gerbang fotonya di sana).
            b.setPositiveButton("Buka Antrian Delivery", (d, w) -> startActivity(new Intent(this, DeliveryQueueActivity.class)));
        } else {
            b.setPositiveButton("✅ Tandai Selesai & Simpan", (d, w) -> {
                pendingDoneIds.clear();
                for (Transaction q : pend) pendingDoneIds.add(q.getId());   // ditandai di markPendingDone
                pendingOrderAcked = true;
                again.run();
            });
        }
        b.show();
        return false;
    }

    private boolean duplicateOrderSaveGate(Runnable onProceed) {
        if (saveDupAcknowledged) return true;
        if (selectedCustomerId <= 0 || isUmumCustomer() || !isJualSelected()) return true;
        com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(settingsDao);
        if (!cfg.isEnrolled()) return true;
        final String uuid = customerDao.getSyncUuidById(selectedCustomerId);
        if (uuid == null || uuid.isEmpty()) return true;

        final long targetCustomerId = selectedCustomerId;
        final android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
        wait.setMessage("Memeriksa order ganda…");
        wait.setCancelable(false);
        wait.show();

        new Thread(() -> {
            OrderGuardVerdict v = null;
            try {
                org.json.JSONObject res = new com.crowja.damiupos.sync.SyncApi(cfg).orderInsights(uuid);
                v = new OrderGuardVerdict();
                org.json.JSONObject ot = res.optJSONObject("ordered_today");
                if (ot != null) {
                    v.todayStatus = ot.isNull("delivery_status") ? null : ot.optString("delivery_status");
                    v.todayTanggal = ot.isNull("tanggal") ? null : ot.optString("tanggal");
                }
                org.json.JSONObject oo = res.optJSONObject("open_order");
                if (oo != null) {
                    v.openOrderId = oo.optLong("id", -1);
                    v.openStatus = oo.isNull("delivery_status") ? null : oo.optString("delivery_status");
                }
            } catch (Exception ignored) {
                v = null;   // offline / server lama → lanjut simpan
            }
            final OrderGuardVerdict verdict = v;
            runOnUiThread(() -> {
                try { wait.dismiss(); } catch (Throwable ignored) {}
                if (isFinishing() || isDestroyed()) return;
                // Pelanggan berganti selagi menunggu → biarkan operator menekan Simpan lagi.
                if (selectedCustomerId != targetCustomerId) return;
                boolean clash = verdict != null
                        && (verdict.todayStatus != null || verdict.openOrderId > 0);
                if (!clash) {
                    saveDupAcknowledged = true;
                    onProceed.run();
                    return;
                }
                showDuplicateSaveWarning(verdict, onProceed);
            });
        }).start();

        return false;
    }

    /** Popup gerbang simpan: jelaskan order yang sudah ada, minta ketuk-dua-kali untuk lanjut. */
    private void showDuplicateSaveWarning(OrderGuardVerdict v, Runnable onProceed) {
        StringBuilder detail = new StringBuilder();
        if (v.todayStatus != null) {
            String jam = (v.todayTanggal != null && v.todayTanggal.length() >= 16)
                    ? " pukul " + v.todayTanggal.substring(11, 16) : "";
            detail.append("• Sudah ada transaksi JUAL hari ini").append(jam);
            if (Transaction.DELIVERY_DONE.equals(v.todayStatus)) detail.append(" (sudah SELESAI diantar)");
            else if (Transaction.DELIVERY_PENDING.equals(v.todayStatus)) detail.append(" (masih DALAM ANTREAN)");
            else if ("TERTUNDA".equals(v.todayStatus)) detail.append(" (TERTUNDA)");
            detail.append('\n');
        }
        if (v.openOrderId > 0) {
            detail.append("• Masih ada order yang BELUM diselesaikan");
            if (v.openStatus != null) detail.append(" (").append(v.openStatus).append(')');
            detail.append('\n');
        }

        final int[] clicks = {0};
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setCancelable(false)
                .setTitle("⚠️ Cek Dulu — Kemungkinan Order Ganda")
                .setMessage("Pelanggan ini sudah punya order di cabang (bisa dari perangkat lain "
                        + "atau dashboard):\n\n" + detail
                        + "\nSimpan transaksi BARU ini juga? Ketuk \"Tetap Simpan\" dua kali.")
                .setNegativeButton("BATAL", null)
                .setPositiveButton("Tetap Simpan", null)
                .create();
        dlg.setOnShowListener(d -> {
            android.widget.Button go = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
            go.setOnClickListener(v2 -> {
                if (++clicks[0] < 2) {
                    go.setText("KETUK SEKALI LAGI");
                    return;
                }
                saveDupAcknowledged = true;
                dlg.dismiss();
                onProceed.run();
            });
        });
        dlg.show();
    }

    /** Popup "pelanggan promosi kembali order" — dijalankan lalu meneruskan ke struk (onContinue). */
    private void showRepeatPromoDialog(String custName, Runnable onContinue) {
        String name = (custName != null && !custName.isEmpty()) ? custName : "Pelanggan";
        new AlertDialog.Builder(this)
                .setTitle("🎉 Pelanggan Promosi Kembali Order!")
                .setMessage("\"" + name + "\" dulu diakuisisi lewat promosi galon GRATIS, dan sekarang "
                        + "KEMBALI order. Promosi berhasil jadi pelanggan berulang — berikan pelayanan "
                        + "terbaik agar terus setia! 🙌")
                .setCancelable(false)
                .setPositiveButton("Lanjut", (d, w) -> onContinue.run())
                .show();
    }

    private void save() {
        EditText[] checked = {etBottlePrice, etJumlahKembali, etHargaGantiRugi, etJumlahRusak};
        if (newSaleUi) for (EditText et : checked) if (et != null) et.setError(null);
        validateAndConfirm();
        // Kolom yang ditolak bisa terlipat atau di luar layar → buka dan gulir ke sana.
        if (newSaleUi) {
            for (EditText et : checked) {
                if (et != null && et.getError() != null) { revealSaleField(et); break; }
            }
        }
    }

    private void validateAndConfirm() {
        if (selectedCustomerId == -1) {
            Toast.makeText(this, "Pilih pelanggan terlebih dahulu", Toast.LENGTH_SHORT).show();
            return;
        }

        if (multiLocMode && isJualSelected()) {
            saveCheckout();   // 🧺 satu leg JUAL per lokasi
            return;
        }

        // Kirim ke perangkat lain di luar wilayahnya → konfirmasi dulu (sekali; Ya memanggil save() lagi).
        if (isJualSelected() && !regionConfirmed) {
            String regionMsg = regionMismatchMessage(selectedAssignUuid(), selectedDestLat, selectedDestLng);
            if (regionMsg != null) { confirmRegionThen(regionMsg, this::save); return; }
        }
        regionConfirmed = false;

        boolean isJual = isJualSelected();
        int totalJumlah = 0;
        double subtotal = 0;
        double ongkir = 0;
        double totalHarga = 0;
        String ongkirType = Transaction.ONGKIR_NONE;

        // Kunjungan TANPA barang (mis. ambil galon kosong sambil menagih hutang lama): keranjang
        // kosong boleh disimpan bila pelanggan masih punya hutang — uang yang diterima berasal dari
        // pelunasan hutang itu (nominalnya WAJIB > 0, lihat askSettleDebt mode wajib). Cermin web:
        // tombol kirim aktif bila "uang diterima" > 0, bukan hanya bila harga penjualan > 0.
        boolean debtOnlyVisit = false;
        if (isJual) {
            if (items.isEmpty()) {
                if (!promosiMode && selectedCustomerId > 0 && !isUmumCustomer()
                        && new com.crowja.damiupos.db.CustomerDebtDao(DatabaseHelper.getInstance(this))
                                .balanceFor(selectedCustomerId) > 0) {
                    debtOnlyVisit = true;
                } else {
                    Toast.makeText(this, "Tambahkan minimal 1 item", Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            // totalJumlah = galon AIR (ongkir per galon & kolom jumlah_galon); baris 🍶 botol hanya menambah subtotal.
            for (TransactionItem it : items) {
                if (!it.isBottle()) totalJumlah += it.jumlah;
                subtotal += it.getSubtotal();
            }
            if (TransactionItem.bottleQty(items) > 0 && TransactionItem.bottleUnitPrice(items) <= 0) {
                if (etBottlePrice != null) etBottlePrice.setError("Harga botol harus > 0");
                Toast.makeText(this, "Harga botol galon harus > 0", Toast.LENGTH_SHORT).show();
                return;
            }
            ongkirType = getSelectedOngkirType();
            if (!Transaction.ONGKIR_NONE.equals(ongkirType)) {
                String s = etOngkir.getText() != null ? etOngkir.getText().toString().trim() : "";
                if (!s.isEmpty()) {
                    try { ongkir = Double.parseDouble(s); } catch (NumberFormatException ignored) {}
                }
            }
            // Botol saja + Per Galon: ongkir Rp 0 dan tarifnya tak disimpan (edit web menghitung tarif × jumlah_galon).
            if (Transaction.ONGKIR_PER_GALON.equals(ongkirType) && totalJumlah <= 0
                    && TransactionItem.bottleQty(items) > 0) {
                ongkir = 0;
            }
            if (Transaction.ONGKIR_BORONGAN.equals(ongkirType)) {
                totalHarga = subtotal + ongkir;
            } else if (Transaction.ONGKIR_NONE.equals(ongkirType)) {
                totalHarga = subtotal;
            } else {
                // + ongkir galon gift produk yang dikonfirmasi (galon itu ikut diantar, owner 21/10/2026).
                totalHarga = subtotal + ongkir * totalJumlah + confirmedGiftOngkir(ongkirType, ongkir);
            }
            // Botol yang dibeli sudah masuk subtotal (baris 🍶) — tak ada lagi harga_botol × galon.
            formDiskon = diskonFor(totalHarga);
            totalHarga -= formDiskon;
        } else {
            formDiskon = 0;
            String qtyStr = etJumlahKembali.getText() != null
                    ? etJumlahKembali.getText().toString().trim() : "";
            if (qtyStr.isEmpty()) {
                etJumlahKembali.setError("Wajib diisi");
                return;
            }
            try {
                totalJumlah = Integer.parseInt(qtyStr);
            } catch (NumberFormatException e) {
                etJumlahKembali.setError("Angka tidak valid");
                return;
            }
            if (totalJumlah <= 0) {
                etJumlahKembali.setError("Harus > 0");
                return;
            }
            // Ganti rugi galon rusak — hanya dihitung jika mode "Ganti Rugi"
            if (isGantiRugiSelected()) {
                double hargaGR = parseDoubleOr(etHargaGantiRugi, 0);
                if (hargaGR <= 0) {
                    etHargaGantiRugi.setError("Harga ganti rugi harus > 0");
                    return;
                }
                int rusak = parseIntOr(etJumlahRusak, -1);
                if (rusak < 0) rusak = totalJumlah;
                if (rusak <= 0) {
                    etJumlahRusak.setError("Jumlah botol galon rusak harus > 0");
                    return;
                }
                if (rusak > totalJumlah) {
                    etJumlahRusak.setError("Tidak boleh > jumlah kembali");
                    return;
                }
                totalHarga = hargaGR * rusak;
            }
        }

        int jumlahKembali = 0;
        if (isJual) {
            String k = etJumlahKembali.getText() != null ? etJumlahKembali.getText().toString().trim() : "";
            if (!k.isEmpty()) {
                try {
                    jumlahKembali = Integer.parseInt(k);
                } catch (NumberFormatException e) {
                    etJumlahKembali.setError("Angka tidak valid");
                    return;
                }
            }
            if (jumlahKembali < 0) {
                etJumlahKembali.setError("Tidak boleh negatif");
                return;
            }
        }

        // Pengaman Pelanggan UMUM (UI sudah menyembunyikan opsinya — ini lapis kedua):
        // galon keluar/masuk tidak dicatat → tipe "Galon Kembali" diblok dan jumlah
        // galon kembali pada JUAL dipaksa 0.
        if (isUmumCustomer()) {
            if (!isJual) {
                new AlertDialog.Builder(this)
                        .setIcon(android.R.drawable.ic_dialog_alert)
                        .setTitle("⚠️ Pelanggan Umum")
                        .setMessage("Transaksi \"Galon Kembali\" tidak tersedia untuk Pelanggan "
                                + "Umum — galon keluar/masuk tidak dicatat. Pilih pelanggan terdaftar.")
                        .setPositiveButton("OK", null)
                        .show();
                return;
            }
            jumlahKembali = 0;
        }

        // 📥 Galon Kembali yang dijemput kurir wajib punya titik jemput. Titik dibekukan di sini: yang disimpan
        // = yang disetujui di dialog, walau onResume memuat ulang daftar lokasi selagi dialog terbuka.
        final Customer.Location pickup = isJual ? null : pickupLocation();
        final boolean courierPickup = !isJual && PickupLocationLogic.isCourierPickup(selectedAssignUuid());
        if (courierPickup && !PickupLocationLogic.usable(pickup)) {
            showPickupLocationMissing();
            return;
        }

        // Galon kembali melebihi galon DIPINJAM pelanggan → peringatan TEGAS berkedip (field kolom
        // berkedip + toast). Muncul 2x sebagai konfirmasi, lalu tetap boleh lanjut (staf bisa menimpa,
        // mis. konsumen mengembalikan botol lama ekstra). Hanya JUAL pelanggan terdaftar (bukan Umum).
        if (isJual && selectedCustomerId > 0 && !isUmumCustomer() && jumlahKembali > selectedHeld) {
            returnOverWarnCount++;
            blinkView(etJumlahKembali);
            Toast.makeText(this, "❗ Galon kembali (" + jumlahKembali + ") melebihi galon dipinjam "
                    + "pelanggan (" + selectedHeld + "). Periksa lagi — tekan Simpan sekali lagi untuk tetap lanjut.",
                    Toast.LENGTH_LONG).show();
            if (returnOverWarnCount < 2) return;
        }

        // Confirmation dialog
        NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
        SpannableStringBuilder msg = new SpannableStringBuilder();
        int colorKeluar = Color.parseColor("#D32F2F");
        int colorKembali = Color.parseColor("#2E7D32");
        final int cartBottles = TransactionItem.bottleQty(items);
        final String derivedOwnership = isJual
                ? umumSafeOwnership(TransactionItem.deriveOwnership(getSelectedOwnership(), totalJumlah, cartBottles))
                : Transaction.OWNERSHIP_PINJAM;
        if (isJual) {
            appendOwnershipLines(msg, derivedOwnership, totalJumlah, cartBottles);
            appendStyled(msg, "Botol Galon Kembali: " + jumlahKembali + " botol galon\n\n", colorKembali, true, 1.15f);
        } else {
            appendStyled(msg, "Botol Galon Kembali: " + totalJumlah + " botol galon\n", colorKembali, true, 1.15f);
            if (totalHarga > 0) {
                double hargaGR = parseDoubleOr(etHargaGantiRugi, 0);
                int rusak = parseIntOr(etJumlahRusak, -1);
                if (rusak < 0) rusak = totalJumlah;
                appendStyled(msg, "Botol Galon Rusak: " + rusak + " × Rp " + nf.format(hargaGR) + "\n",
                        colorKeluar, true, 1.05f);
                appendStyled(msg, "Ganti Rugi: Rp " + nf.format(totalHarga) + "\n\n",
                        Color.parseColor("#1565C0"), true, 1.1f);
            } else {
                msg.append("\n");
            }
        }
        msg.append("Pelanggan: ").append(selectedCustomerName).append("\n");
        if (courierPickup) {
            msg.append(PickupLocationLogic.destPrefix(true)).append(pickup.name).append("\n");
        }
        if (isJual) {
            for (TransactionItem it : items) {
                msg.append("• ").append(it.productName).append(": ")
                        .append(String.valueOf(it.jumlah)).append(" x Rp ")
                        .append(nf.format(it.hargaPerGalon)).append("\n");
            }
            if (Transaction.ONGKIR_PER_GALON.equals(ongkirType) && ongkir > 0) {
                msg.append("Ongkir/botol galon: Rp ").append(nf.format(ongkir)).append("\n");
                double giftOngkir = confirmedGiftOngkir(ongkirType, ongkir);
                if (giftOngkir > 0) {
                    msg.append("Ongkir galon gift: Rp ").append(nf.format(giftOngkir)).append("\n");
                }
            } else if (Transaction.ONGKIR_BORONGAN.equals(ongkirType) && ongkir > 0) {
                msg.append("Ongkir borongan: Rp ").append(nf.format(ongkir)).append("\n");
            } else {
                msg.append("Ongkir: -\n");
            }
            if (debtOnlyVisit) {
                msg.append("Tanpa penjualan — sekalian tagih hutang lama (nominal ditanyakan berikutnya).\n");
            }
            msg.append("\n");
            appendStyled(msg, "Total: Rp " + nf.format(totalHarga),
                    Color.parseColor("#1565C0"), true, 1.1f);
            // Pencairan komisi: tampilkan rincian potongan dari saldo komisi reseller.
            double saldoPotong = saldoDipotong();
            double cashbackPotong = cashbackDipotong();
            if (saldoPotong > 0) {
                appendStyled(msg, "\nDibayar dari Saldo Komisi: − Rp "
                                + nf.format(Math.round(saldoPotong)),
                        Color.parseColor("#2E7D32"), true, 1.0f);
            }
            if (cashbackPotong > 0) {
                appendStyled(msg, "\nDibayar dari Saldo Cashback: − Rp "
                                + nf.format(Math.round(cashbackPotong)),
                        Color.parseColor("#2E7D32"), true, 1.0f);
            }
            if (saldoPotong > 0 || cashbackPotong > 0) {
                double sisaBayar = Math.max(0, totalHarga - saldoPotong - cashbackPotong);
                appendStyled(msg, "\nSisa Dibayar: Rp " + nf.format(Math.round(sisaBayar)),
                        Color.parseColor("#1565C0"), true, 1.05f);
            }
        }

        final int fTotalJumlah = totalJumlah;
        final int fJumlahKembali = jumlahKembali;
        final double fOngkir = ongkir;
        final double fTotal = totalHarga;
        final boolean fIsJual = isJual;
        final boolean fDebtOnly = debtOnlyVisit;
        final String fOngkirType = ongkirType;
        final String fOwnership = derivedOwnership;
        // Harga satuan botol (baris 🍶); uangnya sudah di items — tak dilipat lagi ke total di luar baris.
        final double fHargaBotol = isJual ? TransactionItem.bottleUnitPrice(items) : 0;

        if (newSaleUi) {
            // Cabang yang sama dengan dialog lama di bawah, tetapi cara bayar dipilih di dialog ini juga.
            boolean bayar = fIsJual && !(promosiMode && isPromosiGratis() && fTotal <= 0);
            showSaleConfirm(msg, bayar, fDebtOnly, method -> {
                pendingPayment = method;
                if (method != null) {
                    askSettleDebt(method, () -> doSave(fIsJual, fTotalJumlah, fOngkir, fTotal,
                            fJumlahKembali, fOngkirType, fOwnership, fHargaBotol, null), fDebtOnly);
                } else {
                    doSave(fIsJual, fTotalJumlah, fOngkir, fTotal, fJumlahKembali,
                            fOngkirType, fOwnership, fHargaBotol, pickup);
                }
            });
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Konfirmasi Transaksi")
                .setMessage(msg)
                .setPositiveButton(fIsJual ? "Lanjut" : "Simpan", (d, w) -> {
                    // Promosi GRATIS dengan total Rp 0 → tidak ada yang dibayar, jadi dialog
                    // metode pembayaran dilewati. (Gratis + ongkir berbayar → total > 0 →
                    // metode pembayaran tetap ditanya, untuk pencatatan ongkirnya.)
                    boolean gratisPromo = promosiMode && isPromosiGratis() && fTotal <= 0;
                    if (fIsJual && !gratisPromo) {
                        // JUAL: wajib pilih metode pembayaran dulu.
                        // Kunjungan tanpa barang: "Hutang (bayar nanti)" tak ditawarkan (tak ada yang
                        // dihutangkan) dan dialog pelunasan WAJIB diisi > 0 — tanpa uang masuk,
                        // transaksi kosong tak boleh tersimpan.
                        showPaymentPicker(method -> {
                            pendingPayment = method;
                            // Punya hutang lama? Tawarkan sekalian menagihnya SEBELUM simpan, supaya
                            // baris pelunasannya bisa ditautkan ke transaksi ini.
                            askSettleDebt(method, () -> doSave(fIsJual, fTotalJumlah, fOngkir, fTotal,
                                    fJumlahKembali, fOngkirType, fOwnership, fHargaBotol, null), fDebtOnly);
                        }, fDebtOnly);
                    } else {
                        pendingPayment = null; // KEMBALI / promosi gratis: tidak ada pembayaran
                        doSave(fIsJual, fTotalJumlah, fOngkir, fTotal, fJumlahKembali,
                                fOngkirType, fOwnership, fHargaBotol, pickup);
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    /**
     * Baris popup konfirmasi soal botol: dibeli (baris 🍶) lalu sisa galon air menurut kepemilikannya —
     * dipinjam (keluar) atau botol sendiri.
     */
    private void appendOwnershipLines(SpannableStringBuilder msg, String ownership, int water, int bottles) {
        int colorInfo = Color.parseColor("#1565C0");
        int colorKeluar = Color.parseColor("#D32F2F");
        if (bottles > 0) {
            appendStyled(msg, "Botol Galon Dibeli: " + bottles + " botol\n", colorInfo, true, 1.15f);
        }
        int rest = Math.max(0, water - bottles);
        if (rest <= 0 && bottles > 0) return;
        if (Transaction.OWNERSHIP_BAWA_SENDIRI.equals(ownership)) {
            appendStyled(msg, "Botol Galon Bawa Sendiri: " + rest + " botol\n", colorInfo, true, 1.15f);
        } else if (!Transaction.OWNERSHIP_BELI.equals(ownership)) {
            appendStyled(msg, "Botol Galon Keluar (Pinjam): " + rest + " botol galon\n", colorKeluar, true, 1.15f);
        }
    }

    /** Field: metode pembayaran yang dipilih sebelum simpan transaksi JUAL. */
    private String pendingPayment;

    /** Field: nominal pelunasan hutang lama yang disetujui operator sebelum simpan (0 = tidak ada). */
    private double pendingDebtPay;

    /**
     * Tawarkan "sekalian lunasi hutang" saat pelanggan terpilih masih punya sisa hutang. Nominalnya
     * UANG TAMBAHAN yang diterima — tagihan transaksi ini TIDAK berubah, jadi omzet tak tergerus.
     * Dilewati bila transaksi ini sendiri dibayar HUTANG (melunasi hutang pada nota yang justru
     * menambah hutang tidak masuk akal). Nominal tetap dipagari sisa hutang di CustomerDebtDao.
     */
    private void askSettleDebt(String method, Runnable next) {
        askSettleDebt(method, next, false);
    }

    /**
     * @param mandatory true untuk kunjungan TANPA barang (keranjang kosong): satu-satunya uang yang
     *                  masuk adalah pelunasan ini, jadi nominal WAJIB > 0 dan membatalkan dialog
     *                  membatalkan penyimpanan (bukan lanjut menyimpan transaksi kosong).
     */
    private void askSettleDebt(String method, Runnable next, boolean mandatory) {
        pendingDebtPay = 0;
        double sisa = (selectedCustomerId > 0 && !Transaction.PAY_HUTANG.equals(method))
                ? new com.crowja.damiupos.db.CustomerDebtDao(DatabaseHelper.getInstance(this))
                        .balanceFor(selectedCustomerId)
                : 0;
        if (sisa <= 0) {
            if (mandatory) {
                Toast.makeText(this, "Pelanggan ini tidak punya hutang lagi — tambahkan minimal 1 item",
                        Toast.LENGTH_LONG).show();
                return;
            }
            next.run();
            return;
        }

        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        final android.widget.EditText nominal = new android.widget.EditText(this);
        nominal.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        nominal.setText(String.valueOf((long) Math.round(sisa)));
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(nominal);

        String sisaTxt = java.text.NumberFormat.getNumberInstance(new java.util.Locale("in", "ID"))
                .format(Math.round(sisa));
        AlertDialog.Builder b = new AlertDialog.Builder(this).setView(box);
        if (mandatory) {
            b.setTitle("Tagih Hutang")
                    .setMessage(selectedCustomerName + " masih punya hutang Rp " + sisaTxt
                            + ". Transaksi ini tanpa penjualan — nominal di bawah adalah uang yang diterima.")
                    .setNegativeButton("Batal", null)
                    .setPositiveButton("Tagih", (d, w) -> {
                        double v;
                        try {
                            v = Double.parseDouble(nominal.getText().toString().trim());
                        } catch (NumberFormatException ex) {
                            v = 0;
                        }
                        if (v <= 0) {
                            Toast.makeText(this, "Nominal harus lebih dari 0", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        pendingDebtPay = v;
                        next.run();
                    });
        } else {
            b.setTitle("Sekalian Lunasi Hutang?")
                    .setMessage(selectedCustomerName + " masih punya hutang Rp " + sisaTxt
                            + ". Tagihan transaksi ini tidak berubah — nominal di bawah adalah uang tambahan.")
                    .setNegativeButton("Nanti saja", (d, w) -> next.run())
                    .setPositiveButton("Tagih", (d, w) -> {
                        try {
                            pendingDebtPay = Double.parseDouble(nominal.getText().toString().trim());
                        } catch (NumberFormatException ex) {
                            pendingDebtPay = 0;
                        }
                        next.run();
                    })
                    .setOnCancelListener(d -> next.run());
        }
        b.show();
    }

    /** Callback metode pembayaran. */
    private interface OnPayment { void onPick(String method); }

    /** Dialog pilih metode pembayaran: Tunai / QRIS / Transfer / Hutang. */
    private void showPaymentPicker(OnPayment cb) {
        showPaymentPicker(cb, false);
    }

    /** @param withoutHutang true = tanpa opsi "Hutang (bayar nanti)" (kunjungan tanpa barang). */
    private void showPaymentPicker(OnPayment cb, boolean withoutHutang) {
        final String[] labels = withoutHutang
                ? new String[]{"Tunai", "QRIS", "Transfer"}
                : new String[]{"Tunai", "QRIS", "Transfer", "Hutang (bayar nanti)"};
        final String[] values = withoutHutang
                ? new String[]{Transaction.PAY_TUNAI, Transaction.PAY_QRIS, Transaction.PAY_TRANSFER}
                : new String[]{Transaction.PAY_TUNAI, Transaction.PAY_QRIS,
                        Transaction.PAY_TRANSFER, Transaction.PAY_HUTANG};
        new AlertDialog.Builder(this)
                .setTitle("Metode Pembayaran")
                .setItems(labels, (d, which) -> cb.onPick(values[which]))
                .setNegativeButton("Batal", null)
                .show();
    }

    private void updateTanggalTrxButton() {
        if (tvSelectedTrxDate == null) return;
        try {
            Date d = trxDbFmt.parse(selectedTrxDate);
            if (d != null) {
                // 2 baris (card sempit): tanggal di atas, jam di bawah.
                tvSelectedTrxDate.setText(trxDateOnlyFmt.format(d)
                        + (newSaleUi ? " " : "\n") + trxTimeOnlyFmt.format(d));
            } else {
                tvSelectedTrxDate.setText("Sekarang");
            }
        } catch (Exception e) {
            tvSelectedTrxDate.setText("Sekarang");
        }
        refreshSaleOptions();
    }

    /**
     * "⏸ Pesanan Tertunda" — popup jadwal lanjut otomatis dengan preset (+3 jam / Besok jam buka /
     * Lusa jam buka), cermin popup web (App\Support\TertundaSchedule + trxScheduleQuick di
     * transactions/create.blade.php). Konfirmasi → set tertundaRequested + geser selectedTrxDate ke
     * jadwal ini (tanggal transaksi ikut jadwal, BUKAN hari dibuat) → lanjut ke trySave() biasa.
     */
    private void showTertundaScheduleDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_tertunda_schedule, null);
        TextView tvAt = dialogView.findViewById(R.id.tvTertundaAt);
        com.google.android.material.chip.Chip chip3h = dialogView.findViewById(R.id.chipTertunda3h);
        com.google.android.material.chip.Chip chipTomorrow = dialogView.findViewById(R.id.chipTertundaTomorrow);
        com.google.android.material.chip.Chip chip15 = dialogView.findViewById(R.id.chipTertunda15);
        com.google.android.material.chip.Chip chipDay2 = dialogView.findViewById(R.id.chipTertundaDay2);

        String openTime = settingsDao.getOpsOpenTime();
        int openH = 8, openM = 0;
        try {
            String[] p = openTime.split(":");
            openH = Integer.parseInt(p[0].trim());
            openM = Integer.parseInt(p[1].trim());
        } catch (Exception ignored) {}
        final int fOpenH = openH, fOpenM = openM;
        chipTomorrow.setText("Besok " + openTime);
        chipDay2.setText("Lusa " + openTime);

        // Default = besok jam buka cabang (cermin TertundaSchedule::defaultResumeAt di web).
        final Calendar[] holder = new Calendar[1];
        Calendar def = Calendar.getInstance();
        def.add(Calendar.DATE, 1);
        def.set(Calendar.HOUR_OF_DAY, fOpenH);
        def.set(Calendar.MINUTE, fOpenM);
        def.set(Calendar.SECOND, 0);
        holder[0] = def;

        Runnable refreshLabel = () -> tvAt.setText(trxDateOnlyFmt.format(holder[0].getTime())
                + "   " + trxTimeOnlyFmt.format(holder[0].getTime()));
        refreshLabel.run();

        chip3h.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.HOUR_OF_DAY, 3);
            holder[0] = c;
            refreshLabel.run();
        });
        chipTomorrow.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DATE, 1);
            c.set(Calendar.HOUR_OF_DAY, fOpenH);
            c.set(Calendar.MINUTE, fOpenM);
            c.set(Calendar.SECOND, 0);
            holder[0] = c;
            refreshLabel.run();
        });
        chip15.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DATE, 1);
            c.set(Calendar.HOUR_OF_DAY, 15);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            holder[0] = c;
            refreshLabel.run();
        });
        chipDay2.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DATE, 2);
            c.set(Calendar.HOUR_OF_DAY, fOpenH);
            c.set(Calendar.MINUTE, fOpenM);
            c.set(Calendar.SECOND, 0);
            holder[0] = c;
            refreshLabel.run();
        });
        tvAt.setOnClickListener(v -> {
            Calendar cur = holder[0];
            new android.app.DatePickerDialog(this, (dpView, year, month, day) -> {
                new android.app.TimePickerDialog(this, (tpView, hour, minute) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(year, month, day, hour, minute, 0);
                    holder[0] = picked;
                    refreshLabel.run();
                }, cur.get(Calendar.HOUR_OF_DAY), cur.get(Calendar.MINUTE), true).show();
            }, cur.get(Calendar.YEAR), cur.get(Calendar.MONTH), cur.get(Calendar.DAY_OF_MONTH)).show();
        });

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("⏸ Tunda Pesanan")
                .setView(dialogView)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Lanjutkan", null)   // override di bawah agar validasi tak menutup dialog
                .create();
        dlg.setOnShowListener(di -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Calendar resume = holder[0];
            if (resume.getTimeInMillis() <= System.currentTimeMillis()) {
                Toast.makeText(this, "Jadwal lanjut harus di masa depan", Toast.LENGTH_SHORT).show();
                return;
            }
            tertundaRequested = true;
            tertundaResumeAtDb = trxDbFmt.format(resume.getTime());
            selectedTrxDate = tertundaResumeAtDb;   // tanggal transaksi ikut jadwal (cermin web)
            trxDatePickedManually = false;          // tanggal pilihan staf (bila ada) sudah tergantikan jadwal
            updateTanggalTrxButton();
            dlg.dismiss();
            resetPendingDone();
            trySave();
        }));
        dlg.show();
    }

    /** "KIRIM {REL}, {HARI TANGGAL} pukul {HH:mm} WIB" — cermin TertundaSchedule::noteLabel di web,
     *  ditempel ke Catatan transaksi supaya jadwal kirim terbaca langsung tanpa buka detail. */
    private String tertundaNoteLabel(Date resume) {
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0); today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0); today.set(Calendar.MILLISECOND, 0);
        Calendar resumeDay = Calendar.getInstance();
        resumeDay.setTime(resume);
        resumeDay.set(Calendar.HOUR_OF_DAY, 0); resumeDay.set(Calendar.MINUTE, 0);
        resumeDay.set(Calendar.SECOND, 0); resumeDay.set(Calendar.MILLISECOND, 0);
        long diffDays = Math.round((resumeDay.getTimeInMillis() - today.getTimeInMillis()) / 86400000.0);
        String rel;
        if (diffDays < 0) {
            long n = -diffDays;
            rel = n == 1 ? "KEMARIN" : (n + " HARI LALU");
        } else if (diffDays == 0) {
            rel = "HARI INI";
        } else if (diffDays == 1) {
            rel = "BESOK";
        } else if (diffDays == 2) {
            rel = "LUSA";
        } else {
            rel = diffDays + " HARI LAGI";
        }
        String date = new SimpleDateFormat("EEEE d MMMM yyyy", new Locale("id", "ID"))
                .format(resume).toUpperCase(new Locale("id", "ID"));
        String time = new SimpleDateFormat("HH:mm", Locale.US).format(resume);
        return "KIRIM " + rel + ", " + date + " pukul " + time + " WIB";
    }

    /** Date picker → time picker, simpan ke selectedTrxDate. */
    private void showTrxDateTimePicker() {
        Calendar cal = Calendar.getInstance();
        try {
            Date d = trxDbFmt.parse(selectedTrxDate);
            if (d != null) cal.setTime(d);
        } catch (Exception ignored) {}
        new android.app.DatePickerDialog(this, (dpView, year, month, day) -> {
            new android.app.TimePickerDialog(this, (tpView, hour, minute) -> {
                Calendar picked = Calendar.getInstance();
                picked.set(year, month, day, hour, minute, 0);
                selectedTrxDate = trxDbFmt.format(picked.getTime());
                trxDatePickedManually = true;
                updateTanggalTrxButton();
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    /**
     * Tanggal transaksi = waktu SIMPAN, bukan waktu form dibuka: form yang ditinggal terbuka melewati
     * tengah malam dulu membukukan penjualan (dan nomor struknya) ke hari kemarin. Tanggal yang dipilih
     * staf lewat picker dan jadwal Pesanan Tertunda tidak disentuh.
     */
    private void refreshTrxDateToNow() {
        if (trxDatePickedManually || (tertundaRequested && tertundaResumeAtDb != null)) return;
        selectedTrxDate = trxDbFmt.format(new Date());
        updateTanggalTrxButton();
    }

    /**
     * Simpan nomor WA pelanggan ke KONTAK HP begitu transaksinya tersimpan, bila belum ada.
     *
     * <p>Gunanya untuk WhatsApp: extra "jid" (yang membuat WA membuka chat pelanggan LANGSUNG,
     * tanpa layar "Kirim ke…") hanya dihormati untuk nomor yang tersimpan sebagai kontak — diuji
     * langsung di perangkat, lihat {@link com.crowja.damiupos.wa.WaContactEnsure}. Dengan menyimpan
     * di sini, semua fitur kirim-WA berikutnya (struk, Follow Up, Laporan Kendala Pengiriman) sudah
     * menemukan pelanggan itu di kontak dan bisa membuka chat-nya seketika.
     *
     * <p>Di THREAD LATAR: ini query + tulis ke ContentProvider kontak, bukan pekerjaan UI thread.
     * Sepenuhnya best-effort — tanpa izin kontak atau bila gagal, transaksinya TIDAK terpengaruh.
     * Nomor yang sudah ada tak pernah digandakan (PhoneLookup mencocokkan 08…/+62…/62…).
     */
    private void ensureCustomerSavedInContacts() {
        final String name = selectedCustomerName;
        final String phone = selectedCustomerPhone;
        if (phone == null || phone.trim().isEmpty()) return;
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            try {
                com.crowja.damiupos.wa.WaContactEnsure.ensure(app, name, phone);
            } catch (Throwable ignored) {
                // kontak cuma pelengkap; jangan pernah menjatuhkan alur transaksi
            }
        }).start();
    }

    private double parseDoubleOr(EditText et, double def) {
        if (et == null || et.getText() == null) return def;
        String s = et.getText().toString().trim();
        if (s.isEmpty()) return def;
        try { return Double.parseDouble(s); } catch (NumberFormatException e) { return def; }
    }

    private int parseIntOr(EditText et, int def) {
        if (et == null || et.getText() == null) return def;
        String s = et.getText().toString().trim();
        if (s.isEmpty()) return def;
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return def; }
    }

    private void appendStyled(SpannableStringBuilder sb, String text,
                              int color, boolean bold, float sizeMul) {
        int start = sb.length();
        sb.append(text);
        int end = sb.length();
        sb.setSpan(new ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (bold) {
            sb.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), start, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (sizeMul != 1f) {
            sb.setSpan(new RelativeSizeSpan(sizeMul), start, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    /**
     * Isi SATU baris transaksi yang ditulis {@link #persistRow} — nilai yang dulu dibaca doSave langsung
     * dari form. Order tunggal mengisinya dari form ({@link #doSave}); checkout multi-lokasi mengisinya
     * per lokasi ({@link #doSaveCheckout}), jadi tiap leg melewati jalur tulis yang SAMA persis.
     */
    private static final class RowSpec {
        boolean isJual;
        List<TransactionItem> items = new ArrayList<>();   // item terbayar (tanpa bonus/gift)
        int totalJumlah;
        double ongkir;
        String ongkirType;
        double totalHarga;
        String ownership;
        double hargaBotol;
        int kembali;
        String tanggal;
        String destName;
        double destLat, destLng;
        /** Checkout: nama tujuan SELALU ditulis (order tunggal hanya bila berkoordinat). */
        boolean destAlways;
        String assignedDeviceUuid;
        double saldoUsed, cashbackUsed;
        double diskon;
        String note = "";
    }

    /** Konteks leg checkout multi-lokasi (null = order tunggal). */
    private static final class CheckoutCtx {
        final String uuid;
        final int seq, size;
        /** Order kembali pertama — dihitung SEKALI sebelum leg mana pun ditulis, berlaku untuk semua leg. */
        final boolean firstRepeat;

        CheckoutCtx(String uuid, int seq, int size, boolean firstRepeat) {
            this.uuid = uuid;
            this.seq = seq;
            this.size = size;
            this.firstRepeat = firstRepeat;
        }

        boolean isPrimary() { return seq == 1; }
    }

    /** Hasil {@link #persistRow}. */
    private static final class SavedRow {
        long id;
        String uuid;
        Transaction trx;
        int totalJumlah;   // termasuk qty gift produk (leg utama)
        boolean firstRepeat;
        List<TransactionItem> bonusGranted = new ArrayList<>();
        double hargaGR;
        int rusak;
    }

    private void doSave(boolean isJual, int totalJumlah, double ongkir,
                        double totalHarga, int jumlahKembali, String ongkirType,
                        String ownership, double hargaBotol, Customer.Location pickup) {
        if (savingTrx) return;   // tombol dialog terketuk dua kali / dialog bertumpuk → order jangan tercatat ganda
        // Persist last ownership selection for next transaction. Umum dilewati: ownership-nya
        // DIPAKSA "Botol Sendiri" (bukan pilihan staf) dan restore di onCreate hanya mengenal
        // BELI/PINJAM — mempersistnya akan menimpa preferensi asli staf dengan PINJAM.
        if (isJual && ownership != null && !isUmumCustomer()) {
            settingsDao.setLastGalonOwnership(ownership);
        }
        // Promosi GRATIS = pemberian gratis di lokasi → SELALU Rp 0, apa pun status Wajib Ongkir
        // pelanggan. Invarian ditegakkan di TITIK SIMPAN (bukan hanya lewat toggle ongkir di UI,
        // yang bisa bocor karena urutan init) supaya tak ada ongkir yang menyusup ke riwayat
        // ("Rp 1.000" palsu). Semua harga item sudah dipaksa 0 (applyPromosiPricing) → total = 0
        // langsung (BUKAN total − ongkir: untuk ongkir Per Galon, `ongkir` adalah tarif/galon
        // sedangkan total memuat tarif×jumlah, jadi pengurangan satu unit menyisakan sisa saat
        // qty ≥ 2). Server juga menjaga ini lewat penanda [PROMOSI] (guardPromoOngkir).
        if (isJual && promosiMode && isPromosiGratis()) {
            totalHarga = 0;
            ongkir = 0;
            ongkirType = Transaction.ONGKIR_NONE;
            formDiskon = 0;
        }

        refreshTrxDateToNow();   // dialog konfirmasi bisa terbuka melewati tengah malam
        // Gift PRODUK hanya punya baris item di JUAL (persistRow) — transaksi Galon Kembali tak boleh
        // mengklaimnya, kalau tidak gift tercatat "diberikan" padahal pelanggan tak menerima apa pun.
        if (!isJual && confirmedProductGiftId > 0) {
            confirmedProductGiftId = -1;
            pendingConfirmedGift = null;
            lastGiftWarnCustomerId = -1;   // simpan gagal lalu pindah ke Jual Air → gift ditawarkan lagi
        }

        // Satu baris dari isian form — jalur tulis yang SAMA dengan tiap leg checkout multi-lokasi
        // (doSaveCheckout). Efek sekali-per-order (gift produk, inbox, pelunasan hutang, saldo komisi,
        // Selesaikan, struk) tetap di sini, sesudahnya.
        RowSpec spec = new RowSpec();
        spec.isJual = isJual;
        spec.items = items;
        spec.totalJumlah = totalJumlah;
        spec.ongkir = ongkir;
        spec.ongkirType = ongkirType;
        spec.totalHarga = totalHarga;
        spec.ownership = ownership;
        spec.hargaBotol = hargaBotol;
        spec.kembali = jumlahKembali;
        spec.tanggal = selectedTrxDate;
        spec.diskon = isJual ? formDiskon : 0;
        spec.destName = isJual ? selectedDestName : pickup != null ? pickup.name : null;
        spec.destLat = isJual ? selectedDestLat : pickup != null ? pickup.lat : 0;
        spec.destLng = isJual ? selectedDestLng : pickup != null ? pickup.lng : 0;
        spec.assignedDeviceUuid = selectedAssignUuid();
        // Pelanggan reseller membayar sebagian/seluruh order dari saldo komisinya / saldo cashback.
        spec.saldoUsed = isJual ? saldoDipotong() : 0;
        spec.cashbackUsed = isJual ? cashbackDipotong() : 0;
        spec.note = etCatatan.getText() != null ? etCatatan.getText().toString().trim() : "";
        double saldoUsed = spec.saldoUsed;
        double cashbackUsed = spec.cashbackUsed;
        long inboxId = getIntent().getLongExtra(EXTRA_INBOX_ID, -1);

        // Baris transaksi + efek sekali-per-ordernya ditulis dalam SATU transaksi DB (cermin
        // doSaveCheckout): dulu insert yang gagal tetap diikuti klaim gift, inbox SELESAI, pelunasan
        // hutang & potong saldo komisi — semuanya untuk penjualan yang tak pernah ada.
        SavedRow saved = null;
        double paidDebt = 0;
        Exception failure = null;
        final boolean pickupCancelledBefore = pickupCancelled;
        savingTrx = true;
        android.database.sqlite.SQLiteDatabase db = DatabaseHelper.getInstance(this).getWritableDatabase();
        try {
            db.beginTransaction();
            try {
                saved = persistRow(spec, null);
                // 🎁 Gift PRODUK dikonfirmasi "Ya" saat pelanggan dipilih: barisnya sudah tertulis (persistRow,
                // sebelum insert); sekarang KLAIM/LEKATKAN gift-nya — cermin App\Support\Gifts::
                // applyProductGift di web. Order yang masih di antrean delivery (PENDING/TERTUNDA) belum
                // sungguh sampai ke pelanggan → hanya DILEKATKAN, "sungguh diberikan" menunggu Selesai
                // (TransactionDao.markDelivered → CustomerGiftDao.finalizeAttachedForTransaction).
                if (confirmedProductGiftId > 0) {
                    String giftTrxUuid = transactionDao.getSyncUuidById(saved.id);
                    if (giftTrxUuid != null && !giftTrxUuid.isEmpty()) {
                        com.crowja.damiupos.model.Transaction savedForGift = transactionDao.getById(saved.id);
                        String gds = savedForGift != null ? savedForGift.getDeliveryStatus() : null;
                        boolean giftQueued = com.crowja.damiupos.model.Transaction.DELIVERY_PENDING.equals(gds)
                                || com.crowja.damiupos.model.Transaction.DELIVERY_TERTUNDA.equals(gds);
                        new com.crowja.damiupos.db.CustomerGiftDao(DatabaseHelper.getInstance(this))
                                .redeemOne(confirmedProductGiftId, giftTrxUuid, settingsDao.getCurrentUserName(), giftQueued);
                    }
                }
                // Pesanan Terjadwal: tandai inbox SELESAI TEPAT saat transaksi tersimpan (bukan saat tombol
                // ditekan) → flag selesai = "sudah dibuatkan transaksi". Batal simpan = inbox tetap PENDING.
                if (inboxId > 0) {
                    new com.crowja.damiupos.db.OrderInboxDao(DatabaseHelper.getInstance(this))
                            .updateStatus(inboxId, com.crowja.damiupos.model.OrderInbox.STATUS_APPROVED, saved.id);
                }
                // Pelunasan hutang lama yang disetujui di dialog → baris 'payment' (dipagari ulang oleh DAO),
                // ditautkan ke uuid transaksi ini supaya jejaknya jelas di web & perangkat lain.
                if (isJual && pendingDebtPay > 0 && selectedCustomerId > 0) {
                    paidDebt = new com.crowja.damiupos.db.CustomerDebtDao(DatabaseHelper.getInstance(this))
                            .pay(selectedCustomerId, pendingDebtPay, transactionDao.getSyncUuidById(saved.id),
                                    settingsDao.getCurrentUserName(), "Dilunasi saat transaksi");
                    if (paidDebt > 0) {
                        // Penanda yang SAMA dengan yang ditulis web (TransactionController) -- ia dibaca
                        // manusia di Detail Transaksi dan disaring dari struk pelanggan. Tanpa ini, nota
                        // yang sama tampak beda tergantung dicatat lewat HP atau dashboard.
                        String bayarMarker = "[BAYAR HUTANG Rp "
                                + java.text.NumberFormat.getNumberInstance(new java.util.Locale("in", "ID"))
                                        .format(Math.round(paidDebt)) + "]";
                        String catatanKini = saved.trx.getCatatan() != null ? saved.trx.getCatatan() : "";
                        if (!catatanKini.contains("[BAYAR HUTANG")) {
                            transactionDao.updateCatatan(saved.id,
                                    (catatanKini.isEmpty() ? "" : catatanKini + "\n") + bayarMarker);
                        }
                    }
                }
                // Saldo komisi terpakai → catat pencairan (TYPE_UANG, tanpa expense depot)
                // sehingga saldo komisi reseller berkurang sesuai yang dipotong.
                if (saldoUsed > 0) {
                    long wdId = new com.crowja.damiupos.db.ResellerWithdrawalDao(DatabaseHelper.getInstance(this))
                            .insertForSale(selectedCustomerId, com.crowja.damiupos.db.ResellerWithdrawalDao.TYPE_UANG,
                                    0, saldoUsed, "Bayar transaksi pakai saldo komisi",
                                    transactionDao.getSyncUuidById(saved.id));
                    if (wdId <= 0) throw new IllegalStateException("potongan saldo komisi tidak tertulis");
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        } catch (Exception e) {
            failure = e;   // termasuk COMMIT yang gagal (mis. penyimpanan HP penuh)
        }
        if (failure != null || saved == null) {
            savingTrx = false;                         // boleh dicoba lagi
            pickupCancelled = pickupCancelledBefore;   // pembatalan tugas ambil galon ikut di-rollback
            android.util.Log.e("TransactionActivity", "doSave gagal", failure);
            Toast.makeText(this, "Transaksi gagal disimpan — tidak ada yang tercatat. Coba simpan lagi.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        long newTrxId = saved.id;
        totalJumlah = saved.totalJumlah;   // + qty gift produk, seperti dulu (dipakai dasar poin di bawah)
        double hargaGR = saved.hargaGR;
        int rusak = saved.rusak;
        boolean isFirstRepeatOrder = saved.firstRepeat;
        List<TransactionItem> productBonusGranted = saved.bonusGranted;

        confirmedProductGiftId = -1;
        pendingConfirmedGift = null;
        pendingDebtPay = 0;
        if (paidDebt > 0) {
            Toast.makeText(this, "Pelunasan hutang dicatat: Rp "
                    + java.text.NumberFormat.getNumberInstance(new java.util.Locale("in", "ID"))
                            .format(Math.round(paidDebt)), Toast.LENGTH_LONG).show();
        }
        if (inboxId > 0) com.crowja.damiupos.wa.OrderAlertService.refresh(this);
        ensureCustomerSavedInContacts();
        markPendingDone();   // "Tandai Selesai & Simpan": pesanan lama baru ditutup sesudah yang ini tersimpan
        // "Simpan & Selesaikan": order yang baru masuk antrean langsung ditandai Selesai (jalur sama
        // dgn Selesaikan di Antrian Delivery → completed_by, kredit galon, finalisasi gift ikut).
        if (completeAfterSave) {
            completeAfterSave = false;
            Transaction saved2 = transactionDao.getById(newTrxId);
            if (saved2 != null && Transaction.DELIVERY_PENDING.equals(saved2.getDeliveryStatus())) {
                transactionDao.markDelivered(newTrxId);
            }
        }
        // Transaksi baru (JUAL masuk Antrian Delivery) → dorong segera ke dashboard
        // tanpa menunggu polling ~60 detik, supaya antrean delivery real-time.
        com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());

        if (isJual) {
            Intent r = new Intent(this, ReceiptActivity.class);
            r.putExtra(ReceiptActivity.EXTRA_CUSTOMER_NAME, selectedCustomerName);
            r.putExtra(ReceiptActivity.EXTRA_CUSTOMER_PHONE, selectedCustomerPhone);
            r.putExtra(ReceiptActivity.EXTRA_CUSTOMER_ID, selectedCustomerId);
            // Gift yang baru di-klaim transaksi ini (TransactionDao.insert) → tampil di struk.
            r.putExtra(ReceiptActivity.EXTRA_GIFT_TRX_UUID, transactionDao.getSyncUuidById(newTrxId));
            // Gift PRODUK belum diklaim: ditawarkan lewat popup di layar struk, yang butuh _id
            // transaksi ini untuk menuliskan baris gift-nya kembali.
            r.putExtra(ReceiptActivity.EXTRA_GIFT_TRX_ID, newTrxId);
            // Token link lacak → dibawa ke struk supaya tombol "Kirim Struk + Tracking" bisa
            // mengirim link pantau pengiriman ke pelanggan.
            com.crowja.damiupos.model.Transaction savedTrx = transactionDao.getById(newTrxId);
            if (savedTrx != null && savedTrx.getDeliveryToken() != null) {
                r.putExtra(ReceiptActivity.EXTRA_DELIVERY_TOKEN, savedTrx.getDeliveryToken());
            }
            if (savedTrx != null && savedTrx.getReceiptNo() != null) {
                r.putExtra(ReceiptActivity.EXTRA_RECEIPT_NO, savedTrx.getReceiptNo());
            }
            // 🔁 Order kembali pertama — 'prioritized' dibaca dari BARIS TERSIMPAN (bukan niat), sama
            // seperti delivery token di atas: TransactionDao.insert() menggerbang penulisan kolom
            // prioritas ke baris yang benar-benar masuk antrian, jadi ini mencerminkan hasil sungguhan.
            if (isFirstRepeatOrder) {
                r.putExtra(ReceiptActivity.EXTRA_FIRST_REPEAT_ORDER, true);
                r.putExtra(ReceiptActivity.EXTRA_FIRST_REPEAT_PRIORITIZED,
                        savedTrx != null && savedTrx.getOrderPriorityAt() != null);
            }
            // 🎁 Bonus "Beli N Gratis 1" terpenuhi — popup di layar struk (cermin popup web).
            if (!productBonusGranted.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (TransactionItem g : productBonusGranted) {
                    if (sb.length() > 0) sb.append(", ");
                    sb.append(g.jumlah).append("× ").append(g.productName);
                }
                r.putExtra(ReceiptActivity.EXTRA_PRODUCT_BONUS_GRANTED, sb.toString());
            }
            if (forwardedInboxSenderName != null) {
                r.putExtra(ReceiptActivity.EXTRA_INBOX_SENDER_NAME, forwardedInboxSenderName);
            }
            // Item yang TERSIMPAN (keranjang + baris "(Bonus)" + gift), bukan keranjang mentah — struk &
            // popup gift di sana harus berangkat dari isi yang sama dengan barisnya di DB.
            r.putExtra(ReceiptActivity.EXTRA_ITEMS_JSON,
                    TransactionItem.listToJson(saved.trx.getItems()));
            if (savedTrx != null) r.putExtra(ReceiptActivity.EXTRA_TANGGAL, savedTrx.getTanggal());
            r.putExtra(ReceiptActivity.EXTRA_JUMLAH_KEMBALI, jumlahKembali);
            r.putExtra(ReceiptActivity.EXTRA_ONGKIR, ongkir);
            r.putExtra(ReceiptActivity.EXTRA_ONGKIR_TYPE, ongkirType);
            r.putExtra(ReceiptActivity.EXTRA_DISKON, formDiskon);
            // Kepemilikan + harga botol WAJIB ikut: tanpa keduanya composeTextStruk menghitung
            // biaya botol = 0, lalu SISA total yang tak terjelaskan dilempar ke baris "Ongkir" —
            // pelanggan yang tidak diantar menerima struk bertuliskan ongkir puluhan ribu.
            // Struk yang dibuka ulang dari Riwayat sudah benar karena hydrateFromTransaction
            // mengisi kedua extra ini; jalur langsung setelah simpan yang tertinggal.
            r.putExtra(ReceiptActivity.EXTRA_OWNERSHIP, ownership);
            // Botol dibeli = baris 🍶 di EXTRA_ITEMS_JSON (sudah di total) → tak ada lagi suku harga_botol × galon.
            r.putExtra(ReceiptActivity.EXTRA_HARGA_BOTOL, 0.0);
            r.putExtra(ReceiptActivity.EXTRA_TOTAL_HARGA, totalHarga);
            String catatanStr = etCatatan.getText() != null ? etCatatan.getText().toString().trim() : "";
            r.putExtra(ReceiptActivity.EXTRA_CATATAN, catatanStr);
            if (pendingPayment != null) r.putExtra(ReceiptActivity.EXTRA_PAYMENT_METHOD, pendingPayment);
            // Pencairan komisi: bagian yang dibayar dari saldo komisi + sisa saldo, untuk struk.
            if (saldoUsed > 0) {
                r.putExtra(ReceiptActivity.EXTRA_SALDO_DIPOTONG, saldoUsed);
                r.putExtra(ReceiptActivity.EXTRA_SALDO_AFTER, Math.max(0, resellerSaldo - saldoUsed));
            }
            // Potongan SALDO CASHBACK → struk (foto & teks WA) menampilkan "Dari saldo cashback" +
            // "Sisa dibayar". Nilainya yang BENAR-BENAR tercatat di buku besar (sudah di-cap DAO).
            if (cashbackUsed > 0) {
                r.putExtra(ReceiptActivity.EXTRA_CASHBACK_DIPOTONG, cashbackUsed);
            }

            if (settingsDao.isPointsEnabled()) {
                double ppa = settingsDao.getPointsPerAmount();
                int reward = settingsDao.getPointsRewardThreshold();
                // Exclude biaya beli botol galon (baris 🍶) dari dasar perhitungan poin
                double thisTrxBasis = totalHarga - TransactionItem.bottleValue(items);
                if (thisTrxBasis < 0) thisTrxBasis = 0;
                int pointsThisTrx = (int) Math.floor(thisTrxBasis / ppa);
                // Lifetime dihitung dari penjualan saja, mengurangi porsi harga botol. Transaksi ini SUDAH
                // tersimpan, jadi sudah ikut di jumlah SQL-nya — menambahkannya lagi menggandakan poinnya.
                double lifetime = transactionDao.getTotalJualPointsBasisByCustomer(selectedCustomerId);
                double lifetimePrev = Math.max(0, lifetime - thisTrxBasis);
                int totalPoints = (int) Math.floor(lifetime / ppa);
                int pointsBefore = (int) Math.floor(lifetimePrev / ppa);
                int rewardsBefore = reward > 0 ? pointsBefore / reward : 0;
                int rewardsAfter = reward > 0 ? totalPoints / reward : 0;
                boolean rewardUnlocked = rewardsAfter > rewardsBefore;
                r.putExtra(ReceiptActivity.EXTRA_POINTS_ENABLED, true);
                r.putExtra(ReceiptActivity.EXTRA_POINTS_EARNED, pointsThisTrx);
                r.putExtra(ReceiptActivity.EXTRA_POINTS_TOTAL, totalPoints);
                r.putExtra(ReceiptActivity.EXTRA_POINTS_REWARD, reward);
                r.putExtra(ReceiptActivity.EXTRA_REWARD_UNLOCKED, rewardUnlocked);
                r.putExtra(ReceiptActivity.EXTRA_REWARDS_NEW_COUNT, rewardsAfter - rewardsBefore);
            }
            // JUAL masuk Antrian Delivery → struk dikirim ke pelanggan saat order Selesai.
            r.putExtra(ReceiptActivity.EXTRA_DEFER_CUSTOMER_SEND, true);
            // Popup konversi promosi: pelanggan yang DULU diakuisisi lewat galon GRATIS kini KEMBALI
            // order (sinyal promo berhasil, selaras kolom "Order Ulang" di web Promosi Marketing).
            // Tampilkan dulu, baru lanjut ke struk. Detektor pakai data lokal (offline-friendly).
            final Intent receiptIntent = r;
            String trxTanggal = savedTrx != null ? savedTrx.getTanggal() : null;
            if (transactionDao.isRepeatFromFreePromo(selectedCustomerId, trxTanggal)) {
                showRepeatPromoDialog(selectedCustomerName, () -> { startActivity(receiptIntent); finish(); });
            } else {
                startActivity(receiptIntent);
                finish();
            }
        } else {
            if (totalHarga > 0) {
                Intent r = new Intent(this, ReceiptActivity.class);
                r.putExtra(ReceiptActivity.EXTRA_CUSTOMER_NAME, selectedCustomerName);
                r.putExtra(ReceiptActivity.EXTRA_CUSTOMER_PHONE, selectedCustomerPhone);
                r.putExtra(ReceiptActivity.EXTRA_CUSTOMER_ID, selectedCustomerId);
                if (forwardedInboxSenderName != null) {
                    r.putExtra(ReceiptActivity.EXTRA_INBOX_SENDER_NAME, forwardedInboxSenderName);
                }
                r.putExtra(ReceiptActivity.EXTRA_PRODUCT_NAME, "Ganti Rugi Botol Galon Rusak");
                r.putExtra(ReceiptActivity.EXTRA_JUMLAH, rusak);
                r.putExtra(ReceiptActivity.EXTRA_HARGA_PER_GALON, hargaGR);
                r.putExtra(ReceiptActivity.EXTRA_ONGKIR, 0.0);
                r.putExtra(ReceiptActivity.EXTRA_ONGKIR_TYPE, Transaction.ONGKIR_NONE);
                r.putExtra(ReceiptActivity.EXTRA_TOTAL_HARGA, totalHarga);
                r.putExtra(ReceiptActivity.EXTRA_IS_GANTI_RUGI, true);
                r.putExtra(ReceiptActivity.EXTRA_TANGGAL, spec.tanggal);
                r.putExtra(ReceiptActivity.EXTRA_GANTI_RUGI_KEMBALI, totalJumlah);
                String catatanStr = etCatatan.getText() != null ? etCatatan.getText().toString().trim() : "";
                r.putExtra(ReceiptActivity.EXTRA_CATATAN, catatanStr);
                startActivity(r);
                finish();
            } else {
                Toast.makeText(this, "Berhasil: " + totalJumlah + " botol galon kembali dari "
                        + selectedCustomerName, Toast.LENGTH_SHORT).show();
                finish();
            }
        }
    }

    /**
     * Tulis SATU baris transaksi beserta efek per-barisnya: bonus "Beli N Gratis 1" (+ buku besarnya),
     * gift produk (leg utama saja), penanda catatan ([PROMOSI]/[SALDO KOMISI]/[CASHBACK]/[CATATAN ORDER]/
     * jadwal tertunda), prioritas (termasuk order kembali pertama), insert, galon kembali berpasangan,
     * pemakaian saldo cashback, dan piutang HUTANG — semuanya ditautkan ke baris INI.
     *
     * <p>Order tunggal: {@code ctx} null — perilakunya sama persis dengan doSave sebelum pemisahan ini.
     * Leg checkout: {@code ctx} menstempel trio checkout_uuid/seq/size, memakai keputusan order kembali
     * pertama yang dihitung sekali untuk seluruh checkout, dan gift produk hanya di leg utama. Efek
     * sekali-per-order (klaim gift produk, inbox, pelunasan hutang lama, saldo komisi, Selesaikan, struk)
     * BUKAN di sini — pemanggil yang menjalankannya.
     */
    private SavedRow persistRow(RowSpec s, CheckoutCtx ctx) {
        final boolean isJual = s.isJual;
        int totalJumlah = s.totalJumlah;
        Transaction trx = new Transaction();
        trx.setCustomerId(selectedCustomerId);
        trx.setType(isJual ? Transaction.TYPE_JUAL : Transaction.TYPE_KEMBALI);
        trx.setJumlahGalon(totalJumlah);
        trx.setOngkir(s.ongkir);
        trx.setOngkirType(s.ongkirType);
        if (s.tanggal != null) trx.setTanggal(s.tanggal);
        trx.setTotalHarga(s.totalHarga);
        trx.setDiskon(s.diskon);
        if (isJual) {
            trx.setGalonOwnership(s.ownership);
            trx.setHargaBotolGalon(s.hargaBotol);
            trx.setPaymentMethod(pendingPayment); // metode bayar dipilih sebelum simpan
            trx.setResellerId(selectedResellerId); // reseller afiliasi (0 = tidak ada)
            // Lokasi tujuan pengiriman terpilih ("Kirim ke") — navigasi delivery memakai
            // koordinat ini (fallback koordinat pelanggan bila 0/kosong). Leg checkout SELALU membawa
            // nama lokasinya (label 📍 struk & badge antrean).
            if (s.destAlways || s.destLat != 0 || s.destLng != 0) {
                trx.setDeliveryDestName(s.destName);
                trx.setDeliveryDestLat(s.destLat);
                trx.setDeliveryDestLng(s.destLng);
            }
            // "Perangkat yang ditugaskan" (staf/marketing/SPV): null saat "Perangkat ini" → tanpa penugasan.
            if (assignDeviceEligible) {
                trx.setAssignedDeviceUuid(s.assignedDeviceUuid);
            }
        } else {
            // 📥 Lokasi penjemputan — kolom yang sama dengan tujuan JUAL, jadi navigasi & antrean langsung memakainya.
            if (s.destLat != 0 || s.destLng != 0) {
                trx.setDeliveryDestName(s.destName);
                trx.setDeliveryDestLat(s.destLat);
                trx.setDeliveryDestLng(s.destLng);
            }
            // Ambil galon ditugaskan ke perangkat lain → tugas AMBIL GALON di antreannya (TransactionDao.insert).
            if (assignDeviceEligible) trx.setAssignedDeviceUuid(s.assignedDeviceUuid);
        }
        if (Transaction.TYPE_KEMBALI.equals(trx.getType()) && komisiAdmin && etKomisiGalon != null) {
            // 💰 Admin menetapkan komisi per galon (dibekukan di transaksi); nilainya diingat untuk berikutnya.
            double komisi = com.crowja.damiupos.util.GalonCommission.parse(etKomisiGalon);
            trx.setGalonCommission(komisi);
            com.crowja.damiupos.util.GalonCommission.remember(this, komisi);
        }
        double hargaGR = 0;
        int rusak = 0;
        // 🎁 "Bonus Beli N Gratis 1" (cermin App\Support\ProductBonus di web, tapi dihitung dari
        // riwayat transaksi PERANGKAT INI saja — {@see ProductBonusDao}): untuk tiap jenis produk
        // TERBAYAR pada order ini, hitung akumulasi galon terbayar (termasuk baris ini) dikurangi
        // yang SUDAH pernah diberikan; sisanya (bila > 0) ditambahkan sebagai baris gratis. Ledger-
        // nya baru dicatat SETELAH transaksi ini benar-benar tersimpan (butuh _id-nya) — lihat bawah.
        // Leg checkout dihitung berurutan: leg berikutnya sudah melihat leg & ledger leg sebelumnya.
        // Reuse TransactionItem sebagai pasangan (productName, qty) — productId/hargaPerGalon diabaikan.
        List<TransactionItem> productBonusGranted = new ArrayList<>();
        if (isJual) {
            List<TransactionItem> itemsToSave = new ArrayList<>(s.items);
            if (selectedCustomerId > 0) {
                Customer bonusCust = customerDao.getById(selectedCustomerId);
                if (bonusCust != null && bonusCust.isBonusEnabled()) {
                    int threshold = settingsDao.getProductBonusThreshold();
                    com.crowja.damiupos.db.ProductBonusDao pbDao = new com.crowja.damiupos.db.ProductBonusDao(DatabaseHelper.getInstance(this));
                    java.util.Map<String, Integer> paidThisTrx = new java.util.LinkedHashMap<>();
                    for (TransactionItem it : s.items) {
                        // Botol galon bukan air → tak ikut "Beli N Gratis 1".
                        if (it.isBottle()) continue;
                        if (it.hargaPerGalon > 0 && it.productName != null && !it.productName.isEmpty()) {
                            paidThisTrx.merge(it.productName, it.jumlah, Integer::sum);
                        }
                    }
                    for (java.util.Map.Entry<String, Integer> e : paidThisTrx.entrySet()) {
                        String productName = e.getKey();
                        int lifetimePaid = pbDao.lifetimePaidQty(selectedCustomerId, productName) + e.getValue();
                        int alreadyGranted = pbDao.alreadyGranted(selectedCustomerId, productName);
                        int owed = (lifetimePaid / threshold) - alreadyGranted;
                        if (owed > 0) {
                            itemsToSave.add(new TransactionItem(0, productName + " (Bonus)", owed, 0));
                            productBonusGranted.add(new TransactionItem(0, productName, owed, 0));
                        }
                    }
                }
            }
            // 🎁 Gift PRODUK dikonfirmasi "Ya" saat pelanggan dipilih (maybeWarnPendingGift) →
            // baris gratis (Rp0) MENAMBAH galon fisik keluar (beda dari bonus di atas, yang murni
            // promosi) — cermin App\Support\Gifts::applyProductGift mode 'append' di web. Statusnya
            // "sungguh diberikan" (bukan sekadar tertulis) ditentukan SETELAH insert oleh pemanggil
            // (redeemOne). Checkout: hanya leg UTAMA yang membawanya.
            if (confirmedProductGiftId > 0 && (ctx == null || ctx.isPrimary())) {
                com.crowja.damiupos.db.CustomerGiftDao.Gift g = pendingConfirmedGift;
                if (g != null) {
                    itemsToSave.add(new TransactionItem(0, g.itemName, g.qty, 0));
                    totalJumlah += g.qty;
                }
            }
            trx.setItems(itemsToSave);
            // 🍶 Kolom botol diselaraskan dengan baris BOTOL — cermin BottleLine::deriveOnSave server:
            // jumlah_galon = galon AIR (botol saja: qty botolnya), botol_qty = Σ botol, harga_botol = harga
            // satuannya, kepemilikan diturunkan. Tanpa baris botol: harga_botol 0 (tak ada lagi BELI × galon).
            int bottles = TransactionItem.bottleQty(itemsToSave);
            if (bottles > 0) {
                trx.setBotolQty(bottles);
                trx.setHargaBotolGalon(TransactionItem.bottleUnitPrice(itemsToSave));
                trx.setGalonOwnership(umumSafeOwnership(TransactionItem.deriveOwnership(s.ownership, totalJumlah, bottles)));
                if (totalJumlah <= 0) totalJumlah = bottles;
            } else {
                trx.setBotolQty(null);
                trx.setHargaBotolGalon(0);
            }
            trx.setJumlahGalon(totalJumlah);
            // Backward-compat: put first WATER item's product_id and price as primary
            for (TransactionItem first : s.items) {
                if (first.isBottle()) continue;
                trx.setProductId(first.productId);
                trx.setHargaPerGalon(first.hargaPerGalon);
                break;
            }
        } else if (s.totalHarga > 0) {
            // Ganti rugi KEMBALI: compute & store per-galon price based on rusak count
            hargaGR = parseDoubleOr(etHargaGantiRugi, 0);
            rusak = parseIntOr(etJumlahRusak, -1);
            if (rusak < 0) rusak = totalJumlah;
            trx.setHargaPerGalon(hargaGR);
        }
        String catatan = s.note != null ? s.note : "";
        // Promosi GRATIS: tandai supaya bisa dibedakan dari penjualan biasa (poin promosi tetap
        // dihitung server dari pelanggan baru, marker hanya penanda). Berbayar = penjualan normal.
        if (promosiMode && isPromosiGratis()) {
            catatan = catatan.isEmpty() ? PROMO_MARKER : (PROMO_MARKER + " " + catatan);
        }
        // For ganti rugi, prepend a marker into catatan so receipt can detect on re-view
        if (!isJual && s.totalHarga > 0) {
            String marker = "[GANTI RUGI " + rusak + " galon rusak]";
            catatan = catatan.isEmpty() ? marker : (marker + " " + catatan);
        }
        // Pelanggan reseller membayar sebagian/seluruh order dari saldo komisinya (checkout: bagian
        // leg INI dari pembagian rakus — tiap leg membawa penandanya sendiri).
        double saldoUsed = s.saldoUsed;
        if (saldoUsed > 0) {
            NumberFormat nfm = NumberFormat.getInstance(new Locale("id", "ID"));
            String marker = "[SALDO KOMISI Rp " + nfm.format(Math.round(saldoUsed)) + "]";
            catatan = catatan.isEmpty() ? marker : (marker + " " + catatan);
        }
        // Saldo CASHBACK dipakai membayar order ini. Seperti saldo komisi, TOTAL TIDAK dikurangi:
        // cashback adalah cara BAYAR, bukan diskon — kalau total dipotong, omzet & bonus penjualan
        // ikut mengecil dan cashback terhitung dua kali.
        double cashbackUsed = s.cashbackUsed;
        if (cashbackUsed > 0) {
            String marker = com.crowja.damiupos.checkout.CashbackMarker.format(cashbackUsed);
            catatan = catatan.isEmpty() ? marker : (marker + " " + catatan);
        }
        // Catatan Order pelanggan (instruksi pengiriman tetap, mis. "titip satpam") — otomatis
        // ditambahkan ke SETIAP transaksi baru pelanggan ini, cermin TransactionController::
        // storePending di web. Dibaca langsung dari DB (bukan objek pelanggan di picker, yang bisa
        // basi bila baru diedit) sesaat sebelum simpan.
        if (selectedCustomerId > 0) {
            Customer noteCust = customerDao.getById(selectedCustomerId);
            String orderNote = noteCust != null && noteCust.getOrderNote() != null
                    ? noteCust.getOrderNote().trim() : "";
            if (!orderNote.isEmpty()) {
                String tag = "[CATATAN ORDER] " + orderNote;
                catatan = catatan.isEmpty() ? tag : (catatan + "\n" + tag);
            }
        }
        // Pesanan Tertunda: tandai delivery_status + jadwal lanjut (TransactionDao.insert() yang
        // menulis kolom-kolomnya) + tempel label jadwal ke Catatan — cermin App\Support\
        // TertundaSchedule::noteLabel di web (StrukWa/WA hanya menampilkan teks setelah "Catatan:",
        // jadi label ini WAJIB lewat sini, bukan ditempel belakangan). Checkout: semua leg berbagi
        // jadwal lanjut yang sama (tanggal leg-nya tetap +1 detik per seq).
        if (isJual && tertundaRequested && tertundaResumeAtDb != null) {
            try {
                Date resumeDate = trxDbFmt.parse(tertundaResumeAtDb);
                if (resumeDate != null) {
                    trx.setDeliveryStatus(Transaction.DELIVERY_TERTUNDA);
                    trx.setDeliveryTertundaResumeAt(DatabaseHelper.isoFrom(resumeDate.getTime()));
                    String label = tertundaNoteLabel(resumeDate);
                    catatan = catatan.isEmpty() ? label : (catatan + "\n" + label);
                }
            } catch (Exception ignored) {}
        }
        if (!catatan.isEmpty()) trx.setCatatan(catatan);
        // ⚡ Tandai Prioritas: berlaku untuk order langsung MAUPUN Tertunda (TransactionDao.insert()
        // yang menstempel orderPriorityAt/By sebenarnya) — cermin DeliveryController::prioritize.
        if (isJual && cbPrioritas != null && cbPrioritas.isChecked()) {
            trx.setPriorityRequested(true);
            if (etPriorityReason != null) {
                String reason = etPriorityReason.getText() != null
                        ? etPriorityReason.getText().toString().trim() : "";
                if (!reason.isEmpty()) trx.setOrderPriorityReason(reason);
            }
        }
        // 🔁 Order kembali PERTAMA: pelanggan ini sudah PERSIS 1 ORDER JUAL (isFirstRepeatBeforeSave —
        // order berbeda, max lokal vs cross-device) sebelum order ini → pembelian ke-2 mereka, pertama
        // kalinya balik lagi. Ditandai prioritas OTOMATIS (cermin TransactionController::store di web,
        // CheckoutOrchestrator::firstRepeat) KECUALI staf sudah mencentang "Tandai Prioritas" sendiri di
        // atas (alasan manual staf menang, tidak ditimpa). TransactionDao.insert() sendiri yang
        // menggerbang penulisan kolomnya ke baris yang benar-benar masuk antrian delivery.
        // Checkout: keputusan dihitung SEKALI sebelum leg pertama ditulis — semua leg diprioritaskan
        // bersama, planner RIT tak memecahnya.
        boolean isFirstRepeatOrder = false;
        if (ctx != null) {
            isFirstRepeatOrder = isJual && ctx.firstRepeat;
        } else if (isJual) {
            isFirstRepeatOrder = isFirstRepeatBeforeSave();
        }
        if (isFirstRepeatOrder && !trx.isPriorityRequested()) {
            trx.setPriorityRequested(true);
            trx.setOrderPriorityReason("Order kembali pertama — otomatis diprioritaskan");
        }
        // 🧺 Leg checkout multi-lokasi: trio ditulis sekali saat insert (imutabel sesudahnya).
        if (ctx != null) {
            trx.setCheckoutUuid(ctx.uuid);
            trx.setCheckoutSeq(ctx.seq);
            trx.setCheckoutSize(ctx.size);
        }
        // 🚰 Jenis galon pilihan staf: ikut ter-push bersama order baru (sumber "staff"). Rincian Campur hanya
        // untuk order tunggal — tiap leg checkout punya item sendiri.
        if (isJual && galonTypePick != null && (ctx == null || !GalonTypeUi.CAMPUR.equals(galonTypePick))) {
            trx.setGalonType(galonTypePick);
            trx.setGalonTypeSource("staff");
            trx.setGalonSpec(ctx == null ? effectiveGalonSpec() : null);
        }
        long newTrxId = transactionDao.insert(trx);
        if (newTrxId <= 0) {
            // insert() menelan galat SQL dan mengembalikan -1 → hentikan di sini, sebelum bonus, cashback &
            // piutang tertulis untuk transaksi yang tak ada (pemanggil me-rollback transaksi DB; pada
            // checkout SELURUH leg ikut batal).
            throw new IllegalStateException(ctx != null
                    ? "Leg " + ctx.seq + "/" + ctx.size + " gagal disimpan" : "Baris transaksi gagal disimpan");
        }
        if (isJual && newTrxId > 0) maybeCancelPickup();

        // Galon kembali (tukar botol) dipasangkan SETELAH JUAL-nya tersimpan, lewat
        // applyReturnedGalon → syncPairedReturn, supaya baris KEMBALI mewarisi tanggal JUAL PERSIS.
        //
        // Dulu baris ini ditulis SEBELUM JUAL dan tanggalnya dibiarkan kosong kecuali staf memilih
        // tanggal manual. Keduanya lalu jatuh ke DEFAULT kolom, datetime('now','localtime'), yang
        // dievaluasi ULANG tiap INSERT dan hanya berpresisi DETIK — sementara di antara kedua insert
        // itu ada penomoran struk plus beberapa query settings/user. Begitu keduanya melewati batas
        // detik, tanggalnya berbeda dan pasangannya putus: getReturnedGalonForSale (cocok tanggal
        // PERSIS) mengembalikan 0, sehingga dialog "Konfirmasi Galon Kembali" terbuka kosong padahal
        // galonnya sudah dicatat. Lebih buruk lagi, mengkonfirmasi angka lain akan MENAMBAH baris
        // KEMBALI baru alih-alih memperbarui baris yatim tadi — Galon Dipinjam pelanggan terhitung
        // dua kali. Membaca ulang tanggal JUAL yang BENAR-BENAR tersimpan menutup celah itu tanpa
        // mengubah format tanggal yang dipakai sisa aplikasi. (Leg checkout bertanggal beda +1 detik
        // per seq → tiap KEMBALI menempel ke leg-nya sendiri.)
        if (isJual && s.kembali > 0) {
            transactionDao.applyReturnedGalon(newTrxId, s.kembali);
        }
        // Catat buku besar bonus SETELAH baris ini benar-benar tersimpan (butuh _id-nya) — item
        // gratisnya sendiri sudah ikut items_json lewat trx.setItems(itemsToSave) di atas.
        if (!productBonusGranted.isEmpty()) {
            com.crowja.damiupos.db.ProductBonusDao pbDao = new com.crowja.damiupos.db.ProductBonusDao(DatabaseHelper.getInstance(this));
            for (TransactionItem g : productBonusGranted) {
                pbDao.insert(selectedCustomerId, g.productName, g.jumlah, newTrxId);
            }
        }
        // Saldo cashback terpakai → tulis baris 'usage' di buku besar (dibatasi ulang oleh DAO),
        // ditautkan ke uuid transaksi ini supaya jejaknya jelas di web & perangkat lain.
        double cashbackSpent = 0;
        if (cashbackUsed > 0) {
            cashbackSpent = new com.crowja.damiupos.db.CustomerCashbackDao(DatabaseHelper.getInstance(this))
                    .spend(selectedCustomerId, cashbackUsed, transactionDao.getSyncUuidById(newTrxId),
                            settingsDao.getCurrentUserName());
        }

        // Dibayar HUTANG → catat piutangnya di buku besar. Penjualannya TETAP tercatat penuh
        // (galonnya sudah keluar, jadi omzet & bonus dihitung seperti biasa); yang belum masuk
        // hanyalah UANGNYA. total_harga SENGAJA tak dikurangi — sama seperti cashback, mengurangi
        // total akan menyusutkan omzet sekaligus menghitung hutangnya dua kali. Leg checkout: satu
        // piutang per leg (receipt_no-nya sendiri, checkout_uuid ikut tercatat oleh DAO) — ditagih
        // di pintu leg itu, bukan sebagai "hutang lama" di pintu leg saudaranya.
        // Piutangnya = bagian yang BELUM dibayar saldo cashback / saldo komisi (cermin DoorSettlement).
        double hutangDue = com.crowja.damiupos.util.DoorSettlement.saleDue(trx.getTotalHarga(), cashbackSpent, saldoUsed);
        if (isJual && Transaction.PAY_HUTANG.equals(pendingPayment)
                && selectedCustomerId > 0 && hutangDue > 0) {
            new com.crowja.damiupos.db.CustomerDebtDao(DatabaseHelper.getInstance(this))
                    .charge(selectedCustomerId, hutangDue, "Penjualan dibayar nanti",
                            transactionDao.getSyncUuidById(newTrxId), settingsDao.getCurrentUserName());
        }

        SavedRow out = new SavedRow();
        out.id = newTrxId;
        out.uuid = transactionDao.getSyncUuidById(newTrxId);
        out.trx = trx;
        out.totalJumlah = totalJumlah;
        out.firstRepeat = isFirstRepeatOrder;
        out.bonusGranted = productBonusGranted;
        out.hargaGR = hargaGR;
        out.rusak = rusak;
        return out;
    }

    // ===================================================================================
    // 🧺 Checkout multi-lokasi — "Bagi ke beberapa lokasi"
    // ===================================================================================

    /**
     * Mode bagi lokasi boleh ditawarkan? JUAL air biasa (bukan promosi / pencairan / Jual Botol),
     * pelanggan terdaftar bukan Umum, ≥ 2 lokasi BERKOORDINAT (lokasi tanpa koordinat dibuang server,
     * jadi tak bisa jadi leg di web/agen — aturan dibuat sama), bukan akun marketing (v1), DAN gerbang
     * rollout dashboard sudah dinyalakan ({@link #checkoutEnabled()}).
     */
    private boolean canSplit() {
        return splitEligible() && checkoutEnabled();
    }

    /**
     * Order ini secara bentuk bisa dibagi (JUAL biasa, pelanggan ≥ 2 lokasi berkoordinat) — TANPA
     * gerbang rollout. Bila layak tapi gerbang tertutup, entri tetap tampil abu-abu dan ketukannya
     * menjelaskan alasan server (checkout_multi_blocker), supaya fiturnya tak "hilang" diam-diam.
     */
    private boolean splitEligible() {
        return isJualSelected() && !promosiMode && !payoutMode
                && !splitBlockedForRole && selectedCustomerId > 0 && !isUmumCustomer()
                && CheckoutPart.splittableIndexes(selectedLocations).size() >= CheckoutConstants.MIN_LEGS;
    }

    /**
     * Gerbang rollout checkout multi-lokasi — SATU-SATUNYA sumber: vonis server "checkout_multi_enabled"
     * dari /api/me ({@link SyncSettings#isCheckoutMultiEnabled()}, disimpan OnlineTasks.refreshConfig &amp;
     * {@link #refreshAssignRosterAsync()}). Default MATI (server lama / HP belum terdaftar). Selama mati
     * HP tak menawarkan "🧺 Bagi lokasi" dan menolak menyimpan pembagian — order satu lokasi berjalan
     * persis seperti biasa.
     */
    private boolean checkoutEnabled() {
        SyncSettings cfg = new SyncSettings(settingsDao);
        return cfg.isEnrolled() && cfg.isCheckoutMultiEnabled();
    }

    /**
     * 🔁 Order kembali pertama: pelanggan terpilih sudah PERSIS 1 ORDER JUAL sebelum order baru disimpan.
     * Satu-satunya sumber untuk order tunggal MAUPUN checkout ({@code CustomerDao.effectiveJualOrders}:
     * COUNT DISTINCT checkout_uuid/uuid, max lokal vs srv_jual_orders) — sama dengan
     * CheckoutOrchestrator::firstRepeat di server, jadi pelanggan yang order pertamanya checkout 2 lokasi
     * tetap dikenali di HP &amp; web. Dulu order tunggal memakai Customer.effectiveTrx() (hitung BARIS: tiap
     * leg + KEMBALI ikut) sehingga HP dan web berbeda vonis.
     */
    private boolean isFirstRepeatBeforeSave() {
        return selectedCustomerId > 0 && customerDao.effectiveJualOrders(selectedCustomerId) == 1;
    }

    /** Pintu masuk (di bawah kartu Kirim ke) vs kartu ringkasan pembagian. */
    private void refreshSplitEntry() {
        if (tvSplitEntry != null) {
            boolean show = !multiLocMode && splitEligible();
            tvSplitEntry.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show && tvSplitEntry instanceof TextView) {
                boolean on = checkoutEnabled();
                TextView tv = (TextView) tvSplitEntry;
                tv.setText(on ? "🧺 Bagi ke beberapa lokasi ›" : "🧺 Bagi ke beberapa lokasi — belum aktif ⓘ");
                tv.setBackgroundResource(on ? R.drawable.bg_pill_blue : R.drawable.bg_pill_grey);
                tv.setTextColor(on ? com.crowja.damiupos.util.ThemeColors.primary(this) : androidx.core.content.ContextCompat.getColor(this, R.color.text_secondary));
            }
        }
        if (cardCheckoutParts != null) {
            cardCheckoutParts.setVisibility(multiLocMode ? View.VISIBLE : View.GONE);
        }
    }

    /** Mode bagi lokasi AKTIF → sembunyikan input order tunggal (isinya ada per lokasi di lembar). */
    private void applySplitVisibility() {
        refreshSplitEntry();
        if (!multiLocMode) return;
        View[] hide = {cardItems, cardKirimKe, ongkirModeContainer, tilOngkir, cardKembali, cardAssignDevice};
        for (View v : hide) if (v != null) v.setVisibility(View.GONE);
    }

    /** Matikan mode bagi lokasi tanpa tanya (ganti pelanggan) — form order tunggal dipulihkan. */
    private void resetSplitMode() {
        boolean was = multiLocMode;
        multiLocMode = false;
        checkoutParts.clear();
        splitOtherDeviceConfirmed[0] = false;
        if (was) updateTypeUI();   // memulihkan kartu item / Kirim ke / ongkir / kembali / perangkat
        else refreshSplitEntry();
    }

    /** Terapkan hasil lembar pembagian (on=true) atau kembali ke order satu lokasi (on=false). */
    private void setSplitMode(boolean on, List<CheckoutPart> parts) {
        boolean was = multiLocMode;
        multiLocMode = on && parts != null;
        checkoutParts.clear();
        if (multiLocMode) checkoutParts.addAll(parts);
        else splitOtherDeviceConfirmed[0] = false;
        ongkirAcknowledged = false;   // isi berubah → konfirmasi ongkir lama gugur
        returnOverWarnCount = 0;      // galon kembali berubah → gerbang peringatan diulang
        if (was != multiLocMode) updateTypeUI();   // sembunyikan / pulihkan form order tunggal
        else updateTotal();
        refreshSplitEntry();
    }

    /** Jenis air dalam urutan form (= urutan baris item penjualan), ditutup baris semu 🍶 Botol Galon. */
    private List<Product> formProducts() {
        List<Product> out = new ArrayList<>();
        for (ProductEntry pe : productEntries) out.add(pe.product);
        if (!promosiMode) out.add(CheckoutPart.bottleProduct(bottleFormPrice()));
        return out;
    }

    /** Harga botol di baris 🍶 form (default Parameter Bisnis harga_botol_galon). */
    private double bottleFormPrice() {
        return etBottlePrice != null ? parseDoubleOr(etBottlePrice, 0) : settingsDao.getHargaBotolGalon();
    }

    /**
     * Bagian default tiap lokasi berkoordinat: harga = harga khusus LOKASI itu (Customer.priceOverridesFor)
     * + komisi reseller, ongkir dari tarif lokasinya (CheckoutPart.withDefaults — tanpa fallback ongkir
     * order terakhir), perangkat dari wilayah lokasinya. Jumlah yang sudah diisi di form order tunggal
     * dibawa ke lokasi "Kirim ke" terpilih (selain itu ke lokasi pertama), lokasi lain mulai dari 0.
     */
    private List<CheckoutPart> buildDefaultParts() {
        List<CheckoutPart> out = new ArrayList<>();
        double globalRate = settingsDao.getResellerKomisi();
        List<Integer> idxs = CheckoutPart.splittableIndexes(selectedLocations);
        int carryTo = idxs.contains(selectedDestIndex) ? selectedDestIndex : (idxs.isEmpty() ? -1 : idxs.get(0));
        for (int idx : idxs) {
            Customer.Location loc = selectedLocations.get(idx);
            CheckoutPart part = CheckoutPart.withDefaults(loc, idx);
            java.util.Map<String, Double> overrides = selectedPriceCustomer != null
                    ? selectedPriceCustomer.priceOverridesFor(loc.name) : null;
            for (ProductEntry pe : productEntries) {
                part.setPrice(pe.product.getId(), unitPrice(pe.product, overrides, globalRate));
                part.setQty(pe.product.getId(), idx == carryTo ? Math.max(0, parseIntOr(pe.etQty, 0)) : 0);
            }
            // 🍶 Botol dibeli: harga dari baris form, jumlahnya ikut lokasi yang membawa isian form.
            part.setPrice(CheckoutPart.BOTTLE_PID, bottleFormPrice());
            part.setQty(CheckoutPart.BOTTLE_PID, idx == carryTo && etBottleQty != null
                    ? Math.max(0, parseIntOr(etBottleQty, 0)) : 0);
            part.assignedDeviceUuid = defaultDeviceFor(loc);
            out.add(part);
        }
        return out;
    }

    /**
     * Perangkat default satu lokasi — cermin selectWilayahDefaultDevice: STAF/MARKETING = diri sendiri;
     * selain itu override penugasan pelanggan (web) → perangkat wilayah koordinat LOKASI ini. null =
     * perangkat ini (juga bila hasilnya perangkat ini sendiri / tak ada di roster).
     */
    private String defaultDeviceFor(Customer.Location loc) {
        if (!assignDeviceEligible || assignDefaultSelf || assignPresetSelf || loc == null) return null;
        SyncSettings cfg = new SyncSettings(settingsDao);
        String dev;
        if (selectedAssignOverride != null && !selectedAssignOverride.trim().isEmpty()) {
            dev = selectedAssignOverride.trim();
        } else {
            dev = Wilayah.deviceForCoord(cfg.getBranchCenter(), cfg.getWilayahZones(), loc.lat, loc.lng);
        }
        if (dev == null || dev.equals(cfg.getDeviceUuid())) return null;
        return assignUuids.indexOf(dev) > 0 ? dev : null;
    }

    /** Label perangkat (roster di picker penugasan) untuk uuid; "Perangkat ini" bila null. */
    private String deviceLabelFor(String uuid) {
        if (uuid == null || uuid.trim().isEmpty()) return "Perangkat ini";
        int pos = assignUuids.indexOf(uuid);
        if (pos > 0 && spinnerAssignDevice != null && pos < spinnerAssignDevice.getCount()) {
            return String.valueOf(spinnerAssignDevice.getItemAtPosition(pos));
        }
        return OPEN_DISPATCH_TARGET.equals(uuid) ? "🎲 Pesanan Terbuka (Lelang)" : "Perangkat lain";
    }

    /** Reseller/harga pelanggan berubah saat mode aktif → harga tiap lokasi dihitung ulang. */
    private void repriceCheckoutParts() {
        double globalRate = settingsDao.getResellerKomisi();
        for (CheckoutPart part : checkoutParts) {
            java.util.Map<String, Double> overrides = selectedPriceCustomer != null
                    ? selectedPriceCustomer.priceOverridesFor(part.loc != null ? part.loc.name : null) : null;
            for (ProductEntry pe : productEntries) {
                part.setPrice(pe.product.getId(), unitPrice(pe.product, overrides, globalRate));
            }
        }
        updateTotal();
    }

    /** Buka lembar pembagian: bagian yang sudah ada (mode aktif) atau bagian default tiap lokasi. */
    /** Entri abu-abu diketuk: jelaskan kenapa pembagian lokasi belum bisa dipakai (alasan dari server). */
    private void showSplitGateReason() {
        SyncSettings cfg = new SyncSettings(settingsDao);
        String why = cfg.getCheckoutMultiBlocker();
        if (!cfg.isEnrolled()) {
            why = "HP ini belum terhubung ke server. Pembagian lokasi butuh HP yang sudah terhubung.";
        } else if (why.isEmpty()) {
            why = "Server belum mengaktifkan pembagian lokasi untuk cabang ini. Coba lagi setelah sinkron.";
        }
        new AlertDialog.Builder(this)
                .setTitle("🧺 Bagi ke beberapa lokasi")
                .setMessage(why + "\n\nSetelah semua HP kurir diperbarui, fitur ini aktif sendiri di semua HP "
                        + "dan web. Untuk sekarang, buat order terpisah per lokasi lewat \"Ganti ›\" di kartu Kirim ke.")
                .setPositiveButton("OK", null)
                .show();
        refreshAssignRosterAsync();
    }

    private void openSplitSheet() {
        if (!multiLocMode && splitEligible() && !checkoutEnabled()) {
            showSplitGateReason();
            return;
        }
        if (!multiLocMode && !canSplit()) {
            Toast.makeText(this, "Pembagian lokasi butuh pelanggan dengan minimal 2 lokasi berkoordinat",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        List<CheckoutPart> base = multiLocMode && !checkoutParts.isEmpty() ? checkoutParts : buildDefaultParts();
        if (base.size() < CheckoutConstants.MIN_LEGS) {
            Toast.makeText(this, "Pelanggan ini belum punya 2 lokasi berkoordinat", Toast.LENGTH_SHORT).show();
            return;
        }
        CheckoutSplitSheet.Config cfg = new CheckoutSplitSheet.Config();
        cfg.products = formProducts();
        if (assignDeviceEligible && spinnerAssignDevice != null && spinnerAssignDevice.getCount() > 1) {
            cfg.deviceUuids = new ArrayList<>(assignUuids);
            cfg.deviceLabels = new ArrayList<>();
            for (int i = 0; i < spinnerAssignDevice.getCount() && i < assignUuids.size(); i++) {
                cfg.deviceLabels.add(String.valueOf(spinnerAssignDevice.getItemAtPosition(i)));
            }
            if (cfg.deviceLabels.size() != cfg.deviceUuids.size()) {   // roster sedang diisi ulang
                cfg.deviceUuids = null;
                cfg.deviceLabels = null;
            }
        }
        cfg.openDispatchUuid = OPEN_DISPATCH_TARGET;
        cfg.confirmOtherDevice = assignDefaultSelf;
        cfg.otherDeviceConfirmed = splitOtherDeviceConfirmed;
        cfg.showKembali = isPinjamSelected() && !isUmumCustomer();
        cfg.held = selectedHeld;
        cfg.defaultOngkir = settingsDao.getDefaultOngkir();
        cfg.modeOn = multiLocMode;
        CheckoutSplitSheet.show(this, base, cfg, new CheckoutSplitSheet.Listener() {
            @Override public void onApply(List<CheckoutPart> parts) {
                if (isFinishing() || isDestroyed()) return;
                setSplitMode(true, parts);
            }

            @Override public void onDisable() {
                if (isFinishing() || isDestroyed()) return;
                setSplitMode(false, null);
                Toast.makeText(TransactionActivity.this, "Kembali ke order satu lokasi", Toast.LENGTH_SHORT).show();
            }
        });
    }

    /** Total gabungan = Σ total tiap lokasi aktif (dasar potongan saldo komisi & cashback). */
    private void updateCheckoutTotal() {
        double total = CheckoutPart.grandTotal(checkoutParts);
        NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
        tvTotalHarga.setText("Rp " + nf.format(total));
        lastJualTotal = total;
        updateSisaBayar();
        renderCheckoutPartsCard();
    }

    /** Kartu ringkasan: satu baris per lokasi aktif — ketuk untuk mengubah pembagian. */
    private void renderCheckoutPartsCard() {
        if (llCheckoutParts == null) return;
        llCheckoutParts.removeAllViews();
        if (!multiLocMode) return;
        boolean pinjam = isPinjamSelected();
        NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
        int colorMain = androidx.core.content.ContextCompat.getColor(this, R.color.text_primary);
        int colorSub = androidx.core.content.ContextCompat.getColor(this, R.color.text_secondary);
        List<Product> products = formProducts();
        int pad = (int) (4 * getResources().getDisplayMetrics().density);
        for (CheckoutPart p : CheckoutPart.active(checkoutParts)) {
            SpannableStringBuilder sb = new SpannableStringBuilder();
            appendStyled(sb, "📍 " + p.name() + " — " + p.galon() + " galon"
                    + (p.bottles() > 0 ? " + " + p.bottles() + " botol" : "") + " · Rp "
                    + nf.format(Math.round(p.total())), colorMain, true, 1f);
            StringBuilder detail = new StringBuilder();
            for (TransactionItem it : p.toItems(products)) {
                if (detail.length() > 0) detail.append(", ");
                detail.append(it.jumlah).append("× ").append(it.productName);
            }
            if (Transaction.ONGKIR_PER_GALON.equals(p.ongkirType)) {
                detail.append(" · ongkir Rp ").append(nf.format(Math.round(p.storedOngkir()))).append("/galon");
            } else if (Transaction.ONGKIR_BORONGAN.equals(p.ongkirType)) {
                detail.append(" · ongkir borongan Rp ").append(nf.format(Math.round(p.storedOngkir())));
            } else {
                detail.append(" · tanpa ongkir");
            }
            if (pinjam && p.kembali > 0) detail.append(" · kembali ").append(p.kembali);
            if (assignDeviceEligible) detail.append(" · 📱 ").append(deviceLabelFor(p.assignedDeviceUuid));
            if (p.note != null && !p.note.trim().isEmpty()) detail.append(" · 📝 ").append(p.note.trim());
            appendStyled(sb, "\n" + detail, colorSub, false, 0.85f);
            TextView row = new TextView(this);
            row.setText(sb);
            row.setTextSize(newSaleUi ? 17 : 13);
            row.setPadding(0, pad, 0, pad);
            row.setOnClickListener(v -> openSplitSheet());
            llCheckoutParts.addView(row);
        }
    }

    /**
     * Gerbang ongkir PER LOKASI (pengganti ongkirGate order tunggal di mode bagi lokasi): tiap lokasi
     * dibandingkan dengan status wajib ongkir LOKASINYA sendiri, popup menyebut nama lokasinya.
     * Lanjut tetap butuh DUA klik, dan konfirmasinya gugur begitu pembagian diubah (setSplitMode).
     */
    private boolean checkoutOngkirGate(Runnable onProceed) {
        NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
        StringBuilder lines = new StringBuilder();
        boolean anyMissing = false;
        for (CheckoutPart p : CheckoutPart.active(checkoutParts)) {
            if (p.ongkirMissing()) {
                anyMissing = true;
                lines.append("• 📍 ").append(p.name())
                        .append(": wajib ongkir, tetapi TANPA ONGKIR (Rp 0).\n");
            } else if (p.ongkirUnexpected()) {
                lines.append("• 📍 ").append(p.name()).append(": bebas ongkir, tetapi dikenakan ongkir Rp ")
                        .append(nf.format(Math.round(p.ongkirTotal()))).append(".\n");
            }
        }
        if (lines.length() == 0) return true;
        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(anyMissing ? "⚠️ Lokasi Wajib Ongkir" : "⚠️ Lokasi Bebas Ongkir")
                .setMessage("Ongkir tidak cocok dengan status lokasinya:\n\n" + lines
                        + "\nPerbaiki dulu, atau tekan \"Tetap lanjutkan\" DUA KALI "
                        + "untuk melanjutkan dengan keputusan Anda.")
                .setNegativeButton("Perbaiki dulu", (d, w) -> openSplitSheet())
                .setPositiveButton("Tetap lanjutkan", null)   // listener dipasang manual di bawah
                .create();
        dlg.setOnShowListener(d -> {
            final int[] clicks = {0};
            final android.widget.Button go = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
            go.setOnClickListener(v -> {
                if (++clicks[0] < 2) {
                    go.setText("Klik sekali lagi untuk lanjut");
                    return;
                }
                ongkirAcknowledged = true;
                dlg.dismiss();
                onProceed.run();
            });
        });
        dlg.show();
        return false;
    }

    /**
     * Validasi + SATU popup konfirmasi untuk seluruh checkout (per lokasi + total gabungan), lalu SATU
     * metode bayar dan (sekali) tawaran pelunasan hutang lama → {@link #doSaveCheckout}.
     */
    private void saveCheckout() {
        if (!checkoutEnabled()) {
            // Gerbang dimatikan dari dashboard setelah lembar dibuka (sinkron di tengah sesi) → jangan
            // buat checkout; isi pembagian TIDAK dibuang, staf memilih sendiri lewat lembar.
            Toast.makeText(this, "🧺 Pembagian lokasi sedang dinonaktifkan dari dashboard. Matikan "
                    + "pembagian lalu simpan per lokasi.", Toast.LENGTH_LONG).show();
            openSplitSheet();
            return;
        }
        List<CheckoutPart> legs = CheckoutPart.active(checkoutParts);
        if (legs.size() < CheckoutConstants.MIN_LEGS) {
            Toast.makeText(this, "Isi galon minimal di " + CheckoutConstants.MIN_LEGS
                    + " lokasi — atau matikan pembagian lokasi.", Toast.LENGTH_LONG).show();
            openSplitSheet();
            return;
        }
        if (legs.size() > CheckoutConstants.MAX_LEGS) {
            Toast.makeText(this, "Maksimal " + CheckoutConstants.MAX_LEGS + " lokasi per pesanan",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (!regionConfirmed) {
            for (CheckoutPart p : legs) {
                String regionMsg = regionMismatchMessage(p.assignedDeviceUuid,
                        p.loc != null ? p.loc.lat : 0, p.loc != null ? p.loc.lng : 0);
                if (regionMsg != null) { confirmRegionThen(regionMsg, this::saveCheckout); return; }
            }
        }
        regionConfirmed = false;
        // Tiap lokasi = order sendiri → wajib berbayar (aturan yang sama dengan order tunggal/server).
        for (CheckoutPart p : legs) {
            if (p.bottles() > 0 && p.price(CheckoutPart.BOTTLE_PID) <= 0) {
                Toast.makeText(this, "📍 " + p.name() + ": harga botol galon harus > 0",
                        Toast.LENGTH_LONG).show();
                openSplitSheet();
                return;
            }
            if (p.total() <= 0) {
                Toast.makeText(this, "📍 " + p.name() + " totalnya Rp 0 — tiap lokasi harus berbayar.",
                        Toast.LENGTH_LONG).show();
                openSplitSheet();
                return;
            }
        }
        final boolean pinjam = isPinjamSelected();
        int totalGalon = 0, totalKembali = 0, totalBotol = 0;
        for (CheckoutPart p : legs) {
            totalGalon += p.galon();
            totalBotol += p.bottles();
            if (pinjam) totalKembali += Math.max(0, p.kembali);
        }
        // Galon kembali (Σ semua lokasi) melebihi galon DIPINJAM → peringatan tegas 2×, lalu boleh lanjut.
        if (selectedCustomerId > 0 && !isUmumCustomer() && totalKembali > selectedHeld) {
            returnOverWarnCount++;
            blinkView(cardCheckoutParts);
            Toast.makeText(this, "❗ Galon kembali (" + totalKembali + ") melebihi galon dipinjam "
                    + "pelanggan (" + selectedHeld + "). Periksa lagi — tekan Simpan sekali lagi untuk tetap lanjut.",
                    Toast.LENGTH_LONG).show();
            if (returnOverWarnCount < 2) return;
        }

        NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));
        SpannableStringBuilder msg = new SpannableStringBuilder();
        int colorKeluar = Color.parseColor("#D32F2F");
        int colorKembali = Color.parseColor("#2E7D32");
        int colorInfo = Color.parseColor("#1565C0");
        int colorSub = Color.parseColor("#616161");
        appendOwnershipLines(msg, umumSafeOwnership(TransactionItem.deriveOwnership(getSelectedOwnership(), totalGalon, totalBotol)),
                totalGalon, totalBotol);
        appendStyled(msg, "Botol Galon Kembali: " + totalKembali + " botol galon\n\n", colorKembali, true, 1.15f);
        msg.append("Pelanggan: ").append(selectedCustomerName).append("\n");
        msg.append("Dibagi ke ").append(String.valueOf(legs.size())).append(" lokasi:\n");
        List<Product> products = formProducts();
        double total = 0;
        for (CheckoutPart p : legs) {
            total += p.total();
            appendStyled(msg, "📍 " + p.name(), colorInfo, true, 1f);
            msg.append(": ").append(p.summary(products)).append("\n");
            StringBuilder extra = new StringBuilder();
            if (pinjam && p.kembali > 0) extra.append("↩ kembali ").append(p.kembali).append(" galon");
            if (assignDeviceEligible) {
                if (extra.length() > 0) extra.append(" · ");
                extra.append("📱 ").append(deviceLabelFor(p.assignedDeviceUuid));
            }
            if (p.note != null && !p.note.trim().isEmpty()) {
                if (extra.length() > 0) extra.append(" · ");
                extra.append("📝 ").append(p.note.trim());
            }
            if (extra.length() > 0) appendStyled(msg, "   " + extra + "\n", colorSub, false, 0.9f);
        }
        msg.append("\n");
        appendStyled(msg, "Total: Rp " + nf.format(total), colorInfo, true, 1.1f);
        double saldoPotong = saldoDipotong();
        double cashbackPotong = cashbackDipotong();
        if (saldoPotong > 0) {
            appendStyled(msg, "\nDibayar dari Saldo Komisi: − Rp " + nf.format(Math.round(saldoPotong)),
                    colorKembali, true, 1.0f);
        }
        if (cashbackPotong > 0) {
            appendStyled(msg, "\nDibayar dari Saldo Cashback: − Rp " + nf.format(Math.round(cashbackPotong)),
                    colorKembali, true, 1.0f);
        }
        if (saldoPotong > 0 || cashbackPotong > 0) {
            appendStyled(msg, "\nSisa Dibayar: Rp " + nf.format(Math.round(Math.max(0, total - saldoPotong - cashbackPotong))),
                    colorInfo, true, 1.05f);
        }
        appendStyled(msg, "\n\n💵 Bayar per lokasi — tiap lokasi membayar bagiannya sendiri di pintunya "
                + "(metode bayar sama untuk semua).", colorSub, false, 0.9f);
        if (completeAfterSave) {
            appendStyled(msg, "\n✅ Simpan & Selesaikan: hanya lokasi yang diantar perangkat ini yang langsung "
                    + "ditandai Selesai.", colorSub, false, 0.9f);
        }
        boolean tertunda = tertundaRequested && tertundaResumeAtDb != null;
        if (!tertunda && trxDatePickedManually && selectedTrxDate != null
                && selectedTrxDate.compareTo(trxDbFmt.format(new Date())) < 0) {
            appendStyled(msg, "\n🕒 Tanggal mundur tidak dipakai — pembagian lokasi memakai waktu sekarang.",
                    colorSub, false, 0.9f);
        }

        // Salinan: lembar pembagian bisa dibuka ulang di antara dialog, jangan ikut berubah di tengah jalan.
        final List<CheckoutPart> snapshot = new ArrayList<>();
        for (CheckoutPart p : legs) snapshot.add(p.copy());
        final String ownership = umumSafeOwnership(getSelectedOwnership());
        if (newSaleUi) {
            showSaleConfirm(msg, true, false, method -> {
                pendingPayment = method;
                askSettleDebt(method, () -> doSaveCheckout(snapshot, ownership, pinjam));
            });
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Konfirmasi Transaksi — " + legs.size() + " Lokasi")
                .setMessage(msg)
                .setPositiveButton("Lanjut", (d, w) ->
                        // SATU metode bayar untuk semua leg; tiap leg tetap ditagih di pintunya sendiri.
                        showPaymentPicker(method -> {
                            pendingPayment = method;
                            // Hutang LAMA ditawarkan sekali (sebelum leg mana pun lahir → hutang segar
                            // leg saudara tak ikut terhitung); pelunasannya ditautkan ke leg utama.
                            askSettleDebt(method, () -> doSaveCheckout(snapshot, ownership, pinjam));
                        }))
                .setNegativeButton("Batal", null)
                .show();
    }

    /**
     * Simpan checkout: N leg JUAL dalam SATU transaksi DB (semua atau tidak sama sekali), uuid/seq/size
     * bersama, tanggal leg = dasar + (seq−1) detik (dasar = max(tanggal terpilih, sekarang), tertunda =
     * jadwal lanjut). Per leg (persistRow): harga & ongkir lokasinya, perangkatnya, KEMBALI-nya, bonus,
     * penanda & pemakaian saldo/cashback bagiannya, piutang HUTANG-nya. Sekali per checkout (leg utama):
     * gift produk, pelunasan hutang lama, SATU pencairan saldo komisi gabungan, inbox; lalu Selesaikan
     * (hanya leg perangkat ini), sinkron, dan struk GABUNGAN (ReceiptActivity EXTRA_CHECKOUT_UUID).
     */
    private void doSaveCheckout(List<CheckoutPart> legs, String ownership, boolean pinjam) {
        if (savingTrx) return;   // lihat doSave: ketuk ganda / dialog bertumpuk
        refreshTrxDateToNow();
        if (ownership != null && !isUmumCustomer()) {
            settingsDao.setLastGalonOwnership(ownership);
        }
        final int n = legs.size();
        final boolean tertunda = tertundaRequested && tertundaResumeAtDb != null;
        final String base = CheckoutPart.baseTanggal(selectedTrxDate, trxDbFmt.format(new Date()),
                tertunda, tertundaResumeAtDb);
        final String[] tanggal = new String[n];
        for (int k = 0; k < n; k++) {
            tanggal[k] = CheckoutConstants.legTanggal(base, k + 1);
            if (tanggal[k] == null) {
                // Leg bertanggal kembar merusak pasangan KEMBALI-nya → tolak menyimpan sama sekali.
                Toast.makeText(this, "Tanggal transaksi tidak valid — pembagian lokasi tidak disimpan",
                        Toast.LENGTH_LONG).show();
                return;
            }
        }
        final String checkoutUuid = CheckoutConstants.newCheckoutUuid();
        // 🔁 Order kembali pertama: SEKALI, sebelum leg mana pun ditulis, dihitung per ORDER JUAL
        // (checkout = 1 order) — kalau dihitung per leg, leg 2 akan melihat leg 1 sebagai order ke-2.
        final boolean firstRepeat = isFirstRepeatBeforeSave();
        // "Simpan & Selesaikan" dibaca SEKALI di sini.
        final boolean complete = completeAfterSave;
        completeAfterSave = false;

        final double[] totals = new double[n];
        for (int k = 0; k < n; k++) totals[k] = legs.get(k).total();
        // Gift produk ikut leg UTAMA (persistRow) → ongkir galon gift-nya juga di leg itu.
        if (n > 0) totals[0] += confirmedGiftOngkir(legs.get(0).ongkirType, legs.get(0).ongkirRate);
        // Saldo komisi lalu saldo cashback dibagi RAKUS per leg (tak pernah melebihi total leg-nya).
        final double[] saldo = CheckoutPart.allocate(saldoDipotong(), totals);
        final double[] cashbackCaps = new double[n];
        for (int k = 0; k < n; k++) cashbackCaps[k] = totals[k] - saldo[k];
        final double[] cashback = CheckoutPart.allocate(cashbackDipotong(), cashbackCaps);
        double saldoSum = 0, cashbackSum = 0;
        for (int k = 0; k < n; k++) {
            saldoSum += saldo[k];
            cashbackSum += cashback[k];
        }
        final String checkoutNote = etCatatan.getText() != null ? etCatatan.getText().toString().trim() : "";
        final List<Product> products = formProducts();
        final String operatorName = settingsDao.getCurrentUserName();
        final long inboxId = getIntent().getLongExtra(EXTRA_INBOX_ID, -1);

        final SavedRow[] rows = new SavedRow[n];
        double paidDebt = 0;
        Exception failure = null;
        final boolean pickupCancelledBefore = pickupCancelled;
        savingTrx = true;
        android.database.sqlite.SQLiteDatabase db = DatabaseHelper.getInstance(this).getWritableDatabase();
        db.beginTransaction();
        try {
            for (int k = 0; k < n; k++) {
                CheckoutPart p = legs.get(k);
                RowSpec s = new RowSpec();
                s.isJual = true;
                s.items = p.toItems(products);
                s.totalJumlah = p.galon();
                s.ongkirType = p.ongkirType != null ? p.ongkirType : Transaction.ONGKIR_NONE;
                s.ongkir = p.storedOngkir();
                s.totalHarga = totals[k];
                s.ownership = ownership;   // diturunkan per leg dari baris 🍶-nya (persistRow)
                s.kembali = pinjam ? Math.max(0, p.kembali) : 0;
                s.tanggal = tanggal[k];
                s.destName = p.name();
                s.destLat = p.loc != null ? p.loc.lat : 0;
                s.destLng = p.loc != null ? p.loc.lng : 0;
                s.destAlways = true;
                s.assignedDeviceUuid = p.assignedDeviceUuid;
                s.saldoUsed = saldo[k];
                s.cashbackUsed = cashback[k];
                s.note = CheckoutPart.legNote(checkoutNote, p.note);
                rows[k] = persistRow(s, new CheckoutCtx(checkoutUuid, k + 1, n, firstRepeat));
            }
            String leg1Uuid = rows[0].uuid;
            // 🎁 Gift PRODUK (barisnya sudah di leg utama) → klaim/lekatkan ke leg utama.
            if (confirmedProductGiftId > 0 && leg1Uuid != null && !leg1Uuid.isEmpty()) {
                Transaction savedForGift = transactionDao.getById(rows[0].id);
                String gds = savedForGift != null ? savedForGift.getDeliveryStatus() : null;
                boolean giftQueued = Transaction.DELIVERY_PENDING.equals(gds)
                        || Transaction.DELIVERY_TERTUNDA.equals(gds);
                new com.crowja.damiupos.db.CustomerGiftDao(DatabaseHelper.getInstance(this))
                        .redeemOne(confirmedProductGiftId, leg1Uuid, operatorName, giftQueued);
            }
            // Pelunasan hutang LAMA (uang tambahan) → SATU baris 'payment', ditautkan ke leg utama,
            // penanda [BAYAR HUTANG] hanya di leg utama.
            if (pendingDebtPay > 0 && selectedCustomerId > 0) {
                paidDebt = new com.crowja.damiupos.db.CustomerDebtDao(DatabaseHelper.getInstance(this))
                        .pay(selectedCustomerId, pendingDebtPay, leg1Uuid, operatorName, "Dilunasi saat transaksi");
                if (paidDebt > 0) {
                    String bayarMarker = "[BAYAR HUTANG Rp "
                            + java.text.NumberFormat.getNumberInstance(new java.util.Locale("in", "ID"))
                                    .format(Math.round(paidDebt)) + "]";
                    String catatanKini = rows[0].trx.getCatatan() != null ? rows[0].trx.getCatatan() : "";
                    if (!catatanKini.contains("[BAYAR HUTANG")) {
                        transactionDao.updateCatatan(rows[0].id,
                                (catatanKini.isEmpty() ? "" : catatanKini + "\n") + bayarMarker);
                    }
                }
            }
            // Saldo komisi: SATU pencairan untuk jumlah gabungan (penanda [SALDO KOMISI] tetap per leg).
            if (saldoSum > 0) {
                long wdId = new com.crowja.damiupos.db.ResellerWithdrawalDao(DatabaseHelper.getInstance(this))
                        .insertForSale(selectedCustomerId, com.crowja.damiupos.db.ResellerWithdrawalDao.TYPE_UANG,
                                0, saldoSum, "Bayar transaksi pakai saldo komisi",
                                transactionDao.getSyncUuidById(rows[0].id));
                if (wdId <= 0) throw new IllegalStateException("potongan saldo komisi tidak tertulis");
            }
            // Pesanan Terjadwal: inbox SELESAI, ditautkan ke leg utama.
            if (inboxId > 0) {
                new com.crowja.damiupos.db.OrderInboxDao(DatabaseHelper.getInstance(this))
                        .updateStatus(inboxId, com.crowja.damiupos.model.OrderInbox.STATUS_APPROVED, rows[0].id);
            }
            db.setTransactionSuccessful();
        } catch (Exception e) {
            failure = e;
        } finally {
            db.endTransaction();
        }
        if (failure != null) {
            savingTrx = false;
            pickupCancelled = pickupCancelledBefore;   // pembatalan tugas ambil galon ikut di-rollback
            android.util.Log.e("TransactionActivity", "doSaveCheckout gagal", failure);
            Toast.makeText(this, "Gagal menyimpan pembagian lokasi — tidak ada yang tersimpan. "
                    + (failure.getMessage() != null ? failure.getMessage() : ""), Toast.LENGTH_LONG).show();
            return;
        }

        if (confirmedProductGiftId > 0) {
            confirmedProductGiftId = -1;
            pendingConfirmedGift = null;
        }
        if (paidDebt > 0) {
            Toast.makeText(this, "Pelunasan hutang dicatat: Rp "
                    + java.text.NumberFormat.getNumberInstance(new java.util.Locale("in", "ID"))
                            .format(Math.round(paidDebt)), Toast.LENGTH_LONG).show();
        }
        pendingDebtPay = 0;
        if (inboxId > 0) com.crowja.damiupos.wa.OrderAlertService.refresh(this);
        ensureCustomerSavedInContacts();
        markPendingDone();
        // "Simpan & Selesaikan": HANYA leg yang diantar perangkat ini (belum ditugaskan ke perangkat
        // lain) — Selesai & kredit galon leg lain milik kurir yang benar-benar mengantarnya.
        if (complete) {
            String me = new SyncSettings(settingsDao).getDeviceUuid();
            for (Transaction leg : transactionDao.getByCheckoutUuid(checkoutUuid)) {
                if (Transaction.DELIVERY_PENDING.equals(leg.getDeliveryStatus()) && !leg.isHandledByOtherDevice(me)) {
                    transactionDao.markDelivered(leg.getId());
                }
            }
        }
        // N leg JUAL baru masuk Antrian Delivery → dorong segera ke dashboard.
        com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());

        Intent r = new Intent(this, ReceiptActivity.class);
        // Struk GABUNGAN semua leg — ReceiptActivity membaca leg tersimpan (getByCheckoutUuid) dan
        // hanya mengisi extras yang belum ada di sini.
        r.putExtra(ReceiptActivity.EXTRA_CHECKOUT_UUID, checkoutUuid);
        r.putExtra(ReceiptActivity.EXTRA_CUSTOMER_NAME, selectedCustomerName);
        r.putExtra(ReceiptActivity.EXTRA_CUSTOMER_PHONE, selectedCustomerPhone);
        r.putExtra(ReceiptActivity.EXTRA_CUSTOMER_ID, selectedCustomerId);
        // Gift & popup gift produk → leg UTAMA.
        r.putExtra(ReceiptActivity.EXTRA_GIFT_TRX_UUID, rows[0].uuid);
        r.putExtra(ReceiptActivity.EXTRA_GIFT_TRX_ID, rows[0].id);
        Transaction leg1 = transactionDao.getById(rows[0].id);
        if (firstRepeat) {
            r.putExtra(ReceiptActivity.EXTRA_FIRST_REPEAT_ORDER, true);
            r.putExtra(ReceiptActivity.EXTRA_FIRST_REPEAT_PRIORITIZED,
                    leg1 != null && leg1.getOrderPriorityAt() != null);
        }
        // 🎁 Bonus "Beli N Gratis 1" yang terpenuhi di leg mana pun.
        StringBuilder bonus = new StringBuilder();
        for (int k = 0; k < n; k++) {
            for (TransactionItem g : rows[k].bonusGranted) {
                if (bonus.length() > 0) bonus.append(", ");
                bonus.append(g.jumlah).append("× ").append(g.productName)
                        .append(" (").append(legs.get(k).name()).append(")");
            }
        }
        if (bonus.length() > 0) r.putExtra(ReceiptActivity.EXTRA_PRODUCT_BONUS_GRANTED, bonus.toString());
        if (forwardedInboxSenderName != null) {
            r.putExtra(ReceiptActivity.EXTRA_INBOX_SENDER_NAME, forwardedInboxSenderName);
        }
        r.putExtra(ReceiptActivity.EXTRA_OWNERSHIP, ownership);
        r.putExtra(ReceiptActivity.EXTRA_HARGA_BOTOL, 0.0);   // botol = baris 🍶 tiap leg, sudah di totalnya
        r.putExtra(ReceiptActivity.EXTRA_CATATAN, checkoutNote);
        if (pendingPayment != null) r.putExtra(ReceiptActivity.EXTRA_PAYMENT_METHOD, pendingPayment);
        if (saldoSum > 0) {
            r.putExtra(ReceiptActivity.EXTRA_SALDO_DIPOTONG, saldoSum);
            r.putExtra(ReceiptActivity.EXTRA_SALDO_AFTER, Math.max(0, resellerSaldo - saldoSum));
        }
        if (cashbackSum > 0) r.putExtra(ReceiptActivity.EXTRA_CASHBACK_DIPOTONG, cashbackSum);
        if (settingsDao.isPointsEnabled()) {
            // Poin atas dasar GABUNGAN (satu checkout = satu pembelian), dihitung seperti order tunggal.
            double ppa = settingsDao.getPointsPerAmount();
            int reward = settingsDao.getPointsRewardThreshold();
            double basis = 0;
            for (int k = 0; k < n; k++) {
                double b = totals[k] - TransactionItem.bottleValue(legs.get(k).toItems(products));
                basis += Math.max(0, b);
            }
            int pointsThisTrx = (int) Math.floor(basis / ppa);
            double lifetime = transactionDao.getTotalJualPointsBasisByCustomer(selectedCustomerId);   // leg-leg ini sudah ikut
            double lifetimePrev = Math.max(0, lifetime - basis);
            int totalPoints = (int) Math.floor(lifetime / ppa);
            int pointsBefore = (int) Math.floor(lifetimePrev / ppa);
            int rewardsBefore = reward > 0 ? pointsBefore / reward : 0;
            int rewardsAfter = reward > 0 ? totalPoints / reward : 0;
            r.putExtra(ReceiptActivity.EXTRA_POINTS_ENABLED, true);
            r.putExtra(ReceiptActivity.EXTRA_POINTS_EARNED, pointsThisTrx);
            r.putExtra(ReceiptActivity.EXTRA_POINTS_TOTAL, totalPoints);
            r.putExtra(ReceiptActivity.EXTRA_POINTS_REWARD, reward);
            r.putExtra(ReceiptActivity.EXTRA_REWARD_UNLOCKED, rewardsAfter > rewardsBefore);
            r.putExtra(ReceiptActivity.EXTRA_REWARDS_NEW_COUNT, rewardsAfter - rewardsBefore);
        }
        // JUAL masuk Antrian Delivery → struk dikirim ke pelanggan saat order Selesai.
        r.putExtra(ReceiptActivity.EXTRA_DEFER_CUSTOMER_SEND, true);

        final Intent receiptIntent = r;
        String leg1Tanggal = leg1 != null ? leg1.getTanggal() : tanggal[0];
        if (transactionDao.isRepeatFromFreePromo(selectedCustomerId, leg1Tanggal)) {
            showRepeatPromoDialog(selectedCustomerName, () -> { startActivity(receiptIntent); finish(); });
        } else {
            startActivity(receiptIntent);
            finish();
        }
    }
}
