package com.crowja.damiupos;

import android.graphics.Typeface;
import android.os.Bundle;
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
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.util.DepositMonitorRules;
import com.crowja.damiupos.util.ThemeColors;
import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import static com.crowja.damiupos.DepositUi.C_HINT;
import static com.crowja.damiupos.DepositUi.C_TEXT;
import static com.crowja.damiupos.DepositUi.C_TEXT2;
import static com.crowja.damiupos.DepositUi.nz;
import static com.crowja.damiupos.DepositUi.str;

/**
 * Rincian satu setoran (Admin) dari {@link DepositMonitorActivity}: seharusnya saat dicatat vs disetor
 * vs seharusnya sekarang, alasan perubahan sesudah dicatat, hand-off antar perangkat, dan baris
 * sumbernya (transaksi TUNAI, pemasukan lain-lain, pengeluaran staf, yang dihapus). Semua dari
 * {@code /api/admin/deposits/{id}} — sama dengan halaman web Rincian Setoran; HP tidak berhitung.
 */
public class DepositDetailActivity extends AppCompatActivity {

    public static final String EXTRA_DEPOSIT_ID = "deposit_id";
    /** Daftar panjang dilipat: hanya sekian baris pertama sampai judulnya diketuk. */
    private static final int COLLAPSE_AT = 10;

    private int brand = 0xFF1565C0;
    private SyncSettings cfg;
    private String staffUuid;
    private DepositUi ui;
    private Toolbar toolbar;
    private SwipeRefreshLayout swipe;
    private LinearLayout body;
    private long depositId;
    @Nullable private JSONObject data;
    private int loadSeq;

    /** Pembangun satu baris daftar sumber. */
    private interface RowBuilder {
        View build(JSONObject o);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        brand = ThemeColors.primary(this);
        setContentView(R.layout.activity_deposit_detail);
        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setTitle("Rincian Setoran");
        toolbar.setNavigationOnClickListener(v -> finish());

        cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        staffUuid = DepositUi.guardStaffUuid(this, cfg);
        if (staffUuid == null) return;
        depositId = getIntent().getLongExtra(EXTRA_DEPOSIT_ID, 0);
        if (depositId <= 0) {
            finish();
            return;
        }

        ui = new DepositUi(this);
        swipe = findViewById(R.id.swipe);
        body = findViewById(R.id.body);
        swipe.setOnRefreshListener(this::load);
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

    // ------------------------------------------------------------------ data

