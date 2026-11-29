package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DepositMonitorRulesTest {

    @Test
    public void rpFormatsWithDotsAndNoSpace() {
        assertEquals("Rp0", DepositMonitorRules.rp(0));
        assertEquals("Rp1.250.000", DepositMonitorRules.rp(1250000));
        assertEquals("-Rp5.000", DepositMonitorRules.rp(-5000));
        assertEquals("Rp999", DepositMonitorRules.rp(999));
        assertEquals("Rp1.000", DepositMonitorRules.rp(1000));
        assertEquals("Rp12.345", DepositMonitorRules.rp(12345));
        assertEquals("Rp125.000", DepositMonitorRules.rp(125000));
        assertEquals("-Rp9.223.372.036.854.775.808", DepositMonitorRules.rp(Long.MIN_VALUE));
    }

    @Test
    public void signedRpShowsTheSign() {
        assertEquals("+Rp5.000", DepositMonitorRules.signedRp(5000));
        assertEquals("-Rp5.000", DepositMonitorRules.signedRp(-5000));
        assertEquals("Rp0", DepositMonitorRules.signedRp(0));
        assertEquals("+Rp2.281.850", DepositMonitorRules.signedRp(2281850));
    }

    @Test
    public void statusLabelsAndColoursMatchTheWeb() {
        assertEquals("Pas", DepositMonitorRules.statusLabel("pas"));
        assertEquals("Kurang", DepositMonitorRules.statusLabel("kurang"));
        assertEquals("Lebih", DepositMonitorRules.statusLabel("lebih"));
        assertEquals("—", DepositMonitorRules.statusLabel("xxx"));
        assertEquals("—", DepositMonitorRules.statusLabel(null));

        assertEquals(0xFF047857, DepositMonitorRules.statusFg("pas"));
        assertEquals(0xFFB91C1C, DepositMonitorRules.statusFg("kurang"));
        assertEquals(0xFFB45309, DepositMonitorRules.statusFg("lebih"));
        assertEquals(0xFF475569, DepositMonitorRules.statusFg("xxx"));
        assertEquals(0xFF475569, DepositMonitorRules.statusFg(null));

        assertEquals(0xFFECFDF5, DepositMonitorRules.statusBg("pas"));
        assertEquals(0xFFFEF2F2, DepositMonitorRules.statusBg("kurang"));
        assertEquals(0xFFFFFBEB, DepositMonitorRules.statusBg("lebih"));
        assertEquals(0xFFF1F5F9, DepositMonitorRules.statusBg(null));
    }

    @Test
    public void statusForDiffUsesTheTolerance() {
        assertEquals("pas", DepositMonitorRules.statusForDiff(0, 1000));
        assertEquals("pas", DepositMonitorRules.statusForDiff(1000, 1000));
        assertEquals("pas", DepositMonitorRules.statusForDiff(-1000, 1000));
        assertEquals("lebih", DepositMonitorRules.statusForDiff(1001, 1000));
        assertEquals("kurang", DepositMonitorRules.statusForDiff(-1001, 1000));
        assertEquals("lebih", DepositMonitorRules.statusForDiff(1, 0));
    }

    @Test
    public void levelColours() {
        assertEquals(0xFF475569, DepositMonitorRules.levelFg("ok"));
        assertEquals(0xFFB45309, DepositMonitorRules.levelFg("warn"));
        assertEquals(0xFFB91C1C, DepositMonitorRules.levelFg("alert"));
        assertEquals(0xFF475569, DepositMonitorRules.levelFg(null));
    }

    @Test
    public void daysAndPendingBadge() {
        assertEquals("Hari ini", DepositMonitorRules.daysLabel(0, false));
        assertEquals("Kemarin", DepositMonitorRules.daysLabel(1, false));
        assertEquals("12 hari lalu", DepositMonitorRules.daysLabel(12, false));
        assertEquals("Belum pernah setor", DepositMonitorRules.daysLabel(40, true));

        assertNull(DepositMonitorRules.pendingBadge("ok", 3));
        assertNull(DepositMonitorRules.pendingBadge(null, 3));
        assertEquals("⚠️ 8 hari belum setor", DepositMonitorRules.pendingBadge("warn", 8));
        assertEquals("⚠️ 41 hari belum setor", DepositMonitorRules.pendingBadge("alert", 41));
    }

    @Test
    public void driftLabel() {
        assertEquals("aturan lama", DepositMonitorRules.driftLabel(-8100000, true));
        assertEquals("sama", DepositMonitorRules.driftLabel(0, false));
        assertEquals("+Rp104.000", DepositMonitorRules.driftLabel(104000, false));
    }

    @Test
    public void presetAndStatusFilterLabels() {
        assertEquals("Hari ini", DepositMonitorRules.presetLabel("today"));
        assertEquals("Kemarin", DepositMonitorRules.presetLabel("yesterday"));
        assertEquals("Pekan ini", DepositMonitorRules.presetLabel("week"));
        assertEquals("Pekan lalu", DepositMonitorRules.presetLabel("week_prev"));
        assertEquals("Bulan ini", DepositMonitorRules.presetLabel("month"));
        assertEquals("Bulan lalu", DepositMonitorRules.presetLabel("last_month"));
        assertEquals("3 Bulan Terakhir", DepositMonitorRules.presetLabel("last_3m"));
        assertEquals("Sepanjang waktu", DepositMonitorRules.presetLabel("all"));
        assertEquals("Pilih tanggal", DepositMonitorRules.presetLabel("custom"));
        assertEquals("—", DepositMonitorRules.presetLabel("xxx"));
        assertEquals("—", DepositMonitorRules.presetLabel(null));

        assertEquals("Semua", DepositMonitorRules.statusFilterLabel("semua"));
        assertEquals("Bermasalah", DepositMonitorRules.statusFilterLabel("bermasalah"));
        assertEquals("Pas", DepositMonitorRules.statusFilterLabel("pas"));
        assertEquals("Kurang", DepositMonitorRules.statusFilterLabel("kurang"));
        assertEquals("Lebih", DepositMonitorRules.statusFilterLabel("lebih"));
        assertEquals("Berubah", DepositMonitorRules.statusFilterLabel("berubah"));
        assertEquals("Dobel", DepositMonitorRules.statusFilterLabel("dobel"));
        assertEquals("Semua", DepositMonitorRules.statusFilterLabel(null));

        for (String[] p : DepositMonitorRules.PRESETS) {
            assertEquals(p[1], DepositMonitorRules.presetLabel(p[0]));
        }
    }

    @Test
    public void defaultFilterAndPaging() {
        assertTrue(DepositMonitorRules.isDefaultFilter("month", "semua", null));
        assertTrue(DepositMonitorRules.isDefaultFilter("month", null, ""));
        assertFalse(DepositMonitorRules.isDefaultFilter("today", "semua", null));
        assertFalse(DepositMonitorRules.isDefaultFilter("month", "kurang", null));
        assertFalse(DepositMonitorRules.isDefaultFilter("month", "semua", "abc"));

        assertFalse(DepositMonitorRules.hasMore(1, 1));
        assertTrue(DepositMonitorRules.hasMore(1, 2));
        assertFalse(DepositMonitorRules.hasMore(3, 2));
    }

    @Test
    public void cacheKeyPrefersBranchUuidAndIsScopedToStaff() {
        assertEquals("last_br-1|st-1", DepositMonitorRules.cacheKey("br-1", "st-1", "tok"));
        assertNotEquals(DepositMonitorRules.cacheKey("br-1", "st-1", "tok"),
                DepositMonitorRules.cacheKey("br-1", "st-2", "tok"));
        assertEquals("last_" + Integer.toHexString("tok".hashCode()) + "|st-1",
                DepositMonitorRules.cacheKey("", "st-1", "tok"));
        assertEquals("last_0|", DepositMonitorRules.cacheKey(null, null, null));
    }

    @Test
    public void deniedCodesClearCache() {
        assertTrue(DepositMonitorRules.isDenied(401));
        assertTrue(DepositMonitorRules.isDenied(403));
        assertFalse(DepositMonitorRules.isDenied(404));
        assertFalse(DepositMonitorRules.isDenied(0));
    }

    @Test
    public void deviceProblemNoteAndTruncatedHeading() {
        assertNull(DepositMonitorRules.problemNote(0));
        assertEquals("2 bermasalah", DepositMonitorRules.problemNote(2));
        assertEquals("Per perangkat", DepositMonitorRules.byDeviceHeading(false));
        assertEquals("Per perangkat · dari 500 setoran terbaru", DepositMonitorRules.byDeviceHeading(true));
    }

    @Test
    public void errorMessages() {
        assertEquals("Gagal memuat setoran — periksa koneksi internet.", DepositMonitorRules.errorMessage(0, null));
        assertEquals("Monitor Setoran hanya untuk Admin.",
                DepositMonitorRules.errorMessage(403, "Monitor Setoran hanya untuk Admin."));
        assertEquals("Setoran tidak ditemukan.", DepositMonitorRules.errorMessage(404, "Setoran tidak ditemukan."));
        assertEquals("Fitur ini belum tersedia di server.", DepositMonitorRules.errorMessage(404, null));
        assertEquals("Ditolak server (kode 500).", DepositMonitorRules.errorMessage(500, null));
        assertEquals("Ditolak server (kode 500).", DepositMonitorRules.errorMessage(500, "  "));
    }

    @Test
    public void onlyEnvelopeOrValidationMessagesAreShown() {
        assertEquals("Setoran tidak ditemukan.",
                DepositMonitorRules.usableServerMessage(404, "Setoran tidak ditemukan.", true));
        assertNull(DepositMonitorRules.usableServerMessage(404, "The route api/admin/deposits could not be found.", false));
        assertNull(DepositMonitorRules.usableServerMessage(401, "Unauthenticated.", false));
        assertEquals("The per page field must not be greater than 50.",
                DepositMonitorRules.usableServerMessage(422, "The per page field must not be greater than 50.", false));
        assertNull(DepositMonitorRules.usableServerMessage(403, null, true));
    }

    @Test
    public void dateLabelsReadTheServerWallClock() {
        assertEquals("17 Nov 2026", DepositMonitorRules.dayLabel("2026-11-17"));
        assertEquals("2 Mei 2026", DepositMonitorRules.dayLabel("2026-05-02 10:00:00"));
        assertEquals("bukan tanggal", DepositMonitorRules.dayLabel("bukan tanggal"));
        assertEquals("", DepositMonitorRules.dayLabel(null));

        assertEquals("21 Nov 12:13", DepositMonitorRules.stampLabel("2026-11-21T12:13:05+07:00"));
        assertEquals("21 Nov 09:12", DepositMonitorRules.stampLabel("2026-11-21 09:12:44"));
        assertEquals("21 Nov", DepositMonitorRules.stampLabel("2026-11-21"));
        assertEquals("21 Nov 2026 12:13", DepositMonitorRules.stampLabelLong("2026-11-21T12:13:05+07:00"));
        assertEquals("", DepositMonitorRules.stampLabel(null));

        assertEquals("1 Nov – 30 Nov 2026", DepositMonitorRules.rangeLabel("2026-11-01", "2026-11-30"));
        assertEquals("28 Des 2025 – 3 Jan 2026", DepositMonitorRules.rangeLabel("2025-12-28", "2026-01-03"));
        assertEquals("29 Nov 2026", DepositMonitorRules.rangeLabel("2026-11-29", "2026-11-29"));
    }

    @Test
    public void detailTexts() {
        assertEquals("Tunai Rp2.216.001 · Lain-lain Rp120.000 · Pengeluaran staf -Rp1.377.000",
                DepositMonitorRules.pendingParts(2216001, 120000, 1377000));
        assertEquals("Tunai Rp5.000", DepositMonitorRules.pendingParts(5000, 0, 0));
        assertEquals("Pengeluaran staf -Rp30.000", DepositMonitorRules.pendingParts(0, 0, 30000));
        assertEquals("Tunai Rp0", DepositMonitorRules.pendingParts(0, 0, 0));

        assertEquals("4 pesanan TUNAI buatan FAIQ diantar perangkat lain (Rp48.000) — uangnya mungkin dipegang kurir lain.",
                DepositMonitorRules.handoffOut(4, 48000, "FAIQ"));
        assertEquals("9 pesanan TUNAI buatan perangkat lain diantar FAIQ (Rp117.000) — uangnya mungkin ikut disetor FAIQ.",
                DepositMonitorRules.handoffIn(9, 117000, "FAIQ"));
        assertNull(DepositMonitorRules.handoffOut(0, 0, "FAIQ"));
        assertNull(DepositMonitorRules.handoffIn(0, 0, "FAIQ"));
    }

    @Test
    public void serverGateMessagesAreShownAsIs() {
        // 403/429 dari amplop {ok:false,message} AdminDepositController: teks server apa adanya.
        String body403 = "Akun staf ini tidak terdaftar untuk login di perangkat ini.";
        assertEquals(body403, DepositMonitorRules.errorMessage(403,
                DepositMonitorRules.usableServerMessage(403, body403, true)));
        String body429 = "Terlalu banyak permintaan. Coba lagi sebentar.";
        assertEquals(body429, DepositMonitorRules.errorMessage(429,
                DepositMonitorRules.usableServerMessage(429, body429, true)));
        // 429 tanpa amplop (mis. throttle Laravel "Too Many Attempts.") tetap berbahasa Indonesia.
        assertEquals("Terlalu banyak permintaan. Coba lagi sebentar.", DepositMonitorRules.errorMessage(429,
                DepositMonitorRules.usableServerMessage(429, "Too Many Attempts.", false)));
        assertEquals("Ditolak server (kode 403).", DepositMonitorRules.errorMessage(403,
                DepositMonitorRules.usableServerMessage(403, "This action is unauthorized.", false)));
    }

    @Test
    public void emptyHistoryTextIsFilterAware() {
        assertEquals("Belum ada setoran pada periode ini.", DepositMonitorRules.emptyHistoryText(false, 0));
        assertEquals("Belum ada setoran pada periode ini.", DepositMonitorRules.emptyHistoryText(false, 5));
        assertEquals("Tidak ada setoran yang cocok dengan filter ini pada periode ini.",
                DepositMonitorRules.emptyHistoryText(true, 3));
        assertEquals("Tidak ada setoran yang cocok dengan filter ini.", DepositMonitorRules.emptyHistoryText(true, 0));
    }

    @Test
    public void informationalReasonsNeverShowAnAmount() {
        assertTrue(DepositMonitorRules.isInfoReason("diubah_sesudah"));
        assertTrue(DepositMonitorRules.isInfoReason("pengeluaran_diubah"));
        assertTrue(DepositMonitorRules.isInfoReason("batas_nol"));
        assertFalse(DepositMonitorRules.isInfoReason("selesai_sesudah"));
        assertFalse(DepositMonitorRules.isInfoReason("lainnya"));
        assertFalse(DepositMonitorRules.isInfoReason(null));

        assertFalse(DepositMonitorRules.showReasonAmount("diubah_sesudah", 0));
        assertFalse(DepositMonitorRules.showReasonAmount("pengeluaran_diubah", 5000));
        assertFalse(DepositMonitorRules.showReasonAmount("batas_nol", -2000));
        assertTrue(DepositMonitorRules.showReasonAmount("selesai_sesudah", 99000));
        assertTrue(DepositMonitorRules.showReasonAmount("pengeluaran_dihapus", 109000));
        assertFalse(DepositMonitorRules.showReasonAmount("lainnya", 0));
    }

    @Test
    public void reasonsBoxOnlyForRealDriftOrZeroClamp() {
        assertTrue(DepositMonitorRules.showReasonsBox(104000, new String[]{"selesai_sesudah"}));
        assertTrue(DepositMonitorRules.showReasonsBox(-500, new String[]{"diubah_sesudah", "lainnya"}));
        assertFalse(DepositMonitorRules.showReasonsBox(0, new String[]{"diubah_sesudah"}));
        assertFalse(DepositMonitorRules.showReasonsBox(0, new String[]{"pengeluaran_diubah", null}));
        assertTrue(DepositMonitorRules.showReasonsBox(0, new String[]{"pengeluaran_diubah", "batas_nol"}));
        assertFalse(DepositMonitorRules.showReasonsBox(0, null));
        assertFalse(DepositMonitorRules.showReasonsBox(0, new String[0]));
    }

    @Test
    public void reportCardGateAndTexts() {
        assertTrue(DepositMonitorRules.canShowReportCard(true, true, "6f0c-uuid"));
        assertFalse(DepositMonitorRules.canShowReportCard(false, true, "6f0c-uuid"));
        assertFalse(DepositMonitorRules.canShowReportCard(true, false, "6f0c-uuid"));
        assertFalse(DepositMonitorRules.canShowReportCard(true, true, null));
        assertFalse(DepositMonitorRules.canShowReportCard(true, true, "  "));

        assertEquals("🧮 Setoran 30 Okt – 28 Nov 2026", DepositMonitorRules.reportCardTitle("2026-10-30", "2026-11-28"));
        assertEquals("🧮 Setoran 22 Nov – 28 Nov 2026", DepositMonitorRules.reportCardTitle("2026-11-22", "2026-11-28"));
        assertEquals("🧮 Setoran 31 Agu – 28 Nov 2026", DepositMonitorRules.reportCardTitle("2026-08-31", "2026-11-28"));
        assertEquals("🧮 Setoran 2 Des 2025 – 1 Jan 2026", DepositMonitorRules.reportCardTitle("2025-12-02", "2026-01-01"));

        assertEquals("4 setoran · Seharusnya Rp1.912.000 · Disetor Rp2.405.000",
                DepositMonitorRules.deviceRowSub(4, 1912000, 2405000));
        assertEquals("Selisih sampai Rp1.000 dianggap Pas.", DepositMonitorRules.toleranceNote(1000));
        assertEquals("15 dari 17", DepositMonitorRules.problemOf(15, 17));
    }

    @Test
    public void rangeKeyAndDayValidation() {
        assertEquals("2026-10-30|2026-11-28", DepositMonitorRules.rangeKey("2026-10-30", "2026-11-28"));
        assertNull(DepositMonitorRules.rangeKey(null, "2026-11-28"));
        assertNull(DepositMonitorRules.rangeKey("2026-10-30", ""));
        assertNull(DepositMonitorRules.rangeKey("30/10/2026", "2026-11-28"));

        assertTrue(DepositMonitorRules.isDay("2026-11-28"));
        assertFalse(DepositMonitorRules.isDay("2026-11-28 23:59:59"));
        assertFalse(DepositMonitorRules.isDay("2026-13-01"));
        assertFalse(DepositMonitorRules.isDay("2026-1-01"));
        assertFalse(DepositMonitorRules.isDay("null"));
        assertFalse(DepositMonitorRules.isDay(null));
    }
}
