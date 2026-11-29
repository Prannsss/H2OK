package com.h2ok.prannsss.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MoneyTest {

    private static final String PESO = "₱";

    @Test
    public void ofPesosConvertsToCentavos() {
        assertEquals(3000L, Money.ofPesos(30));
        assertEquals(0L, Money.ofPesos(0));
        assertEquals(-500L, Money.ofPesos(-5));
        assertEquals(Long.MAX_VALUE - 7, Money.ofPesos(Long.MAX_VALUE / 100));
    }

    @Test(expected = ArithmeticException.class)
    public void ofPesosOverflowThrows() {
        Money.ofPesos(Long.MAX_VALUE / 100 + 1);
    }

    @Test
    public void ofPesosAndCentavos() {
        assertEquals(6500L, Money.of(65, 0));
        assertEquals(3550L, Money.of(35, 50));
        assertEquals(99L, Money.of(0, 99));
        assertEquals(-3550L, Money.of(-35, 50));
        assertEquals(-3500L, Money.of(-35, 0));
    }

    @Test(expected = IllegalArgumentException.class)
    public void ofRejectsNegativeCentavos() {
        Money.of(1, -1);
    }

    @Test(expected = IllegalArgumentException.class)
    public void ofRejectsCentavosAbove99() {
        Money.of(1, 100);
    }

    @Test
    public void ofAcceptsMaxPesosWithZeroCentavos() {
        assertEquals(Long.MAX_VALUE / 100 * 100, Money.of(Long.MAX_VALUE / 100, 0));
    }

    @Test(expected = ArithmeticException.class)
    public void ofOverflowWithCentavosThrows() {
        Money.of(Long.MAX_VALUE / 100, 99);
    }

    @Test(expected = ArithmeticException.class)
    public void ofNegativeOverflowThrows() {
        Money.of(Long.MIN_VALUE / 100 - 1, 0);
    }

    @Test
    public void timesMultipliesUnitPrice() {
        assertEquals(9000L, Money.times(3000L, 3));
        assertEquals(0L, Money.times(1000L, 0));
    }

    @Test(expected = IllegalArgumentException.class)
    public void timesRejectsNegativeQuantity() {
        Money.times(3000L, -1);
    }

    @Test(expected = ArithmeticException.class)
    public void timesOverflowThrows() {
        Money.times(Long.MAX_VALUE, 2);
    }

    @Test
    public void sumAddsAmounts() {
        assertEquals(0L, Money.sum());
        assertEquals(6000L, Money.sum(3000L, 1000L, 1000L, 1000L));
    }

    @Test(expected = ArithmeticException.class)
    public void sumOverflowThrows() {
        Money.sum(Long.MAX_VALUE, 1L);
    }

    @Test
    public void specExampleThreeRefillsWithDelivery() {
        // 3 x PHP 30 refills + 3 x PHP 10 delivery = PHP 120
        long total = Money.sum(Money.times(Money.ofPesos(30), 3), Money.times(Money.ofPesos(10), 3));
        assertEquals(12000L, total);
    }

    @Test
    public void specExampleTwoRefillsPlusCap() {
        // 2 x PHP 30 + PHP 5 cap = PHP 65
        long total = Money.sum(Money.times(Money.ofPesos(30), 2), Money.ofPesos(5));
        assertEquals(6500L, total);
    }

    @Test
    public void parseWholePesos() {
        assertEquals(10000L, Money.parse("100"));
        assertEquals(0L, Money.parse("0"));
        assertEquals(700L, Money.parse("007"));
    }

    @Test
    public void parseDecimals() {
        assertEquals(10050L, Money.parse("100.5"));
        assertEquals(10050L, Money.parse("100.50"));
        assertEquals(5L, Money.parse("0.05"));
        assertEquals(10L, Money.parse("0.10"));
    }

    @Test
    public void parseThousandsSeparators() {
        assertEquals(125000L, Money.parse("1,250"));
        assertEquals(125050L, Money.parse("1,250.5"));
        assertEquals(125000L, Money.parse("1,250.00"));
        assertEquals(1234567800L, Money.parse("12,345,678"));
    }

    @Test
    public void parseWithPesoSignAndWhitespace() {
        assertEquals(125000L, Money.parse(PESO + "1,250.00"));
        assertEquals(6500L, Money.parse(" 65 "));
        assertEquals(6500L, Money.parse(PESO + " 65"));
    }

    @Test
    public void parseLargestRepresentableAmount() {
        assertEquals(Long.MAX_VALUE, Money.parse("92233720368547758.07"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsOutOfRangeAmount() {
        Money.parse("92233720368547758.08");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsHugeNumber() {
        Money.parse("99999999999999999999999");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsNull() {
        Money.parse(null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsEmpty() {
        Money.parse("");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsBlank() {
        Money.parse("   ");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsThreeDecimals() {
        Money.parse("100.505");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsLetters() {
        Money.parse("abc");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsTrailingLetters() {
        Money.parse("10 pesos");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsMultipleDots() {
        Money.parse("1.2.3");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsNegativeSign() {
        Money.parse("-5");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsNegativeSignAfterPeso() {
        Money.parse(PESO + "-5");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsPlusSign() {
        Money.parse("+5");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsTrailingDot() {
        Money.parse("5.");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsLeadingDot() {
        Money.parse(".5");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsMisplacedCommas() {
        Money.parse("12,34");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsLongGroup() {
        Money.parse("1,2345");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsDoubledComma() {
        Money.parse("1,,000");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsScientificNotation() {
        Money.parse("1e3");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsOverflowingWholePesos() {
        Money.parse("92233720368547759");
    }
}
