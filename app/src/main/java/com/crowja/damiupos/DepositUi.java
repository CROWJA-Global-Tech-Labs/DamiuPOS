package com.crowja.damiupos;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.crowja.damiupos.db.UserDao;
import com.crowja.damiupos.sync.LocationReporter;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.util.DepositMonitorRules;
import com.crowja.damiupos.util.DeviceAdminRules;
import com.google.android.material.button.MaterialButton;

import org.json.JSONObject;

/**
 * Pembangun tampilan bersama layar 🧮 Monitor Setoran ({@link DepositMonitorActivity}) dan
 * {@link DepositDetailActivity}: kartu putih, chip, lingkaran ikon perangkat, baris alir. Gayanya
 * mengikuti {@link DeviceAdminActivity} (kartu radius 12dp, garis #E0E0E0) supaya layar Admin seragam.
 */
final class DepositUi {

    static final int C_TEXT = 0xFF1E293B;
    static final int C_TEXT2 = 0xFF475569;
    static final int C_HINT = 0xFF64748B;
    static final int C_LINE = 0xFFE2E8F0;

    private final Context ctx;

    DepositUi(Context ctx) {
        this.ctx = ctx;
    }

    /**
     * Gerbang layar (sama dengan Pengaturan Perangkat): perangkat terhubung, Admin, dan akun staf
     * sudah tersinkron (server memeriksa ulang lewat X-Staff-Uuid). Gagal → toast + finish, balas null.
     */
    @Nullable
    static String guardStaffUuid(Activity a, SyncSettings cfg) {
        String msg = null;
        String staffUuid = null;
        if (!cfg.isEnrolled()) {
            msg = "Perangkat belum terhubung ke server (Pengaturan → Sinkronisasi).";
        } else if (!UserDao.isCurrentUserAdmin(a)) {
            msg = "Monitor Setoran hanya untuk Admin.";
        } else {
            staffUuid = LocationReporter.currentStaffUuid(a);
            if (staffUuid == null || staffUuid.isEmpty()) {
                msg = "Akun Admin ini belum tersinkron ke server — sinkronkan data dulu.";
            }
        }
        if (msg != null) {
            Toast.makeText(a, msg, Toast.LENGTH_LONG).show();
            a.finish();
            return null;
        }
        return staffUuid;
    }

    /** Teks galat untuk layar dari exception panggilan SyncApi (lihat {@link DepositMonitorRules#errorMessage}). */
    static String errorText(Exception e) {
        if (e instanceof SyncApi.SyncException) {
            SyncApi.SyncException se = (SyncApi.SyncException) e;
            return DepositMonitorRules.errorMessage(se.code,
                    DepositMonitorRules.usableServerMessage(se.code, se.serverMessage(), hasOkEnvelope(se.body)));
        }
        return DepositMonitorRules.errorMessage(0, null);
    }

    /** Balasan 200 dengan {@code ok:false} → pesan server; null bila balasannya sah. */
    @Nullable
    static String rejection(JSONObject r) {
        if (r.optBoolean("ok", true)) return null;
        return DepositMonitorRules.errorMessage(200, str(r, "message"));
    }

    /** Body galat berbentuk amplop {@code {ok:false,message}} dari controller Monitor Setoran? */
    private static boolean hasOkEnvelope(@Nullable String body) {
        if (body == null) return false;
        try {
            return new JSONObject(body).has("ok");
        } catch (Exception e) {
            return false;
        }
    }

    LinearLayout card(ViewGroup parent) {
        return card(parent, 0xFFFFFFFF, 0xFFE0E0E0);
    }

    LinearLayout card(ViewGroup parent, int bg, int stroke) {
        LinearLayout c = new LinearLayout(ctx);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(dp(12));
        g.setStroke(dp(1), stroke);
        c.setBackground(g);
        LinearLayout.LayoutParams lp = matchWrap();
        lp.setMargins(dp(10), dp(8), dp(10), 0);
        parent.addView(c, lp);
        return c;
    }

    /** Judul bagian di luar kartu, mis. "Riwayat setoran". */
    TextView sectionTitle(ViewGroup parent, String t) {
        TextView v = text(t, 15, C_TEXT, true);
        v.setPadding(dp(14), dp(18), dp(14), dp(2));
        parent.addView(v, matchWrap());
        return v;
    }

    TextView text(String t, float sp, int color, boolean bold) {
        TextView v = new TextView(ctx);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    TextView chip(String t, int bg, int fg) {
        TextView v = text(t, 11, fg, true);
        v.setPadding(dp(8), dp(3), dp(8), dp(3));
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(dp(10));
        v.setBackground(g);
        return v;
    }

    MaterialButton button(String t, int bg) {
        MaterialButton b = new MaterialButton(ctx);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextColor(0xFFFFFFFF);
        b.setBackgroundTintList(ColorStateList.valueOf(bg));
        b.setCornerRadius(dp(10));
        return b;
    }

    /** Lingkaran berwarna berisi emoji identitas perangkat ({@code display_icon}/{@code display_color}). */
    TextView circle(@Nullable String icon, @Nullable String color, int sizeDp) {
        TextView t = new TextView(ctx);
        t.setText(icon != null && !icon.isEmpty() ? icon : "📱");
        t.setGravity(Gravity.CENTER);
        t.setTextSize(sizeDp * 0.42f);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(DeviceAdminRules.parseColor(color, 0xFF90A4AE));
        t.setBackground(g);
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return t;
    }

    /** Baris "label …… nilai" (nilai rata kanan). */
    LinearLayout kv(String label, String value, int valueColor, boolean bold) {
        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(3), 0, dp(3));
        TextView l = text(label, 13, C_TEXT2, bold);
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = text(value, 13, valueColor, true);
        v.setGravity(Gravity.END);
        row.addView(v, wrap());
        return row;
    }

