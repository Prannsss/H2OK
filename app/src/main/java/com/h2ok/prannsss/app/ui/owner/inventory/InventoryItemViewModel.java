package com.h2ok.prannsss.app.ui.owner.inventory;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Money;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.domain.model.AdjustReason;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.WaterType;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.domain.text.TextNormalizer;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;

/**
 * State and actions of one inventory item: its on-hand amount, the products that use it, its
 * movement history, and the stock in, adjust and reorder level edits.
 */
@HiltViewModel
public class InventoryItemViewModel extends ViewModel {

    /** Navigation argument that holds the item id. */
    public static final String ARG_ITEM_ID = "itemId";
    /** Longest accepted note. */
    public static final int MAX_NOTE_LENGTH = 200;

    private static final int HISTORY_LIMIT = 50;
    private static final int NOON_HOUR = 12;
    private static final String PRODUCT_SEPARATOR = " · ";

    private final String itemId;
    private final InventoryRepository inventory;
    private final Clock clock;
    private final NetworkStatus networkStatus;
    private final LiveData<Result<List<InventoryItem>>> itemsSource;
    private final LiveData<Result<Catalog>> catalogSource;
    private final LiveData<Result<List<StockMovement>>> historySource;
    private final MutableLiveData<UiState<InventoryItem>> item =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<List<UsedByLine>> usedBy = new MutableLiveData<>(List.of());
    private final MutableLiveData<List<StockMovement>> history =
            new MutableLiveData<>(List.of());
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<InventoryMessage>> messages =
            new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<InventoryMessage>> formFailures =
            new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<Boolean>> saved = new MutableLiveData<>();
    private final Observer<Result<List<InventoryItem>>> itemsObserver = this::onItems;
    private final Observer<Result<Catalog>> catalogObserver = this::onCatalog;
    private final Observer<Result<List<StockMovement>>> historyObserver = this::onHistory;

    @Nullable
    private InventoryItem current;
    @Nullable
    private Catalog latestCatalog;

    /**
     * Creates the view model and starts observing the item, the catalog and the history.
     *
     * @param state holds the item id passed to the screen
     * @param inventory the stock store
     * @param catalog the catalog store, to find the products that use the item
     * @param clock the clock that tells the current time
     * @param networkStatus tells whether a write can complete
     */
    @Inject
    public InventoryItemViewModel(@NonNull SavedStateHandle state,
            @NonNull InventoryRepository inventory, @NonNull CatalogRepository catalog,
            @NonNull Clock clock, @NonNull NetworkStatus networkStatus) {
        String id = Objects.requireNonNull(state, "state").get(ARG_ITEM_ID);
        if (id == null) {
            throw new IllegalArgumentException("Missing argument " + ARG_ITEM_ID);
        }
        this.itemId = id;
        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.itemsSource = inventory.observeItems();
        this.catalogSource = Objects.requireNonNull(catalog, "catalog").observeCatalog();
        this.historySource = inventory.observeMovements(id, HISTORY_LIMIT);
        itemsSource.observeForever(itemsObserver);
        catalogSource.observeForever(catalogObserver);
        historySource.observeForever(historyObserver);
    }

    @Override
    protected void onCleared() {
        itemsSource.removeObserver(itemsObserver);
        catalogSource.removeObserver(catalogObserver);
        historySource.removeObserver(historyObserver);
    }

    /** Returns the loading, error or loaded item. */
    @NonNull
    public LiveData<UiState<InventoryItem>> getItem() {
        return item;
    }

    /** Returns the products whose recipe uses this item. */
    @NonNull
    public LiveData<List<UsedByLine>> getUsedBy() {
        return usedBy;
    }

    /** Returns the latest movements, newest first. */
    @NonNull
    public LiveData<List<StockMovement>> getHistory() {
        return history;
    }

    /** Returns true while a stock change is being saved. */
    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /** Returns one-shot messages for a Snackbar on the item screen. */
    @NonNull
    public LiveData<ConsumableEvent<InventoryMessage>> getMessages() {
        return messages;
    }

    /** Returns one-shot failures of the stock in and adjust sheets, shown inside the sheet. */
    @NonNull
    public LiveData<ConsumableEvent<InventoryMessage>> getFormFailures() {
        return formFailures;
    }

    /** Emits once after a stock change was saved, so the open sheet can close. */
    @NonNull
    public LiveData<ConsumableEvent<Boolean>> getSaved() {
        return saved;
    }

    /** Returns today's date in the device zone. */
    @NonNull
    public LocalDate today() {
        return LocalDate.now(clock);
    }

    /** Returns the zone used to show dates and times. */
    @NonNull
    public ZoneId getZone() {
        return clock.getZone();
    }

