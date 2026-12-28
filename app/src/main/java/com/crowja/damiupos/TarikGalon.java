package com.crowja.damiupos;

import android.app.Activity;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.text.InputType;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.crowja.damiupos.db.CustomerDao;
import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.TransactionDao;
import com.crowja.damiupos.db.UserDao;
import com.crowja.damiupos.model.Customer;
import com.crowja.damiupos.model.Transaction;
import com.crowja.damiupos.sync.SyncEngine;
import com.crowja.damiupos.sync.SyncScheduler;
import com.crowja.damiupos.util.PickupLocationLogic;

/**
 * "Tarik Galon & Hapus Pelanggan": menarik galon depot yang masih beredar di pelanggan, dengan
 * opsi SEKALIAN menghapus pelanggannya — dipakai untuk pelanggan yang sudah dianggap tidak aktif
 * lagi (mis. selesai Daftar Kunjungan Urgent tanpa hasil, atau Pelanggan Promosi yang tak kunjung
 * konversi): satu tindakan menutup urusan botol YANG BEREDAR sekaligus membersihkan rosternya,
 * tanpa perlu berpindah ke Detail Pelanggan untuk menghapus terpisah.
 *
 * <p>Dicatat sebagai transaksi KEMBALI: stok fisik depot bertambah dan "Galon Dipinjam" pelanggan
 * berkurang. Jumlah default = galon yang sedang dipinjam, dibaca lewat
 * {@link CustomerDao#getByIdMerged(long)} supaya saldonya GABUNGAN lintas perangkat — pada salinan
 * hasil sinkron yang tak membawa transaksi lokal, saldo lokal selalu 0 dan kolomnya akan selalu
 * terisi 0.
 *
 * <p><b>Pembukuan promo tetap dijaga, dan itu sebabnya penarikan bisa jadi DUA baris.</b> Sisa
 * galon promosi (diberikan − sudah ditarik) punya arti sendiri: ia membatasi tawaran tarik-ulang
 * lintas perangkat dan dipakai metrik konversi Pelanggan Promosi. Maka saat menarik, jumlahnya
 * dipecah otomatis:
 * <ul>
 *   <li>sebanyak-banyaknya sisa promo dicatat bermarker {@link #MARKER_PROMO};</li>
 *   <li>selebihnya bermarker {@link #MARKER} biasa.</li>
 * </ul>
 * Kalau salah satu bagian nol, hanya satu baris yang dibuat. Menggabungkan semuanya ke satu marker
 * akan merusak salah satu buku: pakai marker promo untuk semua → "sudah ditarik" bisa melebihi yang
 * pernah diberikan; pakai marker biasa untuk semua → botol promosi terlihat masih beredar selamanya.
 *
 * <p>Menarik LEBIH banyak dari yang tercatat tidak diblokir, hanya dikonfirmasi: pencatatan
 * pinjam-kembali di lapangan memang bisa tertinggal, dan memblokirnya akan memaksa staf
 * membatalkan penarikan yang sebenarnya sah.
 *
 * <p><b>Menghapus pelanggan: admin selalu, MARKETING hanya di layar tertentu.</b> Dasarnya tetap
 * {@code User.canDeleteCustomer()} (gerbang "Hapus" di Detail Pelanggan), ditambah izin per-layar
 * untuk marketing — sejauh ini "Pelanggan Promosi", karena kohor itu memang hasil kerjanya sendiri.
 * Aturan lengkap & alasannya ada di {@link #canDelete}. Staf lapangan lain tetap bisa menarik galon
 * tanpa opsi hapus. Checkbox-nya default TAK TERCENTANG: menghapus pelanggan itu ireversibel (menghapus
 * seluruh riwayat transaksi lokalnya juga — sama seperti peringatan di Detail Pelanggan), jadi
 * harus dipilih sengaja, bukan kebiasaan default.
 *
 * <p><b>Urutan sinkron-lalu-hapus itu WAJIB, bukan sekadar rapi.</b> Skema lokal customers→
 * transactions punya {@code ON DELETE CASCADE}: menghapus baris pelanggan menghapus SELURUH baris
 * transaksinya di perangkat ini juga, TERMASUK transaksi KEMBALI yang baru saja disimpan di atas.
 * Kalau pelanggan dihapus sebelum transaksi itu sempat terkirim, "galon ditarik"-nya lenyap dari
 * server sama sekali — depot terlihat menerima botol yang sebenarnya tidak pernah tercatat. Maka
 * saat checkbox dicentang, dilakukan sinkron BLOKING dulu (bukan sekadar memicu {@link
 * SyncScheduler#syncNow}) dan penghapusan hanya jalan kalau sinkron itu berhasil; kalau gagal
 * (offline/gagal jaringan), galonnya tetap tercatat tapi pelanggan TIDAK dihapus — staf tinggal
 * mengulang penghapusan lewat Detail Pelanggan begitu sinyal kembali. "Berhasil" berarti juga tak ada
 * lagi transaksi pelanggan itu yang belum diterima server, lihat {@link #hasUnsentTrx}.
 */
