package com.crowja.damiupos.util;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;

import java.util.ArrayList;
import java.util.List;

/** Markdown ringan (judul, butir, **tebal**) menjadi teks berstyling. Dipakai Changelog dan Perubahan Sistem. */
public final class MiniMarkdown {

    private MiniMarkdown() {}

    /** @param h2 warna judul tingkat 2, @param h3 warna judul tingkat 3 */
    public static CharSequence render(Context ctx, String md, int h2, int h3) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        for (String raw : md.split("\n", -1)) {
            String line = raw;
            int color = 0;
            float size = 1f;
            boolean bold = false;

            if (line.startsWith("# ")) {
                line = line.substring(2);
                color = ThemeColors.primary(ctx); size = 1.45f; bold = true;
            } else if (line.startsWith("## ")) {
                line = line.substring(3);
                color = h2; size = 1.2f; bold = true;
            } else if (line.startsWith("### ")) {
                line = line.substring(4);
                color = h3; size = 1.05f; bold = true;
            } else if (line.startsWith("- ")) {
                line = "  •  " + line.substring(2);
            } else if (line.startsWith("  - ")) {
                line = "       ◦  " + line.substring(4);
            }

            appendInline(out, line, color, size, bold);
            out.append('\n');
        }
        return out;
    }

    /** Warna judul bawaan layar Changelog. */
    public static CharSequence render(Context ctx, String md) {
        return render(ctx, md, Color.parseColor("#00695C"), Color.parseColor("#37474F"));
    }

    /** Tambahkan satu baris, render **tebal** inline. */
    private static void appendInline(SpannableStringBuilder out, String line, int color, float size, boolean boldAll) {
        int lineStart = out.length();
        List<int[]> boldRanges = new ArrayList<>();
        StringBuilder plain = new StringBuilder();
        int i = 0;
        while (i < line.length()) {
            if (i + 1 < line.length() && line.charAt(i) == '*' && line.charAt(i + 1) == '*') {
                int end = line.indexOf("**", i + 2);
                if (end > 0) {
                    int bStart = plain.length();
                    plain.append(line, i + 2, end);
                    boldRanges.add(new int[]{bStart, plain.length()});
                    i = end + 2;
                    continue;
                }
            }
            plain.append(line.charAt(i));
            i++;
        }
        out.append(plain.toString());
        int lineEnd = out.length();

        if (color != 0) out.setSpan(new ForegroundColorSpan(color), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (size != 1f) out.setSpan(new RelativeSizeSpan(size), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (boldAll) {
            out.setSpan(new StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        } else {
            for (int[] r : boldRanges) {
                out.setSpan(new StyleSpan(Typeface.BOLD), lineStart + r[0], lineStart + r[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }
}
