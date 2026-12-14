package com.crowja.damiupos.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Aturan biaya bensin kendaraan — Java murni supaya bisa diuji di JVM.
 *
 * <p>Aturan "ini bensin?" dan daftar katanya HARUS sama dengan server ({@code App\Models\Expense}):
 * kategori KENDARAAN dan (is_fuel = 1, atau is_fuel kosong dan namanya memuat kata bensin).
 * {@code is_fuel = 0} berarti jelas bukan bensin, apa pun namanya. Liter/odometer {@code <= 0}
 * berarti "tidak diisi".
 *
 * <p>Format angka memakai pemisah ribuan "." dan desimal "," manual, tidak bergantung locale HP.
 */
public final class FuelRules {

    /** Sama dengan server; dicocokkan sebagai potongan kata, huruf besar/kecil diabaikan. */
    public static final String[] FUEL_WORDS = {
            "bensin", "bensi", "b3nsin", "bbm", "pertalite", "petalite", "pertamax", "pertadex", "dexlite", "solar"};

    private static final String CAT_VEHICLE = "KENDARAAN";   // = Expense.CAT_KENDARAAN

    public static final String LABEL_FUEL = "⛽ Bensin";
    public static final String LABEL_SERVICE = "🔧 Servis & lain";

    public static final double MAX_LITERS = 1000;
    public static final long MAX_ODOMETER = 9_999_999L;

    private FuelRules() {
    }

    // ------------------------------------------------------------------ aturan

    public static boolean matchesFuelWord(String name) {
        if (name == null) return false;
        String n = name.toLowerCase(Locale.ROOT);
        for (String w : FUEL_WORDS) {
            if (n.contains(w)) return true;
        }
        return false;
    }

    public static boolean isFuel(String category, Integer isFuel, String name) {
        if (!CAT_VEHICLE.equals(category)) return false;
        if (isFuel != null) return isFuel == 1;
        return matchesFuelWord(name);
    }

    // ------------------------------------------------------------------ input form

    /** Pilihan awal saat mengedit: aturan bensin; baris di luar Kendaraan ditebak dari namanya. */
    public static boolean editDefaultsToFuel(String category, Integer isFuel, String name) {
        return CAT_VEHICLE.equals(category) ? isFuel(category, isFuel, name) : matchesFuelWord(name);
    }

    /**
     * Isi kolom liter. Push membuang kolom null dan server membaca 0 sebagai "dikosongkan", jadi 0 hanya
     * ditulis bila HP pernah punya nilainya. Selain itu tetap null, supaya isian dari web yang belum
     * tertarik ke HP tidak ikut terhapus.
     */
    public static Double litersToStore(double entered, Double previous) {
        if (entered > 0) return entered;
        return previous == null ? null : Double.valueOf(0);
    }

    /** Sama dengan {@link #litersToStore}, untuk odometer. */
    public static Long odometerToStore(long entered, Long previous) {
        if (entered > 0) return entered;
        return previous == null ? null : Long.valueOf(0);
    }

    /** "3,5" / "3.5" / "1.000,5" → angka; null bila kosong atau bukan angka tak-negatif. */
    public static Double parseDecimal(String text) {
        if (text == null) return null;
        String s = text.trim().replace(" ", "");
        if (s.indexOf(',') >= 0) s = s.replace(".", "").replace(',', '.');
        if (!s.matches("\\d+(\\.\\d*)?|\\.\\d+")) return null;
        return Double.valueOf(s);
    }

