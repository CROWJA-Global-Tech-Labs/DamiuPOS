package com.crowja.damiupos.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.crowja.damiupos.R;

import java.util.ArrayList;
import java.util.List;

/** Batang bertumpuk dengan angka jumlah di atasnya. Ketuk satu batang untuk memilihnya. Pasang di dalam HorizontalScrollView. */
public class StackedBarChart extends View {

    public static final class Bar {
        public final String label;
        public final int[] parts;
        public final int total;
        /** Periode yang masih berjalan digambar pudar. */
        public final boolean faded;

        public Bar(String label, int[] parts, int total, boolean faded) {
            this.label = label;
            this.parts = parts;
            this.total = total;
            this.faded = faded;
        }
    }

    public interface OnPick {
        void onPick(int index);
    }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axis = new Paint();
    private final float dp;
    private List<Bar> bars = new ArrayList<>();
    private int[] colors = new int[0];
    private int selected = -1;
    @Nullable
    private OnPick onPick;
    private final GestureDetector taps;

    public StackedBarChart(Context c) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
        axis.setColor(ContextCompat.getColor(c, R.color.gj_divider));
        axis.setStrokeWidth(dp);
        taps = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(@NonNull MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(@NonNull MotionEvent e) {
                int i = (int) (e.getX() / slot());
                if (onPick == null || i < 0 || i >= bars.size()) return false;
                performClick();
                onPick.onPick(i);
                return true;
            }
        });
    }

    public void setData(List<Bar> bars, int[] colors, int selected, @Nullable OnPick onPick) {
        this.bars = bars;
        this.colors = colors;
        this.selected = selected;
        this.onPick = onPick;
        requestLayout();
        invalidate();
    }

    /** Lebar satu batang dan jaraknya; label terpanjang harus muat. */
    private float slotMin() {
        float w = 44 * dp;
        for (Bar b : bars) w = Math.max(w, text.measureText(b.label) + 10 * dp);
        return w;
    }

    private float slot() {
        return bars.isEmpty() ? 1 : getWidth() / (float) bars.size();
    }

    /** Posisi kiri batang itu, untuk menggulir ke sana. */
    public int leftOf(int index) {
        return Math.round(index * slot());
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int want = Math.round(slotMin() * bars.size());
        int size = MeasureSpec.getSize(widthSpec);
        int w = MeasureSpec.getMode(widthSpec) == MeasureSpec.EXACTLY ? Math.max(size, want) : Math.max(want, getSuggestedMinimumWidth());
        setMeasuredDimension(w, Math.round(190 * dp));
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        return taps.onTouchEvent(e);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    protected void onDraw(@NonNull Canvas c) {
        super.onDraw(c);
        if (bars.isEmpty()) return;
        float base = getHeight() - 22 * dp, top = 20 * dp, slot = slot(), gap = 2 * dp;
        float half = Math.min(slot * 0.36f, 24 * dp);
        int max = 1;
        for (Bar b : bars) max = Math.max(max, b.total);
        c.drawLine(0, base, getWidth(), base, axis);
        for (int i = 0; i < bars.size(); i++) {
            Bar b = bars.get(i);
            float x = slot * i + slot / 2, y = base;
            boolean on = i == selected;
            int last = -1;
            for (int k = 0; k < b.parts.length; k++) if (b.parts[k] > 0) last = k;
            for (int k = 0; k <= last; k++) {
                if (b.parts[k] <= 0) continue;
                float h = Math.max(dp, b.parts[k] / (float) max * (base - top));
                fill.setColor(colors[k]);
                fill.setAlpha(b.faded ? 140 : 255);
                float t = y - h, bottom = y - (y < base ? gap : 0);
                if (bottom - t < dp) bottom = t + dp;
                if (k == last) {
                    // Hanya ujung atas yang membulat; dasarnya rata di garis nol.
                    float r = Math.min(4 * dp, (bottom - t) / 2);
                    c.drawRoundRect(new RectF(x - half, t, x + half, bottom), r, r, fill);
                    if (!b.faded) c.drawRect(x - half, t + r, x + half, bottom, fill);
                } else {
                    c.drawRect(x - half, t, x + half, bottom, fill);
                }
                y = t;
            }
            text.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            text.setColor(ContextCompat.getColor(getContext(), on ? R.color.gj_text_primary : R.color.gj_text_secondary));
            c.drawText(com.crowja.damiupos.util.ActiveCustomersRules.num(b.total), x, y - 5 * dp, text);
            c.drawText(b.label, x, getHeight() - 6 * dp, text);
        }
    }
}
