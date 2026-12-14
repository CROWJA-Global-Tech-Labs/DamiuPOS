package com.crowja.damiupos;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.db.UserDao;
import com.crowja.damiupos.sync.LocationReporter;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.util.DeliveryKpiRules;
import com.crowja.damiupos.util.DeliveryKpiRules.Tone;
import com.crowja.damiupos.util.FuelRules;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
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

/**
 * 📊 KPI Pengiriman (khusus Admin) — padanan halaman web untuk HP, termasuk biaya bensin per
 * kendaraan. Semua angka dari {@link SyncApi#deliveryKpi}; layar ini tidak berhitung sendiri.
 * Balasan terakhir per rentang disimpan untuk dilihat saat offline (dibuang bila server menolak).
 */
public class DeliveryKpiActivity extends AppCompatActivity {

    private static final String TAG = "DeliveryKpi";
    private static final String CACHE_PREFIX = "delivery_kpi_cache_";
    private static final String SCOPE = "_scope", RANGE = "_range", CACHED_AT = "_cached_at";

    private SettingsDao settings;
    private SyncSettings cfg;
    private String staffUuid;
    /** Perangkat + cabang + staf; cache dari lingkup lain diabaikan. */
    private String scope;
    private SwipeRefreshLayout swipe;
    private LinearLayout body;
    private float dp;

    private String preset = DeliveryKpiRules.DEFAULT_PRESET;
    @Nullable private String start, end;   // hanya untuk rentang kustom
    private final List<Chip> chips = new ArrayList<>();

    private int seq;
    @Nullable private JSONObject data;
    @Nullable private String notice;
    private boolean loading;

    /**
     * Form bensin dibuka dari sini: muat ulang saat kembali, dan sekali lagi setelah isiannya
     * terkirim (server baru tahu sesudah push).
     */
    private boolean formOpened;
    private long waitUntil;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable reloadWhenSent = new Runnable() {
        @Override
        public void run() {
            if (!hasUnsentExpense()) load();
            else if (SystemClock.elapsedRealtime() < waitUntil) main.postDelayed(this, 2_000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new SettingsDao(DatabaseHelper.getInstance(this));
        cfg = new SyncSettings(settings);
        staffUuid = guardStaffUuid();
        if (staffUuid == null) return;

        setContentView(R.layout.activity_delivery_kpi);
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        dp = getResources().getDisplayMetrics().density;
        scope = cfg.getDeviceUuid() + "|" + cfg.getBranchUuid() + "|" + staffUuid;
        body = findViewById(R.id.body);
        swipe = findViewById(R.id.swipe);
        swipe.setColorSchemeColors(col(R.color.gj_primary));
        swipe.setOnRefreshListener(this::load);
        buildChips(findViewById(R.id.chips));
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!formOpened) return;
        formOpened = false;
        load();
        if (hasUnsentExpense()) {
            waitUntil = SystemClock.elapsedRealtime() + 90_000;
            main.postDelayed(reloadWhenSent, 2_000);
        }
    }

    @Override
    protected void onStop() {
        main.removeCallbacks(reloadWhenSent);
        super.onStop();
    }

    private boolean hasUnsentExpense() {
        try (Cursor c = DatabaseHelper.getInstance(this).getReadableDatabase().query(
                DatabaseHelper.TABLE_EXPENSES, new String[]{DatabaseHelper.COL_EXPENSE_ID},
                DatabaseHelper.COL_SYNCED + "=0", null, null, null, null, "1")) {
            return c.moveToFirst();
        }
    }

    /** Gerbang Admin di HP (server memeriksa lagi). Null = layar sudah ditutup. */
    @Nullable
    private String guardStaffUuid() {
        String msg = null;
        String staff = null;
        if (!cfg.isEnrolled()) {
            msg = "Perangkat belum terhubung ke server (Pengaturan → Sinkronisasi).";
        } else if (!UserDao.isCurrentUserAdmin(this)) {
            msg = "KPI Pengiriman hanya untuk Admin.";
        } else {
            staff = LocationReporter.currentStaffUuid(this);
            if (staff == null || staff.isEmpty()) msg = "Akun Admin ini belum tersinkron ke server, sinkronkan data dulu.";
        }
        if (msg != null) {
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
            finish();
            return null;
        }
        return staff;
    }

    // ------------------------------------------------------------------ filter

    private void buildChips(ChipGroup group) {
        for (String[] p : DeliveryKpiRules.PRESETS) addChip(group, p[1], p[0]);
        addChip(group, "📅 Rentang", DeliveryKpiRules.CUSTOM);
        styleChips();
    }

    private void addChip(ChipGroup group, String label, String code) {
        Chip c = new Chip(this);
        c.setText(label);
        c.setTag(code);
        c.setOnClickListener(v -> {
            if (DeliveryKpiRules.CUSTOM.equals(code)) {
                pickRange();
                return;
            }
            preset = code;
            start = null;
            end = null;
            styleChips();
            load();
        });
        chips.add(c);
        group.addView(c);
    }

    private void styleChips() {
        for (Chip c : chips) {
            boolean on = preset.equals(c.getTag());
            c.setTextColor(col(on ? R.color.white : R.color.gj_text_primary));
            c.setChipBackgroundColor(ColorStateList.valueOf(col(on ? R.color.gj_primary : R.color.gj_surface)));
            c.setChipStrokeColor(ColorStateList.valueOf(col(on ? R.color.gj_primary : R.color.gj_border_strong)));
            c.setChipStrokeWidth(dp);
            c.setContentDescription(c.getText() + (on ? ", dipilih" : ""));
        }
    }

    private void pickRange() {
        final Calendar from = calendarOf(start != null ? start : str(data, "start"));
        DatePickerDialog dStart = new DatePickerDialog(this, (v, y, m, d) -> {
            final String s = ymd(y, m, d);
            Calendar to = calendarOf(end != null ? end : str(data, "end"));
            DatePickerDialog dEnd = new DatePickerDialog(this, (v2, y2, m2, d2) -> {
                String e = ymd(y2, m2, d2);
                boolean swapped = e.compareTo(s) < 0;
                start = swapped ? e : s;
                end = swapped ? s : e;
                preset = DeliveryKpiRules.CUSTOM;
                styleChips();
                load();
            }, to.get(Calendar.YEAR), to.get(Calendar.MONTH), to.get(Calendar.DAY_OF_MONTH));
            dEnd.setTitle("Sampai tanggal");
            dEnd.show();
        }, from.get(Calendar.YEAR), from.get(Calendar.MONTH), from.get(Calendar.DAY_OF_MONTH));
        dStart.setTitle("Dari tanggal");
        dStart.show();
    }

    private static Calendar calendarOf(String ymd) {
        Calendar c = Calendar.getInstance();
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(ymd);
            if (d != null) c.setTime(d);
        } catch (java.text.ParseException ignored) {
        }
        return c;
    }

