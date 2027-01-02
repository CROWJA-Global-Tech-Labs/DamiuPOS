package com.crowja.damiupos.util;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Daftar pesan depot yang belum dibaca: tidak saling menimpa, dan hanya yang sudah dibaca yang hilang. */
public class DepotNoticesTest {

    private static final long T = at(2026, Calendar.DECEMBER, 14, 8, 12);
    private static final long MIN = 60_000L;

    private static long at(int y, int month, int d, int h, int m) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, month, d, h, m);
        return c.getTimeInMillis();
    }

    private static List<String> titles(String json, long now) {
        List<String> out = new ArrayList<>();
        for (DepotNotices.Notice n : DepotNotices.active(json, now)) out.add(n.title);
        return out;
    }

    private static String titlesOf(String json, long now) {
        return String.join(",", titles(json, now));
    }

    @Test
    public void duaPesanDalamSatuMenitDuaDuanyaTersimpan_terbaruDulu() {
        String j = DepotNotices.add("", "Jangan dibawa", "Turunkan galonnya", T);
        j = DepotNotices.add(j, "Muatan pertama", "Siapkan 12 galon", T + 1000);
        assertEquals("Muatan pertama,Jangan dibawa", titlesOf(j, T + MIN));
        DepotNotices.Notice last = DepotNotices.active(j, T + MIN).get(1);
        assertEquals("Turunkan galonnya", last.body);
        assertEquals(T, last.at);
    }

    @Test
    public void persisSamaTidakDigandakan_jamnyaIkutYangTerakhir() {
        String j = DepotNotices.add("", "A", "isi", T);
        j = DepotNotices.add(j, "B", "isi", T + MIN);
        j = DepotNotices.add(j, "A", "isi", T + 2 * MIN);
        assertEquals("A,B", titlesOf(j, T + 3 * MIN));
        assertEquals(T + 2 * MIN, DepotNotices.active(j, T + 3 * MIN).get(0).at);
        // Judul sama, isi beda = pesan lain.
        assertEquals("A,A,B", titlesOf(DepotNotices.add(j, "A", "isi lain", T + 3 * MIN), T + 3 * MIN));
    }

    @Test
    public void palingBanyakSepuluh_yangLamaDibuang() {
        String j = "";
        for (int i = 1; i <= 13; i++) j = DepotNotices.add(j, "P" + i, "", T + i);
        List<String> t = titles(j, T + MIN);
        assertEquals(DepotNotices.MAX, t.size());
        assertEquals("P13", t.get(0));
        assertEquals("P4", t.get(9));
    }

    @Test
    public void lewatSehariTidakTampil() {
        String j = DepotNotices.add("", "Kemarin", "", T);
        assertEquals("Kemarin", titlesOf(j, T + DepotNotices.KEEP_MS - 1));
        assertEquals("", titlesOf(j, T + DepotNotices.KEEP_MS));
        // Ikut terbuang dari simpanan saat ada perubahan berikutnya.
        assertEquals("Baru", titlesOf(DepotNotices.add(j, "Baru", "", T + DepotNotices.KEEP_MS), T));
    }

    @Test
    public void jamHpMundur_pesanTetapAda() {
        String j = DepotNotices.add("", "A", "", T);
        j = DepotNotices.add(j, "B", "", T - 60 * MIN);
        assertEquals("B,A", titlesOf(j, T - 30 * MIN));
    }

    @Test
    public void okHanyaMenghapusYangTadiTampil() {
        String j = DepotNotices.add("", "A", "a", T);
        j = DepotNotices.add(j, "B", "b", T);
        List<DepotNotices.Notice> shown = DepotNotices.active(j, T);
        j = DepotNotices.add(j, "C", "c", T + 1);   // datang sesudah dialognya tampil
        assertEquals("C", titlesOf(DepotNotices.remove(j, shown, T + 2), T + 2));
        assertEquals("C,A", titlesOf(DepotNotices.remove(j, Collections.singletonList(shown.get(0)), T + 2), T + 2));
        // Sudah dihapus di layar lain: tak apa-apa.
        assertEquals("", titlesOf(DepotNotices.remove("", shown, T + 2), T + 2));
    }

    @Test
    public void jsonKosongAtauRusakJadiDaftarKosong() {
        for (String bad : new String[]{null, "", "null", "{}", "[", "[1,null,\"x\"]", "[{\"title\":\"A\",\"at\":\"x\"}]"}) {
            assertTrue(String.valueOf(bad), DepotNotices.active(bad, T).isEmpty());
            assertEquals("B", titlesOf(DepotNotices.add(bad, "B", null, T), T));
        }
        assertEquals("", DepotNotices.active("[{\"title\":null,\"at\":" + T + "}]", T).get(0).body);
    }

    @Test
    public void tandaKutipBarisBaruDanEmojiUtuh() {
        DepotNotices.Notice n = DepotNotices.active(DepotNotices.add("", "⏰ \"Bu Sari\"", "baris 1\nbaris 2 \\ <b>", T), T).get(0);
        assertEquals("⏰ \"Bu Sari\"", n.title);
        assertEquals("baris 1\nbaris 2 \\ <b>", n.body);
    }

    @Test
    public void pesanTanpaIsiApaPunTidakDisimpan() {
        assertEquals("", titlesOf(DepotNotices.add("", " ", null, T), T));
    }

    @Test
    public void slotLamaDipindahkan_kecualiTawaranPesanan() {
        String j = DepotNotices.migrate("", "Muatan pertama", "Siapkan 12 galon", T);
        assertEquals("Siapkan 12 galon", DepotNotices.active(j, T).get(0).body);
        // APK lama menyimpan colekan tawaran sebagai pesan biasa; tawarannya sudah punya dialog sendiri.
        assertEquals("Muatan pertama", titlesOf(DepotNotices.migrate(j, "⏰ Bisa antar sebelum 13:00?", "…", T), T));
        assertEquals("Muatan pertama", titlesOf(DepotNotices.migrate(j, "🙋 Tawaran pesanan — Bu Sari", "…", T), T));
    }

    @Test
    public void jamDanBarisBawahKartu() {
        assertEquals("08:12", DepotNotices.when(T, T + MIN));
        assertEquals("kemarin 21:40", DepotNotices.when(at(2026, Calendar.DECEMBER, 31, 21, 40), at(2027, Calendar.JANUARY, 1, 6, 0)));
        DepotNotices.Notice n = DepotNotices.active(DepotNotices.add("", "A", "", T), T).get(0);
        assertEquals("📩 Diterima 08:12", DepotNotices.footer(n, 1, false, T));
        assertEquals("📩 Diterima 08:12 · +1 pesan lagi", DepotNotices.footer(n, 2, false, T));
        assertEquals("📩 Diterima 08:12 · +2 pesan lagi · ketuk untuk baca lengkap", DepotNotices.footer(n, 3, true, T));
    }

    @Test
    public void pengingatMasalah_hanyaYangTerbaru_danTidakMenggeserPesanDepot() {
        String j = DepotNotices.add("", "⏰ Diambil kantor", "Jangan dibawa", T);
        for (int i = 1; i <= 12; i++) {
            j = DepotNotices.add(j, "🚨 " + i + DepotNotices.ISSUE_REMINDER_TITLE, "isi " + i, T + i);
        }
        assertEquals("⏰ Diambil kantor,🚨 12 Masalah belum dibaca", titlesOf(j, T + MIN));
        // Semuanya sudah dibaca: pengingatnya ikut hilang, pesan depot tetap.
        assertEquals("⏰ Diambil kantor", titlesOf(DepotNotices.removeIf(j, DepotNotices::isIssueReminder, T + MIN), T + MIN));
        // Daftar penuh pesan depot: pengingat yang mengalah.
        for (int i = 1; i <= 9; i++) j = DepotNotices.add(j, "P" + i, "", T + 20 + i);
        assertEquals(DepotNotices.MAX, titles(j, T + MIN).size());
        assertTrue(titles(j, T + MIN).contains("⏰ Diambil kantor"));
    }

    @Test
    public void pesanRitPertama_hanyaYangTerakhir_danHilangSesudahRitJalan() {
        String j = DepotNotices.add("", "Jangan dibawa", "", T);
        j = DepotNotices.add(j, "Muatan pertama: 7 pesanan, 24 galon", "Siapkan", T + 1);
        j = DepotNotices.add(j, "Sudah 08.15, rit 1 belum jalan", "Tekan Jalankan", T + 2);
        assertEquals("Sudah 08.15, rit 1 belum jalan,Jangan dibawa", String.join(",", titles(j, T + MIN)));
        assertEquals("Jangan dibawa", titlesOf(DepotNotices.removeIf(j, DepotNotices::isFirstLoad, T + MIN), T + MIN));
    }
}
