package com.crowja.damiupos;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.FileProvider;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.util.MiniMarkdown;
import com.crowja.damiupos.util.SystemChangeImages;
import com.crowja.damiupos.util.SystemChangeText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;

/** Rincian satu catatan Perubahan Sistem: ringkasan, gambar, cara pakai, dan log teknisnya. */
public class SystemChangeDetailActivity extends AppCompatActivity {

    public static final String EXTRA_ID = "system_change_id";

    private SyncSettings cfg;
    private String staffUuid;
    private SystemChangeUi ui;
    private SwipeRefreshLayout swipe;
    private LinearLayout body;
    private long id;
    private boolean opening;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        staffUuid = SystemChangeUi.guard(this, cfg);
        if (staffUuid == null) return;
        id = getIntent().getLongExtra(EXTRA_ID, 0);
        ui = new SystemChangeUi(this);
        setContentView(R.layout.activity_system_changes);
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        body = findViewById(R.id.body);
        swipe = findViewById(R.id.swipe);
        swipe.setColorSchemeColors(ui.col(R.color.gj_primary));
        swipe.setOnRefreshListener(this::load);
        load();
    }

    private void load() {
        swipe.setRefreshing(true);
        new Thread(() -> {
            JSONObject item = null;
            String err = null;
            try {
                item = new SyncApi(cfg).systemChange(id, staffUuid).optJSONObject("item");
                if (item == null) err = "Gagal memuat.";
            } catch (SyncApi.SyncException e) {
                err = SystemChangeText.errorMessage(e.code, e.serverMessage());
            } catch (Exception e) {
                err = "Tidak bisa terhubung ke server.";
            }
            final JSONObject o = item;
            final String e = err;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                swipe.setRefreshing(false);
                body.removeAllViews();
                if (o != null) render(o);
                else body.addView(ui.notice(e));
            });
        }).start();
    }

    private void render(JSONObject o) {
        LinearLayout b = section();
        b.addView(ui.tags(o));
        b.addView(ui.padded(ui.text(SystemChangeUi.str(o, "title"), 18, R.color.gj_text_primary, true), 8, 2));
        String at = SystemChangeUi.str(o, "changed_at"), version = SystemChangeUi.str(o, "version");
        b.addView(ui.text(SystemChangeText.day(at) + ", " + SystemChangeText.time(at) + (version.isEmpty() ? "" : " · " + version), 12, R.color.gj_text_tertiary, false));
        TextView sum = ui.padded(ui.text(SystemChangeUi.str(o, "summary"), 14, R.color.gj_text_primary, false), 10, 0);
        sum.setTextIsSelectable(true);
        b.addView(sum);

        JSONArray images = o.optJSONArray("images");
        for (int i = 0; images != null && i < images.length(); i++) {
            JSONObject f = images.optJSONObject(i);
            if (f != null) image(b, f);
        }
        if ((images == null || images.length() == 0) && !o.isNull("no_image_reason")) {
            b.addView(ui.padded(ui.text("Tanpa gambar: " + SystemChangeUi.str(o, "no_image_reason"), 12, R.color.gj_text_tertiary, false), 10, 0));
        }

        String text = SystemChangeUi.str(o, "body").trim();
        if (!text.isEmpty()) section().addView(markdown(text));

        LinearLayout log = section();
        TextView head = ui.text("Log teknis ▾", 14, R.color.gj_text_primary, true);
        head.setMinHeight(ui.px(40));
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        log.addView(head);
        LinearLayout inner = ui.column(0);
        inner.setVisibility(View.GONE);
        head.setOnClickListener(v -> {
            boolean open = inner.getVisibility() != View.VISIBLE;
            inner.setVisibility(open ? View.VISIBLE : View.GONE);
            head.setText(open ? "Log teknis ▴" : "Log teknis ▾");
        });
        inner.addView(markdown(SystemChangeUi.str(o, "log").trim()));
        JSONArray refs = o.optJSONArray("refs");
        for (int i = 0; refs != null && i < refs.length(); i++) {
            JSONObject r = refs.optJSONObject(i);
            String url = SystemChangeUi.str(r, "url");
            inner.addView(link(SystemChangeUi.str(r, "label"), url.isEmpty() ? null : v -> open(new Intent(Intent.ACTION_VIEW, Uri.parse(url)))));
        }
        log.addView(inner);

        JSONArray files = o.optJSONArray("files");
        if (files != null && files.length() > 0) {
            LinearLayout fs = section();
            fs.addView(ui.text("Berkas", 14, R.color.gj_text_primary, true));
            for (int i = 0; i < files.length(); i++) {
                JSONObject f = files.optJSONObject(i);
                if (f == null) continue;
                fs.addView(link(SystemChangeUi.str(f, "name") + " (" + SystemChangeText.size(f.optLong("size")) + ")",
                        v -> openFile(f.optLong("id"), SystemChangeUi.str(f, "mime"))));
            }
        }
    }

    private LinearLayout section() {
        com.google.android.material.card.MaterialCardView card = ui.card();
        LinearLayout b = ui.column(14);
        card.addView(b);
        body.addView(card);
        return b;
    }

    /** Gambar selebar kartu dengan tinggi sesuai ukuran aslinya; ketuk untuk membuka di Galeri (bisa diperbesar). */
    private void image(LinearLayout into, JSONObject f) {
        int width = getResources().getDisplayMetrics().widthPixels - ui.px(12 * 2 + 14 * 2 + 2);
        int w = Math.max(1, f.optInt("width", 1)), h = Math.max(1, f.optInt("height", 1));
        // Tangkapan layar yang pendek atau sempit tidak dipaksa lebih besar dari aslinya.
        int show = Math.min(width, Math.max(ui.px(160), w));
        ImageView iv = new ImageView(this);
        iv.setBackground(ui.round(R.color.gj_fill_subtle, 8));
        iv.setClipToOutline(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        String caption = SystemChangeUi.str(f, "caption"), mime = SystemChangeUi.str(f, "mime");
        iv.setContentDescription(caption);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(show, Math.round(show * (float) h / w));
        lp.topMargin = ui.px(12);
        into.addView(iv, lp);
        TextView cap = ui.padded(ui.text(caption, 12, R.color.gj_text_tertiary, false), 4, 0);
        into.addView(cap);
        SystemChangeImages.into(this, cfg, staffUuid, f.optLong("id"), false, mime, show, iv, () -> cap.setText("Gambar gagal dimuat. Tarik ke bawah untuk mengulang. " + caption));
        iv.setOnClickListener(v -> openFile(f.optLong("id"), mime));
    }

    private TextView markdown(String md) {
        int head = ui.col(R.color.gj_text_primary);
        TextView t = ui.text(MiniMarkdown.render(this, md.replace("`", ""), head, head), 14, R.color.gj_text_secondary, false);
        t.setTextIsSelectable(true);
        return t;
    }

    private TextView link(String label, View.OnClickListener click) {
        TextView t = ui.text(label, 14, click == null ? R.color.gj_text_secondary : R.color.gj_primary, false);
        t.setMinHeight(ui.px(44));
        t.setGravity(android.view.Gravity.CENTER_VERTICAL);
        t.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        t.setOnClickListener(click);
        return t;
    }

    private void openFile(long fileId, String mime) {
        if (opening) return;
        opening = true;
        swipe.setRefreshing(true);
        new Thread(() -> {
            File f = null;
            try {
                // Gambar memakai berkas cache yang sama dengan yang sedang tampil.
                f = SystemChangeImages.fetch(getApplicationContext(), cfg, staffUuid, fileId, false, SystemChangeText.extension(mime));
            } catch (Exception ignored) {
                // diberitahukan di bawah
            }
            final File out = f;
            runOnUiThread(() -> {
                opening = false;
                if (isFinishing() || isDestroyed()) return;
                swipe.setRefreshing(false);
                if (out == null) {
                    Toast.makeText(this, "Berkas gagal diunduh.", Toast.LENGTH_LONG).show();
                    return;
                }
                Uri u = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", out);
                open(new Intent(Intent.ACTION_VIEW).setDataAndType(u, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            });
        }).start();
    }

    private void open(Intent i) {
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Tidak ada aplikasi untuk membukanya.", Toast.LENGTH_LONG).show();
        }
    }
}
