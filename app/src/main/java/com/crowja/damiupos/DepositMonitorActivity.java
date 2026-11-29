package com.crowja.damiupos;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.widget.NestedScrollView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.util.DepositMonitorRules;
import com.crowja.damiupos.util.ThemeColors;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import static com.crowja.damiupos.DepositUi.C_HINT;
import static com.crowja.damiupos.DepositUi.C_TEXT;
import static com.crowja.damiupos.DepositUi.C_TEXT2;
import static com.crowja.damiupos.DepositUi.nz;
import static com.crowja.damiupos.DepositUi.str;

/**
 * 🧮 Monitor Setoran (Admin) — cermin halaman web "Monitor Setoran": setoran tunai yang di-input
 * dibandingkan dengan yang seharusnya, per perangkat; mendeteksi selisih (Kurang/Lebih), setoran yang
 * "seharusnya"-nya berubah sesudah dicatat, kemungkinan dobel, dan uang yang belum disetor.
 *
 * <p>Semua angka dihitung server ({@code /api/admin/deposits}, rupiah bulat) karena HP tidak memegang
 * transaksi se-cabang; layar ini tidak berhitung sendiri supaya angkanya selalu sama dengan web.
 * Staf biasa tetap tidak melihat seharusnya/selisih (DepositDialog) — gerbang Admin di HP dan server.
 *
 * <p>Hasil filter bawaan (Bulan ini · Semua · semua perangkat) disimpan sebagai cadangan offline.
 */
public class DepositMonitorActivity extends AppCompatActivity {

    /** Dibuka dari Laporan → Tren: rentang kustom {@code yyyy-MM-dd} (keduanya) dan perangkat opsional. */
    public static final String EXTRA_START = "deposit_start";
    public static final String EXTRA_END = "deposit_end";
    public static final String EXTRA_DEVICE = "deposit_device";
    public static final String EXTRA_DEVICE_NAME = "deposit_device_name";

    private static final String PREFS = "deposit_monitor";
    private static final String CUSTOM = "custom";
    private static final int SLATE_300 = 0xFFCBD5E1;
    private static final int SLATE_700 = 0xFF334155;

    private int brand = 0xFF1565C0;
    private SyncSettings cfg;
    private String staffUuid;
    private DepositUi ui;
    private Toolbar toolbar;
    private SwipeRefreshLayout swipe;
    private NestedScrollView scroll;
    private LinearLayout body;
    private ChipGroup presetChips, statusChips;
    private TextView tvPeriod;
    private MaterialButton btnDevice;

    /** Filter yang sedang dipilih di chip (permintaan berikutnya). */
    private Filter req = new Filter();
    /** Filter milik data yang sedang tampil. */
    private Filter shown = new Filter();
    /** Balasan halaman 1 yang sedang tampil; null = belum ada data di layar. */
    @Nullable private JSONObject data;
    private final List<JSONObject> deposits = new ArrayList<>();
    private int page = 1, lastPage = 1;
    private boolean fromCache;
    private long cachedAt;
    private int loadSeq;
    private boolean loadingMore;
    private boolean scrollToHistory;

    private LinearLayout historyBox;
    @Nullable private TextView historyTitle;
    @Nullable private MaterialButton btnMore;

    /** Satu set filter; {@code start}/{@code end} hanya untuk preset "custom". */
    private static final class Filter {
        String preset = DepositMonitorRules.DEFAULT_PRESET;
        String start, end;
        String status = DepositMonitorRules.DEFAULT_STATUS;
        String device, deviceName;

        Filter copy() {
            Filter f = new Filter();
            f.preset = preset;
            f.start = start;
            f.end = end;
            f.status = status;
            f.device = device;
            f.deviceName = deviceName;
            return f;
        }

        boolean isDefault() {
            return DepositMonitorRules.isDefaultFilter(preset, status, device);
        }
    }