    /**
     * Validates and records stock received.
     *
     * @param rawQuantity the typed amount, above zero
     * @param date the day it was received, not after today; null when none was chosen
     * @param rawCost the typed total cost in pesos; blank when unknown
     * @param rawNote the typed note; may be blank
     * @return the problems found; empty when accepted
     */
    @NonNull
    public FormErrors stockIn(@NonNull String rawQuantity, @Nullable LocalDate date,
            @NonNull String rawCost, @NonNull String rawNote) {
        Objects.requireNonNull(rawQuantity, "rawQuantity");
        Objects.requireNonNull(rawCost, "rawCost");
        Objects.requireNonNull(rawNote, "rawNote");
        InventoryItem target = requireItem();
        Set<InventoryInputError> errors = EnumSet.noneOf(InventoryInputError.class);
        Quantity qty = checkQuantity(rawQuantity, target, errors);
        if (date == null) {
            errors.add(InventoryInputError.DATE_MISSING);
        } else if (date.isAfter(today())) {
            errors.add(InventoryInputError.DATE_IN_FUTURE);
        }
        Long cost = null;
        String costText = rawCost.trim();
        if (!costText.isEmpty()) {
            try {
                cost = Money.parse(costText);
            } catch (IllegalArgumentException e) {
                errors.add(InventoryInputError.COST_INVALID);
            }
        }
        String note = TextNormalizer.singleLine(rawNote);
        if (note.length() > MAX_NOTE_LENGTH) {
            errors.add(InventoryInputError.NOTE_TOO_LONG);
        }
        if (!errors.isEmpty()) {
            return FormErrors.of(errors);
        }
        record(StockMovement.stockIn(itemId, Objects.requireNonNull(qty), cost,
                receivedAt(Objects.requireNonNull(date)), note));
        return FormErrors.none();
    }

    /**
     * Checks a manual correction without recording it, so the screen can ask for confirmation
     * only when the form is valid.
     *
     * @param add true to add stock, false to remove it
     * @param rawQuantity the typed amount
     * @param reason why; null when none was chosen
     * @param rawNote the typed note
     * @return the problems found; empty when {@link #adjust} would accept it
     */
    @NonNull
    public FormErrors validateAdjust(boolean add, @NonNull String rawQuantity,
            @Nullable AdjustReason reason, @NonNull String rawNote) {
        Objects.requireNonNull(rawQuantity, "rawQuantity");
        Objects.requireNonNull(rawNote, "rawNote");
        Set<InventoryInputError> errors = EnumSet.noneOf(InventoryInputError.class);
        checkQuantity(rawQuantity, requireItem(), errors);
        String note = TextNormalizer.singleLine(rawNote);
        if (reason == null) {
            errors.add(InventoryInputError.REASON_REQUIRED);
        } else if (reason == AdjustReason.OTHER && note.isEmpty()) {
            errors.add(InventoryInputError.NOTE_REQUIRED);
        }
        if (note.length() > MAX_NOTE_LENGTH) {
            errors.add(InventoryInputError.NOTE_TOO_LONG);
        }
        return errors.isEmpty() ? FormErrors.none() : FormErrors.of(errors);
    }

    /**
     * Validates and records a manual correction.
     *
     * @param add true to add stock, false to remove it
     * @param rawQuantity the typed amount, above zero (the sign comes from {@code add})
     * @param reason why, required; null when none was chosen
     * @param rawNote the typed note; required when the reason is Other
     * @return the problems found; empty when accepted
     */
    @NonNull
    public FormErrors adjust(boolean add, @NonNull String rawQuantity, @Nullable AdjustReason reason,
            @NonNull String rawNote) {
        FormErrors found = validateAdjust(add, rawQuantity, reason, rawNote);
        if (!found.isEmpty()) {
            return found;
        }
        Quantity qty = Objects.requireNonNull(
                InventoryInput.parseAmount(rawQuantity, requireItem().getUnit()));
        Quantity signed = add ? qty : qty.negate();
        record(StockMovement.adjust(itemId, signed, Objects.requireNonNull(reason),
                TextNormalizer.singleLine(rawNote), clock.instant()));
        return FormErrors.none();
    }

    /**
     * Tells whether an adjustment would leave less than zero on hand. This is a warning only; the
     * adjustment is still allowed.
     *
     * @param add true to add stock, false to remove it
     * @param rawQuantity the typed amount
     * @return true when the typed amount is valid and the result would be below zero
     */
    public boolean wouldGoBelowZero(boolean add, @NonNull String rawQuantity) {
        return belowZeroResult(add, rawQuantity) != null;
    }

    /**
     * Returns the on-hand amount an adjustment would leave, when that is below zero.
     *
     * @param add true to add stock, false to remove it
     * @param rawQuantity the typed amount
     * @return the negative result, or null when the amount is invalid or the result is not below
     *     zero
     */
    @Nullable
    public Quantity belowZeroResult(boolean add, @NonNull String rawQuantity) {
        InventoryItem target = current;
        if (target == null) {
            return null;
        }
        Quantity qty = InventoryInput.parseAmount(rawQuantity, target.getUnit());
        if (qty == null || !qty.isPositive()) {
            return null;
        }
        Quantity result = add ? target.getOnHand().plus(qty) : target.getOnHand().minus(qty);
        return result.isNegative() ? result : null;
    }

