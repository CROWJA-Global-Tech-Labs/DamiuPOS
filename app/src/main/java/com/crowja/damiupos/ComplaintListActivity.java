package com.crowja.damiupos;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.db.TransactionDao;
import com.crowja.damiupos.model.Transaction;
import com.crowja.damiupos.model.TransactionItem;
import com.crowja.damiupos.util.IssueCardLogic;
import com.crowja.damiupos.util.SejalurPlanLogic;
import com.crowja.damiupos.util.Ts;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ⚠️ Menu MASALAH: semua masalah order untuk perangkat ini — komplain pelanggan, masalah dari Agen AI (eskalasi pada
 * pesanan, masalah uang), dan laporan agen ke grup staf ("🤝 [DIJANJIKAN KE TIM]", koreksi galon, pembayaran, …).
 * Komplain & masalah pesanan dihalaman PER HARI (hari komplain, waktu lokal); janji ke tim yang belum selesai selalu
 * di atas. Komplain AKTIF = pesanan dikomplain yang BELUM diselesaikan (PENDING/Tertunda); SELESAI = pesanannya sudah
 * diselesaikan. Jumlah aktif = badge menu Masalah ({@link TransactionDao#countActiveComplaints}).
 *
 * <p>Tiap kartu: 🧾 Preview pesanan, ➕ Tambah ke rit berjalan, 🛣️ Kirim Sejalur ke order ini, 💬 Chat WA (aplikasi
 * WhatsApp). Ketuk kartu → log komplain (bisa dibalas). Kartu janji ke tim: akun WA, pelanggan, alasan, pesanan terkait,
 * ringkasan otomatis, ✅ Tandai Selesai.</p>
 */
public class ComplaintListActivity extends AppCompatActivity {

    /** Tampilan baru per HP, bawaan mati; dinyalakan dari menu titik tiga. Mati = layar lama apa adanya. */
    public static final String K_NEW_ISSUE_UI = "issue_list_new_ui";
    private boolean newUi;

    private static final int C_TEXT = 0xFF212121;
    private static final int C_MUTED = 0xFF616161;
    private static final int C_RED = 0xFFB71C1C;
    private static final int C_GREEN = 0xFF1B5E20;
    private static final int C_BLUE = 0xFF1565C0;

    private TransactionDao dao;
    private LinearLayout box;
    private TextView summary;
    private TextView dayLabel;
    private TextView otherDays;
    private View btnOlder;
    private View btnNewer;
    private final NumberFormat nf = NumberFormat.getInstance(new Locale("id", "ID"));

    /** Pencarian (nama / struk / produk / telepon / perangkat). Terisi = daftar datar semua hari, tanpa pager. */
    private String query = "";
    /** Lihat masalah SEMUA perangkat cabang (data server), bukan hanya perangkat ini — terbuka untuk semua staf. */
    private boolean isAdmin;
    private boolean remoteMode;
    private boolean remoteLoading;
    /** Galat terakhir muat "Semua perangkat" (null = sukses); ditampilkan permanen, bukan daftar kosong. */
    private String remoteError;
    private MaterialButton btnLocal;
    private MaterialButton btnRemote;
    private final List<Transaction> remoteAll = new ArrayList<>();
    /** Baris dari server: uuid transaksi, uuid pelanggan, nama perangkat pemegang (kunci = identitas objek). */
    private final java.util.IdentityHashMap<Transaction, String[]> remoteMeta = new java.util.IdentityHashMap<>();
    /** uuid transaksi → ringkasan masalah terbuka (eskalasi AI / masalah uang) dari server. */
    private final Map<String, String> remoteNotes = new java.util.HashMap<>();
    private final Map<String, Integer> slugColors = new java.util.HashMap<>();
    /** uuid transaksi yang pelanggannya SUDAH order lagi hari ini (jawaban server); orderedKnown = jawaban sudah ada. */
    private final java.util.Set<String> orderedToday = new java.util.HashSet<>();
    private boolean orderedKnown;
    private boolean orderedLoading;
    private MaterialButton btnClear;
    /** Komplain SELESAI yang dibuka manual (kunci = uuid transaksi); yang selesai default diringkas. */
    private final java.util.Set<String> expanded = new java.util.HashSet<>();

    /** Hari (yyyy-MM-dd lokal) → komplain hari itu; hari terbaru lebih dulu. */
    private final LinkedHashMap<String, List<Transaction>> byDay = new LinkedHashMap<>();
    private List<String> days = new ArrayList<>();
    private String currentDay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("⚠️ Masalah");
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        dao = new TransactionDao(DatabaseHelper.getInstance(this));
        newUi = "1".equals(new SettingsDao(DatabaseHelper.getInstance(this)).get(K_NEW_ISSUE_UI, "0"));
        if (newUi) {
            buildNew();
            return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF5F5F5);

        summary = new TextView(this);
        summary.setTextSize(14f);
        summary.setTypeface(null, Typeface.BOLD);
        summary.setPadding(dp(16), dp(10), dp(16), dp(2));
        root.addView(withMenuButton(summary));

        com.crowja.damiupos.model.User me = new com.crowja.damiupos.db.UserDao(DatabaseHelper.getInstance(this))
                .getById(new SettingsDao(DatabaseHelper.getInstance(this)).getCurrentUserId());
        isAdmin = me != null && me.isAdmin();
        // Semua staf: lihat, cek & selesaikan masalah SEMUA perangkat (server). Bersihkan massal tetap khusus Admin.
        if (me != null) {
            LinearLayout scope = new LinearLayout(this);
            scope.setOrientation(LinearLayout.HORIZONTAL);
            scope.setPadding(dp(12), dp(2), dp(12), dp(2));
            btnLocal = smallButton("📱 Perangkat ini");
            btnRemote = smallButton("🌐 Semua perangkat");
            btnClear = smallButton("🧹 Bersihkan");
            btnClear.setTextColor(C_RED);
            for (MaterialButton b : new MaterialButton[]{btnLocal, btnRemote, btnClear}) {   // satu baris: teks dua baris terpotong
                b.setTextSize(12f);
                b.setPadding(dp(2), 0, dp(2), 0);
                b.setMaxLines(1);
            }
            scope.addView(btnLocal, new LinearLayout.LayoutParams(0, -2, 1f));
            scope.addView(btnRemote, new LinearLayout.LayoutParams(0, -2, 1f));
            scope.addView(btnClear, new LinearLayout.LayoutParams(0, -2, 1f));
            btnClear.setOnClickListener(v -> chooseClear());
            if (!isAdmin) btnClear.setVisibility(View.GONE);
            root.addView(scope);
            btnLocal.setOnClickListener(v -> setRemote(false));
            btnRemote.setOnClickListener(v -> setRemote(true));
            styleScope();
            // Bawaan Admin/SPV/Marketing: semua perangkat. Staf lain mulai dari pesanan HP ini (tombol rit & sejalur ada di sana).
            if (IssueReminder.hasBranchRole(me)) root.post(() -> setRemote(true));
        }

        if (IssueDutyActivity.needed(this)) {
            MaterialButton mine = smallButton("📋 Bereskan masalahku satu per satu");
            mine.setOnClickListener(v -> startActivity(new Intent(this, IssueDutyActivity.class)));
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, -2);
            mlp.setMargins(dp(12), dp(2), dp(12), dp(2));
            root.addView(mine, mlp);
        }

        LinearLayout kinds = new LinearLayout(this);
        kinds.setOrientation(LinearLayout.HORIZONTAL);
        kinds.setPadding(dp(12), dp(2), dp(12), dp(2));
        final String[] kindNames = {"Semua", "😠 Komplain", "⚠️ Masalah", "🤝 Janji Tim"};
        final MaterialButton[] kindBtns = new MaterialButton[kindNames.length];
        for (int i = 0; i < kindNames.length; i++) {
            final int k = i;
            kindBtns[i] = smallButton(kindNames[i]);
            kindBtns[i].setTextSize(12f);
            kindBtns[i].setPadding(dp(2), 0, dp(2), 0);
            kindBtns[i].setMaxLines(1);
            kindBtns[i].setOnClickListener(v -> {
                kindFilter = k;
                currentDay = null;
                for (int j = 0; j < kindBtns.length; j++) kindBtns[j].setBackgroundTintList(android.content.res.ColorStateList.valueOf(j == k ? 0xFFBBDEFB : 0x00FFFFFF));
                load();
                render();
            });
            kinds.addView(kindBtns[i], new LinearLayout.LayoutParams(0, -2, 1f));
        }
        kindBtns[0].setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFBBDEFB));
        root.addView(kinds);

        final EditText et = new EditText(this);
        et.setHint("🔎 Cari nama / struk / produk / telepon…");
        et.setSingleLine(true);
        et.setTextColor(C_TEXT);
        et.setHintTextColor(C_MUTED);
        et.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
        elp.setMargins(dp(12), dp(4), dp(12), dp(4));
        et.setLayoutParams(elp);
        android.graphics.drawable.GradientDrawable ebg = new android.graphics.drawable.GradientDrawable();
        ebg.setColor(0xFFFFFFFF);
        ebg.setCornerRadius(dp(10));
        ebg.setStroke(dp(1), 0xFFBDBDBD);
        et.setBackground(ebg);
        et.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                query = s.toString().trim().toLowerCase(Locale.ROOT);
                load();
                render();
            }
        });
        root.addView(et);

        otherDays = new TextView(this);
        otherDays.setTextSize(13f);
        otherDays.setTextColor(C_RED);
        otherDays.setTypeface(null, Typeface.BOLD);
        otherDays.setPadding(dp(16), dp(2), dp(16), dp(4));
        otherDays.setVisibility(View.GONE);
        root.addView(otherDays);

        // Pager hari: ◀ lebih lama · tanggal · lebih baru ▶
        LinearLayout pager = new LinearLayout(this);
        pager.setOrientation(LinearLayout.HORIZONTAL);
        pager.setGravity(Gravity.CENTER_VERTICAL);
        pager.setPadding(dp(8), dp(4), dp(8), dp(4));
        btnOlder = smallButton("◀");
        btnNewer = smallButton("▶");
        dayLabel = new TextView(this);
        dayLabel.setGravity(Gravity.CENTER);
        dayLabel.setTextColor(C_TEXT);
        dayLabel.setTextSize(15f);
        dayLabel.setTypeface(null, Typeface.BOLD);
        pager.addView(btnOlder, new LinearLayout.LayoutParams(dp(56), -2));
        pager.addView(dayLabel, new LinearLayout.LayoutParams(0, -2, 1f));
        pager.addView(btnNewer, new LinearLayout.LayoutParams(dp(56), -2));
        root.addView(pager);
        btnOlder.setOnClickListener(v -> step(+1));
        btnNewer.setOnClickListener(v -> step(-1));

        ScrollView sv = new ScrollView(this);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(4), dp(12), dp(16));
        sv.addView(box);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        com.crowja.damiupos.util.SirenPlayer.stop();   // layar komplain dibuka = sirine sudah ditanggapi
        load();
        render();
        IssueReminder.refreshAsync(this, true, () -> runOnUiThread(() -> {   // eskalasi AI terbaru dari server
            if (isFinishing() || isDestroyed()) return;
            load();
            render();
        }));
        if (remoteMode) loadRemote();
        fetchOrderedToday();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private MaterialButton smallButton(String text) {
        MaterialButton b = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(C_BLUE);
        b.setInsetTop(0);
        b.setInsetBottom(0);
        return b;
    }

    // ------------------------------------------------------------------ tampilan baru

    private static final int MENU_NEW_UI = 1;
    private static final int MENU_CLEAR = 2;
    private static final String[] KIND_LABELS = {"Semua", "Komplain", "Masalah", "Janji tim"};
    private final MaterialButton[] kindButtons = new MaterialButton[KIND_LABELS.length];
    /** Jumlah aktif per jenis (indeks = kindFilter), dihitung lepas dari saringan yang sedang dipakai. */
    private final int[] kindOpen = new int[KIND_LABELS.length];
    private EditText search;
    private boolean toolsOpen;
    /** Jumlah belum selesai di daftar yang sedang tampil (untuk subjudul). */
    private int openCount;

    @Override
    public boolean onCreateOptionsMenu(android.view.Menu menu) {
        if (!newUi) return false;
        if (isAdmin) menu.add(0, MENU_CLEAR, 0, "Bersihkan komplain aktif");
        menu.add(0, MENU_NEW_UI, 1, "Kembali ke tampilan lama");
        return true;
    }

    /** Layar lama tak punya bilah judul: titik tiga dititipkan di kanan baris ringkasan, tanpa mengubah tingginya. */
    private View withMenuButton(View line) {
        TextView dots = new TextView(this);
        dots.setText("⋮");
        dots.setContentDescription("Menu lainnya");
        dots.setTextSize(20f);
        dots.setTypeface(null, Typeface.BOLD);
        dots.setTextColor(C_MUTED);
        dots.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        dots.setPadding(0, 0, dp(6), 0);   // masuk di jarak tepi kanan teks, jadi lebar teksnya tidak berkurang
        dots.setIncludeFontPadding(false);
        dots.setOnClickListener(v -> {
            android.widget.PopupMenu m = new android.widget.PopupMenu(this, v);
            m.getMenu().add(0, MENU_NEW_UI, 0, "Coba tampilan baru");
            m.setOnMenuItemClickListener(this::onOptionsItemSelected);
            m.show();
        });
        android.widget.FrameLayout row = new android.widget.FrameLayout(this);
        row.addView(line, new android.widget.FrameLayout.LayoutParams(-1, -2));
        row.addView(dots, new android.widget.FrameLayout.LayoutParams(dp(48), -1, Gravity.END));
        return row;
    }

    @Override
    public boolean onOptionsItemSelected(android.view.MenuItem item) {
        if (item.getItemId() == MENU_NEW_UI) {
            new SettingsDao(DatabaseHelper.getInstance(this)).set(K_NEW_ISSUE_UI, newUi ? "0" : "1");
            recreate();
            return true;
        }
        if (item.getItemId() == MENU_CLEAR) {
            chooseClear();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void buildNew() {
        setContentView(R.layout.activity_issues_new);
        setSupportActionBar(findViewById(R.id.toolbar));
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Masalah");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        summary = findViewById(R.id.tvIssueSummary);
        otherDays = findViewById(R.id.tvIssueOtherDays);
        dayLabel = findViewById(R.id.tvIssueDay);
        box = findViewById(R.id.boxIssues);

        com.crowja.damiupos.model.User me = new com.crowja.damiupos.db.UserDao(DatabaseHelper.getInstance(this))
                .getById(new SettingsDao(DatabaseHelper.getInstance(this)).getCurrentUserId());
        isAdmin = me != null && me.isAdmin();

        int[] kinds = {0, R.id.btnKind1, R.id.btnKind2, R.id.btnKind3};
        for (int i = 1; i < kinds.length; i++) {
            final int k = i;
            kindButtons[i] = findViewById(kinds[i]);
            kindButtons[i].setOnClickListener(v -> {
                kindFilter = kindFilter == k ? 0 : k;
                currentDay = null;
                load();
                render();
            });
        }
        btnOlder = new View(this);   // tampilan baru memilih hari lewat lembar, bukan tombol langkah
        btnNewer = new View(this);
        findViewById(R.id.btnIssueDay).setOnClickListener(v -> chooseDay());
        View scope = findViewById(R.id.btnIssueScope);
        scope.setVisibility(me != null ? View.VISIBLE : View.GONE);
        scope.setOnClickListener(v -> {
            List<SheetRow> rows = new ArrayList<>();
            rows.add(new SheetRow(R.drawable.gj_ic_phone, true, "HP ini", "Masalah dari pesanan di HP ini", () -> setRemote(false)).on(!remoteMode));
            rows.add(new SheetRow(R.drawable.gj_ic_group, true, "Semua HP", "Masalah dari semua staf", () -> setRemote(true)).on(remoteMode));
            showSheet("Masalah milik siapa?", rows);
        });
        if (me != null && IssueReminder.hasBranchRole(me)) box.post(() -> setRemote(true));   // bawaan sama dengan tampilan lama

        search = findViewById(R.id.etIssueSearch);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                String q = s.toString().trim().toLowerCase(Locale.ROOT);
                if (q.equals(query)) return;
                query = q;
                load();
                render();
            }
        });
        findViewById(R.id.btnIssueTools).setOnClickListener(v -> {
            toolsOpen = !toolsOpen;
            if (!toolsOpen) {
                android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
            }
            updateNewHeader();
        });
        findViewById(R.id.btnIssueFilterClear).setOnClickListener(v -> {
            kindFilter = 0;
            query = "";
            currentDay = null;
            search.setText("");
            load();
            render();
        });
        View mine = findViewById(R.id.btnIssueMine);
        if (IssueDutyActivity.needed(this)) mine.setVisibility(View.VISIBLE);
        mine.setOnClickListener(v -> startActivity(new Intent(this, IssueDutyActivity.class)));
    }

    private void chooseDay() {
        List<SheetRow> rows = new ArrayList<>();
        for (String d : days) {
            int act = 0;
            for (Transaction t : byDay.get(d)) if (isActive(t)) act++;
            rows.add(new SheetRow(R.drawable.gj_ic_calendar, true, d.length() < 10 ? "Tanpa tanggal" : dayText(d),
                    byDay.get(d).size() + " masalah" + (act > 0 ? ", " + act + " aktif" : ", semua selesai"), () -> {
                currentDay = d;
                load();   // harinya bisa sudah hilang bila data dimuat ulang selagi lembar terbuka
                render();
            }).on(d.equals(currentDay)));
        }
        showSheet("Pilih hari", rows);
    }

    private void countKinds(List<Transaction> all) {
        int complaints = 0;
        int issues = 0;
        for (Transaction t : all) {
            if (isComplaintOrder(t) && TransactionDao.isComplaintActive(t)) complaints++;
            String note = remoteMode ? remoteNotes.get(uuidOf(t)) : t.getProblemNote();
            if (note != null && !note.isEmpty()) issues++;
        }
        int promises = 0;
        for (org.json.JSONObject o : IssueReminder.staffEscalations(new SettingsDao(DatabaseHelper.getInstance(this)))) {
            if ((remoteMode || IssueReminder.isEscalationForThisDevice(o)) && IssueReminder.isEscalationOpen(o)) promises++;
        }
        kindOpen[1] = complaints;
        kindOpen[2] = issues;
        kindOpen[KIND_JANJI] = promises;
    }

    private int color(int res) {
        return androidx.core.content.ContextCompat.getColor(this, res);
    }

    private void updateNewHeader() {
        boolean otherDay = query.isEmpty() && currentDay != null && days.indexOf(currentDay) > 0;
        String filters = IssueCardLogic.filters(query, otherDay ? dayText(currentDay) : null);
        ((TextView) findViewById(R.id.tvIssueFilter)).setText(filters);
        findViewById(R.id.rowIssueFilter).setVisibility(filters.isEmpty() ? View.GONE : View.VISIBLE);
        ((TextView) findViewById(R.id.btnIssueTools)).setText(toolsOpen ? "Tutup" : "Cari");
        ((MaterialButton) findViewById(R.id.btnIssueTools)).setIconResource(toolsOpen ? 0 : R.drawable.gj_ic_search);
        findViewById(R.id.boxIssueTools).setVisibility(toolsOpen ? View.VISIBLE : View.GONE);
        String[] names = {"", "Komplain", "Masalah", "Janji"};
        boolean unknown = remoteMode && remoteAll.isEmpty() && (remoteLoading || remoteError != null);   // "0" jangan dikira aman
        android.content.res.Configuration cf = getResources().getConfiguration();
        boolean narrow = cf.screenWidthDp / cf.fontScale < 345;
        for (int i = 1; i < kindButtons.length; i++) {
            boolean on = kindFilter == i;
            int strong = color(i == 1 ? R.color.gj_danger_text : i == 2 ? R.color.gj_warning_text : R.color.gj_purple_glyph);
            int soft = color(i == 1 ? R.color.gj_danger_bg : i == 2 ? R.color.gj_warning_bg : R.color.gj_purple_tint);
            kindButtons[i].setText(unknown && i != KIND_JANJI ? names[i] : names[i] + " " + kindOpen[i]);
            if (narrow) kindButtons[i].setIcon(null);   // jumlahnya lebih penting daripada ikonnya
            kindButtons[i].setSelected(on);
            kindButtons[i].setBackgroundTintList(tint(on ? strong : soft));
            kindButtons[i].setTextColor(on ? color(R.color.white) : strong);
            kindButtons[i].setIconTint(tint(on ? color(R.color.white) : strong));
        }
        TextView scope = findViewById(R.id.btnIssueScope);
        scope.setText(remoteMode ? "Semua HP" : "HP ini");
        scope.setContentDescription("Masalah milik: " + scope.getText() + ". Ketuk untuk mengganti");
        TextView pick = findViewById(R.id.btnIssueDay);
        pick.setText(currentDay == null || !query.isEmpty() ? "Semua hari" : currentDay.length() < 10 ? "Tanpa tanggal"
                : dayText(currentDay).startsWith("Hari ini") ? "Hari ini" : com.crowja.damiupos.util.DeliveryNavLogic.dayMonth(currentDay));
        pick.setContentDescription("Hari: " + pick.getText() + ". Ketuk untuk memilih hari");
        pick.setEnabled(query.isEmpty() && !days.isEmpty());
        pick.setAlpha(pick.isEnabled() ? 1f : 0.6f);
        otherDays.setText(IssueCardLogic.plain(otherDays.getText().toString()));
        // Hari ini dan hari yang sudah disebut di baris saringan tak perlu diulang di atas daftar.
        String day = IssueCardLogic.plain(dayLabel.getText().toString().split("\n")[0]);
        dayLabel.setText(day);
        dayLabel.setVisibility(day.isEmpty() || day.startsWith("Hari ini") || otherDay || currentDay == null && query.isEmpty() ? View.GONE : View.VISIBLE);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setSubtitle(IssueCardLogic.subtitle(openCount, remoteMode, remoteMode && remoteAll.isEmpty() && remoteLoading,
                    remoteMode && remoteAll.isEmpty() && remoteError != null));
        }
        boolean failed = remoteMode && remoteError != null && !remoteLoading;
        summary.setText(failed ? remoteError : "");
        summary.setVisibility(failed ? View.VISIBLE : View.GONE);
    }

    private static void show(View card, int id, String text) {
        TextView v = card.findViewById(id);
        v.setText(text);
        v.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private interface OnAction { void run(IssueCardLogic.Action a); }

    private static android.content.res.ColorStateList tint(int c) {
        return android.content.res.ColorStateList.valueOf(c);
    }

    /** Warna jenisnya: {kuat, lembut}. Komplain merah, masalah oranye, janji ungu, selesai hijau. */
    private int[] tone(IssueCardLogic.Facts f) {
        if (!f.needsAction()) return new int[]{color(R.color.gj_success_text), color(R.color.gj_green_tint)};
        if (f.promise) return new int[]{color(R.color.gj_purple_glyph), color(R.color.gj_purple_tint)};
        return f.complaintActive ? new int[]{color(R.color.gj_danger_text), color(R.color.gj_danger_bg)}
                : new int[]{color(R.color.gj_warning_text), color(R.color.gj_warning_bg)};
    }

    /** Kata penting (jumlah, waktu, uang, keluhan) ditebalkan dengan latar warna jenisnya. */
    private CharSequence marked(String text, int soft) {
        android.text.SpannableString sp = new android.text.SpannableString(text);
        for (int[] r : IssueCardLogic.highlights(text)) {
            sp.setSpan(new android.text.style.BackgroundColorSpan(soft), r[0], r[1], 0);
            sp.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), r[0], r[1], 0);
        }
        return sp;
    }

    /** Info kecil berwarna di kartu; {@code icon} 0 = tanpa ikon. */
    private void info(View card, int icon, String text, int fg, int bg) {
        if (text.isEmpty()) return;
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(14f);
        v.setTypeface(null, Typeface.BOLD);
        v.setTextColor(fg);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setPadding(dp(8), dp(4), dp(10), dp(4));
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setCornerRadius(dp(8));
        gd.setColor(bg);
        v.setBackground(gd);
        if (icon != 0) {
            android.graphics.drawable.Drawable d = androidx.core.content.ContextCompat.getDrawable(this, icon).mutate();
            d.setTint(fg);
            d.setBounds(0, 0, dp(16), dp(16));
            v.setCompoundDrawablesRelative(d, null, null, null);
            v.setCompoundDrawablePadding(dp(5));
        }
        ((ChipGroup) card.findViewById(R.id.boxIssueInfo)).addView(v);
    }

    /** Warna dan ikon menandai jenis serta statusnya, sama di kartu, baris ringkas, dan lembar detail. */
    private void bindHead(View c, String name, IssueCardLogic.Facts f, String tail) {
        boolean act = f.needsAction();
        android.widget.ImageView iv = c.findViewById(R.id.ivIssueKind);
        int[] tone = tone(f);
        int fg = tone[0];
        iv.setImageResource(!act ? R.drawable.ic_check : f.promise ? R.drawable.gj_ic_group : f.complaintActive ? R.drawable.gj_ic_complaint : R.drawable.gj_ic_warning);
        iv.setImageTintList(tint(color(R.color.white)));
        iv.setBackgroundTintList(tint(fg));
        c.findViewById(R.id.boxIssueHead).setBackgroundColor(tone[1]);
        ((TextView) c.findViewById(R.id.tvIssueName)).setText(name);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(IssueCardLogic.status(f));
        sb.setSpan(new android.text.style.ForegroundColorSpan(fg), 0, sb.length(), 0);
        sb.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, sb.length(), 0);
        if (!tail.isEmpty()) sb.append(" · ").append(tail);
        ((TextView) c.findViewById(R.id.tvIssueStatus)).setText(sb);
    }

    /** Kartu selesai yang masih diringkas. */
    private View newDoneRow(String name, IssueCardLogic.Facts f, String tail, View.OnClickListener open) {
        View c = getLayoutInflater().inflate(R.layout.item_issue_done, box, false);
        bindHead(c, name, f, tail);
        c.findViewById(R.id.boxIssueHead).setBackgroundColor(color(R.color.gj_surface));   // selesai: tenang, tidak berebut perhatian
        c.findViewById(R.id.tvIssueOpen).setVisibility(View.VISIBLE);
        c.setOnClickListener(open);
        return c;
    }

    /**
     * Bagian yang sama untuk semua jenis kartu; {@code close} null = kartu aktif, selalu terbuka; {@code duty} null = tak
     * ada yang perlu diselesaikan, "" = belum diketahui siapa.
     */
    private View newCardBase(String name, IssueCardLogic.Facts f, boolean unseen, String when, String duty, View.OnClickListener close, OnAction run) {
        View c = getLayoutInflater().inflate(R.layout.item_issue_card, box, false);
        bindHead(c, name, f, when);
        c.findViewById(R.id.tvIssueNew).setVisibility(unseen && f.needsAction() ? View.VISIBLE : View.GONE);
        if (close != null) {
            c.findViewById(R.id.tvIssueClose).setVisibility(View.VISIBLE);
            c.findViewById(R.id.tvIssueClose).setOnClickListener(close);
        }
        c.findViewById(R.id.barIssueProblem).setBackgroundTintList(tint(tone(f)[0]));
        if (duty != null) {
            boolean unknown = !IssueCardLogic.isPerson(duty);
            boolean mine = f.needsAction() && IssueCardLogic.isMine(duty, new SettingsDao(DatabaseHelper.getInstance(this)).getCurrentUserName());
            String label = f.needsAction() ? "Wajib menyelesaikan" : "Pemegang pesanan";
            android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(label).append('\n');
            sb.setSpan(new android.text.style.ForegroundColorSpan(color(R.color.gj_text_secondary)), 0, label.length(), 0);
            sb.setSpan(new android.text.style.RelativeSizeSpan(14f / 15f), 0, label.length(), 0);
            int at = sb.length();
            sb.append(duty.isEmpty() ? "Belum diketahui" : Character.toUpperCase(duty.charAt(0)) + duty.substring(1));
            sb.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), at, sb.length(), 0);
            ((TextView) c.findViewById(R.id.tvIssueDuty)).setText(sb);
            TextView av = c.findViewById(R.id.tvIssueAvatar);
            av.setText(IssueCardLogic.initials(duty));
            av.setTextColor(color(unknown ? R.color.gj_warning_text : mine ? R.color.white : R.color.gj_info_text));
            av.setBackgroundTintList(tint(color(unknown ? R.color.gj_warning_bg : mine ? R.color.gj_primary : R.color.gj_info_bg)));
            c.findViewById(R.id.tvIssueMine).setVisibility(mine ? View.VISIBLE : View.GONE);
            c.findViewById(R.id.rowIssueDuty).setVisibility(View.VISIBLE);
        }

        final IssueCardLogic.Plan plan = IssueCardLogic.plan(f);
        MaterialButton main = c.findViewById(R.id.btnIssueMain);
        main.setText(plan.main.label);
        if (plan.main != IssueCardLogic.Action.CHAT) main.setIcon(null);
        main.setOnClickListener(v -> run.run(plan.main));
        if (plan.finish != null) {
            MaterialButton fin = c.findViewById(R.id.btnIssueFinish);
            fin.setText(plan.finish.label);
            fin.setVisibility(View.VISIBLE);
            fin.setOnClickListener(v -> run.run(plan.finish));
            android.content.res.Configuration cf = getResources().getConfiguration();
            if (cf.screenWidthDp / cf.fontScale < 345) {   // layar sempit atau huruf besar: Chat di baris sendiri
                LinearLayout row = c.findViewById(R.id.rowIssueActions);
                LinearLayout all = c.findViewById(R.id.boxIssueCard);
                row.removeView(main);
                LinearLayout.LayoutParams full = new LinearLayout.LayoutParams(-1, dp(48));
                full.topMargin = dp(8);
                all.addView(main, all.indexOfChild(row), full);
                ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = 0;
                fin.setLayoutParams(new LinearLayout.LayoutParams(0, dp(48), 1f));
            }
        }
        c.findViewById(R.id.btnIssueMore).setOnClickListener(v -> {
            List<SheetRow> rows = new ArrayList<>();
            for (IssueCardLogic.Action a : plan.more) rows.add(new SheetRow(actionIcon(a), true, IssueCardLogic.menuLabel(a), "", () -> run.run(a)));
            showSheet(name, rows);
        });
        c.setOnClickListener(v -> run.run(IssueCardLogic.Action.DETAIL));
        return c;
    }

    private static int actionIcon(IssueCardLogic.Action a) {
        switch (a) {
            case ADD_TO_RIT: return R.drawable.gj_ic_truck;
            case SEJALUR: return R.drawable.gj_ic_route;
            case OPEN_ORDER: return R.drawable.gj_ic_receipt;
            case CUSTOMER: return R.drawable.gj_ic_person;
            case DETAIL: return R.drawable.ic_info;
            default: return R.drawable.ic_check;
        }
    }

    private static final class SheetRow {
        final int icon;
        final boolean tint;
        final String title;
        final String sub;
        final Runnable run;
        boolean on;

        SheetRow on(boolean yes) {
            on = yes;
            return this;
        }

        SheetRow(int icon, boolean tint, String title, String sub, Runnable run) {
            this.icon = icon;
            this.tint = tint;
            this.title = title;
            this.sub = sub;
            this.run = run;
        }
    }

    /** Lembar pilihan dari bawah layar, dipakai "Chat" dan "Lainnya". */
    private void showSheet(String title, List<SheetRow> rows) {
        final BottomSheetDialog d = new BottomSheetDialog(this, R.style.GjHome_BottomSheetDialog);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, dp(16), 0, dp(12));
        TextView h = new TextView(this);
        h.setText(title);
        h.setTextSize(18f);
        h.setTypeface(null, Typeface.BOLD);
        h.setTextColor(color(R.color.gj_text_primary));
        h.setPadding(dp(20), 0, dp(20), dp(8));
        col.addView(h);
        for (SheetRow r : rows) {
            View v = getLayoutInflater().inflate(R.layout.item_issue_sheet_row, col, false);
            android.widget.ImageView iv = v.findViewById(R.id.ivRow);
            iv.setImageResource(r.icon);
            if (r.tint) iv.setImageTintList(android.content.res.ColorStateList.valueOf(color(R.color.gj_primary)));
            ((TextView) v.findViewById(R.id.tvRowTitle)).setText(r.title);
            show(v, R.id.tvRowSub, r.sub);
            v.findViewById(R.id.ivRowOn).setVisibility(r.on ? View.VISIBLE : View.GONE);
            v.setSelected(r.on);
            v.setOnClickListener(x -> {
                d.dismiss();
                r.run.run();
            });
            col.addView(v);
        }
        androidx.core.widget.NestedScrollView sv = new androidx.core.widget.NestedScrollView(this);   // daftar hari bisa panjang
        sv.addView(col);
        d.setContentView(sv);
        d.getBehavior().setSkipCollapsed(true);
        d.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
        d.show();
    }

    /** "30 mnt lalu (22:14)"; hari lain: "1 hari lalu (1 Jan 21:04)". */
    private static String ago(String stamp) {
        long ms = Ts.millisOrMin(stamp);
        if (ms == Long.MIN_VALUE) return "";
        String at = Ts.local(stamp);
        boolean today = at.startsWith(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
        // Spasi tak terputus: "3 hari lalu" dan "(30 Des 21:04)" masing-masing pindah baris utuh.
        return IssueCardLogic.ago(System.currentTimeMillis() - ms).replace(' ', '\u00a0')
                + " (" + (today ? "" : com.crowja.damiupos.util.DeliveryNavLogic.dayMonth(at).replace(' ', '\u00a0') + "\u00a0") + Ts.hm(stamp) + ")";
    }

    /** "MIN ×2, BIO ×1": slug bila ada, kalau tidak nama produknya. */
    private String itemsShort(Transaction t) {
        StringBuilder sb = new StringBuilder();
        if (t.getItems() != null) {
            for (TransactionItem it : t.getItems()) {
                if (it == null) continue;
                sb.append(sb.length() > 0 ? ", " : "").append(itemLabel(it)).append(" ×").append(it.jumlah);
            }
        }
        return sb.length() > 0 ? sb.toString() : t.getJumlahGalon() + " galon";
    }

    private View newCard(final Transaction t, boolean active) {
        final String key = uuidOf(t) == null ? "" : uuidOf(t);
        final String[] rm = remoteMeta.get(t);
        IssueCardLogic.Facts f = new IssueCardLogic.Facts();
        f.complaint = isComplaintOrder(t);
        f.complaintActive = active && f.complaint && TransactionDao.isComplaintActive(t);
        f.issue = t.getProblemNote() != null && !t.getProblemNote().isEmpty();
        f.pending = Transaction.DELIVERY_PENDING.equals(t.getDeliveryStatus());
        f.otherDevice = rm != null;
        String name = t.getCustomerName() != null && !t.getCustomerName().isEmpty() ? t.getCustomerName() : "Pelanggan";
        boolean done = t.getDeliveryDoneAt() != null && !t.getDeliveryDoneAt().trim().isEmpty();
        if (!active && !expanded.contains(key)) {
            return newDoneRow(name, f, itemsShort(t) + (done ? "" : " · pesanan belum selesai"), v -> toggleExpand(key));
        }

        String duty = !done ? holderOf(t) : active ? dutyOf(t) : null;
        if (!done && duty.isEmpty()) duty = "kurir pemegang pesanan ini";
        View c = newCardBase(name, f, !remoteMode && IssueReminder.isUnseen(this, t), ago(activityAt(t)), duty,
                active ? null : v -> toggleExpand(key), a -> {
                    Transaction now = current(t, key);
                    if (now != null) runAction(a, now);
                });
        boolean unfinished = f.pending || Transaction.DELIVERY_TERTUNDA.equals(t.getDeliveryStatus());
        problem(c, f, IssueCardLogic.problem(f, t.getProblemNote(), unfinished));

        final int blue = color(R.color.gj_info_text);
        final int blueBg = color(R.color.gj_info_bg);
        final int grey = color(R.color.gj_text_secondary);
        final int greyBg = color(R.color.gj_grey_tint);
        String[] lines = handlerLine(t).split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].contains("Wajib menyelesaikan")) continue;   // penanggung jawab sudah punya baris sendiri
            String p = IssueCardLogic.plain(lines[i]).replace(" (belum masuk rit berjalan)", ", belum masuk rit");
            if (i == 0) {
                p = IssueCardLogic.sentence(p);
                if (p.equals("Pesanan belum selesai") && lines[lines.length - 1].contains("Antrean")) continue;   // masih antre = belum selesai
                boolean late = Transaction.DELIVERY_TERTUNDA.equals(t.getDeliveryStatus());
                info(c, done ? R.drawable.ic_check : R.drawable.gj_ic_truck, p, done ? color(R.color.gj_success_text) : late ? color(R.color.gj_warning_text) : blue,
                        done ? color(R.color.gj_success_bg) : late ? color(R.color.gj_warning_bg) : blueBg);
            } else {
                info(c, R.drawable.gj_ic_truck, p, blue, blueBg);
            }
        }
        List<TransactionItem> items = t.getItems() == null || t.getItems().isEmpty()
                ? Collections.singletonList(new TransactionItem(0L, null, t.getJumlahGalon(), 0d)) : t.getItems();
        for (TransactionItem it : items) {
            if (it == null) continue;
            String slug = itemLabel(it);
            int bg = itemColor(it, slug);
            info(c, 0, slug + " ×" + it.jumlah, textOn(bg), bg);
        }
        info(c, 0, "Rp " + nf.format(Math.round(t.getTotalHarga())), color(R.color.gj_success_text), color(R.color.gj_success_bg));
        if (t.getReceiptNo() != null) info(c, R.drawable.gj_ic_receipt, t.getReceiptNo(), grey, greyBg);
        if (rm != null && rm[2] != null) info(c, R.drawable.gj_ic_phone, rm[2], grey, greyBg);
        if (orderedKnown) {
            boolean today = orderedToday.contains(uuidOf(t));
            info(c, today ? R.drawable.ic_check : 0, today ? "Sudah order hari ini" : "Belum order hari ini", today ? color(R.color.gj_success_text) : grey,
                    today ? color(R.color.gj_success_bg) : greyBg);
        }
        return c;
    }

    private void problem(View c, IssueCardLogic.Facts f, String text) {
        c.findViewById(R.id.rowIssueProblem).setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
        ((TextView) c.findViewById(R.id.tvIssueProblem)).setText(marked(text, tone(f)[1]));
    }

    private com.crowja.damiupos.model.Product productOf(TransactionItem it) {
        com.crowja.damiupos.model.Product p = productsById.get(it.productId);
        return p == null && it.productName != null ? productsByName.get(it.productName.trim().toLowerCase(Locale.ROOT)) : p;
    }

    private String itemLabel(TransactionItem it) {
        com.crowja.damiupos.model.Product p = productOf(it);
        return p != null && p.getSlug() != null && !p.getSlug().trim().isEmpty() ? p.getSlug().trim()
                : it.productName != null && !it.productName.isEmpty() ? it.productName : "Galon";
    }

    /** Warna produk dari dashboard, sama dengan label produk di layar lain. */
    private int itemColor(TransactionItem it, String label) {
        com.crowja.damiupos.model.Product p = productOf(it);
        try {
            if (p != null && p.getColor() != null && !p.getColor().isEmpty()) return android.graphics.Color.parseColor(p.getColor());
        } catch (IllegalArgumentException ignored) { }
        Integer remote = slugColors.get(label.toUpperCase(Locale.ROOT));
        return p == null && remote != null ? remote : color(R.color.gj_primary);
    }

    private static int textOn(int bg) {
        return androidx.core.graphics.ColorUtils.calculateContrast(0xFFFFFFFF, bg | 0xFF000000) >= 4.5 ? 0xFFFFFFFF : 0xFF000000;
    }

    /** Data semua perangkat bisa dimuat ulang selagi lembar "Lainnya" terbuka: pakai baris terbarunya. */
    private Transaction current(Transaction t, String uuid) {
        if (t.getId() > 0 || remoteMeta.get(t) != null) return t;
        for (Transaction r : remoteAll) if (uuid.equals(uuidOf(r))) return r;
        Toast.makeText(this, "Masalah ini sudah tidak ada di daftar.", Toast.LENGTH_SHORT).show();
        return null;
    }

    private View newPromiseCard(final org.json.JSONObject o) {
        final String uuid = js(o, "uuid");
        IssueCardLogic.Facts f = new IssueCardLogic.Facts();
        f.promise = true;
        f.open = IssueReminder.isEscalationOpen(o);
        String phone = js(o, "customer_phone");
        f.hasPhone = !phone.isEmpty();
        f.hasOrder = !js(o, "transaction_uuid").isEmpty();
        String by = js(o, "resolved_by_name");
        if (!f.open && !escExpanded.contains(uuid)) return newDoneRow(escCustomer(o), f, by, v -> toggleEscExpand(uuid));

        View c = newCardBase(escCustomer(o), f, IssueReminder.isEscalationUnseen(this, uuid), ago(js(o, "created_at")), f.open ? js(o, "duty") : null,
                f.open ? null : v -> toggleEscExpand(uuid), a -> runPromiseAction(a, o));
        String reason = js(o, "reason");
        String head = IssueCardLogic.sentence(IssueCardLogic.plain(escHeadline(o)));
        problem(c, f, reason.isEmpty() ? head : reason);
        int[] tone = tone(f);
        int grey = color(R.color.gj_text_secondary);
        int greyBg = color(R.color.gj_grey_tint);
        if (!reason.isEmpty()) {
            String[] h = head.split(" · ", 2);
            info(c, R.drawable.gj_ic_group, h[0], tone[0], tone[1]);
            if (h.length > 1) info(c, R.drawable.gj_ic_phone, h[1], grey, greyBg);
        }
        String rc = js(o, "receipt_no");
        if (f.hasOrder) info(c, R.drawable.gj_ic_receipt, rc.isEmpty() ? "Ada pesanan" : rc, color(R.color.gj_info_text), color(R.color.gj_info_bg));
        if (f.hasPhone) info(c, R.drawable.gj_ic_person, phone, grey, greyBg);
        else info(c, R.drawable.gj_ic_warning, "No HP belum tercatat", color(R.color.gj_warning_text), color(R.color.gj_warning_bg));
        if (!js(o, "brief").isEmpty()) info(c, R.drawable.ic_robot, "Ada ringkasan", color(R.color.gj_info_text), color(R.color.gj_info_bg));
        if (!f.open) show(c, R.id.tvIssueMeta, doneText(o));
        return c;
    }

    private static String doneText(org.json.JSONObject o) {
        String by = js(o, "resolved_by_name");
        String at = Ts.local(js(o, "resolved_at"));
        String note = js(o, "resolve_note");
        return "Selesai" + (by.isEmpty() ? "" : " oleh " + by) + (at.length() >= 16 ? " jam " + at.substring(11, 16) : "") + (note.isEmpty() ? "" : "\nCatatan: " + note);
    }

    private void runAction(IssueCardLogic.Action a, Transaction t) {
        switch (a) {
            case CHAT: chooseChat(t); break;
            case DETAIL: showIssueDetail(t); break;
            case RESOLVE_ISSUE: resolveEscalation(t); break;
            case RESOLVE_COMPLAINT: resolve(t); break;
            case ADD_TO_RIT: addToRit(t); break;
            case SEJALUR: sejalur(t); break;
            case CUSTOMER: openCustomer(t); break;
            default: break;
        }
    }

    private void runPromiseAction(IssueCardLogic.Action a, org.json.JSONObject o) {
        switch (a) {
            case CHAT: chatPromise(o); break;
            case DETAIL: showEscalationDetail(o); break;
            case RESOLVE_PROMISE: resolveStaffEscalation(o); break;
            case OPEN_ORDER: openOrderUuid(o); break;
            case CUSTOMER: openCustomerUuid(o); break;
            default: break;
        }
    }

    // ------------------------------------------------------------------ data & halaman

    /**
     * Filter jenis: 0 semua · 1 komplain · 2 masalah (eskalasi AI pada pesanan, masalah uang) · 3 janji ke tim (laporan
     * agen ke grup staf: 🤝 DIJANJIKAN KE TIM, koreksi galon, pembayaran, …; termasuk yang sudah selesai 7 hari terakhir).
     */
    private int kindFilter = 0;
    private static final int KIND_JANJI = 3;

    /** Laporan agen ke grup staf yang tampil (sudah disaring cakupan perangkat, filter & pencarian); terbuka dulu. */
    private final List<org.json.JSONObject> escShown = new ArrayList<>();
    /** Janji ke tim SELESAI yang dibuka manual (kunci = uuid eskalasi). */
    private final java.util.Set<String> escExpanded = new java.util.HashSet<>();

    private void loadEscalations() {
        escShown.clear();
        if (kindFilter != 0 && kindFilter != KIND_JANJI) return;
        List<org.json.JSONObject> open = new ArrayList<>();
        List<org.json.JSONObject> done = new ArrayList<>();
        for (org.json.JSONObject o : IssueReminder.staffEscalations(new SettingsDao(DatabaseHelper.getInstance(this)))) {
            if (!remoteMode && !IssueReminder.isEscalationForThisDevice(o)) continue;
            if (!query.isEmpty() && !escMatches(o)) continue;
            if (IssueReminder.isEscalationOpen(o)) open.add(o);
            else if (kindFilter == KIND_JANJI) done.add(o);   // riwayat hanya di filter Janji Tim
        }
        escShown.addAll(open);
        escShown.addAll(done);
    }

    private static String js(org.json.JSONObject o, String k) {
        String v = o.optString(k, "");
        return v == null || "null".equals(v) ? "" : v.trim();
    }

    private boolean escMatches(org.json.JSONObject o) {
        String s = (js(o, "customer_name") + ' ' + js(o, "customer_phone") + ' ' + js(o, "reason") + ' ' + js(o, "wa_account")
                + ' ' + js(o, "kind") + ' ' + js(o, "receipt_no") + ' ' + js(o, "cycle_id")).toLowerCase(Locale.ROOT);
        return s.contains(query);
    }

    private static boolean isComplaintOrder(Transaction t) {
        return t.getComplainedAt() != null && !t.getComplainedAt().trim().isEmpty();
    }

    /** Aktif: komplain yang belum ditangani, ATAU masalah terbuka (selama kondisinya masih ada). */
    static boolean isActive(Transaction t) {
        if (t.getProblemNote() != null && !t.getProblemNote().isEmpty()) return true;
        return isComplaintOrder(t) && TransactionDao.isComplaintActive(t);
    }

    static String activityAt(Transaction t) {
        if (isComplaintOrder(t)) return TransactionDao.complaintActivityAt(t);
        String at = t.getDeliveryTertundaAt();
        return at != null && !at.trim().isEmpty() ? at : t.getDeliveryQueuedAt();
    }

    /**
     * Siapa yang WAJIB menangani + posisinya di antrean: rit berjalan → "antrean rit ke-K dari N", belum jalan →
     * "antrean ke-K dari N", sudah selesai → diantar oleh siapa. Pemegangnya = perangkat/kurir order itu.
     */
    /** uuid order → nama perangkat PEMEGANG (dari server, antrean semua perangkat); diisi latar sekali per buka layar. */
    private final java.util.Map<String, String> holderByTrx = new java.util.HashMap<>();
    /** uuid order → uuid perangkat pemegang; uuid perangkat → nama staf yang SEDANG login di sana. */
    private final java.util.Map<String, String> holderDevByTrx = new java.util.HashMap<>();
    private final java.util.Map<String, String> operatorByDevice = new java.util.HashMap<>();
    private boolean holdersLoading = false;

    private void fetchHolders() {
        if (holdersLoading || remoteMode) return;
        final com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        if (!cfg.isEnrolled()) return;
        holdersLoading = true;
        new Thread(() -> {
            java.util.Map<String, String> got = new java.util.HashMap<>();
            final java.util.Map<String, String> devOf = new java.util.HashMap<>();
            final java.util.Map<String, String> ops = new java.util.HashMap<>();
            try {
                org.json.JSONObject res = new com.crowja.damiupos.sync.SyncApi(cfg).devicesQueueAll();
                org.json.JSONObject opj = res.optJSONObject("operators");
                if (opj != null) {
                    for (java.util.Iterator<String> it = opj.keys(); it.hasNext(); ) {
                        String k0 = it.next();
                        String nm = opj.optString(k0, "");
                        if (!nm.isEmpty()) ops.put(k0, nm);
                    }
                }
                org.json.JSONArray q = res.optJSONArray("queue");
                for (int k = 0; q != null && k < q.length(); k++) {
                    org.json.JSONObject o = q.optJSONObject(k);
                    if (o == null) continue;
                    String u = o.optString("uuid", ""), lbl = o.optString("device_group_label", "");
                    if (!u.isEmpty() && !lbl.isEmpty() && !"null".equals(lbl)) got.put(u, lbl);
                    String hd = o.optString("routed_uuid", "");
                    if (hd.isEmpty() || "null".equals(hd)) hd = o.optString("device_group_uuid", "");
                    if (!u.isEmpty() && !hd.isEmpty() && !"null".equals(hd)) devOf.put(u, hd);
                }
            } catch (Throwable ignored) {
            }
            final boolean any = !got.isEmpty() || !ops.isEmpty();
            runOnUiThread(() -> {
                holdersLoading = false;
                if (isFinishing() || isDestroyed() || !any) return;
                holderByTrx.putAll(got);
                holderDevByTrx.putAll(devOf);
                operatorByDevice.clear();
                operatorByDevice.putAll(ops);
                render();
            });
        }).start();
    }

    /**
     * Status penyelesaian pesanan + siapa yang WAJIB menanganinya (kurir/perangkat pemegang order — BUKAN pengguna yang sedang
     * login) + urutan antrean. Belum selesai → baris pertama berupa lencana status; selesai → siapa yang mengantar.
     */
    private String handlerLine(Transaction t) {
        String[] rm = remoteMeta.get(t);
        boolean done = t.getDeliveryDoneAt() != null && !t.getDeliveryDoneAt().trim().isEmpty();
        String who = holderOf(t);
        String duty = dutyOf(t);
        if (done) {
            String by = t.getCompletedByName() != null ? t.getCompletedByName().trim() : "";
            if (by.isEmpty() && rm != null && rm[2] != null) by = rm[2].trim();
            return "✅ PESANAN SUDAH SELESAI" + (by.isEmpty() ? "" : " · diantar " + by)
                    + (isActive(t) && !duty.isEmpty() ? "\n👤 Wajib menyelesaikan: " + duty : "");
        }
        boolean running = false;
        try { running = new SettingsDao(DatabaseHelper.getInstance(this)).getDeliveryRunningTrxIds().contains(t.getId()); } catch (Throwable ignored) { }
        String status = Transaction.DELIVERY_TERTUNDA.equals(t.getDeliveryStatus()) ? "⏸ PESANAN TERTUNDA — BELUM SELESAI"
                : running ? "🚚 SEDANG DIANTAR — BELUM SELESAI" : "⏳ PESANAN BELUM SELESAI";
        StringBuilder sb = new StringBuilder(status);
        sb.append("\n").append("👤 Wajib menyelesaikan: ").append(who.isEmpty() ? "kurir pemegang pesanan ini" : who);
        if (rm != null) return sb.toString();
        int k = ritIds.indexOf(t.getId());
        if (k >= 0) sb.append("\n").append("🚚 Antrean rit ke-").append(k + 1).append(" dari ").append(ritIds.size());
        else {
            int q = queueIds.indexOf(t.getId());
            if (q >= 0) sb.append("\n").append("📋 Antrean ke-").append(q + 1).append(" dari ").append(queueIds.size()).append(" (belum masuk rit berjalan)");
        }
        return sb.toString();
    }

    /** Jawaban server siapa yang wajib menyelesaikan; "" = belum ada. */
    private String dutyOf(Transaction t) {
        String[] rm = remoteMeta.get(t);
        return rm != null ? rm[3] : IssueReminder.dutyOf(new SettingsDao(DatabaseHelper.getInstance(this)), uuidOf(t));
    }

    /** Yang wajib menyelesaikan pesanan yang belum selesai: jawaban server, kalau belum ada pemegang pesanannya. */
    private String holderOf(Transaction t) {
        String[] rm = remoteMeta.get(t);
        // Pemegang: perangkat yang memegang order (nama dari server; order di antrean HP ini → "HP ini").
        String who = "";
        if (rm != null) {
            who = rm[2] != null ? rm[2].trim() : "";
        } else {
            String u = uuidOf(t);
            String hold = t.getDeliveryDeviceUuid();
            String mine = new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this))).getDeviceUuid();
            boolean onThisPhone = queueIds.contains(t.getId()) || ritIds.contains(t.getId())
                    || (hold != null && !hold.isEmpty() && hold.equals(mine));
            if (onThisPhone) {
                // Antrean di HP ini → staf yang login DI HP INI.
                String cu = new SettingsDao(DatabaseHelper.getInstance(this)).getCurrentUserName();
                who = (cu != null && !cu.trim().isEmpty() ? cu.trim() : "staf HP ini") + " (HP ini)";
            } else {
                // Antrean di perangkat lain → staf yang login di perangkat itu.
                String devName = u != null ? holderByTrx.get(u) : null;
                String devUuid = u != null ? holderDevByTrx.get(u) : null;
                String op = devUuid != null ? operatorByDevice.get(devUuid) : null;
                if (op != null) who = op + (devName != null ? " (" + devName + ")" : "");
                else if (devName != null) who = "belum ada staf login di " + devName;
                else if (hold != null && !hold.isEmpty()) who = "perangkat lain (memuat…)";
            }
        }
        String duty = dutyOf(t);
        if (!duty.isEmpty()) who = duty;   // jawaban server yang menentukan, sama dengan web dan wizard Pulang
        return who;
    }

    private List<Long> ritIds = new ArrayList<>();
    private List<Long> queueIds = new ArrayList<>();

    private void loadQueuePositions() {
        ritIds = new ArrayList<>();
        queueIds = new ArrayList<>();
        try {
            List<Transaction> q = dao.getDeliveryQueue();
            java.util.Set<Long> run = new SettingsDao(DatabaseHelper.getInstance(this)).getDeliveryRunningTrxIds();
            List<Transaction> pend = new ArrayList<>();
            for (Transaction t : q) {
                queueIds.add(t.getId());
                if (run.contains(t.getId())) pend.add(t);
            }
            for (Transaction t : DeliveryPlanner.runRouteOrder(pend)) ritIds.add(t.getId());
        } catch (Throwable ignored) {
        }
    }

    private List<Transaction> localSource() {
        List<Transaction> out = new ArrayList<>();
        if (kindFilter == KIND_JANJI) return out;   // janji ke tim: kartu sendiri (escShown), bukan transaksi
        java.util.Map<Long, Transaction> byId = new java.util.HashMap<>();
        if (kindFilter != 2) {
            for (Transaction t : dao.getComplaintOrders(600)) {
                out.add(t);
                byId.put(t.getId(), t);
            }
        }
        if (kindFilter != 1) {
            for (Transaction p : dao.getProblemOrders(600)) {
                Transaction same = byId.get(p.getId());
                if (same != null) same.setProblemNote(p.getProblemNote());   // satu kartu: komplain + masalahnya
                else out.add(p);
            }
        } else {
            // Filter "Komplain": catatan masalah tak ikut ditampilkan sebagai aktif.
            for (Transaction t : out) t.setProblemNote(null);
        }
        return out;
    }

    /** Pesanan semua perangkat sesuai filter jenis (aturan sama dengan {@link #localSource}). */
    private List<Transaction> remoteSource() {
        List<Transaction> out = new ArrayList<>();
        if (kindFilter == KIND_JANJI) return out;
        for (Transaction t : remoteAll) {
            String note = remoteNotes.get(uuidOf(t));
            if (kindFilter == 1 && !isComplaintOrder(t)) continue;
            if (kindFilter == 2 && note == null) continue;
            t.setProblemNote(kindFilter == 1 ? null : note);
            out.add(t);
        }
        return out;
    }

    private void load() {
        byDay.clear();
        Map<String, List<Transaction>> tmp = new LinkedHashMap<>();
        loadProducts();
        if (!remoteMode) {
            loadQueuePositions();
            if (holderByTrx.isEmpty()) fetchHolders();
        }
        loadEscalations();
        List<Transaction> source = remoteMode ? remoteSource() : localSource();
        if (newUi) {
            List<Transaction> all = remoteMode ? remoteAll : source;
            if (!remoteMode && kindFilter != 0) {
                int keep = kindFilter;
                kindFilter = 0;
                all = localSource();
                kindFilter = keep;
            }
            countKinds(all);
        }
        final String todayKey = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        for (Transaction t : source) {
            if (!query.isEmpty() && !matches(t)) continue;
            String local = Ts.local(activityAt(t));
            String day = local.length() >= 10 ? local.substring(0, 10) : "—";
            // Belum ditandai selesai → otomatis pindah ke hari ini (terus ikut ke hari berikutnya sampai ditangani).
            if (isActive(t) && day.compareTo(todayKey) < 0) day = todayKey;
            List<Transaction> l = tmp.get(day);
            if (l == null) tmp.put(day, l = new ArrayList<>());
            l.add(t);
        }
        days = new ArrayList<>(tmp.keySet());
        Collections.sort(days, Collections.reverseOrder());   // hari terbaru dulu
        for (String d : days) {
            List<Transaction> l = tmp.get(d);
            // Aktif dulu, lalu yang lebih baru.
            Collections.sort(l, (a, b) -> {
                boolean aa = isActive(a);
                boolean bb = isActive(b);
                if (aa != bb) return aa ? -1 : 1;
                return Ts.local(activityAt(b)).compareTo(Ts.local(activityAt(a)));
            });
            byDay.put(d, l);
        }
        if (currentDay == null || !byDay.containsKey(currentDay)) currentDay = days.isEmpty() ? null : days.get(0);
    }

    private void step(int delta) {
        if (currentDay == null) return;
        int i = days.indexOf(currentDay) + delta;
        if (i < 0 || i >= days.size()) return;
        currentDay = days.get(i);
        render();
    }

    private static String dayText(String day) {
        try {
            SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Date d = in.parse(day);
            if (d == null) return day;
            String today = in.format(new Date());
            String t = new SimpleDateFormat("EEEE, d MMM yyyy", new Locale("id", "ID")).format(d);
            return day.equals(today) ? "Hari ini · " + t : t;
        } catch (Exception e) {
            return day;
        }
    }

    private void render() {
        renderList();
        if (newUi) updateNewHeader();
    }

    private void renderList() {
        box.removeAllViews();
        int totalActive = 0;
        int totalAll = 0;
        for (List<Transaction> l : byDay.values()) {
            for (Transaction t : l) {
                totalAll++;
                if (isActive(t)) totalActive++;
            }
        }
        int escOpen = 0;
        for (org.json.JSONObject o : escShown) if (IssueReminder.isEscalationOpen(o)) escOpen++;
        totalAll += escShown.size();
        totalActive += escOpen;
        openCount = totalActive;
        summary.setText((remoteMode ? "🌐 Semua perangkat · " : "") + totalActive + " aktif · " + (totalAll - totalActive)
                + " selesai" + (kindFilter == KIND_JANJI ? " (7 hari)" : " (semua hari)") + (query.isEmpty() ? "" : " · hasil pencarian"));
        summary.setTextColor(totalActive > 0 ? C_RED : C_GREEN);
        if (remoteMode && remoteError != null && !remoteLoading) {
            summary.setText("⚠️ Gagal memuat semua perangkat — " + remoteError);
            summary.setTextColor(C_RED);
        }

        // Janji ke tim (laporan agen ke grup staf): yang belum selesai SELALU di atas, tak ikut pager hari.
        renderEscalations();

        if (!query.isEmpty()) {
            // Pencarian: semua hari sekaligus (tanpa pager), dikelompokkan per tanggal.
            dayLabel.setText("Hasil pencarian: " + totalAll);
            btnOlder.setEnabled(false);
            btnNewer.setEnabled(false);
            otherDays.setVisibility(View.GONE);
            if (totalAll == 0) {
                TextView none = new TextView(this);
                none.setText(remoteLoading ? "Memuat…" : "Tidak ada masalah yang cocok.");
                none.setTextColor(C_MUTED);
                none.setGravity(Gravity.CENTER);
                none.setPadding(dp(24), dp(40), dp(24), dp(24));
                box.addView(none);
                return;
            }
            for (String d : days) {
                box.addView(header("📅 " + dayText(d)));
                for (Transaction t : byDay.get(d)) box.addView(card(t, isActive(t)));
            }
            return;
        }

        if (currentDay == null) {
            dayLabel.setText(kindFilter == KIND_JANJI ? "🤝 Janji ke tim" : "—");
            btnOlder.setEnabled(false);
            btnNewer.setEnabled(false);
            otherDays.setVisibility(View.GONE);
            if (!escShown.isEmpty()) return;   // hanya janji ke tim — kartunya sudah tampil di atas
            TextView empty = new TextView(this);
            String none = kindFilter == KIND_JANJI ? "Belum ada janji ke tim dari Agen AI." : "Belum ada masalah pesanan";
            empty.setText(remoteLoading && kindFilter != KIND_JANJI ? "Memuat masalah semua perangkat…"
                    : (remoteMode && remoteError != null && kindFilter != KIND_JANJI ? (newUi ? "" : "⚠️ " + remoteError + "\n\n") + "Ketuk di sini untuk coba lagi."
                    : (kindFilter == KIND_JANJI ? none : (remoteMode ? none + " di cabang ini." : none + " di perangkat ini."))));
            if (remoteMode && remoteError != null && !remoteLoading) {
                empty.setTextColor(C_RED);
                empty.setOnClickListener(v -> loadRemote());
            }
            if (!(remoteMode && remoteError != null && !remoteLoading)) empty.setTextColor(C_MUTED);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(24), dp(48), dp(24), dp(24));
            box.addView(empty);
            return;
        }

        List<Transaction> list = byDay.get(currentDay);
        int dayActive = 0;
        for (Transaction t : list) if (isActive(t)) dayActive++;
        int idx = days.indexOf(currentDay);
        dayLabel.setText(dayText(currentDay) + "\n" + list.size() + " masalah" + (dayActive > 0 ? " · " + dayActive + " aktif" : ""));
        btnOlder.setEnabled(idx < days.size() - 1);
        btnNewer.setEnabled(idx > 0);

        // Komplain aktif di hari LAIN: jangan sampai terlewat — ketuk untuk melompat ke harinya.
        String jump = null;
        int otherActive = 0;
        for (String d : days) {
            if (d.equals(currentDay)) continue;
            int a = 0;
            for (Transaction t : byDay.get(d)) if (isActive(t)) a++;
            if (a > 0) {
                otherActive += a;
                if (jump == null) jump = d;   // hari terbaru yang punya komplain aktif
            }
        }
        if (jump != null) {
            final String target = jump;
            otherDays.setText("⏳ " + otherActive + " masalah aktif di hari lain — ketuk untuk melihat");
            otherDays.setVisibility(View.VISIBLE);
            otherDays.setOnClickListener(v -> {
                currentDay = target;
                render();
            });
        } else {
            otherDays.setVisibility(View.GONE);
        }

        boolean headedActive = false;
        boolean headedResolved = false;
        for (Transaction t : list) {
            boolean act = isActive(t);
            if (act && !headedActive) {
                box.addView(header(newUi ? "Perlu ditangani (" + dayActive + ")" : "⏳ Aktif — perlu ditangani"));
                headedActive = true;
            }
            if (!act && !headedResolved) {
                box.addView(header("✅ Selesai"));
                headedResolved = true;
            }
            box.addView(card(t, act));
        }
    }

    // ------------------------------------------------------------------ janji ke tim (laporan agen ke grup staf)

    private void renderEscalations() {
        boolean headedOpen = false;
        boolean headedDone = false;
        int open = 0;
        for (org.json.JSONObject o : escShown) if (IssueReminder.isEscalationOpen(o)) open++;
        for (org.json.JSONObject o : escShown) {
            boolean isOpen = IssueReminder.isEscalationOpen(o);
            if (isOpen && !headedOpen) {
                box.addView(header(newUi ? "Janji ke tim (" + open + ")" : "🤝 Dijanjikan ke tim — perlu ditangani (" + open + ")"));
                headedOpen = true;
            }
            if (!isOpen && !headedDone) {
                box.addView(header("✅ Janji ke tim selesai (7 hari terakhir)"));
                headedDone = true;
            }
            box.addView(newUi ? newPromiseCard(o) : escalationCard(o));
        }
    }

    private String escHeadline(org.json.JSONObject o) {
        String icon = js(o, "icon");
        String kind = js(o, "kind");
        String acc = js(o, "wa_account");
        String cyc = js(o, "cycle_id");
        return (icon.isEmpty() ? "🤝" : icon) + " " + (kind.isEmpty() ? "DIJANJIKAN KE TIM" : kind)
                + (acc.isEmpty() ? "" : " · " + acc) + (cyc.isEmpty() ? "" : " #" + cyc);
    }

    private static String escCustomer(org.json.JSONObject o) {
        String n = js(o, "customer_name");
        return n.isEmpty() ? "Pelanggan" : n;
    }

    private View escalationCard(final org.json.JSONObject o) {
        final boolean open = IssueReminder.isEscalationOpen(o);
        final String uuid = js(o, "uuid");
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(10));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(open ? 0xFFFFF8E1 : 0xFFF1F8E9);   // terbuka: kuning muda · selesai: hijau muda
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(open ? 2 : 1), open ? 0xFFEF6C00 : 0xFF81C784);
        c.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(4), 0, dp(4));
        c.setLayoutParams(lp);

        TextView head = new TextView(this);
        boolean unseen = open && IssueReminder.isEscalationUnseen(this, uuid);
        head.setText((unseen ? "🆕 " : "") + escHeadline(o));
        head.setTextColor(open ? 0xFFE65100 : C_GREEN);
        head.setTextSize(12f);
        head.setTypeface(null, Typeface.BOLD);
        c.addView(head);

        final boolean collapsed = !open && !escExpanded.contains(uuid);
        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = new TextView(this);
        name.setText(escCustomer(o));
        name.setTextColor(C_BLUE);
        name.setTextSize(16f);
        name.setTypeface(null, Typeface.BOLD);
        name.setPaintFlags(name.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        name.setOnClickListener(v -> openCustomerUuid(o));
        nameRow.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        if (!open) {
            TextView chev = new TextView(this);
            chev.setText(collapsed ? "▾" : "▴");
            chev.setTextSize(20f);
            chev.setTextColor(C_GREEN);
            chev.setPadding(dp(12), 0, dp(4), 0);
            chev.setOnClickListener(v -> toggleEscExpand(uuid));
            nameRow.addView(chev);
        }
        c.addView(nameRow);

        String phone = js(o, "customer_phone");
        String when = Ts.local(js(o, "created_at"));
        TextView meta = new TextView(this);
        meta.setText((phone.isEmpty() ? "📞 no HP belum tercatat" : "📞 " + phone)
                + (when.length() >= 16 ? "\n🕒 Dilaporkan " + com.crowja.damiupos.util.DeliveryNavLogic.dayMonth(when) + " jam " + when.substring(11, 16) : ""));
        meta.setTextColor(C_MUTED);
        meta.setTextSize(13f);
        meta.setPadding(0, dp(2), 0, dp(2));
        c.addView(meta);

        String duty = js(o, "duty");
        if (open && !duty.isEmpty()) {
            TextView dv = new TextView(this);
            dv.setText("👤 Wajib menyelesaikan: " + duty);
            dv.setTextColor(C_TEXT);
            dv.setTextSize(13f);
            dv.setTypeface(null, Typeface.BOLD);
            c.addView(dv);
        }

        if (!open) {
            TextView done = new TextView(this);
            String by = js(o, "resolved_by_name");
            String at = Ts.local(js(o, "resolved_at"));
            String note = js(o, "resolve_note");
            done.setText("✅ Selesai" + (by.isEmpty() ? "" : " · " + by) + (at.length() >= 16 ? " · " + at.substring(11, 16) : "")
                    + (note.isEmpty() ? "" : "\n📝 " + note));
            done.setTextColor(0xFF2E7D32);
            done.setTextSize(13f);
            done.setTypeface(null, Typeface.BOLD);
            c.addView(done);
        }
        if (collapsed) {
            c.setOnClickListener(v -> toggleEscExpand(uuid));
            return c;
        }

        String reason = js(o, "reason");
        if (!reason.isEmpty()) {
            TextView rv = new TextView(this);
            rv.setText("📝 Alasan: " + reason);
            rv.setTextColor(C_TEXT);
            rv.setTextSize(13f);
            rv.setPadding(0, dp(4), 0, dp(2));
            c.addView(rv);
        }
        final String trx = js(o, "transaction_uuid");
        if (!trx.isEmpty()) {
            String rc = js(o, "receipt_no");
            TextView ov = new TextView(this);
            ov.setText("🧾 Pesanan " + (rc.isEmpty() ? "terkait" : rc) + " — ketuk untuk membuka");
            ov.setTextColor(C_BLUE);
            ov.setTextSize(13f);
            ov.setPadding(0, dp(2), 0, dp(2));
            ov.setOnClickListener(v -> openOrderUuid(o));
            c.addView(ov);
        }
        if (!js(o, "brief").isEmpty()) {
            TextView bv = new TextView(this);
            bv.setText("📋 Ringkasan otomatis tersedia — ketuk 🔍 Detail");
            bv.setTextColor(C_MUTED);
            bv.setTextSize(12f);
            c.addView(bv);
        }

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setPadding(0, dp(8), 0, 0);
        row1.addView(actionButton("🔍 Detail", true, v -> showEscalationDetail(o)), weight());
        row1.addView(actionButton("💬 Chat", !phone.isEmpty() || !trx.isEmpty(), v -> chatPromise(o)), weight());
        c.addView(row1);
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.addView(actionButton("🧾 Buka Pesanan", !trx.isEmpty(), v -> openOrderUuid(o)), weight());
        if (open) row2.addView(actionButton("✅ Tandai Selesai", true, v -> resolveStaffEscalation(o)), weight());
        c.addView(row2);

        c.setOnClickListener(v -> showEscalationDetail(o));
        return c;
    }

    private void chatPromise(org.json.JSONObject o) {
        IssueReminder.markEscalationSeen(this, js(o, "uuid"));
        showChatChooser(js(o, "customer_name"), false, js(o, "transaction_uuid"), js(o, "customer_phone"), js(o, "wa_account"));
    }

    private void toggleEscExpand(String uuid) {
        if (!escExpanded.remove(uuid)) escExpanded.add(uuid);
        render();
    }

    /** 🔍 Rincian janji ke tim: akun WA, pelanggan, alasan, ringkasan otomatis + saran untuk staf. */
    private void showEscalationDetail(final org.json.JSONObject o) {
        final String uuid = js(o, "uuid");
        IssueReminder.markEscalationSeen(this, uuid);
        if (newUi) {
            showPromiseSheet(o);
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(escHeadline(o)).append("\n\n");
        sb.append("👤 ").append(escCustomer(o));
        String phone = js(o, "customer_phone");
        if (!phone.isEmpty()) sb.append(" — ").append(phone);
        sb.append('\n');
        String acc = js(o, "wa_account");
        if (!acc.isEmpty()) sb.append("📱 Akun WA: ").append(acc).append('\n');
        String rc = js(o, "receipt_no");
        if (!js(o, "transaction_uuid").isEmpty()) sb.append("🧾 Pesanan: ").append(rc.isEmpty() ? "terkait" : rc).append('\n');
        String when = Ts.local(js(o, "created_at"));
        if (!when.isEmpty()) sb.append("🕒 Dilaporkan: ").append(when.length() >= 16 ? when.substring(0, 16) : when).append('\n');
        String reason = js(o, "reason");
        if (!reason.isEmpty()) sb.append("\n📝 Alasan:\n").append(reason).append('\n');
        String brief = js(o, "brief");
        if (!brief.isEmpty()) sb.append('\n').append(brief).append('\n');
        if (IssueReminder.isEscalationOpen(o)) {
            sb.append(staffSuggestions(reason + " " + brief));
        } else {
            String by = js(o, "resolved_by_name");
            String note = js(o, "resolve_note");
            sb.append("\n✅ Selesai").append(by.isEmpty() ? "" : " oleh " + by).append(note.isEmpty() ? "" : "\n📝 " + note);
        }
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("🤝 " + escCustomer(o))
                .setMessage(sb.toString().trim())
                .setNegativeButton("Tutup", null);
        if (!js(o, "transaction_uuid").isEmpty()) b.setPositiveButton("🧾 Buka Pesanan", (d, w) -> openOrderUuid(o));
        if (IssueReminder.isEscalationOpen(o)) b.setNeutralButton("✅ Selesai", (d, w) -> resolveStaffEscalation(o));
        b.show();
    }

    /** Nama pelanggan janji ke tim → detail pelanggan (bila sudah ada di HP ini). */
    private void openCustomerUuid(org.json.JSONObject o) {
        IssueReminder.markEscalationSeen(this, js(o, "uuid"));
        String cu = js(o, "customer_uuid");
        com.crowja.damiupos.model.Customer c = cu.isEmpty() ? null
                : new com.crowja.damiupos.db.CustomerDao(DatabaseHelper.getInstance(this)).getBySyncUuid(cu);
        if (c == null) {
            Toast.makeText(this, cu.isEmpty() ? "Pelanggan belum terdaftar — hubungi lewat 💬 Chat WA." : "Pelanggan ini belum ada di HP ini.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(new Intent(this, CustomerDetailActivity.class).putExtra("customer_id", c.getId()));
    }

    /**
     * Link pesanan (order.airfrez.com/pesanan/{uuid}) → pesanan di app, sama seperti {@link DeepLinkActivity}: masih
     * berjalan di HP ini → Antrian Delivery; sudah selesai → struknya; bukan di HP ini → Chat Pesanan dari server.
     */
    private void openOrderUuid(org.json.JSONObject o) {
        IssueReminder.markEscalationSeen(this, js(o, "uuid"));
        String uuid = js(o, "transaction_uuid");
        if (uuid.isEmpty()) return;
        long id = dao.getIdBySyncUuid(uuid);
        Transaction t = null;
        if (id > 0) {
            try { t = dao.getById(id); } catch (Throwable ignored) { }
        }
        boolean done = t != null && t.getDeliveryDoneAt() != null && !t.getDeliveryDoneAt().trim().isEmpty();
        if (t != null && !done) {
            startActivity(new Intent(this, DeliveryQueueActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(DeliveryQueueActivity.EXTRA_FOCUS_TRX_ID, id));
        } else if (t != null) {
            startActivity(new Intent(this, ReceiptActivity.class).putExtra(ReceiptActivity.EXTRA_TRANSACTION_ID, id));
        } else {
            startActivity(new Intent(this, ChatLogActivity.class)
                    .putExtra(ChatLogActivity.EXTRA_MODE, ChatLogActivity.MODE_ORDER)
                    .putExtra(ChatLogActivity.EXTRA_TRANSACTION_UUID, uuid)
                    .putExtra(ChatLogActivity.EXTRA_CUSTOMER_NAME, js(o, "customer_name")));
        }
    }

    /** ✅ Janji ke tim sudah ditangani — catatan opsional (mis. "2 galon sisanya diantar sore"). */
    private void resolveStaffEscalation(final org.json.JSONObject o) {
        final String uuid = js(o, "uuid");
        final EditText note = new EditText(this);
        note.setHint("Catatan penanganan (opsional)");
        note.setSingleLine(false);
        note.setMaxLines(4);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(20), dp(4), dp(20), 0);
        wrap.addView(note, new LinearLayout.LayoutParams(-1, -2));
        new AlertDialog.Builder(this)
                .setTitle("✅ Tandai selesai — " + escCustomer(o))
                .setMessage(escHeadline(o))
                .setView(wrap)
                .setPositiveButton("Selesai", (d, w) -> sendEscalationResolve(uuid, note.getText().toString()))
                .setNegativeButton("Batal", null)
                .show();
    }

    private void sendEscalationResolve(final String uuid, final String note) {
        final com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        if (!cfg.isEnrolled()) {
            Toast.makeText(this, "Perangkat belum terhubung ke server.", Toast.LENGTH_SHORT).show();
            return;
        }
        final String staffUuid = com.crowja.damiupos.sync.LocationReporter.currentStaffUuid(this);
        final String me = new SettingsDao(DatabaseHelper.getInstance(this)).getCurrentUserName();
        new Thread(() -> {
            String err = null;
            try {
                new com.crowja.damiupos.sync.SyncApi(cfg).escalationResolve(uuid, note, staffUuid);
            } catch (com.crowja.damiupos.sync.SyncApi.SyncException se) {
                String m = se.serverMessage();
                err = m != null && !m.isEmpty() ? m : "Gagal menandai (kode " + se.code + ").";
            } catch (Exception e) {
                err = "Gagal menandai — periksa koneksi internet.";
            }
            final String fErr = err;
            if (fErr == null) {
                IssueReminder.markEscalationSeen(getApplicationContext(), uuid);
                IssueReminder.markEscalationResolved(getApplicationContext(), uuid, me);
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (fErr != null) {
                    Toast.makeText(this, fErr, Toast.LENGTH_LONG).show();
                    return;
                }
                Toast.makeText(this, "✅ Janji ke tim ditandai selesai", Toast.LENGTH_SHORT).show();
                load();
                render();
                IssueReminder.refreshAsync(this, true, () -> runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    load();
                    render();
                }));
            });
        }).start();
    }

    // ------------------------------------------------------------------ semua perangkat + pencarian

    private void styleScope() {
        if (btnLocal == null) return;
        btnLocal.setAlpha(remoteMode ? 0.55f : 1f);
        btnRemote.setAlpha(remoteMode ? 1f : 0.55f);
        btnLocal.setTypeface(null, remoteMode ? Typeface.NORMAL : Typeface.BOLD);
        btnRemote.setTypeface(null, remoteMode ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void setRemote(boolean on) {
        if (remoteMode == on) return;
        remoteMode = on;
        currentDay = null;
        styleScope();
        load();
        render();
        if (on) loadRemote();
    }

    /** Cocok dengan kata kunci: nama, struk, telepon, perangkat, atau slug/nama produk. */
    private boolean matches(Transaction t) {
        StringBuilder sb = new StringBuilder();
        sb.append(t.getCustomerName()).append(' ').append(t.getCustomerPhone()).append(' ').append(t.getReceiptNo());
        String[] rm = remoteMeta.get(t);
        if (rm != null && rm[2] != null) sb.append(' ').append(rm[2]);
        if (t.getItems() != null) {
            for (TransactionItem it : t.getItems()) {
                if (it == null) continue;
                sb.append(' ').append(it.productName);
                com.crowja.damiupos.model.Product p = productsById.get(it.productId);
                if (p != null && p.getSlug() != null) sb.append(' ').append(p.getSlug());
            }
        }
        return sb.toString().toLowerCase(Locale.ROOT).contains(query);
    }

    /** Muat komplain & masalah pesanan SEMUA perangkat cabang dari server. */
    private void loadRemote() {
        if (remoteLoading) return;
        final com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        if (!cfg.isEnrolled()) {
            Toast.makeText(this, "Perangkat belum terhubung ke server.", Toast.LENGTH_SHORT).show();
            return;
        }
        remoteLoading = true;
        final String staffUuid = com.crowja.damiupos.sync.LocationReporter.currentStaffUuid(this);
        new Thread(() -> {
            org.json.JSONArray arr = null;
            org.json.JSONArray issues = null;
            String err = null;
            try {
                org.json.JSONObject res = new com.crowja.damiupos.sync.SyncApi(cfg).adminComplaints(staffUuid);
                arr = res.optJSONArray("complaints");
                issues = res.optJSONArray("issues");
            } catch (com.crowja.damiupos.sync.SyncApi.SyncException se) {
                String m = se.serverMessage();
                err = m != null && !m.isEmpty() ? m : "Gagal memuat komplain (kode " + se.code + ").";
            } catch (Exception e) {
                err = "Gagal memuat komplain — periksa koneksi internet.";
            }
            final org.json.JSONArray fArr = arr;
            final org.json.JSONArray fIssues = issues;
            final String fErr = err;
            runOnUiThread(() -> {
                remoteLoading = false;
                if (isFinishing() || isDestroyed()) return;
                remoteError = fErr;
                if (fErr != null) {
                    Toast.makeText(this, fErr, Toast.LENGTH_LONG).show();
                } else {
                    remoteAll.clear();
                    remoteMeta.clear();
                    remoteNotes.clear();
                    parseRemote(fArr);
                    parseRemote(fIssues);
                }
                load();
                render();
                fetchOrderedToday();
            });
        }).start();
    }

    private void parseRemote(org.json.JSONArray arr) {
        for (int i = 0; arr != null && i < arr.length(); i++) {
            org.json.JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Transaction t = new Transaction();
            t.setId(-1L);
            t.setCustomerName(o.optString("customer_name", "Pelanggan"));
            t.setCustomerPhone(nz(o.optString("customer_phone", "")));
            t.setCustomerAddress(nz(o.optString("customer_address", "")));
            t.setReceiptNo(nz(o.optString("receipt_no", "")));
            t.setTotalHarga(o.optDouble("total", 0d));
            t.setJumlahGalon(o.optInt("galon", 0));
            t.setPaymentMethod(nz(o.optString("payment_method", "")));
            t.setDeliveryStatus(nz(o.optString("delivery_status", "")));
            t.setDeliveryDoneAt(nz(o.optString("delivery_done_at", "")));
            t.setTanggal(nz(o.optString("tanggal", "")));
            t.setComplainedAt(nz(o.optString("complained_at", "")));
            t.setComplaintLastInboundAt(nz(o.optString("complaint_last_inbound_at", "")));
            t.setComplaintResolvedAt(nz(o.optString("complaint_resolved_at", "")));
            t.setDeliveryDestName(nz(o.optString("dest_name", "")));
            t.setCatatan(nz(o.optString("note", "")));
            List<TransactionItem> items = new ArrayList<>();
            org.json.JSONArray ia = o.optJSONArray("items");
            for (int k = 0; ia != null && k < ia.length(); k++) {
                org.json.JSONObject it = ia.optJSONObject(k);
                if (it == null) continue;
                String slug = it.optString("slug", "");
                items.add(new TransactionItem(0L, slug, (int) Math.round(it.optDouble("qty", 0)), 0d));
                String color = it.optString("color", "");
                if (!slug.isEmpty() && !color.isEmpty() && !"null".equals(color)) {
                    try {
                        slugColors.put(slug.toUpperCase(Locale.ROOT), android.graphics.Color.parseColor(color));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
            t.setItems(items);
            if (!o.isNull("issue_summary")) {
                remoteNotes.put(o.optString("uuid", ""), TransactionDao.problemNoteOf(o.optString("issue_summary", "")));
                if (!isComplaintOrder(t)) t.setDeliveryQueuedAt(nz(o.optString("issue_at", "")));   // dasar hari & "Sejak jam" kartu
            }
            remoteMeta.put(t, new String[]{o.optString("uuid", ""), nz(o.optString("customer_uuid", "")), nz(o.optString("device_name", "")), nz(o.optString("duty", ""))});
            remoteAll.add(t);
        }
    }

    private static String nz(String s) {
        return s == null || "null".equals(s) ? "" : s;
    }

    /** Nama pelanggan diketuk → detail pelanggan (kalau pelanggannya belum ada di HP ini, diberi tahu). */
    private void openCustomer(Transaction t) {
        IssueReminder.markSeen(this, t);
        long id = t.getCustomerId();
        String[] rm = remoteMeta.get(t);
        if (rm != null) {
            com.crowja.damiupos.model.Customer c = rm[1].isEmpty() ? null
                    : new com.crowja.damiupos.db.CustomerDao(DatabaseHelper.getInstance(this)).getBySyncUuid(rm[1]);
            id = c != null ? c.getId() : -1L;
        }
        if (id <= 0L) {
            Toast.makeText(this, "Pelanggan ini belum ada di HP ini.", Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(new Intent(this, CustomerDetailActivity.class).putExtra("customer_id", id));
    }

    /** Detail ringkas order dari perangkat lain (tak ada di antrean HP ini). */
    private void showRemoteDetail(Transaction t) {
        StringBuilder sb = new StringBuilder();
        sb.append("👤 ").append(t.getCustomerName()).append('\n');
        if (t.getCustomerPhone() != null && !t.getCustomerPhone().isEmpty()) sb.append("📞 ").append(t.getCustomerPhone()).append('\n');
        if (t.getCustomerAddress() != null && !t.getCustomerAddress().isEmpty()) sb.append("📍 ").append(t.getCustomerAddress()).append('\n');
        if (t.getDeliveryDestName() != null && !t.getDeliveryDestName().isEmpty()) sb.append("🚩 Kirim ke: ").append(t.getDeliveryDestName()).append('\n');
        String[] rm = remoteMeta.get(t);
        if (rm != null && !rm[2].isEmpty()) sb.append("📱 Perangkat: ").append(rm[2]).append('\n');
        if (t.getReceiptNo() != null && !t.getReceiptNo().isEmpty()) sb.append("🧾 ").append(t.getReceiptNo()).append('\n');
        sb.append("\nPesanan:\n").append(itemsText(t)).append('\n');
        sb.append("Total: Rp ").append(nf.format(Math.round(t.getTotalHarga()))).append('\n');
        if (t.getPaymentMethod() != null && !t.getPaymentMethod().isEmpty()) sb.append("Pembayaran: ").append(t.getPaymentMethod()).append('\n');
        sb.append("\nStatus: ").append(t.getDeliveryStatus() == null || t.getDeliveryStatus().isEmpty() ? "-" : t.getDeliveryStatus()).append('\n');
        String done = Ts.local(t.getDeliveryDoneAt());
        if (!done.isEmpty()) sb.append("Selesai: ").append(done).append('\n');
        if (isComplaintOrder(t)) sb.append("Komplain: ").append(Ts.local(t.getComplainedAt())).append('\n');
        String last = Ts.local(t.getComplaintLastInboundAt());
        if (!last.isEmpty()) sb.append("Pesan terakhir pelanggan: ").append(last).append('\n');
        if (t.getCatatan() != null && !t.getCatatan().trim().isEmpty()) sb.append("\nCatatan:\n").append(t.getCatatan().trim());
        new AlertDialog.Builder(this).setTitle("Detail Order — " + t.getCustomerName()).setMessage(sb.toString())
                .setPositiveButton("Tutup", null)
                .setNeutralButton(isComplaintOrder(t) ? "💬 Log Komplain" : "💬 Chat Pesanan", (d, w) -> openComplaintChat(t))
                .show();
    }

    private TextView header(String s) {
        TextView h = new TextView(this);
        h.setText(newUi ? IssueCardLogic.plain(s).replace(" — ", ", ") : s);
        h.setTextColor(C_TEXT);
        h.setTextSize(newUi ? 14f : 13f);
        h.setTypeface(null, Typeface.BOLD);
        h.setPadding(dp(4), dp(12), dp(4), dp(4));
        return h;
    }

    // ------------------------------------------------------------------ kartu

    private final Map<Long, com.crowja.damiupos.model.Product> productsById = new java.util.HashMap<>();
    private final Map<String, com.crowja.damiupos.model.Product> productsByName = new java.util.HashMap<>();

    private void loadProducts() {
        productsById.clear();
        productsByName.clear();
        for (com.crowja.damiupos.model.Product p : new com.crowja.damiupos.db.ProductDao(DatabaseHelper.getInstance(this)).getAll()) {
            productsById.put(p.getId(), p);
            if (p.getName() != null) productsByName.put(p.getName().trim().toLowerCase(Locale.ROOT), p);
        }
    }

    /** Baris badge slug produk berwarna ("MIN ×2") — sama dengan kartu transaksi. */
    private View slugBadges(Transaction t) {
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(6), 0, dp(2));
        List<TransactionItem> items = t.getItems();
        if (items == null || items.isEmpty()) {
            items = new ArrayList<>();
            items.add(new TransactionItem(0L, null, t.getJumlahGalon(), 0d));
        }
        int[] palette = {0xFF1976D2, 0xFF388E3C, 0xFFE64A19, 0xFF7B1FA2, 0xFF00838F, 0xFFC2185B, 0xFFF9A825, 0xFF5D4037};
        for (TransactionItem it : items) {
            if (it == null) continue;
            com.crowja.damiupos.model.Product p = productsById.get(it.productId);
            if (p == null && it.productName != null) p = productsByName.get(it.productName.trim().toLowerCase(Locale.ROOT));
            String label = p != null && p.getSlug() != null && !p.getSlug().trim().isEmpty() ? p.getSlug().trim()
                    : (it.productName != null && !it.productName.isEmpty() ? it.productName : "Galon");
            int bg = palette[((it.productName == null ? "" : it.productName).hashCode() & 0x7fffffff) % palette.length];
            try {
                if (p != null && p.getColor() != null && !p.getColor().isEmpty()) bg = android.graphics.Color.parseColor(p.getColor());
            } catch (IllegalArgumentException ignored) {
            }
            Integer remoteColor = slugColors.get(label.toUpperCase(Locale.ROOT));
            if (p == null && remoteColor != null) bg = remoteColor;
            double lum = (0.299 * android.graphics.Color.red(bg) + 0.587 * android.graphics.Color.green(bg)
                    + 0.114 * android.graphics.Color.blue(bg)) / 255.0;
            TextView chip = new TextView(this);
            chip.setText(label + " ×" + it.jumlah);
            chip.setTextSize(12f);
            chip.setTypeface(null, Typeface.BOLD);
            chip.setTextColor(lum > 0.65 ? 0xFF1A1A1A : 0xFFFFFFFF);
            chip.setPadding(dp(8), dp(3), dp(8), dp(3));
            android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
            gd.setCornerRadius(dp(10));
            gd.setColor(bg);
            chip.setBackground(gd);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMarginEnd(dp(6));
            row.addView(chip, lp);
        }
        hs.addView(row);
        return hs;
    }

    private String itemsText(Transaction t) {
        StringBuilder items = new StringBuilder();
        if (t.getItems() != null) {
            for (TransactionItem it : t.getItems()) {
                if (it == null) continue;
                if (items.length() > 0) items.append(", ");
                items.append(it.productName != null ? it.productName : "Produk").append(" ×").append(it.jumlah);
            }
        }
        if (items.length() == 0) items.append(t.getJumlahGalon()).append(" galon");
        return items.toString();
    }

    private View card(final Transaction t, final boolean active) {
        if (newUi) return newCard(t, active);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(10));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(active ? 0xFFFFF3F3 : 0xFFF1F8E9);   // aktif: merah muda · selesai: hijau muda
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(active ? 2 : 1), active ? C_RED : 0xFF81C784);
        c.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(4), 0, dp(4));
        c.setLayoutParams(lp);

        TextView name = new TextView(this);
        final boolean unseen = !remoteMode && IssueReminder.isUnseen(this, t);
        name.setText((unseen ? "🆕 " : "") + (isComplaintOrder(t) ? "😠 " : "⚠️ ") + (t.getCustomerName() != null && !t.getCustomerName().isEmpty() ? t.getCustomerName() : "Pelanggan"));
        name.setTextColor(C_BLUE);
        name.setTextSize(16f);
        name.setTypeface(null, Typeface.BOLD);
        name.setPaintFlags(name.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        name.setOnClickListener(v -> openCustomer(t));   // → detail pelanggan
        // Komplain SELESAI diringkas (nama + badge produk); aktif selalu penuh — komplain yang terpicu lagi otomatis membesar.
        final String key = uuidOf(t) == null ? "" : uuidOf(t);
        final boolean collapsed = !active && !expanded.contains(key);
        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        nameRow.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        if (!active) {
            TextView chev = new TextView(this);
            chev.setText(collapsed ? "▾" : "▴");
            chev.setTextSize(20f);
            chev.setTextColor(C_GREEN);
            chev.setPadding(dp(12), 0, dp(4), 0);
            chev.setOnClickListener(v -> toggleExpand(key));
            nameRow.addView(chev);
        }
        c.addView(nameRow);
        final String[] rm = remoteMeta.get(t);
        if (!collapsed && rm != null && rm[2] != null && !rm[2].isEmpty()) {
            TextView dev = new TextView(this);
            dev.setText("📱 " + rm[2]);
            dev.setTextColor(C_MUTED);
            dev.setTextSize(12f);
            c.addView(dev);
        }

        c.addView(slugBadges(t));
        if (collapsed) {
            c.setOnClickListener(v -> toggleExpand(key));   // ketuk kartu ringkas untuk membuka
            return c;
        }
        String time = Ts.hm(activityAt(t));
        String carried = carriedText(t);
        TextView meta = new TextView(this);
        meta.setText("Rp " + nf.format(Math.round(t.getTotalHarga()))
                + (t.getReceiptNo() != null && !t.getReceiptNo().isEmpty() ? " · 🧾 " + t.getReceiptNo() : "")
                + (time.isEmpty() ? "" : "\n🕒 " + (isComplaintOrder(t) ? "Komplain terakhir" : "Sejak") + " jam " + time + carried));
        meta.setTextColor(C_MUTED);
        meta.setTextSize(13f);
        meta.setPadding(0, dp(4), 0, dp(4));
        c.addView(meta);
        String handler = handlerLine(t);
        if (!handler.isEmpty()) {
            TextView hv = new TextView(this);
            hv.setText(handler);
            hv.setTextColor(handler.startsWith("✅") ? 0xFF2E7D32 : 0xFFBF360C);
            hv.setTextSize(13f);
            hv.setTypeface(null, Typeface.BOLD);
            hv.setPadding(0, 0, 0, dp(4));
            c.addView(hv);
        }

        final boolean pendingOrder = Transaction.DELIVERY_PENDING.equals(t.getDeliveryStatus())
                || Transaction.DELIVERY_TERTUNDA.equals(t.getDeliveryStatus());
        if (orderedKnown) {
            boolean ordered = orderedToday.contains(uuidOf(t));
            TextView oi = new TextView(this);
            oi.setText(ordered ? "🛒 Sudah order hari ini" : "⚪ Belum order hari ini");
            oi.setTextColor(ordered ? C_GREEN : C_MUTED);
            oi.setTextSize(13f);
            oi.setTypeface(null, Typeface.BOLD);
            oi.setPadding(0, 0, 0, dp(2));
            c.addView(oi);
        }
        if (t.getProblemNote() != null && !t.getProblemNote().isEmpty()) {
            TextView pn = new TextView(this);
            pn.setText(t.getProblemNote());
            pn.setTextColor(0xFFE65100);
            pn.setTextSize(13f);
            pn.setTypeface(null, Typeface.BOLD);
            pn.setPadding(0, dp(2), 0, dp(4));
            c.addView(pn);
        }
        if (active && isComplaintOrder(t) && TransactionDao.isComplaintActive(t)) {
            TextView status = new TextView(this);
            status.setText(pendingOrder ? "⏳ Aktif — selesaikan pesanan ini untuk menutup komplain"
                    : "🔁 Aktif — pelanggan komplain setelah pesanan selesai");
            status.setTextColor(C_RED);
            status.setTextSize(13f);
            status.setTypeface(null, Typeface.BOLD);
            c.addView(status);
        }

        // Aksi: 2 × 2 tombol.
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setPadding(0, dp(8), 0, 0);
        row1.addView(actionButton("🔍 Detail", true, v -> showIssueDetail(t)), weight());
        row1.addView(actionButton("💬 Chat", true, v -> chooseChat(t)), weight());
        c.addView(row1);
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        boolean pending = Transaction.DELIVERY_PENDING.equals(t.getDeliveryStatus());
        if (rm == null) {   // rit & sejalur hanya untuk order di antrean perangkat ini
            row2.addView(actionButton("➕ Tambah ke Rit", pending, v -> addToRit(t)), weight());
            row2.addView(actionButton("🛣️ Kirim Sejalur", pending, v -> sejalur(t)), weight());
            c.addView(row2);
        }
        if (t.getProblemNote() != null && !t.getProblemNote().isEmpty()) {
            LinearLayout rowP = new LinearLayout(this);
            rowP.setOrientation(LinearLayout.HORIZONTAL);
            rowP.addView(actionButton("✅ Masalah Selesai", true, v -> resolveEscalation(t)), weight());
            c.addView(rowP);
        }
        if (active && isComplaintOrder(t) && TransactionDao.isComplaintActive(t)) {
            LinearLayout row3 = new LinearLayout(this);
            row3.setOrientation(LinearLayout.HORIZONTAL);
            row3.addView(actionButton("✅ Tandai Ditangani", true, v -> resolve(t)), weight());
            c.addView(row3);
        }

        c.setOnClickListener(v -> showIssueDetail(t));   // area kosong kartu → popup detail masalah/komplain
        return c;
    }

    /** Masalah lama yang ikut pindah ke hari ini karena belum ditangani. */
    private String carriedText(Transaction t) {
        String at = Ts.local(activityAt(t));
        if (remoteMode || !isActive(t) || at.length() < 10
                || at.substring(0, 10).compareTo(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date())) >= 0) return "";
        return " · pindahan " + com.crowja.damiupos.util.DeliveryNavLogic.dayMonth(at);
    }

    private void toggleExpand(String key) {
        if (!expanded.remove(key)) expanded.add(key);
        render();
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        p.setMargins(dp(2), 0, dp(2), 0);
        return p;
    }

    private MaterialButton actionButton(String text, boolean enabled, View.OnClickListener l) {
        MaterialButton b = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12f);
        b.setTextColor(C_BLUE);
        b.setInsetTop(0);
        b.setInsetBottom(0);
        b.setMaxLines(1);
        b.setEnabled(enabled);
        b.setAlpha(enabled ? 1f : 0.45f);
        b.setOnClickListener(l);
        return b;
    }

    // ------------------------------------------------------------------ aksi

    /** Tanya server pelanggan mana yang sudah order lagi hari ini (lintas perangkat); gagal = indikator tak tampil. */
    private void fetchOrderedToday() {
        if (orderedLoading) return;
        final com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        if (!cfg.isEnrolled()) return;
        final org.json.JSONArray rows = new org.json.JSONArray();
        com.crowja.damiupos.db.CustomerDao cd = new com.crowja.damiupos.db.CustomerDao(DatabaseHelper.getInstance(this));
        List<Transaction> source = new ArrayList<>();
        for (List<Transaction> l : byDay.values()) source.addAll(l);
        for (Transaction t : source) {
            String[] rm = remoteMeta.get(t);
            String tu = uuidOf(t);
            String cu = rm != null ? rm[1] : (t.getCustomerId() > 0 ? cd.getSyncUuidById(t.getCustomerId()) : null);
            if (tu == null || tu.isEmpty() || rows.length() >= 600) continue;
            try {
                rows.put(new org.json.JSONObject().put("t", tu).put("c", cu == null ? "" : cu));
            } catch (Exception ignored) {
            }
        }
        if (rows.length() == 0) return;
        orderedLoading = true;
        new Thread(() -> {
            java.util.Set<String> got = null;
            try {
                org.json.JSONObject res = new com.crowja.damiupos.sync.SyncApi(cfg).complaintsOrderedToday(rows);
                org.json.JSONArray a = res.optJSONArray("ordered");
                got = new java.util.HashSet<>();
                for (int i = 0; a != null && i < a.length(); i++) got.add(a.optString(i));
            } catch (Exception ignored) {
            }
            final java.util.Set<String> fGot = got;
            runOnUiThread(() -> {
                orderedLoading = false;
                if (isFinishing() || isDestroyed() || fGot == null) return;
                orderedToday.clear();
                orderedToday.addAll(fGot);
                orderedKnown = true;
                render();
            });
        }).start();
    }

    // ------------------------------------------------------------------ admin: bersihkan komplain

    private void chooseClear() {
        final String[] opts = {"Hari ini", "Pilih tanggal…", "Rentang tanggal…", "Semua waktu"};
        new AlertDialog.Builder(this).setTitle("🧹 Bersihkan komplain aktif")
                .setItems(opts, (d, which) -> {
                    SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                    if (which == 0) {
                        String today = f.format(new Date());
                        confirmClear("range", today, today, "hari ini");
                    } else if (which == 1) {
                        pickDate("Pilih tanggal", ymd -> confirmClear("range", ymd, ymd, ymd));
                    } else if (which == 2) {
                        pickDate("Dari tanggal", from -> pickDate("Sampai tanggal", to -> {
                            if (to.compareTo(from) < 0) {
                                Toast.makeText(this, "Tanggal akhir sebelum tanggal awal.", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            confirmClear("range", from, to, from + " s/d " + to);
                        }));
                    } else {
                        confirmClear("all", null, null, "SEMUA waktu");
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private interface DatePicked { void on(String ymd); }

    private void pickDate(String title, final DatePicked cb) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        android.app.DatePickerDialog dlg = new android.app.DatePickerDialog(this, (view, y, m, d) ->
                cb.on(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)),
                c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH));
        dlg.setTitle(title);
        dlg.show();
    }

    /** Dua langkah: hitung dulu (pratinjau), lalu minta konfirmasi sebelum membersihkan. */
    private void confirmClear(final String scope, final String from, final String to, final String label) {
        final com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        if (!cfg.isEnrolled()) {
            Toast.makeText(this, "Perangkat belum terhubung ke server.", Toast.LENGTH_SHORT).show();
            return;
        }
        final String staffUuid = com.crowja.damiupos.sync.LocationReporter.currentStaffUuid(this);
        callClear(cfg, scope, from, to, true, staffUuid, count -> {
            if (count <= 0) {
                Toast.makeText(this, "Tidak ada komplain aktif untuk " + label + ".", Toast.LENGTH_LONG).show();
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle("Bersihkan " + count + " komplain?")
                    .setMessage(count + " komplain aktif (" + label + ") ditandai ditangani di SEMUA perangkat. "
                            + "Komplain tidak dihapus dan aktif lagi bila pelanggan menulis lagi.")
                    .setPositiveButton("Ya, bersihkan", (d, w) -> callClear(cfg, scope, from, to, false, staffUuid, n -> {
                        Toast.makeText(this, "🧹 " + n + " komplain dibersihkan.", Toast.LENGTH_LONG).show();
                        com.crowja.damiupos.sync.SyncScheduler.syncNow(getApplicationContext());
                        if (remoteMode) loadRemote();
                        load();
                        render();
                    }))
                    .setNegativeButton("Batal", null)
                    .show();
        });
    }

    private interface CountCb { void on(int count); }

    private void callClear(final com.crowja.damiupos.sync.SyncSettings cfg, final String scope, final String from, final String to,
                           final boolean preview, final String staffUuid, final CountCb cb) {
        new Thread(() -> {
            int count = -1;
            String err = null;
            try {
                count = new com.crowja.damiupos.sync.SyncApi(cfg).adminComplaintsClear(scope, from, to, preview, staffUuid).optInt("count", 0);
            } catch (com.crowja.damiupos.sync.SyncApi.SyncException se) {
                String m = se.serverMessage();
                err = m != null && !m.isEmpty() ? m : "Gagal (kode " + se.code + ").";
            } catch (Exception e) {
                err = "Gagal — periksa koneksi internet.";
            }
            final int fc = count;
            final String fe = err;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (fe != null) Toast.makeText(this, fe, Toast.LENGTH_LONG).show();
                else cb.on(fc);
            });
        }).start();
    }

    private String uuidOf(Transaction t) {
        String[] rm = remoteMeta.get(t);
        return rm != null ? rm[0] : dao.getSyncUuidById(t.getId());
    }

    /** ✅ Komplain pada pesanan yang sudah selesai ditandai ditangani; aktif lagi bila pelanggan menulis lagi. */
    private void resolve(final Transaction t) {
        final String uuid = uuidOf(t);
        if (uuid == null || uuid.isEmpty()) {
            Toast.makeText(this, "Transaksi ini belum tersinkron ke server", Toast.LENGTH_SHORT).show();
            return;
        }
        final com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        if (!cfg.isEnrolled()) {
            Toast.makeText(this, "Perangkat belum terhubung ke server.", Toast.LENGTH_SHORT).show();
            return;
        }
        final String staffUuid = com.crowja.damiupos.sync.LocationReporter.currentStaffUuid(this);
        new Thread(() -> {
            String err = null;
            try {
                new com.crowja.damiupos.sync.SyncApi(cfg).complaintResolve(uuid, staffUuid);
            } catch (com.crowja.damiupos.sync.SyncApi.SyncException se) {
                String m = se.serverMessage();
                err = m != null && !m.isEmpty() ? m : "Gagal menandai (kode " + se.code + ").";
            } catch (Exception e) {
                err = "Gagal menandai — periksa koneksi internet.";
            }
            final String fErr = err;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (fErr != null) {
                    Toast.makeText(this, fErr, Toast.LENGTH_LONG).show();
                    return;
                }
                SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
                iso.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                if (remoteMeta.get(t) == null) dao.setComplaintResolvedLocal(t.getId(), iso.format(new Date()));
                Toast.makeText(this, "✅ Komplain ditandai ditangani", Toast.LENGTH_SHORT).show();
                if (remoteMeta.get(t) != null) {
                    t.setComplaintResolvedAt(iso.format(new Date()));   // cermin langsung; server tetap sumber kebenaran
                    loadRemote();
                }
                load();
                render();
            });
        }).start();
    }

    /** ✅ Eskalasi AI pada pesanan ini sudah ditangani. */
    private void resolveEscalation(final Transaction t) {
        final String uuid = uuidOf(t);
        if (uuid == null || uuid.isEmpty()) return;
        final com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        final String staffUuid = com.crowja.damiupos.sync.LocationReporter.currentStaffUuid(this);
        new Thread(() -> {
            String err = null;
            try {
                new com.crowja.damiupos.sync.SyncApi(cfg).issueResolve(uuid, staffUuid);
            } catch (com.crowja.damiupos.sync.SyncApi.SyncException se) {
                String m = se.serverMessage();
                err = m != null && !m.isEmpty() ? m : "Gagal menandai (kode " + se.code + ").";
            } catch (Exception e) {
                err = "Gagal menandai — periksa koneksi internet.";
            }
            final String fErr = err;
            if (fErr == null) IssueReminder.dropEscalation(getApplicationContext(), uuid);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (fErr != null) {
                    Toast.makeText(this, fErr, Toast.LENGTH_LONG).show();
                    return;
                }
                t.setProblemNote(null);
                remoteNotes.remove(uuid);
                if (remoteMode) loadRemote();
                Toast.makeText(this, "✅ Masalah ditandai selesai", Toast.LENGTH_SHORT).show();
                load();
                render();
            });
        }).start();
    }

    /** Chat komplain = percakapan TERBARU pelanggan → chat order terbarunya (bukan order lama yang jendelanya sudah tutup). */
    private String chatUuidOf(Transaction t) {
        String own = uuidOf(t);
        if (remoteMeta.get(t) != null) return own;
        String latest = dao.getLatestSaleUuidForCustomer(t.getCustomerId());
        return latest != null && !latest.isEmpty() ? latest : own;
    }

    private void openComplaintChat(Transaction t) {
        IssueReminder.markSeen(this, t);
        String uuid = chatUuidOf(t);
        if (uuid == null || uuid.isEmpty()) {
            Toast.makeText(this, "Transaksi ini belum tersinkron ke server", Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(new Intent(this, ChatLogActivity.class)
                .putExtra(ChatLogActivity.EXTRA_MODE, ChatLogActivity.MODE_ORDER)   // area kosong kartu → Chat Pesanan
                .putExtra(ChatLogActivity.EXTRA_TRANSACTION_UUID, uuid)
                .putExtra(ChatLogActivity.EXTRA_CUSTOMER_NAME, t.getCustomerName() != null ? t.getCustomerName() : ""));
    }

    /** 💬 Chat: pilih Chat Pesanan (chat WA order lewat server, bisa dibalas) atau Chat WA (aplikasi WhatsApp). */
    private void chooseChat(final Transaction t) {
        IssueReminder.markSeen(this, t);
        showChatChooser(t.getCustomerName(), isComplaintOrder(t), chatUuidOf(t), t.getCustomerPhone(), null);
    }

    /**
     * Pilihan chat: [😠 Chat Komplain — hanya untuk komplain] · 💬 Chat Pesanan (real-time, bisa dibalas) · Chat WA
     * (ikon resmi WhatsApp). Jenis non-komplain (Masalah, Janji Tim) tanpa pilihan Chat Komplain.
     */
    private void showChatChooser(String name, boolean complaint, final String orderUuid, final String phone,
                                 @androidx.annotation.Nullable final String waAccount) {
        final String custName = name != null ? name : "";
        if (newUi) {
            List<SheetRow> rows = new ArrayList<>();
            if (complaint) rows.add(new SheetRow(R.drawable.gj_ic_complaint, true, "Chat komplain", "Pesan yang berisi keluhan pelanggan",
                    () -> openChat(0, custName, orderUuid, phone, waAccount)));
            rows.add(new SheetRow(R.drawable.gj_ic_chat, true, "Chat pesanan", "Percakapan langsung, bisa dibalas",
                    () -> openChat(1, custName, orderUuid, phone, waAccount)));
            rows.add(new SheetRow(R.drawable.ic_whatsapp, false, "Chat WA", phone == null || phone.isEmpty() ? "Nomor belum tercatat" : "Buka di aplikasi WhatsApp",
                    () -> openChat(2, custName, orderUuid, phone, waAccount)));
            showSheet("Chat " + (custName.isEmpty() ? "pelanggan" : custName), rows);
            return;
        }
        // Kode pilihan: 0 = komplain, 1 = real-time, 2 = WhatsApp.
        final int[] codes = complaint ? new int[]{0, 1, 2} : new int[]{1, 2};
        final String[] labels = new String[codes.length];
        for (int i = 0; i < codes.length; i++) labels[i] = codes[i] == 2 ? "Chat WA" : "chat";
        android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, labels) {
            @Override
            public View getView(int pos, View convertView, android.view.ViewGroup parent) {
                TextView tv = (TextView) super.getView(pos, convertView, parent);
                tv.setTextSize(16f);
                tv.setCompoundDrawablePadding(dp(12));
                int position = codes[pos];
                if (position == 2) {
                    android.graphics.drawable.Drawable ic = androidx.core.content.ContextCompat.getDrawable(ComplaintListActivity.this, R.drawable.ic_whatsapp);
                    if (ic != null) {
                        ic = ic.mutate();
                        ic.setBounds(0, 0, dp(26), dp(26));
                        tv.setCompoundDrawables(ic, null, null, null);
                    }
                    tv.setText("Chat WA");
                } else {
                    tv.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0);
                    tv.setText(position == 0 ? "😠 Chat Komplain (pesan berisi komplain)" : "💬 Chat Pesanan (real-time)");
                }
                return tv;
            }
        };
        new AlertDialog.Builder(this)
                .setTitle("💬 Chat — " + (custName.isEmpty() ? "Pelanggan" : custName))
                .setAdapter(ad, (d, pos) -> openChat(codes[pos], custName, orderUuid, phone, waAccount))
                .setNegativeButton("Batal", null)
                .show();
    }

    /** Pilihan: 0 = komplain, 1 = pesanan (real-time), 2 = aplikasi WhatsApp. */
    private void openChat(int which, String custName, String orderUuid, String phone, @androidx.annotation.Nullable String waAccount) {
        if (which == 0 || which == 1) {
            if (orderUuid == null || orderUuid.isEmpty()) {
                // Eskalasi tanpa pesanan (mis. lead batal): buka riwayat chat WA akun agen + nomor
                // pelanggan langsung dari Bridge, bukan Chat Pesanan yang butuh transaksi.
                String jid = com.crowja.damiupos.wa.WaShare.waJid(phone);
                if (waAccount != null && !waAccount.isEmpty() && jid != null) {
                    startActivity(new Intent(this, WaChatActivity.class)
                            .putExtra(WaChatActivity.EXTRA_ACCOUNT, waAccount)
                            .putExtra(WaChatActivity.EXTRA_JID, jid)
                            .putExtra(WaChatActivity.EXTRA_TITLE, custName.isEmpty() ? phone : custName)
                            .putExtra(WaChatActivity.EXTRA_PHONE, phone));
                    return;
                }
                Toast.makeText(this, "Belum ada pesanan tersinkron untuk chat ini — pakai Chat WA.", Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(new Intent(this, ChatLogActivity.class)
                    .putExtra(ChatLogActivity.EXTRA_MODE, which == 0 ? ChatLogActivity.MODE_COMPLAINT : ChatLogActivity.MODE_ORDER)
                    .putExtra(ChatLogActivity.EXTRA_TRANSACTION_UUID, orderUuid)
                    .putExtra(ChatLogActivity.EXTRA_CUSTOMER_NAME, custName));
        } else {
            if (phone == null || phone.isEmpty()) {
                Toast.makeText(this, "Nomor WA pelanggan tidak ada.", Toast.LENGTH_SHORT).show();
                return;
            }
            DeliveryQueueActivity.openWhatsApp(this, phone, "");
        }
    }

    /**
     * 🔍 Detail masalah/komplain: popup ringkasan kesimpulan (ditulis Agen AI; bila belum ada, pesan masuk terakhir
     * pelanggan) + catatan masalah. Tombol "Detail Transaksi" membuka detail order seperti dulu.
     */
    /** Pecah ringkasan jadi poin per kalimat/baris. */
    static String toBullets(String s) {
        StringBuilder sb = new StringBuilder();
        for (String line : s.trim().split("\\r?\\n|(?<=[.!?])\\s+(?=[A-Z0-9])")) {
            String p = line.trim().replaceFirst("^([-•*]|\\d+[.)])\\s*", "");
            if (!p.isEmpty()) sb.append("• ").append(p).append("\n");
        }
        return sb.toString().trim();
    }

    /** Saran tindakan untuk staf berdasarkan kata kunci di ringkasan/catatan masalah. */
    static String staffSuggestions(String src) {
        String s = src.toLowerCase(java.util.Locale.ROOT);
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        if (s.matches("(?s).*(telat|terlambat|lama|belum (datang|sampai|diantar)|kapan).*"))
            out.add("Cek posisi kurir di Antrian Antar, kabari pelanggan perkiraan waktu tiba.");
        if (s.matches("(?s).*(bocor|rusak|pecah|retak|tutup|segel).*"))
            out.add("Tawarkan tukar galon/botol baru tanpa biaya dan periksa stok galon sebelum diantar.");
        if (s.matches("(?s).*(bau|rasa|keruh|kotor|lumut|jentik|warna).*"))
            out.add("Periksa filter/UV dan kebersihan galon, ganti isi ulang gratis, catat untuk perawatan mesin.");
        if (s.matches("(?s).*(kurang|salah|tidak sesuai|keliru|jumlah).*"))
            out.add("Cocokkan item pesanan dengan nota, kirim kekurangan atau koreksi secepatnya.");
        if (s.matches("(?s).*(harga|mahal|bayar|tagih|kembalian|uang|transfer|ongkir).*"))
            out.add("Cek ulang nominal di Detail Transaksi; jika ada selisih, koreksi atau kembalikan ke pelanggan.");
        if (s.matches("(?s).*(kasar|tidak sopan|judes|marah|kecewa|sikap).*"))
            out.add("Minta maaf dengan sopan, dengarkan keluhan, laporkan ke pemilik bila menyangkut sikap staf.");
        if (s.matches("(?s).*(batal|cancel|refund).*"))
            out.add("Konfirmasi pembatalan ke pelanggan dan proses pengembalian dana bila sudah bayar.");
        if (s.matches("(?s).*(alamat|lokasi|nyasar|tidak ketemu).*"))
            out.add("Konfirmasi ulang alamat/titik lokasi via WA dan perbarui data pelanggan.");
        if (out.isEmpty()) out.add("Hubungi pelanggan via WA untuk klarifikasi, lalu tandai selesai setelah tertangani.");
        out.add("Tutup dengan konfirmasi ke pelanggan bahwa masalah sudah diselesaikan.");
        StringBuilder sb = new StringBuilder("\n\n💡 Saran untuk staf:\n");
        int i = 1;
        for (String o : out) sb.append(i++).append(". ").append(o).append("\n");
        return sb.toString().trim().isEmpty() ? "" : sb.toString().replaceAll("\\n$", "");
    }

    private void showIssueDetail(final Transaction t) {
        IssueReminder.markSeen(this, t);
        final StringBuilder head = new StringBuilder();
        if (t.getProblemNote() != null && !t.getProblemNote().isEmpty()) head.append(t.getProblemNote()).append("\n\n");
        final String headText = head.toString();
        final OnText out = newUi ? issueSheet(t) : issueDialog(t, headText);
        final String uuid = uuidOf(t);
        if (uuid == null || uuid.isEmpty()) {
            out.set("Transaksi ini belum tersinkron ke server.");
            return;
        }
        final com.crowja.damiupos.sync.SyncSettings cfg = new com.crowja.damiupos.sync.SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        new Thread(() -> {
            String text;
            try {
                org.json.JSONObject r = new com.crowja.damiupos.sync.SyncApi(cfg).complaintLog(uuid);
                String sum = r.optString("summary", "");
                if ("null".equals(sum)) sum = "";
                if (!sum.trim().isEmpty()) {
                    text = "🤖 Ringkasan Agen AI:\n" + toBullets(sum) + staffSuggestions(sum + " " + headText);
                } else {
                    StringBuilder sb = new StringBuilder();
                    org.json.JSONArray ms = r.optJSONArray("messages");
                    int shown = 0;
                    for (int i = ms == null ? -1 : ms.length() - 1; i >= 0 && shown < 3; i--) {
                        org.json.JSONObject m = ms.optJSONObject(i);
                        if (m == null || !"in".equals(m.optString("direction")) || m.optString("text").trim().isEmpty()) continue;
                        sb.insert(0, "• " + m.optString("text").trim() + "\n");
                        shown++;
                    }
                    text = sb.length() > 0 ? "Belum ada ringkasan Agen AI. Pesan terakhir pelanggan:\n" + sb.toString().trim()
                            : "Belum ada ringkasan dari Agen AI untuk pesanan ini.";
                }
            } catch (Exception e) {
                text = "Ringkasan gagal dimuat. Periksa koneksi.";
            }
            final String shownText = text;
            runOnUiThread(() -> out.set(shownText));
        }).start();
    }

    private interface OnText { void set(String text); }

    private OnText issueDialog(Transaction t, String headText) {
        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle((isComplaintOrder(t) ? "😠 " : "⚠️ ") + (t.getCustomerName() != null ? t.getCustomerName() : "Pelanggan"))
                .setMessage(headText + "⏳ Memuat ringkasan…")
                .setPositiveButton("🧾 Detail Transaksi", (d, w) -> openOrderDetail(t))
                .setNegativeButton("Tutup", null)
                .show();
        return text -> { if (dlg.isShowing()) dlg.setMessage(headText + text); };
    }

    private OnText issueSheet(Transaction t) {
        IssueCardLogic.Facts f = new IssueCardLogic.Facts();
        f.complaint = isComplaintOrder(t);
        f.complaintActive = f.complaint && TransactionDao.isComplaintActive(t);
        f.issue = t.getProblemNote() != null && !t.getProblemNote().isEmpty();
        View v = getLayoutInflater().inflate(R.layout.sheet_issue_detail, null);
        bindHead(v, t.getCustomerName() != null && !t.getCustomerName().isEmpty() ? t.getCustomerName() : "Pelanggan", f, ago(activityAt(t)));
        if (f.issue) section(v, "Masalahnya", IssueCardLogic.problem(f, t.getProblemNote(), false), tone(f));
        final TextView sum = section(v, "Ringkasan Agen AI", "Memuat ringkasan…", new int[]{color(R.color.gj_info_text), color(R.color.gj_info_bg)});
        BottomSheetDialog d = sheet(v);
        final String key = uuidOf(t) == null ? "" : uuidOf(t);
        sheetButtons(v, d, "Chat", () -> {
            Transaction now = current(t, key);
            if (now != null) chooseChat(now);
        }, "Detail Transaksi", () -> {
            Transaction now = current(t, key);
            if (now != null) openOrderDetail(now);
        }, null, null);
        d.show();
        return text -> { if (d.isShowing()) sum.setText(styled(text.replaceFirst("^\\P{L}*Ringkasan Agen AI:\\s*", ""), color(R.color.white))); };
    }

    private void showPromiseSheet(org.json.JSONObject o) {
        IssueCardLogic.Facts f = new IssueCardLogic.Facts();
        f.promise = true;
        f.open = IssueReminder.isEscalationOpen(o);
        String reason = js(o, "reason");
        String brief = js(o, "brief");
        String phone = js(o, "customer_phone");
        String rc = js(o, "receipt_no");
        boolean order = !js(o, "transaction_uuid").isEmpty();
        View v = getLayoutInflater().inflate(R.layout.sheet_issue_detail, null);
        bindHead(v, escCustomer(o), f, ago(js(o, "created_at")));
        String head = IssueCardLogic.sentence(IssueCardLogic.plain(escHeadline(o)));
        section(v, "Yang dijanjikan", reason.isEmpty() ? head : reason + "\n" + head, tone(f));
        int[] blue = {color(R.color.gj_info_text), color(R.color.gj_info_bg)};
        if (!brief.isEmpty()) section(v, "Ringkasan", brief, blue);
        String tips = f.open ? staffSuggestions(reason + " " + brief).trim() : "";
        if (!tips.isEmpty()) section(v, "Saran", tips.replaceFirst("^\\P{L}*[^\n:]*:\\s*\n", ""), new int[]{color(R.color.gj_success_text), color(R.color.gj_success_bg)});
        if (!f.open) section(v, "Penyelesaian", doneText(o), tone(f));
        String acc = js(o, "wa_account");
        section(v, "Data", "No HP: " + (phone.isEmpty() ? "belum tercatat" : phone) + (acc.isEmpty() ? "" : "\nAkun WA: " + acc)
                + (order ? "\nPesanan: " + (rc.isEmpty() ? "terkait" : rc) : ""), new int[]{color(R.color.gj_text_secondary), color(R.color.gj_grey_tint)});
        BottomSheetDialog d = sheet(v);
        boolean chat = order || !phone.isEmpty();
        sheetButtons(v, d, chat ? "Chat" : null, () -> chatPromise(o), order ? "Buka Pesanan" : null, () -> openOrderUuid(o),
                f.open ? "Tandai Selesai" : null, () -> resolveStaffEscalation(o));
        d.show();
    }

    /** Satu bagian di lembar detail: judul kecil berwarna dan isinya di kotak lembut. */
    private TextView section(View sheet, String title, String text, int[] tone) {
        LinearLayout col = sheet.findViewById(R.id.boxDetail);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(10), dp(12), dp(10));
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setCornerRadius(dp(12));
        gd.setColor(tone[1]);
        box.setBackground(gd);
        TextView h = new TextView(this);
        h.setText(title);
        h.setTextSize(14f);
        h.setTypeface(null, Typeface.BOLD);
        h.setTextColor(tone[0]);
        box.addView(h);
        TextView b = new TextView(this);
        b.setText(styled(text, color(R.color.white)));
        b.setTextSize(15f);
        b.setTextColor(color(R.color.gj_text_primary));
        b.setLineSpacing(dp(2), 1f);
        b.setPadding(0, dp(2), 0, 0);
        b.setTextIsSelectable(true);
        box.addView(b);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8);
        col.addView(box, lp);
        return b;
    }

    /** Baris berikon emoji ("💡 Saran:") menjadi judul tebal; sisanya ditandai kata pentingnya. */
    private CharSequence styled(String text, int soft) {
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        for (String line : text.trim().split("\n")) {
            if (sb.length() > 0) sb.append('\n');
            int at = sb.length();
            boolean bullet = line.trim().startsWith("•") || line.trim().startsWith("-");
            String p = bullet ? line.trim() : IssueCardLogic.plain(line);
            sb.append(marked(p, soft));
            if (!bullet && p.endsWith(":")) sb.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), at, sb.length(), 0);
        }
        return sb;
    }

    private BottomSheetDialog sheet(View content) {
        BottomSheetDialog d = new BottomSheetDialog(this, R.style.GjHome_BottomSheetDialog);
        d.setContentView(content);
        d.getBehavior().setSkipCollapsed(true);
        d.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
        return d;
    }

    private void sheetButtons(View v, BottomSheetDialog d, String main, Runnable onMain, String second, Runnable onSecond, String finish, Runnable onFinish) {
        LinearLayout col = v.findViewById(R.id.boxDetailActions);
        if (getResources().getConfiguration().screenHeightDp < 480) {   // layar pendek: tombol ikut bergulir, isinya tidak terjepit
            ((android.view.ViewGroup) col.getParent()).removeView(col);
            col.setPadding(0, 0, 0, dp(8));
            ((LinearLayout) v.findViewById(R.id.boxDetail)).addView(col);
        }
        String[] text = {main, second, finish};
        Runnable[] run = {onMain, onSecond, onFinish};
        int[] bg = {R.color.gj_primary, R.color.gj_primary_container, R.color.gj_green_tint};
        int[] fg = {R.color.white, R.color.gj_on_primary_container, R.color.gj_success_text};
        for (int i = 0; i < text.length; i++) {
            if (text[i] == null) continue;
            final Runnable r = run[i];
            MaterialButton b = new MaterialButton(this);
            b.setText(text[i]);
            b.setAllCaps(false);
            b.setLetterSpacing(0);
            b.setTextSize(15f);
            b.setTypeface(null, Typeface.BOLD);
            b.setCornerRadius(dp(12));
            b.setInsetTop(dp(3));
            b.setInsetBottom(dp(3));
            b.setStateListAnimator(null);
            b.setElevation(0);
            b.setBackgroundTintList(tint(color(bg[i])));
            b.setTextColor(color(fg[i]));
            if (i == 0) {
                b.setIconResource(R.drawable.gj_ic_chat);
                b.setIconTint(tint(color(R.color.white)));
                b.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
                b.setIconSize(dp(18));
            }
            b.setOnClickListener(x -> {
                d.dismiss();
                r.run();
            });
            col.addView(b, new LinearLayout.LayoutParams(-1, dp(50)));
        }
    }

    /** Detail Order yang SAMA dengan Antrian Delivery (dialog lengkap: Ubah, Alihkan, Chat Pesanan, Lihat Chat Komplain, …). */
    private void openOrderDetail(Transaction t) {
        IssueReminder.markSeen(this, t);
        if (remoteMeta.get(t) != null) {
            showRemoteDetail(t);   // order perangkat lain: tak ada di antrean HP ini
            return;
        }
        startActivity(new Intent(this, DeliveryQueueActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(DeliveryQueueActivity.EXTRA_FOCUS_TRX_ID, t.getId()));
    }

    /** ➕ Titipkan order ini ke rit yang sedang berjalan (diserap layar Antrian Delivery begitu terbuka). */
    private void addToRit(Transaction t) {
        SettingsDao settings = new SettingsDao(DatabaseHelper.getInstance(this));
        if (settings.getDeliveryRunningTrxIds().isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("Belum ada rit berjalan")
                    .setMessage("Mulai rit dulu dari Antrian Saya (▶), lalu tambahkan komplain ini ke rit. "
                            + "Atau pakai 🛣️ Kirim Sejalur untuk menyusun rit baru.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        String uuid = dao.getSyncUuidById(t.getId());
        if (uuid == null || uuid.isEmpty()) {
            Toast.makeText(this, "Order ini belum tersinkron ke server — coba lagi sebentar.", Toast.LENGTH_SHORT).show();
            return;
        }
        settings.addDeliveryRunPendingUuids(Collections.singletonList(uuid));
        Toast.makeText(this, "➕ " + (t.getCustomerName() != null ? t.getCustomerName() : "Order")
                + " ditambahkan ke rit berjalan.", Toast.LENGTH_LONG).show();
        startActivity(new Intent(this, DeliveryQueueActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
    }

    /** 🛣️ Buka Kirim Sejalur dengan order ini sebagai titik terjauh. */
    private void sejalur(Transaction t) {
        String uuid = dao.getSyncUuidById(t.getId());
        if (uuid == null || uuid.isEmpty()) {
            Toast.makeText(this, "Order ini belum tersinkron ke server — coba lagi sebentar.", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent i = new Intent(this, DeliveryQueueActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra(DeliveryQueueActivity.EXTRA_SEJALUR_TARGET, uuid);
        i.putExtra(DeliveryQueueActivity.EXTRA_SEJALUR_NAME, t.getCustomerName() == null ? "" : t.getCustomerName());
        i.putExtra(DeliveryQueueActivity.EXTRA_SEJALUR_GALON, t.getJumlahGalon());
        i.putExtra(DeliveryQueueActivity.EXTRA_SEJALUR_PICKUP, false);
        i.putExtra(DeliveryQueueActivity.EXTRA_SEJALUR_LAT, t.getCustomerLat());
        i.putExtra(DeliveryQueueActivity.EXTRA_SEJALUR_LNG, t.getCustomerLng());
        i.putExtra(DeliveryQueueActivity.EXTRA_SEJALUR_AGE_MIN, SejalurPlanLogic.AGE_UNKNOWN);
        i.putExtra(DeliveryQueueActivity.EXTRA_SEJALUR_SOURCE, SejalurPlanLogic.SRC_MINE);
        i.putExtra(DeliveryQueueActivity.EXTRA_SEJALUR_DEVICE, "");
        startActivity(i);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
