package com.crowja.damiupos.util;

/**
 * Aturan lembar "Selesaikan pesanan" (antrean tampilan baru), tanpa Android supaya teruji di JVM: kasus mana yang
 * memakai lembar, apa yang masih kurang, dan tulisan tombolnya. Hitungan uang tetap milik {@link DoorSettlement},
 * wajib tidaknya foto tetap milik {@link DeliveryProofPolicy}.
 */
public final class CompletionSheetLogic {

    private CompletionSheetLogic() {}

    /** NONE = lembar tak berlaku (mis. tugas kunjungan), pakai dialog lama. */
    public enum Kind { NONE, SALE, PICKUP }

    /** Keadaan uang di pintu; hanya COLLECT yang menanyakan pembayaran. */
    public enum Bill { COLLECT, LUNAS, KASBON, HUTANG, NOTHING }

    public enum Pay { EXACT, OTHER, KASBON }

    /** Kelanjutan pelanggan sesudah galonnya diambil. */
    public enum Outcome { LATER, STOP, ORDER_NOW }

    public enum Reason { AWAY, UNPAID, OTHER }

    public enum Missing { OUTCOME, GALON, AMOUNT, REASON, PHOTO }

    /** Keadaan order menurut database saat lembar dibuka (dan dibaca ulang saat tombol hijau ditekan). */
    public static final class Facts {
        public Kind kind = Kind.SALE;
        public Bill bill = Bill.NOTHING;
        /** Isi pesanan seperti yang tampil di lembar. */
        public String items = "";
        /** Galon kembali yang sudah tercatat (penjualan) atau jumlah tugas (ambil galon). */
        public int seededGalon;
        public double total;
        public double saleDue;
        /** Hutang lama yang ditagih di pintu INI. */
        public double prior;
        /** Seluruh hutang lama pelanggan, batas kelebihan uang yang boleh melunasinya. */
        public double oldDebt;
        public boolean branchProof;
        public boolean deviceProof;
        public boolean orderProof;
        /** Catatan order sudah memuat [CASH BON] (percobaan Selesai sebelumnya). */
        public boolean cashBonMark;
        // Keterangan saja, tak ikut sidik.
        public String prepaidLabel = "";
        public String debtDay = "";
        public String payLabel = "";
        public String paidDay = "";

        public double collect() {
            return saleDue + prior;
        }

        /** Berubah = lembar yang terbuka sudah basi dan harus ditampilkan ulang. */
        public String fingerprint() {
            return kind + "|" + bill + "|" + seededGalon + "|" + Math.round(total) + "|" + Math.round(saleDue) + "|"
                    + Math.round(prior) + "|" + Math.round(oldDebt) + "|" + branchProof + deviceProof + orderProof + cashBonMark
                    + "|" + items;
        }
    }

    /** Jawaban kurir. */
    public static final class Draft {
        /** Negatif = kotaknya kosong / bukan angka. */
        public int qty;
        public boolean galonOk;
        public Pay pay = Pay.EXACT;
        public String amount = "";
        public Reason reason = Reason.AWAY;
        public String reasonText = "";
        public Outcome outcome;
        public String photoPath;
    }

    public static Kind kindOf(String type, boolean visitTask) {
        if (visitTask) return Kind.NONE;
        if ("JUAL".equals(type)) return Kind.SALE;
        return "KEMBALI".equals(type) ? Kind.PICKUP : Kind.NONE;
    }

    /** Urutannya sama dengan dialog Pembayaran lama: lunas, tak ada tagihan, kasbon, hutang. */
    public static Bill billOf(boolean lunas, double saleDue, double prior, boolean cashBon, String payment) {
        if (lunas) return Bill.LUNAS;
        if (!DoorSettlement.quickPayOpens(saleDue, prior)) return Bill.NOTHING;
        if (cashBon) return Bill.KASBON;
        return "HUTANG".equalsIgnoreCase(payment) ? Bill.HUTANG : Bill.COLLECT;
    }

