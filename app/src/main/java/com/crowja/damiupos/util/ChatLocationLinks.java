package com.crowja.damiupos.util;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;

import java.util.List;

/** Koordinat di gelembung chat bisa diketuk untuk membuka pinnya di Google Maps. */
public final class ChatLocationLinks {

    private ChatLocationLinks() {}

    /** Panggil SETELAH teks (dan tautan URL-nya) dipasang di {@code tv}. */
    public static void apply(TextView tv) {
        List<ChatCoordinates.Match> found = ChatCoordinates.find(tv.getText());
        if (found.isEmpty()) return;
        SpannableString s = new SpannableString(tv.getText());
        boolean added = false;
        for (ChatCoordinates.Match m : found) {
            if (s.getSpans(m.start, m.end, ClickableSpan.class).length > 0) continue;   // bagian dari URL
            s.setSpan(new PinSpan(m.lat, m.lng), m.start, m.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            added = true;
        }
        if (!added) return;
        tv.setText(s);
        tv.setMovementMethod(LinkMovementMethod.getInstance());
    }

    /** Bukan URLSpan: autoLink="web" membuang semua URLSpan setiap kali setText dipanggil. */
    private static final class PinSpan extends ClickableSpan {
        private final double lat, lng;

        PinSpan(double lat, double lng) {
            this.lat = lat;
            this.lng = lng;
        }

        @Override
        public void onClick(@NonNull View v) {
            // Jari diangkat sesudah tekan lama: menu pesan sudah terbuka, jangan ikut membuka peta.
            if (v.hasWindowFocus()) openPin(v.getContext(), lat, lng);
        }
    }

    private static void openPin(Context c, double lat, double lng) {
        String at = DeliveryNavLogic.coord(lat, lng);
        try {
            c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + at + "?q=" + at))
                    .setPackage("com.google.android.apps.maps"));
        } catch (ActivityNotFoundException noMaps) {
            try {
                c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(DeliveryNavLogic.webPinUrl(lat, lng))));
            } catch (ActivityNotFoundException noBrowser) {
                Toast.makeText(c, "Google Maps tidak ditemukan", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