public final class TarikGalon {

    /** Marker penarikan umum. */
    public static final String MARKER = "[TARIK GALON]";

    /** Marker penarikan yang membebani jatah PROMOSI. Nilainya HARUS tetap sama dengan yang dibaca
     *  TransactionDao.getPromoPulledGalon dan SyncController — mengubahnya membuat seluruh riwayat
     *  penarikan promo lama tak terhitung lagi. */
    public static final String MARKER_PROMO = TransactionDao.PROMO_PULL_MARKER;

    private TarikGalon() {}

    /** Judul menu yang mencerminkan kemampuan user saat ini — admin melihat opsi hapus di judulnya
     *  sejak dari menu, non-admin (yang tak akan pernah melihat checkbox-nya) tidak dijanjikan hal
     *  yang tak bisa mereka lakukan. */
    public static String menuLabel(Activity act) {
        return menuLabel(act, false);
    }

    /**
     * @param marketingMayDelete layar ini mengizinkan MARKETING ikut menghapus (lihat
     *                           {@link #canDelete}). Layar lain memanggil versi tanpa argumen.
     */
    public static String menuLabel(Activity act, boolean marketingMayDelete) {
        return canDelete(act, marketingMayDelete) ? "📥 Tarik Galon & Hapus Pelanggan" : "📥 Tarik Galon";
    }

    /**
     * Boleh menghapus pelanggan sekalian? Admin selalu boleh (cermin {@code User.canDeleteCustomer()}).
     *
     * <p>MARKETING boleh HANYA di layar yang menyerahkannya secara eksplisit — sejauh ini "Pelanggan
     * Promosi". Kohor itu memang hasil kerja marketing sendiri: galon gratis yang ia bagikan dan
     * pelanggan yang tak pernah konversi. Menariknya kembali lalu membersihkan barisnya adalah satu
     * tindakan, dan memaksa marketing menunggu admin untuk langkah kedua meninggalkan pelanggan
     * hantu di daftar semua orang.
     *
     * <p>SENGAJA tidak berlaku menyeluruh: di layar lain (mis. Daftar Kunjungan) marketing tetap
     * hanya menarik galon. Ini juga membuat aturannya menyimpang dari web, yang masih admin-only —
     * penghapusan dari HP tersinkron sebagai tombstone tanpa membawa peran, jadi gerbangnya memang
     * hanya ada di sisi HP.
     */
    private static boolean canDelete(Activity act, boolean marketingMayDelete) {
        return UserDao.isCurrentUserAdmin(act)
                || (marketingMayDelete && UserDao.isCurrentUserMarketing(act));
    }

    /** Muat saldo + sisa promo pelanggan di background lalu tampilkan dialog penarikan. */
    public static void show(Activity act, long customerId, Runnable onSaved) {
        show(act, customerId, false, onSaved);
    }

