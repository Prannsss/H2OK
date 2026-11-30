package com.h2ok.prannsss.app.ui.owner.counter;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Objects;

/** The cart as shown on screen: priced entries, the item count and the subtotal. */
public final class CartSummary {

    private static final CartSummary EMPTY = new CartSummary(List.of());

    private final List<CartEntry> entries;
    private final long totalCentavos;
    private final int itemCount;

    /**
     * Creates a summary.
     *
     * @param entries the priced lines in the order they were added
     */
    public CartSummary(@NonNull List<CartEntry> entries) {
        this.entries = List.copyOf(Objects.requireNonNull(entries, "entries"));
        long total = 0L;
        int count = 0;
        for (CartEntry entry : this.entries) {
            total = Math.addExact(total, entry.getLineTotalCentavos());
            count = Math.addExact(count, entry.getCount());
        }
        this.totalCentavos = total;
        this.itemCount = count;
    }

    /** Returns the summary of an empty cart. */
    @NonNull
    public static CartSummary empty() {
        return EMPTY;
    }

    /** Returns the priced lines. */
    @NonNull
    public List<CartEntry> getEntries() {
        return entries;
    }

    /** Returns the sum of all lines in centavos. */
    public long getTotalCentavos() {
        return totalCentavos;
    }

    /** Returns the number of units across all lines. */
    public int getItemCount() {
        return itemCount;
    }

    /** Returns true when nothing is in the cart. */
    public boolean isEmpty() {
        return entries.isEmpty();
    }

    /**
     * Returns how many units of a product are in the cart.
     *
     * @param refId the product reference id
     * @return the count, 0 when absent
     */
    public int countOf(@NonNull String refId) {
        for (CartEntry entry : entries) {
            if (entry.getLine().getRefId().equals(refId)) {
                return entry.getCount();
            }
        }
        return 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof CartSummary && entries.equals(((CartSummary) o).entries);
    }

    @Override
    public int hashCode() {
        return entries.hashCode();
    }

    @NonNull
    @Override
    public String toString() {
        return "CartSummary{" + entries + ", total=" + totalCentavos + '}';
    }
}
