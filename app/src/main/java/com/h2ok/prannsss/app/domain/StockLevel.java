package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.InventoryItem;

import java.util.Objects;

/** Whether an inventory item is fine or under its reorder level. */
public enum StockLevel {

    /** At or above the reorder level. */
    OK,
    /** Below the reorder level. */
    LOW;

    private static final int FULL_PERCENT = 100;
    private static final long FULL_BAR_FACTOR = 2L;

    /**
     * Returns the level of an item.
     *
     * @param item the item, required
     * @return LOW when the item is low, else OK
     */
    @NonNull
    public static StockLevel of(@NonNull InventoryItem item) {
        return Objects.requireNonNull(item, "item").isLow() ? LOW : OK;
    }

    /**
     * Returns a progress bar value: on hand relative to twice the reorder level, clamped to 0..100.
     * With a reorder level of zero the bar is full when anything is on hand and empty otherwise.
     *
     * @param item the item, required
     * @return a percentage from 0 to 100
     */
    public static int fillPercent(@NonNull InventoryItem item) {
        Objects.requireNonNull(item, "item");
        long onHand = item.getOnHand().getMilli();
        long reorder = item.getReorderLevel().getMilli();
        if (reorder == 0L) {
            return onHand > 0L ? FULL_PERCENT : 0;
        }
        if (onHand <= 0L) {
            return 0;
        }
        long full = Math.multiplyExact(reorder, FULL_BAR_FACTOR);
        if (onHand >= full) {
            return FULL_PERCENT;
        }
        return (int) (Math.multiplyExact(onHand, (long) FULL_PERCENT) / full);
    }
}