    /** Ubin angka kecil (label di atas, angka besar, catatan opsional) — dipakai berpasangan dalam satu baris. */
    LinearLayout tile(String label, String value, int valueColor) {
        LinearLayout t = new LinearLayout(ctx);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFF8FAFC);
        g.setCornerRadius(dp(10));
        t.setBackground(g);
        t.addView(text(label, 12, C_TEXT2, false));
        TextView v = text(value, 18, valueColor, true);
        v.setPadding(0, dp(2), 0, 0);
        // Rupiah tanpa spasi: jangan patah di tengah angka — satu baris, mengecil sampai muat (min 12sp).
        // maxLines(1), bukan setSingleLine: singleLine menyalakan horizontal scrolling sehingga autosize tak jalan.
        v.setMaxLines(1);
        v.setEllipsize(TextUtils.TruncateAt.END);
        v.setAutoSizeTextTypeUniformWithConfiguration(12, 18, 1, TypedValue.COMPLEX_UNIT_SP);
        t.addView(v, matchWrap());
        return t;
    }

    LinearLayout tileRow(View left, View right) {
        LinearLayout row = new LinearLayout(ctx);
        row.setBaselineAligned(false);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        l.setMargins(0, dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams r = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        r.setMargins(dp(4), dp(4), 0, dp(4));
        row.addView(left, l);
        row.addView(right, r);
        return row;
    }

    View divider() {
        View v = new View(ctx);
        v.setBackgroundColor(C_LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        lp.setMargins(0, dp(8), 0, dp(8));
        v.setLayoutParams(lp);
        return v;
    }

    static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    LinearLayout.LayoutParams topMargin(LinearLayout.LayoutParams lp, int dpTop) {
        lp.topMargin = dp(dpTop);
        return lp;
    }

    int dp(int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    /** {@code optString} yang mengembalikan null untuk kunci kosong/null JSON. */
    @Nullable
    static String str(@Nullable JSONObject o, String k) {
        if (o == null || o.isNull(k)) return null;
        String v = o.optString(k, "");
        return v.isEmpty() ? null : v;
    }

    static String nz(@Nullable String v, String fallback) {
        return v != null ? v : fallback;
    }

    /** Tata letak alir sederhana: anak berjajar kiri→kanan, pindah baris saat penuh (salinan pola DeviceAdmin). */
    static final class Flow extends ViewGroup {
        private final int gap;

        Flow(Context c, int gap) {
            super(c);
            this.gap = gap;
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int mode = MeasureSpec.getMode(widthSpec);
            int maxW = (mode == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE / 2 : MeasureSpec.getSize(widthSpec))
                    - getPaddingLeft() - getPaddingRight();
            int x = 0, y = 0, rowH = 0, usedW = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                if (ch.getVisibility() == GONE) continue;
                ch.measure(MeasureSpec.makeMeasureSpec(Math.max(0, maxW), MeasureSpec.AT_MOST),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                int cw = ch.getMeasuredWidth(), chh = ch.getMeasuredHeight();
                if (x > 0 && x + cw > maxW) {
                    x = 0;
                    y += rowH + gap;
                    rowH = 0;
                }
                x += cw + gap;
                usedW = Math.max(usedW, x - gap);
                rowH = Math.max(rowH, chh);
            }
            int w = mode == MeasureSpec.EXACTLY ? MeasureSpec.getSize(widthSpec)
                    : usedW + getPaddingLeft() + getPaddingRight();
            if (mode == MeasureSpec.AT_MOST) w = Math.min(w, MeasureSpec.getSize(widthSpec));
            int h = y + rowH + getPaddingTop() + getPaddingBottom();
            setMeasuredDimension(w, resolveSize(h, heightSpec));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int maxW = r - l - getPaddingLeft() - getPaddingRight();
            int x = 0, y = 0, rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                if (ch.getVisibility() == GONE) continue;
                int cw = ch.getMeasuredWidth(), chh = ch.getMeasuredHeight();
                if (x > 0 && x + cw > maxW) {
                    x = 0;
                    y += rowH + gap;
                    rowH = 0;
                }
                ch.layout(getPaddingLeft() + x, getPaddingTop() + y, getPaddingLeft() + x + cw, getPaddingTop() + y + chh);
                x += cw + gap;
                rowH = Math.max(rowH, chh);
            }
        }
    }
}
