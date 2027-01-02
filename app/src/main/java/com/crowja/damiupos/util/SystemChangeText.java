package com.crowja.damiupos.util;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/** Teks layar "Perubahan Sistem" (Admin). Java murni supaya bisa diuji di JVM. */
public final class SystemChangeText {

    private static final String[] DAYS = {"Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"};
    private static final String[] MONTHS = {"Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli",
            "Agustus", "September", "Oktober", "November", "Desember"};

    private SystemChangeText() {}

    /** "Sabtu, 2 Januari 2027" dari waktu ISO server; "" bila bentuknya lain. */
    public static String day(String iso) {
        OffsetDateTime t = parse(iso);
        if (t == null) return "";
        LocalDate d = t.toLocalDate();
        return DAYS[d.getDayOfWeek().getValue() - 1] + ", " + d.getDayOfMonth() + " " + MONTHS[d.getMonthValue() - 1] + " " + d.getYear();
    }

    /** "18:31", jam server (WIB) apa adanya walaupun zona HP berbeda. */
    public static String time(String iso) {
        OffsetDateTime t = parse(iso);
        return t == null ? "" : String.format(Locale.US, "%02d:%02d", t.getHour(), t.getMinute());
    }

    private static OffsetDateTime parse(String iso) {
        try {
            return iso == null ? null : OffsetDateTime.parse(iso);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** "18:31 · 3 gambar · 1.4.450". */
    public static String meta(String iso, int images, String version) {
        StringBuilder s = new StringBuilder(time(iso));
        if (images > 0) s.append(s.length() > 0 ? " · " : "").append(images).append(" gambar");
        if (version != null && !version.isEmpty()) s.append(s.length() > 0 ? " · " : "").append(version);
        return s.toString();
    }

    public static String size(long bytes) {
        return bytes >= 1024 * 1024 ? String.format(Locale.US, "%.1f MB", bytes / 1048576.0).replace('.', ',')
                : Math.max(1, Math.round(bytes / 1024.0)) + " KB";
    }

    /** Akhiran berkas di cache, supaya aplikasi pembuka mengenali jenisnya. */
    public static String extension(String mime) {
        if (mime == null) return ".bin";
        switch (mime) {
            case "image/png": return ".png";
            case "image/webp": return ".webp";
            case "image/jpeg": return ".jpg";
            case "application/pdf": return ".pdf";
            case "video/mp4": return ".mp4";
            case "text/plain": return ".txt";
            default: return ".bin";
        }
    }

    public static String errorMessage(int code, String serverMessage) {
        if (serverMessage != null && !serverMessage.trim().isEmpty() && code != 404) return serverMessage.trim();
        if (code == 404) return "Tidak ditemukan. Server mungkin belum diperbarui.";
        return "Ditolak server (kode " + code + ").";
    }
}