    /** @param marketingMayDelete lihat {@link #menuLabel(Activity, boolean)}. */
    public static void show(Activity act, long customerId, boolean marketingMayDelete, Runnable onSaved) {
        DatabaseHelper dbh = DatabaseHelper.getInstance(act);
        TransactionDao tdao = new TransactionDao(dbh);
        CustomerDao cdao = new CustomerDao(dbh);
        new Thread(() -> {
            Customer cust = cdao.getByIdMerged(customerId);
            // Kedua sisi WAJIB lintas perangkat: akuisisi promo dicatat di HP marketing dan
            // penarikannya bisa dari perangkat lain — hitungan lokal saja membuat sisa promo salah.
            int promo = cdao.mergedPromoGalon(customerId);
            int pulled = cdao.mergedPromoPulledGalon(customerId);
            boolean canDelete = canDelete(act, marketingMayDelete);
            act.runOnUiThread(() -> {
                if (act.isFinishing() || act.isDestroyed()) return;
                render(act, tdao, cdao, cust, Math.max(0, promo - pulled), canDelete, onSaved);
            });
        }).start();
    }

    private static void render(Activity act, TransactionDao tdao, CustomerDao cdao, Customer cust,
                               int promoRemaining, boolean canDelete, Runnable onSaved) {
        if (cust == null) {
            Toast.makeText(act, "Pelanggan tidak ditemukan", Toast.LENGTH_SHORT).show();
            return;
        }
        final int saldo = Math.max(0, cust.getSaldoGalon());

        StringBuilder msg = new StringBuilder();
        msg.append("Pelanggan: ").append(cust.getName() != null ? cust.getName() : "-").append('\n');
        msg.append("💧 Galon dipinjam tercatat: ").append(saldo).append(" galon\n");
        if (promoRemaining > 0) {
            msg.append("🎁 Di antaranya galon promosi: ").append(promoRemaining).append(" galon\n");
        }
        msg.append('\n');
        msg.append("Galon yang ditarik dicatat sebagai Galon Kembali: stok depot bertambah dan "
                + "galon dipinjam pelanggan berkurang.");
        if (promoRemaining > 0) {
            msg.append(" Bagian yang termasuk jatah promosi dicatat terpisah otomatis — tak perlu "
                    + "dipilih sendiri.");
        }
        if (saldo == 0) {
            msg.append("\n\n⚠️ Menurut catatan, pelanggan ini tidak sedang meminjam galon. "
                    + "Kalau tetap ada galon yang ditarik, isi jumlahnya sendiri.");
        }

        final EditText etQty = new EditText(act);
        etQty.setInputType(InputType.TYPE_CLASS_NUMBER);
        etQty.setHint("Jumlah galon ditarik");
        etQty.setText(String.valueOf(saldo));                 // default = yang sedang dipinjam
        etQty.setSelection(etQty.getText().length());

        LinearLayout wrap = new LinearLayout(act);
        wrap.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * act.getResources().getDisplayMetrics().density);
        wrap.setPadding(pad, 0, pad, 0);
        wrap.addView(etQty, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        // 💰 Admin menetapkan komisi per galon untuk yang menyelesaikan (diingat untuk berikutnya).
        final EditText etKomisi = com.crowja.damiupos.util.GalonCommission.operatorIsAdmin(act) ? com.crowja.damiupos.util.GalonCommission.newInput(act) : null;
        if (etKomisi != null) {
            TextView kl = new TextView(act);
            kl.setText("Komisi per galon (Rp) — dibayar ke staf yang menyelesaikan");
            kl.setTextSize(12);
            wrap.addView(kl, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            wrap.addView(etKomisi, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }

        // Checkbox hapus HANYA untuk admin — staf lain tak pernah melihatnya sama sekali, bukan
        // sekadar dinonaktifkan (menyembunyikan lebih jujur daripada menunjukkan opsi yang ditolak).
        final CheckBox cbDelete = canDelete ? new CheckBox(act) : null;
        if (cbDelete != null) {
            cbDelete.setText("Sekaligus hapus pelanggan ini setelah galon ditarik");
            cbDelete.setChecked(false);   // default AMAN: hapus itu ireversibel, harus dipilih sengaja
            TextView warn = new TextView(act);
            warn.setText("Menghapus pelanggan juga menghapus seluruh riwayat transaksinya di "
                    + "perangkat ini (sama seperti hapus dari Detail Pelanggan) dan tidak bisa "
                    + "dibatalkan.");
            warn.setTextSize(11);
            warn.setTextColor(0xFF9E9E9E);
            wrap.addView(cbDelete, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            wrap.addView(warn, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }

        AlertDialog dialog = new AlertDialog.Builder(act)
                .setTitle(canDelete ? "📥 Tarik Galon & Hapus Pelanggan" : "📥 Tarik Galon")
                .setMessage(msg)
                .setView(wrap)
                .setPositiveButton("YA, TARIK GALON", null)   // di-override agar tak auto-dismiss saat invalid
                .setNegativeButton("Batal", null)
                .create();
        // Label tombol mengikuti centang, supaya jelas di titik tekan apa yang akan terjadi.
        if (cbDelete != null) {
            cbDelete.setOnCheckedChangeListener((btn, checked) -> {
                android.widget.Button pos = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
                if (pos != null) pos.setText(checked ? "TARIK & HAPUS PELANGGAN" : "YA, TARIK GALON");
            });
        }
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    int qty;
                    try {
                        qty = Integer.parseInt(etQty.getText().toString().trim());
                    } catch (Exception e) {
                        etQty.setError("Angka tidak valid");
                        return;
                    }
                    boolean deleteAfter = cbDelete != null && cbDelete.isChecked();
                    final Double komisi = etKomisi != null ? com.crowja.damiupos.util.GalonCommission.parse(etKomisi) : null;
                    if (komisi != null) com.crowja.damiupos.util.GalonCommission.remember(act, komisi);
                    // 0 galon hanya masuk akal kalau sekalian menghapus pelanggan — kalau tidak,
                    // tak ada yang terjadi sama sekali dan itu memang harus diblokir.
                    if (qty < 1 && !deleteAfter) { etQty.setError("Minimal 1 galon"); return; }
                    if (qty < 0) { etQty.setError("Angka tidak valid"); return; }
                    // Lebih-tarik hanya DIKONFIRMASI, tidak diblokir — lihat alasannya di docblock.
                    if (saldo > 0 && qty > saldo) {
                        new AlertDialog.Builder(act)
                                .setTitle("Lebih dari yang tercatat")
                                .setMessage("Tercatat cuma " + saldo + " galon dipinjam, tapi kamu menarik "
                                        + qty + ". Saldo pelanggan bisa jadi minus. Lanjutkan?")
                                .setPositiveButton("Lanjutkan", (d2, w2) -> {
                                    dialog.dismiss();
                                    confirmThenSave(act, tdao, cdao, cust, qty, promoRemaining, deleteAfter, komisi, onSaved);
                                })
                                .setNegativeButton("Batal", null)
                                .show();
                        return;
                    }
                    dialog.dismiss();
                    confirmThenSave(act, tdao, cdao, cust, qty, promoRemaining, deleteAfter, komisi, onSaved);
                }));
        dialog.show();
    }

    /** Gerbang konfirmasi KEDUA khusus saat penghapusan diminta — menggabungkan dua tindakan
     *  (tarik + hapus) dalam satu klik pantas dijaga ekstra, meski checkbox-nya sendiri sudah
     *  eksplisit dicentang. Cermin nada peringatan confirmDelete() di Detail Pelanggan. */
    private static void confirmThenSave(Activity act, TransactionDao tdao, CustomerDao cdao, Customer cust,
                                        int qty, int promoRemaining, boolean deleteAfter, Double komisi, Runnable onSaved) {
        if (!deleteAfter) {
            save(act, tdao, cdao, cust, qty, promoRemaining, false, komisi, onSaved);
            return;
        }
        new AlertDialog.Builder(act)
                .setTitle("Konfirmasi Hapus")
                .setMessage("Setelah " + qty + " galon ditarik, \""
                        + (cust.getName() != null ? cust.getName() : "pelanggan ini")
                        + "\" akan DIHAPUS PERMANEN beserta riwayat transaksinya. Yakin?")
                .setPositiveButton("YA, HAPUS", (d, w) ->
                        save(act, tdao, cdao, cust, qty, promoRemaining, true, komisi, onSaved))
                .setNegativeButton("Batal", null)
                .show();
    }

    /**
     * Simpan KEMBALI (created_by_name distempel DAO; KEMBALI tak pernah diantrikan), lalu — bila
     * diminta — hapus pelanggannya SETELAH transaksi itu berhasil disinkron. Semuanya di background
     * thread: penyisipan lokal, sinkron jaringan (kalau deleteAfter), dan penghapusan.
     *
     * Dipecah dua baris bila penarikan melampaui sisa promo — alasan lengkapnya di docblock kelas.
     */
    private static void save(Activity act, TransactionDao tdao, CustomerDao cdao, Customer cust, int qty,
                             int promoRemaining, boolean deleteAfter, Double komisi, Runnable onSaved) {
        new Thread(() -> {
            int promoPart = Math.max(0, Math.min(qty, promoRemaining));
            int plainPart = qty - promoPart;
            int written = write(tdao, cust, qty, promoRemaining, null, komisi);

            // qty 0 memang tak menulis transaksi apa pun — sah selama sekalian menghapus
            // pelanggan (satu-satunya alasan UI mengizinkan 0 lolos validasi di atas).
            if (written <= 0 && !(qty == 0 && deleteAfter)) {
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    Toast.makeText(act, "Gagal menyimpan penarikan galon", Toast.LENGTH_SHORT).show();
                });
                return;
            }

            String who = cust.getName() != null ? cust.getName() : "pelanggan";
            String pullMsg = written <= 0
                    ? "Tidak ada galon ditarik dari " + who
                    : (promoPart > 0 && plainPart > 0
                        ? "📥 " + written + " galon ditarik dari " + who
                          + " (" + promoPart + " promosi + " + plainPart + " biasa)"
                        : "📥 " + written + " galon ditarik dari " + who);

            if (!deleteAfter) {
                SyncScheduler.syncNow(act.getApplicationContext());
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    Toast.makeText(act, pullMsg, Toast.LENGTH_LONG).show();
                    if (onSaved != null) onSaved.run();
                });
                return;
            }

