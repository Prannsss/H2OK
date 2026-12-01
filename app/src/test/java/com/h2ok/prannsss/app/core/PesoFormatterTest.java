package com.h2ok.prannsss.app.core;

import static org.junit.Assert.assertEquals;

import java.util.Locale;
import org.junit.After;
import org.junit.Test;

public class PesoFormatterTest {

    private static final String PESO = "₱";

    private Locale originalLocale;

    @After
    public void restoreLocale() {
        if (originalLocale != null) {
            Locale.setDefault(originalLocale);
            originalLocale = null;
        }
    }

    @Test
    public void formatWholePesosAlwaysShowTwoDecimals() {
        assertEquals(PESO + "0.00", PesoFormatter.format(0L));
        assertEquals(PESO + "1.00", PesoFormatter.format(100L));
        assertEquals(PESO + "35.00", PesoFormatter.format(3500L));
        assertEquals(PESO + "2,340.00", PesoFormatter.format(234000L));
    }

    @Test
    public void formatWithCentavosShowsTwoDecimals() {
        assertEquals(PESO + "2,340.50", PesoFormatter.format(234050L));
        assertEquals(PESO + "0.05", PesoFormatter.format(5L));
        assertEquals(PESO + "0.50", PesoFormatter.format(50L));
        assertEquals(PESO + "1.01", PesoFormatter.format(101L));
    }

    @Test
    public void formatGroupsThousands() {
        assertEquals(PESO + "1,000.00", PesoFormatter.format(100000L));
        assertEquals(PESO + "12,345.00", PesoFormatter.format(1234500L));
        assertEquals(PESO + "123,456.00", PesoFormatter.format(12345600L));
        assertEquals(PESO + "1,234,567.89", PesoFormatter.format(123456789L));
    }

    @Test
    public void formatNegativeAmounts() {
        assertEquals("-" + PESO + "35.00", PesoFormatter.format(-3500L));
        assertEquals("-" + PESO + "1,250.75", PesoFormatter.format(-125075L));
        assertEquals("-" + PESO + "0.05", PesoFormatter.format(-5L));
    }

    @Test
    public void formatExtremeValuesWithoutCrashing() {
        assertEquals(PESO + "92,233,720,368,547,758.07", PesoFormatter.format(Long.MAX_VALUE));
        assertEquals("-" + PESO + "92,233,720,368,547,758.08", PesoFormatter.format(Long.MIN_VALUE));
    }

    @Test
    public void formatIgnoresDefaultLocale() {
        originalLocale = Locale.getDefault();
        Locale.setDefault(Locale.forLanguageTag("de-DE"));
        assertEquals(PESO + "2,340.50", PesoFormatter.format(234050L));
        Locale.setDefault(Locale.forLanguageTag("ar-EG"));
        assertEquals(PESO + "2,340.50", PesoFormatter.format(234050L));
        assertEquals("2340.50", PesoFormatter.formatPlain(234050L));
    }

    @Test
    public void formatWithSignAddsPlusForPositive() {
        assertEquals("+" + PESO + "35.00", PesoFormatter.formatWithSign(3500L));
        assertEquals("+" + PESO + "0.05", PesoFormatter.formatWithSign(5L));
        assertEquals("+" + PESO + "92,233,720,368,547,758.07",
                PesoFormatter.formatWithSign(Long.MAX_VALUE));
    }

    @Test
    public void formatWithSignZeroAndNegative() {
        assertEquals(PESO + "0.00", PesoFormatter.formatWithSign(0L));
        assertEquals("-" + PESO + "35.00", PesoFormatter.formatWithSign(-3500L));
        assertEquals("-" + PESO + "92,233,720,368,547,758.08",
                PesoFormatter.formatWithSign(Long.MIN_VALUE));
    }

    @Test
    public void formatPlainForCsv() {
        assertEquals("2340.00", PesoFormatter.formatPlain(234000L));
        assertEquals("35.05", PesoFormatter.formatPlain(3505L));
        assertEquals("-35.50", PesoFormatter.formatPlain(-3550L));
        assertEquals("0.00", PesoFormatter.formatPlain(0L));
        assertEquals("0.05", PesoFormatter.formatPlain(5L));
        assertEquals("1234567.89", PesoFormatter.formatPlain(123456789L));
    }

    @Test
    public void formatPlainExtremeValues() {
        assertEquals("92233720368547758.07", PesoFormatter.formatPlain(Long.MAX_VALUE));
        assertEquals("-92233720368547758.08", PesoFormatter.formatPlain(Long.MIN_VALUE));
    }
}