    private static String ymd(int y, int m, int d) {
        return String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d);
    }

    // ------------------------------------------------------------------ data

    private void load() {
        final int s = ++seq;
        final String p = preset, from = start, to = end;
        final String range = DeliveryKpiRules.rangeKey(p, from, to);
        data = readCache(p, range);
        notice = data != null ? "Memperbarui…" : null;
        loading = true;
        swipe.setRefreshing(true);
        render();
        final boolean custom = DeliveryKpiRules.CUSTOM.equals(p);
        new Thread(() -> {
            JSONObject res = null;
            String err = null;
            boolean denied = false;
            try {
                res = new SyncApi(cfg).deliveryKpi(custom ? null : p, custom ? from : null, custom ? to : null, staffUuid);
                if (!res.optBoolean("ok", false)) err = res.optString("message", "Gagal memuat.");
            } catch (SyncApi.SyncException se) {
                err = DeliveryKpiRules.errorMessage(se.code, se.serverMessage());
                denied = DeliveryKpiRules.isDenied(se.code);
            } catch (Exception e) {
                err = "Tidak bisa terhubung ke server.";
            }
            final JSONObject r = err == null ? res : null;
            final String e = err;
            final boolean deny = denied;
            runOnUiThread(() -> {
                // Penolakan membuang cache walau balasannya sudah basi / layar sudah ditutup.
                if (deny) clearCache();
                if (isFinishing() || isDestroyed() || s != seq) return;
                loading = false;
                swipe.setRefreshing(false);
                if (r != null) {
                    data = r;
                    notice = null;
                    writeCache(p, range, r);
                } else {
                    data = deny ? null : readCache(p, range);
                    notice = data != null ? e + " Menampilkan data tersimpan " + stamp(data) + "." : e;
                }
                render();
            });
        }).start();
    }

    @Nullable
    private JSONObject readCache(String p, String range) {
        try {
            String raw = settings.get(CACHE_PREFIX + p, "");
            if (raw.isEmpty()) return null;
            JSONObject o = new JSONObject(raw);
            return scope.equals(o.optString(SCOPE, "")) && range.equals(o.optString(RANGE, "")) ? o : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private void writeCache(String p, String range, JSONObject r) {
        try {
            r.put(CACHED_AT, System.currentTimeMillis());
            r.put(SCOPE, scope);
            r.put(RANGE, range);
            settings.set(CACHE_PREFIX + p, r.toString());
        } catch (Throwable t) {
            Log.w(TAG, "cache", t);
        }
    }

    private void clearCache() {
        for (String[] p : DeliveryKpiRules.PRESETS) settings.set(CACHE_PREFIX + p[0], "");
        settings.set(CACHE_PREFIX + DeliveryKpiRules.CUSTOM, "");
    }

    private static String stamp(JSONObject r) {
        long at = r.optLong(CACHED_AT, 0);
        if (at <= 0) return "sebelumnya";
        return new SimpleDateFormat("d/M HH:mm", Locale.US).format(new Date(at));
    }

    // ------------------------------------------------------------------ tampilan

    private void render() {
        body.removeAllViews();
        if (notice != null) body.addView(noticeView(notice));
        if (data == null) {
            if (loading) body.addView(muted("Memuat KPI pengiriman…"));
            return;
        }
        try {
            renderData(data);
        } catch (Throwable t) {
            Log.w(TAG, "render", t);
            body.addView(noticeView("Data KPI tidak bisa ditampilkan."));
        }
    }

    /** Ambang warna dari balasan server ({@code targets} / {@code warn}). */
    private static final class Limits {
        double median, fast, priority, run, medianWarn, fastWarn, priorityWarn, runWarn;
    }

    private Limits limits(JSONObject r) {
        JSONObject t = r.optJSONObject("targets"), w = r.optJSONObject("warn");
        Limits l = new Limits();
        l.median = or(num(t, "median_minutes"), DeliveryKpiRules.TARGET_MEDIAN_MINUTES);
        l.fast = or(num(t, "fast_pct"), DeliveryKpiRules.TARGET_FAST_PCT);
        l.priority = or(num(t, "priority_pct"), DeliveryKpiRules.TARGET_PRIORITY_PCT);
        l.run = or(num(t, "run_pct"), DeliveryKpiRules.TARGET_RUN_PCT);
        l.medianWarn = or(num(w, "median_minutes"), DeliveryKpiRules.WARN_MEDIAN_MINUTES);
        l.fastWarn = or(num(w, "fast_pct"), DeliveryKpiRules.WARN_FAST_PCT);
        l.priorityWarn = or(num(w, "priority_pct"), DeliveryKpiRules.WARN_PRIORITY_PCT);
        l.runWarn = or(num(w, "run_pct"), DeliveryKpiRules.WARN_RUN_PCT);
        return l;
    }

    private void renderData(JSONObject r) {
        Limits lim = limits(r);
        JSONObject s = r.optJSONObject("summary");
        if (s == null) s = new JSONObject();
        JSONObject vehicles = r.optJSONObject("vehicles");
        if (vehicles == null) vehicles = new JSONObject();

        String branch = str(r, "branch");
        body.addView(muted((branch.isEmpty() ? "" : branch + " • ")
                + DeliveryKpiRules.longDate(str(r, "start")) + " s/d " + DeliveryKpiRules.longDate(str(r, "end"))));
        if (s.optInt("stops", 0) == 0) body.addView(noticeView("Belum ada pengiriman yang selesai pada rentang ini."));

        renderCards(r, s, lim);
        renderStrip(s);
        renderFuel(vehicles);
        renderFuelLog(vehicles);
        renderWeeks(r.optJSONArray("weeks"), lim);
        renderStaff(r.optJSONArray("staff"), lim);
        renderHours(r.optJSONArray("hours"), lim);
        renderReasons(r.optJSONArray("reasons"));
        renderGlossary();
    }

    private void renderCards(JSONObject r, JSONObject s, Limits lim) {
        Double median = num(s, "median_minutes"), fast = num(s, "fast_pct");
        Double priority = num(s, "priority_pct"), run = num(s, "run_pct");

        // Terbaik: kurir tercatat dengan minimal 2 hari kerja (sama dengan web).
        String best = "";
        JSONArray staff = r.optJSONArray("staff");
        double bestValue = -1;
        for (int i = 0; staff != null && i < staff.length(); i++) {
            JSONObject o = staff.optJSONObject(i);
            if (o == null || o.isNull("uuid") || o.optInt("days", 0) < 2) continue;
            Double g = num(o, "galon_per_day");
            if (g != null && g > bestValue) {
                bestValue = g;
                best = " · terbaik " + DeliveryKpiRules.num(g, 1) + " (" + str(o, "name") + ")";
            }
        }

        LinearLayout row = hRow();
        row.addView(card6("⏱ Median waktu antar", DeliveryKpiRules.duration(median),
                toneColor(DeliveryKpiRules.lowerIsBetter(median, lim.median, lim.medianWarn)),
                "p90 " + DeliveryKpiRules.duration(num(s, "p90_minutes"))
                        + " · target ≤ " + DeliveryKpiRules.duration(lim.median)));
        row.addView(card6("✅ Selesai ≤ 2 jam", DeliveryKpiRules.pct(fast),
                toneColor(DeliveryKpiRules.higherIsBetter(fast, lim.fast, lim.fastWarn)),
                "≤ batas umur " + DeliveryKpiRules.num(num(r, "max_age"), 0) + " mnt jam buka: "
                        + DeliveryKpiRules.pct(num(s, "within_max_age_pct"))
                        + " · target ≥ " + DeliveryKpiRules.pct(lim.fast)));
        body.addView(row);
        row = hRow();
        row.addView(card6("🚚 Galon / kurir / hari", DeliveryKpiRules.num(num(s, "galon_per_courier_day"), 1),
                R.color.gj_text_primary,
                DeliveryKpiRules.num(num(s, "courier_days"), 0) + " kurir-hari · ±"
                        + DeliveryKpiRules.num(num(s, "couriers_per_day"), 1) + " kurir/hari" + best));
        row.addView(card6("📍 Titik per rit", DeliveryKpiRules.num(num(s, "stops_per_rit"), 1),
                R.color.gj_text_primary,
                DeliveryKpiRules.num(num(s, "rits"), 0) + " rit · "
                        + DeliveryKpiRules.num(num(s, "galon_per_rit"), 1) + " galon/rit"));
        body.addView(row);
        row = hRow();
        row.addView(card6("⚡ Order berprioritas", DeliveryKpiRules.pct(priority),
                toneColor(DeliveryKpiRules.lowerIsBetter(priority, lim.priority, lim.priorityWarn)),
                "target ≤ " + DeliveryKpiRules.pct(lim.priority) + " · ⚡ mendahului urutan jarak"));
        row.addView(card6("▶ Disiplin Jalankan", DeliveryKpiRules.pct(run),
                toneColor(DeliveryKpiRules.higherIsBetter(run, lim.run, lim.runWarn)),
                "▶ ditekan ≥ 2 mnt sebelum selesai · target ≥ " + DeliveryKpiRules.pct(lim.run)));
        body.addView(row);
    }

    private void renderStrip(JSONObject s) {
        LinearLayout b = section("Ringkasan");
        b.addView(line("Titik selesai", DeliveryKpiRules.num(num(s, "stops"), 0)));
        b.addView(line("Galon diantar", DeliveryKpiRules.num(num(s, "galon"), 0)));
        b.addView(line("Galon per order", DeliveryKpiRules.num(num(s, "galon_per_order"), 2)));
        b.addView(line("Order 1 galon", DeliveryKpiRules.pct(num(s, "single_pct"))));
        b.addView(line("Biaya kendaraan", DeliveryKpiRules.rp(num(s, "vehicle_cost"))
                + " · " + DeliveryKpiRules.rp(num(s, "cost_per_galon")) + "/galon"));
        b.addView(line("Bensin", DeliveryKpiRules.rp(num(s, "fuel_cost"))
                + " · " + DeliveryKpiRules.liters(num(s, "fuel_liters"))
                + " · " + DeliveryKpiRules.rp(num(s, "fuel_per_galon")) + "/galon"));
    }

    private void renderFuel(JSONObject vehicles) {
        body.addView(heading("⛽ Bensin per kendaraan"));
        JSONArray rows = vehicles.optJSONArray("rows");
        int shown = 0;
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject a = rows.optJSONObject(i);
            // Baris "Tanpa armada" yang cuma berisi galon tak ada gunanya di sini.
            if (a == null || (a.isNull("id") && a.optDouble("cost", 0) <= 0)) continue;
            LinearLayout b = section(str(a, "name"));
            List<View> cells = new ArrayList<>();
            cells.add(cell("Isi", times(num(a, "fuel_fills"))));
            cells.add(cell("Liter", DeliveryKpiRules.liters(num(a, "fuel_liters"))));
            cells.add(cell("Rp bensin", DeliveryKpiRules.rp(num(a, "fuel_cost"))));
            cells.add(cell("Rp/L", DeliveryKpiRules.rp(num(a, "price_per_liter"))));
            cells.add(cell("Bensin/galon", DeliveryKpiRules.rp(num(a, "fuel_per_galon"))));
            cells.add(cell("km/L", DeliveryKpiRules.num(num(a, "km_per_liter"), 1)));
            cells.add(cell("Rp/km", DeliveryKpiRules.rp(num(a, "fuel_per_km"))));
            cells.add(cell("Galon/rit", DeliveryKpiRules.num(num(a, "galon_per_rit"), 1)));
            cells.add(cell("Servis & lain", DeliveryKpiRules.rp(num(a, "other_cost"))));
            cells.add(cell("Total/galon", DeliveryKpiRules.rp(num(a, "cost_per_galon"))));
            addGrid(b, cells, 2);
            int noLiters = a.optInt("fills_without_liters", 0);
            if (noLiters > 0) b.addView(muted(noLiters + " isi tanpa liter, tidak masuk Rp/L dan km/L."));
            shown++;
        }
        if (shown == 0) body.addView(muted("Belum ada data armada pada rentang ini."));

        Double mapped = num(vehicles, "mapped_pct");
        if (mapped != null) body.addView(muted(DeliveryKpiRules.pct(mapped) + " galon terpetakan ke armada."));
        int issues = vehicles.optInt("odometer_issues", 0);
        if (issues > 0) body.addView(noticeView(issues + " jarak odometer dilewati karena angkanya janggal."));
        JSONObject stray = vehicles.optJSONObject("stray_fuel");
        if (stray != null && stray.optInt("count", 0) > 0) {
            body.addView(noticeView(stray.optInt("count") + " pengeluaran bernama bensin ("
                    + DeliveryKpiRules.rp(num(stray, "amount"))
                    + ") tercatat di kategori lain, jadi tidak ikut dihitung."));
        }

        MaterialButton add = new MaterialButton(this);
        add.setText("⛽ Catat Bensin");
        add.setAllCaps(false);
        add.setMinHeight(px(48));
        add.setOnClickListener(v -> {
            formOpened = true;
            startActivity(new Intent(this, ExpenseFormActivity.class)
                    .putExtra(ExpenseFormActivity.EXTRA_FUEL, true));
        });
        body.addView(add, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void renderFuelLog(JSONObject vehicles) {
        LinearLayout b = section("Riwayat pengisian");
        JSONArray log = vehicles.optJSONArray("fuel_log");
        if (log == null || log.length() == 0) {
            b.addView(muted("Belum ada isi bensin pada rentang ini."));
            return;
        }
        for (int i = 0; i < log.length(); i++) {
            JSONObject f = log.optJSONObject(i);
            if (f == null) continue;
            if (i > 0) b.addView(divider());
            String armada = str(f, "armada");
            b.addView(pair(DeliveryKpiRules.shortDate(str(f, "date")) + " · "
                    + (armada.isEmpty() ? "Tanpa armada" : armada), DeliveryKpiRules.rp(num(f, "amount"))));
            Double amount = num(f, "amount"), liters = num(f, "liters"), odo = num(f, "odometer_km");
            String parts = FuelRules.fuelParts(or(amount, 0), or(liters, 0), Math.round(or(odo, 0)));
            if (parts.isEmpty()) parts = "liter tidak dicatat";
            String by = str(f, "by");
            b.addView(muted(parts + (by.isEmpty() ? "" : " · " + by)));
        }
        int total = vehicles.optInt("fuel_log_total", 0);
        if (total > log.length()) b.addView(muted("Menampilkan " + log.length() + " dari " + total + " pengisian."));
    }

    private void renderWeeks(@Nullable JSONArray weeks, Limits lim) {
        if (weeks == null || weeks.length() == 0) return;
        LinearLayout b = section("Tren " + weeks.length() + " pekan");
        for (int i = weeks.length() - 1; i >= 0; i--) {
            JSONObject w = weeks.optJSONObject(i);
            if (w == null) continue;
            if (i < weeks.length() - 1) b.addView(divider());
            b.addView(subTitle(DeliveryKpiRules.shortDate(str(w, "start")) + " – "
                    + DeliveryKpiRules.shortDate(str(w, "end"))
                    + (w.optBoolean("partial", false) ? " (berjalan)" : "")));
            Double median = num(w, "median_minutes"), fast = num(w, "fast_pct");
            Double priority = num(w, "priority_pct"), run = num(w, "run_pct");
            List<View> cells = new ArrayList<>();
            cells.add(cell("Titik", DeliveryKpiRules.num(num(w, "stops"), 0)));
            cells.add(cell("Galon", DeliveryKpiRules.num(num(w, "galon"), 0)));
            cells.add(cell("Median antar", DeliveryKpiRules.duration(median),
                    toneColor(DeliveryKpiRules.lowerIsBetter(median, lim.median, lim.medianWarn))));
            cells.add(cell("≤ 2 jam", DeliveryKpiRules.pct(fast),
                    toneColor(DeliveryKpiRules.higherIsBetter(fast, lim.fast, lim.fastWarn))));
            cells.add(cell("Galon/kurir/hari", DeliveryKpiRules.num(num(w, "galon_per_courier_day"), 1)));
            cells.add(cell("Titik/rit", DeliveryKpiRules.num(num(w, "stops_per_rit"), 1)));
            cells.add(cell("⚡", DeliveryKpiRules.pct(priority),
                    toneColor(DeliveryKpiRules.lowerIsBetter(priority, lim.priority, lim.priorityWarn))));
            cells.add(cell("▶", DeliveryKpiRules.pct(run),
                    toneColor(DeliveryKpiRules.higherIsBetter(run, lim.run, lim.runWarn))));
            cells.add(cell("Biaya/galon", DeliveryKpiRules.rp(num(w, "cost_per_galon"))));
            cells.add(cell("Bensin/galon", DeliveryKpiRules.rp(num(w, "fuel_per_galon"))));
            addGrid(b, cells, 3);
        }
    }

    private void renderStaff(@Nullable JSONArray staff, Limits lim) {
        LinearLayout b = section("Per kurir");
        if (staff == null || staff.length() == 0) {
            b.addView(muted("Belum ada data kurir pada rentang ini."));
            return;
        }
        for (int i = 0; i < staff.length(); i++) {
            JSONObject o = staff.optJSONObject(i);
            if (o == null) continue;
            if (i > 0) b.addView(divider());
            b.addView(subTitle(str(o, "name")));
            Double median = num(o, "median_minutes"), fast = num(o, "fast_pct"), run = num(o, "run_pct");
            List<View> cells = new ArrayList<>();
            cells.add(cell("Hari", DeliveryKpiRules.num(num(o, "days"), 0)));
            cells.add(cell("Titik", DeliveryKpiRules.num(num(o, "stops"), 0)));
            cells.add(cell("Galon", DeliveryKpiRules.num(num(o, "galon"), 0)));
            cells.add(cell("Galon/hari", DeliveryKpiRules.num(num(o, "galon_per_day"), 1)));
            cells.add(cell("Median antar", DeliveryKpiRules.duration(median),
                    toneColor(DeliveryKpiRules.lowerIsBetter(median, lim.median, lim.medianWarn))));
            cells.add(cell("≤ 2 jam", DeliveryKpiRules.pct(fast),
                    toneColor(DeliveryKpiRules.higherIsBetter(fast, lim.fast, lim.fastWarn))));
            cells.add(cell("▶", DeliveryKpiRules.pct(run),
                    toneColor(DeliveryKpiRules.higherIsBetter(run, lim.run, lim.runWarn))));
            addGrid(b, cells, 3);
        }
    }

    private void renderHours(@Nullable JSONArray hours, Limits lim) {
        if (hours == null || hours.length() == 0) return;
        LinearLayout b = section("Waktu antar menurut jam order masuk");
        int max = 1;
        for (int i = 0; i < hours.length(); i++) {
            JSONObject h = hours.optJSONObject(i);
            if (h != null) max = Math.max(max, h.optInt("count", 0));
        }
        for (int i = 0; i < hours.length(); i++) {
            JSONObject h = hours.optJSONObject(i);
            if (h == null) continue;
            int count = h.optInt("count", 0);
            Double median = num(h, "median_minutes");
            LinearLayout row = hRow();
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, px(3), 0, px(3));
            row.addView(text(String.format(Locale.US, "%02d:00", h.optInt("hour", 0)), 12,
                    R.color.gj_text_secondary, false), fixed(44));
            LinearLayout track = new LinearLayout(this);
            track.setWeightSum(max);
            track.setBackground(round(R.color.gj_fill_subtle, 4));
            View bar = new View(this);
            bar.setBackground(round(R.color.gj_primary, 4));
            track.addView(bar, new LinearLayout.LayoutParams(0, px(10), count));
            row.addView(track, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView n = text(count + " order", 12, R.color.gj_text_secondary, false);
            n.setGravity(Gravity.END);
            row.addView(n, fixed(68));
            TextView m = text(DeliveryKpiRules.duration(median), 12,
                    toneColor(DeliveryKpiRules.lowerIsBetter(median, lim.median, lim.medianWarn)), true);
            m.setGravity(Gravity.END);
            row.addView(m, fixed(68));
            b.addView(row);
        }
        b.addView(muted("Batang = jumlah order; angka kanan = median waktu antar."));
    }

    private void renderReasons(@Nullable JSONArray reasons) {
        LinearLayout b = section("Asal ⚡ prioritas");
        if (reasons == null || reasons.length() == 0) {
            b.addView(muted("Tidak ada order ⚡ pada rentang ini."));
            return;
        }
        for (int i = 0; i < reasons.length(); i++) {
            JSONObject o = reasons.optJSONObject(i);
            if (o == null) continue;
            b.addView(pair(str(o, "label"), DeliveryKpiRules.num(num(o, "count"), 0)
                    + " · " + DeliveryKpiRules.pct(num(o, "pct")) + " titik"));
        }
        b.addView(muted("Persen dari semua titik selesai."));
    }

    private void renderGlossary() {
        LinearLayout b = section("Arti angka");
        String[] items = {
                "Waktu antar: sejak order JUAL masuk antrean sampai selesai.",
                "Kurir-hari: satu kurir yang menyelesaikan minimal satu order pada satu tanggal.",
                "Rit: order satu HP yang ▶ Jalankan-nya ditekan bersamaan.",
                "Biaya kendaraan: semua pengeluaran Kendaraan (bensin, servis, oli).",
                "Bensin/galon: rupiah bensin dibagi galon yang diantar.",
                "km/L: perkiraan dari angka odometer antar isi bensin, bandingkan per bulan."};
        for (String s : items) b.addView(muted(s));
    }

    // ------------------------------------------------------------------ komponen

    private View card6(String label, String value, int valueColor, String sub) {
        MaterialCardView card = card();
        LinearLayout b = vertical();
        b.setPadding(px(12), px(10), px(12), px(10));
        b.addView(text(label, 12, R.color.gj_text_secondary, false));
        b.addView(text(value, 22, valueColor, true));
        b.addView(text(sub, 11, R.color.gj_text_tertiary, false));
        card.addView(b);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        lp.setMargins(px(4), px(4), px(4), px(4));
        card.setLayoutParams(lp);
        return card;
    }

    /** Kartu berjudul selebar layar; kembalikan isinya. */
    private LinearLayout section(String title) {
        MaterialCardView card = card();
        LinearLayout b = vertical();
        b.setPadding(px(14), px(12), px(14), px(12));
        TextView t = text(title, 15, R.color.gj_text_primary, true);
        t.setPadding(0, 0, 0, px(6));
        b.addView(t);
        card.addView(b);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(px(4), px(6), px(4), px(4));
        body.addView(card, lp);
        return b;
    }

    private MaterialCardView card() {
        MaterialCardView c = new MaterialCardView(this);
        c.setRadius(px(12));
        c.setCardElevation(0);
        c.setStrokeColor(col(R.color.gj_divider));
        c.setStrokeWidth(px(1));
        c.setCardBackgroundColor(col(R.color.gj_surface));
        return c;
    }

    private View heading(String s) {
        TextView t = text(s, 16, R.color.gj_text_primary, true);
        t.setPadding(px(4), px(12), px(4), px(2));
        return t;
    }

    private View subTitle(String s) {
        TextView t = text(s, 13, R.color.gj_text_primary, true);
        t.setPadding(0, px(4), 0, px(2));
        return t;
    }

    /** "Label: nilai" satu baris (membungkus bila panjang). */
    private View line(String label, String value) {
        TextView t = text(label + ": " + value, 13, R.color.gj_text_primary, false);
        t.setPadding(0, px(2), 0, px(2));
        return t;
    }

    /** Teks kiri (melebar) dan nilai di kanan. */
    private View pair(String left, String right) {
        LinearLayout row = hRow();
        row.setPadding(0, px(3), 0, px(1));
        row.addView(text(left, 13, R.color.gj_text_primary, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView r = text(right, 13, R.color.gj_text_primary, true);
        r.setPadding(px(8), 0, 0, 0);
        row.addView(r);
        return row;
    }

    private View cell(String label, String value) {
        return cell(label, value, R.color.gj_text_primary);
    }

    private View cell(String label, String value, int valueColor) {
        LinearLayout b = vertical();
        b.setPadding(0, px(3), px(6), px(3));
        b.addView(text(label, 11, R.color.gj_text_tertiary, false));
        b.addView(text(value, 14, valueColor, true));
        return b;
    }

    /** Susun sel berlabel {@code cols} per baris, selebar layar (tanpa tabel yang terpotong). */
    private void addGrid(LinearLayout parent, List<View> cells, int cols) {
        LinearLayout row = null;
        for (int i = 0; i < cells.size(); i++) {
            if (i % cols == 0) {
                row = hRow();
                parent.addView(row);
            }
            row.addView(cells.get(i), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        for (int i = cells.size(); i % cols != 0 && row != null; i++) {
            row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        }
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(col(R.color.gj_divider));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(1));
        lp.setMargins(0, px(4), 0, px(4));
        v.setLayoutParams(lp);
        return v;
    }

    private View noticeView(String s) {
        TextView t = text(s, 13, R.color.gj_warning_text, false);
        t.setBackground(round(R.color.gj_warning_bg, 8));
        t.setPadding(px(12), px(8), px(12), px(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(px(4), px(4), px(4), px(6));
        t.setLayoutParams(lp);
        return t;
    }

    private TextView muted(String s) {
        TextView t = text(s, 12, R.color.gj_text_secondary, false);
        t.setPadding(px(4), px(3), px(4), px(3));
        return t;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout hRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setBaselineAligned(false);
        r.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return r;
    }

    private LinearLayout.LayoutParams fixed(int widthDp) {
        // Ikut skala huruf supaya "12 j 30 m" tak terpotong di HP berhuruf besar.
        float scale = Math.max(1f, getResources().getConfiguration().fontScale);
        return new LinearLayout.LayoutParams(Math.round(px(widthDp) * scale), ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private TextView text(String s, int sp, int colorRes, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(col(colorRes));
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private GradientDrawable round(int colorRes, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(col(colorRes));
        g.setCornerRadius(px(radiusDp));
        return g;
    }

    private static int toneColor(Tone t) {
        if (t == Tone.GOOD) return R.color.gj_success_text;
        if (t == Tone.WARN) return R.color.gj_warning_text;
        if (t == Tone.BAD) return R.color.gj_danger_text;
        return R.color.gj_text_tertiary;
    }

    private static String times(Double v) {
        return v == null ? DeliveryKpiRules.DASH : DeliveryKpiRules.num(v, 0) + "×";
    }

    /** Angka JSON; null bila kuncinya absen/null — jangan pernah jadi 0 palsu. */
    @Nullable
    private static Double num(@Nullable JSONObject o, String key) {
        if (o == null || o.isNull(key)) return null;
        double v = o.optDouble(key);
        return Double.isNaN(v) ? null : v;
    }

    private static double or(@Nullable Double v, double fallback) {
        return v != null ? v : fallback;
    }

    /** Teks JSON; "" bila null (optString bawaan mengembalikan "null"). */
    private static String str(@Nullable JSONObject o, String key) {
        return o == null || o.isNull(key) ? "" : o.optString(key, "");
    }

    private int col(int res) {
        return ContextCompat.getColor(this, res);
    }

    private int px(int d) {
        return Math.round(d * dp);
    }
}
