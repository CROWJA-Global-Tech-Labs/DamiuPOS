package com.crowja.damiupos;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.crowja.damiupos.sync.WaInboxApi;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Riwayat pesan WA satu pelanggan (dari Detail Pelanggan): per hari → per sesi berjudul ("Follow Up", "Pesanan",
 * "Komplain", …) → gelembung pesan. Baca-saja; pengelompokan & judul dibuat server
 * ({@code GET /api/wa-inbox/customer-history}). Ketuk judul sesi = buka/lipat.
 */
public class CustomerWaHistoryActivity extends AppCompatActivity {

    public static final String EXTRA_CUSTOMER_UUID = "customer_uuid";
    public static final String EXTRA_CUSTOMER_NAME = "customer_name";

    private static final int T_DAY = 0, T_SESSION = 1, T_MSG = 2, T_OPEN_CHAT = 3, T_MORE = 4;

    private static final class Session {
        String id, key, title, icon, account, accountLabel, jid, start, end;
        int count;
        JSONArray messages;
    }

    /** Satu baris daftar; isi yang terpakai tergantung {@code type}. */
    private static final class Row {
        final int type;
        String text;
        Session session;
        JSONObject msg;
        Row(int type) { this.type = type; }
    }

    private static final class Day {
        String date, label;
        int count;
        final List<Session> sessions = new ArrayList<>();
    }

    private WaInboxApi api;
    private String uuid, name;
    private RecyclerView rv;
    private TextView tvStatus, tvEmpty;
    private View progress;
    private final HistoryAdapter adapter = new HistoryAdapter();

    private final List<Day> days = new ArrayList<>();
    private final Set<String> opened = new HashSet<>();
    private String nextBefore;
    private boolean loading;

