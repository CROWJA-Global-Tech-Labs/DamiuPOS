package com.crowja.damiupos.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Aturan UANG DI PINTU saat order diselesaikan — murni (tanpa Android), diuji di JVM. Cermin
 * {@code App\Support\DeliveryFinalize} di web; ubah keduanya bersamaan.
 *
 * <p>Saldo cashback & saldo komisi adalah cara BAYAR, bukan diskon: total_harga tetap utuh, tapi
 * bagian yang sudah dibayar dari saldo TIDAK ditagih lagi. Jadi uang yang diterima kurir dibandingkan
 * dengan {@link #saleDue} (total − saldo terpakai), bukan total_harga — kalau tidak, order
 * "Total Rp10.000, dipotong cashback Rp6.000" yang dibayar Rp4.000 tercatat kasbon Rp6.000
 * (kasus Pak Agus, 5 Des 2026).</p>
 */
public final class DoorSettlement {

    private DoorSettlement() {
    }

    private static final Pattern SALDO_KOMISI = Pattern.compile("\\[SALDO KOMISI Rp ([0-9.]+)\\]");

    /** Penjualan yang masih ditagih di pintu: total − saldo cashback − saldo komisi, ≥ 0. */
    public static double saleDue(double total, double cashbackUsed, double saldoKomisiUsed) {
        return round2(Math.max(0, fin(total) - Math.max(0, fin(cashbackUsed)) - Math.max(0, fin(saldoKomisiUsed))));
    }

    /**
     * Saldo komisi yang membayar order ini, dari penanda "[SALDO KOMISI Rp 12.000]" — pencairannya tak
     * bertaut transaksi, jadi penanda inilah satu-satunya jejaknya (sama dengan doorAmounts di server).
     */
    public static double saldoKomisiUsed(String catatan) {
        if (catatan == null || !catatan.contains("[SALDO KOMISI")) return 0;
        Matcher m = SALDO_KOMISI.matcher(catatan);
        if (!m.find()) return 0;
        try {
            return Double.parseDouble(m.group(1).replace(".", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Nama saldo yang membayar di muka, untuk teks popup ("saldo cashback" / "saldo komisi"). */
    public static String prepaidLabel(double cashbackUsed, double saldoKomisiUsed) {
        boolean cb = Math.round(cashbackUsed) > 0;
        boolean sk = Math.round(saldoKomisiUsed) > 0;
        if (cb && sk) return "saldo cashback + komisi";
        return sk ? "saldo komisi" : "saldo cashback";
    }

    /** Hasil pembagian uang yang diterima di pintu. */
    public static final class Result {
        /** Penjualan yang ditagih (total − saldo terpakai). */
        public final double saleDue;
        /** Tagihan di pintu: saleDue + hutang lama yang ditagih di pintu ini. */
        public final double expected;
        /** Hutang BARU transaksi ini (selisih penjualan yang belum dibayar). */
        public final double owed;
        /** Kelebihan uang yang melunasi hutang lama (dibatasi hutang lama sebenarnya). */
        public final double toOldDebt;
        /** Diterima kurang dari tagihan pintu → tulis penanda [BAYAR SEBAGIAN]/[CASH BON]. */
        public final boolean shortPaid;
        /** Tak ada uang sama sekali padahal ada yang ditagih → metode bayar jadi HUTANG. */
        public final boolean forceHutang;

        Result(double saleDue, double expected, double owed, double toOldDebt, boolean shortPaid, boolean forceHutang) {
            this.saleDue = saleDue;
            this.expected = expected;
            this.owed = owed;
            this.toOldDebt = toOldDebt;
            this.shortPaid = shortPaid;
            this.forceHutang = forceHutang;
        }
    }

    /**
     * Bagi uang yang diterima: penjualan HARI INI (saleDue) dilunasi lebih dulu, kelebihannya menutup
     * hutang lama s/d {@code oldDebtCap}; sisanya kembalian (tak dicatat).
     *
     * @param saleDue        {@link #saleDue} order ini
     * @param doorPrior      hutang lama yang DITAGIH di pintu ini (leg checkout bukan pintu tagih → 0)
     * @param oldDebtCap     hutang lama sebenarnya (batas pelunasan sukarela)
     * @param received       uang diterima; null = jalur lama tanpa nominal
     * @param explicitHutang jalur lama: metode bayar HUTANG → seluruh saleDue jadi hutang
     */
    public static Result settle(double saleDue, double doorPrior, double oldDebtCap, Double received,
                                boolean explicitHutang) {
        double due = round2(Math.max(0, fin(saleDue)));
        double expected = round2(due + Math.max(0, fin(doorPrior)));
        if (received == null) {
            return new Result(due, expected, explicitHutang ? due : 0, 0, false, false);
        }
        double r = Math.max(0, fin(received));
        double toSale = Math.min(r, due);
        double owed = Math.max(0, round2(due - toSale));
        double toOld = Math.min(round2(Math.max(0, r - toSale)), Math.max(0, fin(oldDebtCap)));
        return new Result(due, expected, owed, toOld, r < expected, r <= 0 && owed > 0);
    }

    /** Hasil lengkap koreksi Selesai satu order: pembagian uang + metode bayar & catatan akhirnya. */
    public static final class Outcome {
        public final Result pay;
        /** Metode bayar yang disimpan (dipaksa HUTANG bila {@link Result#forceHutang}). */
        public final String payment;
        /** Catatan akhir — sudah ditambah penanda [CASH BON]/[BAYAR SEBAGIAN] bila perlu. */
        public final String note;

        Outcome(Result pay, String payment, String note) {
            this.pay = pay;
            this.payment = payment;
            this.note = note;
        }
    }

    /**
     * Keputusan uang {@code TransactionDao.applyDeliveryAdjustment} tanpa DB, supaya kasus Pak Agus bisa
     * diuji ujung ke ujung (hutang, penanda, metode bayar). Saldo komisi dibaca dari penanda catatan.
     *
     * @param total         total_harga efektif (sesudah koreksi item)
     * @param cashbackUsed  Σ baris 'usage' cashback transaksi ini
     * @param payment       metode bayar pilihan operator
     * @param cashBonReason alasan Cash Bon (boleh null)
     */
    public static Outcome settleOrder(double total, double cashbackUsed, String catatan, double doorPrior,
                                      double oldDebtCap, Double received, String payment, String cashBonReason) {
        double due = saleDue(total, cashbackUsed, saldoKomisiUsed(catatan));
        Result pay = settle(due, doorPrior, oldDebtCap, received, "HUTANG".equals(payment));
        String pm = pay.forceHutang ? "HUTANG" : payment;
        String note = catatan != null ? catatan : "";
        if (received != null) {
            // Laporan uang yang BARU menggantikan yang lama (cermin stripPaymentMarkers di web): server membaca
            // ulang [BAYAR SEBAGIAN Rp X] saat transaksi diedit, jadi angka basi = kasbon basi.
            note = stripPaymentMarkers(note);
            // Penanda ditulis bila yang diterima KURANG dari tagihan di pintu (termasuk hutang lama). Cash Bon
            // hanya bila penjualan INI masih terutang: order yang lunas oleh saldo bukan Cash Bon.
            if (pay.shortPaid) {
                if (received > 0) {
                    note = (note.isEmpty() ? "" : note + "\n") + PARTIAL_PAYMENT_MARKER
                            + DeliveryNavLogic.rupiah(received).substring(3) + "]";
                } else if (pay.owed > 0) {
                    String reason = cashBonReason != null ? cashBonReason.trim() : "";
                    note = (note.isEmpty() ? "" : note + "\n") + CASH_BON_MARKER + (reason.isEmpty() ? "" : " " + reason);
                }
            }
        }
        return new Outcome(pay, pm, note);
    }

    private static final Pattern CASH_BON_LINE = Pattern.compile("\\n?[ \\t]*\\[CASH BON\\][^\\n]*");
    private static final Pattern PARTIAL_LINE = Pattern.compile("\\n?[ \\t]*\\[BAYAR SEBAGIAN Rp [0-9.]+\\]");

    /** Buang penanda Cash Bon (berikut alasannya, satu baris) & bayar sebagian — sama dengan web. */
    static String stripPaymentMarkers(String note) {
        if (note == null) return "";
        String out = CASH_BON_LINE.matcher(note).replaceAll("");
        out = PARTIAL_LINE.matcher(out).replaceAll("");
        return out.trim();
    }

    /** Sama dengan {@code TransactionDao.CASH_BON_MARKER} / {@code PARTIAL_PAYMENT_MARKER} (web: DeliveryFinalize). */
    public static final String CASH_BON_MARKER = "[CASH BON]";
    public static final String PARTIAL_PAYMENT_MARKER = "[BAYAR SEBAGIAN Rp ";

    /**
     * Popup "💰 Pembayaran" cepat perlu dibuka? Ya bila ada uang yang ditagih di pintu: sisa penjualan
     * ATAU hutang lama pintu ini. Order yang habis dibayar saldo tapi membawa hutang lama tetap ditanya —
     * kalau tidak, uang hutang lama yang diterima kurir tak tercatat.
     */
    public static boolean quickPayOpens(double saleDue, double doorPrior) {
        return Math.round(Math.max(0, saleDue) + Math.max(0, doorPrior)) > 0;
    }

    /**
     * Nominal dari popup cepat perlu ditulis lewat applyDeliveryAdjustment? Tidak hanya bila tanpa hutang
     * lama di pintu & nominalnya pas sisa penjualan. Ada hutang lama → selalu ditulis (pelunasan atau
     * penanda [BAYAR SEBAGIAN]), sama dengan DeliveryFinalize di web yang selalu jalan.
     */
    public static boolean quickPayNeedsAdjustment(double saleDue, double doorPrior, double paid, boolean cashBon) {
        return cashBon || Math.round(doorPrior) > 0 || Math.round(paid) != Math.round(saleDue);
    }

    /**
     * Baris rincian saldo seperti struk WA: "Dipotong saldo cashback: -Rp 6.000" (dan/atau komisi) +
     * "Sisa dibayar: Rp 4.000". "" bila tak ada saldo terpakai. Diawali "\n".
     */
    public static String prepaidLines(double total, double cashbackUsed, double saldoKomisiUsed) {
        boolean cb = Math.round(cashbackUsed) > 0;
        boolean sk = Math.round(saldoKomisiUsed) > 0;
        if (!cb && !sk) return "";
        StringBuilder sb = new StringBuilder();
        if (cb) sb.append("\nDipotong saldo cashback: -").append(DeliveryNavLogic.rupiah(cashbackUsed));
        if (sk) sb.append("\nDipotong saldo komisi: -").append(DeliveryNavLogic.rupiah(saldoKomisiUsed));
        sb.append("\nSisa dibayar: ").append(DeliveryNavLogic.rupiah(saleDue(total, cashbackUsed, saldoKomisiUsed)));
        return sb.toString();
    }

    private static double round2(double v) {
        return Math.round(v * 100d) / 100d;
    }

    private static double fin(double v) {
        return Double.isNaN(v) || Double.isInfinite(v) ? 0 : v;
    }
}
