package com.crowja.damiupos;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.crowja.damiupos.model.Transaction;

import java.util.List;

/**
 * Judul "AMBIL GALON SAJA" di atas blok pickup paling bawah sebuah daftar antrean. Hanya digambar bila semua baris
 * sesudahnya juga pickup — daftar yang urutannya bercampur (mis. rit berjalan) tak diberi judul yang menyesatkan.
 */
final class PickupGroupHeader extends RecyclerView.ItemDecoration {

    interface Rows {
        List<Transaction> get();
    }

    private final Rows rows;
    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    PickupGroupHeader(Rows rows, float density) {
        this.rows = rows;
        this.density = density;
        paint.setColor(0xFF455A64);
        paint.setTextSize(14 * density);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
    }

    /** Jumlah pickup bila posisi ini membuka blok pickup terakhir, selain itu 0. */
    private int groupSizeAt(RecyclerView parent, View child) {
        int pos = parent.getChildAdapterPosition(child);
        List<Transaction> list = rows.get();
        if (list == null || pos < 0 || pos >= list.size()) return 0;
        if (pos > 0 && DeliveryPlanner.isPickupOnly(list.get(pos - 1))) return 0;
        for (int i = pos; i < list.size(); i++) {
            if (!DeliveryPlanner.isPickupOnly(list.get(i))) return 0;
        }
        return list.size() - pos;
    }

    @Override
    public void getItemOffsets(@NonNull Rect out, @NonNull View view, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
        if (groupSizeAt(parent, view) > 0) out.top = Math.round(34 * density);
    }

    @Override
    public void onDraw(@NonNull Canvas canvas, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            int n = groupSizeAt(parent, child);
            if (n > 0) {
                canvas.drawText("\uD83E\uDEA3 AMBIL GALON SAJA (" + n + ")", 16 * density,
                        child.getTop() - 11 * density, paint);
            }
        }
    }
}