            // WAJIB sinkron BLOKING dulu (bukan syncNow yang cuma menjadwalkan) — lihat penjelasan
            // ON DELETE CASCADE di docblock kelas. Penghapusan hanya jalan kalau ini benar berhasil.
            SyncEngine.Result res;
            try {
                res = new SyncEngine(act.getApplicationContext()).sync();
            } catch (Exception e) {
                res = null;
            }
            boolean synced = res != null && res.ok;

            if (!synced) {
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    Toast.makeText(act, pullMsg + ". Pelanggan BELUM dihapus — perangkat sedang "
                            + "offline atau sinkron gagal. Coba hapus lagi dari Detail Pelanggan "
                            + "setelah tersambung internet.", Toast.LENGTH_LONG).show();
                    if (onSaved != null) onSaved.run();   // galon-nya tetap masuk daftar terbaru
                });
                return;
            }

            if (hasUnsentTrx(act, cust.getId())) {
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    if (onSaved != null) onSaved.run();
                    // Diarahkan ke Tarik Galon, bukan Detail Pelanggan: hanya di sini transaksi yang
                    // belum terkirim diperiksa dulu. Dialog, karena Toast panjang terpotong 2 baris.
                    new AlertDialog.Builder(act)
                            .setTitle("Pelanggan belum dihapus")
                            .setMessage(pullMsg + ".\n\nMasih ada transaksi pelanggan ini yang belum "
                                    + "diterima server. Kalau dihapus sekarang, catatannya hilang. Coba "
                                    + "lagi nanti lewat Tarik Galon: isi 0 galon dan centang hapus pelanggan.")
                            .setPositiveButton("OK", null)
                            .show();
                });
                return;
            }

            cdao.delete(cust.getId());
            SyncScheduler.syncNow(act.getApplicationContext());   // dorong tombstone penghapusan segera
            act.runOnUiThread(() -> {
                if (act.isFinishing() || act.isDestroyed()) return;
                Toast.makeText(act, pullMsg + ". " + who + " dihapus.", Toast.LENGTH_LONG).show();
                if (onSaved != null) onSaved.run();
            });
        }).start();
    }

    /**
     * Masih ada transaksi pelanggan ini yang belum diterima server? {@code Result.ok} saja tak cukup:
     * baris yang dijawab "error" oleh server tetap synced=0 tanpa menggagalkan sinkronnya, dan
     * menghapus pelanggan akan ikut melenyapkan baris itu (ON DELETE CASCADE).
     */
    private static boolean hasUnsentTrx(Context ctx, long customerId) {
        SQLiteDatabase db = DatabaseHelper.getInstance(ctx).getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT 1 FROM " + DatabaseHelper.TABLE_TRANSACTIONS
                        + " WHERE " + DatabaseHelper.COL_CUSTOMER_ID + "=? AND "
                        + DatabaseHelper.COL_SYNCED + "=0 LIMIT 1",
                new String[]{String.valueOf(customerId)})) {
            return c.moveToFirst();
        }
    }

    /**
     * Tulis penarikan {@code qty} galon untuk satu pelanggan (dipecah promo/biasa seperti dialog
     * tunggal) → jumlah galon yang benar-benar tercatat. Dipakai juga oleh tarik massal Daftar
     * Kunjungan. Jalankan di background thread.
     */
    static int write(TransactionDao tdao, Customer cust, int qty, int promoRemaining) {
        return write(tdao, cust, qty, promoRemaining, null);
    }

    /**
     * @param assignedDevice null = langsung tercatat (galon sudah di tangan). Terisi = tugas "AMBIL GALON"
     *                       di antrean perangkat itu (boleh perangkat ini sendiri) — {@link TransactionDao#insert}
     *                       mengantrikan KEMBALI yang ditugaskan sebagai PENDING.
     */
    static int write(TransactionDao tdao, Customer cust, int qty, int promoRemaining, String assignedDevice) {
        return write(tdao, cust, qty, promoRemaining, assignedDevice, null);
    }

    /** @param komisi komisi per galon pilihan ADMIN (null = staf biasa; server mengisi dari Pengaturan Gaji). */
    static int write(TransactionDao tdao, Customer cust, int qty, int promoRemaining, String assignedDevice, Double komisi) {
        int promoPart = Math.max(0, Math.min(qty, promoRemaining));
        int plainPart = qty - promoPart;
        // Satu penarikan = satu transaksi DB: kalau baris kedua gagal, baris pertama ikut dibatalkan,
        // supaya staf yang mengulang tak mencatat bagian promosinya dua kali.
        SQLiteDatabase db = DatabaseHelper.getInstance(DamiuApplication.get()).getWritableDatabase();
        db.beginTransaction();
        try {
            if (promoPart > 0 && !insert(tdao, cust, promoPart,
                    MARKER_PROMO + " " + promoPart + " galon ditarik dari pelanggan promosi", assignedDevice, komisi)) {
                return 0;
            }
            if (plainPart > 0 && !insert(tdao, cust, plainPart,
                    MARKER + " " + plainPart + " galon ditarik dari pelanggan", assignedDevice, komisi)) {
                return 0;
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return promoPart + plainPart;
    }

    private static boolean insert(TransactionDao tdao, Customer cust, int qty, String note) {
        return insert(tdao, cust, qty, note, null, null);
    }

    private static boolean insert(TransactionDao tdao, Customer cust, int qty, String note, String assignedDevice, Double komisi) {
        Transaction k = new Transaction();
        if (PickupLocationLogic.isCourierPickup(assignedDevice)) {
            k.setAssignedDeviceUuid(assignedDevice.trim());
            // Dijemput kurir → titik jemput = lokasi utama pelanggan. Belum punya lokasi: tetap disimpan seperti dulu.
            Customer.Location loc = PickupLocationLogic.defaultLocation(cust.getLocations());
            if (loc != null) {
                k.setDeliveryDestName(loc.name);
                k.setDeliveryDestLat(loc.lat);
                k.setDeliveryDestLng(loc.lng);
            }
        }
        k.setCustomerId(cust.getId());
        k.setType(Transaction.TYPE_KEMBALI);
        k.setJumlahGalon(qty);
        k.setTotalHarga(0);
        k.setCatatan(note);
        if (komisi != null) k.setGalonCommission(komisi);
        return tdao.insert(k) > 0;
    }
}
