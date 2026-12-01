package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Test helpers for the low-stock alert tests. */
final class LowStockFixtures {

    private LowStockFixtures() {
    }

    static InventoryItem item(String id, String name, long onHand, long reorderLevel) {
        return InventoryItem.of(id, name, QuantityUnit.PIECES, Quantity.ofUnits(onHand),
                Quantity.ofUnits(reorderLevel), null);
    }

    /** In-memory {@link LowStockPrefs}. */
    static final class MemoryPrefs implements LowStockPrefs {
        private Set<String> ids = new HashSet<>();

        @NonNull
        @Override
        public Set<String> getLowIds() {
            return Set.copyOf(ids);
        }

        @Override
        public void setLowIds(@NonNull Set<String> lowIds) {
            ids = new HashSet<>(lowIds);
        }
    }

    /** Words for tests. */
    static final class PlainTexts implements LowStockTexts {
        @NonNull
        @Override
        public String title(@NonNull List<InventoryItem> items) {
            return items.size() == 1 ? "Low stock: " + items.get(0).getName() : "Low stock: " + items.size() + " items";
        }

        @NonNull
        @Override
        public String body(@NonNull List<InventoryItem> items) {
            List<String> names = new ArrayList<>();
            for (InventoryItem item : items) {
                names.add(item.getName());
            }
            return String.join(", ", names);
        }
    }
}