    /** Liter dari form: 0 = tidak diisi, null = tidak valid (bukan 0,01 – 1000). Dibulatkan 2 desimal. */
    public static Double parseLiters(String text) {
        if (isBlank(text)) return 0d;
        Double v = parseDecimal(text);
        if (v == null || v > MAX_LITERS) return null;
        if (v == 0) return 0d;
        double r = BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).doubleValue();
        return r > 0 ? r : null;
    }

    /** Odometer dari form: 0 = tidak diisi, null = tidak valid (bukan 1 – 9999999). */
    public static Long parseOdometer(String text) {
        if (isBlank(text)) return 0L;
        String s = text.trim();
        if (!s.matches("\\d{1,12}")) return null;
        long v = Long.parseLong(s);
        return v > MAX_ODOMETER ? null : v;
    }

    /** Rp per liter; null bila salah satunya tidak diisi. */
    public static Double pricePerLiter(double amount, double liters) {
        return amount > 0 && liters > 0 ? amount / liters : null;
    }

    /** Baris hidup "≈ Rp10.000 per liter" dari isian nominal + liter; "" bila belum bisa dihitung. */
    public static String pricePreview(String amountText, String litersText) {
        Double amount = parseDecimal(amountText);
        Double liters = parseLiters(litersText);
        if (amount == null || liters == null) return "";
        Double p = pricePerLiter(amount, liters);
        return p == null ? "" : "≈ Rp" + num(p, 0) + " per liter";
    }

    /** "Bensin {armada}"; "Bensin" bila armada tak diketahui. */
    public static String autoName(String armadaName) {
        String a = armadaName == null ? "" : armadaName.trim();
        return a.isEmpty() ? "Bensin" : "Bensin " + a;
    }

    /**
     * Nama yang disimpan untuk baris bensin. Kosong → nama otomatis. Nama otomatis dari armada
     * SEBELUMNYA ikut diganti bila armadanya diubah saat mengedit.
     *
     * @param previousArmadaName armada baris sebelum diedit; null bila baris baru
     */
    public static String resolveName(String typed, String armadaName, String previousArmadaName) {
        String t = typed == null ? "" : typed.trim();
        if (t.isEmpty()) return autoName(armadaName);
        if (previousArmadaName != null && t.equals(autoName(previousArmadaName))) return autoName(armadaName);
        return t;
    }

    /** Isi ulang kolom liter saat mengedit: "3,5", "40"; "" bila tidak diisi. */
    public static String editLiters(double liters) {
        if (liters <= 0) return "";
        return BigDecimal.valueOf(liters).setScale(2, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString().replace('.', ',');
    }

    // ------------------------------------------------------------------ tampilan

    /** Angka gaya Indonesia: 1234.5 (1 desimal) → "1.234,5". */
    public static String num(double value, int decimals) {
        String s = BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP).toPlainString();
        boolean negative = s.startsWith("-");
        if (negative) s = s.substring(1);
        int dot = s.indexOf('.');
        String whole = dot < 0 ? s : s.substring(0, dot);
        StringBuilder sb = new StringBuilder(negative ? "-" : "");
        for (int i = 0; i < whole.length(); i++) {
            if (i > 0 && (whole.length() - i) % 3 == 0) sb.append('.');
            sb.append(whole.charAt(i));
        }
        if (dot >= 0) sb.append(',').append(s.substring(dot + 1));
        return sb.toString();
    }

    /** "3,50 L · Rp10.000/L · km 12.345" — hanya bagian yang terisi; "" bila tak ada. */
    public static String fuelParts(double amount, double liters, long odometerKm) {
        List<String> parts = new ArrayList<>();
        if (liters > 0) {
            parts.add(num(liters, 2) + " L");
            Double p = pricePerLiter(amount, liters);
            if (p != null) parts.add("Rp" + num(p, 0) + "/L");
        }
        if (odometerKm > 0) parts.add("km " + num(odometerKm, 0));
        return String.join(" · ", parts);
    }

    /** Baris daftar untuk pengeluaran Kendaraan: jenis, lalu rincian isi bensin bila ada. */
    public static String kindLine(boolean fuel, double amount, double liters, long odometerKm) {
        if (!fuel) return LABEL_SERVICE;
        String parts = fuelParts(amount, liters, odometerKm);
        return parts.isEmpty() ? LABEL_FUEL : LABEL_FUEL + " · " + parts;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