    /** Hasil satu panggilan: {@code json} terisi bila sukses, selain itu {@code error} (+ {@code network}). */
    private static final class Res {
        JSONObject json;
        String error;
        boolean network;
        /** Server menolak Admin ini (401/403) → cache dibuang dan angka di layar disembunyikan. */
        boolean denied;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        brand = ThemeColors.primary(this);
        setContentView(R.layout.activity_deposit_monitor);
        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setTitle("🧮 Monitor Setoran");
        toolbar.setNavigationOnClickListener(v -> finish());

        cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        staffUuid = DepositUi.guardStaffUuid(this, cfg);
        if (staffUuid == null) return;

        ui = new DepositUi(this);
        swipe = findViewById(R.id.swipe);
        scroll = findViewById(R.id.scroll);
        body = findViewById(R.id.body);
        swipe.setOnRefreshListener(this::load);
        applyExtras(getIntent());
        buildFilters(findViewById(R.id.filters));
        renderMessage("Memuat…");
        load();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, "🔄 Muat ulang").setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == 1) {
            load();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    // ------------------------------------------------------------------ filter

    /** Filter awal dari Laporan → Tren (rentang periode Tren, opsional satu perangkat). */
    private void applyExtras(@Nullable Intent in) {
        if (in == null) return;
        String start = in.getStringExtra(EXTRA_START), end = in.getStringExtra(EXTRA_END);
        if (DepositMonitorRules.isDay(start) && DepositMonitorRules.isDay(end)) {
            req.preset = CUSTOM;
            req.start = end.compareTo(start) < 0 ? end : start;
            req.end = end.compareTo(start) < 0 ? start : end;
        }
        String device = in.getStringExtra(EXTRA_DEVICE);
        if (device != null && !device.trim().isEmpty()) {
            req.device = device.trim();
            req.deviceName = in.getStringExtra(EXTRA_DEVICE_NAME);
            scrollToHistory = true;
        }
    }

    private void buildFilters(LinearLayout box) {
        presetChips = chipGroup();
        for (String[] p : DepositMonitorRules.PRESETS) presetChips.addView(filterChip(p[1], p[0], v -> {
            req.preset = (String) v.getTag();
            req.start = null;
            req.end = null;
            load();
        }));
        presetChips.addView(filterChip("📅 Pilih tanggal", CUSTOM, v -> {
            syncFilterUi();   // chip baru aktif setelah kedua tanggal dipilih
            pickRange();
        }));
        box.addView(presetChips);

        tvPeriod = ui.text("", 12, C_TEXT2, false);
        tvPeriod.setPadding(dp(2), 0, 0, dp(6));
        box.addView(tvPeriod);

        statusChips = chipGroup();
        for (String s : DepositMonitorRules.STATUS_FILTERS) {
            statusChips.addView(filterChip(DepositMonitorRules.statusFilterLabel(s), s, v -> {
                req.status = (String) v.getTag();
                load();
            }));
        }
        box.addView(statusChips);

        btnDevice = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        btnDevice.setAllCaps(false);
        btnDevice.setMaxLines(1);
        btnDevice.setEllipsize(TextUtils.TruncateAt.END);
        btnDevice.setTextColor(SLATE_700);
        btnDevice.setStrokeColor(ColorStateList.valueOf(SLATE_300));
        btnDevice.setOnClickListener(v -> pickDevice());
        box.addView(btnDevice, DepositUi.matchWrap());
        syncFilterUi();
    }

    private ChipGroup chipGroup() {
        ChipGroup g = new ChipGroup(this);
        g.setChipSpacingHorizontal(dp(6));
        g.setChipSpacingVertical(0);
        return g;
    }

    private Chip filterChip(String label, String tag, View.OnClickListener l) {
        int[][] states = {{android.R.attr.state_checked}, {}};
        Chip c = new Chip(this);
        c.setText(label);
        c.setTag(tag);
        c.setCheckable(true);
        c.setCheckedIconVisible(false);
        c.setChipBackgroundColor(new ColorStateList(states, new int[]{brand, Color.WHITE}));
        c.setTextColor(new ColorStateList(states, new int[]{Color.WHITE, SLATE_700}));
        c.setChipStrokeColor(new ColorStateList(states, new int[]{brand, SLATE_300}));
        c.setChipStrokeWidth(dp(1));
        c.setOnClickListener(l);
        return c;
    }

    private void syncFilterUi() {
        for (int i = 0; i < presetChips.getChildCount(); i++) {
            Chip c = (Chip) presetChips.getChildAt(i);
            c.setChecked(c.getTag().equals(req.preset));
        }
        for (int i = 0; i < statusChips.getChildCount(); i++) {
            Chip c = (Chip) statusChips.getChildAt(i);
            c.setChecked(c.getTag().equals(req.status));
        }
        btnDevice.setText("📱 Perangkat: " + (req.device == null ? "Semua perangkat" : nz(req.deviceName, "—")) + "  ▾");
    }

    /** Dua DatePicker berurutan (mulai, lalu akhir); rentang terbalik ditukar. */
    private void pickRange() {
        final Calendar c = Calendar.getInstance();
        Date cur = parseDay(req.start != null ? req.start : str(data, "start"));
        if (cur != null) c.setTime(cur);
        DatePickerDialog dStart = new DatePickerDialog(this, (v, y, m, d) -> {
            final String start = ymd(y, m, d);
            Calendar e = Calendar.getInstance();
            Date curEnd = parseDay(req.end != null ? req.end : str(data, "end"));
            if (curEnd != null) e.setTime(curEnd);
            DatePickerDialog dEnd = new DatePickerDialog(this, (v2, y2, m2, d2) -> {
                String end = ymd(y2, m2, d2);
                if (end.compareTo(start) < 0) {
                    req.start = end;
                    req.end = start;
                } else {
                    req.start = start;
                    req.end = end;
                }
                req.preset = CUSTOM;
                load();
            }, e.get(Calendar.YEAR), e.get(Calendar.MONTH), e.get(Calendar.DAY_OF_MONTH));
            dEnd.setTitle("Sampai tanggal");
            dEnd.show();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dStart.setTitle("Dari tanggal");
        dStart.show();
    }

    private void pickDevice() {
        JSONArray devs = data != null ? data.optJSONArray("devices") : null;
        if (devs == null) {
            Toast.makeText(this, "Daftar perangkat belum termuat. Tarik untuk menyegarkan.", Toast.LENGTH_SHORT).show();
            return;
        }
        final List<String[]> opts = new ArrayList<>();
        opts.add(new String[]{null, "Semua perangkat"});
        int checked = 0;
        for (int i = 0; i < devs.length(); i++) {
            JSONObject d = devs.optJSONObject(i);
            String uuid = str(d, "uuid");
            if (uuid == null) continue;
            opts.add(new String[]{uuid, nz(str(d, "name"), "(tanpa nama)")});
            if (uuid.equals(req.device)) checked = opts.size() - 1;
        }
        CharSequence[] labels = new CharSequence[opts.size()];
        for (int i = 0; i < opts.size(); i++) labels[i] = opts.get(i)[1];
        new AlertDialog.Builder(this)
                .setTitle("Pilih perangkat")
                .setSingleChoiceItems(labels, checked, (dlg, which) -> {
                    dlg.dismiss();
                    setDevice(opts.get(which)[0], opts.get(which)[1]);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void setDevice(@Nullable String uuid, @Nullable String name) {
        req.device = uuid;
        req.deviceName = uuid == null ? null : name;
        scrollToHistory = uuid != null;
        load();
    }

    // ------------------------------------------------------------------ data

    private void load() {
        final Filter f = req.copy();
        final int seq = ++loadSeq;
        loadingMore = false;
        syncFilterUi();
        swipe.setRefreshing(true);
        new Thread(() -> {
            final Res r = fetch(f, 1);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || seq != loadSeq) return;
                swipe.setRefreshing(false);
                if (r.json != null) {
                    shown = f;
                    fromCache = false;
                    show(r.json);
                    if (f.isDefault()) saveCache(r.json);
                    return;
                }
                if (r.denied) {
                    deny(r.error);
                    return;
                }
                if (data != null) {
                    // Data lama tetap tampil; chip kembali ke filter milik data itu.
                    Toast.makeText(this, r.error, Toast.LENGTH_LONG).show();
                    req = shown.copy();
                    scrollToHistory = false;
                    syncFilterUi();
                    // "Muat lebih banyak" yang sedang berjalan dibuang (seq lama) → pulihkan tombolnya.
                    updateMoreButton();
                    return;
                }
                if (r.network && showCache()) {
                    Toast.makeText(this, r.error, Toast.LENGTH_LONG).show();
                    return;
                }
                renderError(r.error);
            });
        }).start();
    }

    private void loadMore() {
        if (loadingMore || data == null || fromCache || !DepositMonitorRules.hasMore(page, lastPage)) return;
        loadingMore = true;
        final int seq = loadSeq;
        final Filter f = shown.copy();
        final int next = page + 1;
        if (btnMore != null) {
            btnMore.setEnabled(false);
            btnMore.setText("Memuat…");
        }
        new Thread(() -> {
            final Res r = fetch(f, next);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || seq != loadSeq) return;
                loadingMore = false;
                if (r.denied) {
                    deny(r.error);
                    return;
                }
                if (r.json == null) {
                    Toast.makeText(this, r.error, Toast.LENGTH_LONG).show();
                    updateMoreButton();
                    return;
                }
                JSONArray arr = r.json.optJSONArray("deposits");
                for (int i = 0; arr != null && i < arr.length(); i++) {
                    JSONObject d = arr.optJSONObject(i);
                    if (d == null) continue;
                    deposits.add(d);
                    depositCard(d);
                }
                readMeta(r.json);
                updateMoreButton();
            });
        }).start();
    }

    /** Panggilan jaringan (DI LUAR main thread). */
    private Res fetch(Filter f, int p) {
        Res r = new Res();
        boolean custom = CUSTOM.equals(f.preset);
        try {
            JSONObject j = new SyncApi(cfg).adminDeposits(custom ? null : f.preset,
                    custom ? f.start : null, custom ? f.end : null, null, f.device, f.status, p, staffUuid);
            r.error = DepositUi.rejection(j);
            if (r.error == null) r.json = j;
        } catch (Exception e) {
            r.error = DepositUi.errorText(e);
            r.network = !(e instanceof SyncApi.SyncException);
            r.denied = e instanceof SyncApi.SyncException
                    && DepositMonitorRules.isDenied(((SyncApi.SyncException) e).code);
        }
        return r;
    }

    /**
     * Ditolak (peran dicabut / staf nonaktif / bukan staf terdaftar perangkat ini): jangan tampilkan
     * angka tersimpan lagi — buang cache dan data di layar (sama dengan Tren di Laporan).
     */
    private void deny(String msg) {
        clearCache();
        data = null;
        deposits.clear();
        fromCache = false;
        scrollToHistory = false;
        btnMore = null;
        historyTitle = null;
        renderError(msg);
    }

    private void show(JSONObject j) {
        data = j;
        deposits.clear();
        JSONArray arr = j.optJSONArray("deposits");
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject d = arr.optJSONObject(i);
            if (d != null) deposits.add(d);
        }
        readMeta(j);
        // Nama perangkat filter diambil dari balasan (perangkat bisa diganti namanya).
        if (shown.device != null) {
            JSONArray devs = j.optJSONArray("devices");
            for (int i = 0; devs != null && i < devs.length(); i++) {
                JSONObject d = devs.optJSONObject(i);
                if (shown.device.equals(str(d, "uuid"))) shown.deviceName = nz(str(d, "name"), shown.deviceName);
            }
            req.deviceName = shown.deviceName;
        }
        syncFilterUi();
        render();
    }

    private void readMeta(JSONObject j) {
        JSONObject meta = j.optJSONObject("meta");
        page = meta != null ? meta.optInt("page", 1) : 1;
        lastPage = meta != null ? meta.optInt("last_page", page) : page;
    }

    // ------------------------------------------------------------------ cadangan offline

    private String cacheKey() {
        return DepositMonitorRules.cacheKey(cfg.getBranchUuid(), staffUuid, cfg.getToken());
    }

    /** Hapus semua cadangan offline (semua cabang/staf) di HP ini. */
    private void clearCache() {
        try {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().clear().apply();
        } catch (Exception ignored) {
        }
    }

    private void saveCache(JSONObject j) {
        try {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString(cacheKey(), j.toString())
                    .putLong(cacheKey() + "_at", System.currentTimeMillis())
                    .apply();
        } catch (Exception ignored) {
        }
    }

    /** Tampilkan data terakhir (filter bawaan) bila ada; false bila belum pernah tersimpan. */
    private boolean showCache() {
        try {
            SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
            String raw = sp.getString(cacheKey(), null);
            if (raw == null) return false;
            JSONObject j = new JSONObject(raw);
            cachedAt = sp.getLong(cacheKey() + "_at", 0);
            fromCache = true;
            shown = new Filter();
            req = new Filter();
            scrollToHistory = false;
            show(j);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ tampilan

    private void renderMessage(String msg) {
        body.removeAllViews();
        TextView t = ui.text(msg, 14, C_HINT, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(32), dp(16), dp(32));
        body.addView(t, DepositUi.matchWrap());
    }

    private void renderError(String msg) {
        body.removeAllViews();
        LinearLayout card = ui.card(body);
        card.addView(ui.text("⚠️ " + msg, 14, C_TEXT, false));
        MaterialButton retry = ui.button("🔄 Coba lagi", brand);
        retry.setOnClickListener(v -> load());
        card.addView(retry, ui.topMargin(DepositUi.wrap(), 10));
    }

    private void render() {
        JSONObject r = data;
        if (r == null) return;
        body.removeAllViews();
        String branch = str(r, "branch");
        toolbar.setSubtitle(branch);
        toolbar.setSubtitleTextColor(0xDDFFFFFF);
        tvPeriod.setText("Periode: " + DepositMonitorRules.rangeLabel(str(r, "start"), str(r, "end")));

        if (fromCache) {
            LinearLayout b = ui.card(body, 0xFFECEFF1, 0xFFCFD8DC);
            String at = cachedAt > 0 ? new SimpleDateFormat("d MMM HH:mm", new Locale("id", "ID")).format(new Date(cachedAt)) : "—";
            b.addView(ui.text("📴 Offline — menampilkan data terakhir (" + at + ").", 13, C_TEXT2, false));
        }

        renderSummary(r);
        renderDevices(r.optJSONArray("devices"));

        String title = "Riwayat setoran" + (shown.device != null ? " · " + nz(shown.deviceName, "") : "");
        historyTitle = ui.sectionTitle(body, title);
        if (shown.device != null) {
            TextView clear = ui.text("Tampilkan semua perangkat", 13, brand, true);
            clear.setPadding(dp(14), dp(2), dp(14), dp(4));
            clear.setOnClickListener(v -> setDevice(null, null));
            body.addView(clear, DepositUi.matchWrap());
        }
        historyBox = new LinearLayout(this);
        historyBox.setOrientation(LinearLayout.VERTICAL);
        body.addView(historyBox, DepositUi.matchWrap());
        if (deposits.isEmpty()) {
            LinearLayout c = ui.card(historyBox);
            // Ringkasan di atas tidak memakai filter status; dengan filter aktif, "belum ada setoran" menyesatkan.
            boolean filtered = !DepositMonitorRules.DEFAULT_STATUS.equals(shown.status) || shown.device != null;
            JSONObject tot = r.optJSONObject("totals");
            TextView t = ui.text(DepositMonitorRules.emptyHistoryText(filtered, tot != null ? tot.optInt("count") : 0),
                    14, C_TEXT2, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(12), 0, filtered ? dp(4) : dp(12));
            c.addView(t, DepositUi.matchWrap());
            if (filtered) {
                TextView all = ui.text("Tampilkan semua", 13, brand, true);
                all.setGravity(Gravity.CENTER);
                all.setPadding(0, dp(6), 0, dp(10));
                all.setOnClickListener(v -> {
                    req.status = DepositMonitorRules.DEFAULT_STATUS;
                    req.device = null;
                    req.deviceName = null;
                    scrollToHistory = false;
                    load();
                });
                c.addView(all, DepositUi.matchWrap());
            }
        }
        for (JSONObject d : deposits) depositCard(d);

        btnMore = ui.button("Muat lebih banyak", brand);
        btnMore.setOnClickListener(v -> loadMore());
        LinearLayout.LayoutParams lp = DepositUi.matchWrap();
        lp.setMargins(dp(10), dp(10), dp(10), 0);
        body.addView(btnMore, lp);
        updateMoreButton();

        if (scrollToHistory && historyTitle != null) {
            scrollToHistory = false;
            final View target = historyTitle;
            scroll.post(() -> scroll.smoothScrollTo(0, body.getTop() + target.getTop()));
        }
    }

    private void updateMoreButton() {
        if (btnMore == null) return;
        boolean more = !fromCache && DepositMonitorRules.hasMore(page, lastPage);
        btnMore.setVisibility(more ? View.VISIBLE : View.GONE);
        btnMore.setEnabled(true);
        btnMore.setText("Muat lebih banyak");
    }

    private void renderSummary(JSONObject r) {
        JSONObject t = r.optJSONObject("totals");
        if (t == null) t = new JSONObject();
        long tol = r.optLong("tolerance", 1000);
        LinearLayout c = ui.card(body);

        c.addView(ui.tileRow(
                ui.tile("Total disetor", DepositMonitorRules.rp(t.optLong("amount")), C_TEXT),
                ui.tile("Total seharusnya", DepositMonitorRules.rp(t.optLong("expected")), C_TEXT)));

        long diff = t.optLong("diff");
        LinearLayout selisih = ui.tile("Selisih", DepositMonitorRules.signedRp(diff),
                DepositMonitorRules.statusFg(DepositMonitorRules.statusForDiff(diff, tol)));
        selisih.addView(ui.text("Pas " + t.optInt("pas_count") + " · Kurang " + t.optInt("kurang_count")
                + " · Lebih " + t.optInt("lebih_count"), 11, C_TEXT2, false));
        int problems = t.optInt("problem_count");
        LinearLayout masalah = ui.tile("Bermasalah", DepositMonitorRules.problemOf(problems, t.optInt("count")),
                problems > 0 ? DepositMonitorRules.statusFg(DepositMonitorRules.KURANG) : C_TEXT);
        int drift = t.optInt("drift_count"), dup = t.optInt("duplicate_count");
        if (drift > 0 || dup > 0) {
            masalah.addView(ui.text(drift + " berubah sesudah dicatat · " + dup + " kemungkinan dobel", 11, C_TEXT2, false));
        }
        c.addView(ui.tileRow(selisih, masalah));

        c.addView(ui.divider());
        c.addView(ui.kv("Belum disetor sekarang", DepositMonitorRules.rp(t.optLong("pending")), C_TEXT, true));
        // totals.pending = total cabang, lepas dari filter perangkat/periode (sama dengan web).
        TextView allDev = ui.text(DepositMonitorRules.PENDING_ALL_NOTE, 11, C_HINT, false);
        allDev.setGravity(Gravity.END);
        c.addView(allDev, DepositUi.matchWrap());
        JSONObject dev = shownDevice(r);
        if (dev != null) {
            JSONObject p = dev.optJSONObject("pending");
            c.addView(ui.kv("Belum disetor " + nz(str(dev, "name"), "perangkat ini"),
                    DepositMonitorRules.rp(p != null ? p.optLong("net") : 0), C_TEXT, false));
        }
        TextView foot = ui.text(DepositMonitorRules.toleranceNote(tol), 12, C_HINT, false);
        foot.setPadding(0, dp(4), 0, 0);
        c.addView(foot);
        if (r.optBoolean("truncated")) {
            c.addView(ui.text("Dihitung dari 500 setoran terbaru.", 12, C_HINT, false));
        }
    }

    /** Baris {@code devices[]} milik filter perangkat yang tampil; null bila tanpa filter / tak ada. */
    @Nullable
    private JSONObject shownDevice(JSONObject r) {
        if (shown.device == null) return null;
        JSONArray devs = r.optJSONArray("devices");
        for (int i = 0; devs != null && i < devs.length(); i++) {
            JSONObject d = devs.optJSONObject(i);
            if (d != null && shown.device.equals(str(d, "uuid"))) return d;
        }
        return null;
    }

    private void renderDevices(@Nullable JSONArray devs) {
        ui.sectionTitle(body, "Belum disetor per perangkat");
        TextView hint = ui.text("Saat ini, tidak terikat periode. Ketuk perangkat untuk melihat riwayat setorannya.",
                12, C_HINT, false);
        hint.setPadding(dp(14), 0, dp(14), 0);
        body.addView(hint, DepositUi.matchWrap());
        if (devs == null || devs.length() == 0) {
            LinearLayout c = ui.card(body);
            c.addView(ui.text("Belum ada perangkat di cabang ini.", 14, C_TEXT2, false));
            return;
        }
        for (int i = 0; i < devs.length(); i++) {
            JSONObject d = devs.optJSONObject(i);
            if (d != null) deviceCard(d);
        }
    }

    private void deviceCard(JSONObject d) {
        final String uuid = str(d, "uuid");
        final String name = nz(str(d, "name"), "(tanpa nama)");
        boolean selected = uuid != null && uuid.equals(shown.device);
        LinearLayout c = ui.card(body, Color.WHITE, selected ? brand : 0xFFE0E0E0);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(ui.circle(str(d, "display_icon"), str(d, "display_color"), 40));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), 0, dp(4), 0);

        DepositUi.Flow head = new DepositUi.Flow(this, dp(6));
        head.addView(ui.text(name, 15, C_TEXT, true));
        if (d.optBoolean("revoked")) head.addView(ui.chip("Akses dicabut", 0xFFECEFF1, 0xFF546E7A));
        col.addView(head, DepositUi.matchWrap());

        JSONObject p = d.optJSONObject("pending");
        if (p == null) p = new JSONObject();
        String level = nz(str(d, "pending_level"), "ok");
        TextView net = ui.text(DepositMonitorRules.rp(p.optLong("net")), 20,
                "ok".equals(level) ? C_TEXT : DepositMonitorRules.levelFg(level), true);
        col.addView(net);
        col.addView(ui.text(DepositMonitorRules.pendingParts(p.optLong("tunai"), p.optLong("other_income"),
                p.optLong("expenses")), 12, C_TEXT2, false));

        JSONObject last = d.optJSONObject("last_deposit");
        int days = d.optInt("days_open");
        String lastText = last == null ? DepositMonitorRules.daysLabel(days, true)
                : "Setoran terakhir: " + DepositMonitorRules.dayLabel(str(last, "date")) + " · "
                + DepositMonitorRules.rp(last.optLong("amount")) + " (" + DepositMonitorRules.daysLabel(days, false) + ")";
        TextView lastTv = ui.text(lastText, 12, C_TEXT2, false);
        lastTv.setPadding(0, dp(2), 0, 0);
        col.addView(lastTv);

        DepositUi.Flow chips = new DepositUi.Flow(this, dp(4));
        String badge = DepositMonitorRules.pendingBadge(level, days);
        if (badge != null) {
            chips.addView(ui.chip(badge, DepositMonitorRules.levelBg(level), DepositMonitorRules.levelFg(level)));
        }
        String bl = nz(str(d, "balance_level"), "ok");
        chips.addView(ui.chip("Saldo selisih " + DepositMonitorRules.signedRp(d.optLong("balance")),
                DepositMonitorRules.levelBg(bl), DepositMonitorRules.levelFg(bl)));
        col.addView(chips, ui.topMargin(DepositUi.matchWrap(), 6));

        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(ui.text("›", 22, C_TEXT2, true));
        c.addView(row);
        c.setOnClickListener(v -> {
            if (uuid != null) setDevice(uuid, name);
        });
    }

    private void depositCard(JSONObject d) {
        LinearLayout c = ui.card(historyBox);
        String status = str(d, "status");
        JSONObject dev = d.optJSONObject("device");

        LinearLayout top = new LinearLayout(this);
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.addView(ui.text(nz(str(dev, "name"), "(tanpa nama)") + " · " + nz(str(d, "period_label"), "—"),
                14, C_TEXT, true));
        TextView amounts = ui.text("Seharusnya " + DepositMonitorRules.rp(d.optLong("expected"))
                + " · Disetor " + DepositMonitorRules.rp(d.optLong("amount")), 13, C_TEXT2, false);
        amounts.setPadding(0, dp(2), 0, 0);
        left.addView(amounts);
        top.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.END);
        right.setPadding(dp(8), 0, 0, 0);
        TextView chip = ui.chip(nz(str(d, "status_label"), DepositMonitorRules.statusLabel(status)),
                DepositMonitorRules.statusBg(status), DepositMonitorRules.statusFg(status));
        right.addView(chip, DepositUi.wrap());
        TextView diff = ui.text(DepositMonitorRules.signedRp(d.optLong("diff")), 14, DepositMonitorRules.statusFg(status), true);
        diff.setPadding(0, dp(4), 0, 0);
        right.addView(diff, DepositUi.wrap());
        top.addView(right, DepositUi.wrap());
        c.addView(top);

        DepositUi.Flow flags = new DepositUi.Flow(this, dp(4));
        if (d.optBoolean("drift_flag")) {
            flags.addView(ui.chip("Berubah " + DepositMonitorRules.signedRp(d.optLong("drift")),
                    DepositMonitorRules.DRIFT_BG, DepositMonitorRules.DRIFT_FG));
        }
        if (d.optBoolean("duplicate")) {
            flags.addView(ui.chip("Kemungkinan dobel", DepositMonitorRules.DUP_BG, DepositMonitorRules.DUP_FG));
        }
        if (d.optBoolean("legacy") && d.optLong("drift") != 0) {
            flags.addView(ui.chip("aturan lama", DepositMonitorRules.SLATE_BG, DepositMonitorRules.SLATE_FG));
        }
        if (flags.getChildCount() > 0) c.addView(flags, ui.topMargin(DepositUi.matchWrap(), 6));

        TextView foot = ui.text(nz(str(d, "recorded_by"), "—") + " · " + nz(str(d, "source_label"), "—") + " · "
                + DepositMonitorRules.stampLabel(str(d, "recorded_at")), 12, C_HINT, false);
        foot.setPadding(0, dp(6), 0, 0);
        c.addView(foot);
        String note = str(d, "note");
        if (note != null) {
            TextView n = ui.text("Catatan: " + note, 12, C_TEXT2, false);
            n.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
            c.addView(n);
        }

        final long id = d.optLong("id");
        c.setOnClickListener(v -> {
            if (id > 0) {
                startActivity(new Intent(this, DepositDetailActivity.class)
                        .putExtra(DepositDetailActivity.EXTRA_DEPOSIT_ID, id));
            }
        });
    }

    // ------------------------------------------------------------------ pembantu

    private static String ymd(int y, int m0, int d) {
        return String.format(Locale.US, "%04d-%02d-%02d", y, m0 + 1, d);
    }

    @Nullable
    private static Date parseDay(@Nullable String day) {
        if (day == null) return null;
        try {
            return new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(day);
        } catch (Exception e) {
            return null;
        }
    }

    private int dp(int v) {
        return ui.dp(v);
    }
}
