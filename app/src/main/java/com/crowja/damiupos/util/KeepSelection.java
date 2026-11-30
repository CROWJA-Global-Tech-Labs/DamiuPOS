package com.crowja.damiupos.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Aturan multi-select yang TAHAN pencarian (sama dengan web, KeepSel di layouts.app):
 * <ul>
 *   <li>mengubah kata cari / filter TIDAK menghapus pilihan — item terpilih yang tak tampil tetap terpilih;</li>
 *   <li>"Semua" hanya mencentang/melepas item yang sedang TAMPIL, pilihan tersembunyi tetap;</li>
 *   <li>aksi massal memakai SEMUA yang terpilih (hanya id yang sudah tak ada lagi di data yang dibuang);</li>
 *   <li>pilihan hanya hilang lewat tombol "Hapus pilihan" (atau keluar mode pilih).</li>
 * </ul>
 * Murni Java supaya bisa diuji tanpa Android.
 */
public final class KeepSelection {

    private KeepSelection() {}

    /** "Semua": centang (on) atau lepas semua yang tampil; pilihan di luar {@code visible} tak disentuh. */
    public static <T> void setVisible(Set<T> selected, Collection<T> visible, boolean on) {
        if (on) selected.addAll(visible);
        else selected.removeAll(new HashSet<>(visible));
    }

    /** Kotak "Semua" tercentang bila SEMUA yang tampil terpilih (bukan dibanding total pilihan). */
    public static <T> boolean allVisibleSelected(Set<T> selected, Collection<T> visible) {
        if (visible.isEmpty()) return false;
        for (T v : visible) if (!selected.contains(v)) return false;
        return true;
    }

    /** Berapa item terpilih yang sedang disembunyikan pencarian/filter. */
    public static <T> int hiddenCount(Set<T> selected, Collection<T> visible) {
        Set<T> vis = new HashSet<>(visible);
        int n = 0;
        for (T s : selected) if (!vis.contains(s)) n++;
        return n;
    }

    /** Pilihan yang dipakai aksi massal: semua yang terpilih DAN masih ada di data (urutan data). */
    public static <T> List<T> forBulk(Collection<T> all, Set<T> selected) {
        List<T> out = new ArrayList<>();
        Set<T> seen = new LinkedHashSet<>();
        for (T a : all) if (selected.contains(a) && seen.add(a)) out.add(a);
        return out;
    }

    /** Label jumlah: "3 dipilih" atau "3 dipilih · 1 tak tampil". */
    public static String label(int selected, int hidden) {
        return selected + " dipilih" + (hidden > 0 ? " · " + hidden + " tak tampil" : "");
    }

    public static final String CLEAR_LABEL = "✕ Hapus pilihan";
}
