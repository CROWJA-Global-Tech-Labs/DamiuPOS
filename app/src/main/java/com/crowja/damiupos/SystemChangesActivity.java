package com.crowja.damiupos;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.util.SystemChangeImages;
import com.crowja.damiupos.util.SystemChangeText;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 🆕 Perubahan Sistem (khusus Admin): fitur baru, perubahan, dan perbaikan di web dan HP, padanan halaman web.
 * Selama layar terbuka daftarnya menyegarkan diri, jadi catatan baru langsung terlihat.
 */
public class SystemChangesActivity extends AppCompatActivity {

    private static final long REFRESH_MS = 30_000;

    private SyncSettings cfg;
    private String staffUuid;
    private SystemChangeUi ui;
    private SwipeRefreshLayout swipe;
    private LinearLayout body;
    private ChipGroup chips;
    private EditText search;

    /** null = periode berjalan / semua jenis. */
    @Nullable private String month, kind;
    private String q = "";
    private int seq;
    @Nullable private JSONObject data;
    /** Daftar yang sedang tampil, supaya penyegaran tanpa perubahan tidak menggambar ulang. */
    private String shown = "";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            load(true);
            main.postDelayed(this, REFRESH_MS);
        }
    };
    private final Runnable searchNow = () -> {
        String s = search.getText().toString().trim();
        if (s.equals(q)) return;
        q = s;
        load(false);
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        staffUuid = SystemChangeUi.guard(this, cfg);
        if (staffUuid == null) return;
        ui = new SystemChangeUi(this);
        setContentView(R.layout.activity_system_changes);
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        findViewById(R.id.filters).setVisibility(View.VISIBLE);
        body = findViewById(R.id.body);
        chips = findViewById(R.id.chips);
        swipe = findViewById(R.id.swipe);
        swipe.setColorSchemeColors(ui.col(R.color.gj_primary));
        swipe.setOnRefreshListener(() -> load(false));
        search = findViewById(R.id.search);
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                main.removeCallbacks(searchNow);
                main.postDelayed(searchNow, 500);
            }
        });
        search.setOnEditorActionListener((v, id, e) -> {
            main.removeCallbacks(searchNow);
            searchNow.run();
            InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (im != null) im.hideSoftInputFromWindow(v.getWindowToken(), 0);
            v.clearFocus();
            return true;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ui == null) return;
        load(data != null);
        main.postDelayed(refresh, REFRESH_MS);
    }

    @Override
    protected void onPause() {
        main.removeCallbacks(refresh);
        main.removeCallbacks(searchNow);
        super.onPause();
    }

    /** @param quiet penyegaran latar: tanpa putaran muat, dan kegagalannya tidak mengganti isi layar */
    private void load(boolean quiet) {
        final int s = ++seq;
        final String m = month, k = kind, term = q;
        if (!quiet) {
            swipe.setRefreshing(true);
            if (data == null) show("Memuat…");
        }
        new Thread(() -> {
            JSONObject res = null;
            String err = null;
            boolean denied = false;
            try {
                res = new SyncApi(cfg).systemChanges(m, k, null, term, staffUuid);
                if (!res.optBoolean("ok", false)) err = res.optString("message", "Gagal memuat.");
            } catch (SyncApi.SyncException e) {
                err = SystemChangeText.errorMessage(e.code, e.serverMessage());
                denied = e.code == 401 || e.code == 403;
            } catch (Exception e) {
                err = "Tidak bisa terhubung ke server.";
            }
            final JSONObject r = err == null ? res : null;
            final String e = err;
            final boolean deny = denied;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || s != seq) return;
                swipe.setRefreshing(false);
                if (r == null) {
                    if (deny) data = null;
                    if (!quiet || deny) show(e);
                    return;
                }
                data = r;
                if (quiet && r.toString().equals(shown)) return;
                shown = r.toString();
                render(r);
            });
        }).start();
    }

    private void show(String message) {
        shown = "";
        body.removeAllViews();
        body.addView(ui.notice(message));
    }

    private void render(JSONObject r) {
        renderChips(r);
        body.removeAllViews();
        JSONArray missing = r.optJSONArray("missing");
        if (missing != null && missing.length() > 0 && q.isEmpty()) {
            TextView n = ui.notice(missing.length() + " perubahan sudah dirilis tetapi belum ada catatannya. Ketuk untuk melihat.");
            n.setOnClickListener(v -> showMissing(missing));
            body.addView(n);
        }
        JSONArray items = r.optJSONArray("items");
        if (items == null || items.length() == 0) {
            body.addView(ui.padded(ui.text(q.isEmpty() ? "Belum ada catatan di periode ini." : "Tidak ada catatan yang cocok.", 14, R.color.gj_text_secondary, false), 24, 24));
            return;
        }
        String day = "";
        for (int i = 0; i < items.length(); i++) {
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            String d = SystemChangeText.day(SystemChangeUi.str(o, "changed_at"));
            if (!d.equals(day)) {
                day = d;
                body.addView(ui.padded(ui.text(d, 14, R.color.gj_text_primary, true), 12, 2));
            }
            body.addView(row(o));
        }
    }

    private void renderChips(JSONObject r) {
        chips.removeAllViews();
        JSONObject period = r.optJSONObject("period");
        chip("📅 " + SystemChangeUi.str(period, "label"), false, v -> pickMonth(r));
        JSONObject counts = r.optJSONObject("counts");
        JSONObject per = counts == null ? null : counts.optJSONObject("kinds");
        chip("Semua " + (counts == null ? "" : counts.optInt("total")), kind == null, v -> pickKind(null));
        JSONArray kinds = r.optJSONArray("kinds");
        for (int i = 0; kinds != null && i < kinds.length(); i++) {
            JSONObject k = kinds.optJSONObject(i);
            if (k == null) continue;
            String value = k.optString("value");
            chip(k.optString("label") + " " + (per == null ? "" : per.optInt(value)), value.equals(kind), v -> pickKind(value));
        }
    }

    private void chip(String label, boolean on, View.OnClickListener click) {
        Chip c = new Chip(this);
        c.setText(label);
        c.setTextColor(ui.col(on ? R.color.white : R.color.gj_text_primary));
        c.setChipBackgroundColor(ColorStateList.valueOf(ui.col(on ? R.color.gj_primary : R.color.gj_surface)));
        c.setChipStrokeColor(ColorStateList.valueOf(ui.col(on ? R.color.gj_primary : R.color.gj_border_strong)));
        c.setChipStrokeWidth(ui.px(1));
        c.setContentDescription(label + (on ? ", dipilih" : ""));
        c.setOnClickListener(click);
        chips.addView(c);
    }

    private void pickKind(@Nullable String value) {
        kind = value;
        load(false);
    }

    private void pickMonth(JSONObject r) {
        JSONArray months = r.optJSONArray("months");
        if (months == null || months.length() == 0) return;
        String[] labels = new String[months.length()];
        for (int i = 0; i < labels.length; i++) labels[i] = SystemChangeUi.str(months.optJSONObject(i), "label");
        new AlertDialog.Builder(this).setTitle("Pilih periode").setItems(labels, (d, which) -> {
            month = SystemChangeUi.str(months.optJSONObject(which), "value");
            load(false);
        }).show();
    }

    private void showMissing(JSONArray missing) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < missing.length(); i++) {
            JSONObject m = missing.optJSONObject(i);
            if (m == null) continue;
            s.append("• ").append(SystemChangeUi.str(m, "app")).append(m.isNull("pr") ? "" : " #" + m.optInt("pr"))
                    .append(": ").append(SystemChangeUi.str(m, "title")).append("\n");
        }
        new AlertDialog.Builder(this).setTitle("Belum ada catatannya").setMessage(s.toString().trim()).setPositiveButton("Tutup", null).show();
    }

    private View row(JSONObject o) {
        MaterialCardView card = ui.card();
        LinearLayout row = new LinearLayout(this);
        row.setPadding(ui.px(12), ui.px(12), ui.px(12), ui.px(12));
        LinearLayout left = ui.column(0);
        left.addView(ui.tags(o));
        left.addView(ui.padded(ui.text(SystemChangeUi.str(o, "title"), 15, R.color.gj_text_primary, true), 6, 2));
        TextView sum = ui.text(SystemChangeUi.str(o, "summary"), 13, R.color.gj_text_secondary, false);
        sum.setMaxLines(4);
        sum.setEllipsize(TextUtils.TruncateAt.END);
        left.addView(sum);
        left.addView(ui.padded(ui.text(SystemChangeText.meta(SystemChangeUi.str(o, "changed_at"), o.optInt("image_count"), SystemChangeUi.str(o, "version")),
                12, R.color.gj_text_tertiary, false), 6, 0));
        row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!o.isNull("thumb_id")) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackground(ui.round(R.color.gj_fill_subtle, 8));
            iv.setClipToOutline(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ui.px(72), ui.px(96));
            lp.setMarginStart(ui.px(10));
            row.addView(iv, lp);
            SystemChangeImages.into(this, cfg, staffUuid, o.optLong("thumb_id"), true, null, ui.px(72), iv, () -> iv.setVisibility(View.GONE));
        }
        card.addView(row);
        card.setOnClickListener(v -> startActivity(new Intent(this, SystemChangeDetailActivity.class)
                .putExtra(SystemChangeDetailActivity.EXTRA_ID, o.optLong("id"))));
        return card;
    }
}