    private void load() {
        final int seq = ++loadSeq;
        swipe.setRefreshing(true);
        new Thread(() -> {
            JSONObject res = null;
            String err;
            try {
                JSONObject j = new SyncApi(cfg).adminDepositDetail(depositId, staffUuid);
                err = DepositUi.rejection(j);
                if (err == null) res = j;
            } catch (Exception e) {
                err = DepositUi.errorText(e);
            }
            final JSONObject fr = res;
            final String fe = err;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || seq != loadSeq) return;
                swipe.setRefreshing(false);
                if (fr != null) {
                    data = fr;
                    render(fr);
                } else if (data != null) {
                    Toast.makeText(this, fe, Toast.LENGTH_LONG).show();
                } else {
                    renderError(fe);
                }
            });
        }).start();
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

    private void render(JSONObject r) {
        body.removeAllViews();
        JSONObject d = r.optJSONObject("deposit");
        if (d == null) d = new JSONObject();
        JSONObject dev = d.optJSONObject("device");
        String name = nz(str(dev, "name"), "(tanpa nama)");
        toolbar.setSubtitle(name);
        toolbar.setSubtitleTextColor(0xDDFFFFFF);

        renderHeader(d, dev, name);
        if (d.optBoolean("duplicate")) {
            LinearLayout w = ui.card(body, DepositMonitorRules.DUP_BG, 0xFFDDD6FE);
            w.addView(ui.text("⚠️ " + nz(str(r, "duplicate_note"), "Kemungkinan dobel."), 13,
                    DepositMonitorRules.DUP_FG, false));
        }
        renderTiles(d);
        renderBreakdown(r.optJSONObject("breakdown"));
        renderReasons(d, r.optJSONArray("drift_reasons"));
        renderHandoff(r.optJSONObject("handoff"), name);

        JSONArray tx = r.optJSONArray("transactions");
        int txListed = tx != null ? tx.length() : 0;
        // Daftar dari server dibatasi (limits.transactions); judul memakai jumlah sebenarnya, seperti web.
        int txTotal = Math.max(r.optInt("transactions_total", txListed), txListed);
        LinearLayout txCard = list("Transaksi TUNAI", txTotal, tx, this::transactionRow);
        if (txTotal > txListed) {
            txCard.addView(ui.text("Menampilkan " + txListed + " transaksi terbaru; rincian di atas tetap menghitung semuanya.",
                    12, C_HINT, false), ui.topMargin(DepositUi.matchWrap(), 6));
        }
        list("Pemasukan lain-lain", r.optJSONArray("other_incomes"), this::otherIncomeRow);
        list("Pengeluaran staf", r.optJSONArray("expenses"), this::expenseRow);
        list("Dibatalkan / dihapus sesudah setoran", r.optJSONArray("removed"), this::removedRow);
    }

    private void renderHeader(JSONObject d, @Nullable JSONObject dev, String name) {
        LinearLayout c = ui.card(body);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(ui.circle(str(dev, "display_icon"), str(dev, "display_color"), 40));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), 0, 0, 0);
        col.addView(ui.text(name, 16, C_TEXT, true));
        col.addView(ui.text("Periode " + nz(str(d, "period_label"), "—"), 13, C_TEXT2, false));
        col.addView(ui.text("Dicatat " + DepositMonitorRules.stampLabelLong(str(d, "recorded_at")) + " oleh "
                + nz(str(d, "recorded_by"), "—") + " (" + nz(str(d, "source_label"), "—") + ")", 12, C_HINT, false));
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(row);
        String note = str(d, "note");
        if (note != null) {
            TextView n = ui.text("Catatan: " + note, 13, C_TEXT2, false);
            n.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
            n.setPadding(0, dp(8), 0, 0);
            c.addView(n);
        }
    }

    private void renderTiles(JSONObject d) {
        LinearLayout c = ui.card(body);
        String status = str(d, "status");
        c.addView(ui.tileRow(
                ui.tile("Seharusnya (saat dicatat)", DepositMonitorRules.rp(d.optLong("expected")), C_TEXT),
                ui.tile("Disetor", DepositMonitorRules.rp(d.optLong("amount")), C_TEXT)));

        LinearLayout selisih = ui.tile("Selisih", DepositMonitorRules.signedRp(d.optLong("diff")),
                DepositMonitorRules.statusFg(status));
        selisih.addView(ui.chip(nz(str(d, "status_label"), DepositMonitorRules.statusLabel(status)),
                DepositMonitorRules.statusBg(status), DepositMonitorRules.statusFg(status)),
                ui.topMargin(DepositUi.wrap(), 4));

        boolean legacy = d.optBoolean("legacy");
        long drift = d.optLong("drift");
        LinearLayout now = ui.tile("Seharusnya sekarang", DepositMonitorRules.rp(d.optLong("recomputed")), C_TEXT);
        String driftText = DepositMonitorRules.driftLabel(drift, legacy) + (!legacy && drift != 0 ? " sesudah dicatat" : "");
        now.addView(ui.text(driftText, 12, d.optBoolean("drift_flag") ? DepositMonitorRules.DRIFT_FG : C_TEXT2, true));
        c.addView(ui.tileRow(selisih, now));

        if (legacy) {
            c.addView(ui.text("Dicatat sebelum aturan hitung terbaru (pengeluaran staf & pemasukan lain-lain); perubahan tidak dinilai.",
                    12, C_HINT, false), ui.topMargin(DepositUi.matchWrap(), 4));
        }
    }

    private void renderBreakdown(@Nullable JSONObject b) {
        if (b == null) return;
        LinearLayout c = ui.card(body);
        c.addView(ui.text("Rincian seharusnya sekarang", 14, C_TEXT, true));
        c.addView(ui.kv("Tunai transaksi", DepositMonitorRules.rp(b.optLong("tunai")), C_TEXT, false));
        c.addView(ui.kv("Pemasukan lain-lain TUNAI", DepositMonitorRules.rp(b.optLong("other_income")), C_TEXT, false));
        long exp = b.optLong("expenses");
        c.addView(ui.kv("Pengeluaran staf", DepositMonitorRules.rp(-Math.abs(exp)), C_TEXT, false));
        c.addView(ui.divider());
        c.addView(ui.kv("Bersih", DepositMonitorRules.rp(b.optLong("net")), C_TEXT, true));
        TextView foot = ui.text("Seharusnya dihitung dari transaksi TUNAI selesai yang dibuat perangkat ini, ditambah "
                + "pemasukan lain-lain TUNAI yang diterimanya, dikurangi pengeluaran yang di-input staf dari perangkat ini.",
                12, C_HINT, false);
        foot.setPadding(0, dp(6), 0, 0);
        c.addView(foot);
    }

    private void renderReasons(JSONObject d, @Nullable JSONArray reasons) {
        if (reasons == null || reasons.length() == 0) return;
        // Sama dengan web: kotak hanya tampil bila seharusnya benar-benar berubah, atau ada batas_nol.
        // Alasan informatif (mis. diubah_sesudah) atau yang saling meniadakan tidak ditampilkan saat drift 0.
        if (!DepositMonitorRules.showReasonsBox(d.optLong("drift"), reasonCodes(reasons))) return;
        LinearLayout c = ui.card(body, DepositMonitorRules.DRIFT_BG, 0xFFBFDBFE);
        c.addView(ui.text("Perubahan sesudah setoran dicatat", 14, DepositMonitorRules.DRIFT_FG, true));
        for (int i = 0; i < reasons.length(); i++) {
            JSONObject o = reasons.optJSONObject(i);
            if (o == null) continue;
            String code = str(o, "code");
            // Alasan informatif (diubah_sesudah, pengeluaran_diubah, batas_nol): label dari server, tanpa nominal.
            boolean info = DepositMonitorRules.isInfoReason(code);
            boolean showAmount = DepositMonitorRules.showReasonAmount(code, o.optLong("amount"));
            long amount = o.optLong("amount");
            LinearLayout row = new LinearLayout(this);
            row.setPadding(0, dp(4), 0, 0);
            row.addView(ui.text("• " + nz(str(o, "label"), "—"), 13, info ? C_TEXT2 : C_TEXT, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (showAmount) {
                TextView a = ui.text(DepositMonitorRules.signedRp(amount), 13, DepositMonitorRules.DRIFT_FG, true);
                a.setPadding(dp(8), 0, 0, 0);
                row.addView(a, DepositUi.wrap());
            }
            c.addView(row);
        }
    }

    private static String[] reasonCodes(JSONArray reasons) {
        String[] codes = new String[reasons.length()];
        for (int i = 0; i < reasons.length(); i++) codes[i] = str(reasons.optJSONObject(i), "code");
        return codes;
    }

    private void renderHandoff(@Nullable JSONObject h, String device) {
        if (h == null) return;
        JSONObject out = h.optJSONObject("out"), in = h.optJSONObject("in");
        String o = out != null ? DepositMonitorRules.handoffOut(out.optInt("count"), out.optLong("total"), device) : null;
        String i = in != null ? DepositMonitorRules.handoffIn(in.optInt("count"), in.optLong("total"), device) : null;
        if (o == null && i == null) return;
        LinearLayout c = ui.card(body);
        c.addView(ui.text("Diantar perangkat lain", 14, C_TEXT, true));
        if (o != null) c.addView(ui.text("• " + o, 13, C_TEXT2, false), ui.topMargin(DepositUi.matchWrap(), 4));
        if (i != null) c.addView(ui.text("• " + i, 13, C_TEXT2, false), ui.topMargin(DepositUi.matchWrap(), 4));
    }

    // ------------------------------------------------------------------ daftar sumber

    /** Kartu daftar "Judul (n)"; lebih dari {@link #COLLAPSE_AT} baris → dilipat, ketuk judul untuk membuka. */
    private LinearLayout list(String title, @Nullable JSONArray arr, RowBuilder builder) {
        return list(title, arr != null ? arr.length() : 0, arr, builder);
    }

    /** Seperti di atas, tapi judul memakai {@code total} (jumlah sebenarnya bila daftar dibatasi server). */
    private LinearLayout list(String title, int total, @Nullable JSONArray arr, RowBuilder builder) {
        final int n = arr != null ? arr.length() : 0;
        LinearLayout c = ui.card(body);
        final TextView head = ui.text("", 14, C_TEXT, true);
        c.addView(head, DepositUi.matchWrap());
        final LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        c.addView(rows, DepositUi.matchWrap());
        if (n == 0) {
            head.setText(title + " (" + total + ")");
            TextView t = ui.text("Tidak ada.", 13, C_HINT, false);
            t.setPadding(0, dp(4), 0, 0);
            rows.addView(t);
            return c;
        }
        final boolean collapsible = n > COLLAPSE_AT;
        final boolean[] expanded = {!collapsible};
        final Runnable draw = () -> {
            rows.removeAllViews();
            int shownRows = expanded[0] ? n : COLLAPSE_AT;
            for (int i = 0; i < shownRows; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                if (rows.getChildCount() > 0) rows.addView(ui.divider());
                else rows.addView(spacer());
                rows.addView(builder.build(o), DepositUi.matchWrap());
            }
            head.setText(title + " (" + total + ")" + (collapsible ? (expanded[0] ? "  ▴" : "  ▾") : ""));
            if (!expanded[0]) {
                TextView more = ui.text("Tampilkan semua (" + n + ") ▾", 13, brand, true);
                more.setPadding(0, dp(10), 0, dp(2));
                more.setOnClickListener(v -> head.performClick());
                rows.addView(more, DepositUi.matchWrap());
            }
        };
        if (collapsible) {
            head.setOnClickListener(v -> {
                expanded[0] = !expanded[0];
                draw.run();
            });
        }
        draw.run();
        return c;
    }

    private View spacer() {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(6)));
        return v;
    }

    /** Baris ringkas: judul + nominal kanan, baris kecil di bawahnya, lalu chip keterangan (biru). */
    private View row(String title, String sub, String amount, @Nullable JSONArray lateLabels) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top = new LinearLayout(this);
        top.addView(ui.text(title, 13, C_TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView a = ui.text(amount, 13, C_TEXT, true);
        a.setPadding(dp(8), 0, 0, 0);
        top.addView(a, DepositUi.wrap());
        r.addView(top);
        if (!sub.isEmpty()) r.addView(ui.text(sub, 12, C_HINT, false));
        if (lateLabels != null && lateLabels.length() > 0) {
            DepositUi.Flow f = new DepositUi.Flow(this, dp(4));
            for (int i = 0; i < lateLabels.length(); i++) {
                String l = lateLabels.optString(i, "");
                if (!l.isEmpty()) f.addView(ui.chip(l, DepositMonitorRules.DRIFT_BG, DepositMonitorRules.DRIFT_FG));
            }
            r.addView(f, ui.topMargin(DepositUi.matchWrap(), 4));
        }
        return r;
    }

    private View transactionRow(JSONObject o) {
        String customer = str(o, "customer");
        String title = nz(str(o, "receipt_no"), "—") + (customer != null ? " · " + customer : "");
        StringBuilder sub = new StringBuilder(DepositMonitorRules.stampLabel(str(o, "tanggal")));
        String by = str(o, "delivered_by");
        if (by != null) sub.append(" · diantar ").append(by);
        String done = str(o, "delivery_done_at");
        if (done != null) sub.append(" · selesai ").append(DepositMonitorRules.stampLabel(done));
        return row(title, sub.toString(), DepositMonitorRules.rp(o.optLong("amount")), o.optJSONArray("late_labels"));
    }

    private View otherIncomeRow(JSONObject o) {
        return row(nz(str(o, "name"), "—"), "Diterima " + DepositMonitorRules.stampLabel(str(o, "received_at")),
                DepositMonitorRules.rp(o.optLong("amount")), null);
    }

    private View expenseRow(JSONObject o) {
        String note = str(o, "note");
        String title = nz(str(o, "category_label"), nz(str(o, "category"), "—")) + (note != null ? " · " + note : "");
        return row(title, DepositMonitorRules.stampLabel(str(o, "created_at")),
                DepositMonitorRules.rp(o.optLong("amount")), o.optJSONArray("late_labels"));
    }

    private View removedRow(JSONObject o) {
        String title = nz(str(o, "kind_label"), "—") + " · " + nz(str(o, "label"), "—");
        String sub = DepositMonitorRules.stampLabel(str(o, "date"));
        String del = str(o, "deleted_at");
        if (del != null) sub += " · dihapus " + DepositMonitorRules.stampLabel(del);
        return row(title, sub, DepositMonitorRules.rp(o.optLong("amount")), null);
    }

    private int dp(int v) {
        return ui.dp(v);
    }
}
