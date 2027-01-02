package com.crowja.damiupos.report;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.crowja.damiupos.CustomerDetailActivity;
import com.crowja.damiupos.R;
import com.crowja.damiupos.db.CustomerDao;
import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.model.Customer;
import com.crowja.damiupos.sync.LocationReporter;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.util.ActiveCustomersRules;
import com.crowja.damiupos.view.StackedBarChart;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Tab "Konsumen aktif" di Laporan (khusus Admin): jumlah konsumen yang membeli per hari, pekan, bulan, atau tahun, siapa yang baru,
 * dan siapa yang berhenti. Semua angka se-cabang dari {@link SyncApi#activeCustomers}, sama dengan tab Konsumen Aktif di web; panel ini
 * tidak berhitung. Balasan terakhir tiap jenjang disimpan untuk dilihat saat offline.
 */
public final class ActiveCustomersPanel {

    private static final String TAG = "ActiveCustomers";
    private static final String CACHE_PREFIX = "active_customers_cache_";
    /** Nama yang langsung tampil; sisanya lewat tombol, supaya Riwayat tidak terdorong jauh ke bawah. */
    private static final int NAMES_SHORT = 10;
    private static final String SCOPE = "_scope", CACHED_AT = "_cached_at";

    private final Activity act;
    private final SwipeRefreshLayout swipe;
    private final LinearLayout root;
    private final SettingsDao settings;
    private final String scope;
    private final float dp;

    private String gran = ActiveCustomersRules.DEFAULT_GRAN;
    /** Periode yang dipilih; null = biar server memilih (yang terakhir selesai). */
    @Nullable
    private String period;
    @Nullable
    private String segment;
    private boolean allNames;
    private int seq;
    @Nullable
    private JSONObject data;
    @Nullable
    private String notice;

    public ActiveCustomersPanel(Activity act, SwipeRefreshLayout swipe, LinearLayout root) {
        this.act = act;
        this.swipe = swipe;
        this.root = root;
        this.settings = new SettingsDao(DatabaseHelper.getInstance(act));
        this.scope = SalesTrendPanel.scope(act, settings);
        this.dp = act.getResources().getDisplayMetrics().density;
        swipe.setOnRefreshListener(this::load);
        swipe.setColorSchemeColors(col(R.color.gj_primary));
    }

    public void start() {
        open(gran);
    }

    private void open(String g) {
        gran = g;
        period = null;
        segment = null;
        allNames = false;
        data = readCache(g);
        notice = data != null ? "Memperbarui…" : null;
        render();
        load();
    }

    // ------------------------------------------------------------------ data

    private void load() {
        final int s = ++seq;
        final String g = gran, p = period;
        final SyncSettings cfg = new SyncSettings(settings);
        if (!cfg.isEnrolled()) {
            swipe.setRefreshing(false);
            notice = "Perangkat belum terhubung ke server, jadi konsumen aktif belum bisa dimuat.";
            render();
            return;
        }
        swipe.setRefreshing(true);
        final String staff = LocationReporter.currentStaffUuid(act);
        new Thread(() -> {
            JSONObject res = null;
            String err = null;
            boolean denied = false;
            try {
                res = new SyncApi(cfg).activeCustomers(g, p, staff);
                if (!res.optBoolean("ok", false)) err = res.optString("message", "Gagal memuat.");
            } catch (SyncApi.SyncException se) {
                String m = se.serverMessage();
                err = m != null ? m : "Ditolak server (kode " + se.code + ").";
                denied = se.code == 401 || se.code == 403;
            } catch (Exception e) {
                err = "Tidak bisa terhubung ke server.";
            }
            final JSONObject r = err == null ? res : null;
            final String e = err;
            final boolean deny = denied;
            act.runOnUiThread(() -> {
                if (act.isFinishing() || act.isDestroyed() || s != seq) return;
                swipe.setRefreshing(false);
                if (r != null) {
                    data = r;
                    notice = null;
                    if (p == null) writeCache(g, r);
                } else if (deny) {
                    // Ditolak (peran dicabut / staf nonaktif): jangan tampilkan angka tersimpan.
                    for (String x : ActiveCustomersRules.GRANS) settings.set(CACHE_PREFIX + x, "");
                    data = null;
                    notice = e;
                } else {
                    JSONObject cached = data != null ? data : readCache(g);
                    data = cached;
                    notice = cached == null ? e : e + " Menampilkan data " + stamp(cached) + ".";
                }
                render();
            });
        }).start();
    }

    @Nullable
    private JSONObject readCache(String g) {
        try {
            String raw = settings.get(CACHE_PREFIX + g, "");
            if (raw.isEmpty()) return null;
            JSONObject o = new JSONObject(raw);
            return scope.equals(o.optString(SCOPE, "")) ? o : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private void writeCache(String g, JSONObject r) {
        try {
            r.put(CACHED_AT, System.currentTimeMillis());
            r.put(SCOPE, scope);
            settings.set(CACHE_PREFIX + g, r.toString());
        } catch (Throwable t) {
            Log.w(TAG, "cache", t);
        }
    }

    private static String stamp(JSONObject r) {
        long at = r.optLong(CACHED_AT, 0);
        return at <= 0 ? "sebelumnya" : "tersimpan " + new SimpleDateFormat("d/M HH:mm", Locale.US).format(new Date(at));
    }

    // ------------------------------------------------------------------ tampilan

    private void render() {
        root.removeAllViews();
        ChipGroup g = new ChipGroup(act);
        for (String x : ActiveCustomersRules.GRANS) {
            Chip c = chip(ActiveCustomersRules.granLabel(x), x.equals(gran));
            c.setOnClickListener(v -> {
                if (x.equals(gran)) c.setChecked(true);
                else open(x);
            });
            g.addView(c);
        }
        root.addView(g);
        if (notice != null) root.addView(noticeView(notice));
        if (data == null) {
            if (notice == null) root.addView(muted("Memuat konsumen aktif se-cabang…"));
            return;
        }
        try {
            renderData(data);
        } catch (Throwable t) {
            Log.w(TAG, "render", t);
            root.addView(noticeView("Data konsumen aktif tidak bisa ditampilkan."));
        }
    }

    private void renderData(JSONObject r) throws Exception {
        JSONArray rows = r.getJSONArray("rows");
        if (rows.length() == 0) {
            root.addView(muted("Belum ada penjualan yang selesai, jadi belum ada konsumen aktif untuk dihitung."));
            return;
        }
        JSONObject detail = r.optJSONObject("detail");
        String want = period != null ? period : detail != null ? detail.optString("key") : "";
        int at = rows.length() - 1;
        for (int i = 0; i < rows.length(); i++) if (rows.getJSONObject(i).getString("key").equals(want)) at = i;
        JSONObject row = rows.getJSONObject(at);

        JSONObject seg = r.getJSONObject("segments");
        List<String> keys = new ArrayList<>();
        for (Iterator<String> it = seg.keys(); it.hasNext(); ) keys.add(it.next());
        List<String> parts = new ArrayList<>(keys);
        parts.remove("hilang");

        renderPeriod(row, seg, keys);
        renderChart(rows, at, seg, parts);
        // Rincian nama milik periode lain (mis. baru saja pindah batang): tunggu balasannya.
        if (detail != null && row.getString("key").equals(detail.optString("key"))) renderNames(detail, seg, keys);
        else root.addView(muted(swipe.isRefreshing() ? "Memuat nama konsumen…" : "Nama konsumen periode ini belum tersimpan di HP. Tarik ke bawah untuk memuat ulang."));
        renderHistory(rows, at, parts, keys.contains("hilang"));
        root.addView(muted("Aktif berarti minimal satu pembelian yang sudah selesai. Satu orang dihitung sekali walau datanya ada di beberapa HP."
                + ("bulan".equals(gran) ? " Satu bulan mengikuti periode potong gaji depot." : "")
                + " Pembeli \"Umum\" tidak dihitung."));
    }

    private void renderPeriod(JSONObject row, JSONObject seg, List<String> keys) throws Exception {
        boolean running = row.optBoolean("running");
        LinearLayout b = cardBody(row.getString("label") + (running ? " (masih berjalan)" : ""));
        b.addView(text(ActiveCustomersRules.num(row.getInt("active")), 30, R.color.gj_text_primary, true));
        b.addView(text("konsumen aktif", 13, R.color.gj_text_secondary, false));
        if (running) {
            // Periode berjalan tidak dibanding periode penuh: selisihnya selalu tampak turun.
            if (!row.isNull("same_active")) {
                b.addView(text("Di hari yang sama " + ActiveCustomersRules.before(gran) + ": " + ActiveCustomersRules.num(row.getInt("same_active")), 13,
                        R.color.gj_text_secondary, false));
            }
        } else if (!row.isNull("prev_active")) {
            int now = row.getInt("active"), prev = row.getInt("prev_active");
            b.addView(text(ActiveCustomersRules.delta(now, prev), 13,
                    now > prev ? R.color.gj_success_text : now < prev ? R.color.gj_danger_text : R.color.gj_text_secondary, true));
        }
        for (String k : keys) b.addView(line(seg.getString(k), ActiveCustomersRules.info(k, gran, running), ActiveCustomersRules.num(row.getInt(k))));
        if (!row.isNull("galon_per")) {
            b.addView(line("Galon per konsumen", ActiveCustomersRules.dec(row.getDouble("orders_per")) + " pesanan, " + ActiveCustomersRules.rp(row.getDouble("revenue_per")),
                    ActiveCustomersRules.dec(row.getDouble("galon_per"))));
        }
        if (keys.contains("hilang") && !row.isNull("retention")) {
            b.addView(line("Retensi", "Bagian dari konsumen " + ActiveCustomersRules.before(gran) + " yang membeli lagi", ActiveCustomersRules.dec(row.getDouble("retention")) + "%"));
        }
        if (row.optBoolean("first_record")) {
            b.addView(text("Catatan depot baru mulai di " + ActiveCustomersRules.unit(gran) + " ini, jadi pelanggan lama pun tampak baru.", 12, R.color.gj_text_secondary, false));
        }
    }

    private void renderChart(JSONArray rows, int at, JSONObject seg, List<String> parts) throws Exception {
        LinearLayout b = cardBody("Konsumen aktif per " + ActiveCustomersRules.unit(gran));
        LinearLayout legend = new LinearLayout(act);
        int[] colors = new int[parts.size()];
        for (int k = 0; k < parts.size(); k++) {
            colors[k] = col(partColor(parts.get(k)));
            View dot = new View(act);
            GradientDrawable d = new GradientDrawable();
            d.setColor(colors[k]);
            d.setCornerRadius(px(2));
            dot.setBackground(d);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(10), px(10));
            lp.setMargins(k == 0 ? 0 : px(14), 0, px(5), 0);
            legend.addView(dot, lp);
            legend.addView(text(seg.getString(parts.get(k)), 12, R.color.gj_text_secondary, false));
        }
        legend.setGravity(Gravity.CENTER_VERTICAL);
        b.addView(legend);

        List<StackedBarChart.Bar> bars = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject x = rows.getJSONObject(i);
            int[] v = new int[parts.size()];
            for (int k = 0; k < v.length; k++) v[k] = x.getInt(parts.get(k));
            bars.add(new StackedBarChart.Bar(x.getString("short"), v, x.getInt("active"), x.optBoolean("running")));
        }
        StackedBarChart chart = new StackedBarChart(act);
        chart.setData(bars, colors, at, i -> pick(rows, i));
        chart.setContentDescription("Grafik konsumen aktif per " + ActiveCustomersRules.unit(gran) + ". Angkanya ada di tabel Riwayat.");
        HorizontalScrollView scroll = new HorizontalScrollView(act);
        scroll.setFillViewport(true);
        scroll.addView(chart, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        b.addView(scroll);
        b.addView(text("Ketuk batang untuk melihat rinciannya. Batang pudar masih berjalan.", 12, R.color.gj_text_secondary, false));
        scroll.post(() -> scroll.scrollTo(Math.max(0, chart.leftOf(at) - scroll.getWidth() * 2 / 3), 0));
    }

    private void pick(JSONArray rows, int i) {
        JSONObject x = rows.optJSONObject(i);
        if (x == null) return;
        period = x.optString("key");
        allNames = false;
        swipe.setRefreshing(true);
        render();
        load();
    }

    private void renderNames(JSONObject detail, JSONObject seg, List<String> keys) throws Exception {
        JSONObject all = detail.getJSONObject("segments");
        if (segment == null || !all.has(segment)) segment = keys.get(keys.size() - 1);
        LinearLayout b = cardBody("Nama konsumen");
        ChipGroup g = new ChipGroup(act);
        for (String k : keys) {
            Chip c = chip(seg.getString(k) + " " + ActiveCustomersRules.num(all.getJSONObject(k).getInt("count")), k.equals(segment));
            c.setOnClickListener(v -> {
                segment = k;
                allNames = false;
                render();
            });
            g.addView(c);
        }
        b.addView(g);
        JSONObject list = all.getJSONObject(segment);
        JSONArray names = list.getJSONArray("rows");
        if (names.length() == 0) b.addView(muted("Tidak ada."));
        int shown = allNames ? names.length() : Math.min(NAMES_SHORT, names.length());
        for (int i = 0; i < shown; i++) {
            JSONObject c = names.getJSONObject(i);
            View v = line(c.getString("name") + (c.optBoolean("reseller") ? " (reseller)" : ""),
                    ActiveCustomersRules.num(c.getInt("orders")) + " pesanan, terakhir " + shortDate(c.getString("last")), ActiveCustomersRules.num(c.getInt("galon")) + " galon");
            final String uuid = c.isNull("uuid") ? null : c.optString("uuid", null);
            if (uuid != null) {
                v.setClickable(true);
                v.setOnClickListener(x -> openCustomer(uuid));
            }
            b.addView(v);
        }
        if (shown < names.length()) {
            MaterialButton more = new MaterialButton(act, null, com.google.android.material.R.attr.borderlessButtonStyle);
            more.setText("Tampilkan " + names.length() + " nama");
            more.setAllCaps(false);
            more.setOnClickListener(v -> {
                allNames = true;
                render();
            });
            b.addView(more);
        }
        int count = list.getInt("count");
        String foot = ("hilang".equals(segment) ? "Pesanan dan galonnya dari " + ActiveCustomersRules.before(gran) + ". " : "")
                + (shown == names.length() && count > shown ? "Hanya " + names.length() + " teratas dari " + ActiveCustomersRules.num(count) + " yang ditampilkan." : "");
        if (!foot.isEmpty()) b.addView(text(foot.trim(), 12, R.color.gj_text_secondary, false));
    }

    private void openCustomer(String uuid) {
        Customer c = new CustomerDao(DatabaseHelper.getInstance(act)).getBySyncUuid(uuid);
        if (c == null) {
            Toast.makeText(act, "Data pelanggan ini tidak ada di HP ini.", Toast.LENGTH_SHORT).show();
            return;
        }
        act.startActivity(new Intent(act, CustomerDetailActivity.class).putExtra("customer_id", c.getId()));
    }

    private void renderHistory(JSONArray rows, int at, List<String> parts, boolean churn) throws Exception {
        LinearLayout b = cardBody("Riwayat");
        for (int i = rows.length() - 1; i >= 0; i--) {
            JSONObject x = rows.getJSONObject(i);
            StringBuilder sub = new StringBuilder();
            for (String k : parts) sub.append(sub.length() == 0 ? "" : ", ").append(ActiveCustomersRules.num(x.getInt(k))).append(' ').append(k);
            if (churn) sub.append(", ").append(ActiveCustomersRules.num(x.getInt("hilang"))).append(x.optBoolean("running") ? " belum membeli lagi" : " hilang");
            View v = line(x.getString("label") + (x.optBoolean("running") ? " (berjalan)" : ""), sub.toString(), ActiveCustomersRules.num(x.getInt("active")));
            if (i == at) v.setBackgroundColor(col(R.color.gj_fill_subtle));
            final int pos = i;
            v.setClickable(true);
            v.setOnClickListener(y -> {
                pick(rows, pos);
                // Rinciannya ada di kartu paling atas.
                ((View) root.getParent()).scrollTo(0, 0);
            });
            b.addView(v);
        }
    }

    // ------------------------------------------------------------------ kepingan

    private static int partColor(String k) {
        return "baru".equals(k) ? R.color.active_new : "kembali".equals(k) ? R.color.active_back : R.color.active_kept;
    }

    /** Judul dan keterangan di kiri, angka di kanan. */
    private View line(String title, String sub, String value) {
        LinearLayout r = new LinearLayout(act);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(4), px(8), px(4), px(8));
        r.setMinimumHeight(px(48));
        LinearLayout l = new LinearLayout(act);
        l.setOrientation(LinearLayout.VERTICAL);
        l.addView(text(title, 14, R.color.gj_text_primary, false));
        if (!sub.isEmpty()) l.addView(text(sub, 12, R.color.gj_text_secondary, false));
        r.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = text(value, 15, R.color.gj_text_primary, true);
        v.setPadding(px(12), 0, 0, 0);
        r.addView(v);
        return r;
    }

    private Chip chip(String text, boolean checked) {
        Chip c = new Chip(act);
        c.setText(text);
        c.setCheckable(true);
        c.setChecked(checked);
        c.setCheckedIconVisible(false);
        c.setTextColor(col(checked ? R.color.white : R.color.gj_text_primary));
        c.setChipBackgroundColor(ColorStateList.valueOf(col(checked ? R.color.gj_primary : R.color.gj_surface)));
        c.setChipStrokeColor(ColorStateList.valueOf(col(checked ? R.color.gj_primary : R.color.gj_border_strong)));
        c.setChipStrokeWidth(dp);
        c.setContentDescription(text + (checked ? ", dipilih" : ""));
        return c;
    }

    private LinearLayout cardBody(String title) {
        MaterialCardView c = new MaterialCardView(act);
        c.setRadius(px(12));
        c.setCardElevation(0);
        c.setStrokeColor(col(R.color.gj_divider));
        c.setStrokeWidth(px(1));
        c.setCardBackgroundColor(col(R.color.gj_surface));
        LinearLayout b = new LinearLayout(act);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(px(16), px(12), px(16), px(12));
        TextView t = text(title, 16, R.color.gj_text_primary, true);
        t.setPadding(0, 0, 0, px(8));
        b.addView(t);
        c.addView(b);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, px(8), 0, px(4));
        root.addView(c, lp);
        return b;
    }

    private View noticeView(String s) {
        TextView t = text(s, 13, R.color.gj_warning_text, false);
        GradientDrawable g = new GradientDrawable();
        g.setColor(col(R.color.gj_warning_bg));
        g.setCornerRadius(px(8));
        t.setBackground(g);
        t.setPadding(px(12), px(8), px(12), px(8));
        return t;
    }

    private TextView muted(String s) {
        TextView t = text(s, 12, R.color.gj_text_secondary, false);
        t.setPadding(px(4), px(8), px(4), px(8));
        return t;
    }

    private TextView text(String s, int sp, int colorRes, boolean bold) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(col(colorRes));
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private static String shortDate(String ymd) {
        String[] p = ymd.split("-");
        return p.length == 3 ? Integer.parseInt(p[2]) + "/" + Integer.parseInt(p[1]) : ymd;
    }

    private int col(int res) {
        return ContextCompat.getColor(act, res);
    }

    private int px(int d) {
        return Math.round(d * dp);
    }
}
