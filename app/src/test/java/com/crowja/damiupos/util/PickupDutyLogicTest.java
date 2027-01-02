package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.util.PickupNearbyLogic.Candidate;
import com.crowja.damiupos.util.PickupNearbyLogic.Hit;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class PickupDutyLogicTest {

    private static final double LAT = -7.5;
    private static final double LNG = 110.7;
    /** Meter ke utara per derajat lintang, dari rumus yang sama. */
    private static final double M_PER_DEG = PickupNearbyLogic.distanceM(LAT, LNG, LAT + 1, LNG);

    private static Candidate at(String uuid, double meters) {
        return new Candidate(uuid, 1, uuid, 3, LAT + meters / M_PER_DEG, LNG, PickupNearbyLogic.SRC_MINE, "", "");
    }

    private static PickupDutyStore.Pickup budi() {
        PickupDutyStore.Pickup p = new PickupDutyStore.Pickup();
        p.uuid = "b";
        p.name = "Pak Budi";
        p.galon = 3;
        p.distanceM = 80;
        return p;
    }

    // ---- /api/me

    @Test
    public void missingKeysMeanOffWithDefaults() {
        PickupDutyLogic.Rule r = PickupDutyLogic.parseRule(null, null, null);
        assertFalse(r.enabled);
        assertEquals(100, r.radiusM);
        assertEquals(30, r.cutPercent);
        // JSONObject.NULL bukan Boolean/Number/String
        assertFalse(PickupDutyLogic.parseRule(new Object(), new Object(), new Object()).enabled);
    }

    @Test
    public void rulesFromServerAreParsedAndClamped() {
        PickupDutyLogic.Rule r = PickupDutyLogic.parseRule(Boolean.TRUE, 250, 50);
        assertTrue(r.enabled);
        assertEquals(250, r.radiusM);
        assertEquals(50, r.cutPercent);
        assertTrue(PickupDutyLogic.parseRule(1, null, null).enabled);
        assertTrue(PickupDutyLogic.parseRule("1", null, null).enabled);
        assertFalse(PickupDutyLogic.parseRule(0, null, null).enabled);

        r = PickupDutyLogic.parseRule(true, 5000, 101);
        assertEquals(1000, r.radiusM);
        assertEquals(100, r.cutPercent);
        r = PickupDutyLogic.parseRule(true, "3", -5);
        assertEquals(10, r.radiusM);
        assertEquals(0, r.cutPercent);
        r = PickupDutyLogic.parseRule(true, "abc", Double.NaN);
        assertEquals(100, r.radiusM);
        assertEquals(30, r.cutPercent);
        assertEquals("0% sah, bukan bawaan", 0, PickupDutyLogic.parseRule(true, 100, 0).cutPercent);
    }

    // ---- jarak

    @Test
    public void withinListsAllInRadiusNearestFirst() {
        List<Candidate> c = Arrays.asList(at("jauh", 101), at("dua", 90), null, at("satu", 20), at("tiga", 99));
        List<Hit> hits = PickupDutyLogic.within(c, LAT, LNG, 100, 5);
        assertEquals(3, hits.size());
        assertEquals("satu", hits.get(0).cand.uuid);
        assertEquals("dua", hits.get(1).cand.uuid);
        assertEquals("tiga", hits.get(2).cand.uuid);
    }

    @Test
    public void withinAllowsMoreThan500MetersUnlikeTheDriveByAlert() {
        List<Candidate> c = Collections.singletonList(at("x", 800));
        assertEquals(1, PickupDutyLogic.within(c, LAT, LNG, 1000, 5).size());
        assertEquals(0, PickupDutyLogic.within(c, LAT, LNG, 700, 5).size());
    }

    @Test
    public void withinIsCappedAndNeedsACoordinate() {
        List<Candidate> c = new ArrayList<>();
        for (int i = 0; i < 8; i++) c.add(at("p" + i, 10 + i));
        List<Hit> hits = PickupDutyLogic.within(c, LAT, LNG, 100, PickupDutyLogic.MAX_PER_SALE);
        assertEquals(5, hits.size());
        assertEquals("p4", hits.get(4).cand.uuid);
        assertTrue(PickupDutyLogic.within(c, 0, 0, 1000, 5).isEmpty());
        assertTrue(PickupDutyLogic.within(null, LAT, LNG, 100, 5).isEmpty());
        assertTrue(PickupDutyLogic.within(Collections.singletonList(
                new Candidate("nol", 1, "x", 1, 0, 0, null, "", "")), LAT, LNG, 1000, 5).isEmpty());
    }

    // ---- poin

    @Test
    public void cutKeepsDecimals() {
        assertEquals(3, PickupDutyLogic.cutOf(10, 30), 0);
        assertEquals(7, PickupDutyLogic.leftOf(10, 30), 0);
        assertEquals(1.5, PickupDutyLogic.cutOf(5, 30), 0);
        assertEquals(3.5, PickupDutyLogic.leftOf(5, 30), 0);
        assertEquals(0.33, PickupDutyLogic.cutOf(1, 33), 0);
        assertEquals(0.67, PickupDutyLogic.leftOf(1, 33), 0);
        assertEquals(0, PickupDutyLogic.cutOf(0, 30), 0);
        assertEquals(0, PickupDutyLogic.cutOf(-2, 30), 0);
        assertEquals(10, PickupDutyLogic.cutOf(10, 150), 0);
    }

    @Test
    public void pointsAreWrittenTheIndonesianWay() {
        assertEquals("3", PickupDutyLogic.fmt(3));
        assertEquals("1,5", PickupDutyLogic.fmt(1.5));
        assertEquals("0,33", PickupDutyLogic.fmt(0.33));
        assertEquals("10", PickupDutyLogic.fmt(10));
        assertEquals("0", PickupDutyLogic.fmt(-0.001));
    }

    // ---- alasan

    @Test
    public void reasonNeedsTenToThreeHundredCharacters() {
        assertNotNull(PickupDutyLogic.reasonError(null));
        assertNotNull(PickupDutyLogic.reasonError("   penuh   "));
        assertNotNull("spasi bukan huruf", PickupDutyLogic.reasonError("a           b"));
        assertNull(PickupDutyLogic.reasonError("Kendaraan penuh"));
        assertNull(PickupDutyLogic.reasonError(new String(new char[300]).replace('\0', 'a')));
        assertNotNull(PickupDutyLogic.reasonError(new String(new char[301]).replace('\0', 'a')));
        for (String p : PickupDutyLogic.reasonPresets()) assertNull(p, PickupDutyLogic.reasonError(p));
    }

    // ---- teks

    @Test
    public void mainPopupSaysWhatWhereAndHowMuch() {
        assertEquals("📥 WAJIB AMBIL GALON KEMBALI (1/2)", PickupDutyLogic.title(1, 2));
        assertEquals("📥 WAJIB AMBIL GALON KEMBALI", PickupDutyLogic.title(1, 1));
        String b = PickupDutyLogic.body("Bu Ani", 10, 30, budi());
        assertTrue(b, b.contains("Pesanan Bu Ani (10 galon) sudah selesai."));
        assertTrue(b, b.contains("80 m dari sana"));
        assertTrue(b, b.contains("Pak Budi · 3 galon"));
        assertTrue(b, b.contains("Sekarang di: Antrean kamu"));
        assertTrue(b, b.contains("dipotong 30%: dari 10 jadi 7 (hilang 3 poin)."));
        assertTrue(PickupDutyLogic.body("Bu Ani", 5, 30, budi()).contains("dari 5 jadi 3,5 (hilang 1,5 poin)"));
    }

    @Test
    public void withoutACutNoTextMentionsPoints() {
        // 0% | pesanan 0 galon: keduanya tak memotong apa pun.
        for (int[] c : new int[][]{{10, 0}, {0, 30}, {0, 0}}) {
            for (String s : staffTexts(c[0], c[1])) {
                assertFalse(c[0] + " galon " + c[1] + "%: " + s, s.toLowerCase().matches("(?s).*(poin|potong|penalti|hilang|aman|%).*"));
            }
            assertEquals("Kirim alasan", PickupDutyLogic.refuseButton(c[0], c[1]));
            assertEquals("Alasan ini dikirim ke admin.", PickupDutyLogic.refuseBody("Bu Ani", c[0], c[1], budi()));
        }
        String b = PickupDutyLogic.body("Bu Ani", 10, 0, budi());
        assertTrue("tetap wajib: " + b, b.contains("HP ini wajib mengambilnya sekarang. Alasan tidak mengambil dikirim ke admin."));
        assertEquals("📥 Wajib diambil", PickupDutyLogic.promisedChip(PickupDutyLogic.cutOf(10, 0)));
        assertEquals("Galon kembali Pak Budi sudah tidak wajib kamu ambil.", PickupDutyLogic.noLongerDuty("Pak Budi", false));
        assertEquals("Pak Budi tidak bisa dipindah ke HP ini: Sudah diambil HP lain. Ini tidak jadi kewajiban kamu.",
                PickupDutyLogic.claimFailed("Pak Budi", "Sudah diambil HP lain", false));
        assertNotNull("alasan tetap wajib", PickupDutyLogic.reasonError(""));
    }

    @Test
    public void withACutEveryRelevantTextMentionsPoints() {
        for (String s : staffTexts(10, 30)) {
            if (s.startsWith("📥 WAJIB") || s.startsWith("📥 Wajib ambil") || s.startsWith("Kenapa")) continue;
            assertTrue(s, s.toLowerCase().contains("poin"));
        }
    }

    @Test
    public void takingItLaterIsNotOffered() {
        List<String> all = new ArrayList<>(staffTexts(10, 30));
        all.addAll(staffTexts(10, 0));
        all.addAll(Arrays.asList(PickupDutyLogic.BTN_TAKE_NOW, PickupDutyLogic.BTN_IN_RIT, PickupDutyLogic.BTN_REFUSE,
                PickupDutyLogic.savedOffline("Pak Budi"), PickupDutyLogic.alsoWaiting("Pak Budi")));
        for (String s : all) assertFalse(s, s.toLowerCase().contains("nanti") || s.contains("23.59"));
        assertTrue(PickupDutyLogic.body("Bu Ani", 10, 30, budi()).contains("HP ini wajib mengambilnya sekarang. Kalau tidak diambil, poin"));
        assertTrue("Gagal hanya ada di kartu yang dijalankan", PickupDutyLogic.notHome(true, false)
                .contains("Pilih Ambil sekarang lalu Batal, jalankan ▶ kartunya, lalu di menu ⋮"));
        assertTrue("tombolnya lain bila sudah di rit", PickupDutyLogic.notHome(true, true).contains("Pilih Lanjut, lalu"));
    }

    @Test
    public void takingItWithoutASignalIsSavedAndNeverMentionsPoints() {
        String s = PickupDutyLogic.savedOffline("Pak Budi");
        assertTrue(s, s.contains("Jawabanmu disimpan") && s.contains("Pak Budi"));
        assertFalse(s, s.toLowerCase().contains("poin"));
        assertTrue("sesudah tengah malam kartunya tak dipindah lagi", s.contains("hari ini juga"));
        assertTrue(PickupDutyLogic.savedOffline("").contains("Pelanggan"));
    }

    @Test
    public void aPickupAlreadyInTheRitIsTakenInThatRitNotRightNow() {
        PickupDutyStore.Pickup p = budi();
        p.inRit = true;
        String b = PickupDutyLogic.body("Bu Ani", 10, 30, p);
        assertTrue(b, b.contains("HP ini wajib mengambilnya di rit ini. Kalau tidak diambil, poin"));
        assertFalse(b, b.contains("sekarang."));
    }

    @Test
    public void aLateAnswerOnlyPromisesSafePointsWhenTheyAreSafe() {
        for (PickupDutyStore.Why w : PickupDutyStore.Why.values()) {
            String s = PickupDutyLogic.droppedText(w, "Pak Budi", "Sudah diambil HP lain", true);
            boolean safe = w == PickupDutyStore.Why.REFUSED || w == PickupDutyStore.Why.GONE;
            assertEquals(s, safe, s.toLowerCase().contains("poin aman"));
            assertEquals(safe, PickupDutyLogic.droppedTitle(w).contains("tidak jadi wajib"));
            assertFalse(s, PickupDutyLogic.droppedText(w, "Pak Budi", "", false).toLowerCase().matches("(?s).*(poin|potong|aman).*"));
        }
        assertTrue(PickupDutyLogic.droppedText(PickupDutyStore.Why.LATE, "Pak Budi", "", true).contains("bisa dipotong"));
    }

    /** Semua teks pop-up, konfirmasi, chip, dan kabar yang bergantung pada potongan, seperti dipakai layarnya. */
    private static List<String> staffTexts(int galon, int percent) {
        boolean cuts = PickupDutyLogic.cutOf(galon, percent) > 0;
        List<Hit> hits = Collections.singletonList(new Hit(at("A", 20), 20));
        return Arrays.asList(
                PickupDutyLogic.title(1, 2),
                PickupDutyLogic.body("Bu Ani", galon, percent, budi()),
                PickupDutyLogic.notHome(cuts, false),
                PickupDutyLogic.notHome(cuts, true),
                PickupDutyLogic.refuseTitle(budi()),
                PickupDutyLogic.refuseBody("Bu Ani", galon, percent, budi()),
                PickupDutyLogic.refuseButton(galon, percent),
                PickupDutyLogic.confirmLine(hits, galon, percent),
                PickupDutyLogic.saleChip(hits),
                PickupDutyLogic.promisedChip(PickupDutyLogic.cutOf(galon, percent)),
                PickupDutyLogic.claimFailed("Pak Budi", null, cuts),
                PickupDutyLogic.noLongerDuty("Pak Budi", cuts));
    }

    @Test
    public void aPopUpShownEarlierFollowsALoweredPercentButNeverARaisedOne() {
        PickupDutyStore.Pickup old = budi();
        old.percent = 30;
        PickupDutyStore.Pickup free = budi();
        free.percent = 0;
        PickupDutyLogic.capPercent(Arrays.asList(old, free), 50);
        assertEquals(30, old.percent);
        assertEquals(0, free.percent);
        PickupDutyLogic.capPercent(Arrays.asList(old, free), 0);
        assertEquals(0, old.percent);
    }

    @Test
    public void sourceLineTellsThatItWillBeMoved() {
        PickupDutyStore.Pickup p = budi();
        p.source = PickupNearbyLogic.SRC_OPEN;
        assertEquals("Pesanan Terbuka, akan dipindah ke HP ini", PickupDutyLogic.sourceLine(p));
        p.source = PickupNearbyLogic.SRC_OTHER;
        p.holder = "HP ZAKY";
        assertEquals("Antrean HP ZAKY, akan dipindah ke HP ini", PickupDutyLogic.sourceLine(p));
        p.holder = null;
        assertEquals("Antrean HP lain, akan dipindah ke HP ini", PickupDutyLogic.sourceLine(p));
    }

    @Test
    public void refusalExplainsTheCut() {
        assertEquals("Kenapa galon kembali Pak Budi tidak diambil?", PickupDutyLogic.refuseTitle(budi()));
        String b = PickupDutyLogic.refuseBody("Bu Ani", 10, 30, budi());
        assertTrue(b, b.startsWith("POIN DIPOTONG 3. Poin pesanan Bu Ani jadi 7 dari 10 (30%), karena galon kembali "
                + "Pak Budi yang jaraknya 80 m tidak diambil."));
        assertEquals("Kirim alasan, poin dipotong", PickupDutyLogic.refuseButton(10, 30));
    }

    @Test
    public void chipsAndConfirmLine() {
        assertEquals("📥 Wajib ambil: Pak Budi · 80 m", PickupDutyLogic.saleChip("Pak Budi", 80));
        assertEquals("📥 Wajib diambil · 1,5 poin", PickupDutyLogic.promisedChip(1.5));
        assertEquals("", PickupDutyLogic.confirmLine(Collections.<Hit>emptyList(), 10, 30));
        List<Hit> hits = PickupDutyLogic.within(Arrays.asList(at("A", 20), at("B", 80)), LAT, LNG, 100, 5);
        assertEquals("Sesudah ini wajib ambil galon kembali: A, 20 m; B, 80 m. "
                + "Kalau tidak diambil, poin pesanan ini dipotong 30%.", PickupDutyLogic.confirmLine(hits, 10, 30));
        assertEquals("Sesudah ini wajib ambil galon kembali: A, 20 m; B, 80 m.", PickupDutyLogic.confirmLine(hits, 10, 0));
    }

    @Test
    public void failedClaimKeepsTheServerMessage() {
        assertEquals("Pak Budi tidak bisa dipindah ke HP ini: Sudah diambil HP lain. "
                + "Ini tidak jadi kewajiban kamu dan poin aman.", PickupDutyLogic.claimFailed("Pak Budi", "Sudah diambil HP lain", true));
        assertTrue(PickupDutyLogic.claimFailed(" ", null, true).startsWith("Pelanggan tidak bisa dipindah ke HP ini: sudah tidak tersedia."));
    }

    // ---- hari, kotak keluar, notifikasi

    @Test
    public void dayIsTheLocalCalendarDay() {
        assertEquals("2027-01-03", PickupDutyLogic.dayOf("2027-01-03 23:59:59"));
        assertEquals("2027-01-03", PickupDutyLogic.dayOf("2027-01-03 14:20:00.123000"));
        assertEquals("", PickupDutyLogic.dayOf(""));
        assertEquals("", PickupDutyLogic.dayOf("rusak"));
    }

    @Test
    public void onlyRetryableAnswersStayInTheOutbox() {
        assertEquals(PickupDutyLogic.SEND_OK, PickupDutyLogic.verdict(200, null));
        assertEquals(PickupDutyLogic.SEND_STOP, PickupDutyLogic.verdict(0, null));
        assertEquals(PickupDutyLogic.SEND_STOP, PickupDutyLogic.verdict(429, ""));
        assertEquals(PickupDutyLogic.SEND_STOP, PickupDutyLogic.verdict(401, ""));
        assertEquals(PickupDutyLogic.SEND_KEEP, PickupDutyLogic.verdict(503, "<html>"));
        assertEquals(PickupDutyLogic.SEND_KEEP,
                PickupDutyLogic.verdict(409, "{\"ok\":false,\"code\":\"sale_not_synced\"}"));
        assertEquals(PickupDutyLogic.SEND_DROP, PickupDutyLogic.verdict(409, "{\"ok\":false}"));
        assertEquals(PickupDutyLogic.SEND_DROP, PickupDutyLogic.verdict(409, null));
        assertEquals(PickupDutyLogic.SEND_DROP, PickupDutyLogic.verdict(422, "{}"));
        assertEquals(PickupDutyLogic.SEND_DROP, PickupDutyLogic.verdict(404, ""));
    }

    @Test
    public void notificationIdIsPerSaleAndClearOfFixedIds() {
        int a = PickupDutyLogic.notifId("sale-a");
        assertEquals(a, PickupDutyLogic.notifId("sale-a"));
        assertNotEquals(a, PickupDutyLogic.notifId("sale-b"));
        assertTrue(a >= 0x50000000);
        assertTrue(PickupDutyLogic.notifId(null) > 0);
    }

    @Test
    public void onlyLocalDashboardPathsAreOpened() {
        assertEquals("/reports/galon-kembali-wajib?highlight=7",
                PickupDutyLogic.safePath(" /reports/galon-kembali-wajib?highlight=7 "));
        assertEquals("", PickupDutyLogic.safePath("https://contoh.com/x"));
        assertEquals("", PickupDutyLogic.safePath("//contoh.com/x"));
        assertEquals("", PickupDutyLogic.safePath("/\\contoh.com"));
        assertEquals("", PickupDutyLogic.safePath(null));
    }

    // ---- pop-up: kapan, apa, dan hasil "ambil"

    @Test
    public void nearbyReplyIsParsed() {
        PickupDutyLogic.Nearby n = PickupDutyLogic.parseNearby("{\"ok\":true,\"enabled\":true,\"percent\":40,\"radius_m\":150,"
                + "\"sale\":{\"name\":\"Bu Ani\",\"galon\":10,\"cut\":4,\"left\":6},\"pickups\":["
                + "{\"uuid\":\"p1\",\"name\":\"Pak Budi\",\"galon\":3,\"distance_m\":79.6,\"source\":\"other\",\"holder\":\"HP RAFI\",\"in_rit\":false},"
                + "{\"uuid\":\"p2\",\"name\":\"Bu Siti\",\"galon\":1,\"distance_m\":5,\"source\":\"mine\",\"holder\":null,\"in_rit\":true},"
                + "{\"uuid\":\"\",\"name\":\"tanpa uuid\"}]}");
        assertTrue(n.enabled);
        assertEquals(40, n.percent);
        assertEquals(150, n.radiusM);
        assertEquals("Bu Ani", n.saleName);
        assertEquals(10, n.saleGalon);
        assertEquals(2, n.pickups.size());
        assertEquals("p1", n.pickups.get(0).uuid);
        assertEquals(80, n.pickups.get(0).distanceM);
        assertEquals("HP RAFI", n.pickups.get(0).holder);
        assertFalse(n.pickups.get(0).inRit);
        assertEquals("", n.pickups.get(1).holder);
        assertTrue(n.pickups.get(1).inRit);
    }

    @Test
    public void nearbyReplyWithRuleOffOrUnknownSale() {
        PickupDutyLogic.Nearby off = PickupDutyLogic.parseNearby("{\"ok\":true,\"enabled\":false,\"pickups\":[]}");
        assertFalse(off.enabled);
        assertTrue(off.pickups.isEmpty());
        PickupDutyLogic.Nearby n = PickupDutyLogic.parseNearby(
                "{\"ok\":true,\"enabled\":true,\"percent\":30,\"radius_m\":100,\"sale\":null,\"pickups\":[]}");
        assertEquals("", n.saleName);
        assertEquals("tak diketahui, pakai catatan HP", -1, n.saleGalon);
        n = PickupDutyLogic.parseNearby("{\"ok\":true,\"enabled\":true,\"percent\":0,\"radius_m\":100,"
                + "\"sale\":{\"name\":\"Bu Ani\",\"galon\":0,\"cut\":0,\"left\":0},\"pickups\":[]}");
        assertEquals("0% dari server sah, bukan bawaan", 0, n.percent);
        assertEquals("0 galon itu jawaban, bukan tak diketahui", 0, n.saleGalon);
    }

    @Test
    public void unknownReplyCountsAsOffline() {
        for (String bad : new String[]{"", "<html>", "{\"ok\":false}", "{\"enabled\":true}"}) {
            try {
                PickupDutyLogic.parseNearby(bad);
                org.junit.Assert.fail(bad);
            } catch (RuntimeException expected) {
                // pemanggil memakai daftar lokal
            }
        }
    }

    /** Dikoreksi 10 → 15 di pintu: pop-up jalan sebelum sinkron, jadi server masih menjawab 10. */
    @Test
    public void quantityCorrectedAtTheDoorBeatsTheServersOldOne() {
        int galon = PickupDutyLogic.saleGalon(15, 10, 15);
        assertEquals(15, galon);
        assertEquals(4.5, PickupDutyLogic.cutOf(galon, 30), 0);
        assertEquals("server masih 0 galon", 15, PickupDutyLogic.saleGalon(15, 0, 15));
        assertEquals("dikoreksi jadi 0: tanpa potongan", 0, PickupDutyLogic.saleGalon(0, 10, 0));
        assertEquals("sudah terkirim: koreksi di web yang berlaku", 8, PickupDutyLogic.saleGalon(-1, 8, 15));
        assertEquals(0, PickupDutyLogic.saleGalon(-1, 0, 15));
        assertEquals("server tak tahu / luring", 15, PickupDutyLogic.saleGalon(-1, -1, 15));
    }

    /** Pesanannya sudah 0 poin karena terlambat: server menjawab cut 0 → pop-up tak boleh menyebut potongan. */
    @Test
    public void noCutIsAnnouncedWhenTheServerSaysNothingIsLeftToCut() {
        PickupDutyLogic.Nearby n = PickupDutyLogic.parseNearby("{\"enabled\":true,\"percent\":30,\"radius_m\":100,"
                + "\"sale\":{\"name\":\"Bu Ani\",\"galon\":10,\"cut\":0,\"left\":0},\"pickups\":[]}");
        assertEquals(0, PickupDutyLogic.shownPercent(n, -1));
        assertEquals("belum terkirim: server menilai baris lama", 30, PickupDutyLogic.shownPercent(n, 10));
        n.saleCut = 3;
        assertEquals(30, PickupDutyLogic.shownPercent(n, -1));
        n.saleCut = -1;
        assertEquals("server tak menyebutnya", 30, PickupDutyLogic.shownPercent(n, -1));
    }

    private static PickupDutyStore.Reply notSynced() {
        return new PickupDutyStore.Reply(409, "{\"code\":\"sale_not_synced\"}", "", "");
    }

    @Test
    public void claimSyncsAndRetriesOnceWhenTheSaleIsNotOnTheServer() {
        List<String> steps = new ArrayList<>();
        PickupDutyStore.Reply r = PickupDutyLogic.claim(() -> {
            steps.add("ambil");
            return steps.size() == 1 ? notSynced() : new PickupDutyStore.Reply(200, "", "janji", "");
        }, () -> steps.add("sinkron"), 5_000L);
        assertEquals(Arrays.asList("ambil", "sinkron", "ambil"), steps);
        assertEquals(PickupDutyLogic.Take.OURS, PickupDutyLogic.takeOutcome(r));

        steps.clear();
        r = PickupDutyLogic.claim(() -> {
            steps.add("ambil");
            return new PickupDutyStore.Reply(200, "", "gugur", "Sudah diambil HP lain.");
        }, () -> steps.add("sinkron"), 5_000L);
        assertEquals("dijawab → tak ada sinkron", Arrays.asList("ambil"), steps);
        assertEquals("Sudah diambil HP lain.", r.message);
    }

    @Test(timeout = 5_000)
    public void claimNeverLocksThePopUpLongerThanItsLimit() throws Exception {
        CountDownLatch network = new CountDownLatch(1);
        PickupDutyStore.Reply r = PickupDutyLogic.claim(() -> {
            await(network);
            return new PickupDutyStore.Reply(200, "", "janji", "");
        }, () -> { }, 100L);
        assertEquals("balasan telat dibuang", PickupDutyLogic.Take.UNSENT, PickupDutyLogic.takeOutcome(r));
        network.countDown();

        // Tertahan di sinkron: sesudah dilepas, "ambil" yang basi tak boleh menyusul jawaban kurir yang baru.
        CountDownLatch sync = new CountDownLatch(1);
        AtomicInteger sent = new AtomicInteger();
        AtomicReference<Thread> worker = new AtomicReference<>();
        r = PickupDutyLogic.claim(() -> {
            worker.set(Thread.currentThread());
            sent.incrementAndGet();
            return notSynced();
        }, () -> await(sync), 100L);
        assertEquals(PickupDutyLogic.Take.UNSENT, PickupDutyLogic.takeOutcome(r));
        sync.countDown();
        while (worker.get() == null) Thread.sleep(5L);
        worker.get().join();
        assertEquals(1, sent.get());
    }

    @Test
    public void claimThatCrashesCountsAsNotSent() {
        PickupDutyStore.Reply r = PickupDutyLogic.claim(() -> {
            throw new IllegalStateException("rusak");
        }, () -> { }, 5_000L);
        assertEquals(PickupDutyLogic.Take.UNSENT, PickupDutyLogic.takeOutcome(r));
    }

    private static void await(CountDownLatch l) {
        try {
            l.await();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    public void takeOutcomeDecidesWhoHoldsThePickup() {
        assertEquals(PickupDutyLogic.Take.OURS, PickupDutyLogic.takeOutcome(new PickupDutyStore.Reply(200, "", "janji", "")));
        assertEquals(PickupDutyLogic.Take.LOST, PickupDutyLogic.takeOutcome(new PickupDutyStore.Reply(200, "", "gugur", "x")));
        assertEquals(PickupDutyLogic.Take.FREE, PickupDutyLogic.takeOutcome(new PickupDutyStore.Reply(200, "", "diabaikan", "")));
        assertEquals(PickupDutyLogic.Take.FREE, PickupDutyLogic.takeOutcome(new PickupDutyStore.Reply(200, "", "diambil", "")));
        assertEquals(PickupDutyLogic.Take.FREE, PickupDutyLogic.takeOutcome(new PickupDutyStore.Reply(422, "{}", "", "")));
        assertEquals(PickupDutyLogic.Take.UNSENT, PickupDutyLogic.takeOutcome(new PickupDutyStore.Reply(0, "", "", "")));
        assertEquals(PickupDutyLogic.Take.UNSENT, PickupDutyLogic.takeOutcome(new PickupDutyStore.Reply(503, "", "", "")));
        assertEquals(PickupDutyLogic.Take.UNSENT, PickupDutyLogic.takeOutcome(
                new PickupDutyStore.Reply(409, "{\"ok\":false,\"code\":\"sale_not_synced\"}", "", "")));
    }

    @Test
    public void offlineCheckWaitsUnlessAPopUpIsAlreadyUp() {
        PickupDutyStore.Pending p = new PickupDutyStore.Pending();
        assertTrue(PickupDutyLogic.due(p, null, 1000));
        assertFalse(PickupDutyLogic.due(p, 2000L, 1000));
        assertTrue(PickupDutyLogic.due(p, 2000L, 2000));
        p.shown.add(budi());
        assertTrue(PickupDutyLogic.due(p, 2000L, 1000));
    }

    @Test
    public void progressOnlyForASaleFinishedJustNow() {
        long at = Ts.millis("2027-01-03 14:20:00");
        assertTrue(PickupDutyLogic.justFinished("2027-01-03 14:20:00", at + 5_000));
        assertFalse(PickupDutyLogic.justFinished("2027-01-03 14:20:00", at + 60_000));
        assertFalse(PickupDutyLogic.justFinished("2027-01-03 14:20:00", at - 1_000));
        assertFalse(PickupDutyLogic.justFinished("", at));
    }

    @Test
    public void pickupQueuedAfterTheSaleIsNotADuty() {
        assertTrue(PickupDutyLogic.queuedBefore("2027-01-03 14:19:59", "2027-01-03 14:20:00"));
        assertFalse(PickupDutyLogic.queuedBefore("2027-01-03 14:20:01", "2027-01-03 14:20:00"));
        assertTrue("tanpa stempel antre tetap ditanyakan", PickupDutyLogic.queuedBefore(null, "2027-01-03 14:20:00"));
    }

    @Test
    public void localHitBecomesAQuestion() {
        PickupDutyStore.Pickup p = PickupDutyLogic.toPickup(new Hit(at("b", 80), 79.6), true);
        assertEquals("b", p.uuid);
        assertEquals(1, p.localId);
        assertEquals(3, p.galon);
        assertEquals(80, p.distanceM);
        assertTrue(p.inRit);
    }

    @Test
    public void saleChipCountsTheRest() {
        assertEquals("", PickupDutyLogic.saleChip(Collections.<Hit>emptyList()));
        assertEquals("📥 Wajib ambil: b · 80 m", PickupDutyLogic.saleChip(Arrays.asList(new Hit(at("b", 80), 80))));
        assertEquals("📥 Wajib ambil: b · 80 m (+1)",
                PickupDutyLogic.saleChip(Arrays.asList(new Hit(at("b", 80), 80), new Hit(at("c", 90), 90))));
    }
}
