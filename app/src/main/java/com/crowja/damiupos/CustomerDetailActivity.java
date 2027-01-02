package com.crowja.damiupos;

import com.crowja.damiupos.map.LiveDeviceOverlay;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebView;
import android.webkit.WebSettings;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.imageview.ShapeableImageView;

import java.io.File;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.crowja.damiupos.adapter.TransactionAdapter;
import com.crowja.damiupos.db.CustomerDao;
import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.TransactionDao;
import com.crowja.damiupos.db.UserDao;
import com.crowja.damiupos.model.Customer;
import com.crowja.damiupos.model.Transaction;
import com.crowja.damiupos.model.User;
import com.crowja.damiupos.util.CustomerDetailSections;

import java.util.List;

public class CustomerDetailActivity extends AppCompatActivity {

    /** Buka langsung popup "Histori Transaksi" (server, semua perangkat); layar ini ikut tertutup saat
     *  popup ditutup — dipakai Mode Keliling supaya terasa seperti popup di atas layarnya sendiri. */
    public static final String EXTRA_HISTORY_ONLY = "history_only";
    private boolean historyOnly;

    /** Tampilan baru (activity_customer_detail_new), setelan HP ini, bawaan MATI. Menu titik tiga. */
    public static final String K_NEW_DETAIL_UI = "customer_detail_new_ui";
    private boolean newUi;

    /** Menu: tandai "Sudah Order Ulang" (serah-terima pelanggan marketing → perangkat lain). */
    private static final int MENU_HANDOFF = 10;
    /** Menu: buat & bagikan link publik 7 hari (kartu info pelanggan). */
    private static final int MENU_SHARE_LINK = 11;
    /** Menu: tandai detail pelanggan bermasalah (nomor/koordinat/dll keliru) agar diperbaiki. */
    private static final int MENU_FLAG_PROBLEM = 12;
    /** Menu: tandai pelanggan PRIORITAS (utamakan → naik ke atas antrian delivery & follow up). */
    private static final int MENU_PRIORITY = 13;
    /** Menu: 🚫 Berhenti Berlangganan + alasan (template). */
    private static final int MENU_STOP_SUB = 14;
    /** ✨ Prioritas Dinamis: rincian butir + hapus (tampil hanya bila ada butir). */
    private static final int MENU_DYNAMIC_PRIORITY = 15;
    /** Hapus pelanggan: hanya di tampilan baru (tampilan lama memakai tombol merahnya). */
    private static final int MENU_DELETE = 16;
    private static final int MENU_NEW_UI = 17;
    private static final String[] STOP_SUB_PRESETS = {
            "Pindah rumah", "Pindah ke depot lain", "Harga terlalu mahal", "Kualitas air kurang",
            "Pengiriman sering terlambat", "Pakai air PDAM / sumur / galon sendiri", "Usaha tutup",
            "Tidak bisa dihubungi", "Lainnya (jelaskan)",
    };

    /** Kategori masalah: kunci tersinkron (cermin web) → label Indonesia. Urutan dijaga. */
    private static final String[] ISSUE_KEYS = {"phone", "coordinate", "photo", "address", "other"};
    private static final String[] ISSUE_LABELS = {
            "Nomor HP tidak sesuai", "Koordinat/lokasi tidak sesuai",
            "Foto tidak sesuai", "Alamat tidak lengkap/keliru", "Lainnya"};

    private long customerId;
    private DatabaseHelper dbHelper;
    private CustomerDao customerDao;
    private TransactionDao transactionDao;
    private com.crowja.damiupos.db.SettingsDao settingsDao;
    private Customer currentCustomer;

    private TextView tvNama, tvTelepon, tvAlamat, tvCatatanOrder, tvOrigin, tvAfiliasi, tvIssueBanner;
    private TextView tvDynamicPriority;
    private TextView tvSaldoGalon;
    private View cardHutang;
    private TextView tvHutangSisa;
    private TextView tvHutangRiwayat;
    private com.google.android.material.button.MaterialButton btnBayarHutang;
    private com.google.android.material.button.MaterialButton btnCatatHutang;
    private com.crowja.damiupos.db.CustomerDebtDao debtDao;
    private com.crowja.damiupos.db.CustomerGiftDao giftDao;
    private View cardGift;
    private android.widget.LinearLayout llGifts;
    private boolean canManageGift;
    private View cardCashback;
    private TextView tvCashbackSaldo, tvCashbackInfo;
    private android.widget.LinearLayout llCashback;
    private com.crowja.damiupos.db.CustomerCashbackDao cashbackDao;
    private boolean canManageCashback;
    private TextView tvEmptyHistory, tvHistoryHeader, tvHistoryNote, tvHistoryMore;
    private RecyclerView rvTransactions;
    private TransactionAdapter adapter;
    private ShapeableImageView ivFoto;
    private View cardMap;
    private WebView webMap;
    private boolean mapLoaded;
    private View cardDeliveryMetric;
    private TextView tvDeliveryAvg, tvDeliveryCount;
    private View cardLastOrder, cardPricelist;
    /** 💰 Total belanja seumur hidup (order-insights → lifetime) — hanya saat terhubung server. */
    private View cardLifetime;
    private TextView tvLifetimeTotal, tvLifetimeMeta;
    /** Penanda permintaan order-insights terbaru — balasan lama (pelanggan/loadData sebelumnya) dibuang. */
    private int lastOrderRequest;
    /** ⏱ Waktu Pengiriman: bahan analisis kecepatan antar, bukan urusan sehari-hari kurir/staf —
     *  hanya role yang benar-benar memakainya untuk keputusan (admin/marketing/spv) yang melihatnya. */
    private boolean canSeeDeliveryMetric;

    /** Pin posisi LIVE perangkat lain — dipasang di semua peta aplikasi. */
    private LiveDeviceOverlay liveDev;

    // Tampilan baru: kelompok yang bisa dilipat, urutannya sama dengan CustomerDetailSections.
    private static final int[] SEC_CARD = {R.id.cardRingkasan, R.id.cardUang, R.id.cardLokasi, R.id.cardRiwayat};
    private static final int[] SEC_HEAD = {R.id.headRingkasan, R.id.headUang, R.id.headLokasi, R.id.headRiwayat};
    private static final int[] SEC_BODY = {R.id.bodyRingkasan, R.id.bodyUang, R.id.bodyLokasi, R.id.bodyRiwayat};
    private static final String[] SEC_TITLE = {"Ringkasan", "Uang", "Lokasi", "Riwayat"};
    private static final String STATE_SECTIONS = "detail_sections_open";
    private final boolean[] secOpen = new boolean[CustomerDetailSections.COUNT];
    /** Bahan ringkasan yang baru diketahui saat kartunya diisi. */
    private String deliveryAvg;
    private boolean specialPrice, anyOngkir;
    private int locationCount;
    private long lastOrderMs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dbHelper = DatabaseHelper.getInstance(this);
        settingsDao = new com.crowja.damiupos.db.SettingsDao(dbHelper);
        newUi = "1".equals(settingsDao.get(K_NEW_DETAIL_UI, "0"));
        setContentView(newUi ? R.layout.activity_customer_detail_new : R.layout.activity_customer_detail);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        customerDao = new CustomerDao(dbHelper);
        transactionDao = new TransactionDao(dbHelper);

        customerId = getIntent().getLongExtra("customer_id", -1);
        if (customerId == -1) {
            finish();
            return;
        }
        historyOnly = getIntent().getBooleanExtra(EXTRA_HISTORY_ONLY, false);

        tvNama = findViewById(R.id.tvNama);
        tvTelepon = findViewById(R.id.tvTelepon);
        tvAlamat = findViewById(R.id.tvAlamat);
        tvCatatanOrder = findViewById(R.id.tvCatatanOrder);
        tvCatatanOrder.setOnClickListener(v -> showCatatanOrderDialog());
        tvOrigin = findViewById(R.id.tvOrigin);
        tvAfiliasi = findViewById(R.id.tvAfiliasi);
        tvDynamicPriority = findViewById(R.id.tvDynamicPriority);
        tvDynamicPriority.setOnClickListener(v -> showDynamicPriorityDialog());
        tvIssueBanner = findViewById(R.id.tvIssueBanner);
        tvIssueBanner.setOnClickListener(v -> showFlagProblemDialog());
        tvHistoryHeader = findViewById(R.id.tvHistoryHeader);
        tvHistoryMore = findViewById(R.id.tvHistoryMore);
        tvHistoryMore.setOnClickListener(v -> showAllTransactionsDialog());
        tvHistoryNote = findViewById(R.id.tvHistoryNote);
        ivFoto = findViewById(R.id.ivFoto);
        cardMap = findViewById(R.id.cardMap);
        webMap = findViewById(R.id.webMap);
        tvSaldoGalon = findViewById(R.id.tvSaldoGalon);
        findViewById(R.id.cardSaldoGalon).setOnClickListener(v -> showKoreksiPinjamDialog());
        findViewById(R.id.btnKembalikanGalonBeli).setOnClickListener(v -> showKembalikanGalonBeli());
        cardHutang = findViewById(R.id.cardHutang);
        tvHutangSisa = findViewById(R.id.tvHutangSisa);
        tvHutangRiwayat = findViewById(R.id.tvHutangRiwayat);
        btnBayarHutang = findViewById(R.id.btnBayarHutang);
        btnCatatHutang = findViewById(R.id.btnCatatHutang);
        debtDao = new com.crowja.damiupos.db.CustomerDebtDao(DatabaseHelper.getInstance(this));
        btnBayarHutang.setOnClickListener(v -> showDebtDialog(false));
        btnCatatHutang.setOnClickListener(v -> showDebtDialog(true));
        giftDao = new com.crowja.damiupos.db.CustomerGiftDao(DatabaseHelper.getInstance(this));
        cardGift = findViewById(R.id.cardGift);
        llGifts = findViewById(R.id.llGifts);
        findViewById(R.id.btnAddGift).setOnClickListener(v -> showGiftDialog(null));
        findViewById(R.id.btnGiftHistory).setOnClickListener(v -> startActivity(
                new android.content.Intent(this, GiftHistoryActivity.class).putExtra("customer_id", customerId)
                        .putExtra("customer_name", currentCustomer != null ? currentCustomer.getName() : null)));
        cardCashback = findViewById(R.id.cardCashback);
        tvCashbackSaldo = findViewById(R.id.tvCashbackSaldo);
        tvCashbackInfo = findViewById(R.id.tvCashbackInfo);
        llCashback = findViewById(R.id.llCashback);
        cashbackDao = new com.crowja.damiupos.db.CustomerCashbackDao(DatabaseHelper.getInstance(this));
        findViewById(R.id.btnAddCashback).setOnClickListener(v -> showCashbackDialog(null));
        findViewById(R.id.btnCashbackHistory).setOnClickListener(v -> showCashbackHistory());
        tvEmptyHistory = findViewById(R.id.tvEmptyHistory);
        rvTransactions = findViewById(R.id.rvTransactions);
        cardDeliveryMetric = findViewById(R.id.cardDeliveryMetric);
        tvDeliveryAvg = findViewById(R.id.tvDeliveryAvg);
        tvDeliveryCount = findViewById(R.id.tvDeliveryCount);
        cardLastOrder = findViewById(R.id.cardLastOrder);
        cardPricelist = findViewById(R.id.cardPricelist);
        cardLifetime = findViewById(R.id.cardLifetime);
        tvLifetimeTotal = findViewById(R.id.tvLifetimeTotal);
        tvLifetimeMeta = findViewById(R.id.tvLifetimeMeta);

        User u = new UserDao(dbHelper).getById(settingsDao.getCurrentUserId());
        canSeeDeliveryMetric = u != null && (u.isAdmin() || u.isMarketing() || u.isSpv());
        canManageGift = u != null && u.isAdmin();   // cermin web: gift dikelola owner/admin
        findViewById(R.id.btnAddGift).setVisibility(canManageGift ? View.VISIBLE : View.GONE);
        canManageCashback = u != null && u.isAdmin();   // cermin web: cashback dikelola owner/admin
        findViewById(R.id.btnAddCashback).setVisibility(canManageCashback ? View.VISIBLE : View.GONE);

        adapter = new TransactionAdapter(false);
        adapter.setProducts(new com.crowja.damiupos.db.ProductDao(dbHelper).getAll());
        adapter.setShowDeliveryMetric(canSeeDeliveryMetric);
        rvTransactions.setLayoutManager(new LinearLayoutManager(this));
        // Tanpa setHasFixedSize: RV riwayat ini tingginya wrap_content (di dalam ScrollView),
        // ukurannya berubah mengikuti isi → setHasFixedSize(true) salah di sini.
        rvTransactions.setAdapter(adapter);

