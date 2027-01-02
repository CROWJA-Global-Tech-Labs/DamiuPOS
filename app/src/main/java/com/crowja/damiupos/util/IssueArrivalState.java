package com.crowja.damiupos.util;

import androidx.annotation.Nullable;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Catatan "janji hari ini" milik satu staf untuk satu hari; ganti orang atau ganti hari = mulai dari kosong. */
public final class IssueArrivalState {

    /** "staf tanggal" */
    private final String owner;
    /** Kapan (epoch ms) server ditanya; 0 = tidak perlu. */
    public long askAt;

    private IssueArrivalState(String owner) {
        this.owner = owner;
    }

    public static IssueArrivalState of(@Nullable String saved, @Nullable String staff, long now) {
        IssueArrivalState s = new IssueArrivalState((staff == null ? "-" : staff) + " " + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(now)));
        String[] lines = saved == null ? new String[0] : saved.split("\n");
        if (lines.length < 2 || !s.owner.equals(lines[0])) return s;
        try {
            s.askAt = Long.parseLong(lines[1]);
        } catch (NumberFormatException ignored) {
        }
        return s;
    }

    public String text() {
        return owner + '\n' + askAt;
    }
}
