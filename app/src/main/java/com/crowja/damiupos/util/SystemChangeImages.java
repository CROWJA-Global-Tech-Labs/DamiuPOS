package com.crowja.damiupos.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncSettings;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Gambar dan berkas catatan "Perubahan Sistem". Isi sebuah id tidak pernah berubah di server, jadi cache berkasnya
 * dipakai selamanya (cacheDir, dibersihkan Android bila penuh).
 */
public final class SystemChangeImages {

    private static final LruCache<String, Bitmap> MEM = new LruCache<String, Bitmap>(24 * 1024) {
        @Override protected int sizeOf(String key, Bitmap b) { return Math.max(1, b.getByteCount() / 1024); }
    };
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private SystemChangeImages() {}

    /** Berkas di cache, diunduh dulu bila belum ada. Jalankan di thread latar. */
    public static File fetch(Context ctx, SyncSettings cfg, String staffUuid, long id, boolean small, String ext) throws Exception {
        File dir = new File(ctx.getCacheDir(), "perubahan");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        File out = new File(dir, id + (small ? "_kecil" : "") + ext);
        if (out.length() > 0) return out;
        File tmp = File.createTempFile("unduh", null, dir);
        try {
            new SyncApi(cfg).systemChangeFile(id, small, staffUuid, tmp);
            if (!tmp.renameTo(out) && out.length() == 0) throw new java.io.IOException("Gagal menyimpan berkas.");
        } finally {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
        return out;
    }

    /** Muat ke {@code iv}; {@code mime} jenis berkas aslinya (gambar kecil selalu JPEG), {@code maxWidth} piksel. {@code onFail} dipanggil di UI thread bila gagal. */
    public static void into(Context ctx, SyncSettings cfg, String staffUuid, long id, boolean small, String mime, int maxWidth,
                            ImageView iv, Runnable onFail) {
        final String key = id + (small ? "s" : "b") + maxWidth;
        iv.setTag(key);
        Bitmap hit = MEM.get(key);
        if (hit != null) {
            iv.setImageBitmap(hit);
            return;
        }
        final Context app = ctx.getApplicationContext();
        POOL.execute(() -> {
            Bitmap bm = null;
            try {
                String path = fetch(app, cfg, staffUuid, id, small, small ? ".jpg" : SystemChangeText.extension(mime)).getPath();
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(path, o);
                o.inJustDecodeBounds = false;
                o.inSampleSize = 1;
                while (o.outWidth / (o.inSampleSize * 2) >= maxWidth) o.inSampleSize *= 2;
                bm = BitmapFactory.decodeFile(path, o);
                if (bm != null) MEM.put(key, bm);
            } catch (Exception | OutOfMemoryError ignored) {
                // pemanggil menampilkan gantinya
            }
            final Bitmap out = bm;
            MAIN.post(() -> {
                if (!key.equals(iv.getTag())) return;
                if (out != null) iv.setImageBitmap(out);
                else if (onFail != null) onFail.run();
            });
        });
    }
}
