package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;

import com.crowja.damiupos.model.Customer;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class CompletionNoteTest {

    private static Customer.Location loc(String name, double lat, String note) {
        Customer.Location l = new Customer.Location(name, lat, 110.1, false);
        l.completionNote = note;
        return l;
    }

    private static Customer customer(Customer.Location... locations) {
        Customer c = new Customer();
        c.setLocations(Arrays.asList(locations));
        return c;
    }

    private static String note(Customer c, List<List<Customer.Location>> copies, String name, double lat) {
        return CompletionNote.resolve(c, copies, name, lat, lat == 0 ? 0 : 110.1);
    }

    @Test
    public void followsTheOrderDestination() {
        Customer c = customer(loc("Kediaman", -7.1, "teras"), loc("Toko", -7.2, "Pak Edi"));
        assertEquals("teras", note(c, null, "", 0));
        assertEquals("Pak Edi", note(c, null, "Toko", -7.2));
        assertEquals("Pak Edi", note(c, null, "toko", -7.25));
        assertEquals("", note(c, null, "Lapangan", -7.9));
    }

    @Test
    public void theCardPutsTheHabitFirst() {
        assertEquals("", CompletionNote.forCard(null));
        assertEquals("", CompletionNote.forCard(" \n "));
        assertEquals("📌 Pak Edi satpam", CompletionNote.forCard("Pak Edi satpam"));
        assertEquals("🏠 Titip di teras", CompletionNote.forCard("🏠 Kebiasaan: Titip di teras"));
        assertEquals("🏠 Titip di teras\n📌 Gang sempit · Foto galonnya",
                CompletionNote.forCard("Gang sempit\r\nFoto galonnya\n🏠 Kebiasaan: Titip di teras"));
    }

    @Test
    public void borrowsFromAnotherCopyUnlessCleared() {
        List<List<Customer.Location>> copies =
                Collections.singletonList(Collections.singletonList(loc("Kediaman", -7.1, "samping")));
        assertEquals("samping", note(customer(loc("Kediaman", -7.1, null)), copies, "Kediaman", -7.1));
        assertEquals("", note(customer(loc("Kediaman", -7.1, "")), copies, "Kediaman", -7.1));
    }
}
