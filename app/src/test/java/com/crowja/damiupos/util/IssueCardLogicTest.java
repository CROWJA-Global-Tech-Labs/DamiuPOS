package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.util.IssueCardLogic.Action;
import com.crowja.damiupos.util.IssueCardLogic.Facts;
import com.crowja.damiupos.util.IssueCardLogic.Plan;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class IssueCardLogicTest {

    /** Semua gabungan keadaan, termasuk yang jarang terjadi. */
    private static List<Facts> all() {
        List<Facts> out = new ArrayList<>();
        for (int i = 0; i < 512; i++) {
            Facts f = new Facts();
            f.promise = (i & 1) != 0;
            f.open = (i & 2) != 0;
            f.hasPhone = (i & 4) != 0;
            f.hasOrder = (i & 8) != 0;
            f.complaint = (i & 16) != 0;
            f.complaintActive = (i & 32) != 0;
            f.issue = (i & 64) != 0;
            f.pending = (i & 128) != 0;
            f.otherDevice = (i & 256) != 0;
            out.add(f);
        }
        return out;
    }

    /** Aksi yang bisa ditekan di kartu lama: ComplaintListActivity.card / escalationCard. */
    private static Set<Action> oldCard(Facts f) {
        Set<Action> s = EnumSet.of(Action.DETAIL, Action.CUSTOMER);
        if (f.promise) {
            if (f.hasPhone || f.hasOrder) s.add(Action.CHAT);
            if (f.hasOrder) s.add(Action.OPEN_ORDER);
            if (f.open) s.add(Action.RESOLVE_PROMISE);
            return s;
        }
        s.add(Action.CHAT);
        if (!f.otherDevice && f.pending) s.addAll(Arrays.asList(Action.ADD_TO_RIT, Action.SEJALUR));
        if (f.issue) s.add(Action.RESOLVE_ISSUE);
        if (f.complaintActive) s.add(Action.RESOLVE_COMPLAINT);
        return s;
    }

    private static List<Action> flat(Plan p) {
        List<Action> l = new ArrayList<>(p.more);
        l.add(p.main);
        if (p.finish != null) l.add(p.finish);
        return l;
    }

    @Test
    public void semuaAksiKartuLamaMasihAda_tanpaDobel() {
        for (Facts f : all()) {
            List<Action> now = flat(IssueCardLogic.plan(f));
            assertEquals(oldCard(f), new HashSet<>(now));
            assertEquals("aksi dobel", new HashSet<>(now).size(), now.size());
        }
    }

    @Test
    public void chatSelaluTombolUtamaSelamaBisaDiChat() {
        for (Facts f : all()) {
            Plan p = IssueCardLogic.plan(f);
            boolean can = !f.promise || f.hasPhone || f.hasOrder;
            assertEquals(can ? Action.CHAT : Action.DETAIL, p.main);
        }
    }

    @Test
    public void tombolSelesaiHanyaBilaAdaYangPerluDitangani() {
        for (Facts f : all()) assertEquals(f.needsAction(), IssueCardLogic.plan(f).finish != null);
    }

    @Test
    public void komplainOrderHpIni() {
        Facts f = new Facts();
        f.complaint = f.complaintActive = f.pending = true;
        Plan p = IssueCardLogic.plan(f);
        assertEquals(Action.RESOLVE_COMPLAINT, p.finish);
        assertEquals(Arrays.asList(Action.DETAIL, Action.ADD_TO_RIT, Action.SEJALUR, Action.CUSTOMER), p.more);
        assertEquals("Komplain aktif", IssueCardLogic.status(f));
    }

    @Test
    public void masalahDanKomplainSekaligus_keduanyaBisaDiselesaikan() {
        Facts f = new Facts();
        f.complaint = f.complaintActive = f.issue = true;
        Plan p = IssueCardLogic.plan(f);
        assertEquals(Action.RESOLVE_ISSUE, p.finish);
        assertEquals(Action.RESOLVE_COMPLAINT, p.more.get(0));
        f.issue = false;
        assertEquals(Action.RESOLVE_COMPLAINT, IssueCardLogic.plan(f).finish);
    }

    @Test
    public void perangkatLain_tanpaRitDanSejalur() {
        Facts f = new Facts();
        f.issue = f.pending = f.otherDevice = true;
        Plan p = IssueCardLogic.plan(f);
        assertEquals(Action.RESOLVE_ISSUE, p.finish);
        assertFalse(p.more.contains(Action.ADD_TO_RIT));
        assertFalse(p.more.contains(Action.SEJALUR));
    }

    @Test
    public void sudahSelesai_tinggalChatDanLainnya() {
        Facts f = new Facts();
        f.complaint = true;
        assertNull(IssueCardLogic.plan(f).finish);
        assertTrue(IssueCardLogic.status(f).endsWith("selesai"));
        assertEquals("", IssueCardLogic.problem(f, null, false));
    }

    @Test
    public void masalahnyaTerbacaTanpaIkon() {
        Facts f = new Facts();
        f.issue = true;
        assertEquals("Galon bocor", IssueCardLogic.problem(f, "\uD83E\uDD16 Eskalasi AI: Galon bocor", true));
        assertEquals("Agen AI melaporkan masalah pada pesanan ini.", IssueCardLogic.problem(f, "\uD83E\uDD16 Eskalasi AI", true));
        f.issue = false;
        f.complaintActive = true;
        assertTrue(IssueCardLogic.problem(f, null, true).contains("Selesaikan pesanan ini"));
        assertEquals("Pelanggan komplain setelah pesanan selesai. Baca keluhannya di Chat.", IssueCardLogic.problem(f, null, false));
    }

    @Test
    public void subjudul() {
        assertEquals("7 aktif · HP ini", IssueCardLogic.subtitle(7, false, false, false));
        assertEquals("Memuat · Semua HP", IssueCardLogic.subtitle(0, true, true, false));
        assertEquals("Gagal dimuat · Semua HP", IssueCardLogic.subtitle(0, true, false, true));
    }

    @Test
    public void umurMasalah() {
        assertEquals("baru saja", IssueCardLogic.ago(-5));
        assertEquals("59 mnt lalu", IssueCardLogic.ago(59 * 60000L));
        assertEquals("1 jam lalu", IssueCardLogic.ago(60 * 60000L));
        assertEquals("2 hari lalu", IssueCardLogic.ago(49 * 3600000L));
    }

    @Test
    public void hurufKapitalDirapikan_namaDanKodeTetap() {
        assertEquals("Pesanan tertunda, belum selesai", IssueCardLogic.sentence("PESANAN TERTUNDA — BELUM SELESAI"));
        assertEquals("Pesanan sudah selesai · diantar Budi", IssueCardLogic.sentence("PESANAN SUDAH SELESAI · diantar Budi"));
        assertEquals("Dijanjikan ke tim #VKMDL", IssueCardLogic.sentence("DIJANJIKAN KE TIM #VKMDL"));
        assertEquals("Koreksi galon · Akun A #VKMDL", IssueCardLogic.sentence("KOREKSI GALON · Akun A #VKMDL"));
        assertEquals("", IssueCardLogic.sentence(""));
    }

    @Test
    public void saringanAktifSelaluDisebut() {
        assertEquals("", IssueCardLogic.filters("", null));
        assertEquals("Saringan: cari \"budi\" · pesanan Jumat, 1 Jan 2027",
                IssueCardLogic.filters("budi", "Jumat, 1 Jan 2027"));
    }

    private static String tandai(String s) {
        StringBuilder sb = new StringBuilder();
        for (int[] r : IssueCardLogic.highlights(s)) sb.append('[').append(s, r[0], r[1]).append(']');
        return sb.toString();
    }

    @Test
    public void kataPentingDitandai() {
        assertEquals("[Galon kurang 2][sore ini]", tandai("Galon kurang 2, dijanjikan diantar sore ini."));
        assertEquals("[bocor][diganti][hari ini]", tandai("Galon bocor di bagian tutup, pelanggan minta diganti hari ini."));
        assertEquals("[berbau][uang kembali]", tandai("Air berbau, pelanggan minta uang kembali."));
        assertEquals("[Rp 12.000]", tandai("Selisih Rp 12.000."));
        assertEquals("", tandai("Kebaunan dan kurangnya"));   // hanya kata utuh
        assertTrue(IssueCardLogic.highlights(null).isEmpty());
    }

    @Test
    public void tugasSendiriDanInisial() {
        assertTrue(IssueCardLogic.isMine("Budi (HP ini)", ""));
        assertTrue(IssueCardLogic.isMine("budi contoh (HP Lain)", "Budi Contoh"));
        assertFalse(IssueCardLogic.isMine("Budi Contoh (HP Lain)", "Budi"));
        assertFalse(IssueCardLogic.isMine("", ""));
        assertEquals("SC", IssueCardLogic.initials("Siti Contoh (HP Contoh)"));
        assertEquals("?", IssueCardLogic.initials(""));
        assertEquals("?", IssueCardLogic.initials("kurir pemegang pesanan ini"));
    }
}
