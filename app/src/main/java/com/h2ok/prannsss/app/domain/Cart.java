package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * An immutable counter cart. Lines are identified by what they sell (kind plus
 * {@link CartLine#getRefId()}), so adding the same product again raises its count. Every change
 * returns a new cart; the order in which products were first added is preserved. Removing a
 * product and adding it again puts it at the end.
 */
public final class Cart {

    /**
     * Most different products one sale may hold. The Firestore rules check each sale's line total
     * without loops, which caps an order at this many lines.
     */
    public static final int MAX_LINES = 6;

    private static final Cart EMPTY = new Cart(Collections.emptyMap());

    private final Map<String, CartLine> byKey;

    private Cart(Map<String, CartLine> byKey) {
        this.byKey = byKey;
    }

    /**
     * Returns the empty cart.
     *
     * @return a cart with no lines
     */
    @NonNull
    public static Cart empty() {
        return EMPTY;
    }

    /**
     * Tells whether the product can go in the cart: it is already there, or there is room for one
     * more line.
     *
     * @param line the product, required
     * @return true when adding it keeps the cart within {@link #MAX_LINES}
     */
    public boolean canAdd(@NonNull CartLine line) {
        return byKey.containsKey(keyOf(Objects.requireNonNull(line, "line")))
                || byKey.size() < MAX_LINES;
    }

    /**
     * Adds the line's count to the cart: a new line if the product is not there, otherwise the
     * existing line's count goes up by the line's count. Use {@code CartLine.refill(s, t, 1)} to add
     * one more.
     *
     * @param line the product and the count to add, required
     * @return the new cart
     * @throws ArithmeticException if the count overflows
     */
    @NonNull
    public Cart add(@NonNull CartLine line) {
        Objects.requireNonNull(line, "line");
        Map<String, CartLine> copy = new LinkedHashMap<>(byKey);
        copy.merge(keyOf(line), line, (a, b) -> withCount(a, Math.addExact(a.getCount(), b.getCount())));
        return new Cart(copy);
    }

    /**
     * Takes one unit off the product; the line disappears when its count reaches zero. Does nothing
     * when the product is not in the cart.
     *
     * @param line any line of the product (its count is ignored), required
     * @return the new cart
     */
    @NonNull
    public Cart decrement(@NonNull CartLine line) {
        String key = keyOf(Objects.requireNonNull(line, "line"));
        CartLine existing = byKey.get(key);
        if (existing == null) {
            return this;
        }
        Map<String, CartLine> copy = new LinkedHashMap<>(byKey);
        if (existing.getCount() == 1) {
            copy.remove(key);
        } else {
            copy.put(key, withCount(existing, existing.getCount() - 1));
        }
        return new Cart(copy);
    }

    /**
     * Removes the whole line of a product, whatever its count.
     *
     * @param line any line of the product (its count is ignored), required
     * @return the new cart
     */
    @NonNull
    public Cart remove(@NonNull CartLine line) {
        String key = keyOf(Objects.requireNonNull(line, "line"));
        if (!byKey.containsKey(key)) {
            return this;
        }
        Map<String, CartLine> copy = new LinkedHashMap<>(byKey);
        copy.remove(key);
        return new Cart(copy);
    }

    /**
     * Empties the cart.
     *
     * @return the empty cart
     */
    @NonNull
    public Cart clear() {
        return EMPTY;
    }

    /**
     * Returns how many units of a product are in the cart.
     *
     * @param line any line of the product (its count is ignored), required
     * @return the count, 0 when absent
     */
    public int countOf(@NonNull CartLine line) {
        CartLine existing = byKey.get(keyOf(Objects.requireNonNull(line, "line")));
        return existing == null ? 0 : existing.getCount();
    }

    /**
     * Tells whether the cart has no lines.
     *
     * @return true when empty
     */
    public boolean isEmpty() {
        return byKey.isEmpty();
    }

    /**
     * Returns the lines in the order products were first added.
     *
     * @return an unmodifiable list of lines, each with its total count
     */
    @NonNull
    public List<CartLine> lines() {
        return List.copyOf(new ArrayList<>(byKey.values()));
    }

    /**
     * Returns the number of units across all lines.
     *
     * @return the sum of the line counts
     */
    public int totalCount() {
        int sum = 0;
        for (CartLine line : byKey.values()) {
            sum = Math.addExact(sum, line.getCount());
        }
        return sum;
    }

    private static String keyOf(CartLine line) {
        return line.getKind() + ":" + line.getRefId();
    }

    private static CartLine withCount(CartLine line, int count) {
        return line.getKind() == LineKind.REFILL
                ? CartLine.refill(line.getSizeId(), line.getWaterTypeId(), count)
                : CartLine.addon(line.getAddonId(), count);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Cart)) {
            return false;
        }
        return lines().equals(((Cart) o).lines());
    }

    @Override
    public int hashCode() {
        return lines().hashCode();
    }

    @Override
    public String toString() {
        return "Cart" + lines();
    }
}
