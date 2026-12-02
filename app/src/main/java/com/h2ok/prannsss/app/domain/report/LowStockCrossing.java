package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.InventoryItem;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Finds the items that just dropped under their reorder level (plan decision D6), so the owner is
 * notified once per crossing and not every day. The caller remembers {@link #getLowIds()} and passes
 * it back next time; an item that recovers leaves the set, so a later drop notifies again. Immutable.
 */
public final class LowStockCrossing {

    private final List<InventoryItem> newlyLow;
    private final Set<String> lowIds;

    private LowStockCrossing(List<InventoryItem> newlyLow, Set<String> lowIds) {
        this.newlyLow = List.copyOf(newlyLow);
        this.lowIds = Set.copyOf(lowIds);
    }

    /**
     * Compares the current items with the ones that were low last time.
     *
     * @param previouslyLowIds the ids remembered from the last check, required (may be empty)
     * @param items the current inventory items, required
     * @return the items to notify about and the ids to remember
     */
    @NonNull
    public static LowStockCrossing detect(@NonNull Set<String> previouslyLowIds, @NonNull List<InventoryItem> items) {
        Objects.requireNonNull(previouslyLowIds, "previouslyLowIds");
        Objects.requireNonNull(items, "items");
        List<InventoryItem> newly = new ArrayList<>();
        Set<String> low = new HashSet<>();
        for (InventoryItem item : items) {
            if (!item.isLow()) {
                continue;
            }
            low.add(item.getId());
            if (!previouslyLowIds.contains(item.getId())) {
                newly.add(item);
            }
        }
        return new LowStockCrossing(newly, low);
    }

    /**
     * Returns the items that were not low before and are now: notify about these.
     *
     * @return an unmodifiable list, in the order of the items given
     */
    @NonNull
    public List<InventoryItem> getNewlyLow() {
        return newlyLow;
    }

    /**
     * Returns the ids of every item that is low now: remember these for the next check.
     *
     * @return an unmodifiable set
     */
    @NonNull
    public Set<String> getLowIds() {
        return lowIds;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof LowStockCrossing)) {
            return false;
        }
        LowStockCrossing other = (LowStockCrossing) o;
        return newlyLow.equals(other.newlyLow) && lowIds.equals(other.lowIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(newlyLow, lowIds);
    }

    @NonNull
    @Override
    public String toString() {
        return "LowStockCrossing{newlyLow=" + newlyLow.size() + ", low=" + lowIds + '}';
    }
}
