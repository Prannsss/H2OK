package com.h2ok.prannsss.app.ui.owner.inventory;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.domain.model.InventoryItem;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * Counts the inventory items that are under their reorder level, for the Low stock badge. Inject
 * it where the badge is shown and observe {@link #getLowCount()}.
 */
public final class LowStockCounter {

    private final LiveData<Integer> lowCount;

    /**
     * Creates the counter.
     *
     * @param repository the inventory store
     */
    @Inject
    public LowStockCounter(@NonNull InventoryRepository repository) {
        Objects.requireNonNull(repository, "repository");
        this.lowCount = Transformations.map(repository.observeItems(), LowStockCounter::countLow);
    }

    /**
     * Returns the live number of low items; zero while the items cannot be read.
     *
     * @return the count
     */
    @NonNull
    public LiveData<Integer> getLowCount() {
        return lowCount;
    }

    /**
     * Counts the low items of a result.
     *
     * @param result the loaded items or an error
     * @return how many items are low, zero for an error
     */
    static int countLow(@NonNull Result<List<InventoryItem>> result) {
        if (!result.isSuccess()) {
            return 0;
        }
        return countLow(Objects.requireNonNull(result.getValue(), "items"));
    }

    /**
     * Counts the low items of a list.
     *
     * @param items the items
     * @return how many are under their reorder level
     */
    public static int countLow(@NonNull List<InventoryItem> items) {
        int count = 0;
        for (InventoryItem item : Objects.requireNonNull(items, "items")) {
            if (item.isLow()) {
                count++;
            }
        }
        return count;
    }
}
