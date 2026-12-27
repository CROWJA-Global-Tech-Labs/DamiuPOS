package com.crowja.damiupos;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.crowja.damiupos.util.MoraleText;

import org.json.JSONObject;

/**
 * Kartu "Poin Saya" di beranda dan di layar antrean kosong (HP terpandu): sisa menuju bonus, pesanan tepat waktu tim hari ini,
 * dan pintu ke rinciannya. Kalimatnya dari server, jadi angkanya sama dengan slip gaji.
 */
public class MoraleCard extends LinearLayout {

    public MoraleCard(Context c) {
        this(c, null);
    }

    public MoraleCard(Context c, @Nullable AttributeSet a) {
        super(c, a);
        setOrientation(VERTICAL);
        setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(col(R.color.gj_surface));
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), col(R.color.gj_divider));
        setBackground(bg);
        setVisibility(GONE);
    }

    /** @param own true = kurir (poin, kabar, suara); false = admin dan lainnya, cukup angka tim */
    public void bind(@Nullable JSONObject s, boolean own) {
        removeAllViews();
        JSONObject target = s != null && own ? s.optJSONObject("target") : null;
        JSONObject team = s != null ? s.optJSONObject("team") : null;
        if (s == null || (!own && team == null)) {
            setVisibility(GONE);
            return;
        }
        if (target != null) {
            text(target.optString("line"), 14, R.color.gj_text_primary, true, 0);
            ProgressBar bar = new ProgressBar(getContext(), null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgress(target.optInt("percent"));
            bar.setProgressTintList(ColorStateList.valueOf(col(target.optBoolean("achieved") ? R.color.gj_green_glyph : R.color.gj_primary)));
            bar.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);   // angkanya sudah terbaca di kalimat di atasnya
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, dp(6));
            lp.topMargin = dp(8);
            addView(bar, lp);
            text(target.optString("note"), 12, R.color.gj_text_secondary, false, 6);
        }
        if (team != null) {
            text(team.optString("line"), 13, R.color.gj_text_primary, target == null, target != null ? 10 : 0);
            if (!team.isNull("note")) text(team.optString("note"), 12, R.color.gj_text_secondary, false, 2);
        }
        if (own) buttons(s);
        setVisibility(VISIBLE);
    }

    private void buttons(JSONObject s) {
        LinearLayout row = new LinearLayout(getContext());
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = getChildCount() > 0 ? dp(10) : 0;
        addView(row, lp);
        JSONObject points = s.optJSONObject("points");
        JSONObject news = s.optJSONObject("news");
        JSONObject voices = s.optJSONObject("voices");
        button(row, "Rincian poin", points != null ? points.optInt("unread") : 0, MoraleActivity.TAB_POINTS);
        if (news != null) button(row, "Kabar baik", news.optInt("unread"), MoraleActivity.TAB_NEWS);
        if (voices != null) button(row, "Suara staf", voices.optInt("unread"), MoraleActivity.TAB_VOICES);
    }

    private void button(LinearLayout row, String label, int unread, int tab) {
        TextView b = new TextView(getContext());
        b.setText(MoraleText.withNew(label, unread));
        b.setTextSize(12);
        b.setTypeface(b.getTypeface(), Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(44));
        b.setPadding(dp(6), dp(4), dp(6), dp(4));
        b.setTextColor(col(unread > 0 ? R.color.gj_success_text : R.color.gj_on_primary_container));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(col(unread > 0 ? R.color.gj_success_bg : R.color.gj_primary_container));
        bg.setCornerRadius(dp(10));
        b.setBackground(bg);
        b.setOnClickListener(v -> getContext().startActivity(new Intent(getContext(), MoraleActivity.class).putExtra(MoraleActivity.EXTRA_TAB, tab)));
        LayoutParams lp = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1);
        if (row.getChildCount() > 0) lp.setMarginStart(dp(8));
        row.addView(b, lp);
    }

    private void text(String s, int sp, int color, boolean bold, int top) {
        TextView t = new TextView(getContext());
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(col(color));
        if (bold) t.setTypeface(t.getTypeface(), Typeface.BOLD);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(top);
        addView(t, lp);
    }

    private int col(int res) {
        return ContextCompat.getColor(getContext(), res);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
