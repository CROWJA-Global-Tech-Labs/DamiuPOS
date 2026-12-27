package com.crowja.damiupos.util;

/**
 * Teks layar "Poin Saya". Kalimat panjangnya (sisa menuju bonus, alasan poin tak dihitung) disusun server; di sini hanya
 * potongan kecil yang bergantung pada tampilan HP.
 */
public final class MoraleText {

    private MoraleText() {
    }

    /** Label tombol dengan penanda isi baru di baris kedua; tiga tombol sebaris terlalu sempit untuk satu baris. */
    public static String withNew(String label, int unread) {
        return unread > 0 ? label + "\n" + unread + " baru" : label;
    }

    /** Poin satu pesanan: "+4", atau "+1 dari 4" bila tak semuanya dihitung. */
    public static String counted(double counted, int galon) {
        if (counted <= 0) return "0 dari " + galon;
        return "+" + GalonText.num(counted) + (counted < galon ? " dari " + galon : "");
    }

    /** Ringkasan satu hari: "12 poin", ditambah galon yang tidak dihitung bila ada. */
    public static String day(double points, double lost) {
        return GalonText.num(points) + " poin" + (lost > 0 ? " · " + GalonText.num(lost) + " tidak dihitung" : "");
    }

    /** Jawaban galat untuk layar ini. 404 dari server lama dan 404 "staf tidak dikenal" dibedakan dari ada-tidaknya pesan. */
    public static String error(int code, String serverMessage) {
        if (code <= 0) return "Tidak ada sinyal. Coba lagi sebentar.";
        if (code == 404 && (serverMessage == null || serverMessage.startsWith("The route"))) return "Fitur ini belum tersedia di server.";
        return serverMessage != null && !serverMessage.isEmpty() ? serverMessage : "Gagal memuat (kode " + code + ").";
    }
}
