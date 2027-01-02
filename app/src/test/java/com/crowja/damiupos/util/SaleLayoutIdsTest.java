package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Form Transaksi Baru punya dua tampilan untuk satu logika: id di tampilan lama wajib ada di yang ringkas. */
public class SaleLayoutIdsTest {

    private static Set<String> ids(String layout) throws Exception {
        File f = new File("src/main/res/layout/" + layout + ".xml");
        if (!f.exists()) f = new File("app/" + f.getPath());
        Matcher m = Pattern.compile("android:id=\"@\\+id/(\\w+)\"")
                .matcher(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
        Set<String> out = new TreeSet<>();
        while (m.find()) assertTrue(layout + ": id ganda " + m.group(1), out.add(m.group(1)));
        assertTrue(layout + " kosong", out.size() > 3);
        return out;
    }

    private static void assertCovers(String old, String compact) throws Exception {
        Set<String> missing = ids(old);
        missing.removeAll(ids(compact));
        assertEquals("id yang hilang di " + compact, new TreeSet<String>(), missing);
    }

    @Test
    public void idTampilanLamaAdaSemua() throws Exception {
        assertCovers("activity_transaction", "activity_transaction_compact");
        assertCovers("item_product_entry", "item_product_entry_compact");
    }
}
