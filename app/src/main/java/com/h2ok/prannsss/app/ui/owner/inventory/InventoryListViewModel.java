package com.h2ok.prannsss.app.ui.owner.inventory;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.domain.text.TextNormalizer;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;
import com.h2ok.prannsss.app.ui.common.PausableSource;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;

/**
 * State and actions of the inventory list: the items, the low-stock count, the last stock-in
 * summary, and adding a new item.
 */
@HiltViewModel
public class InventoryListViewModel extends ViewModel implements ScreenVisibility {

    /** Longest accepted item name. */
    public static final int MAX_NAME_LENGTH = 40;

    private final InventoryRepository inventory;
    private final CatalogRepository catalog;
    private final Clock clock;
    private final NetworkStatus networkStatus;
    private final MutableLiveData<UiState<List<InventoryItem>>> items =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<Integer> lowCount = new MutableLiveData<>(0);
    private final MutableLiveData<StockInSummary> lastStockIn = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<InventoryMessage>> messages =
            new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<InventoryMessage>> formFailures =
            new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<Boolean>> itemAdded = new MutableLiveData<>();
    private final PausableSource<Result<List<InventoryItem>>> subscription =
            new PausableSource<>(this::onItems);

    /**
     * Creates the view model, starts observing the items and makes sure the starter catalog and
     * items exist.
     *
     * @param inventory the stock store
     * @param catalog the catalog store, used to seed the starter items once
     * @param clock the clock that tells the current time
     * @param networkStatus tells whether a write can complete
     */
    @Inject
    public InventoryListViewModel(@NonNull InventoryRepository inventory,
            @NonNull CatalogRepository catalog, @NonNull Clock clock,
            @NonNull NetworkStatus networkStatus) {
        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        subscription.attach(inventory.observeItems());
        seed();
    }

    @Override
    protected void onCleared() {
        subscription.detach();
    }

    @Override
    public void onScreenShown() {
        subscription.resume();
    }

    @Override
    public void onScreenHidden() {
        subscription.pause();
    }

    /** Returns the loading, error or loaded items, sorted by name. */
    @NonNull
    public LiveData<UiState<List<InventoryItem>>> getItems() {
        return items;
    }

    /** Returns how many items are under their reorder level. */
    @NonNull
    public LiveData<Integer> getLowCount() {
        return lowCount;
    }

    /** Returns the most recent stock in, or null when nothing was ever stocked in. */
    @NonNull
    public LiveData<StockInSummary> getLastStockIn() {
        return lastStockIn;
    }

    /** Returns true while a new item is being saved. */
    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /** Returns one-shot messages for a Snackbar on the list. */
    @NonNull
    public LiveData<ConsumableEvent<InventoryMessage>> getMessages() {
        return messages;
    }

    /** Returns one-shot failures of the add item sheet, shown inside the sheet. */
    @NonNull
    public LiveData<ConsumableEvent<InventoryMessage>> getFormFailures() {
        return formFailures;
    }

    /** Emits once after a new item was saved, so the sheet can close. */
    @NonNull
    public LiveData<ConsumableEvent<Boolean>> getItemAdded() {
        return itemAdded;
    }

    /** Tries loading again after an error. */
    public void retry() {
        items.setValue(UiState.loading(null));
        seed();
    }

    /**
     * Validates and saves a new item with nothing on hand.
     *
     * @param rawName the typed name
     * @param unit the unit the item is counted in
     * @param rawReorderLevel the typed reorder level, zero or more
     * @return the problems found; empty when the item was accepted (or is already being saved)
     */
    @NonNull
    public FormErrors addItem(@NonNull String rawName, @NonNull QuantityUnit unit,
            @NonNull String rawReorderLevel) {
        Objects.requireNonNull(rawName, "rawName");
        Objects.requireNonNull(unit, "unit");
        Objects.requireNonNull(rawReorderLevel, "rawReorderLevel");
        Set<InventoryInputError> errors = EnumSet.noneOf(InventoryInputError.class);
        String name = TextNormalizer.singleLine(rawName);
        if (name.isEmpty()) {
            errors.add(InventoryInputError.NAME_EMPTY);
        } else if (name.length() > MAX_NAME_LENGTH) {
            errors.add(InventoryInputError.NAME_TOO_LONG);
        }
        Quantity reorder = InventoryInput.parseAmount(rawReorderLevel, unit);
        if (reorder == null || reorder.isNegative()) {
            errors.add(InventoryInputError.REORDER_INVALID);
        }
        if (!errors.isEmpty()) {
            return FormErrors.of(errors);
        }
        if (Boolean.TRUE.equals(saving.getValue())) {
            return FormErrors.none();
        }
        if (!networkStatus.isOnline()) {
            formFailures.setValue(new ConsumableEvent<>(InventoryMessage.ERROR_NEEDS_INTERNET));
            return FormErrors.none();
        }
        saving.setValue(true);
        InventoryItem draft = InventoryItem.of(InventoryRepository.NEW_ID, name, unit,
                Quantity.ZERO, Objects.requireNonNull(reorder), null);
        inventory.saveItem(draft, result -> {
            saving.setValue(false);
            if (result.isSuccess()) {
                messages.setValue(new ConsumableEvent<>(InventoryMessage.ITEM_ADDED));
                itemAdded.setValue(new ConsumableEvent<>(Boolean.TRUE));
            } else {
                formFailures.setValue(new ConsumableEvent<>(failureMessage(result.getError())));
            }
        });
        return FormErrors.none();
    }

    private void seed() {
        catalog.ensureSeeded(result -> {
            if (!result.isSuccess()) {
                messages.setValue(new ConsumableEvent<>(failureMessage(result.getError())));
            }
        });
    }

    private void onItems(Result<List<InventoryItem>> result) {
        if (!result.isSuccess()) {
            items.setValue(UiState.error(result.getError(), items.getValue() == null
                    ? null : items.getValue().getData()));
            return;
        }
        List<InventoryItem> loaded = List.copyOf(Objects.requireNonNull(result.getValue(), "items"));
        items.setValue(UiState.success(loaded));
        lowCount.setValue(LowStockCounter.countLow(loaded));
        lastStockIn.setValue(summarize(loaded));
    }

    private StockInSummary summarize(List<InventoryItem> loaded) {
        InventoryItem latest = null;
        for (InventoryItem item : loaded) {
            Instant at = item.getLastStockInAt();
            if (at != null && (latest == null || at.isAfter(latest.getLastStockInAt()))) {
                latest = item;
            }
        }
        if (latest == null) {
            return null;
        }
        ZoneId zone = clock.getZone();
        LocalDate then = latest.getLastStockInAt().atZone(zone).toLocalDate();
        long days = Math.max(0L, ChronoUnit.DAYS.between(then, LocalDate.now(clock)));
        return new StockInSummary(latest.getName(), days);
    }

    static InventoryMessage failureMessage(AppError error) {
        return error.getKind() == AppError.Kind.NETWORK
                ? InventoryMessage.ERROR_NEEDS_INTERNET : InventoryMessage.ERROR_GENERIC;
    }
}
