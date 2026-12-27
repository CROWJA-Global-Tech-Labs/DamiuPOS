package com.crowja.damiupos;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.sync.LocationReporter;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.util.GalonText;
import com.crowja.damiupos.util.MoraleText;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.UUID;

/**
 * "Poin Saya": pesanan mana yang menambah poin dan alasannya, kabar baik dari pelanggan, dan suara staf.
 *
 * <p>Semua angka dan alasannya dari server ({@code /api/staff/*}, hitungan yang sama dengan slip gaji). Layar ini tidak menghitung
 * apa pun; mengirim laporan di sini tidak pernah menjadi syarat Pulang.
 */
public class MoraleActivity extends AppCompatActivity {

    static final String EXTRA_TAB = "tab";
    static final int TAB_POINTS = 0;
    static final int TAB_NEWS = 1;
    static final int TAB_VOICES = 2;

    private static final String[] TITLES = {"Rincian poin", "Kabar baik", "Suara staf"};
    private static final String STATE_NOTE = "voice_note";
    private static final String STATE_TOPIC = "voice_topic";
    private static final String STATE_UUID = "voice_uuid";

    private interface Req {
        JSONObject call(SyncApi api) throws Exception;
    }

    private interface Done {
        void run(JSONObject r);
    }

    private interface Fail {
        void run(String message);
    }

    private SwipeRefreshLayout swipe;
    private LinearLayout content;
    private SyncSettings cfg;
    private String staff;
    private int tab = TAB_POINTS;
    private int seq;

