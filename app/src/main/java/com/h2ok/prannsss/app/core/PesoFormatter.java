package com.h2ok.prannsss.app.core;

import java.math.BigInteger;

/**
 * Formats centavo amounts for display and export. Output does not depend on the
 * device locale: grouping and decimal separators are fixed.
 */
public final class PesoFormatter {

    /** Peso sign, written as an escape so the source stays ASCII. */
    private static final String PESO = "₱";

    private static final BigInteger HUNDRED = BigInteger.valueOf(Money.CENTAVOS_PER_PESO);

    private PesoFormatter() {
    }

    /**
     * Formats for display, e.g. {@code "₱2,340"}, {@code "₱2,340.50"},
     * {@code "₱0"}, {@code "-₱35"}. Two decimals are shown only when the
     * centavo part is non-zero.
     *
     * @param centavos amount in centavos
     * @return the formatted string
     */
    public static String format(long centavos) {
        BigInteger value = BigInteger.valueOf(centavos);
        String sign = value.signum() < 0 ? "-" : "";
        BigInteger abs = value.abs();
        BigInteger[] parts = abs.divideAndRemainder(HUNDRED);
        StringBuilder sb = new StringBuilder(sign).append(PESO).append(group(parts[0]));
        int cents = parts[1].intValue();
        if (cents != 0) {
            sb.append('.').append(twoDigits(cents));
        }
        return sb.toString();
    }

    /**
     * Like {@link #format(long)} but positive amounts get a leading {@code +},
     * e.g. {@code "+₱35"}. Zero is shown without a sign.
     *
     * @param centavos amount in centavos
     * @return the formatted string
     */
    public static String formatWithSign(long centavos) {
        if (centavos > 0) {
            return "+" + format(centavos);
        }
        return format(centavos);
    }

    /**
     * Plain decimal for CSV export: no symbol, no grouping, always two decimals,
     * e.g. {@code "2340.00"} or {@code "-35.50"}.
     *
     * @param centavos amount in centavos
     * @return the formatted string
     */
    public static String formatPlain(long centavos) {
        BigInteger value = BigInteger.valueOf(centavos);
        String sign = value.signum() < 0 ? "-" : "";
        BigInteger[] parts = value.abs().divideAndRemainder(HUNDRED);
        return sign + parts[0].toString() + "." + twoDigits(parts[1].intValue());
    }

    /** Groups digits in threes with commas, e.g. 2340 becomes "2,340". */
    private static String group(BigInteger wholePesos) {
        String digits = wholePesos.toString();
        StringBuilder sb = new StringBuilder(digits.length() + digits.length() / 3);
        int first = digits.length() % 3;
        if (first == 0) {
            first = 3;
        }
        sb.append(digits, 0, first);
        for (int i = first; i < digits.length(); i += 3) {
            sb.append(',').append(digits, i, i + 3);
        }
        return sb.toString();
    }

    private static String twoDigits(int cents) {
        return cents < 10 ? "0" + cents : Integer.toString(cents);
    }
}
