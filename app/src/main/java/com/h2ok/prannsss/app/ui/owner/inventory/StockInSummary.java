package com.h2ok.prannsss.app.ui.owner.inventory;

import androidx.annotation.NonNull;

import java.util.Objects;

/** The most recent stock in across all items: which item and how many days ago. Immutable. */
public final class StockInSummary {

    private final String itemName;
    private final long daysAgo;

    /**
     * Creates a summary.
     *
     * @param itemName the item that was stocked in, required
     * @param daysAgo whole calendar days since then, zero for today
     */
    public StockInSummary(@NonNull String itemName, long daysAgo) {
        this.itemName = Objects.requireNonNull(itemName, "itemName");
        if (daysAgo < 0) {
            throw new IllegalArgumentException("daysAgo must be >= 0: " + daysAgo);
        }
        this.daysAgo = daysAgo;
    }

    /**
     * Returns the item name.
     *
     * @return the name
     */
    @NonNull
    public String getItemName() {
        return itemName;
    }

    /**
     * Returns how long ago the stock in was.
     *
     * @return calendar days, zero for today
     */
    public long getDaysAgo() {
        return daysAgo;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof StockInSummary)) {
            return false;
        }
        StockInSummary other = (StockInSummary) o;
        return daysAgo == other.daysAgo && itemName.equals(other.itemName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(itemName, daysAgo);
    }

    @NonNull
    @Override
    public String toString() {
        return "StockInSummary{" + itemName + ", " + daysAgo + " days ago}";
    }
}
