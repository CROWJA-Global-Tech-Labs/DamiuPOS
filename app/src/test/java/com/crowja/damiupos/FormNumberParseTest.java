package com.crowja.damiupos;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Titik/koma pemisah ribuan di isian form jangan terbaca sebagai desimal ("15.000" bukan 15). */
public class FormNumberParseTest {

    private static final double EPS = 0.0001;

    @Test public void wizardMoneyReadsThousandsSeparators() {
        assertEquals(15000, WizardActivity.parseRupiah("15.000", 0), EPS);
        assertEquals(15000, WizardActivity.parseRupiah("15,000", 0), EPS);
        assertEquals(1250000, WizardActivity.parseRupiah(" 1.250.000 ", 0), EPS);
        assertEquals(35000, WizardActivity.parseRupiah("35000", 0), EPS);
    }

    @Test public void wizardMoneyKeepsPlainDecimalsAndFallsBackWhenEmptyOrInvalid() {
        assertEquals(1500.5, WizardActivity.parseRupiah("1500,5", 0), EPS);
        assertEquals(35000, WizardActivity.parseRupiah("", 35000), EPS);
        assertEquals(35000, WizardActivity.parseRupiah(null, 35000), EPS);
        assertEquals(35000, WizardActivity.parseRupiah("1.2.3", 35000), EPS);
    }

    @Test public void airBakuLitersReadsThousandsSeparators() {
        assertEquals(5000, ExpenseFormActivity.parseAirBakuLiters("5.000"), EPS);
        assertEquals(15000, ExpenseFormActivity.parseAirBakuLiters("15,000"), EPS);
        assertEquals(5000, ExpenseFormActivity.parseAirBakuLiters("5000"), EPS);
    }

    @Test public void airBakuLitersStillAcceptsRealDecimals() {
        assertEquals(3.5, ExpenseFormActivity.parseAirBakuLiters("3.5"), EPS);
        assertEquals(3.5, ExpenseFormActivity.parseAirBakuLiters("3,5"), EPS);
        assertEquals(1000.25, ExpenseFormActivity.parseAirBakuLiters("1000,25"), EPS);
        assertEquals(0.5, ExpenseFormActivity.parseAirBakuLiters("0.500"), EPS);
    }

    @Test public void airBakuLitersInvalidIsZeroSoTheFormRejectsIt() {
        assertEquals(0, ExpenseFormActivity.parseAirBakuLiters(""), EPS);
        assertEquals(0, ExpenseFormActivity.parseAirBakuLiters(null), EPS);
        assertEquals(0, ExpenseFormActivity.parseAirBakuLiters("."), EPS);
        assertEquals(0, ExpenseFormActivity.parseAirBakuLiters("1.250,5"), EPS);
    }
}
