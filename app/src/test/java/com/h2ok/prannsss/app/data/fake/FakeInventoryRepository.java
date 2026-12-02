package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** In-memory {@link InventoryRepository}; starts empty. */
public class FakeInventoryRepository implements InventoryRepository {

    private final Map<String, InventoryItem> items = new TreeMap<>();
    private final List<StockMovement> movements = new ArrayList<>();
    private final Map<String, Integer> limits = new HashMap<>();
    private final Map<String, MutableLiveData<Result<List<StockMovement>>>> movementLive =
            new HashMap<>();
    private final MutableLiveData<Result<List<InventoryItem>>> itemsLive = new MutableLiveData<>();
    private final List<StockInRange> stockInLive = new ArrayList<>();
    private AppError failure;
    private int idCounter;

    /** Creates an empty fake. */
    public FakeInventoryRepository() {
        publishItems();
    }

    /** Adds the seeded inventory items (all zero on hand), as the real seeding does. */
    public void seedItems() {
        for (InventoryItem item : CatalogSeedData.create().getItems()) {
            items.put(item.getId(), item);
        }
        publishItems();
    }

    /** Puts an item directly, for test setup. */
    public void putItem(@NonNull InventoryItem item) {
        items.put(item.getId(), item);
        publishItems();
    }

    /** Makes every write fail with the error; null clears. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    @NonNull
    @Override
    public LiveData<Result<List<InventoryItem>>> observeItems() {
        return itemsLive;
    }

    @NonNull
    @Override
    public LiveData<Result<List<StockMovement>>> observeMovements(@NonNull String itemId,
            int limit) {
        limits.put(itemId, limit);
        MutableLiveData<Result<List<StockMovement>>> live =
                movementLive.computeIfAbsent(itemId, k -> new MutableLiveData<>());
        publishMovements(itemId);
        return live;
    }

    @Override
    public void saveItem(@NonNull InventoryItem item, @NonNull Callback<InventoryItem> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        InventoryItem existing = NEW_ID.equals(item.getId()) ? null : items.get(item.getId());
        String id = NEW_ID.equals(item.getId()) ? "item" + (++idCounter) : item.getId();
        // On hand and last stock-in are never taken from the client.
        InventoryItem saved = InventoryItem.of(id, item.getName(), item.getUnit(),
                existing == null ? Quantity.ZERO
                        : existing.getOnHand(),
                item.getReorderLevel(), existing == null ? null : existing.getLastStockInAt());
        items.put(id, saved);
        publishItems();
        callback.onResult(Result.success(saved));
    }

    @Override
    public void record(@NonNull StockMovement movement, @NonNull Callback<Void> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        if (movement.getType() != StockMovementType.IN
                && movement.getType() != StockMovementType.ADJUST) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                    "Only stock in and adjust movements can be recorded here")));
            return;
        }
        InventoryItem item = items.get(movement.getItemId());
        if (item == null) {
            callback.onResult(Result.failure(
                    AppError.of(AppError.Kind.NOT_FOUND, "No item " + movement.getItemId())));
            return;
        }
        InventoryItem updated = item.withOnHand(item.getOnHand().plus(movement.getQty()));
        if (movement.getType() == StockMovementType.IN) {
            updated = updated.withLastStockInAt(movement.getAt());
        }
        items.put(updated.getId(), updated);
        movements.add(movement.withId("m" + (++idCounter)));
        publishItems();
        publishMovements(movement.getItemId());
        callback.onResult(Result.success(null));
    }

    /**
     * Applies a SALE or VOID_REVERSAL movement written by {@link FakeOrderRepository}: changes the
     * on-hand amount (an unknown item is ignored) and records the movement.
     */
    public void applyOrderMovement(@NonNull StockMovement movement) {
        InventoryItem item = items.get(movement.getItemId());
        if (item == null) {
            return;
        }
        items.put(item.getId(), item.withOnHand(item.getOnHand().plus(movement.getQty())));
        movements.add(movement.withId("m" + (++idCounter)));
        publishItems();
        publishMovements(movement.getItemId());
    }

    /** A live list of stock-ins for a time range. */
    private static final class StockInRange {
        private final Instant start;
        private final Instant end;
        private final MutableLiveData<Result<List<StockMovement>>> live = new MutableLiveData<>();

        StockInRange(Instant start, Instant end) {
            this.start = start;
            this.end = end;
        }
    }

    @NonNull
    @Override
    public LiveData<Result<List<StockMovement>>> observeStockInsBetween(@NonNull Instant start,
            @NonNull Instant end) {
        StockInRange range = new StockInRange(start, end);
        stockInLive.add(range);
        publishStockIns();
        return range.live;
    }

    private void publishStockIns() {
        for (StockInRange r : stockInLive) {
            List<StockMovement> list = new ArrayList<>();
            for (StockMovement m : movements) {
                if (m.getType() == StockMovementType.IN && !m.getAt().isBefore(r.start)
                        && m.getAt().isBefore(r.end)) {
                    list.add(m);
                }
            }
            list.sort(Comparator.comparing(StockMovement::getAt).reversed());
            r.live.setValue(Result.success(List.copyOf(list)));
        }
    }

    private void publishItems() {
        publishStockIns();
        List<InventoryItem> list = new ArrayList<>(items.values());
        list.sort(Comparator.comparing(i -> i.getName().toLowerCase()));
        itemsLive.setValue(Result.success(List.copyOf(list)));
    }

    private void publishMovements(String itemId) {
        MutableLiveData<Result<List<StockMovement>>> live = movementLive.get(itemId);
        if (live == null) {
            return;
        }
        List<StockMovement> list = new ArrayList<>();
        for (StockMovement m : movements) {
            if (m.getItemId().equals(itemId)) {
                list.add(m);
            }
        }
        // Newest first; the later of two equal times (recorded later) comes first.
        List<StockMovement> newestFirst = new ArrayList<>();
        for (int i = list.size() - 1; i >= 0; i--) {
            newestFirst.add(list.get(i));
        }
        newestFirst.sort(Comparator.comparing(StockMovement::getAt).reversed());
        int limit = limits.getOrDefault(itemId, Integer.MAX_VALUE);
        live.setValue(Result.success(List.copyOf(
                newestFirst.subList(0, Math.min(limit, newestFirst.size())))));
    }
}
