package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.db.DatabaseHelper;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * KONTRAK dengan server: fixture di {@code src/test/resources/delivery_kpi/} adalah balasan ASLI
 * {@code /api/admin/delivery-kpi} dan baris pengeluaran dari {@code /api/sync/pull} yang dihasilkan
 * backend (DAMIUPOS-Online, {@code tests/Feature/DeliveryKpiContractFixtureTest}). Daftar kunci di sini =
 * yang dibaca {@code DeliveryKpiActivity}; bila server mengganti nama / membuang kunci, uji ini yang
 * merah, bukan layar yang diam-diam berisi "—".
 *
 * <p>Pembaruan: jalankan uji itu di backend (menulis {@code tests/Fixtures/delivery_kpi/*.json}) lalu
 * salin berkasnya ke {@code app/src/test/resources/delivery_kpi/}.
 */
public class DeliveryKpiContractFixtureTest {

    private static JsonObject doc(String name) throws IOException {
        InputStream in = DeliveryKpiContractFixtureTest.class
                .getResourceAsStream("/delivery_kpi/" + name + ".json");
        assertNotNull("fixture tak ditemukan: " + name, in);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return JsonParser.parseString(new String(out.toByteArray(), StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } finally {
            in.close();
        }
    }

    private static JsonObject kpi() throws IOException {
        return doc("kpi_week_prev").getAsJsonObject("body");
    }

    /** Kunci wajib ADA; nilainya angka atau null. */
    private static void numbers(JsonObject o, String where, String... keys) {
        for (String k : keys) {
            assertTrue(where + "." + k + " hilang", o.has(k));
            JsonElement v = o.get(k);
            assertTrue(where + "." + k + " bukan angka: " + v,
                    v.isJsonNull() || v.getAsJsonPrimitive().isNumber());
        }
    }

    /** Kunci wajib ADA; nilainya teks atau null. */
    private static void texts(JsonObject o, String where, String... keys) {
        for (String k : keys) {
            assertTrue(where + "." + k + " hilang", o.has(k));
            JsonElement v = o.get(k);
            assertTrue(where + "." + k + " bukan teks: " + v,
                    v.isJsonNull() || v.getAsJsonPrimitive().isString());
        }
    }

    private static List<JsonObject> items(JsonObject parent, String key) {
        assertTrue(key + " hilang", parent.has(key));
        List<JsonObject> out = new ArrayList<>();
        for (JsonElement e : parent.getAsJsonArray(key)) out.add(e.getAsJsonObject());
        assertFalse(key + " kosong, kuncinya tak teruji", out.isEmpty());
        return out;
    }

    private static Double num(JsonObject o, String key) {
        return o.get(key).isJsonNull() ? null : o.get(key).getAsDouble();
    }

    @Test public void rootLimitsAndSummaryCarryEveryKeyTheScreenReads() throws IOException {
        assertEquals(200, doc("kpi_week_prev").get("http").getAsInt());
        JsonObject r = kpi();
        assertTrue(r.get("ok").getAsBoolean());
        texts(r, "root", "branch", "start", "end");
        numbers(r, "root", "max_age");
        for (String block : new String[]{"targets", "warn"}) {
            numbers(r.getAsJsonObject(block), block, "median_minutes", "fast_pct", "priority_pct", "run_pct");
        }
        numbers(r.getAsJsonObject("summary"), "summary",
                "stops", "galon", "galon_per_order", "single_pct", "median_minutes", "p90_minutes", "fast_pct",
                "within_max_age_pct", "courier_days", "galon_per_courier_day", "couriers_per_day", "rits",
                "stops_per_rit", "galon_per_rit", "priority_pct", "run_pct", "vehicle_cost", "cost_per_galon",
                "fuel_cost", "fuel_liters", "fuel_per_galon");

        // Ambang server sama dengan cadangan di HP.
        JsonObject t = r.getAsJsonObject("targets"), w = r.getAsJsonObject("warn");
        assertEquals(DeliveryKpiRules.TARGET_MEDIAN_MINUTES, t.get("median_minutes").getAsDouble(), 0);
        assertEquals(DeliveryKpiRules.TARGET_FAST_PCT, t.get("fast_pct").getAsDouble(), 0);
        assertEquals(DeliveryKpiRules.TARGET_PRIORITY_PCT, t.get("priority_pct").getAsDouble(), 0);
        assertEquals(DeliveryKpiRules.TARGET_RUN_PCT, t.get("run_pct").getAsDouble(), 0);
        assertEquals(DeliveryKpiRules.WARN_MEDIAN_MINUTES, w.get("median_minutes").getAsDouble(), 0);
        assertEquals(DeliveryKpiRules.WARN_FAST_PCT, w.get("fast_pct").getAsDouble(), 0);
        assertEquals(DeliveryKpiRules.WARN_PRIORITY_PCT, w.get("priority_pct").getAsDouble(), 0);
        assertEquals(DeliveryKpiRules.WARN_RUN_PCT, w.get("run_pct").getAsDouble(), 0);
    }

    @Test public void listsCarryEveryKeyTheScreenReads() throws IOException {
        JsonObject r = kpi();
        for (JsonObject w : items(r, "weeks")) {
            texts(w, "weeks", "start", "end");
            assertTrue(w.get("partial").getAsJsonPrimitive().isBoolean());
            numbers(w, "weeks", "stops", "galon", "median_minutes", "fast_pct", "galon_per_courier_day",
                    "stops_per_rit", "priority_pct", "run_pct", "cost_per_galon", "fuel_per_galon");
        }
        for (JsonObject o : items(r, "staff")) {
            texts(o, "staff", "uuid", "name");
            numbers(o, "staff", "days", "stops", "galon", "galon_per_day", "median_minutes", "fast_pct", "run_pct");
        }
        for (JsonObject h : items(r, "hours")) numbers(h, "hours", "hour", "count", "median_minutes");
        for (JsonObject o : items(r, "reasons")) {
            texts(o, "reasons", "label");
            numbers(o, "reasons", "count", "pct");
        }
    }

    @Test public void vehiclesCarryEveryKeyTheScreenReads() throws IOException {
        JsonObject v = kpi().getAsJsonObject("vehicles");
        numbers(v, "vehicles", "mapped_pct", "odometer_issues", "fuel_log_total");
        numbers(v.getAsJsonObject("stray_fuel"), "stray_fuel", "count", "amount");

        List<JsonObject> rows = items(v, "rows");
        for (JsonObject a : rows) {
            texts(a, "rows", "name");
            numbers(a, "rows", "id", "cost", "fuel_fills", "fuel_liters", "fuel_cost", "price_per_liter",
                    "fuel_per_galon", "km_per_liter", "fuel_per_km", "galon_per_rit", "other_cost",
                    "cost_per_galon", "fills_without_liters");
        }
        JsonObject viar = rows.get(0);
        assertEquals("Rp10.000", DeliveryKpiRules.rp(num(viar, "price_per_liter")));
        assertEquals("29,0", DeliveryKpiRules.num(num(viar, "km_per_liter"), 1));
        assertEquals("10,00 L", DeliveryKpiRules.liters(num(viar, "fuel_liters")));
        // Isian tanpa liter: tak terhitung, tampil "—" bukan 0.
        JsonObject jupiter = rows.get(1);
        assertEquals(DeliveryKpiRules.DASH, DeliveryKpiRules.rp(num(jupiter, "price_per_liter")));
        assertEquals(DeliveryKpiRules.DASH, DeliveryKpiRules.num(num(jupiter, "km_per_liter"), 1));
        assertTrue("baris Tanpa armada: id null", rows.get(rows.size() - 1).get("id").isJsonNull());

        for (JsonObject f : items(v, "fuel_log")) {
            texts(f, "fuel_log", "date", "armada", "by");
            numbers(f, "fuel_log", "amount", "liters", "odometer_km");
        }
    }

    @Test public void errorResponsesAreShownAsSentAndDenialDropsTheCache() throws IOException {
        JsonObject denied = doc("kpi_not_admin");
        int code = denied.get("http").getAsInt();
        assertTrue(DeliveryKpiRules.isDenied(code));
        String message = denied.getAsJsonObject("body").get("message").getAsString();
        assertEquals(message, DeliveryKpiRules.errorMessage(code, message));

        JsonObject tooLong = doc("kpi_range_too_long");
        assertEquals(422, tooLong.get("http").getAsInt());
        assertFalse(DeliveryKpiRules.isDenied(422));
        assertFalse(tooLong.getAsJsonObject("body").get("message").getAsString().isEmpty());
    }

    /** Baris pengeluaran dari sync pull: nama kunci = nama kolom HP, tipe yang bisa ditulis SyncEngine. */
    @Test public void pulledExpenseRowsFitTheLocalColumns() throws IOException {
        List<JsonObject> rows = items(doc("expenses_pull").getAsJsonObject("body")
                .getAsJsonObject("entities"), "expenses");
        assertEquals(4, rows.size());
        for (JsonObject e : rows) {
            texts(e, "expense", DatabaseHelper.COL_EXPENSE_NAME, DatabaseHelper.COL_EXPENSE_CATEGORY);
            // is_fuel & odometer_km: angka bulat atau null (bukan true/false).
            numbers(e, "expense", DatabaseHelper.COL_EXPENSE_IS_FUEL, DatabaseHelper.COL_EXPENSE_ODOMETER_KM,
                    DatabaseHelper.COL_EXPENSE_ARMADA_ID);
            // Liter datang sebagai teks desimal ("3.50"); kolom REAL SQLite menyimpannya sebagai angka.
            assertTrue(e.has(DatabaseHelper.COL_EXPENSE_FUEL_LITERS));
            JsonElement liters = e.get(DatabaseHelper.COL_EXPENSE_FUEL_LITERS);
            if (!liters.isJsonNull()) assertTrue(Double.parseDouble(liters.getAsString()) > 0);
        }
        boolean[] fuel = new boolean[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            JsonObject e = rows.get(i);
            JsonElement flag = e.get(DatabaseHelper.COL_EXPENSE_IS_FUEL);
            fuel[i] = FuelRules.isFuel(e.get("category").getAsString(),
                    flag.isJsonNull() ? null : flag.getAsInt(), e.get("name").getAsString());
        }
        // bensin lengkap, bensin tanpa liter, ganti oli, lakban
        assertTrue(fuel[0] && fuel[1] && !fuel[2] && !fuel[3]);

        JsonObject full = rows.get(0);
        assertEquals("3,5", FuelRules.editLiters(
                Double.parseDouble(full.get(DatabaseHelper.COL_EXPENSE_FUEL_LITERS).getAsString())));
        assertEquals(12345L, full.get(DatabaseHelper.COL_EXPENSE_ODOMETER_KM).getAsLong());
    }
}