        adapter.setOnItemClickListener(trx -> {
            boolean hasStruk = Transaction.TYPE_JUAL.equals(trx.getType())
                    || trx.getTotalHarga() > 0; // ganti rugi KEMBALI
            if (!hasStruk) {
                Toast.makeText(this, "Struk hanya tersedia untuk transaksi penjualan atau ganti rugi",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(this, ReceiptActivity.class);
            intent.putExtra(ReceiptActivity.EXTRA_TRANSACTION_ID, trx.getId());
            startActivity(intent);
        });

        // WhatsApp button
        findViewById(R.id.btnWhatsapp).setOnClickListener(v -> openWhatsApp());

        // Riwayat chat WA (per hari & sesi): peran yang boleh Chat WA, dan HP terhubung ke server.
        View btnWaHistory = findViewById(R.id.btnWaHistory);
        btnWaHistory.setVisibility(u != null && u.canUseWaChat()
                && new com.crowja.damiupos.sync.SyncSettings(settingsDao).isEnrolled() ? View.VISIBLE : View.GONE);
        btnWaHistory.setOnClickListener(v -> openWaHistory());

        // Edit button
        findViewById(R.id.btnEdit).setOnClickListener(v -> {
            Intent intent = new Intent(this, CustomerFormActivity.class);
            intent.putExtra("customer_id", customerId);
            startActivity(intent);
        });

        // Delete button — HANYA Admin (& mode single-user/owner). Non-admin: sembunyikan.
        // Tampilan baru: pindah ke menu titik tiga (MENU_DELETE), aturannya sama.
        View btnHapus = findViewById(R.id.btnHapus);
        if (btnHapus != null) {
            btnHapus.setOnClickListener(v -> confirmDelete());
            btnHapus.setVisibility(canDeleteCustomer() ? View.VISIBLE : View.GONE);
        }

        // FAB - new transaction for this customer
        // Id-nya sengaja beda per layout: jenis tombolnya beda, dan recreate() memulihkan state per id.
        findViewById(newUi ? R.id.btnTransaksiBaru : R.id.fabAddTransaction).setOnClickListener(v -> {
            Intent intent = new Intent(this, TransactionActivity.class);
            intent.putExtra("customer_id", customerId);
            intent.putExtra("type", Transaction.TYPE_JUAL);
            startActivity(intent);
        });

        if (newUi) setupSections(savedInstanceState);
    }

    // ------------------------------------------------------------------ Tampilan baru

    private void setupSections(Bundle state) {
        boolean[] saved = state != null ? state.getBooleanArray(STATE_SECTIONS) : null;
        for (int i = 0; i < SEC_HEAD.length; i++) {
            final int sec = i;
            secOpen[i] = saved != null && saved.length == secOpen.length ? saved[i] : CustomerDetailSections.openAtFirst(i);
            View head = findViewById(SEC_HEAD[i]);
            ((TextView) head.findViewById(R.id.tvSectionTitle)).setText(SEC_TITLE[i]);
            head.setOnClickListener(v -> setSectionOpen(sec, !secOpen[sec]));
            setSectionOpen(i, secOpen[i]);
        }
        findViewById(R.id.tvPriority).setOnClickListener(v -> showPriorityDialog());
        findViewById(R.id.tileHutang).setOnClickListener(v -> {
            setSectionOpen(CustomerDetailSections.UANG, true);
            androidx.core.widget.NestedScrollView sv = findViewById(R.id.detailScroll);
            sv.post(() -> sv.smoothScrollTo(0, findViewById(SEC_CARD[CustomerDetailSections.UANG]).getTop()));
        });
        // Baris transaksi memakai kartu bersama yang teksnya kecil; dibesarkan hanya di layar ini.
        rvTransactions.addOnChildAttachStateChangeListener(new RecyclerView.OnChildAttachStateChangeListener() {
            @Override
            public void onChildViewAttachedToWindow(@androidx.annotation.NonNull View view) {
                readable(view);
                if (view instanceof com.google.android.material.card.MaterialCardView) {
                    com.google.android.material.card.MaterialCardView card = (com.google.android.material.card.MaterialCardView) view;
                    card.setCardElevation(0f);
                    card.setStrokeColor(getColor(R.color.gj_divider));
                    card.setStrokeWidth(dp(1));
                }
            }

            @Override
            public void onChildViewDetachedFromWindow(@androidx.annotation.NonNull View view) {
            }
        });
    }

    private void setSectionOpen(int sec, boolean open) {
        secOpen[sec] = open;
        findViewById(SEC_BODY[sec]).setVisibility(open ? View.VISIBLE : View.GONE);
        View head = findViewById(SEC_HEAD[sec]);
        head.findViewById(R.id.ivSectionArrow).setRotation(open ? -90f : 90f);
        androidx.core.view.ViewCompat.setStateDescription(head, open ? "Terbuka" : "Tertutup");
        // Peta baru dimuat saat kelompoknya dibuka (lihat loadMap).
        if (open && sec == CustomerDetailSections.LOKASI && currentCustomer != null) loadMap(currentCustomer);
    }

    @Override
    protected void onSaveInstanceState(@androidx.annotation.NonNull Bundle out) {
        super.onSaveInstanceState(out);
        if (newUi) out.putBooleanArray(STATE_SECTIONS, secOpen);
    }

    /** Isi tanda penting, kotak hutang, dan baris ringkasan tiap kelompok. Tampilan lama: tak berbuat apa-apa. */
    private void renderSections() {
        Customer c = currentCustomer;
        if (!newUi || c == null) return;
        CustomerDetailSections.Facts f = new CustomerDetailSections.Facts();
        f.debt = debtDao.balanceFor(customerId);
        f.cashback = cashbackDao.balanceFor(customerId);
        for (com.crowja.damiupos.db.CustomerGiftDao.Row g : giftDao.listForCustomer(customerId)) {
            if (!g.given()) f.giftsWaiting++;
        }
        f.specialPrice = specialPrice;
        f.walkIn = isUmum(c);
        f.reseller = c.isReseller();
        f.lastOrderMs = lastOrderMs;
        f.transactions = Math.max(c.getTotalTransaksi(), adapter.getItemCount());
        f.address = c.getAddress();
        f.locations = locationCount;
        f.ongkir = anyOngkir;
        f.photo = c.hasPhoto();
        f.deliveryAvg = deliveryAvg;

        for (int i = 0; i < SEC_HEAD.length; i++) {
            android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
            for (CustomerDetailSections.Part p : CustomerDetailSections.summary(
                    i, f, System.currentTimeMillis(), java.util.TimeZone.getDefault())) {
                if (sb.length() > 0) sb.append(" · ");
                int from = sb.length();
                sb.append(p.text);
                if (p.tone == CustomerDetailSections.Tone.NORMAL) continue;
                sb.setSpan(new android.text.style.ForegroundColorSpan(getColor(
                        p.tone == CustomerDetailSections.Tone.DANGER ? R.color.gj_danger_text : R.color.gj_warning_text)),
                        from, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                        from, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            TextView tv = findViewById(SEC_HEAD[i]).findViewById(R.id.tvSectionSummary);
            tv.setText(sb);
            tv.setVisibility(sb.length() > 0 ? View.VISIBLE : View.GONE);
        }

        boolean owes = f.debt > 0;
        findViewById(R.id.tileHutang).setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(getColor(owes ? R.color.gj_danger_bg : R.color.gj_fill_subtle)));
        ((TextView) findViewById(R.id.tvTileHutang)).setText(CustomerDetailSections.rupiah(f.debt));
        int color = getColor(owes ? R.color.gj_danger_text : R.color.gj_text_secondary);
        for (int id : new int[]{R.id.tvTileHutang, R.id.tvTileHutangLabel, R.id.tvTileHutangHint}) {
            ((TextView) findViewById(id)).setTextColor(color);
        }

        TextView prio = findViewById(R.id.tvPriority);
        prio.setText(CustomerDetailSections.priorityText(c.getPriorityReason()));
        prio.setVisibility(c.isFixedPriority() ? View.VISIBLE : View.GONE);
    }

    private static boolean isUmum(Customer c) {
        return c.getName() != null && CustomerDao.UMUM_NAME.equalsIgnoreCase(c.getName().trim());
    }

    /**
     * Tampilan baru: tak ada teks di bawah 14sp, teks/tombol yang bisa diketuk setinggi minimal 48dp, dan warna
     * dari kartu bersama yang kontrasnya di bawah 4,5:1 diganti.
     */
    private <T extends View> T readable(T root) {
        if (!newUi) return root;
        if (root instanceof TextView) {
            TextView tv = (TextView) root;
            float min = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 14f,
                    getResources().getDisplayMetrics());
            if (tv.getTextSize() < min) tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, min);
            android.graphics.drawable.Drawable bg = tv.getBackground();
            if (tv.getCurrentTextColor() == 0xFFE65100) {
                tv.setTextColor(getColor(R.color.gj_warning_text));
            } else if (tv.getCurrentTextColor() == 0xFFFFFFFF && bg instanceof android.graphics.drawable.GradientDrawable
                    && ((android.graphics.drawable.GradientDrawable) bg).getColor() != null) {
                tv.setTextColor(CustomerDetailSections.textOn(
                        ((android.graphics.drawable.GradientDrawable) bg).getColor().getDefaultColor()));
            }
            if (tv.isClickable()) {
                tv.setMinHeight(dp(48));
                if (!(tv instanceof android.widget.Button)) tv.setGravity(android.view.Gravity.CENTER_VERTICAL);
            }
        } else if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) readable(g.getChildAt(i));
        }
        return root;
    }

    /** Tulisan tampilan baru tanpa emoji di depannya. */
    private String lead(String emoji, String text) {
        return newUi ? text : emoji + " " + text;
    }

    private void openWaHistory() {
        String uuid = customerDao.getSyncUuidById(customerId);
        if (uuid == null || uuid.isEmpty()) {
            Toast.makeText(this, "Pelanggan ini belum tersinkron ke server.", Toast.LENGTH_LONG).show();
            return;
        }
        startActivity(new Intent(this, CustomerWaHistoryActivity.class)
                .putExtra(CustomerWaHistoryActivity.EXTRA_CUSTOMER_UUID, uuid)
                .putExtra(CustomerWaHistoryActivity.EXTRA_CUSTOMER_NAME,
                        currentCustomer != null ? currentCustomer.getDisplayName() : null));
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadData();
        if (historyOnly && !historyShown) {
            historyShown = true;
            showAllTransactionsDialog();
        }
    }

    private boolean historyShown;

    @Override
    public boolean onCreateOptionsMenu(android.view.Menu menu) {
        menu.add(0, MENU_HANDOFF, 0, "✔ Sudah Order Ulang")
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
        menu.add(0, MENU_SHARE_LINK, 1, "🔗 Bagikan Link Publik (7 hari)")
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
        menu.add(0, MENU_FLAG_PROBLEM, 2, "⚠️ Tandai Bermasalah")
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
        menu.add(0, MENU_PRIORITY, 3, "⭐ Jadikan Prioritas")
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
        menu.add(0, MENU_DYNAMIC_PRIORITY, 3, "✨ Prioritas Dinamis")
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
        menu.add(0, MENU_STOP_SUB, 4, "🚫 Berhenti Berlangganan")
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
        menu.add(0, MENU_NEW_UI, 5, newUi ? "Kembali ke tampilan lama" : "Coba tampilan detail baru")
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
        if (newUi) {
            menu.add(0, MENU_DELETE, 6, "Hapus pelanggan")
                    .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
        }
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(android.view.Menu menu) {
        android.view.MenuItem item = menu.findItem(MENU_HANDOFF);
        if (item != null) {
            item.setVisible(canShowHandoff());
        }
        android.view.MenuItem share = menu.findItem(MENU_SHARE_LINK);
        if (share != null) {
            share.setVisible(canShowShareLink());
        }
        android.view.MenuItem flag = menu.findItem(MENU_FLAG_PROBLEM);
        if (flag != null) {
            boolean open = currentCustomer != null && currentCustomer.hasOpenIssue();
            flag.setTitle(open ? "⚠️ Ubah Laporan Masalah" : "⚠️ Tandai Bermasalah");
        }
        android.view.MenuItem prio = menu.findItem(MENU_PRIORITY);
        if (prio != null) {
            boolean p = currentCustomer != null && currentCustomer.isFixedPriority();
            prio.setTitle(p ? "⭐ Batalkan Prioritas" : "⭐ Jadikan Prioritas");
        }
        android.view.MenuItem dyn = menu.findItem(MENU_DYNAMIC_PRIORITY);
        if (dyn != null) {
            int n = currentCustomer != null ? currentCustomer.getDynamicPriorityItems().size() : 0;
            dyn.setVisible(n > 0);
            dyn.setTitle("✨ Prioritas Dinamis (" + n + ")");
        }
        android.view.MenuItem del = menu.findItem(MENU_DELETE);
        if (del != null) {
            del.setVisible(canDeleteCustomer());
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(android.view.MenuItem item) {
        if (item.getItemId() == MENU_HANDOFF) {
            confirmHandoff();
            return true;
        }
        if (item.getItemId() == MENU_SHARE_LINK) {
            sharePublicLink();
            return true;
        }
        if (item.getItemId() == MENU_FLAG_PROBLEM) {
            showFlagProblemDialog();
            return true;
        }
        if (item.getItemId() == MENU_PRIORITY) {
            showPriorityDialog();
            return true;
        }
        if (item.getItemId() == MENU_DYNAMIC_PRIORITY) {
            showDynamicPriorityDialog();
            return true;
        }
        if (item.getItemId() == MENU_STOP_SUB) {
            showStopSubscriptionDialog();
            return true;
        }
        if (item.getItemId() == MENU_NEW_UI) {
            settingsDao.set(K_NEW_DETAIL_UI, newUi ? "0" : "1");
            recreate();
            return true;
        }
        if (item.getItemId() == MENU_DELETE) {
            confirmDelete();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /**
     * 🚫 Berhenti Berlangganan: pilih/tulis alasan (template chip), lalu kirim ke server — sama dengan web
     * "Tandai Berhenti Langganan": keluar dari Follow Up, Pesanan Terjadwal dijeda, aktif lagi bila ia pesan lagi.
     */
    private void showStopSubscriptionDialog() {
        final String name = currentCustomer != null ? currentCustomer.getName() : "Pelanggan";
        final com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(
                new com.crowja.damiupos.db.SettingsDao(com.crowja.damiupos.db.DatabaseHelper.getInstance(this)));
        final String uuid = cfg.isEnrolled() ? customerDao.getSyncUuidById(customerId) : null;
        if (uuid == null || uuid.isEmpty()) {
            android.widget.Toast.makeText(this, "Pelanggan belum tersinkron ke server — coba lagi setelah sinkron.",
                    android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        android.widget.TextView hint = new android.widget.TextView(this);
        hint.setText("Pelanggan keluar dari Follow Up dan Pesanan Terjadwal dijeda. Otomatis aktif lagi bila ia pesan lagi.\n\nAlasan:");
        hint.setTextSize(13);
        box.addView(hint);
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setHint("Tulis alasan…");
        et.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(160)});
        box.addView(DeliveryVoidDialog.buildQuickReasonRow(this, et, STOP_SUB_PRESETS));
        box.addView(et);
        final androidx.appcompat.app.AlertDialog dlg = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("🚫 Berhenti Berlangganan — " + name)
                .setView(box)
                .setPositiveButton("Tandai Berhenti", null)
                .setNegativeButton("Batal", null)
                .create();
        dlg.setOnShowListener(di -> dlg.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            final String reason = et.getText().toString().trim();
            if (reason.isEmpty()) {
                et.setError("Pilih atau tulis alasannya dulu.");
                return;
            }
            dlg.dismiss();
            final String staff = com.crowja.damiupos.sync.LocationReporter.currentStaffUuid(this);
            new Thread(() -> {
                String msg;
                try {
                    org.json.JSONObject r = new com.crowja.damiupos.sync.SyncApi(cfg).stopSubscription(uuid, reason, staff);
                    msg = r.optString("message", "\"" + name + "\" ditandai berhenti berlangganan.");
                } catch (com.crowja.damiupos.sync.SyncApi.SyncException se) {
                    String m = se.serverMessage();
                    msg = "Gagal menandai berhenti berlangganan" + (m != null && !m.isEmpty() ? ": " + m : " (kode " + se.code + ")") + ".";
                } catch (Exception e) {
                    msg = "Gagal menandai berhenti berlangganan — periksa koneksi internet.";
                }
                final String fMsg = msg;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    android.widget.Toast.makeText(this, fMsg, android.widget.Toast.LENGTH_LONG).show();
                    com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
                });
            }).start();
        }));
        dlg.show();
    }

    /** Link publik butuh server → hanya tampil saat sinkronisasi online aktif & pelanggan bukan "Umum". */
    private boolean canShowShareLink() {
        if (currentCustomer == null || CustomerDao.UMUM_NAME.equalsIgnoreCase(
                currentCustomer.getName() != null ? currentCustomer.getName().trim() : "")) {
            return false;
        }
        com.crowja.damiupos.sync.SyncSettings sync =
                new com.crowja.damiupos.sync.SyncSettings(settingsDao);
        return sync.isEnabled() && !sync.getDeviceUuid().isEmpty() && !sync.getToken().isEmpty();
    }

    /**
     * Minta server membuat link publik 7 hari untuk pelanggan ini (butuh online), lalu buka pemilih
     * "Bagikan" (WhatsApp, dsb.) dengan URL-nya. Kartu di link menampilkan nama, telp→wa.me, harga
     * produk, wajib ongkir, foto + koordinat.
     */
    private void sharePublicLink() {
        String syncUuid = customerDao.getSyncUuidById(customerId);
        if (syncUuid == null || syncUuid.isEmpty()) {
            Toast.makeText(this, "Pelanggan belum tersinkron — coba lagi setelah sinkronisasi.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "Membuat link…", Toast.LENGTH_SHORT).show();
        final com.crowja.damiupos.sync.SyncSettings cfg =
                new com.crowja.damiupos.sync.SyncSettings(settingsDao);
        final String name = currentCustomer != null && currentCustomer.getName() != null
                ? currentCustomer.getName() : "Pelanggan";
        new Thread(() -> {
            String url = null;
            try {
                org.json.JSONObject r = new com.crowja.damiupos.sync.SyncApi(cfg).createCustomerShareLink(syncUuid);
                url = r.optString("url", "");
            } catch (Exception ignored) { /* offline / server error → tampilkan pesan gagal */ }
            final String finalUrl = url;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (finalUrl == null || finalUrl.isEmpty()) {
                    Toast.makeText(this, "Gagal membuat link. Pastikan perangkat online lalu coba lagi.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_TEXT, "Info pelanggan " + name + " (berlaku 7 hari):\n" + finalUrl);
                startActivity(Intent.createChooser(share, "Bagikan Link Pelanggan"));
            });
        }).start();
    }

    /**
     * Menu "Sudah Order Ulang" tampil hanya bila: peran boleh (Admin/Marketing — single-user
     * tanpa login = boleh), sinkronisasi online aktif (serah-terima butuh server), pelanggan
     * bukan "Umum", dan belum pernah diserahterimakan.
     */
    /** Boleh hapus pelanggan? Admin saja; mode single-user (uid<=0) = owner = boleh. */
    private boolean canDeleteCustomer() {
        long uid = settingsDao.getCurrentUserId();
        if (uid <= 0) return true;
        com.crowja.damiupos.model.User u = new com.crowja.damiupos.db.UserDao(dbHelper).getById(uid);
        return u == null || u.canDeleteCustomer();
    }

    /** Staf/SPV/Marketing: boleh MENGAJUKAN koreksi galon dipinjam (bukan untuk "Umum"). */
    private boolean canRequestPinjamCorrection() {
        if (currentCustomer == null || CustomerDao.UMUM_NAME.equalsIgnoreCase(
                currentCustomer.getName() != null ? currentCustomer.getName().trim() : "")) {
            return false;
        }
        com.crowja.damiupos.model.User u = new com.crowja.damiupos.db.UserDao(dbHelper)
                .getById(settingsDao.getCurrentUserId());
        return u != null && u.canRequestPinjamCorrection();
    }

    private boolean canShowHandoff() {
        if (currentCustomer == null || currentCustomer.isHandedOver()) return false;
        if (CustomerDao.UMUM_NAME.equalsIgnoreCase(
                currentCustomer.getName() != null ? currentCustomer.getName().trim() : "")) {
            return false;
        }
        com.crowja.damiupos.sync.SyncSettings sync =
                new com.crowja.damiupos.sync.SyncSettings(settingsDao);
        if (!sync.isEnabled() || sync.getDeviceUuid().isEmpty()) return false;
        long uid = settingsDao.getCurrentUserId();
        if (uid <= 0) return true;   // single-user (tanpa login) = akses penuh
        com.crowja.damiupos.model.User u = new com.crowja.damiupos.db.UserDao(dbHelper).getById(uid);
        return u == null || u.canHandoffCustomer();
    }

    /**
     * Konfirmasi lalu tandai "Sudah Order Ulang": pelanggan disembunyikan dari daftar perangkat
     * INI dan (lewat sync) dikirim ke SEMUA perangkat lain di cabang + dashboard. Data & riwayat
     * tidak dihapus. Offline-first — kalau sedang offline, serah-terima terjadi di sync berikutnya.
     */
    private void confirmHandoff() {
        // Pilih KAPAN pelanggan terakhir order (default hari ini/sekarang) via date + time picker,
        // lalu konfirmasi. Waktu itu jadi tanggal serah-terima (handed_over_at).
        final java.util.Calendar cal = java.util.Calendar.getInstance();
        android.app.DatePickerDialog dp = new android.app.DatePickerDialog(this, (view, y, m, d) -> {
            cal.set(java.util.Calendar.YEAR, y);
            cal.set(java.util.Calendar.MONTH, m);
            cal.set(java.util.Calendar.DAY_OF_MONTH, d);
            new android.app.TimePickerDialog(this, (tv, h, min) -> {
                cal.set(java.util.Calendar.HOUR_OF_DAY, h);
                cal.set(java.util.Calendar.MINUTE, min);
                cal.set(java.util.Calendar.SECOND, 0);
                confirmHandoffAt(cal);
            }, cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE), true).show();
        }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH), cal.get(java.util.Calendar.DAY_OF_MONTH));
        dp.setTitle("Kapan terakhir order?");
        dp.getDatePicker().setMaxDate(System.currentTimeMillis());   // order terakhir tak mungkin di masa depan
        dp.show();
    }

    /** Konfirmasi akhir + tandai "Sudah Order Ulang" pada waktu order terakhir yang dipilih. */
    private void confirmHandoffAt(java.util.Calendar cal) {
        String name = currentCustomer != null && currentCustomer.getName() != null
                ? currentCustomer.getName() : "Pelanggan";
        final String ts = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
                .format(cal.getTime());
        String tsLabel = new java.text.SimpleDateFormat("d MMM yyyy HH:mm", new java.util.Locale("id"))
                .format(cal.getTime());
        new AlertDialog.Builder(this)
                .setTitle("Sudah Order Ulang?")
                .setMessage("Tandai \"" + name + "\" sudah order ulang pada " + tsLabel + "?\n\n"
                        + "• Pelanggan akan HILANG dari daftar di perangkat ini\n"
                        + "• Otomatis DIKIRIM ke perangkat depot lain & dashboard\n"
                        + "• Riwayat transaksi tidak dihapus")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Tandai", (d, w) -> {
                    com.crowja.damiupos.sync.SyncSettings sync =
                            new com.crowja.damiupos.sync.SyncSettings(settingsDao);
                    customerDao.markHandedOver(customerId, sync.getDeviceUuid(), ts);
                    com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
                    Toast.makeText(this, name + " ditandai sudah order ulang — dikirim ke perangkat lain",
                            Toast.LENGTH_LONG).show();
                    finish();   // kembali ke daftar (pelanggan sudah tidak tampil di sini)
                })
                .show();
    }

    /**
     * "Tandai Bermasalah": laporkan detail pelanggan yang keliru (nomor/koordinat/foto/alamat/lainnya)
     * agar owner/admin memperbaiki. Checkbox kategori + catatan opsional; bila sudah ada masalah aktif,
     * kategori/catatan sebelumnya di-pra-isi dan tersedia tombol netral "Sudah diperbaiki". Tersinkron
     * dua-arah lewat kolom issue_* (cermin web).
     */
    /** Label Indonesia untuk kunci kategori masalah; kunci tak dikenal → kunci apa adanya. */
    private String issueLabelFor(String key) {
        for (int i = 0; i < ISSUE_KEYS.length; i++) {
            if (ISSUE_KEYS[i].equals(key)) {
                return ISSUE_LABELS[i];
            }
        }
        return key;
    }

    /**
     * Ubah Catatan Order (instruksi pengiriman tetap, mis. "titip satpam") — otomatis ditambahkan
     * ke SETIAP transaksi baru pelanggan ini (cermin TransactionActivity.doSave / web storePending).
     * Tersinkron dua-arah lewat customers.order_note.
     */
    private void showCatatanOrderDialog() {
        if (currentCustomer == null) {
            return;
        }
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("mis. Titip satpam gerbang selatan");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setMaxLines(4);
        if (currentCustomer.getOrderNote() != null) {
            input.setText(currentCustomer.getOrderNote());
            input.setSelection(input.getText().length());
        }
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad / 2, pad, pad / 2);

        new AlertDialog.Builder(this)
                .setTitle("Catatan Order")
                .setMessage("Ditambahkan otomatis ke catatan tiap transaksi baru pelanggan ini.")
                .setView(input)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Simpan", (d, w) -> {
                    String note = input.getText() != null ? input.getText().toString() : "";
                    customerDao.updateOrderNote(customerId, note);
                    com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
                    loadData();
                })
                .show();
    }

    /**
     * ✏️ Koreksi "Galon Dipinjam" — cermin web (CustomerController::updatePinjam): owner/admin menyetel
     * angka baru, disimpan sebagai OFFSET galon_pinjam_adjust di baris ini sehingga total tampil (lintas
     * salinan grup) = angka baru, dan transaksi berikutnya tetap menambah/mengurangi. Bukan transaksi.
     */
    private void showKoreksiPinjamDialog() {
        if (currentCustomer == null) return;
        if (!canDeleteCustomer()) {
            if (canRequestPinjamCorrection()) {
                KoreksiPinjamDialog.show(this, customerDao.getSyncUuidById(customerId),
                        currentCustomer.getName() != null ? currentCustomer.getName() : "pelanggan",
                        currentCustomer.getSaldoGalon());
            } else {
                Toast.makeText(this, "Peran Anda tidak boleh mengoreksi galon dipinjam", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        final int shown = currentCustomer.getSaldoGalon();
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(shown));
        input.setSelectAllOnFocus(true);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad / 2, pad, pad / 2);
        new AlertDialog.Builder(this)
                .setTitle("✏️ Koreksi Galon Dipinjam")
                .setMessage("Setel jumlah galon yang sedang dipinjam pelanggan ini (sekarang: " + shown + ")."
                        + "\n\nBukan transaksi: omzet & galon terjual tidak berubah. Tersinkron ke semua HP & web.")
                .setView(input)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Simpan", (d, w) -> {
                    String raw = input.getText() != null ? input.getText().toString().trim() : "";
                    int target;
                    try { target = Integer.parseInt(raw); } catch (NumberFormatException e) { target = -1; }
                    if (target < 0 || target > 100000) {
                        Toast.makeText(this, "Angka tidak valid", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    // Hitung dari angka TERKINI: sinkron bisa mengubahnya selama dialog ini terbuka.
                    Customer fresh = customerDao.getByIdMerged(customerId);
                    Customer freshOwn = customerDao.getById(customerId);
                    if (fresh == null || freshOwn == null) return;
                    int now = fresh.getSaldoGalon();
                    if (target == now) { loadData(); return; }
                    customerDao.updateGalonPinjamAdjust(customerId, freshOwn.getGalonPinjamAdjust() + (target - now));
                    com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
                    Toast.makeText(this, "Galon Dipinjam disetel ke " + target, Toast.LENGTH_SHORT).show();
                    loadData();
                })
                .show();
    }

    /** 🍶 Galon yang dulu DIBELI konsumen dikembalikan; uangnya sebesar harga belinya dan masuk Pengeluaran. */
    private void showKembalikanGalonBeli() {
        if (currentCustomer == null) return;
        if (CustomerDao.UMUM_NAME.equalsIgnoreCase(
                currentCustomer.getName() != null ? currentCustomer.getName().trim() : "")) {
            Toast.makeText(this, "Pembelian galon Pelanggan Umum tidak dicatat per orang", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!canDeleteCustomer() && !canRequestPinjamCorrection()) {
            Toast.makeText(this, "Peran Anda tidak boleh mencatat pengembalian galon", Toast.LENGTH_SHORT).show();
            return;
        }
        KembalikanGalonBeliDialog.show(this, customerDao.getSyncUuidById(customerId),
                currentCustomer.getName() != null ? currentCustomer.getName() : "Konsumen", this::loadData);
    }

    private void showFlagProblemDialog() {
        if (currentCustomer == null) {
            return;
        }
        final String name = currentCustomer.getName() != null ? currentCustomer.getName() : "Pelanggan";
        final java.util.List<String> active = currentCustomer.issueFlagList();

        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);

        final android.widget.CheckBox[] boxes = new android.widget.CheckBox[ISSUE_KEYS.length];
        for (int i = 0; i < ISSUE_KEYS.length; i++) {
            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setText(ISSUE_LABELS[i]);
            cb.setChecked(active.contains(ISSUE_KEYS[i]));
            boxes[i] = cb;
            box.addView(cb);
        }
        final android.widget.EditText note = new android.widget.EditText(this);
        note.setHint("Catatan (opsional): jelaskan masalahnya…");
        note.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        note.setMaxLines(3);
        if (currentCustomer.hasOpenIssue() && currentCustomer.getIssueNote() != null) {
            note.setText(currentCustomer.getIssueNote());
        }
        box.addView(note);

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(currentCustomer.hasOpenIssue() ? "Ubah Laporan Masalah" : "Tandai Bermasalah")
                .setView(box)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Simpan Laporan", null);   // override nanti agar validasi tak menutup dialog
        if (currentCustomer.hasOpenIssue()) {
            // "Sudah diperbaiki" = ajukan penyelesaian + catatan → persetujuan owner via email laporan
            // (perangkat standalone: ditandai selesai lokal). Bukan lagi penutupan langsung.
            b.setNeutralButton("✓ Sudah diperbaiki", (d, w) ->
                    IssueResolveDialog.show(this, currentCustomer, "detail", this::loadData));
        }
        final AlertDialog dlg = b.create();
        dlg.setOnShowListener(di -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            java.util.List<String> picked = new java.util.ArrayList<>();
            for (int i = 0; i < boxes.length; i++) {
                if (boxes[i].isChecked()) {
                    picked.add(ISSUE_KEYS[i]);
                }
            }
            if (picked.isEmpty()) {
                Toast.makeText(this, "Pilih minimal satu jenis masalah", Toast.LENGTH_SHORT).show();
                return;
            }
            String reporter = settingsDao.getCurrentUserName();
            if (reporter == null || reporter.isEmpty()) {
                reporter = "(perangkat)";
            }
            customerDao.markProblematic(customerId, android.text.TextUtils.join(",", picked),
                    note.getText().toString(), reporter);
            com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
            Toast.makeText(this, name + " ditandai bermasalah — dikirim ke dashboard & perangkat lain",
                    Toast.LENGTH_LONG).show();
            dlg.dismiss();
            loadData();
        }));
        dlg.show();
    }

    /**
     * ✨ Rincian butir Prioritas Dinamis (nama kriteria, alasan, bukti) — ketuk satu butir untuk menghapusnya. Butir
     * ditulis server, jadi hapus wajib online: server mencatatnya supaya tak dipasang lagi selama pelanggan masih
     * memenuhi kriteria itu, lalu balasannya langsung disimpan lokal (pull berikutnya menyamakan HP lain).
     */
    private void showDynamicPriorityDialog() {
        if (currentCustomer == null) return;
        final java.util.List<com.crowja.damiupos.model.Customer.DynamicPriority> items = currentCustomer.getDynamicPriorityItems();
        if (items.isEmpty()) return;
        final String name = currentCustomer.getName() != null ? currentCustomer.getName() : "Pelanggan";
        String[] rows = new String[items.size()];
        for (int i = 0; i < items.size(); i++) {
            com.crowja.damiupos.model.Customer.DynamicPriority it = items.get(i);
            StringBuilder sb = new StringBuilder("✨ ").append(it.name);
            if (it.reason != null && !it.reason.isEmpty()) sb.append("\nAlasan: ").append(it.reason);
            if (it.detail != null && !it.detail.isEmpty()) sb.append("\n").append(it.detail);
            sb.append("\n🗑 Ketuk untuk hapus");
            rows[i] = sb.toString();
        }
        new AlertDialog.Builder(this)
                .setTitle("Prioritas Dinamis — " + name)
                .setItems(rows, (d, which) -> confirmRemoveDynamicPriority(items.get(which), name))
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void confirmRemoveDynamicPriority(com.crowja.damiupos.model.Customer.DynamicPriority it, String name) {
        final com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(settingsDao);
        final String uuid = cfg.isEnrolled() ? customerDao.getSyncUuidById(customerId) : null;
        if (uuid == null || uuid.isEmpty()) {
            Toast.makeText(this, "Pelanggan belum tersinkron ke server — coba lagi setelah sinkron.", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Hapus prioritas “" + it.name + "”?")
                .setMessage("Sistem tidak memasangnya lagi selama " + name + " masih memenuhi kriteria ini.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Hapus", (d, w) -> {
                    final String staff = com.crowja.damiupos.sync.LocationReporter.currentStaffUuid(this);
                    new Thread(() -> {
                        String msg;
                        boolean ok = false;
                        try {
                            org.json.JSONObject r = new com.crowja.damiupos.sync.SyncApi(cfg).removeDynamicPriority(uuid, it.ruleId, staff);
                            org.json.JSONArray left = r.optJSONArray("dynamic_priorities");
                            customerDao.setDynamicPriorities(customerId, left != null ? left.toString() : null);
                            msg = r.optString("message", "Prioritas dinamis dihapus.");
                            ok = true;
                        } catch (com.crowja.damiupos.sync.SyncApi.SyncException se) {
                            String m = se.serverMessage();
                            msg = "Gagal menghapus prioritas dinamis" + (m != null && !m.isEmpty() ? ": " + m : " (kode " + se.code + ")") + ".";
                        } catch (Exception e) {
                            msg = "Gagal menghapus prioritas dinamis — periksa koneksi internet.";
                        }
                        final String fMsg = msg;
                        final boolean fOk = ok;
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            Toast.makeText(this, fMsg, Toast.LENGTH_LONG).show();
                            if (fOk) {
                                com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
                                loadData();
                            }
                        });
                    }).start();
                })
                .show();
    }

    /** Tandai/batalkan pelanggan PRIORITAS. Bila sudah prioritas → tawaran batalkan; selain itu
     *  input alasan opsional + jadikan prioritas. Tersinkron dua-arah ke web & perangkat lain. */
    private void showPriorityDialog() {
        if (currentCustomer == null) {
            return;
        }
        final String name = currentCustomer.getName() != null ? currentCustomer.getName() : "Pelanggan";

        if (currentCustomer.isFixedPriority()) {
            new AlertDialog.Builder(this)
                    .setTitle("Pelanggan Prioritas")
                    .setMessage(currentCustomer.getPriorityReason() != null
                            ? ("Alasan: " + currentCustomer.getPriorityReason())
                            : "Pelanggan ini ditandai prioritas.")
                    .setNegativeButton("Tutup", null)
                    .setPositiveButton("Batalkan Prioritas", (d, w) -> {
                        customerDao.clearPriority(customerId);
                        com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
                        Toast.makeText(this, "Status prioritas " + name + " dibatalkan", Toast.LENGTH_LONG).show();
                        loadData();
                    })
                    .show();
            return;
        }

        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        final android.widget.EditText reason = new android.widget.EditText(this);
        reason.setHint("Alasan (opsional): mis. langganan besar…");
        reason.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        reason.setMaxLines(2);
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(reason);

        new AlertDialog.Builder(this)
                .setTitle("Jadikan Prioritas")
                .setMessage("Pelanggan prioritas naik ke atas antrian delivery & follow up.")
                .setView(box)
                .setNegativeButton("Batal", null)
                .setPositiveButton("⭐ Jadikan Prioritas", (d, w) -> {
                    String by = settingsDao.getCurrentUserName();
                    if (by == null || by.isEmpty()) {
                        by = "(perangkat)";
                    }
                    customerDao.markPriority(customerId, reason.getText().toString(), by);
                    com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
                    Toast.makeText(this, name + " ditandai PRIORITAS — dikirim ke dashboard & perangkat lain",
                            Toast.LENGTH_LONG).show();
                    loadData();
                })
                .show();
    }

    /**
     * Kartu "⏱ Rata-rata Waktu Pengiriman": bahan analisis kecepatan antar untuk pelanggan ini —
     * dipakai kalau ybs sering mengeluh order lama, untuk melihat apakah keluhannya beralasan.
     * Dihitung dari riwayat LOKAL perangkat ini saja (sama seperti adapter di atasnya), memakai
     * detik yang sama dengan badge per-baris ({@link TransactionAdapter#deliverySeconds}) supaya
     * rata-ratanya konsisten dengan yang ditampilkan di tiap baris riwayat.
     *
     * <p>Role-gated: hanya admin/marketing/spv, {@see #canSeeDeliveryMetric}. Kartu tetap gone bila
     * belum ada satu pun order JUAL yang sudah selesai diantar untuk dihitung.</p>
     */
    private void renderDeliveryMetric(List<Transaction> transactions) {
        deliveryAvg = null;
        if (!canSeeDeliveryMetric) {
            cardDeliveryMetric.setVisibility(View.GONE);
            return;
        }
        long sum = 0;
        int n = 0;
        for (Transaction t : transactions) {
            long secs = TransactionAdapter.deliverySeconds(t);
            if (secs >= 0) {
                sum += secs;
                n++;
            }
        }
        if (n == 0) {
            cardDeliveryMetric.setVisibility(View.GONE);
            return;
        }
        cardDeliveryMetric.setVisibility(View.VISIBLE);
        deliveryAvg = TransactionAdapter.formatDeliverySeconds(sum / n);
        tvDeliveryAvg.setText(deliveryAvg);
        tvDeliveryCount.setText("dari " + n + " order selesai");
    }

    /**
     * Kartu HUTANG: sisa + tiga baris riwayat terakhir. Kartu SELALU tampil (bukan hanya saat
     * berhutang) supaya "+ Hutang" tetap terjangkau untuk mencatat kurang-bayar; tombol pelunasan
     * yang disembunyikan saat tak ada hutang. Sisa dihitung dari buku besar, tak pernah disimpan
     * sebagai kolom — lihat CustomerDebtDao.
     */
    private void renderHutang() {
        double sisa = debtDao.balanceFor(customerId);
        cardHutang.setVisibility(View.VISIBLE);
        tvHutangSisa.setText(rupiah(sisa));
        btnBayarHutang.setVisibility(sisa > 0 ? View.VISIBLE : View.GONE);

        java.util.List<com.crowja.damiupos.db.CustomerDebtDao.Entry> riwayat = debtDao.historyFor(customerId, 3);
        if (riwayat.isEmpty()) {
            tvHutangRiwayat.setText("Belum pernah berhutang.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (com.crowja.damiupos.db.CustomerDebtDao.Entry e : riwayat) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(e.isDebt() ? "+ " : "− ").append(rupiah(e.amount))
              .append(e.isDebt() ? " berhutang" : " dibayar");
            if (e.byName != null && !e.byName.isEmpty()) sb.append(" · ").append(e.byName);
        }
        tvHutangRiwayat.setText(sb.toString());
    }

    /** Kartu SALDO CASHBACK: saldo + tiga baris terbaru; selebihnya di "Riwayat Cashback". */
    private void renderCashback() {
        java.util.List<com.crowja.damiupos.db.CustomerCashbackDao.Entry> rows = cashbackDao.historyFor(customerId);
        double saldo = cashbackDao.balanceFor(customerId);
        cardCashback.setVisibility(canManageCashback || !rows.isEmpty() ? View.VISIBLE : View.GONE);
        tvCashbackSaldo.setText(rupiah(saldo));
        tvCashbackInfo.setText(saldo > 0
                ? "Otomatis ditawarkan sebagai potongan pada transaksi berikutnya."
                : "Belum ada saldo cashback.");
        llCashback.removeAllViews();
        for (int i = 0; i < Math.min(3, rows.size()); i++) {
            llCashback.addView(readable(cashbackRow(rows.get(i), null)));
        }
        findViewById(R.id.btnCashbackHistory).setVisibility(rows.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** Satu baris riwayat. Admin: ketuk baris PEMBERIAN untuk ubah / batalkan. */
    private TextView cashbackRow(com.crowja.damiupos.db.CustomerCashbackDao.Entry e, AlertDialog parent) {
        StringBuilder sb = new StringBuilder();
        sb.append(e.isCredit() ? "+ " : "− ").append(rupiah(e.amount))
          .append(e.isCredit() ? " diberikan" : " dipakai");
        if (e.reason != null && !e.reason.isEmpty()) sb.append("\n   ").append(e.reason);
        long ms = com.crowja.damiupos.util.Ts.millis(e.createdAt);
        sb.append("\n   ").append(ms == Long.MAX_VALUE ? "" : new java.text.SimpleDateFormat(
                "dd/MM/yyyy HH:mm", new java.util.Locale("id", "ID")).format(new java.util.Date(ms)));
        if (e.byName != null && !e.byName.isEmpty()) sb.append(" · ").append(e.byName);
        boolean editable = canManageCashback && e.isCredit();
        if (editable) sb.append("  ✏️");

        TextView t = new TextView(this);
        t.setText(sb);
        t.setTextColor(e.isCredit() ? 0xFF065F46 : 0xFF57534E);
        t.setTextSize(13);
        int pad = (int) (6 * getResources().getDisplayMetrics().density);
        t.setPadding(0, pad, 0, pad);
        if (editable) {
            t.setBackgroundResource(android.R.drawable.list_selector_background);
            t.setOnClickListener(v -> {
                if (parent != null) parent.dismiss();
                showCashbackActions(e);
            });
        }
        return t;
    }

    private void showCashbackHistory() {
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(box);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("💸 Riwayat Cashback · saldo " + rupiah(cashbackDao.balanceFor(customerId)))
                .setView(sv)
                .setPositiveButton("Tutup", null)
                .create();
        for (com.crowja.damiupos.db.CustomerCashbackDao.Entry e : cashbackDao.historyFor(customerId)) {
            box.addView(readable(cashbackRow(e, dialog)));
        }
        dialog.show();
    }

    private void showCashbackActions(com.crowja.damiupos.db.CustomerCashbackDao.Entry e) {
        new AlertDialog.Builder(this)
                .setTitle("Cashback + " + rupiah(e.amount))
                .setItems(new String[]{"✏️ Ubah", "🗑 Batalkan"}, (d, w) -> {
                    if (w == 0) {
                        showCashbackDialog(e);
                        return;
                    }
                    // Saldo < nominal = sebagian sudah dipakai; potongan yang sudah terjadi tak ditarik.
                    boolean used = e.amount > cashbackDao.balanceFor(customerId);
                    new AlertDialog.Builder(this)
                            .setTitle("Batalkan cashback " + rupiah(e.amount) + "?")
                            .setMessage("Dihapus dari semua perangkat & web."
                                    + (used ? " Sebagian sudah terpakai: selisihnya akan mengurangi cashback berikutnya." : ""))
                            .setNegativeButton("Tidak", null)
                            .setPositiveButton("Batalkan Cashback", (d2, w2) -> {
                                if (cashbackDao.cancelCredit(e.id)) cashbackChanged("Cashback dibatalkan");
                            })
                            .show();
                })
                .show();
    }

    /** Dialog beri ({@code edit} null) / ubah cashback. */
    private void showCashbackDialog(com.crowja.damiupos.db.CustomerCashbackDao.Entry edit) {
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        final android.widget.EditText nominal = new android.widget.EditText(this);
        nominal.setHint("Nominal (Rp)");
        nominal.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        nominal.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(9)});
        final android.widget.EditText alasan = new android.widget.EditText(this);
        alasan.setHint("Alasan (mis. galon rusak)");
        alasan.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        alasan.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(500)});
        if (edit != null) {
            nominal.setText(String.valueOf(Math.round(edit.amount)));
            if (edit.reason != null) alasan.setText(edit.reason);
        }

        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(nominal);
        box.addView(alasan);

        new AlertDialog.Builder(this)
                .setTitle(edit == null ? "💸 Beri Cashback" : "💸 Ubah Cashback")
                .setView(box)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Simpan", (d, w) -> {
                    double amt;
                    try {
                        amt = Double.parseDouble(nominal.getText().toString().trim());
                    } catch (NumberFormatException ex) {
                        amt = 0;
                    }
                    if (amt < 1) {
                        Toast.makeText(this, "Nominal belum diisi", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String note = alasan.getText().toString().trim();
                    if (edit == null) {
                        cashbackDao.give(customerId, amt, note, actorName());
                        cashbackChanged("Cashback " + rupiah(amt) + " diberikan");
                    } else if (cashbackDao.updateCredit(edit.id, amt, note)) {
                        cashbackChanged("Cashback diubah");
                    }
                })
                .show();
    }

    private void cashbackChanged(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
        loadData();
    }

    /** Kartu GIFT: daftar hadiah orang ini. Admin: tambah / ubah / tandai diberikan / hapus. */
    private void renderGifts() {
        java.util.List<com.crowja.damiupos.db.CustomerGiftDao.Row> rows = giftDao.listForCustomer(customerId);
        cardGift.setVisibility(canManageGift || !rows.isEmpty() ? View.VISIBLE : View.GONE);
        llGifts.removeAllViews();
        int pad = (int) (6 * getResources().getDisplayMetrics().density);
        if (rows.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("Belum ada gift.");
            t.setTextColor(0xFF78350F);
            t.setTextSize(12);
            llGifts.addView(readable(t));
            return;
        }
        for (com.crowja.damiupos.db.CustomerGiftDao.Row r : rows) {
            TextView t = new TextView(this);
            StringBuilder sb = new StringBuilder();
            sb.append(r.given() ? "✓ " : "🎁 ").append(r.qty).append(" pcs ").append(r.itemName == null ? "" : r.itemName);
            if (r.reason != null && !r.reason.isEmpty()) sb.append("\n   ").append(r.reason);
            sb.append("\n   ").append(r.given()
                    ? "Diberikan " + shortDate(r.redeemedAt) + (r.redeemedBy != null ? " · " + r.redeemedBy : "")
                    : "Belum diberikan");
            t.setText(sb);
            t.setTextColor(r.given() ? 0xFF57534E : 0xFF78350F);
            t.setTextSize(13);
            t.setPadding(0, pad, 0, pad);
            if (canManageGift) {
                t.setBackgroundResource(android.R.drawable.list_selector_background);
                t.setOnClickListener(v -> showGiftActions(r));
            }
            llGifts.addView(readable(t));
        }
    }

    private static String shortDate(String iso) {
        if (iso == null) return "";
        String s = iso.replace('T', ' ');
        return s.length() >= 16 ? s.substring(0, 16) : s;
    }

    private String actorName() {
        String by = settingsDao.getCurrentUserName();
        return by == null || by.isEmpty() ? "(perangkat)" : by;
    }

    private void giftChanged(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
        loadData();
    }

    private void showGiftActions(com.crowja.damiupos.db.CustomerGiftDao.Row r) {
        java.util.List<String> items = new java.util.ArrayList<>();
        if (!r.given()) {
            items.add("✏️ Ubah");
            items.add("✅ Sudah Diberikan");
        }
        items.add("🗑 Hapus");
        new AlertDialog.Builder(this)
                .setTitle("🎁 " + r.qty + " pcs " + (r.itemName == null ? "" : r.itemName))
                .setItems(items.toArray(new String[0]), (d, w) -> {
                    String pick = items.get(w);
                    if (pick.startsWith("✏️")) {
                        showGiftDialog(r);
                    } else if (pick.startsWith("✅")) {
                        new AlertDialog.Builder(this)
                                .setTitle("Tandai sudah diberikan?")
                                .setMessage("Gift dicatat diberikan sekarang, tanpa struk transaksi.")
                                .setNegativeButton("Batal", null)
                                .setPositiveButton("Ya, sudah diberikan", (d2, w2) -> {
                                    if (giftDao.markGiven(r.localId, actorName())) giftChanged("Gift ditandai diberikan");
                                })
                                .show();
                    } else {
                        new AlertDialog.Builder(this)
                                .setTitle("Hapus gift?")
                                .setMessage("Gift ini dihapus dari semua perangkat & web.")
                                .setNegativeButton("Batal", null)
                                .setPositiveButton("Hapus", (d2, w2) -> {
                                    if (giftDao.delete(r.localId, actorName())) giftChanged("Gift dihapus");
                                })
                                .show();
                    }
                })
                .show();
    }

    /** Dialog tambah ({@code edit} null) / ubah gift: produk atau item custom, jumlah, alasan. */
    private void showGiftDialog(com.crowja.damiupos.db.CustomerGiftDao.Row edit) {
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        java.util.List<com.crowja.damiupos.model.Product> products =
                new com.crowja.damiupos.db.ProductDao(DatabaseHelper.getInstance(this)).getAll();
        java.util.List<String> labels = new java.util.ArrayList<>();
        labels.add("✍️ Item custom (ketik sendiri)");
        int sel = 0;
        for (int i = 0; i < products.size(); i++) {
            com.crowja.damiupos.model.Product p = products.get(i);
            labels.add("📦 " + p.getName());
            if (edit != null && "product".equals(edit.itemType) && edit.productUuid != null
                    && edit.productUuid.equals(p.getUuid())) sel = i + 1;
        }

        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);
        android.widget.Spinner sp = new android.widget.Spinner(this);
        android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, labels);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);
        box.addView(sp);
        final android.widget.EditText name = new android.widget.EditText(this);
        name.setHint("Nama item (mis. Gelas Cantik)");
        name.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        box.addView(name);
        final android.widget.EditText qty = new android.widget.EditText(this);
        qty.setHint("Jumlah");
        qty.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        qty.setText(String.valueOf(edit != null ? edit.qty : 1));
        box.addView(qty);
        final android.widget.EditText reason = new android.widget.EditText(this);
        reason.setHint("Alasan (opsional)");
        reason.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        reason.setMaxLines(2);
        if (edit != null && edit.reason != null) reason.setText(edit.reason);
        box.addView(reason);
        if (edit != null && sel == 0 && edit.itemName != null) name.setText(edit.itemName);
        sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                name.setVisibility(pos == 0 ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> p) {
            }
        });
        sp.setSelection(sel);

        new AlertDialog.Builder(this)
                .setTitle(edit == null ? "🎁 Tambah Gift" : "🎁 Ubah Gift")
                .setMessage("Gift diberikan sekali; diklaim transaksi penjualan berikutnya pelanggan ini.")
                .setView(box)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Simpan", (d, w) -> {
                    int pos = sp.getSelectedItemPosition();
                    String type = pos == 0 ? "custom" : "product";
                    String pUuid = pos == 0 ? null : products.get(pos - 1).getUuid();
                    String nm = pos == 0 ? name.getText().toString().trim() : products.get(pos - 1).getName();
                    int q;
                    try {
                        q = Integer.parseInt(qty.getText().toString().trim());
                    } catch (NumberFormatException ex) {
                        q = 0;
                    }
                    if (nm == null || nm.isEmpty() || q <= 0) {
                        Toast.makeText(this, "Nama item & jumlah wajib diisi", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String rs = reason.getText().toString();
                    if (edit == null) {
                        if (giftDao.create(customerId, type, pUuid, nm, q, rs) > 0) giftChanged("Gift ditambahkan");
                    } else if (giftDao.update(edit.localId, type, pUuid, nm, q, rs)) {
                        giftChanged("Gift diubah");
                    } else {
                        Toast.makeText(this, "Gift sudah diberikan — tak bisa diubah", Toast.LENGTH_SHORT).show();
                        loadData();
                    }
                })
                .show();
    }

    private String rupiah(double v) {
        return "Rp " + java.text.NumberFormat.getNumberInstance(new java.util.Locale("in", "ID"))
                .format(Math.round(v));
    }

    /**
     * Dialog catat hutang ({@code tambah}) atau catat pembayaran. Pembayaran boleh DICICIL dan
     * dipagari sisa hutang di DAO — nominal dari dialog tak dipercaya mentah. Nama pencatat ikut
     * tersimpan supaya jelas siapa yang menerima uangnya.
     */
    private void showDebtDialog(boolean tambah) {
        double sisa = debtDao.balanceFor(customerId);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);

        final android.widget.EditText nominal = new android.widget.EditText(this);
        nominal.setHint("Nominal (Rp)");
        nominal.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        if (!tambah && sisa > 0) nominal.setText(String.valueOf((long) Math.round(sisa)));

        final android.widget.EditText alasan = new android.widget.EditText(this);
        alasan.setHint(tambah ? "Alasan (opsional)" : "Catatan (opsional)");
        alasan.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        alasan.setMaxLines(2);

        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(nominal);
        box.addView(alasan);

        new AlertDialog.Builder(this)
                .setTitle(tambah ? "Catat Hutang" : "Catat Pembayaran")
                .setMessage(tambah
                        ? "Hutang di luar penjualan (mis. kurang bayar)."
                        : "Sisa hutang " + rupiah(sisa) + " — boleh dibayar sebagian.")
                .setView(box)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Simpan", (d, w) -> {
                    double amt;
                    try {
                        amt = Double.parseDouble(nominal.getText().toString().trim());
                    } catch (NumberFormatException ex) {
                        amt = 0;
                    }
                    if (amt <= 0) {
                        Toast.makeText(this, "Nominal belum diisi", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String by = settingsDao.getCurrentUserName();
                    if (by == null || by.isEmpty()) by = "(perangkat)";
                    String note = alasan.getText().toString().trim();
                    if (tambah) {
                        debtDao.charge(customerId, amt, note.isEmpty() ? null : note, null, by);
                        Toast.makeText(this, "Hutang dicatat: " + rupiah(amt), Toast.LENGTH_LONG).show();
                    } else {
                        double paid = debtDao.pay(customerId, amt, null, by, note.isEmpty() ? null : note);
                        double after = debtDao.balanceFor(customerId);
                        Toast.makeText(this, paid <= 0
                                ? "Tidak ada sisa hutang"
                                : "Pembayaran " + rupiah(paid)
                                        + (after > 0 ? " — sisa " + rupiah(after) : " — LUNAS"),
                                Toast.LENGTH_LONG).show();
                    }
                    com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
                    loadData();
                })
                .show();
    }

    private void loadData() {
        // Agregat GABUNGAN lintas-perangkat (jumlah transaksi/galon/konsumsi dijumlah dari semua
        // salinan orang ini) → angka SAMA seperti dashboard web & antar perangkat.
        Customer customer = customerDao.getByIdMerged(customerId);
        if (customer == null) {
            finish();
            return;
        }
        currentCustomer = customer;
        invalidateOptionsMenu();   // menu "Sudah Order Ulang" bergantung status pelanggan

        // Nama gabungan lintas-perangkat ("NAMA1 / NAMA2") bila orang yang sama bernama beda;
        // getByIdMerged mengisinya lewat applyMergedAggregates. Fallback ke nama asli.
        tvNama.setText(customer.getDisplayName());
        // Multi-nomor: tampilkan SEMUA nomor (utama dulu). Satu orang bisa punya beberapa nomor.
        java.util.List<String> detailPhones = customer.getPhonesOrDefault();
        tvTelepon.setText(detailPhones.isEmpty() ? "-" : android.text.TextUtils.join(", ", detailPhones));
        tvAlamat.setText(customer.getAddress() != null && !customer.getAddress().isEmpty()
                ? customer.getAddress() : "-");

        // Catatan Order: instruksi pengiriman tetap — ketuk teksnya untuk edit (placeholder = trigger).
        boolean hasOrderNote = customer.getOrderNote() != null && !customer.getOrderNote().trim().isEmpty();
        tvCatatanOrder.setText(hasOrderNote
                ? lead("📝", newUi ? "Catatan order: " + customer.getOrderNote().trim() : customer.getOrderNote().trim())
                : lead("📝", "Ketuk untuk menambahkan Catatan Order"));

        // Tag perangkat asal pelanggan (gabungan lintas salinan).
        java.util.List<String> origins = customer.getOriginLabels();
        if (origins != null && !origins.isEmpty()) {
            tvOrigin.setText(lead("📱", "Perangkat: ") + android.text.TextUtils.join(" + ", origins));
            tvOrigin.setVisibility(View.VISIBLE);
        } else {
            tvOrigin.setVisibility(View.GONE);
        }

        // Reseller yang terafiliasi (linked_reseller_uuid, sudah diangkat ke wakil lintas salinan).
        // Resolusi nama by sync_uuid; sembunyikan bila tak tertaut / reseller belum ada di HP ini.
        String linkedUuid = customer.getLinkedResellerUuid();
        String linkedName = (linkedUuid != null && !linkedUuid.isEmpty())
                ? customerDao.nameBySyncUuid(linkedUuid) : null;
        if (linkedName != null && !linkedName.isEmpty()) {
            tvAfiliasi.setText(lead("🤝", "Terafiliasi ke reseller: ") + linkedName);
            tvAfiliasi.setVisibility(View.VISIBLE);
        } else if (linkedUuid != null && !linkedUuid.isEmpty()) {
            tvAfiliasi.setText(lead("🤝", "Terafiliasi ke reseller"));
            tvAfiliasi.setVisibility(View.VISIBLE);
        } else {
            tvAfiliasi.setVisibility(View.GONE);
        }

        // ✨ Prioritas Dinamis — butir dari kriteria server (radius / penjualan / komplain); tap = rincian + hapus.
        java.util.List<com.crowja.damiupos.model.Customer.DynamicPriority> dyn = customer.getDynamicPriorityItems();
        if (!dyn.isEmpty()) {
            StringBuilder sb = new StringBuilder(lead("✨", "Prioritas Dinamis: "));
            for (int i = 0; i < dyn.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(dyn.get(i).name);
            }
            sb.append("\nKetuk untuk rincian atau hapus");
            tvDynamicPriority.setText(sb.toString());
            tvDynamicPriority.setVisibility(View.VISIBLE);
        } else {
            tvDynamicPriority.setVisibility(View.GONE);
        }

        // ⚠️ Banner detail bermasalah — kategori aktif + catatan; tap membuka dialog laporan.
        if (customer.hasOpenIssue()) {
            StringBuilder sb = new StringBuilder("⚠️ Detail bermasalah — perlu diperbaiki");
            java.util.List<String> keys = customer.issueFlagList();
            for (String k : keys) {
                sb.append("\n• ").append(issueLabelFor(k));
            }
            if (customer.getIssueNote() != null && !customer.getIssueNote().trim().isEmpty()) {
                sb.append("\nCatatan: ").append(customer.getIssueNote().trim());
            }
            sb.append("\n(ketuk untuk ubah / tandai sudah diperbaiki)");
            tvIssueBanner.setText(newUi
                    ? CustomerDetailSections.issueText(customer.issueLabelList(), customer.getIssueNote()) : sb.toString());
            tvIssueBanner.setVisibility(View.VISIBLE);
        } else {
            tvIssueBanner.setVisibility(View.GONE);
        }

        loadPhoto(customer.getPhotoPath(), customer.getPhotoUrl());
        loadMap(customer);

        // Satu angka jelas: "Galon Dipinjam" = galon yang masih dipinjam pelanggan (belum kembali).
        tvSaldoGalon.setText(String.valueOf(customer.getSaldoGalon()));
        // Ketuk kartu untuk koreksi (admin langsung, staf mengajukan) — beri tanda ✏️ supaya terlihat.
        boolean canFix = canDeleteCustomer() || canRequestPinjamCorrection();
        TextView pinjamLabel = findViewById(R.id.tvSaldoGalonLabel);
        if (newUi) pinjamLabel.setVisibility(canFix ? View.VISIBLE : View.GONE);
        else pinjamLabel.setText(canFix ? "Galon Dipinjam  ✏️ Koreksi" : "Galon Dipinjam");

        renderHutang();
        renderGifts();
        renderCashback();

        // Jumlah transaksi GABUNGAN (lintas perangkat) di header histori.
        int mergedTrx = customer.getTotalTransaksi();
        tvHistoryHeader.setText(getString(R.string.histori_transaksi)
                + (mergedTrx > 0 ? " (" + mergedTrx + ")" : ""));

        // Riwayat yang bisa ditampilkan = transaksi LOKAL perangkat ini (transaksi isolasi
        // per-perangkat, tidak branch-wide). Kalau total gabungan > lokal, beri catatan jujur.
        List<Transaction> transactions = transactionDao.getByCustomerId(customerId);
        adapter.setData(transactions);
        renderDeliveryMetric(transactions);
        renderPricelist(customer);
        renderLastOrder(transactions);
        renderSections();

        // "Selengkapnya ›" → popup histori dari server (semua perangkat); perlu terhubung server.
        boolean enrolled = new com.crowja.damiupos.sync.SyncSettings(settingsDao).isEnrolled();
        tvHistoryMore.setVisibility(enrolled && (mergedTrx > 0 || !transactions.isEmpty()) ? View.VISIBLE : View.GONE);

        int otherDevices = mergedTrx - transactions.size();
        if (otherDevices > 0 && !transactions.isEmpty()) {
            tvHistoryNote.setText("+" + otherDevices + " transaksi lain tercatat di perangkat lain");
            tvHistoryNote.setVisibility(View.VISIBLE);
        } else {
            tvHistoryNote.setVisibility(View.GONE);
        }

        if (transactions.isEmpty()) {
            // Ada transaksi (di perangkat lain) tapi tak ada yang lokal → jelaskan, jangan "kosong".
            tvEmptyHistory.setText(mergedTrx > 0
                    ? mergedTrx + " transaksi tercatat di perangkat lain"
                    : getString(R.string.belum_ada_transaksi));
            tvEmptyHistory.setVisibility(View.VISIBLE);
            rvTransactions.setVisibility(View.GONE);
        } else {
            tvEmptyHistory.setVisibility(View.GONE);
            rvTransactions.setVisibility(View.VISIBLE);
        }
    }

    // ------------------------------------------------------------------ Daftar Harga pelanggan

    /**
     * Harga yang berlaku untuk pelanggan ini per produk — rumus SAMA dengan Transaksi Baru
     * ({@code TransactionActivity#applyResellerPricing}): harga khusus pelanggan (product_prices)
     * bila ada, selain itu harga jual produk; lalu + komisi bila reseller afiliasinya (dirinya sendiri
     * bila ia reseller, else reseller tertaut) memakai "Tambahkan Komisi ke Harga". Lokasi yang punya
     * harga khusus sendiri mendapat sub-daftar "📍 nama lokasi" berisi harga efektif order ke sana.
     */
    private void renderPricelist(Customer c) {
        android.widget.LinearLayout rows = findViewById(R.id.pricelistRows);
        TextView note = findViewById(R.id.tvPricelistNote);
        if (cardPricelist == null || rows == null) return;
        List<com.crowja.damiupos.model.Product> products = new com.crowja.damiupos.db.ProductDao(dbHelper).getAll();
        if (products.isEmpty()) {
            cardPricelist.setVisibility(View.GONE);
            specialPrice = false;
            return;
        }

        Customer reseller = null;
        Customer self = customerDao.getById(customerId);
        if (self != null && self.isReseller()) {
            reseller = self;
        } else if (c.getLinkedResellerUuid() != null && !c.getLinkedResellerUuid().isEmpty()) {
            long rid = customerDao.getIdBySyncUuid(c.getLinkedResellerUuid());
            Customer r = rid > 0 ? customerDao.getById(rid) : null;
            if (r != null && r.isReseller()) reseller = r;
        }
        boolean addKomisi = reseller != null && reseller.isKomisiAddToPrice();
        java.util.Map<Long, Double> rates = addKomisi
                ? new com.crowja.damiupos.db.ResellerRateDao(dbHelper).getRates(reseller.getId())
                : new java.util.HashMap<>();
        double globalRate = settingsDao.getResellerKomisi();

        rows.removeAllViews();
        int primary = androidx.core.content.ContextCompat.getColor(this, R.color.text_primary);
        int secondary = androidx.core.content.ContextCompat.getColor(this, R.color.text_secondary);

        // Lokasi yang punya harga khusus sendiri (locations[i].prices) → sub-daftar per lokasi dengan
        // harga EFEKTIF (Customer#priceOverridesFor, aturan sama dengan Transaksi Baru/server). Nama
        // ganda/kosong dilewati: harganya memang tak pernah terpakai (pencocokan nama ambil yang pertama).
        java.util.List<Customer.Location> priced = new java.util.ArrayList<>();
        if (c.getLocations() != null) {
            for (Customer.Location l : c.getLocations()) {
                if (l != null && l.prices != null && !l.prices.isEmpty() && c.locationNamed(l.name) == l) {
                    priced.add(l);
                }
            }
        }
        if (!priced.isEmpty()) {
            rows.addView(pricelistCaption("Harga dasar pelanggan (lokasi tanpa harga khusus)", secondary, false));
        }
        java.util.Map<String, Double> base = c.getProductPrices() != null
                ? c.getProductPrices() : new java.util.HashMap<>();
        boolean anySpecial = addPriceRows(rows, products, base, addKomisi, rates, globalRate, primary, secondary);
        for (Customer.Location l : priced) {
            rows.addView(pricelistCaption("📍 " + l.name.trim(), primary, true));
            anySpecial |= addPriceRows(rows, products, c.priceOverridesFor(l.name),
                    addKomisi, rates, globalRate, primary, secondary);
        }

        StringBuilder sb = new StringBuilder();
        if (anySpecial) {
            sb.append(priced.isEmpty() ? "⭐ = harga khusus pelanggan ini (harga standar dicoret)."
                    : "⭐ = harga khusus (harga standar dicoret).");
        }
        if (!priced.isEmpty()) {
            if (sb.length() > 0) sb.append('\n');
            sb.append("📍 = harga untuk order yang dikirim ke lokasi itu (menimpa harga dasar pelanggan).");
        }
        if (addKomisi) {
            if (sb.length() > 0) sb.append('\n');
            sb.append("Termasuk komisi reseller ").append(reseller.getName()).append(" (Tambahkan Komisi ke Harga).");
        }
        if (note != null) {
            note.setText(sb.toString());
            note.setVisibility(sb.length() > 0 ? View.VISIBLE : View.GONE);
        }
        specialPrice = anySpecial;
        readable(rows);
        cardPricelist.setVisibility(View.VISIBLE);
    }

    /** Judul kecil di dalam kartu Daftar Harga (judul sub-daftar lokasi / keterangan harga dasar). */
    private TextView pricelistCaption(String text, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(bold ? 13f : 12f);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        tv.setPadding(0, dp(bold ? 10 : 4), 0, dp(2));
        return tv;
    }

    /**
     * Baris harga per produk ke {@code rows}: harga = {@code overrides[uuid]} bila ada, selain itu harga
     * jual produk; + komisi bila reseller afiliasinya "Tambahkan Komisi ke Harga". Harga khusus yang
     * beda dari harga standar → ⭐ + harga standar dicoret. Balikkan true bila ada harga khusus.
     */
    private boolean addPriceRows(android.widget.LinearLayout rows, List<com.crowja.damiupos.model.Product> products,
                                 java.util.Map<String, Double> overrides, boolean addKomisi,
                                 java.util.Map<Long, Double> rates, double globalRate, int primary, int secondary) {
        boolean anySpecial = false;
        for (com.crowja.damiupos.model.Product p : products) {
            Double override = p.getUuid() != null ? overrides.get(p.getUuid()) : null;
            double price = override != null ? override : p.getHargaJual();
            if (addKomisi) {
                Double r = rates.get(p.getId());
                price += r != null ? r : globalRate;
            }
            boolean special = override != null && Math.abs(override - p.getHargaJual()) > 0.5;
            anySpecial |= special;

            android.widget.LinearLayout row = new android.widget.LinearLayout(this);
            row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(5), 0, dp(5));
            row.addView(badge(productLabel(p), productColor(p)));

            TextView name = new TextView(this);
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMarginStart(dp(8));
            name.setLayoutParams(lp);
            name.setText(p.getName());
            name.setTextSize(13f);
            name.setTextColor(primary);
            name.setMaxLines(newUi ? 2 : 1);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(name);

            // Tampilan baru: harga standar di bawah harga khusus, supaya nama produk tetap terbaca.
            android.widget.LinearLayout prices = row;
            if (newUi) {
                prices = new android.widget.LinearLayout(this);
                prices.setOrientation(android.widget.LinearLayout.VERTICAL);
                prices.setGravity(android.view.Gravity.END);
                row.addView(prices);
            }
            if (special) {
                TextView std = new TextView(this);
                std.setText(rupiah(p.getHargaJual()));
                std.setTextSize(11f);
                std.setTextColor(secondary);
                std.setPaintFlags(std.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                std.setPadding(0, 0, newUi ? 0 : dp(6), 0);
                std.setGravity(android.view.Gravity.END);
                prices.addView(std);
            }
            TextView tvPrice = new TextView(this);
            tvPrice.setText((special ? "⭐ " : "") + rupiah(price));
            tvPrice.setTextSize(14f);
            tvPrice.setTypeface(tvPrice.getTypeface(), android.graphics.Typeface.BOLD);
            tvPrice.setTextColor(primary);
            prices.addView(tvPrice, newUi ? 0 : -1);
            rows.addView(row);
        }
        return anySpecial;
    }

    // ------------------------------------------------------------------ Transaksi Terakhir

    /**
     * Satu baris transaksi JUAL terakhir. Langsung dari transaksi LOKAL (jalan offline), lalu diganti
     * versi server (order-insights → last_order) yang LINTAS PERANGKAT — transaksi HP terisolasi
     * per-perangkat, jadi pelanggan yang biasa dilayani HP lain tak punya baris lokal di sini. Baris
     * lokal yang lebih baru (belum tersinkron) tetap menang. Tertunda dilewati: tanggalnya sudah
     * digeser ke jadwal lanjut (masa depan) — aturan yang sama dengan server.
     */
    private void renderLastOrder(List<Transaction> local) {
        if (cardLastOrder == null) return;
        Transaction lt = null;
        for (Transaction t : local) {
            if (Transaction.TYPE_JUAL.equals(t.getType()) && !"TERTUNDA".equals(t.getDeliveryStatus())) {
                lt = t;
                break;
            }
        }
        long seen = com.crowja.damiupos.util.Ts.millisOrMin(currentCustomer.getSrvLastJual());
        lastOrderMs = Math.max(0, seen);
        if (lt != null) {
            bindLastOrder(lt.getTanggal(), lt.getReceiptNo(), lt.getDeliveryStatus(), lt.getPaymentMethodLabel(),
                    lt.getTotalHarga(), localBadges(lt), "perangkat ini", lt.getDeliveryDestName(),
                    lt.getDeliveryDoneAt(), lt.getDeliveryQueuedAt());
        } else {
            cardLastOrder.setVisibility(View.GONE);
        }

        com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(settingsDao);
        final String uuid = cfg.isEnrolled() ? customerDao.getSyncUuidById(customerId) : null;
        if (uuid == null || uuid.isEmpty()) {
            bindLifetime(null);   // tanpa server tak ada angka lintas perangkat → sembunyikan
            return;
        }
        final int req = ++lastOrderRequest;
        final long localMs = lt != null ? com.crowja.damiupos.util.Ts.millis(lt.getTanggal()) : Long.MIN_VALUE;
        new Thread(() -> {
            org.json.JSONObject lo, life;
            try {
                org.json.JSONObject res = new com.crowja.damiupos.sync.SyncApi(cfg).orderInsights(uuid);
                lo = res.optJSONObject("last_order");
                life = res.optJSONObject("lifetime");
            } catch (Exception e) {
                return;   // offline → baris lokal tetap tampil (kartu seumur hidup tetap seperti sebelumnya)
            }
            final org.json.JSONObject flo = lo, flife = life;
            runOnUiThread(() -> {
                if (req != lastOrderRequest || isFinishing() || isDestroyed()) return;
                bindLifetime(flife);
                if (flo == null) return;
                long srvMs = com.crowja.damiupos.util.Ts.millis(flo.optString("tanggal", ""));
                if (localMs != Long.MIN_VALUE && localMs != Long.MAX_VALUE && srvMs != Long.MAX_VALUE
                        && localMs > srvMs) {
                    return;   // transaksi lokal lebih baru (belum sampai server)
                }
                java.util.List<Object[]> badges = new java.util.ArrayList<>();
                org.json.JSONArray items = flo.optJSONArray("items");
                if (items != null) {
                    for (int i = 0; i < items.length(); i++) {
                        org.json.JSONObject it = items.optJSONObject(i);
                        if (it == null) continue;
                        String slug = it.optString("slug", "");
                        int bg = com.crowja.damiupos.adapter.TransactionAdapter.paletteColor(slug);
                        String col = it.optString("color", "");
                        if (!col.isEmpty() && !"null".equals(col)) {
                            try { bg = android.graphics.Color.parseColor(col.trim()); } catch (IllegalArgumentException ignored) {}
                        }
                        badges.add(new Object[]{slug + " ×" + it.optString("qty", "0"), bg});
                    }
                }
                String staff = str(flo, "staff");
                String device = str(flo, "device");
                String who = staff.isEmpty() ? device : (device.isEmpty() ? staff : staff + " (" + device + ")");
                bindLastOrder(str(flo, "tanggal"), str(flo, "receipt_no"), str(flo, "delivery_status"),
                        payLabel(str(flo, "payment_method")), flo.optDouble("total", 0), badges, who, str(flo, "dest"),
                        str(flo, "done_at"), str(flo, "queued_at"));
                renderSections();
            });
        }).start();
    }

    private void bindLastOrder(String tanggal, String receiptNo, String status, String pay, double total,
                               java.util.List<Object[]> badges, String who, String dest,
                               String doneAt, String queuedAt) {
        TextView head = findViewById(R.id.tvLastOrderHead);
        TextView meta = findViewById(R.id.tvLastOrderMeta);
        android.widget.LinearLayout row = findViewById(R.id.lastOrderBadges);
        long ms = com.crowja.damiupos.util.Ts.millis(tanggal);
        if (ms != Long.MAX_VALUE) lastOrderMs = Math.max(lastOrderMs, ms);
        String when = ms == Long.MAX_VALUE ? (tanggal == null ? "-" : tanggal)
                : new java.text.SimpleDateFormat("EEE, d MMM yyyy HH:mm", new java.util.Locale("id", "ID"))
                        .format(new java.util.Date(ms));
        head.setText(when + (receiptNo != null && !receiptNo.isEmpty() && !"null".equals(receiptNo) ? "  ·  🧾 " + receiptNo : ""));

        row.removeAllViews();
        for (Object[] b : badges) row.addView(badge((String) b[0], (Integer) b[1]));
        readable(row);
        ((View) row.getParent()).setVisibility(badges.isEmpty() ? View.GONE : View.VISIBLE);

        StringBuilder sb = new StringBuilder(rupiah(total));
        if (pay != null && !pay.isEmpty()) sb.append(" · ").append(pay);
        sb.append(" · ").append(statusLabel(status));
        if (who != null && !who.isEmpty()) sb.append("\nOleh ").append(who);
        if (dest != null && !dest.isEmpty() && !"null".equals(dest)) sb.append(" · ke ").append(dest);
        // Kapan diselesaikan + lama prosesnya (dari mulai antre, fallback tanggal transaksi).
        long doneMs = com.crowja.damiupos.util.Ts.millis(doneAt);
        if (doneAt != null && !doneAt.isEmpty() && doneMs != Long.MAX_VALUE) {
            sb.append('\n').append("✅ Selesai ").append(new java.text.SimpleDateFormat("EEE, d MMM HH:mm",
                    new java.util.Locale("id", "ID")).format(new java.util.Date(doneMs)));
            long startMs = com.crowja.damiupos.util.Ts.millis(queuedAt);
            if (queuedAt == null || queuedAt.isEmpty() || startMs == Long.MAX_VALUE) startMs = ms;
            if (startMs != Long.MAX_VALUE && doneMs >= startMs) {
                sb.append(" · ⏱ ").append(DeliveryQueueActivity.formatDuration(doneMs - startMs));
            }
        }
        meta.setText(sb.toString());
        cardLastOrder.setVisibility(View.VISIBLE);
    }

    /**
     * 💰 Total belanja seumur hidup dari order-insights {@code lifetime} = {total, trx, galon} (JUAL
     * selesai, SEMUA salinan orang ini lintas perangkat — CustomerLifetime::totals di server). HP tak
     * menghitungnya sendiri: transaksi lokal terisolasi per-perangkat, angkanya pasti kurang. null
     * (tak terhubung / server lama tanpa kunci) atau belum pernah belanja → kartu disembunyikan.
     */
    private void bindLifetime(org.json.JSONObject life) {
        if (cardLifetime == null) return;
        double total = life != null ? life.optDouble("total", 0) : 0;
        int trx = life != null ? life.optInt("trx", 0) : 0;
        int galon = life != null ? life.optInt("galon", 0) : 0;
        if (life == null || Double.isNaN(total) || (trx <= 0 && total <= 0)) {
            cardLifetime.setVisibility(View.GONE);
            return;
        }
        String meta = trx + " transaksi · " + galon + " galon";
        tvLifetimeTotal.setText(rupiah(total));
        tvLifetimeMeta.setText(meta);
        cardLifetime.setContentDescription("Total belanja seumur hidup: " + rupiah(total) + " · " + meta);
        cardLifetime.setVisibility(View.VISIBLE);
    }

    private java.util.List<Object[]> localBadges(Transaction t) {
        java.util.Map<String, com.crowja.damiupos.model.Product> byName = new java.util.HashMap<>();
        for (com.crowja.damiupos.model.Product p : new com.crowja.damiupos.db.ProductDao(dbHelper).getAll()) {
            if (p.getName() != null) byName.put(p.getName().trim().toLowerCase(java.util.Locale.ROOT), p);
        }
        // Digabung per label — baris berbayar + gratis (promo) produk yang sama = satu badge.
        java.util.LinkedHashMap<String, int[]> merged = new java.util.LinkedHashMap<>();
        if (t.getItems() != null) {
            for (com.crowja.damiupos.model.TransactionItem it : t.getItems()) {
                if (it == null || it.jumlah <= 0) continue;
                com.crowja.damiupos.model.Product p = it.productName == null ? null
                        : byName.get(it.productName.trim().toLowerCase(java.util.Locale.ROOT));
                String label = p != null ? productLabel(p) : shortName(it.productName);
                int bg = p != null ? productColor(p)
                        : com.crowja.damiupos.adapter.TransactionAdapter.paletteColor(it.productName);
                int[] v = merged.get(label);
                if (v == null) merged.put(label, new int[]{it.jumlah, bg});
                else v[0] += it.jumlah;
            }
        }
        java.util.List<Object[]> out = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, int[]> e : merged.entrySet()) {
            out.add(new Object[]{e.getKey() + " ×" + e.getValue()[0], e.getValue()[1]});
        }
        if (out.isEmpty() && t.getJumlahGalon() > 0) out.add(new Object[]{t.getJumlahGalon() + " gal", 0xFF64748B});
        return out;
    }

    // ------------------------------------------------------------------ Histori lengkap (popup)

    /** Popup histori transaksi LINTAS PERANGKAT: waktu, item, total, pembayaran, status, siapa yang
     *  mencatat & menyelesaikan. 30 per halaman, "Muat lagi" untuk berikutnya. */
    private void showAllTransactionsDialog() {
        final String uuid = customerDao.getSyncUuidById(customerId);
        if (uuid == null || uuid.isEmpty()) {
            android.widget.Toast.makeText(this, "Pelanggan ini belum tersinkron ke server.", android.widget.Toast.LENGTH_SHORT).show();
            if (historyOnly) finish();
            return;
        }
        final android.widget.LinearLayout list = new android.widget.LinearLayout(this);
        list.setOrientation(android.widget.LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(4), dp(16), dp(8));
        final TextView status = new TextView(this);
        status.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.text_secondary));
        status.setPadding(0, dp(8), 0, dp(8));
        status.setText("Memuat…");
        final com.google.android.material.button.MaterialButton more =
                new com.google.android.material.button.MaterialButton(this, null,
                        com.google.android.material.R.attr.borderlessButtonStyle);
        more.setText("Muat lagi");
        more.setAllCaps(false);
        more.setVisibility(View.GONE);
        android.widget.LinearLayout wrap = new android.widget.LinearLayout(this);
        wrap.setOrientation(android.widget.LinearLayout.VERTICAL);
        wrap.addView(list);
        wrap.addView(status);
        wrap.addView(more);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(wrap);

        final androidx.appcompat.app.AlertDialog dlg = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.histori_transaksi))
                .setView(scroll)
                .setPositiveButton("Tutup", null)
                .show();
        if (historyOnly) dlg.setOnDismissListener(d -> finish());
        final int[] page = {1};
        final Runnable[] load = new Runnable[1];
        load[0] = () -> {
            more.setEnabled(false);
            status.setVisibility(View.VISIBLE);
            status.setText("Memuat…");
            final int p = page[0];
            final com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(settingsDao);
            new Thread(() -> {
                org.json.JSONObject res = null;
                try {
                    res = new com.crowja.damiupos.sync.SyncApi(cfg).customerTransactions(uuid, p);
                } catch (Exception ignored) {
                }
                final org.json.JSONObject fres = res;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || !dlg.isShowing()) return;
                    more.setEnabled(true);
                    if (fres == null) {
                        status.setText("Gagal memuat — periksa koneksi internet.");
                        more.setText("Coba lagi");
                        more.setVisibility(View.VISIBLE);
                        return;
                    }
                    dlg.setTitle(getString(R.string.histori_transaksi) + " (" + fres.optInt("total", 0) + ")");
                    org.json.JSONArray arr = fres.optJSONArray("transactions");
                    for (int i = 0; arr != null && i < arr.length(); i++) {
                        org.json.JSONObject t = arr.optJSONObject(i);
                        if (t != null) list.addView(readable(historyRow(t)));
                    }
                    boolean hasMore = fres.optBoolean("has_more", false);
                    status.setVisibility(list.getChildCount() == 0 ? View.VISIBLE : View.GONE);
                    if (list.getChildCount() == 0) status.setText(getString(R.string.belum_ada_transaksi));
                    more.setText("Muat lagi");
                    more.setVisibility(hasMore ? View.VISIBLE : View.GONE);
                    if (hasMore) page[0] = p + 1;
                });
            }).start();
        };
        more.setOnClickListener(v -> load[0].run());
        load[0].run();
    }

    /** Satu baris histori: waktu · struk / item · total · bayar · status / oleh · tujuan / selesai oleh. */
    private View historyRow(org.json.JSONObject t) {
        android.widget.LinearLayout row = new android.widget.LinearLayout(this);
        row.setOrientation(android.widget.LinearLayout.VERTICAL);
        row.setPadding(0, dp(10), 0, dp(10));
        int primary = androidx.core.content.ContextCompat.getColor(this, R.color.text_primary);
        int secondary = androidx.core.content.ContextCompat.getColor(this, R.color.text_secondary);
        java.text.SimpleDateFormat full = new java.text.SimpleDateFormat("EEE, d MMM yyyy HH:mm", new java.util.Locale("id", "ID"));
        java.text.SimpleDateFormat shortFmt = new java.text.SimpleDateFormat("EEE, d MMM HH:mm", new java.util.Locale("id", "ID"));

        boolean kembali = "KEMBALI".equals(str(t, "type"));
        long ms = com.crowja.damiupos.util.Ts.millis(str(t, "tanggal"));
        String when = ms == Long.MAX_VALUE ? str(t, "tanggal") : full.format(new java.util.Date(ms));
        String receipt = str(t, "receipt_no");
        TextView l1 = new TextView(this);
        l1.setTextColor(primary);
        l1.setTextSize(14);
        l1.setTypeface(null, android.graphics.Typeface.BOLD);
        l1.setText((kembali ? "↩ " : "") + when + (receipt.isEmpty() ? "" : "  ·  🧾 " + receipt));
        row.addView(l1);

        StringBuilder l2 = new StringBuilder();
        if (kembali) {
            l2.append("Galon kembali ").append(t.optInt("galon", 0));
        } else {
            String items = str(t, "items");
            l2.append(items.isEmpty() ? t.optInt("galon", 0) + " galon" : items);
            l2.append(" · ").append(rupiah(t.optDouble("total", 0)));
            String pay = payLabel(str(t, "payment_method"));
            if (!pay.isEmpty()) l2.append(" · ").append(pay);
        }
        String st = str(t, "delivery_status");
        if (!st.isEmpty()) l2.append(" · ").append(statusLabel(st));
        TextView t2 = new TextView(this);
        t2.setTextColor(primary);
        t2.setTextSize(13);
        t2.setText(l2.toString());
        row.addView(t2);

        StringBuilder l3 = new StringBuilder();
        String staff = str(t, "staff");
        String device = str(t, "device");
        String who = staff.isEmpty() ? device : (device.isEmpty() ? staff : staff + " (" + device + ")");
        if (!who.isEmpty()) l3.append("Oleh ").append(who);
        String dest = str(t, "dest");
        if (!dest.isEmpty()) l3.append(l3.length() > 0 ? " · " : "").append("ke ").append(dest);
        long doneMs = com.crowja.damiupos.util.Ts.millis(str(t, "done_at"));
        String by = str(t, "completed_by");
        if (doneMs != Long.MAX_VALUE && !str(t, "done_at").isEmpty()) {
            l3.append(l3.length() > 0 ? "\n" : "").append("✅ Selesai ").append(shortFmt.format(new java.util.Date(doneMs)));
            if (!by.isEmpty()) l3.append(" oleh ").append(by);
        }
        if (l3.length() > 0) {
            TextView t3 = new TextView(this);
            t3.setTextColor(secondary);
            t3.setTextSize(12);
            t3.setText(l3.toString());
            row.addView(t3);
        }
        View divider = new View(this);
        divider.setBackgroundColor(0x22888888);
        android.widget.LinearLayout outer = new android.widget.LinearLayout(this);
        outer.setOrientation(android.widget.LinearLayout.VERTICAL);
        outer.addView(row);
        // Ketuk = Detail Transaksi (isi sama dgn popup Detail Order di Antrean Delivery).
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        row.setBackgroundResource(tv.resourceId);
        row.setClickable(true);
        // Galon kembali: ketuk = ubah jumlah / hapus (baris bisa milik HP lain → diubah di server).
        row.setOnClickListener(v -> {
            if (kembali && !str(t, "uuid").isEmpty()) editKembaliRow(t, t2);
            else showHistoryDetail(t);
        });
        outer.addView(divider, new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1));
        return outer;
    }

    /** ↩ Ubah jumlah galon kembali / hapus barisnya (server, lalu sinkron ke semua HP). */
    private void editKembaliRow(org.json.JSONObject t, TextView label) {
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        et.setText(String.valueOf(t.optInt("galon", 0)));
        et.setSelectAllOnFocus(true);
        android.widget.FrameLayout wrap = new android.widget.FrameLayout(this);
        wrap.setPadding(dp(20), dp(8), dp(20), 0);
        wrap.addView(et);
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle("↩ Ubah Galon Kembali")
                .setMessage("Jumlah galon kosong yang dikembalikan pelanggan:")
                .setView(wrap)
                .setPositiveButton("Simpan", null)
                .setNeutralButton("🗑️ Hapus", null)
                .setNegativeButton("Batal", null).create();
        dlg.setOnShowListener(d -> {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                int n;
                try { n = Integer.parseInt(et.getText().toString().trim()); } catch (Exception e) { n = 0; }
                if (n < 1) {
                    et.setError("Minimal 1 (atau pakai Hapus)");
                    return;
                }
                dlg.dismiss();
                sendKembaliEdit(t, n, label);
            });
            dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("Hapus baris galon kembali?")
                    .setPositiveButton("Hapus", (d2, w) -> { dlg.dismiss(); sendKembaliEdit(t, 0, label); })
                    .setNegativeButton("Batal", null).show());
        });
        dlg.show();
    }

    /** @param n 0 = hapus. */
    private void sendKembaliEdit(org.json.JSONObject t, int n, TextView label) {
        final com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(settingsDao);
        new Thread(() -> {
            String msg;
            boolean ok = false;
            try {
                org.json.JSONObject body = new org.json.JSONObject();
                if (n <= 0) body.put("delete", true);
                else body.put("jumlah_galon", n);
                msg = new com.crowja.damiupos.sync.SyncApi(cfg).editKembali(str(t, "uuid"), body).optString("message", "Tersimpan.");
                ok = true;
            } catch (com.crowja.damiupos.sync.SyncApi.SyncException se) {
                String m = se.serverMessage();
                msg = m != null && !m.isEmpty() ? m : "Gagal menyimpan (kode " + se.code + ").";
            } catch (Exception e) {
                msg = "Gagal menyimpan — periksa koneksi internet.";
            }
            final String fm = msg;
            final boolean fok = ok;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(this, fm, Toast.LENGTH_LONG).show();
                if (!fok) return;
                try { t.put("galon", n); } catch (Exception ignored) { }
                label.setText(n <= 0 ? "🗑️ Dihapus" : "Galon kembali " + n);
                com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
            });
        }).start();
    }

    /** Popup Detail Transaksi dari baris histori (data server — transaksi HP lain pun lengkap). */
    private void showHistoryDetail(org.json.JSONObject t) {
        java.text.SimpleDateFormat full = new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", new java.util.Locale("id", "ID"));
        boolean kembali = "KEMBALI".equals(str(t, "type"));
        StringBuilder sb = new StringBuilder();
        String receipt = str(t, "receipt_no");
        if (!receipt.isEmpty()) sb.append("🧾 ").append(receipt).append('\n');
        String wa = str(t, "source_wa");
        if (!wa.isEmpty()) sb.append("💬 Diterima via ").append(wa).append('\n');
        String dest = str(t, "dest");
        if (!dest.isEmpty()) sb.append("📍 ").append(com.crowja.damiupos.util.PickupLocationLogic.destPrefix(kembali)).append(dest).append('\n');
        if (sb.length() > 0) sb.append('\n');
        if (kembali) {
            sb.append("↩ Galon kembali: ").append(t.optInt("galon", 0)).append(" galon\n");
        } else {
            sb.append("Pesanan:\n");
            org.json.JSONArray lines = t.optJSONArray("lines");
            if (lines != null && lines.length() > 0) {
                for (int i = 0; i < lines.length(); i++) {
                    org.json.JSONObject l = lines.optJSONObject(i);
                    if (l == null) continue;
                    double q = l.optDouble("qty", 0), price = l.optDouble("price", 0);
                    String qs = q == Math.floor(q) ? String.valueOf((long) q) : String.valueOf(q);
                    sb.append("• ").append(str(l, "name")).append("  ").append(qs).append(" galon");
                    if (price > 0) sb.append(" × ").append(rupiah(price)).append(" = ").append(rupiah(price * q));
                    sb.append('\n');
                }
            } else {
                String items = str(t, "items");
                sb.append("• ").append(items.isEmpty() ? t.optInt("galon", 0) + " galon" : items).append('\n');
            }
            sb.append('\n');
            double ongkir = t.optDouble("ongkir", 0);
            if (ongkir > 0) sb.append("Ongkir: ").append(rupiah(ongkir)).append('\n');
            sb.append("Total: ").append(rupiah(t.optDouble("total", 0))).append('\n');
            // Bagian yang dibayar saldo cashback/komisi (cara bayar, bukan diskon) — sama dengan struk WA &
            // Detail Transaksi web. Pakai angka server bila dikirim, selain itu buku besar lokal + penanda.
            double cbUsed = t.has("cashback_used") ? t.optDouble("cashback_used", 0)
                    : new com.crowja.damiupos.db.CustomerCashbackDao(com.crowja.damiupos.db.DatabaseHelper.getInstance(this))
                            .usedForTransaction(str(t, "uuid"));
            double skUsed = t.has("saldo_used") ? t.optDouble("saldo_used", 0)
                    : com.crowja.damiupos.util.DoorSettlement.saldoKomisiUsed(str(t, "catatan"));
            String prepaidLines = com.crowja.damiupos.util.DoorSettlement.prepaidLines(t.optDouble("total", 0), cbUsed, skUsed);
            if (!prepaidLines.isEmpty()) sb.append(prepaidLines.substring(1)).append('\n');
            String pay = payLabel(str(t, "payment_method"));
            if (!pay.isEmpty()) sb.append("Pembayaran: ").append(pay).append(t.optBoolean("payment_confirmed", false) ? " · LUNAS" : "").append('\n');
        }
        sb.append('\n');
        long ms = com.crowja.damiupos.util.Ts.millis(str(t, "tanggal"));
        if (ms != Long.MAX_VALUE) sb.append("Tanggal: ").append(full.format(new java.util.Date(ms))).append('\n');
        long q = com.crowja.damiupos.util.Ts.millis(str(t, "queued_at"));
        if (q != Long.MAX_VALUE && !str(t, "queued_at").isEmpty()) sb.append("Masuk antrian: ").append(full.format(new java.util.Date(q))).append('\n');
        String st = str(t, "delivery_status");
        if (!st.isEmpty()) sb.append("Status: ").append(statusLabel(st)).append('\n');
        if ("TERTUNDA".equals(st)) {
            String reason = str(t, "tertunda_reason");
            long r = com.crowja.damiupos.util.Ts.millis(str(t, "tertunda_resume_at"));
            if (!reason.isEmpty()) sb.append("Alasan ditunda: ").append(reason).append('\n');
            if (r != Long.MAX_VALUE && !str(t, "tertunda_resume_at").isEmpty()) sb.append("Dilanjutkan: ").append(full.format(new java.util.Date(r))).append('\n');
        }
        long done = com.crowja.damiupos.util.Ts.millis(str(t, "done_at"));
        if (done != Long.MAX_VALUE && !str(t, "done_at").isEmpty()) {
            sb.append("✅ Selesai: ").append(full.format(new java.util.Date(done)));
            if (!str(t, "completed_by").isEmpty()) sb.append(" oleh ").append(str(t, "completed_by"));
            sb.append('\n');
        }
        String staff = str(t, "staff"), device = str(t, "device");
        String who = staff.isEmpty() ? device : (device.isEmpty() ? staff : staff + " (" + device + ")");
        if (!who.isEmpty()) sb.append("Oleh: ").append(who).append('\n');
        String note = str(t, "catatan");
        if (!note.isEmpty()) sb.append('\n').append("📝 ").append(note);

        TextView body = new TextView(this);
        body.setText(sb.toString().trim());
        body.setTextSize(15);
        body.setTextIsSelectable(true);
        body.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.text_primary));
        body.setPadding(dp(22), dp(8), dp(22), 0);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        android.widget.LinearLayout col = new android.widget.LinearLayout(this);
        col.setOrientation(android.widget.LinearLayout.VERTICAL);
        col.addView(body);
        // Bukti bayar QRIS/Transfer (mis. order reseller) — buka foto/PDF-nya.
        final String proofUrl = str(t, "payment_proof_url");
        if (proofUrl.startsWith("http")) {
            android.widget.TextView pf = new android.widget.TextView(this);
            pf.setText("🧾 Lihat Bukti Bayar →");
            pf.setTextSize(15);
            pf.setTextColor(0xFF1565C0);
            pf.setPadding(dp(22), dp(12), dp(22), dp(4));
            pf.setOnClickListener(v -> openProof(proofUrl));
            col.addView(pf);
        }
        final String trxUuid = str(t, "uuid");
        if (trxUuid != null && !trxUuid.isEmpty()) {
            android.widget.TextView jl = new android.widget.TextView(this);
            jl.setText("📜 Lihat Jurnal Pesanan →");
            jl.setTextSize(15);
            jl.setTextColor(com.crowja.damiupos.util.ThemeColors.primary(this));
            jl.setPadding(dp(22), dp(12), dp(22), dp(4));
            jl.setOnClickListener(v -> showOrderJournal(trxUuid));
            col.addView(jl);
            // Pesanan yang ditangani agen AI: potongan chat WA-nya (layar Chat Pesanan yang sama dgn Antrian).
            if (t.optBoolean("chat_session", false)) {
                android.widget.TextView ch = new android.widget.TextView(this);
                ch.setText("💬 Riwayat Chat Pesanan →");
                ch.setTextSize(15);
                ch.setTextColor(com.crowja.damiupos.util.ThemeColors.primary(this));
                ch.setPadding(dp(22), dp(8), dp(22), dp(4));
                ch.setOnClickListener(v -> startActivity(new android.content.Intent(this, ChatLogActivity.class)
                        .putExtra(ChatLogActivity.EXTRA_MODE, ChatLogActivity.MODE_ORDER)
                        .putExtra(ChatLogActivity.EXTRA_TRANSACTION_UUID, trxUuid)
                        .putExtra(ChatLogActivity.EXTRA_CUSTOMER_NAME, currentCustomer != null ? currentCustomer.getName() : "")));
                col.addView(ch);
            }
        }
        // Foto bukti transaksi (selesai / bayar / tertunda) bila ada; ketuk untuk layar penuh.
        android.widget.LinearLayout photos = new android.widget.LinearLayout(this);
        photos.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        int capColor = 0xFF616161;
        DebtDetailDialog.addPhoto(this, photos, str(t, "photo_url"), "📷 Bukti selesai", capColor);
        DebtDetailDialog.addPhoto(this, photos, str(t, "payment_proof_url"), "💳 Bukti bayar", capColor);
        DebtDetailDialog.addPhoto(this, photos, str(t, "tertunda_photo_url"), "⏸ Foto tertunda", capColor);
        if (photos.getChildCount() > 0) {
            android.widget.TextView ph = new android.widget.TextView(this);
            ph.setText("🖼️ Foto Bukti Transaksi");
            ph.setTextSize(15);
            ph.setPadding(dp(22), dp(12), dp(22), dp(4));
            col.addView(ph);
            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
            hs.setPadding(dp(22), dp(4), dp(22), dp(4));
            hs.addView(photos);
            col.addView(hs);
        }
        sv.addView(col);
        final long localId = transactionDao.getIdBySyncUuid(str(t, "uuid"));
        if (localId > 0 && !kembali) {
            android.widget.TextView ed = new android.widget.TextView(this);
            ed.setText("✏️ Ubah Transaksi →");
            ed.setTextSize(15);
            ed.setTextColor(com.crowja.damiupos.util.ThemeColors.primary(this));
            ed.setPadding(dp(22), dp(8), dp(22), dp(4));
            ed.setOnClickListener(v -> startActivity(new android.content.Intent(this, ReceiptActivity.class)
                    .putExtra(ReceiptActivity.EXTRA_TRANSACTION_ID, localId)
                    .putExtra(ReceiptActivity.EXTRA_OPEN_EDIT, true)));
            col.addView(ed);
        }
        // Pesanan yang TIDAK ada di HP ini (dibuat web / Agen AI / HP lain) dan belum selesai: ubah item lewat
        // server (sama dengan "✏️ Ubah Item" di Antrian Delivery → Perangkat Lain / Pesanan Terbuka).
        if (localId <= 0 && !kembali && !trxUuid.isEmpty() && ("PENDING".equals(st) || "TERTUNDA".equals(st))) {
            android.widget.TextView ed = new android.widget.TextView(this);
            ed.setText("✏️ Ubah Transaksi →");
            ed.setTextSize(15);
            ed.setTextColor(com.crowja.damiupos.util.ThemeColors.primary(this));
            ed.setPadding(dp(22), dp(8), dp(22), dp(4));
            final org.json.JSONObject trx = t;
            ed.setOnClickListener(v -> {
                if (DeliveryQueueActivity.hasFreeLines(trx.optJSONArray("lines"))) {
                    DeliveryQueueActivity.editItemsBlocked(this, "baris gratis / hadiah");
                    return;
                }
                DeliveryQueueActivity.showEditItemsDialog(this, trxUuid,
                        currentCustomer != null ? currentCustomer.getName() : "", slugQtyOfLines(trx), null);
            });
            col.addView(ed);
        }
        androidx.appcompat.app.AlertDialog.Builder b = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(kembali ? "Detail Galon Kembali" : "Detail Transaksi")
                .setView(sv)
                .setPositiveButton("Tutup", null);
        // Struk hanya untuk transaksi yang ADA di HP ini (transaksi HP lain tak tersimpan lokal).
        if (localId > 0 && !kembali) {
            b.setNeutralButton("Buka Struk", (d, w) -> startActivity(new android.content.Intent(this, ReceiptActivity.class)
                    .putExtra("transaction_id", localId)));
            Transaction lt = transactionDao.getById(localId);
            // Hanya bila masih ada yang belum dibayar saldo cashback/komisi — order lunas oleh saldo
            // jangan dilabeli HUTANG Rp 0 (laporan shift akan menghitungnya sebagai Hutang).
            if (lt != null && "JUAL".equals(lt.getType())
                    && DeliveryQueueActivity.saleDueFor(com.crowja.damiupos.db.DatabaseHelper.getInstance(this), lt) > 0
                    && !Transaction.PAY_HUTANG.equalsIgnoreCase(lt.getPaymentMethod() != null ? lt.getPaymentMethod().trim() : "")
                    && (lt.getCatatan() == null || !lt.getCatatan().contains(TransactionDao.CASH_BON_MARKER))) {
                b.setNegativeButton("Jadikan Hutang", (d, w) -> confirmMakeDebt(lt));
            }
        }
        b.show();
    }

    /**
     * "Jadikan Hutang": transaksi yang tercatat lunas ternyata uangnya belum diterima → ditulis ulang sebagai
     * CASH BON lewat jalur yang sama dengan Tandai Selesai (TransactionDao.applyDeliveryAdjustment): bayar Rp0,
     * metode HUTANG, penanda [CASH BON] + alasan; totalnya masuk hutang pelanggan & tersinkron ke server.
     */
    /** Buka foto/PDF bukti bayar di aplikasi bawaan (galeri/peramban/PDF viewer). */
    private void openProof(String url) {
        try {
            startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)));
        } catch (Exception e) {
            android.widget.Toast.makeText(this, "Tidak ada aplikasi untuk membuka bukti bayar", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    /** 📜 Jurnal Pesanan — tampilan bersama {@link com.crowja.damiupos.util.OrderJournal}. */
    private void showOrderJournal(String uuid) {
        com.crowja.damiupos.util.OrderJournal.show(this, uuid);
    }

    private void confirmMakeDebt(Transaction t) {
        // Hutangnya = bagian yang belum dibayar saldo cashback/komisi (cermin applyDeliveryAdjustment).
        final double owed = DeliveryQueueActivity.saleDueFor(com.crowja.damiupos.db.DatabaseHelper.getInstance(this), t);
        android.widget.EditText reason = new android.widget.EditText(this);
        reason.setHint("Alasan (mis. uang belum diterima)");
        reason.setText(TransactionDao.CASH_BON_REASON_UNPAID);
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(8), dp(22), 0);
        box.addView(reason);
        androidx.appcompat.app.AlertDialog dlg = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Jadikan Hutang?")
                .setMessage("Transaksi " + (t.getReceiptNo() != null ? t.getReceiptNo() : "") + " senilai "
                        + rupiah(owed) + " dicatat BELUM DIBAYAR dan ditambahkan ke hutang pelanggan.")
                .setView(box)
                .setPositiveButton("Jadikan Hutang", null)
                .setNegativeButton("Batal", null)
                .create();
        dlg.setOnShowListener(x -> dlg.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String why = reason.getText().toString().trim();
            if (why.isEmpty()) {
                reason.setError("Isi alasannya");
                return;
            }
            if (!why.equals(TransactionDao.CASH_BON_REASON_UNPAID) && !why.equals(TransactionDao.CASH_BON_REASON_AWAY)) {
                why = TransactionDao.CASH_BON_REASON_OTHER + " — " + why;
            }
            int ret = transactionDao.getReturnedGalonForSale(t.getCustomerId(), t.getTanggal());
            String by = new com.crowja.damiupos.db.SettingsDao(com.crowja.damiupos.db.DatabaseHelper.getInstance(this)).getCurrentUserName();
            transactionDao.applyDeliveryAdjustment(t.getId(), null, ret, Transaction.PAY_HUTANG, true, 0.0, why, by);
            com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
            dlg.dismiss();
            android.widget.Toast.makeText(this, "Transaksi dijadikan hutang " + rupiah(owed) + ".", android.widget.Toast.LENGTH_LONG).show();
            recreate();
        }));
        dlg.show();
    }

    /** Jumlah per slug produk (KAPITAL) dari baris "lines" transaksi server — prefill dialog Ubah Item. */
    private java.util.Map<String, Integer> slugQtyOfLines(org.json.JSONObject t) {
        java.util.Map<String, Integer> m = new java.util.HashMap<>();
        org.json.JSONArray lines = t.optJSONArray("lines");
        if (lines == null) return m;
        java.util.List<com.crowja.damiupos.model.Product> products =
                new com.crowja.damiupos.db.ProductDao(com.crowja.damiupos.db.DatabaseHelper.getInstance(this)).getAll();
        for (int i = 0; i < lines.length(); i++) {
            org.json.JSONObject l = lines.optJSONObject(i);
            if (l == null) continue;
            String pu = l.optString("product_uuid", ""), name = l.optString("name", "").trim();
            for (com.crowja.damiupos.model.Product p : products) {
                boolean hit = (!pu.isEmpty() && pu.equals(p.getUuid())) || (p.getName() != null && p.getName().trim().equalsIgnoreCase(name));
                if (!hit) continue;
                String slug = p.getSlug() != null && !p.getSlug().trim().isEmpty() ? p.getSlug().trim() : p.getName().trim();
                m.merge(slug.toUpperCase(java.util.Locale.US), (int) Math.round(l.optDouble("qty", 0)), Integer::sum);
                break;
            }
        }
        return m;
    }

    private static String statusLabel(String s) {
        if ("PENDING".equals(s)) return "🚚 Dalam antrean";
        if ("TERTUNDA".equals(s)) return "⏸ Ditunda";
        return "✅ Selesai";
    }

    private static String payLabel(String m) {
        if (m == null) return "";
        switch (m) {
            case "TUNAI": return "Tunai";
            case "QRIS": return "QRIS";
            case "TRANSFER": return "Transfer";
            case "HUTANG": return "Hutang";
            default: return "";
        }
    }

    private static String str(org.json.JSONObject o, String k) {
        String v = o.optString(k, "");
        return "null".equals(v) ? "" : v.trim();
    }

    private static String shortName(String n) {
        String nm = n == null ? "" : n.trim();
        if (nm.isEmpty()) return "Galon";
        return nm.length() <= 10 ? nm : nm.substring(0, 10).trim() + "…";
    }

    private static String productLabel(com.crowja.damiupos.model.Product p) {
        String slug = p.getSlug();
        return slug != null && !slug.trim().isEmpty() ? slug.trim() : shortName(p.getName());
    }

    private static int productColor(com.crowja.damiupos.model.Product p) {
        String c = p.getColor();
        if (c != null && !c.trim().isEmpty()) {
            try { return android.graphics.Color.parseColor(c.trim()); } catch (IllegalArgumentException ignored) {}
        }
        return com.crowja.damiupos.adapter.TransactionAdapter.paletteColor(p.getName());
    }

    /** Kapsul produk — cermin kapsul kartu Antrian Delivery (latar warna produk, teks kontras). */
    private TextView badge(String label, int bg) {
        TextView chip = new TextView(this);
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-2, -2);
        lp.setMarginEnd(dp(6));
        chip.setLayoutParams(lp);
        chip.setTextSize(11f);
        chip.setTypeface(chip.getTypeface(), android.graphics.Typeface.BOLD);
        chip.setPadding(dp(8), dp(3), dp(8), dp(3));
        chip.setMaxLines(1);
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setCornerRadius(dp(10));
        d.setColor(bg);
        chip.setBackground(d);
        chip.setText(label);
        double lum = (0.299 * android.graphics.Color.red(bg) + 0.587 * android.graphics.Color.green(bg)
                + 0.114 * android.graphics.Color.blue(bg)) / 255.0;
        chip.setTextColor(lum > 0.65 ? 0xFF1F2937 : 0xFFFFFFFF);
        return chip;
    }

    /** Foto rumah: file lokal kalau ada; kalau tidak (baris hasil sync dari perangkat lain) unduh
     *  dari {@code photoUrl} ke cache lalu tampilkan — meniru pola ExpenseDetailActivity. */
    private void loadPhoto(String path, String photoUrl) {
        if (path != null && !path.isEmpty()) {
            File f = new File(path);
            if (f.exists()) {
                try {
                    ivFoto.setImageBitmap(com.crowja.damiupos.util.BitmapUtils
                            .decodeSampled(path, 1024, 1024));
                    final String finalPath = path;
                    ivFoto.setOnClickListener(v -> showFullScreenPhoto(finalPath));
                    describePhoto(true);
                    return;
                } catch (Exception ignored) {}
            }
        }
        if (photoUrl != null && !photoUrl.isEmpty()) {
            loadPhotoFromUrl(photoUrl);
            return;
        }
        ivFoto.setImageResource(android.R.drawable.ic_menu_gallery);
        ivFoto.setOnClickListener(null);
        describePhoto(false);
    }

    /** Pembaca layar (tampilan baru): jangan menyebut foto yang tidak ada. */
    private void describePhoto(boolean loaded) {
        if (!newUi) return;
        ivFoto.setContentDescription(loaded ? "Foto pelanggan, ketuk untuk memperbesar" : "Belum ada foto pelanggan");
        if (!loaded) ivFoto.setClickable(false);
    }

    /** Unduh foto rumah dari server (baris sinkron tanpa file lokal) di background lalu tampilkan. */
    private void loadPhotoFromUrl(String url) {
        ivFoto.setImageResource(android.R.drawable.ic_menu_gallery);
        ivFoto.setOnClickListener(null);
        describePhoto(false);
        final String name = "cust_" + customerId + "_" + Integer.toHexString(url.hashCode()) + ".jpg";
        new Thread(() -> {
            final File f = com.crowja.damiupos.util.BitmapUtils.downloadToCache(
                    getApplicationContext(), url, name);
            final android.graphics.Bitmap b = f != null
                    ? com.crowja.damiupos.util.BitmapUtils.decodeSampled(f.getAbsolutePath(), 1024, 1024)
                    : null;
            // File ter-cache tapi gagal decode (rusak/format tak didukung) → BUANG supaya pembukaan
            // berikutnya mengunduh ulang, bukan macet di placeholder karena cache-hit file rusak.
            if (f != null && b == null) {
                f.delete();
                android.util.Log.w("DAMIU", "customer photo decode failed, cache cleared: " + url);
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || b == null) return;
                ivFoto.setImageBitmap(b);
                ivFoto.setOnClickListener(v -> showFullScreenPhoto(f.getAbsolutePath()));
                describePhoto(true);
            });
        }).start();
    }

    private void showFullScreenPhoto(String path) {
        android.graphics.Bitmap bmp = com.crowja.damiupos.util.BitmapUtils
                .decodeForScreen(this, path);
        if (bmp == null) {
            Toast.makeText(this, "Foto tidak dapat dimuat", Toast.LENGTH_SHORT).show();
            return;
        }
        android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setImageBitmap(bmp);
        iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        iv.setBackgroundColor(android.graphics.Color.BLACK);
        iv.setAdjustViewBounds(true);

        android.app.Dialog dialog = new android.app.Dialog(this,
                android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.setContentView(iv, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        iv.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    /** Unduh (cache lokal) + tampilkan satu thumbnail koleksi; ketuk → layar penuh. */
    private void loadLocationThumb(android.widget.ImageView iv, String url) {
        final String name = "custloc_" + customerId + "_" + Integer.toHexString(url.hashCode()) + ".jpg";
        new Thread(() -> {
            final File f = com.crowja.damiupos.util.BitmapUtils.downloadToCache(
                    getApplicationContext(), url, name);
            final android.graphics.Bitmap b = f != null
                    ? com.crowja.damiupos.util.BitmapUtils.decodeSampled(f.getAbsolutePath(), 300, 300)
                    : null;
            if (f != null && b == null) f.delete();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || b == null) return;
                iv.setImageBitmap(b);
                iv.setOnClickListener(v -> showFullScreenPhoto(f.getAbsolutePath()));
            });
        }).start();
    }

    /** Sumber foto satu lokasi: koleksi lokasi (URL / path lokal), cadangan foto rumah untuk lokasi utama. */
    private static java.util.List<String> locationPhotos(Customer.Location l, Customer primaryOwner) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (l.photos != null) {
            for (String p : l.photos) {
                if (p != null && !p.trim().isEmpty() && !"null".equalsIgnoreCase(p.trim())) out.add(p.trim());
            }
        }
        if (out.isEmpty() && l.photo != null && !l.photo.trim().isEmpty() && !"null".equalsIgnoreCase(l.photo.trim())) {
            out.add(l.photo.trim());
        }
        if (out.isEmpty() && primaryOwner != null) {
            String lp = primaryOwner.getPhotoPath();
            if (lp != null && !lp.isEmpty() && new File(lp).exists()) {
                out.add(lp);
            } else if (primaryOwner.getPhotoUrl() != null && primaryOwner.getPhotoUrl().startsWith("http")) {
                out.add(primaryOwner.getPhotoUrl());
            }
        }
        return out;
    }

    /** Isi strip thumbnail satu baris lokasi; "📷 Belum ada foto" bila kosong. */
    private void bindLocationThumbs(android.widget.LinearLayout strip, java.util.List<String> photos) {
        if (strip == null) return;
        strip.removeAllViews();
        if (photos.isEmpty()) {
            TextView none = new TextView(this);
            none.setText("📷 Belum ada foto");
            none.setTextSize(11f);
            none.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.text_secondary));
            strip.addView(none);
            return;
        }
        int size = dp(64);
        for (String src : photos) {
            android.widget.ImageView iv = new android.widget.ImageView(this);
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(size, size);
            lp.setMargins(0, 0, dp(6), 0);
            iv.setLayoutParams(lp);
            iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            iv.setImageResource(android.R.drawable.ic_menu_gallery);
            iv.setBackgroundColor(0xFFECECEC);
            iv.setContentDescription("Foto lokasi");
            strip.addView(iv);
            if (src.startsWith("http")) {
                loadLocationThumb(iv, src);
            } else if (new File(src).exists()) {
                android.graphics.Bitmap b = com.crowja.damiupos.util.BitmapUtils.decodeSampled(src, 300, 300);
                if (b != null) iv.setImageBitmap(b);
                iv.setOnClickListener(v -> showFullScreenPhoto(src));
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void loadMap(Customer customer) {
        // Multi-koordinat: susun daftar lokasi bernama (fallback ke koordinat legacy bila belum ada),
        // buang (0,0) = belum diisi. Tanpa koordinat sama sekali → sembunyikan kartu.
        java.util.List<Customer.Location> locs = new java.util.ArrayList<>();
        if (customer.getLocations() != null) {
            for (Customer.Location l : customer.getLocations()) {
                if (l != null && (l.lat != 0 || l.lng != 0)) locs.add(l);
            }
        }
        if (locs.isEmpty() && (customer.getLatitude() != 0 || customer.getLongitude() != 0)) {
            locs.add(new Customer.Location(Customer.DEFAULT_LOCATION_NAME,
                    customer.getLatitude(), customer.getLongitude(), customer.isWajibOngkir()));
        }
        locationCount = locs.size();
        anyOngkir = false;
        for (Customer.Location l : locs) anyOngkir |= l.chargesOngkir();
        if (newUi) {
            findViewById(R.id.boxNoLocation).setVisibility(locs.isEmpty() && !isUmum(customer) ? View.VISIBLE : View.GONE);
            if (locs.isEmpty()) {
                android.widget.LinearLayout strip = findViewById(R.id.llHousePhotos);
                bindLocationThumbs(strip, locationPhotos(new Customer.Location(), customer));
                readable(strip);
            }
        }
        if (locs.isEmpty()) {
            cardMap.setVisibility(View.GONE);
            return;
        }
        cardMap.setVisibility(View.VISIBLE);

        // Judul "Lokasi Pelanggan (N)" bila lebih dari satu.
        TextView title = findViewById(R.id.tvLocationTitle);
        if (title != null) {
            title.setText(locs.size() > 1 ? "Lokasi Pelanggan (" + locs.size() + ")" : "Lokasi Pelanggan");
        }

        // Tombol Navigasi di header → lokasi UTAMA (entri pertama).
        Customer.Location primary = locs.get(0);
        if (newUi) {
            ((TextView) findViewById(R.id.btnNavigate)).setText(locs.size() > 1 && primary.name != null && !primary.name.isEmpty()
                    ? "Navigasi ke " + primary.name : "Navigasi");
        }
        findViewById(R.id.btnNavigate).setOnClickListener(v ->
                navigateTo(customer.getName(), primary.name, primary.lat, primary.lng));

        // Daftar per-lokasi: nama + badge ★Utama / 🚚 Wajib Ongkir + tombol Navigasi ke titik itu.
        android.widget.LinearLayout list = findViewById(R.id.locationsList);
        list.removeAllViews();
        // Daftar SELALU tampil: tiap lokasi membawa pratinjau fotonya (dulu daftar disembunyikan untuk
        // pelanggan satu lokasi tanpa Wajib Ongkir → foto lokasinya tak bisa dilihat sama sekali).
        {
            android.view.LayoutInflater inf = getLayoutInflater();
            for (int i = 0; i < locs.size(); i++) {
                Customer.Location l = locs.get(i);
                View row = inf.inflate(R.layout.item_customer_location_detail, list, false);
                TextView nm = row.findViewById(R.id.tvLocName);
                TextView utama = row.findViewById(R.id.tvLocUtama);
                TextView wajib = row.findViewById(R.id.tvLocWajib);
                // Titik berwarna = warna pin lokasi ini di peta (urutan sama → warna sama).
                String locName = l.name != null && !l.name.isEmpty() ? l.name : Customer.DEFAULT_LOCATION_NAME;
                android.text.SpannableString sp = new android.text.SpannableString("● " + locName);
                sp.setSpan(new android.text.style.ForegroundColorSpan(locationColor(i)), 0, 1,
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sp.setSpan(new android.text.style.RelativeSizeSpan(1.3f), 0, 1,
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                nm.setText(sp);
                utama.setVisibility(i == 0 && locs.size() > 1 ? View.VISIBLE : View.GONE);
                // Badge ongkir tiap lokasi: tarif per galon / Wajib Ongkir (tarif belum diisi) / Gratis Ongkir -- dari TARIF lokasi
                // (Customer.Location.ongkirBadgeText), bukan hanya flag lama yang tak lagi dikirim server.
                wajib.setVisibility(View.VISIBLE);
                wajib.setText(l.ongkirBadgeText());
                if (l.chargesOngkir()) {
                    wajib.setBackgroundResource(R.drawable.bg_badge_wajib);
                    wajib.setTextColor(0xFFB45309);
                } else {
                    wajib.setBackgroundResource(R.drawable.bg_badge_utama);
                    wajib.setTextColor(0xFF2E7D32);
                }
                row.findViewById(R.id.btnLocNav).setOnClickListener(v ->
                        navigateTo(customer.getName(), l.name, l.lat, l.lng));
                // Pratinjau foto lokasi langsung di baris (thumbnail, ketuk = layar penuh). Lokasi UTAMA
                // tanpa foto lokasi memakai foto rumah pelanggan — sama dengan Preview antrean.
                bindLocationThumbs(row.findViewById(R.id.llLocThumbs), locationPhotos(l, i == 0 ? customer : null));
                // Satu lokasi: tombol Navigasi besar di atas sudah menuju titik yang sama.
                if (newUi && locs.size() == 1) row.findViewById(R.id.btnLocNav).setVisibility(View.GONE);
                // Teksnya lebih besar: badge disusun ke bawah supaya tak terjepit di layar sempit.
                if (newUi) ((android.widget.LinearLayout) utama.getParent()).setOrientation(android.widget.LinearLayout.VERTICAL);
                list.addView(readable(row));
            }
        }

        if (mapLoaded || (newUi && !secOpen[CustomerDetailSections.LOKASI])) return;
        mapLoaded = true;

        WebSettings ws = webMap.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        // UA pengenal aplikasi supaya penyedia tile tidak memblokir request.
        ws.setUserAgentString(MapTiles.userAgent());
        webMap.setOnClickListener(v -> findViewById(R.id.btnNavigate).performClick());

        // Marker semua lokasi — pin tetes berwarna per lokasi (warna sama dengan titik di daftar) + popup nama
        // (+ ongkir).
        StringBuilder markers = new StringBuilder();
        StringBuilder pts = new StringBuilder();
        for (int i = 0; i < locs.size(); i++) {
            Customer.Location l = locs.get(i);
            String label = (l.name != null && !l.name.isEmpty() ? l.name : Customer.DEFAULT_LOCATION_NAME)
                    + (l.chargesOngkir() ? " " + l.ongkirBadgeText() : "");
            String hex = String.format("#%06X", 0xFFFFFF & locationColor(i));
            markers.append("L.marker([").append(l.lat).append(',').append(l.lng)
                    .append("],{icon:pin('").append(hex).append("')}).addTo(map).bindPopup('")
                    .append(jsEscape(label)).append("');");
            if (pts.length() > 0) pts.append(',');
            pts.append('[').append(l.lat).append(',').append(l.lng).append(']');
        }
        // SEMUA lokasi dalam satu bingkai. fit() diulang setelah WebView benar-benar berukuran
        // (invalidateSize): fitBounds yang jalan saat peta masih 0 px menghasilkan zoom salah sehingga
        // hanya satu pin yang tampak (laporan 2026-10-28, pelanggan 2 lokasi).
        String view = "var PTS=[" + pts + "];"
                + "function fit(){map.invalidateSize();"
                + "if(PTS.length>1){map.fitBounds(PTS,{paddingTopLeft:[28,48],paddingBottomRight:[28,22],maxZoom:17});}"
                + "else{map.setView(PTS[0],16);}}"
                + "fit();window.addEventListener('load',fit);window.addEventListener('resize',fit);"
                + "[150,400,1000].forEach(function(t){setTimeout(fit,t);});";

        String html = "<!DOCTYPE html><html><head>"
                + "<meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1.0, user-scalable=no'>"
                + "<link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css' />"
                + "<script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>"
                + "<style>html,body,#map{height:100%;margin:0;padding:0;}"
                + ".leaflet-control-attribution{font-size:9px;}</style>"
                + "</head><body><div id='map'></div>"
                + "<script>"
                + "var map = L.map('map', {zoomControl:false, dragging:false,"
                + " scrollWheelZoom:false, doubleClickZoom:false, touchZoom:false, boxZoom:false, keyboard:false});"
                + "L.tileLayer('" + MapTiles.LEAFLET_URL + "', {subdomains:'" + MapTiles.SUBDOMAINS
                + "', maxZoom:19, attribution:'" + MapTiles.ATTRIBUTION + "'}).addTo(map);"
                + "function pin(c){return L.divIcon({className:'',iconSize:[28,38],iconAnchor:[14,38],popupAnchor:[0,-34],"
                + "html:'<svg width=\"28\" height=\"38\" viewBox=\"0 0 28 38\"><path d=\"M14 1C6.8 1 1 6.8 1 14c0 9.6 13 23 13 23s13-13.4 13-23C27 6.8 21.2 1 14 1z\" "
                + "fill=\"'+c+'\" stroke=\"#fff\" stroke-width=\"2\"/><circle cx=\"14\" cy=\"14\" r=\"5\" fill=\"#fff\"/></svg>'});}"
                + markers
                + view
                + "</script></body></html>";
        webMap.setWebViewClient(new android.webkit.WebViewClient() {
            @Override
            public void onPageFinished(android.webkit.WebView view, String url) {
                if (liveDev == null) {
                    liveDev = new LiveDeviceOverlay(CustomerDetailActivity.this, webMap);
                }
                liveDev.start();
            }
        });
        webMap.loadDataWithBaseURL("https://unpkg.com", html, "text/html", "utf-8", null);
    }

    /** Buka aplikasi peta untuk navigasi ke satu koordinat (label = nama pelanggan + nama lokasi). */
    private void navigateTo(String custName, String locName, double lat, double lng) {
        try {
            String label = custName + (locName != null && !locName.isEmpty() ? " - " + locName : "");
            Uri geo = Uri.parse("geo:" + lat + "," + lng + "?q=" + lat + "," + lng
                    + "(" + Uri.encode(label) + ")");
            startActivity(new Intent(Intent.ACTION_VIEW, geo));
        } catch (Exception e) {
            Toast.makeText(this, "Aplikasi peta tidak tersedia", Toast.LENGTH_SHORT).show();
        }
    }

    /** Palet pin lokasi (urutan lokasi → warna); dipakai pin peta DAN titik di daftar lokasi. Semua ≥ 3:1
     *  terhadap latar putih (syarat kontras elemen grafis). */
    private static final int[] LOCATION_COLORS = {
            0xFFE53935, 0xFF1E88E5, 0xFF43A047, 0xFFE65100, 0xFF8E24AA,
            0xFF00838F, 0xFF6D4C41, 0xFFD81B60, 0xFF3949AB, 0xFF558B2F};

    private static int locationColor(int index) {
        return LOCATION_COLORS[index % LOCATION_COLORS.length];
    }

    /** Escape aman untuk string literal JavaScript (petik + backslash). */
    private static String jsEscape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("'", "\\'");
    }

    private void openWhatsApp() {
        Customer customer = customerDao.getById(customerId);
        if (customer == null) return;

        String phone = customer.getPhone();
        if (phone == null || phone.trim().isEmpty()) {
            Toast.makeText(this, R.string.no_telepon_kosong, Toast.LENGTH_SHORT).show();
            return;
        }

        // Format phone number: remove leading 0, add 62
        phone = phone.trim().replaceAll("[^0-9]", "");
        if (phone.startsWith("0")) {
            phone = "62" + phone.substring(1);
        } else if (!phone.startsWith("62")) {
            phone = "62" + phone;
        }

        final Uri chat = Uri.parse("https://wa.me/" + phone);
        // HP dengan dua WhatsApp (WhatsApp + Business) → staf memilih dulu ("Buka dengan").
        com.crowja.damiupos.wa.WaAppPicker.pick(this, pkg -> {
            try {
                com.crowja.damiupos.wa.WaAppPicker.startTargeted(this,
                        new Intent(Intent.ACTION_VIEW, chat), pkg);
                // Tercatat sebagai follow-up (sama seperti tombol "Follow Up WA" di daftar/peta Follow
                // Up) — supaya "kapan terakhir di-follow-up" di web ikut ter-update walau staf chat
                // langsung dari sini, bukan dari menu Follow Up. Lihat WhatsAppFollowUp.
                customerDao.markFollowedUp(customerId);
            } catch (Exception e) {
                Toast.makeText(this, R.string.wa_tidak_tersedia, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmDelete() {
        if (!customerDao.idsWithUnsentRows(java.util.Collections.singleton(customerId)).isEmpty()) {
            com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
            new AlertDialog.Builder(this)
                    .setTitle("Pelanggan belum bisa dihapus")
                    .setMessage("Masih ada transaksi atau catatan saldo pelanggan ini yang belum terkirim ke server. "
                            + "Kalau dihapus sekarang, catatannya hilang. Sinkron sedang dijalankan; coba lagi sebentar "
                            + "saat HP tersambung internet.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.konfirmasi_hapus)
                .setMessage(R.string.yakin_hapus_pelanggan)
                .setPositiveButton(R.string.hapus, (dialog, which) -> {
                    customerDao.delete(customerId);
                    Toast.makeText(this, "Pelanggan dihapus", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton(R.string.batal, null)
                .show();
    }

    @Override
    protected void onDestroy() {
        if (liveDev != null) liveDev.stop();
        super.onDestroy();
    }

}
