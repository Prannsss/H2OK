package com.h2ok.prannsss.app.core;

import androidx.annotation.NonNull;

import java.math.BigInteger;

/**
 * Formats centavo amounts for display and export. Output does not depend on the
 * device locale: grouping and decimal separators are fixed.
 */
public final class PesoFormatter {

    /** Peso sign, written as an escape so the source stays ASCII. */
    public static final String PESO_SIGN = "\u20b1";

    private static final int GROUP_SIZE = 3;
    private static final int TWO_DIGIT_THRESHOLD = 10;

    private static final BigInteger HUNDRED = BigInteger.valueOf(Money.CENTAVOS_PER_PESO);

    private PesoFormatter() {
    }

    /**
     * Formats for display: peso sign, comma-grouped pesos, and for example
     * 234000 gives 2,340 and -3500 gives -35 (sign first). Two decimals are shown only when
     * the centavo part is non-zero.
     *
     * @param centavos amount in centavos
     * @return the formatted string
     */
    @NonNull
    public static String format(long centavos) {
        BigInteger value = BigInteger.valueOf(centavos);
        String sign = value.signum() < 0 ? "-" : "";
        BigInteger abs = value.abs();
        BigInteger[] parts = abs.divideAndRemainder(HUNDRED);
        StringBuilder sb = new StringBuilder(sign).append(PESO_SIGN).append(group(parts[0]));
        int cents = parts[1].intValue();
        if (cents != 0) {
            sb.append('.').append(twoDigits(cents));
        }
        return sb.toString();
    }

    /**
     * Like {@link #format(long)} but positive amounts get a leading {@code +},
     * for example 3500 gives +35 with the peso sign after the plus. Zero is shown without a sign.
     *
     * @param centavos amount in centavos
     * @return the formatted string
     */
    @NonNull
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
    @NonNull
    public static String formatPlain(long centavos) {
        BigInteger value = BigInteger.valueOf(centavos);
        String sign = value.signum() < 0 ? "-" : "";
        BigInteger[] parts = value.abs().divideAndRemainder(HUNDRED);
        return sign + parts[0].toString() + "." + twoDigits(parts[1].intValue());
    }

    /** Groups digits in threes with commas, e.g. 2340 becomes "2,340". */
    private static String group(BigInteger wholePesos) {
        String digits = wholePesos.toString();
        StringBuilder sb = new StringBuilder(digits.length() + digits.length() / GROUP_SIZE);
        int first = digits.length() % GROUP_SIZE;
        if (first == 0) {
            first = GROUP_SIZE;
        }
        sb.append(digits, 0, first);
        for (int i = first; i < digits.length(); i += GROUP_SIZE) {
            sb.append(',').append(digits, i, i + GROUP_SIZE);
        }
        return sb.toString();
    }

    private static String twoDigits(int cents) {
        return cents < TWO_DIGIT_THRESHOLD ? "0" + cents : Integer.toString(cents);
    }
}
