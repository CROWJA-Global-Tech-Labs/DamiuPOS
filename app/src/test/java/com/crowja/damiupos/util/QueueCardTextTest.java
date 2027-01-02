package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class QueueCardTextTest {

    private static final long MIN = 60000L;

    @Test
    public void tanpaKeadaanKhusus_tanpaLabel() {
        assertTrue(QueueCardText.labels(new QueueCardText.Facts()).isEmpty());
    }

    @Test
    public void laranganAntarSelaluPalingDepan() {
        QueueCardText.Facts f = new QueueCardText.Facts();
        f.late = true;
        f.due = "Batas 10:00";
        f.priority = "pelanggan hajatan";
        f.notBefore = "Senin, 04/01 08:00";
        List<QueueCardText.Label> l = QueueCardText.labels(f);
        assertEquals("Jangan diantar sebelum Senin, 04/01 08:00", l.get(0).text);
        assertEquals("Terlambat", l.get(1).text);
        assertEquals("Batas 10:00", l.get(2).text);
        assertEquals("Prioritas: pelanggan hajatan", l.get(3).text);
    }

    @Test
    public void keteranganKosongTidakMenyisakanTitikDua() {
        QueueCardText.Facts f = new QueueCardText.Facts();
        f.issue = " ";
        f.priority = "";
        List<QueueCardText.Label> l = QueueCardText.labels(f);
        assertEquals("Pelanggan bermasalah", l.get(0).text);
        assertEquals("Prioritas", l.get(1).text);
    }

    @Test
    public void fotoTidakDisebutDuaKali() {
        QueueCardText.Facts f = new QueueCardText.Facts();
        f.destPhotoMissing = true;
        f.noPhoto = true;
        assertEquals(1, QueueCardText.labels(f).size());
    }

    @Test
    public void lamaMenunggu() {
        assertEquals("Baru masuk", QueueCardText.waiting(20000L));
        assertEquals("Menunggu 45 mnt", QueueCardText.waiting(45 * MIN));
        assertEquals("Menunggu 2 jam", QueueCardText.waiting(120 * MIN));
        assertEquals("Menunggu 1 jam 20 mnt", QueueCardText.waiting(80 * MIN));
        assertEquals("Menunggu 1 hari 3 jam", QueueCardText.waiting((1440 + 185) * MIN));
        assertEquals("Dimulai 30 mnt lagi", QueueCardText.waiting(-30 * MIN));
    }

    @Test
    public void tombolKomplain() {
        assertEquals("", QueueCardText.complaintButton(0, false));
        assertEquals("Komplain (2)", QueueCardText.complaintButton(2, false));
        assertEquals("Tampilkan semua", QueueCardText.complaintButton(0, true));
    }
}