    // Laporan yang sedang ditulis bertahan saat pindah tab, layar diputar, atau gagal terkirim.
    private String voiceNote = "";
    private String voiceTopic = "";
    private String voiceUuid = UUID.randomUUID().toString();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_morale);
        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        staff = LocationReporter.currentStaffUuid(this);
        content = findViewById(R.id.content);
        swipe = findViewById(R.id.swipe);
        swipe.setOnRefreshListener(this::load);
        tab = getIntent().getIntExtra(EXTRA_TAB, TAB_POINTS);
        if (state != null) {
            tab = state.getInt(EXTRA_TAB, tab);
            voiceNote = state.getString(STATE_NOTE, "");
            voiceTopic = state.getString(STATE_TOPIC, "");
            voiceUuid = state.getString(STATE_UUID, voiceUuid);
        }
        TabLayout tabs = findViewById(R.id.tabs);
        for (int i = 0; i < TITLES.length; i++) tabs.addTab(tabs.newTab().setText(TITLES[i]), i == tab);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab t) {
                tab = t.getPosition();
                content.removeAllViews();
                load();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab t) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab t) {
            }
        });
        load();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(EXTRA_TAB, tab);
        out.putString(STATE_NOTE, voiceNote);
        out.putString(STATE_TOPIC, voiceTopic);
        out.putString(STATE_UUID, voiceUuid);
    }

    private void load() {
        if (!cfg.isEnrolled() || staff == null || staff.isEmpty()) {
            swipe.setRefreshing(false);
            empty("Masuk dulu dengan PIN Anda di HP yang terhubung ke server.");
            return;
        }
        swipe.setRefreshing(true);
        final int at = tab;
        call(api -> at == TAB_POINTS ? api.staffPoints(staff, null) : at == TAB_NEWS ? api.staffNews(staff) : api.staffVoices(staff), r -> {
            swipe.setRefreshing(false);
            content.removeAllViews();
            if (at == TAB_POINTS) showPoints(r);
            else if (at == TAB_NEWS) showNews(r);
            else showVoices(r);
            MoraleFeed.expire();   // yang baru sudah terbaca
        }, m -> {
            swipe.setRefreshing(false);
            if (content.getChildCount() == 0) empty(m);
            else toast(m);
        }, true);
    }

    /** @param latest true = hasilnya dibuang bila sementara itu pengguna sudah memuat yang lain */
    private void call(Req req, Done done, Fail fail, boolean latest) {
        final int mine = latest ? ++seq : seq;
        new Thread(() -> {
            JSONObject r = null;
            String err = null;
            try {
                r = req.call(new SyncApi(cfg));
            } catch (SyncApi.SyncException e) {
                err = MoraleText.error(e.code, e.serverMessage());
            } catch (Exception e) {
                err = MoraleText.error(0, null);
            }
            final JSONObject ok = r;
            final String bad = err;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || (latest && mine != seq)) return;
                if (ok != null) done.run(ok);
                else fail.run(bad);
            });
        }, "morale").start();
    }

    // ------------------------------------------------------------------ Rincian poin

    private void showPoints(JSONObject r) {
        LinearLayout top = card();
        text(top, "Periode gaji " + r.optString("label"), 12, R.color.gj_text_secondary, false);
        text(top, GalonText.num(r.optDouble("points")) + " poin", 24, R.color.gj_text_primary, true);
        double lost = r.optDouble("lost", 0);
        if (lost > 0) text(top, GalonText.num(lost) + " galon belum menambah poin. Ketuk harinya untuk melihat alasannya.", 13, R.color.gj_text_secondary, false);
        double other = r.optDouble("elsewhere", 0);
        if (other > 0) text(top, GalonText.num(other) + " poin tercatat di nama Anda di HP lain. Beri tahu admin supaya disatukan.", 13, R.color.gj_warning_text, false);
        text(top, "Perkiraan sampai cut-off. Angka akhirnya di slip gaji.", 12, R.color.gj_text_secondary, false);

        JSONArray days = r.optJSONArray("days");
        for (int i = 0; days != null && i < days.length(); i++) day(days.optJSONObject(i));
        if (days == null || days.length() == 0) text(card(), "Belum ada pesanan selesai di periode ini.", 14, R.color.gj_text_secondary, false);

        JSONArray asked = r.optJSONArray("corrections");
        if (asked == null || asked.length() == 0) return;
        heading("Koreksi yang Anda ajukan");
        for (int i = 0; i < asked.length(); i++) {
            JSONObject c = asked.optJSONObject(i);
            LinearLayout box = card();
            status(box, c.optString("label"), c.optString("status"), c.optBoolean("unread"));
            text(box, c.optString("note"), 14, R.color.gj_text_primary, false);
            text(box, "Diajukan " + c.optString("sent_label") + (c.optDouble("added", 0) > 0 ? " · ditambah " + GalonText.num(c.optDouble("added")) + " poin" : ""),
                    12, R.color.gj_text_secondary, false);
            if (has(c, "answer")) text(box, "Jawaban: " + c.optString("answer"), 13, R.color.gj_text_primary, false);
        }
    }

    /** Satu hari: diketuk membuka pesanannya di tempat. */
    private void day(JSONObject d) {
        LinearLayout box = card();
        LinearLayout head = row(box);
        text(head, d.optString("label"), 14, R.color.gj_text_primary, true).setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        text(head, MoraleText.day(d.optDouble("points"), d.optDouble("lost", 0)), 13, R.color.gj_text_secondary, false);
        TextView arrow = text(head, "  ▾", 14, R.color.gj_text_secondary, false);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout orders = new LinearLayout(this);
        orders.setOrientation(LinearLayout.VERTICAL);
        orders.setVisibility(View.GONE);
        box.addView(orders);
        head.setMinimumHeight(dp(40));
        head.setContentDescription(d.optString("label") + ", " + MoraleText.day(d.optDouble("points"), d.optDouble("lost", 0)) + ". Ketuk untuk melihat pesanannya.");
        head.setOnClickListener(v -> {
            boolean open = orders.getVisibility() != View.VISIBLE;
            orders.setVisibility(open ? View.VISIBLE : View.GONE);
            arrow.setText(open ? "  ▴" : "  ▾");
            if (open) loadDay(d.optString("date"), orders);
        });
    }

    private void loadDay(String date, LinearLayout into) {
        if (into.getChildCount() == 0) text(into, "Memuat…", 13, R.color.gj_text_secondary, false);
        call(api -> api.staffPoints(staff, date), r -> {
            into.removeAllViews();
            JSONArray rows = r.optJSONArray("rows");
            for (int i = 0; rows != null && i < rows.length(); i++) order(into, rows.optJSONObject(i), date);
            if (rows == null || rows.length() == 0) text(into, "Tidak ada pesanan.", 13, R.color.gj_text_secondary, false);
        }, m -> {
            into.removeAllViews();
            text(into, m, 13, R.color.gj_danger_text, false);
        }, false);
    }

    private void order(LinearLayout into, JSONObject o, String date) {
        View line = new View(this);
        line.setBackgroundColor(col(R.color.gj_divider));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        lp.topMargin = dp(8);
        lp.bottomMargin = dp(4);
        into.addView(line, lp);
        double counted = o.optDouble("counted", 0);
        int galon = o.optInt("galon");
        LinearLayout head = row(into);
        text(head, o.optString("time") + "  " + o.optString("title"), 14, R.color.gj_text_primary, false).setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        text(head, MoraleText.counted(counted, galon), 14, counted >= galon ? R.color.gj_success_text : R.color.gj_warning_text, true);
        if (has(o, "reason")) text(into, o.optString("reason"), 13, R.color.gj_text_secondary, false);
        JSONObject c = o.optJSONObject("correction");
        if (c != null) text(into, "Koreksi: " + c.optString("label") + (has(c, "answer") ? ". " + c.optString("answer") : ""), 13, R.color.gj_info_text, false);
        if (o.optBoolean("can_ask")) {
            MaterialButton ask = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            ask.setText("Ajukan koreksi");
            ask.setAllCaps(false);
            ask.setOnClickListener(v -> askCorrection(o, date, into));
            into.addView(ask, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    /** Tulisannya tetap di dialog bila gagal terkirim: mengetik ulang di jalan membuat orang berhenti melapor. */
    private void askCorrection(JSONObject o, String date, LinearLayout into) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        text(box, o.optString("title") + ", " + o.optInt("galon") + " galon" + (has(o, "reason") ? "\n" + o.optString("reason") : ""), 13, R.color.gj_text_secondary, false);
        EditText note = input("Kenapa poinnya perlu dikoreksi?", 500);
        box.addView(note);
        TextView err = text(box, "", 13, R.color.gj_danger_text, false);
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle("Ajukan koreksi").setView(box).setPositiveButton("Kirim", null).setNegativeButton("Batal", null).create();
        dlg.setOnShowListener(x -> {
            Button send = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
            send.setOnClickListener(v -> {
                String why = note.getText().toString().trim();
                if (why.isEmpty()) {
                    err.setText("Tuliskan dulu kenapa poinnya perlu dikoreksi.");
                    return;
                }
                send.setEnabled(false);
                err.setText("");
                call(api -> api.askPointCorrection(staff, o.optString("uuid"), why), r -> {
                    dlg.dismiss();
                    toast("Terkirim. Jawabannya akan masuk ke HP ini.");
                    loadDay(date, into);
                }, m -> {
                    send.setEnabled(true);
                    err.setText(m);
                }, false);
            });
        });
        dlg.show();
    }

    // ------------------------------------------------------------------ Kabar baik

    private void showNews(JSONObject r) {
        JSONArray rows = r.optJSONArray("news");
        if (rows == null || rows.length() == 0) {
            empty("Belum ada kabar. Jempol, terima kasih, dan ulasan pelanggan yang Anda antar akan muncul di sini.");
            return;
        }
        for (int i = 0; i < rows.length(); i++) {
            JSONObject n = rows.optJSONObject(i);
            LinearLayout box = card();
            text(box, n.optString("text"), 15, R.color.gj_text_primary, n.optBoolean("unread"));
            text(box, n.optString("time_label"), 12, R.color.gj_text_secondary, false);
        }
    }

    // ------------------------------------------------------------------ Suara staf

    private void showVoices(JSONObject r) {
        LinearLayout form = card();
        text(form, "Apa yang menghambat target Anda?", 16, R.color.gj_text_primary, true);
        text(form, "Laporan ini hanya dibaca pemilik. Jawabannya muncul di bawah.", 13, R.color.gj_text_secondary, false);
        RadioGroup group = new RadioGroup(this);
        JSONArray topics = r.optJSONArray("topics");
        for (int i = 0; topics != null && i < topics.length(); i++) {
            JSONObject t = topics.optJSONObject(i);
            RadioButton b = new RadioButton(this);
            b.setId(View.generateViewId());
            b.setText(t.optString("label"));
            b.setTextSize(14);
            b.setMinHeight(dp(44));
            b.setTag(t.optString("key"));
            group.addView(b);
            if (t.optString("key").equals(voiceTopic)) group.check(b.getId());
        }
        group.setOnCheckedChangeListener((g, id) -> {
            View b = g.findViewById(id);
            voiceTopic = b != null ? String.valueOf(b.getTag()) : "";
        });
        form.addView(group);
        EditText note = input("Ceritakan singkat (boleh kosong)", 1000);
        note.setText(voiceNote);
        note.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                voiceNote = s.toString();
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
            }
        });
        form.addView(note);
        TextView err = text(form, "", 13, R.color.gj_danger_text, false);
        MaterialButton send = new MaterialButton(this);
        send.setText("Kirim");
        send.setAllCaps(false);
        send.setOnClickListener(v -> {
            if (voiceTopic.isEmpty()) {
                err.setText("Pilih dulu penghambatnya.");
                return;
            }
            send.setEnabled(false);
            err.setText("");
            call(api -> api.sendStaffVoice(staff, voiceUuid, voiceTopic, voiceNote.trim()), ok -> {
                voiceNote = "";
                voiceTopic = "";
                voiceUuid = UUID.randomUUID().toString();
                toast("Terkirim.");
                if (tab == TAB_VOICES) load();
            }, m -> {
                send.setEnabled(true);
                err.setText(m);
            }, false);
        });
        form.addView(send);

        JSONArray rows = r.optJSONArray("voices");
        if (rows == null || rows.length() == 0) return;
        heading("Laporan Anda");
        for (int i = 0; i < rows.length(); i++) {
            JSONObject v = rows.optJSONObject(i);
            LinearLayout box = card();
            status(box, v.optString("status_label"), v.optString("status"), v.optBoolean("unread"));
            text(box, v.optString("topic") + (has(v, "note") ? ": " + v.optString("note") : ""), 14, R.color.gj_text_primary, false);
            text(box, "Dikirim " + v.optString("sent_label"), 12, R.color.gj_text_secondary, false);
            if (has(v, "reply")) {
                text(box, (has(v, "replied_by") ? v.optString("replied_by") : "Pemilik") + ", " + v.optString("replied_label") + ": " + v.optString("reply"), 14, R.color.gj_text_primary, false);
            }
        }
    }

    // ------------------------------------------------------------------ potongan tampilan

    private static boolean has(JSONObject o, String k) {
        return !o.isNull(k) && !o.optString(k).isEmpty();
    }

    private void status(LinearLayout box, String label, String status, boolean unread) {
        boolean good = "accepted".equals(status) || "selesai".equals(status);
        boolean wait = "open".equals(status) || "baru".equals(status);
        TextView t = text(box, label + (unread ? " · baru dijawab" : ""), 12, good ? R.color.gj_success_text : wait ? R.color.gj_text_secondary : R.color.gj_info_text, true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(col(good ? R.color.gj_success_bg : wait ? R.color.gj_fill_subtle : R.color.gj_info_bg));
        bg.setCornerRadius(dp(8));
        t.setBackground(bg);
        t.setPadding(dp(8), dp(3), dp(8), dp(3));
        t.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void empty(@Nullable String message) {
        content.removeAllViews();
        TextView t = text(content, message, 14, R.color.gj_text_secondary, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(24), dp(48), dp(24), dp(24));
    }

    private void heading(String s) {
        text(content, s, 14, R.color.gj_text_primary, true).setPadding(dp(4), dp(10), dp(4), dp(8));
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(col(R.color.gj_surface));
        bg.setCornerRadius(dp(12));
        box.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        content.addView(box, lp);
        return box;
    }

    private LinearLayout row(LinearLayout parent) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return r;
    }

    private TextView text(LinearLayout parent, @Nullable String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(col(color));
        if (bold) t.setTypeface(t.getTypeface(), Typeface.BOLD);
        t.setPadding(0, dp(2), 0, dp(2));
        parent.addView(t);
        return t;
    }

    private EditText input(String hint, int max) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(14);
        e.setMinLines(2);
        e.setMaxLines(6);
        e.setGravity(Gravity.TOP);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        android.graphics.drawable.GradientDrawable box = new android.graphics.drawable.GradientDrawable();
        box.setCornerRadius(dp(10));
        box.setStroke(dp(1), col(R.color.gj_text_secondary));
        e.setBackground(box);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        return e;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    private int col(int res) {
        return ContextCompat.getColor(this, res);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
