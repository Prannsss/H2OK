package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;

import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An order number. Either assigned ({@code WR-0042}, from the station counter) or pending
 * ({@code OFF-4F7K2Q}, made on the device until a real number can be assigned). Immutable.
 */
public final class OrderNumber {

    private static final String ASSIGNED_PREFIX = "WR-";
    private static final String PENDING_PREFIX = "OFF-";
    private static final int PAD_WIDTH = 4;
    private static final int PENDING_LENGTH = 6;
    private static final String PENDING_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final Pattern ASSIGNED_FORMAT = Pattern.compile("WR-([0-9]{4,9})");
    private static final Pattern PENDING_FORMAT = Pattern.compile("OFF-([A-Z0-9]{6})");

    private final String value;
    private final int sequence;

    private OrderNumber(String value, int sequence) {
        this.value = value;
        this.sequence = sequence;
    }

    /**
     * Creates an assigned number.
     *
     * @param sequence the counter value, at least 1
     * @return for example {@code WR-0042}; numbers above 9999 simply get more digits
     * @throws IllegalArgumentException if the sequence is below 1
     */
    @NonNull
    public static OrderNumber assigned(int sequence) {
        if (sequence < 1) {
            throw new IllegalArgumentException("sequence must be >= 1: " + sequence);
        }
        return new OrderNumber(ASSIGNED_PREFIX
                + String.format(Locale.ROOT, "%0" + PAD_WIDTH + "d", sequence), sequence);
    }

    /**
     * Creates a pending number from its six-character suffix.
     *
     * @param suffix six uppercase letters or digits, required
     * @return for example {@code OFF-4F7K2Q}
     * @throws IllegalArgumentException if the suffix is not six uppercase letters or digits
     */
    @NonNull
    public static OrderNumber pending(@NonNull String suffix) {
        Objects.requireNonNull(suffix, "suffix");
        if (!PENDING_FORMAT.matcher(PENDING_PREFIX + suffix).matches()) {
            throw new IllegalArgumentException("pending suffix must be 6 uppercase letters or digits: " + suffix);
        }
        return new OrderNumber(PENDING_PREFIX + suffix, 0);
    }

    /**
     * Creates a pending number with a random suffix.
     *
     * @param random the source of randomness, required (use a seeded one in tests)
     * @return a new pending number
     */
    @NonNull
    public static OrderNumber pendingRandom(@NonNull Random random) {
        Objects.requireNonNull(random, "random");
        StringBuilder suffix = new StringBuilder(PENDING_LENGTH);
        for (int i = 0; i < PENDING_LENGTH; i++) {
            suffix.append(PENDING_ALPHABET.charAt(random.nextInt(PENDING_ALPHABET.length())));
        }
        return pending(suffix.toString());
    }

    /**
     * Parses a stored number ({@code WR-0042} or {@code OFF-4F7K2Q}).
     *
     * @param text the text, required
     * @return the number
     * @throws IllegalArgumentException if the text is neither form
     */
    @NonNull
    public static OrderNumber parse(@NonNull String text) {
        Objects.requireNonNull(text, "text");
        Matcher assigned = ASSIGNED_FORMAT.matcher(text);
        if (assigned.matches()) {
            return assigned(Integer.parseInt(assigned.group(1)));
        }
        Matcher pending = PENDING_FORMAT.matcher(text);
        if (pending.matches()) {
            return pending(pending.group(1));
        }
        throw new IllegalArgumentException("Not an order number: " + text);
    }

    /**
     * Tells whether this number is still temporary.
     *
     * @return true for an {@code OFF-} number
     */
    public boolean isPending() {
        return sequence == 0;
    }

    /**
     * Returns the counter value of an assigned number.
     *
     * @return the sequence, at least 1
     * @throws IllegalStateException if the number is pending
     */
    public int getSequence() {
        if (isPending()) {
            throw new IllegalStateException("A pending number has no sequence: " + value);
        }
        return sequence;
    }

    /**
     * Returns the text to store and show.
     *
     * @return {@code WR-0042} or {@code OFF-4F7K2Q}
     */
    @NonNull
    public String getValue() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderNumber)) {
            return false;
        }
        return value.equals(((OrderNumber) o).value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
