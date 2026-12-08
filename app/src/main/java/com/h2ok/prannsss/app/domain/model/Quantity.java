package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An exact amount stored as thousandths of a unit (milli-units), so 18.9 L is stored as 18900.
 * No floating point is used. Immutable.
 */
public final class Quantity implements Comparable<Quantity> {

    /** Milli-units in one whole unit. */
    private static final long MILLI_PER_UNIT = 1_000L;
    /** Digits allowed after the decimal point. */
    private static final int DECIMAL_DIGITS = 3;
    /** Optional minus sign, whole part, optional fraction of 1 to 3 digits. */
    private static final Pattern FORMAT = Pattern.compile("(-?)([0-9]+)(?:\\.([0-9]{1," + DECIMAL_DIGITS + "}))?");

    /** The zero quantity. */
    public static final Quantity ZERO = new Quantity(0L);

    private final long milli;

    private Quantity(long milli) {
        this.milli = milli;
    }

    /**
     * Creates a quantity from milli-units.
     *
     * @param milli the amount in thousandths of a unit
     * @return the quantity
     */
    public static Quantity ofMilli(long milli) {
        return new Quantity(milli);
    }

    /**
     * Creates a quantity from whole units.
     *
     * @param units the whole units, for example 4 for four liters
     * @return the quantity
     * @throws ArithmeticException if the value does not fit in a long
     */
    public static Quantity ofUnits(long units) {
        return new Quantity(Math.multiplyExact(units, MILLI_PER_UNIT));
    }

    /**
     * Parses a decimal text such as {@code 18.9}, {@code 4} or {@code -3}.
     *
     * @param text the text, required, at most three decimal places
     * @return the quantity
     * @throws IllegalArgumentException if the text is not a number with at most three decimals
     */
    public static Quantity parse(@NonNull String text) {
        Objects.requireNonNull(text, "text");
        Matcher m = FORMAT.matcher(text.trim());
        if (!m.matches()) {
            throw new IllegalArgumentException("Not a quantity: " + text);
        }
        long whole = Long.parseLong(m.group(2));
        String fraction = m.group(3) == null ? "" : m.group(3);
        long fractionMilli = fraction.isEmpty()
                ? 0L
                : Long.parseLong(fraction + "000".substring(fraction.length()));
        long magnitude = Math.addExact(Math.multiplyExact(whole, MILLI_PER_UNIT), fractionMilli);
        return new Quantity("-".equals(m.group(1)) ? -magnitude : magnitude);
    }

    /**
     * Returns the amount in milli-units.
     *
     * @return thousandths of a unit
     */
    public long getMilli() {
        return milli;
    }

    /**
     * Adds another quantity.
     *
     * @param other the amount to add, required
     * @return the sum
     */
    public Quantity plus(@NonNull Quantity other) {
        return new Quantity(Math.addExact(milli, Objects.requireNonNull(other, "other").milli));
    }

    /**
     * Subtracts another quantity.
     *
     * @param other the amount to subtract, required
     * @return the difference
     */
    public Quantity minus(@NonNull Quantity other) {
        return new Quantity(Math.subtractExact(milli, Objects.requireNonNull(other, "other").milli));
    }

    /**
     * Multiplies by a whole count, for example pieces per sale.
     *
     * @param count the count to multiply by
     * @return the product
     */
    public Quantity times(long count) {
        return new Quantity(Math.multiplyExact(milli, count));
    }

    /**
     * Returns the opposite amount.
     *
     * @return this quantity with the sign flipped
     */
    public Quantity negate() {
        return new Quantity(Math.negateExact(milli));
    }

    /**
     * Tells whether the amount is below zero.
     *
     * @return true for a negative amount
     */
    public boolean isNegative() {
        return milli < 0;
    }

    /**
     * Tells whether the amount is above zero.
     *
     * @return true for a positive amount
     */
    public boolean isPositive() {
        return milli > 0;
    }

    /**
     * Tells whether the amount is zero.
     *
     * @return true for zero
     */
    public boolean isZero() {
        return milli == 0;
    }

    /**
     * Formats the amount without trailing zeros.
     *
     * @return for example {@code 18.9}, {@code 4}, {@code 0.25} or {@code -3}
     */
    @NonNull
    public String toPlainString() {
        String sign = milli < 0 ? "-" : "";
        long whole = Math.abs(milli / MILLI_PER_UNIT);
        long fraction = Math.abs(milli % MILLI_PER_UNIT);
        if (fraction == 0) {
            return sign + whole;
        }
        String digits = Long.toString(fraction + MILLI_PER_UNIT).substring(1);
        int end = digits.length();
        while (digits.charAt(end - 1) == '0') {
            end--;
        }
        return sign + whole + "." + digits.substring(0, end);
    }

    @Override
    public int compareTo(@NonNull Quantity other) {
        return Long.compare(milli, Objects.requireNonNull(other, "other").milli);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Quantity)) {
            return false;
        }
        return milli == ((Quantity) o).milli;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(milli);
    }

    @Override
    public String toString() {
        return "Quantity{" + toPlainString() + "}";
    }
}
