package com.crowja.damiupos.db;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.sync.SyncApi;

import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** "Hapus Duplikat" melebur lewat server, supaya hutang, cashback & gift ikut pindah. */
public class DuplicateMergeTest {

    private static DuplicateMerge.Row row(long id, String name, String phone, int trx) {
        DuplicateMerge.Row r = new DuplicateMerge.Row();
        r.id = id;
        r.uuid = "u" + id;
        r.name = name;
        r.phone = phone;
        r.trx = trx;
        r.pushed = true;
        return r;
    }

    private static List<DuplicateMerge.Group> groups(int n) {
        List<DuplicateMerge.Group> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            DuplicateMerge.Group g = new DuplicateMerge.Group();
            g.survivorUuid = "s" + i;
            out.add(g);
        }
        return out;
    }

    private static class Ctl implements DuplicateMerge.Control {
        int waits;
        int stopAfter = Integer.MAX_VALUE;
        int asked;
        @Override public boolean stopped() { return asked++ >= stopAfter; }
        @Override public void progress(int i) { }
        @Override public void waitForQuota() { waits++; }
    }

    @Test
    public void nomorSamaBedaFormatJadiSatuGrup() {
        DuplicateMerge.Plan p = DuplicateMerge.plan(Arrays.asList(
                row(1, "Budi", "0812-3456-7890", 1), row(2, "Pak Budi", "+62 812 3456 7890", 5),
                row(3, "Ani", "081299998888", 0)));
        assertEquals(1, p.groups.size());
        assertEquals("u2", p.groups.get(0).survivorUuid);   // transaksi terbanyak
        assertEquals(Arrays.asList("u1", "u2"), p.groups.get(0).uuids);
        assertEquals(Collections.singleton(1L), p.loserIds);
    }

    /** Dulu dibandingkan 9 digit terakhir: 0812… dan 0852… ikut dilebur, sekarang hutangnya pun tercampur. */
    @Test
    public void nomorMiripBedaOperatorBukanDuplikat() {
        assertTrue(DuplicateMerge.plan(Arrays.asList(
                row(1, "Budi", "081234567890", 1), row(2, "Sari", "085234567890", 1))).groups.isEmpty());
    }

    @Test
    public void umumDanTanpaNomorDilewati() {
        DuplicateMerge.Plan p = DuplicateMerge.plan(Arrays.asList(
                row(1, "Umum", "081234567890", 1), row(2, "UMUM #2", "081234567890", 1),
                row(3, "A", null, 0), row(4, "B", "", 0), row(5, "C", "0", 0), row(6, "D", "0", 0)));
        assertTrue(p.groups.isEmpty());
        assertTrue(p.loserIds.isEmpty());
    }

    @Test
    public void adaYangBelumTerkirimGrupDitunda() {
        DuplicateMerge.Row dirty = row(2, "Budi", "081234567890", 0);
        dirty.pushed = false;
        DuplicateMerge.Plan p = DuplicateMerge.plan(Arrays.asList(row(1, "Budi", "081234567890", 1), dirty));
        assertTrue(p.groups.isEmpty());
        assertEquals(1, p.unsynced);
        assertEquals(Collections.singleton(2L), p.loserIds);   // tetap tak diberi nomor nama
    }

    @Test
    public void pemenangSeriDipilihDariKoordinatFotoLaluTertua() {
        DuplicateMerge.Row photo = row(2, "B", "081234567890", 0);
        photo.photo = true;
        DuplicateMerge.Row geo = row(3, "C", "081234567890", 0);
        geo.geo = true;
        DuplicateMerge.Row old = row(1, "A", "081234567890", 0);
        assertEquals("u3", DuplicateMerge.plan(Arrays.asList(old, photo, geo)).groups.get(0).survivorUuid);
        assertEquals("u2", DuplicateMerge.plan(Arrays.asList(old, photo)).groups.get(0).survivorUuid);
        assertEquals("u1", DuplicateMerge.plan(Arrays.asList(row(4, "D", "081234567890", 0), old))
                .groups.get(0).survivorUuid);
    }

    @Test
    public void kena429MenungguLaluLanjut() {
        Ctl ctl = new Ctl();
        int[] calls = {0};
        DuplicateMerge.Outcome r = DuplicateMerge.run(groups(2), g -> {
            if (++calls[0] == 2) throw new SyncApi.SyncException(429, "");
            return 2;
        }, ctl);
        assertEquals(2, r.groups);
        assertEquals(4, r.deleted);
        assertEquals(1, ctl.waits);
        assertNull(r.error);
    }

    @Test
    public void terus429AkhirnyaBerhenti() {
        Ctl ctl = new Ctl();
        DuplicateMerge.Outcome r = DuplicateMerge.run(groups(1), g -> {
            throw new SyncApi.SyncException(429, "");
        }, ctl);
        assertNotNull(r.error);
        assertEquals(DuplicateMerge.RATE_LIMIT_TRIES - 1, ctl.waits);
    }

    @Test
    public void ditolak422HanyaGrupItuDilewati() {
        DuplicateMerge.Outcome r = DuplicateMerge.run(groups(3), g -> {
            if ("s1".equals(g.survivorUuid)) throw new SyncApi.SyncException(422, "");
            return 1;
        }, new Ctl());
        assertEquals(2, r.groups);
        assertEquals(1, r.skipped);
        assertNull(r.error);
    }

    @Test
    public void putusJaringanAtau403MenghentikanSisanya() {
        for (Exception e : new Exception[]{new IOException("putus"), new SyncApi.SyncException(403, "")}) {
            int[] calls = {0};
            DuplicateMerge.Outcome r = DuplicateMerge.run(groups(3), g -> {
                if (++calls[0] == 2) throw e;
                return 1;
            }, new Ctl());
            assertEquals(e, r.error);
            assertEquals(1, r.groups);
            assertEquals(2, calls[0]);
        }
    }

    @Test
    public void tombolBerhenti() {
        Ctl ctl = new Ctl();
        ctl.stopAfter = 1;
        DuplicateMerge.Outcome r = DuplicateMerge.run(groups(3), g -> 1, ctl);
        assertTrue(r.stopped);
        assertEquals(1, r.groups);
    }
}
