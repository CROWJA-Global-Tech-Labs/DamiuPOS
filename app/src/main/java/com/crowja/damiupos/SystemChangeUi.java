package com.crowja.damiupos;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.crowja.damiupos.db.UserDao;
import com.crowja.damiupos.sync.LocationReporter;
import com.crowja.damiupos.sync.SyncSettings;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.ChipGroup;

import org.json.JSONArray;
import org.json.JSONObject;

/** Potongan tampilan yang sama di daftar dan rincian Perubahan Sistem. */
final class SystemChangeUi {

    private final Activity a;
    private final float dp;

    SystemChangeUi(Activity a) {
        this.a = a;
        dp = a.getResources().getDisplayMetrics().density;
    }

    /** Gerbang Admin di HP (server memeriksa lagi). Null = layar sudah ditutup. */
    @Nullable
    static String guard(Activity a, SyncSettings cfg) {
        String msg = null, staff = null;
        if (!cfg.isEnrolled()) {
            msg = "Perangkat belum terhubung ke server (Pengaturan → Sinkronisasi).";
        } else if (!UserDao.isCurrentUserAdmin(a)) {
            msg = "Perubahan Sistem hanya untuk Admin.";
        } else {
            staff = LocationReporter.currentStaffUuid(a);
            if (staff == null || staff.isEmpty()) msg = "Akun Admin ini belum tersinkron ke server, sinkronkan data dulu.";
        }
        if (msg == null) return staff;
        Toast.makeText(a, msg, Toast.LENGTH_LONG).show();
        a.finish();
        return null;
    }

    /** Label jenis, bagian, dan "Belum dirilis". */
    ChipGroup tags(JSONObject o) {
        ChipGroup g = new ChipGroup(a);
        g.setChipSpacingHorizontal(px(6));
        g.setChipSpacingVertical(px(4));
        String kind = o.optString("kind");
        boolean fix = "perbaikan".equals(kind), fresh = "fitur".equals(kind), tech = "teknis".equals(kind);
        g.addView(tag(o.optString("kind_label"), fresh ? R.color.gj_success_bg : fix ? R.color.gj_warning_bg : tech ? R.color.gj_fill_subtle : R.color.gj_info_bg,
                fresh ? R.color.gj_success_text : fix ? R.color.gj_warning_text : tech ? R.color.gj_text_secondary : R.color.gj_info_text));
        JSONArray apps = o.optJSONArray("apps");
        for (int i = 0; apps != null && i < apps.length(); i++) g.addView(tag(apps.optString(i), R.color.gj_fill_subtle, R.color.gj_text_secondary));
        if ("menunggu".equals(o.optString("status"))) g.addView(tag("Belum dirilis", R.color.gj_warning_bg, R.color.gj_warning_text));
        return g;
    }

    private TextView tag(String s, int bg, int fg) {
        TextView t = text(s, 11, fg, true);
        t.setBackground(round(bg, 999));
        t.setPadding(px(8), px(2), px(8), px(3));
        return t;
    }

    MaterialCardView card() {
        MaterialCardView c = new MaterialCardView(a);
        c.setRadius(px(12));
        c.setCardElevation(0);
        c.setStrokeColor(col(R.color.gj_divider));
        c.setStrokeWidth(px(1));
        c.setCardBackgroundColor(col(R.color.gj_surface));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, px(4), 0, px(6));
        c.setLayoutParams(lp);
        return c;
    }

    LinearLayout column(int pad) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(px(pad), px(pad), px(pad), px(pad));
        return l;
    }

    TextView notice(String s) {
        TextView t = text(s, 13, R.color.gj_warning_text, false);
        t.setBackground(round(R.color.gj_warning_bg, 8));
        t.setPadding(px(12), px(8), px(12), px(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, px(6), 0, px(6));
        t.setLayoutParams(lp);
        return t;
    }

    TextView text(CharSequence s, int sp, int colorRes, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(col(colorRes));
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    TextView padded(TextView t, int top, int bottom) {
        t.setPadding(t.getPaddingLeft(), px(top), t.getPaddingRight(), px(bottom));
        return t;
    }

    GradientDrawable round(int colorRes, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(col(colorRes));
        g.setCornerRadius(px(radiusDp));
        return g;
    }

    int col(int res) {
        return ContextCompat.getColor(a, res);
    }

    int px(int d) {
        return Math.round(d * dp);
    }

    /** Teks JSON; "" bila null (optString bawaan mengembalikan "null"). */
    static String str(@Nullable JSONObject o, String key) {
        return o == null || o.isNull(key) ? "" : o.optString(key, "");
    }
}