    /**
     * Validates and saves a new reorder level.
     *
     * @param rawLevel the typed level, zero or more
     * @return the problems found; empty when accepted
     */
    @NonNull
    public FormErrors submitReorderLevel(@NonNull String rawLevel) {
        InventoryItem target = requireItem();
        Quantity level = InventoryInput.parseAmount(Objects.requireNonNull(rawLevel, "rawLevel"),
                target.getUnit());
        if (level == null || level.isNegative()) {
            return FormErrors.of(EnumSet.of(InventoryInputError.REORDER_INVALID));
        }
        if (level.equals(target.getReorderLevel())) {
            return FormErrors.none();
        }
        if (!networkStatus.isOnline()) {
            messages.setValue(new ConsumableEvent<>(InventoryMessage.ERROR_NEEDS_INTERNET));
            republishItem();
            return FormErrors.none();
        }
        inventory.saveItem(target.withReorderLevel(level), result -> {
            if (result.isSuccess()) {
                messages.setValue(new ConsumableEvent<>(InventoryMessage.REORDER_SAVED));
            } else {
                messages.setValue(new ConsumableEvent<>(
                        InventoryListViewModel.failureMessage(result.getError())));
                republishItem();
            }
        });
        return FormErrors.none();
    }

    @Nullable
    private Quantity checkQuantity(String raw, InventoryItem target,
            Set<InventoryInputError> errors) {
        Quantity qty = InventoryInput.parseAmount(raw, target.getUnit());
        if (qty == null) {
            errors.add(InventoryInputError.QUANTITY_INVALID);
        } else if (!qty.isPositive()) {
            errors.add(InventoryInputError.QUANTITY_NOT_POSITIVE);
        }
        return qty;
    }

    private Instant receivedAt(LocalDate date) {
        if (date.equals(today())) {
            return clock.instant();
        }
        return date.atTime(LocalTime.of(NOON_HOUR, 0)).atZone(clock.getZone()).toInstant();
    }

    private void record(StockMovement movement) {
        if (Boolean.TRUE.equals(saving.getValue())) {
            return;
        }
        if (!networkStatus.isOnline()) {
            formFailures.setValue(new ConsumableEvent<>(InventoryMessage.ERROR_NEEDS_INTERNET));
            return;
        }
        saving.setValue(true);
        inventory.record(movement, result -> {
            saving.setValue(false);
            if (result.isSuccess()) {
                messages.setValue(new ConsumableEvent<>(InventoryMessage.STOCK_UPDATED));
                saved.setValue(new ConsumableEvent<>(Boolean.TRUE));
            } else {
                formFailures.setValue(new ConsumableEvent<>(
                        InventoryListViewModel.failureMessage(result.getError())));
            }
        });
    }

    private void onItems(Result<List<InventoryItem>> result) {
        if (!result.isSuccess()) {
            item.setValue(UiState.error(result.getError(), current));
            return;
        }
        InventoryItem found = null;
        for (InventoryItem candidate : Objects.requireNonNull(result.getValue(), "items")) {
            if (candidate.getId().equals(itemId)) {
                found = candidate;
            }
        }
        if (found == null) {
            current = null;
            item.setValue(UiState.error(
                    AppError.of(AppError.Kind.NOT_FOUND, "No item " + itemId), null));
            return;
        }
        current = found;
        item.setValue(UiState.success(found));
        publishUsedBy();
    }

    private void onCatalog(Result<Catalog> result) {
        if (result.isSuccess()) {
            latestCatalog = result.getValue();
            publishUsedBy();
        }
    }

    private void onHistory(Result<List<StockMovement>> result) {
        if (result.isSuccess()) {
            history.setValue(List.copyOf(Objects.requireNonNull(result.getValue(), "history")));
        }
    }

    private void republishItem() {
        if (current != null) {
            item.setValue(UiState.success(current));
        }
    }

    private void publishUsedBy() {
        Catalog catalog = latestCatalog;
        if (catalog == null) {
            return;
        }
        List<UsedByLine> lines = new ArrayList<>();
        for (ContainerSize size : catalog.activeSizes()) {
            for (WaterType type : catalog.activeWaterTypes()) {
                catalog.findPrice(size.getId(), type.getId()).ifPresent(price -> {
                    addLine(lines, price, size, type);
                });
            }
        }
        for (AddonProduct addon : catalog.activeAddons()) {
            Quantity perSale = addon.getRecipe().quantityOf(itemId);
            if (perSale.isPositive()) {
                lines.add(new UsedByLine(addon.getName(), perSale));
            }
        }
        usedBy.setValue(List.copyOf(lines));
    }

    private void addLine(List<UsedByLine> lines, RefillPrice price, ContainerSize size,
            WaterType type) {
        if (!price.isActive()) {
            return;
        }
        Quantity perSale = price.getRecipe().quantityOf(itemId);
        if (perSale.isPositive()) {
            lines.add(new UsedByLine(size.getShortName() + PRODUCT_SEPARATOR + type.getName(),
                    perSale));
        }
    }

    @NonNull
    private InventoryItem requireItem() {
        if (current == null) {
            throw new IllegalStateException("Item " + itemId + " is not loaded yet");
        }
        return current;
    }
}