    private MediaPlayer player;
    private String playingId;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_customer_wa_history);
        uuid = getIntent().getStringExtra(EXTRA_CUSTOMER_UUID);
        name = getIntent().getStringExtra(EXTRA_CUSTOMER_NAME);
        if (uuid == null || uuid.isEmpty()) { finish(); return; }
        api = new WaInboxApi(this);

        Toolbar tb = findViewById(R.id.toolbar);
        setSupportActionBar(tb);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayShowTitleEnabled(false);
        tb.setTitle("Riwayat Chat WA");
        tb.setSubtitle(name);
        tb.setNavigationOnClickListener(v -> finish());

        tvStatus = findViewById(R.id.tvStatus);
        tvEmpty = findViewById(R.id.tvEmpty);
        progress = findViewById(R.id.progress);
        rv = findViewById(R.id.rvHistory);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);
        load(null);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (playingId != null) {
            stopPlayback();
            adapter.notifyDataSetChanged();
        }
    }

    // --------------------------------------------------------------------------------- muat

    /** @param before null = halaman pertama; selain itu hari sebelum tanggal itu. */
    private void load(@Nullable String before) {
        if (loading) return;
        loading = true;
        showStatus(null);
        if (before == null) progress.setVisibility(View.VISIBLE);
        redraw();
        new Thread(() -> {
            WaInboxApi.Res r = api.customerHistory(uuid, before);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                loading = false;
                progress.setVisibility(View.GONE);
                if (r.ok()) {
                    if (before == null) days.clear();
                    append(r.body);
                    String notice = r.body.isNull("notice") ? "" : r.body.optString("notice");
                    if (!notice.isEmpty()) showStatus(notice);
                    tvEmpty.setVisibility(days.isEmpty() ? View.VISIBLE : View.GONE);
                } else {
                    String why = r.error == null || r.error.isEmpty() ? "Riwayat gagal dimuat." : r.error;
                    showStatus(why + " Ketuk untuk coba lagi.");
                    tvStatus.setOnClickListener(v -> load(before));
                }
                redraw();
            });
        }, "wa-customer-history").start();
    }

    private void append(JSONObject body) {
        JSONArray arr = body.optJSONArray("days");
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Day d = new Day();
            d.date = o.optString("date");
            d.label = o.optString("label");
            d.count = o.optInt("count");
            JSONArray ss = o.optJSONArray("sessions");
            for (int j = 0; ss != null && j < ss.length(); j++) {
                JSONObject so = ss.optJSONObject(j);
                if (so == null) continue;
                Session s = new Session();
                s.key = so.optString("key");
                s.title = so.optString("title");
                s.icon = so.optString("icon");
                s.account = so.optString("account");
                s.accountLabel = so.optString("account_label");
                s.jid = so.optString("jid");
                s.start = so.optString("start");
                s.end = so.optString("end");
                s.count = so.optInt("count");
                s.messages = so.optJSONArray("messages");
                s.id = d.date + "|" + s.account + "|" + s.start + "|" + j;
                d.sessions.add(s);
            }
            days.add(d);
        }
        nextBefore = body.optBoolean("has_more") && !body.isNull("next_before") ? body.optString("next_before") : null;
    }

    private void redraw() {
        List<Row> rows = new ArrayList<>();
        for (Day d : days) {
            Row dr = new Row(T_DAY);
            dr.text = d.label + "  ·  " + d.count + " pesan";
            rows.add(dr);
            for (Session s : d.sessions) {
                Row sr = new Row(T_SESSION);
                sr.session = s;
                rows.add(sr);
                if (!opened.contains(s.id)) continue;
                for (int i = 0; s.messages != null && i < s.messages.length(); i++) {
                    JSONObject m = s.messages.optJSONObject(i);
                    if (m == null) continue;
                    Row mr = new Row(T_MSG);
                    mr.session = s;
                    mr.msg = m;
                    rows.add(mr);
                }
                if (!s.jid.isEmpty()) {
                    Row or = new Row(T_OPEN_CHAT);
                    or.session = s;
                    or.text = "Buka di Chat WA ›";
                    rows.add(or);
                }
            }
        }
        if (nextBefore != null) {
            Row more = new Row(T_MORE);
            more.text = loading ? "Memuat…" : "Muat hari sebelumnya";
            rows.add(more);
        }
        adapter.set(rows);
    }

    private void showStatus(@Nullable String s) {
        tvStatus.setOnClickListener(null);
        tvStatus.setClickable(false);
        tvStatus.setVisibility(s == null ? View.GONE : View.VISIBLE);
        if (s != null) tvStatus.setText(s);
    }

    // ------------------------------------------------------------------------------ lampiran

    private void openMedia(Session s, JSONObject m) {
        String id = m.optString("id");
        String mime = m.isNull("media_mimetype") ? null : m.optString("media_mimetype", null);
        if (id.equals(playingId)) { stopPlayback(); adapter.notifyDataSetChanged(); return; }
        File f = mediaFile(id, mime);
        if (f.exists() && f.length() > 0) { showMedia(id, mime, f); return; }
        Toast.makeText(this, "Memuat lampiran…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String err = api.downloadMedia(s.account, id, mime, f);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (err != null) Toast.makeText(this, err, Toast.LENGTH_LONG).show();
                else showMedia(id, mime, f);
            });
        }, "wa-history-media").start();
    }

    private void showMedia(String id, @Nullable String mime, File f) {
        if (mime != null && mime.startsWith("audio/")) { play(id, f); return; }
        try {
            Uri u = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
            startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, mime != null ? mime : "*/*")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        } catch (Exception e) {
            Toast.makeText(this, "Tidak ada aplikasi untuk membuka lampiran ini.", Toast.LENGTH_LONG).show();
        }
    }

    private void play(String id, File f) {
        stopPlayback();
        try {
            player = new MediaPlayer();
            player.setDataSource(f.getPath());
            player.setOnCompletionListener(mp -> { stopPlayback(); adapter.notifyDataSetChanged(); });
            player.prepare();
            player.start();
            playingId = id;
        } catch (Exception e) {
            stopPlayback();
            Toast.makeText(this, "Pesan suara tidak bisa diputar.", Toast.LENGTH_LONG).show();
        }
        adapter.notifyDataSetChanged();
    }

    private void stopPlayback() {
        try { if (player != null) player.release(); } catch (Exception ignored) {}
        player = null;
        playingId = null;
    }

    /** Nama berkas sama dengan {@link WaChatActivity}: lampiran yang sudah diunduh di sana langsung terpakai. */
    private File mediaFile(String id, @Nullable String mime) {
        String ext = mime == null ? "bin" : mime.contains("ogg") ? "ogg" : mime.contains("mp4") ? "m4a"
                : mime.contains("jpeg") ? "jpg" : mime.contains("png") ? "png" : mime.contains("pdf") ? "pdf"
                : mime.contains("webp") ? "webp" : "bin";
        File dir = getExternalFilesDir("wa_media");
        if (dir == null) dir = getCacheDir();
        return new File(dir, id.replaceAll("[^A-Za-z0-9_-]", "_") + "." + ext);
    }

    // -------------------------------------------------------------------------------- adapter

    /** Warna {latar, teks} judul sesi, senada dengan dashboard web. */
    private static String[] tone(String key) {
        switch (key) {
            case "komplain": case "berhenti": case "batal": return new String[]{"#FFE4E6", "#BE123C"};
            case "kendala": case "jadwal_ulang": case "status": return new String[]{"#FEF3C7", "#92400E"};
            case "followup": case "broadcast": case "jadwal_kirim": case "promo": case "perkenalan":
                return new String[]{"#EDE9FE", "#6D28D9"};
            case "pesanan": return new String[]{"#D1FAE5", "#047857"};
            case "pengiriman": case "struk": return new String[]{"#E0F2FE", "#0369A1"};
            default: return new String[]{"#F1F5F9", "#334155"};
        }
    }

    private static GradientDrawable rounded(String color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(radius);
        g.setColor(Color.parseColor(color));
        return g;
    }

    private final class HistoryAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private List<Row> data = new ArrayList<>();

        void set(List<Row> d) { data = d; notifyDataSetChanged(); }

        @Override public int getItemCount() { return data.size(); }

        @Override public int getItemViewType(int i) { return data.get(i).type; }

        @NonNull @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int t) {
            int layout = t == T_DAY ? R.layout.item_wa_history_day
                    : t == T_SESSION ? R.layout.item_wa_history_session
                    : t == T_MSG ? R.layout.item_wa_message
                    : R.layout.item_wa_history_action;
            return new RecyclerView.ViewHolder(LayoutInflater.from(p.getContext()).inflate(layout, p, false)) {};
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int i) {
            Row r = data.get(i);
            switch (r.type) {
                case T_DAY:
                    ((TextView) h.itemView).setText(r.text);
                    break;
                case T_SESSION:
                    bindSession(h.itemView, r.session);
                    break;
                case T_MSG:
                    bindMessage(h.itemView, r.session, r.msg);
                    break;
                default:
                    ((TextView) h.itemView).setText(r.text);
                    h.itemView.setOnClickListener(v -> {
                        if (r.type == T_MORE) load(nextBefore); else openChat(r.session);
                    });
            }
        }

        private void bindSession(View v, Session s) {
            float dp = getResources().getDisplayMetrics().density;
            boolean open = opened.contains(s.id);
            String[] c = tone(s.key);
            TextView title = v.findViewById(R.id.tvTitle);
            title.setText((s.icon + " " + s.title).trim());
            title.setTextColor(Color.parseColor(c[1]));
            title.setBackground(rounded(c[0], 8 * dp));
            String hours = s.start.equals(s.end) ? s.start : s.start + "–" + s.end;
            ((TextView) v.findViewById(R.id.tvMeta)).setText(hours + " · " + s.count + " pesan · " + s.accountLabel);
            ((TextView) v.findViewById(R.id.tvArrow)).setText(open ? "▲" : "▼");
            v.setBackground(rounded("#FFFFFF", 10 * dp));
            v.setContentDescription(s.title + ", " + hours + ", " + s.count + " pesan, " + (open ? "terbuka" : "terlipat"));
            v.setOnClickListener(x -> {
                if (!opened.remove(s.id)) opened.add(s.id);
                redraw();
            });
        }

        private void bindMessage(View v, Session s, JSONObject m) {
            boolean out = "out".equals(m.optString("direction"));
            boolean deleted = m.optBoolean("deleted");
            String type = m.optString("type", "text");
            String mime = m.isNull("media_mimetype") ? "" : m.optString("media_mimetype");
            float dp = getResources().getDisplayMetrics().density;

            View bubble = v.findViewById(R.id.bubble);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) bubble.getLayoutParams();
            lp.gravity = out ? Gravity.END : Gravity.START;
            lp.setMarginStart((int) ((out ? 48 : 6) * dp));
            lp.setMarginEnd((int) ((out ? 6 : 48) * dp));
            bubble.setLayoutParams(lp);
            bubble.setBackground(rounded(out ? "#DCF8C6" : "#FFFFFF", 10 * dp));

            v.findViewById(R.id.tvSender).setVisibility(View.GONE);
            ((ImageView) v.findViewById(R.id.ivMedia)).setVisibility(View.GONE);

            TextView quote = v.findViewById(R.id.tvQuote);
            String q = m.isNull("quoted_text") ? "" : m.optString("quoted_text");
            quote.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
            quote.setText(q);

            TextView attach = v.findViewById(R.id.tvAttachment);
            boolean media = m.optBoolean("has_media") && !deleted;
            attach.setVisibility(media ? View.VISIBLE : View.GONE);
            attach.setOnClickListener(null);
            if (media) {
                boolean audio = mime.startsWith("audio/") || type.equals("audio") || type.equals("ptt");
                int sec = m.optInt("media_seconds");
                String len = sec > 0 ? " " + sec / 60 + ":" + String.format(Locale.US, "%02d", sec % 60) : "";
                attach.setText(audio ? (m.optString("id").equals(playingId) ? "⏸" : "▶") + " Pesan suara" + len
                        : type.equals("image") || mime.startsWith("image/") ? "📷 Foto — ketuk untuk membuka"
                        : type.equals("video") || mime.startsWith("video/") ? "🎥 Video — ketuk untuk membuka"
                        : "📄 Lampiran — ketuk untuk membuka");
                attach.setOnClickListener(x -> openMedia(s, m));
            }

            TextView text = v.findViewById(R.id.tvText);
            String t = deleted ? "🚫 Pesan ini telah dihapus" : m.optString("text");
            text.setVisibility(t.isEmpty() ? View.GONE : View.VISIBLE);
            text.setText(t);
            if (!deleted) com.crowja.damiupos.util.ChatLocationLinks.apply(text);
            text.setTypeface(null, deleted ? Typeface.ITALIC : Typeface.NORMAL);

            TextView reactions = v.findViewById(R.id.tvReactions);
            List<String> emojis = new ArrayList<>();
            JSONArray rs = m.optJSONArray("reactions");
            for (int j = 0; rs != null && j < rs.length(); j++) {
                Object x = rs.opt(j);
                String e = x instanceof JSONObject ? ((JSONObject) x).optString("emoji") : String.valueOf(x);
                if (!e.isEmpty() && !"null".equals(e)) emojis.add(e);
            }
            reactions.setVisibility(emojis.isEmpty() ? View.GONE : View.VISIBLE);
            reactions.setText(TextUtils.join("", emojis));

            ((TextView) v.findViewById(R.id.tvMeta)).setText((m.optBoolean("edited") ? "diedit · " : "") + m.optString("time"));
        }
    }

    private void openChat(Session s) {
        startActivity(new Intent(this, WaChatActivity.class)
                .putExtra(WaChatActivity.EXTRA_ACCOUNT, s.account)
                .putExtra(WaChatActivity.EXTRA_JID, s.jid)
                .putExtra(WaChatActivity.EXTRA_TITLE, name));
    }
}
