package com.h2ok.prannsss.app.core;

import androidx.annotation.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Money arithmetic helpers. All amounts are {@code long} centavos (PHP 1.00 = 100).
 * No floating point is used anywhere. Overflow is reported with
 * {@link ArithmeticException} from the exact-math operations.
 */
public final class Money {

    /** Centavos per peso. */
    public static final long CENTAVOS_PER_PESO = 100L;

    private static final int MAX_CENTAVO_PART = 99;
    private static final int TENTHS_TO_CENTAVOS = 10;
    private static final String PESO_SIGN = "\u20b1";

    /**
     * Accepts an optional leading peso sign, an integer part with either plain digits or
     * comma thousands groups, and an optional one- or two-digit decimal part.
     */
    private static final Pattern INPUT_PATTERN =
            Pattern.compile("^([0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\.([0-9]{1,2}))?$");

    private Money() {
    }

    /**
     * Converts whole pesos to centavos.
     *
     * @param pesos whole peso amount, may be negative
     * @return the amount in centavos
     * @throws ArithmeticException if the result overflows a {@code long}
     */
    public static long ofPesos(long pesos) {
        return Math.multiplyExact(pesos, CENTAVOS_PER_PESO);
    }

    /**
     * Builds an amount from pesos and centavos. The sign comes from {@code pesos}:
     * {@code of(-35, 50)} is -PHP 35.50 (-3550 centavos).
     *
     * @param pesos whole pesos, may be negative
     * @param centavos fractional part, 0 through 99
     * @return the amount in centavos
     * @throws IllegalArgumentException if centavos is outside 0..99
     * @throws ArithmeticException if the result overflows a {@code long}
     */
    public static long of(long pesos, int centavos) {
        if (centavos < 0 || centavos > MAX_CENTAVO_PART) {
            throw new IllegalArgumentException("centavos must be 0.." + MAX_CENTAVO_PART + ": " + centavos);
        }
        long whole = Math.multiplyExact(pesos, CENTAVOS_PER_PESO);
        return pesos < 0
                ? Math.subtractExact(whole, centavos)
                : Math.addExact(whole, centavos);
    }

    /**
     * Multiplies a unit price by a quantity.
     *
     * @param unitCentavos price of one unit, in centavos
     * @param qty number of units, must be zero or more
     * @return the total in centavos
     * @throws IllegalArgumentException if qty is negative
     * @throws ArithmeticException if the result overflows a {@code long}
     */
    public static long times(long unitCentavos, int qty) {
        if (qty < 0) {
            throw new IllegalArgumentException("qty must be >= 0: " + qty);
        }
        return Math.multiplyExact(unitCentavos, (long) qty);
    }

    /**
     * Adds amounts together.
     *
     * @param amounts amounts in centavos; an empty list sums to 0
     * @return the total in centavos
     * @throws ArithmeticException if the result overflows a {@code long}
     */
    public static long sum(long... amounts) {
        long total = 0L;
        for (long amount : amounts) {
            total = Math.addExact(total, amount);
        }
        return total;
    }

    /**
     * Parses user-typed money input such as {@code "100"}, {@code "100.5"},
     * {@code "1,250.00"} or {@code "\u20b11,250"}. Surrounding whitespace is ignored.
     * Negative amounts, a plus sign, more than two decimals, letters, and a bare
     * leading or trailing dot are rejected.
     *
     * @param input text to parse
     * @return the amount in centavos
     * @throws IllegalArgumentException if the input is null, malformed, or out of range
     */
    public static long parse(@Nullable String input) {
        if (input == null) {
            throw new IllegalArgumentException("input is null");
        }
        String s = input.trim();
        if (s.startsWith(PESO_SIGN)) {
            s = s.substring(1).trim();
        }
        if (s.isEmpty()) {
            throw new IllegalArgumentException("empty amount");
        }
        Matcher m = INPUT_PATTERN.matcher(s);
        if (!m.matches()) {
            throw new IllegalArgumentException("invalid amount: \"" + input + "\"");
        }
        String wholeText = m.group(1).replace(",", "");
        String fractionText = m.group(2);
        try {
            long pesos = Long.parseLong(wholeText);
            int centavos = 0;
            if (fractionText != null) {
                centavos = Integer.parseInt(fractionText);
                if (fractionText.length() == 1) {
                    centavos *= TENTHS_TO_CENTAVOS;
                }
            }
            return of(pesos, centavos);
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("amount out of range: \"" + input + "\"", e);
        }
    }
}
