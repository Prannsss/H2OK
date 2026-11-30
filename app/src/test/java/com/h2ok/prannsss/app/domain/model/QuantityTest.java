package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class QuantityTest {

    @Test
    public void parsesDecimalsIntoMilliUnits() {
        assertEquals(18_900L, Quantity.parse("18.9").getMilli());
        assertEquals(4_000L, Quantity.parse("4").getMilli());
        assertEquals(1L, Quantity.parse("0.001").getMilli());
        assertEquals(250L, Quantity.parse("0.25").getMilli());
        assertEquals(-3_000L, Quantity.parse("-3").getMilli());
        assertEquals(-500L, Quantity.parse("-0.5").getMilli());
        assertEquals(2_000L, Quantity.parse(" 2 ").getMilli());
    }

    @Test
    public void rejectsGarbageAndMoreThanThreeDecimals() {
        String[] bad = {"1.2345", "abc", "", "1.", ".5", "1,5", "--1", "1.2.3", "1e3"};
        for (String text : bad) {
            assertThrows(text, IllegalArgumentException.class, () -> Quantity.parse(text));
        }
    }

    @Test
    public void parseRejectsNull() {
        assertThrows(NullPointerException.class, () -> Quantity.parse(null));
    }

    @Test
    public void formatsWithoutTrailingZeros() {
        assertEquals("18.9", Quantity.ofMilli(18_900L).toPlainString());
        assertEquals("4", Quantity.ofUnits(4).toPlainString());
        assertEquals("0.25", Quantity.ofMilli(250L).toPlainString());
        assertEquals("-3", Quantity.ofUnits(-3).toPlainString());
        assertEquals("0.001", Quantity.ofMilli(1L).toPlainString());
        assertEquals("-0.5", Quantity.ofMilli(-500L).toPlainString());
        assertEquals("0.01", Quantity.ofMilli(10L).toPlainString());
        assertEquals("0", Quantity.ZERO.toPlainString());
    }

    @Test
    public void parseAndFormatRoundTrip() {
        for (String text : new String[] {"18.9", "4", "0.25", "-3", "0.001", "-0.5", "1234.567"}) {
            assertEquals(text, Quantity.parse(text).toPlainString());
        }
    }

    @Test
    public void unitFactoryMatchesMilliFactory() {
        assertEquals(Quantity.ofMilli(2_000L), Quantity.ofUnits(2));
    }

    @Test
    public void addsAndSubtractsExactly() {
        assertEquals("19", Quantity.parse("18.9").plus(Quantity.parse("0.1")).toPlainString());
        assertEquals("18.8", Quantity.parse("18.9").minus(Quantity.parse("0.1")).toPlainString());
        assertEquals("-0.1", Quantity.ZERO.minus(Quantity.parse("0.1")).toPlainString());
    }

    @Test
    public void multipliesByCountExactly() {
        assertEquals(56_700L, Quantity.parse("18.9").times(3).getMilli());
        assertTrue(Quantity.parse("18.9").times(0).isZero());
        assertEquals(-18_900L, Quantity.parse("18.9").times(-1).getMilli());
    }

    @Test
    public void negatesAndReportsSign() {
        Quantity three = Quantity.ofUnits(3);
        assertEquals(Quantity.ofUnits(-3), three.negate());
        assertTrue(three.negate().isNegative());
        assertFalse(three.isNegative());
        assertTrue(three.isPositive());
        assertFalse(Quantity.ZERO.isPositive());
        assertTrue(Quantity.ZERO.isZero());
        assertFalse(three.isZero());
    }

    @Test
    public void comparesByAmount() {
        assertTrue(Quantity.parse("18.9").compareTo(Quantity.parse("4")) > 0);
        assertTrue(Quantity.parse("-3").compareTo(Quantity.ZERO) < 0);
        assertEquals(0, Quantity.parse("1.5").compareTo(Quantity.ofMilli(1_500L)));
    }

    @Test
    public void equalsAndHashCodeUseAmount() {
        Quantity a = Quantity.parse("1.5");
        Quantity b = Quantity.ofMilli(1_500L);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, Quantity.parse("1.6"));
    }

    @Test
    public void toStringShowsPlainAmount() {
        assertEquals("Quantity{18.9}", Quantity.parse("18.9").toString());
    }
}
