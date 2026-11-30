package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

public class KeepSelectionTest {

    private static Set<String> sel(String... ids) { return new LinkedHashSet<>(Arrays.asList(ids)); }

    @Test
    public void selectAllOnlyTouchesVisibleAndKeepsHiddenPicks() {
        Set<String> s = sel("a");                       // dipilih sebelum mencari
        List<String> visible = Arrays.asList("b", "c"); // hasil cari: "a" tersembunyi
        KeepSelection.setVisible(s, visible, true);
        assertEquals(sel("a", "b", "c"), s);
        KeepSelection.setVisible(s, visible, false);    // lepas "Semua" → hanya yang tampil
        assertEquals(sel("a"), s);
    }

    @Test
    public void allVisibleSelectedComparesWithVisibleNotTotal() {
        Set<String> s = sel("a", "b", "c");
        assertTrue(KeepSelection.allVisibleSelected(s, Arrays.asList("b", "c")));
        assertFalse(KeepSelection.allVisibleSelected(s, Arrays.asList("b", "d")));
        assertFalse(KeepSelection.allVisibleSelected(s, Collections.emptyList()));
    }

    @Test
    public void hiddenCountAndLabel() {
        Set<String> s = sel("a", "b", "c");
        int hidden = KeepSelection.hiddenCount(s, Arrays.asList("c", "x"));
        assertEquals(2, hidden);
        assertEquals("3 dipilih · 2 tak tampil", KeepSelection.label(3, hidden));
        assertEquals("1 dipilih", KeepSelection.label(1, 0));
    }

    @Test
    public void bulkUsesEveryPickStillInDataIncludingHiddenOnes() {
        Set<String> s = sel("gone", "b", "a");          // "gone" sudah tak ada di data
        List<String> all = Arrays.asList("a", "b", "c");
        assertEquals(Arrays.asList("a", "b"), KeepSelection.forBulk(all, s));
    }
}
