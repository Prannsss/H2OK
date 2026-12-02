package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.StockMovement;

import java.time.Instant;
import java.util.List;

/** Stock items and their movement history (owner only). */
public interface InventoryRepository {

    /**
     * Id to give a new item so the repository generates a real id when saving.
     */
    String NEW_ID = "new";

    /**
     * Observes all inventory items.
     *
     * @return live items sorted by name
     */
    @NonNull
    LiveData<Result<List<InventoryItem>>> observeItems();

    /**
     * Observes the latest movements of one item.
     *
     * @param itemId the item id
     * @param limit the most movements to return, above zero
     * @return live movements, newest first
     */
    @NonNull
    LiveData<Result<List<StockMovement>>> observeMovements(@NonNull String itemId, int limit);

    /**
     * Saves an item's name, unit and reorder level. The on-hand amount is never written here; it
     * only changes through {@link #record}. An item with id {@link #NEW_ID} is created with a
     * generated id and zero on hand.
     *
     * @param item the item
     * @param callback receives the saved item (with its final id) or an error
     */
    void saveItem(@NonNull InventoryItem item, @NonNull Callback<InventoryItem> callback);

    /**
     * Records a movement and adjusts the item's on-hand amount by the movement's signed quantity,
     * in one batched write. A stock in also sets the item's last stock-in time.
     *
     * @param movement the movement to record
     * @param callback receives success or an error
     */
    void record(@NonNull StockMovement movement, @NonNull Callback<Void> callback);

    /**
     * Observes the stock-in movements (type IN) of every item whose time is in {@code [start, end)},
     * live. Reports turn the ones with a cost into "Stock purchases" expenses.
     *
     * <p>The default implementation emits an {@code UNKNOWN} failure; real implementations override
     * it.
     *
     * @param start the first moment, inclusive, required
     * @param end the end, exclusive, required
     * @return live movements, newest first
     */
    @NonNull
    default LiveData<Result<List<StockMovement>>> observeStockInsBetween(@NonNull Instant start,
            @NonNull Instant end) {
        return new MutableLiveData<>(Result.failure(
                AppError.of(AppError.Kind.UNKNOWN, "observeStockInsBetween is not implemented")));
    }
}
