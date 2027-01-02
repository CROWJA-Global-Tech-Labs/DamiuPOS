package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * KONTRAK dengan server: {@code active_customers/bulan.json} adalah balasan asli {@code /api/admin/active-customers} yang ditulis uji
 * backend (DAMIUPOS-Online, {@code tests/Feature/ActiveCustomersTest}). Kunci di sini = yang dibaca {@code ActiveCustomersPanel}.
 * Pembaruan: jalankan uji itu di backend, lalu salin berkasnya dari {@code tests/Fixtures/active_customers/}.
 */
public class ActiveCustomersContractFixtureTest {

    private static JsonObject doc() throws IOException {
        try (InputStream in = ActiveCustomersContractFixtureTest.class.getResourceAsStream("/active_customers/bulan.json")) {
            assertNotNull("fixture tak ditemukan", in);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /** Dibaca dengan getInt/getDouble tanpa cek null, jadi wajib angka. */
    private static void numbers(JsonObject o, boolean nullable, String... keys) {
        for (String k : keys) {
            assertTrue(k + " hilang", o.has(k));
            JsonElement v = o.get(k);
            assertTrue(k + " bukan angka: " + v, v.isJsonNull() ? nullable : v.getAsJsonPrimitive().isNumber());
        }
    }

    private static void texts(JsonObject o, String... keys) {
        for (String k : keys) assertTrue(k + " bukan teks", o.has(k) && o.get(k).isJsonPrimitive() && o.get(k).getAsJsonPrimitive().isString());
    }

    @Test
    public void rowsCarryEverythingThePanelReads() throws IOException {
        JsonObject d = doc();
        assertTrue(d.get("ok").getAsBoolean());
        JsonObject seg = d.getAsJsonObject("segments");
        assertEquals("[bertahan, baru, kembali, hilang]", seg.keySet().toString());
        assertTrue(d.getAsJsonArray("rows").size() > 0);
        for (JsonElement e : d.getAsJsonArray("rows")) {
            JsonObject r = e.getAsJsonObject();
            texts(r, "key", "label", "short");
            numbers(r, false, "active", "bertahan", "baru", "kembali", "lama", "hilang");
            numbers(r, true, "prev_active", "same_active", "orders_per", "galon_per", "revenue_per", "retention");
            assertTrue(r.has("running") && r.has("first_record"));
            // Tiga bagian batang selalu berjumlah sama dengan angka di atasnya.
            assertEquals(r.get("active").getAsInt(), r.get("bertahan").getAsInt() + r.get("baru").getAsInt() + r.get("kembali").getAsInt());
            // Ketiganya dibaca setelah hanya galon_per yang dicek.
            assertEquals(r.get("galon_per").isJsonNull(), r.get("orders_per").isJsonNull());
            assertEquals(r.get("galon_per").isJsonNull(), r.get("revenue_per").isJsonNull());
        }
    }

    @Test
    public void detailNamesMatchTheSegments() throws IOException {
        JsonObject d = doc(), detail = d.getAsJsonObject("detail");
        texts(detail, "key");
        int names = 0;
        for (String k : d.getAsJsonObject("segments").keySet()) {
            JsonObject s = detail.getAsJsonObject("segments").getAsJsonObject(k);
            numbers(s, false, "count");
            for (JsonElement e : s.getAsJsonArray("rows")) {
                JsonObject c = e.getAsJsonObject();
                texts(c, "name", "last");
                numbers(c, false, "orders", "galon");
                assertTrue(c.has("uuid") && c.has("reseller"));
                names++;
            }
        }
        assertFalse("fixture tanpa nama tidak menguji apa-apa", names == 0);
    }
}