    /** Mengubah angka membatalkan kepastian: yang dipastikan harus angka yang sedang terlihat. */
    public static void setQty(Draft d, int qty) {
        if (d.qty != qty) d.galonOk = false;
        d.qty = qty;
    }

    private static boolean kasbon(Facts f, Draft d) {
        return f.bill == Bill.COLLECT && d.pay == Pay.KASBON;
    }

    /** Uang yang diterima; null = belum diisi dengan benar, atau memang tidak ditanyakan. */
    public static Double paid(Facts f, Draft d) {
        if (f.bill != Bill.COLLECT || d.pay == Pay.KASBON) return null;
        if (d.pay == Pay.EXACT) return (double) Math.round(f.collect());
        try {
            double v = Double.parseDouble(d.amount.trim());
            return v > 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static DeliveryProofPolicy.Reason proof(Facts f, Draft d) {
        // Pesanan yang habis dibayar saldo bukan kasbon walau hutang lamanya belum dibayar (DoorSettlement.settleOrder).
        boolean cashBon = f.cashBonMark || (kasbon(f, d) && Math.round(f.saleDue) > 0);
        return DeliveryProofPolicy.reason(f.branchProof, f.deviceProof, cashBon, f.orderProof);
    }

    /** Hal pertama yang masih kurang, urut dari atas lembar; null = siap diselesaikan. */
    public static Missing missing(Facts f, Draft d) {
        if (f.kind == Kind.PICKUP) {
            if (d.outcome == Outcome.ORDER_NOW) return null;
            if (!d.galonOk || d.qty < 0) return Missing.GALON;
            if (d.outcome == null) return Missing.OUTCOME;
        } else {
            if (!d.galonOk || d.qty < 0) return Missing.GALON;
            if (f.bill == Bill.COLLECT && d.pay == Pay.OTHER && paid(f, d) == null) return Missing.AMOUNT;
            if (kasbon(f, d) && Math.round(f.saleDue) > 0 && d.reason == Reason.OTHER
                    && d.reasonText.trim().isEmpty()) return Missing.REASON;
        }
        return DeliveryProofPolicy.isRequired(proof(f, d)) && d.photoPath == null ? Missing.PHOTO : null;
    }

    public static String confirmText(Kind kind, Draft d) {
        if (d.qty < 0) return "Isi jumlah galon kosong";
        if (d.galonOk) return d.qty == 0 ? "Dipastikan: tidak ada galon kosong" : "Dipastikan: " + d.qty + " galon kosong";
        if (d.qty == 0) return "Sesuai, tidak ada galon kosong";
        return "Sesuai, " + (kind == Kind.PICKUP ? "ambil " : "terima ") + d.qty + " galon";
    }

    public static String buttonText(Facts f, Draft d) {
        Missing m = missing(f, d);
        if (m != null) {
            switch (m) {
                case OUTCOME: return "Pilih kelanjutan pelanggan dulu";
                case GALON: return "Pastikan galon kosong dulu";
                case AMOUNT: return "Isi nominal yang diterima";
                case REASON: return "Isi alasan kasbon dulu";
                default: return "Ambil foto bukti dulu";
            }
        }
        if (f.kind == Kind.PICKUP) {
            if (d.outcome == Outcome.ORDER_NOW) return "Buat pesanan baru";
            return d.outcome == Outcome.STOP ? "Selesai, berhenti langganan" : "Selesai, ambil " + d.qty + " galon";
        }
        if (kasbon(f, d)) {
            return Math.round(f.saleDue) > 0 ? "Selesai, catat kasbon " + DeliveryNavLogic.rupiah(f.saleDue)
                    : "Selesai, hutang lama belum dibayar";
        }
        Double paid = paid(f, d);
        return paid == null ? "Selesai" : "Selesai, terima " + DeliveryNavLogic.rupiah(paid);
    }

    /** Akibat nominal yang diketik: kurang, melunasi hutang lama, atau kembalian. "" = pas / belum diisi. */
    public static String amountNote(Facts f, Draft d) {
        Double paid = paid(f, d);
        if (paid == null || d.pay != Pay.OTHER) return "";
        DoorSettlement.Result r = DoorSettlement.settle(f.saleDue, f.prior, f.oldDebt, paid, false);
        StringBuilder sb = new StringBuilder();
        if (Math.round(r.owed) > 0) {
            line(sb, "Kurang " + DeliveryNavLogic.rupiah(r.owed) + ", dicatat sebagai hutang pesanan ini.");
        }
        if (Math.round(r.toOldDebt) > 0) {
            double left = f.oldDebt - r.toOldDebt;
            line(sb, "Hutang lama dibayar " + DeliveryNavLogic.rupiah(r.toOldDebt)
                    + (Math.round(left) > 0 ? ", sisa " + DeliveryNavLogic.rupiah(left) : ", lunas") + ".");
        } else if (Math.round(f.prior) > 0) {
            line(sb, "Hutang lama " + DeliveryNavLogic.rupiah(f.prior) + " belum dibayar.");
        }
        double change = paid - Math.min(paid, f.saleDue) - r.toOldDebt;
        if (Math.round(change) > 0) line(sb, "Kembalian " + DeliveryNavLogic.rupiah(change) + ".");
        return sb.toString();
    }

    private static void line(StringBuilder sb, String s) {
        if (sb.length() > 0) sb.append('\n');
        sb.append(s);
    }

    /** Alasan kasbon seperti yang disimpan dialog lama: pilihan apa adanya, sisanya "Lainnya — penjelasan". */
    public static String reasonNote(Draft d, String away, String unpaid, String other) {
        if (d.reason == Reason.AWAY) return away;
        if (d.reason == Reason.UNPAID) return unpaid;
        return other + " — " + d.reasonText.trim();
    }

    public static String billText(Facts f) {
        switch (f.bill) {
            case LUNAS:
                return "Sudah lunas" + (f.payLabel.isEmpty() ? "" : " (" + f.payLabel + ")")
                        + (f.paidDay.isEmpty() ? "" : ", " + f.paidDay) + ". Tidak perlu menagih.";
            case KASBON: return "Sudah dicatat kasbon. Tidak ada uang yang dicatat di sini.";
            case HUTANG: return "Sudah dicatat hutang. Tidak ada uang yang dicatat di sini.";
            case NOTHING: return "Tidak ada yang perlu ditagih.";
            default: break;
        }
        StringBuilder sb = new StringBuilder("Tagih " + DeliveryNavLogic.rupiah(f.collect())
                + (f.payLabel.isEmpty() ? "" : " (" + f.payLabel + ")"));
        double prepaid = f.total - f.saleDue;
        if (Math.round(prepaid) > 0 || Math.round(f.prior) > 0) {
            line(sb, "Pesanan " + DeliveryNavLogic.rupiah(f.total));
            if (Math.round(prepaid) > 0) line(sb, "Dipotong " + f.prepaidLabel + " " + DeliveryNavLogic.rupiah(prepaid));
            if (Math.round(f.prior) > 0) {
                line(sb, "Hutang lama" + (f.debtDay.isEmpty() ? "" : " " + f.debtDay) + " " + DeliveryNavLogic.rupiah(f.prior));
            }
        }
        return sb.toString();
    }

    public static String photoText(Facts f, Draft d) {
        switch (proof(f, d)) {
            case CASH_BON:
                return "Wajib, karena uangnya belum diterima. Foto galon yang diserahkan atau rumah pelanggan. "
                        + "Pelanggan dikabari lewat WA beserta fotonya.";
            case RESELLER:
                return "Wajib untuk pesanan reseller. Foto galon yang diserahkan atau lokasinya. "
                        + "Foto ini dikirim ke reseller dan pelanggan.";
            case DEVICE:
            case BRANCH:
                return "Wajib. Foto galon yang diserahkan atau rumah pelanggan.";
            default:
                return "Boleh dilewati.";
        }
    }
}
