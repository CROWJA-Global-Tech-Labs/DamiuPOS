package com.crowja.damiupos.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Mencari pasangan koordinat di teks chat, mis. "[lokasi] -7.5164928,110.7816772". Tanpa Android. */
public final class ChatCoordinates {

    /** Minimal 4 desimal di kedua angka, supaya harga atau jumlah galon tak ikut terbaca. */
    private static final Pattern PAIR = Pattern.compile(
            "(?<![\\w.,=@/%-])(-?\\d{1,2}\\.\\d{4,})\\s*,\\s*(-?\\d{1,3}\\.\\d{4,})(?!\\w|\\.\\d)");

    private ChatCoordinates() {}

    public static final class Match {
        public final int start, end;
        public final double lat, lng;

        Match(int start, int end, double lat, double lng) {
            this.start = start;
            this.end = end;
            this.lat = lat;
            this.lng = lng;
        }
    }

    public static List<Match> find(CharSequence text) {
        List<Match> out = new ArrayList<>();
        if (text == null) return out;
        Matcher m = PAIR.matcher(text);
        while (m.find()) {
            double lat = Double.parseDouble(m.group(1));
            double lng = Double.parseDouble(m.group(2));
            if (Math.abs(lat) <= 90 && Math.abs(lng) <= 180) out.add(new Match(m.start(), m.end(), lat, lng));
        }
        return out;
    }
}
