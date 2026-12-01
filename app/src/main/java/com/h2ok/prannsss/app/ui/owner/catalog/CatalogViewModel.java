package com.h2ok.prannsss.app.ui.owner.catalog;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.Recipe;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.domain.text.TextNormalizer;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import javax.inject.Inject;

/**
 * State and actions of the Catalog &amp; prices screen: the live catalog, activating and
 * reordering items, and saving sizes, water types, add-ons and prices. Every write checks the
 * network first and reports its outcome as a one-shot message.
 */
@HiltViewModel
public class CatalogViewModel extends ViewModel {

    private final CatalogRepository repository;
    private final NetworkStatus networkStatus;
    private final LiveData<Result<Catalog>> source;
    private final MutableLiveData<UiState<Catalog>> state =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<CatalogMessage>> messages =
            new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<CatalogMessage>> sheetResults =
            new MutableLiveData<>();
    private final Observer<Result<Catalog>> catalogObserver = this::onCatalog;

    @Nullable
    private Result<Catalog> latest;
    @Nullable
    private AppError seedError;

    /**
     * Creates the view model, starts observing the catalog and asks for the starter catalog.
     *
     * @param repository the catalog store
     * @param networkStatus tells whether a write can complete
     */
    @Inject
    public CatalogViewModel(@NonNull CatalogRepository repository,
            @NonNull NetworkStatus networkStatus) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.source = repository.observeCatalog();
        source.observeForever(catalogObserver);
        seed();
    }

    @Override
    protected void onCleared() {
        source.removeObserver(catalogObserver);
    }

    /** Returns the loading, error or loaded catalog. */
    @NonNull
    public LiveData<UiState<Catalog>> getState() {
        return state;
    }

    /** Returns true while a write is running. */
    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /** Returns one-shot messages for a Snackbar on the catalog screen. */
    @NonNull
    public LiveData<ConsumableEvent<CatalogMessage>> getMessages() {
        return messages;
    }

    /**
     * Returns the outcome of the last write that an edit sheet started. A sheet closes on
     * {@link CatalogMessage#SAVED} and shows the error otherwise.
     */
    @NonNull
    public LiveData<ConsumableEvent<CatalogMessage>> getSheetResults() {
        return sheetResults;
    }

    /** Tries loading again after an error, for example once the device is back online. */
    public void retry() {
        if (!networkStatus.isOnline()) {
            messages.setValue(new ConsumableEvent<>(CatalogMessage.ERROR_NEEDS_INTERNET));
            return;
        }
        seedError = null;
        seed();
        render();
    }

    /**
     * Shows or hides a container size in new orders.
     *
     * @param sizeId the size id
     * @param active true to offer it
     */
    public void setSizeActive(@NonNull String sizeId, boolean active) {
        Optional<ContainerSize> size = current().findSize(sizeId);
        if (size.isPresent()) {
            ContainerSize s = size.get();
            if (begin(false)) {
                repository.saveSize(s.withActive(active), finished(false));
            }
        }
    }

    /**
     * Shows or hides a water type in new orders.
     *
     * @param typeId the water type id
     * @param active true to offer it
     */
    public void setWaterTypeActive(@NonNull String typeId, boolean active) {
        Optional<WaterType> type = current().findWaterType(typeId);
        if (type.isPresent()) {
            WaterType t = type.get();
            if (begin(false)) {
                repository.saveWaterType(t.withActive(active), finished(false));
            }
        }
    }

    /**
     * Shows or hides an add-on in new orders.
     *
     * @param addonId the add-on id
     * @param active true to offer it
     */
    public void setAddonActive(@NonNull String addonId, boolean active) {
        Optional<AddonProduct> addon = current().findAddon(addonId);
        if (addon.isPresent()) {
            AddonProduct a = addon.get();
            if (begin(false)) {
                repository.saveAddon(a.withActive(active), finished(false));
            }
        }
    }

    /**
     * Saves the size form from an edit sheet.
     *
     * @param sizeId the id of the size being edited, or null for a new size
     * @param name the typed name
     * @param shortName the typed short name
     * @param litersText the typed capacity in liters
     * @return the validation errors; nothing is written unless they are valid
     */
    @NonNull
    public FormErrors saveSize(@Nullable String sizeId, @NonNull String name,
            @NonNull String shortName, @NonNull String litersText) {
        String cleanName = TextNormalizer.singleLine(name);
        String cleanShort = TextNormalizer.singleLine(shortName);
        FormErrors errors = CatalogValidator.sizeErrors(cleanName, cleanShort, litersText);
        if (!errors.isValid()) {
            return errors;
        }
        Catalog catalog = current();
        Quantity liters = CatalogValidator.parseLiters(litersText);
        ContainerSize existing = sizeId == null ? null : catalog.findSize(sizeId).orElse(null);
        ContainerSize size = existing == null
                ? ContainerSize.of(CatalogRepository.NEW_ID, cleanName, cleanShort, liters, "",
                        nextSizeOrder(catalog), true)
                : ContainerSize.of(existing.getId(), cleanName, cleanShort, liters, existing.getIcon(),
                        existing.getSortOrder(), existing.isActive());
        if (begin(true)) {
            repository.saveSize(size, finished(true));
        }
        return errors;
    }

    /**
     * Saves the water type form from an edit sheet.
     *
     * @param typeId the id of the water type being edited, or null for a new one
     * @param name the typed name
     * @return the validation errors; nothing is written unless they are valid
     */
    @NonNull
    public FormErrors saveWaterType(@Nullable String typeId, @NonNull String name) {
        String cleanName = TextNormalizer.singleLine(name);
        FormErrors errors = CatalogValidator.waterTypeErrors(cleanName);
        if (!errors.isValid()) {
            return errors;
        }
        Catalog catalog = current();
        WaterType existing = typeId == null ? null : catalog.findWaterType(typeId).orElse(null);
        WaterType type = existing == null
                ? WaterType.of(CatalogRepository.NEW_ID, cleanName, nextTypeOrder(catalog), true)
                : WaterType.of(existing.getId(), cleanName, existing.getSortOrder(),
                        existing.isActive());
        if (begin(true)) {
            repository.saveWaterType(type, finished(true));
        }
        return errors;
    }

    /**
     * Saves the add-on form from an edit sheet. The recipe of an existing add-on is kept.
     *
     * @param addonId the id of the add-on being edited, or null for a new one
     * @param name the typed name
     * @param priceText the typed price in pesos
     * @return the validation errors; nothing is written unless they are valid
     */
    @NonNull
    public FormErrors saveAddon(@Nullable String addonId, @NonNull String name,
            @NonNull String priceText) {
        String cleanName = TextNormalizer.singleLine(name);
        FormErrors errors = CatalogValidator.addonErrors(cleanName, priceText);
        if (!errors.isValid()) {
            return errors;
        }
        Catalog catalog = current();
        long price = CatalogValidator.parsePriceCentavos(priceText);
        AddonProduct existing = addonId == null ? null : catalog.findAddon(addonId).orElse(null);
        AddonProduct addon = existing == null
                ? AddonProduct.of(CatalogRepository.NEW_ID, cleanName, price, true,
                        nextAddonOrder(catalog), Recipe.empty())
                : AddonProduct.of(existing.getId(), cleanName, price, existing.isActive(),
                        existing.getSortOrder(), existing.getRecipe());
        if (begin(true)) {
            repository.saveAddon(addon, finished(true));
        }
        return errors;
    }

    /**
     * Saves one cell of the price grid. A pair without a price yet gets one with an empty
     * recipe. Turning a pair off keeps its price and recipe.
     *
     * @param sizeId the size id
     * @param typeId the water type id
     * @param priceText the typed price in pesos; ignored while the pair is not offered
     * @param offered true to offer the pair
     * @return the validation errors; nothing is written unless they are valid
     */
    @NonNull
    public FormErrors savePrice(@NonNull String sizeId, @NonNull String typeId,
            @NonNull String priceText, boolean offered) {
        FormErrors errors = CatalogValidator.priceCellErrors(priceText, offered);
        if (!errors.isValid()) {
            return errors;
        }
        RefillPrice existing = PriceLookup.find(current(), sizeId, typeId).orElse(null);
        RefillPrice price;
        if (existing == null) {
            if (!offered) {
                // Nothing saved and nothing to switch off: the pair is already not offered.
                sheetResults.setValue(new ConsumableEvent<>(CatalogMessage.SAVED));
                return errors;
            }
            price = RefillPrice.of(sizeId, typeId,
                    CatalogValidator.parsePriceCentavos(priceText), true, Recipe.empty());
        } else if (offered) {
            price = existing.withPrice(CatalogValidator.parsePriceCentavos(priceText))
                    .withActive(true);
        } else {
            price = existing.withActive(false);
        }
        if (begin(true)) {
            repository.savePrice(price, finished(true));
        }
        return errors;
    }

    /**
     * Saves the new order of the container sizes after a drag.
     *
     * @param idsInOrder the size ids, first is shown first
     */
    public void reorderSizes(@NonNull List<String> idsInOrder) {
        List<String> ids = List.copyOf(idsInOrder);
        if (begin(false)) {
            repository.reorderSizes(ids, finished(false));
        }
    }

    /**
     * Saves the new order of the water types after a drag.
     *
     * @param idsInOrder the water type ids, first is shown first
     */
    public void reorderWaterTypes(@NonNull List<String> idsInOrder) {
        List<String> ids = List.copyOf(idsInOrder);
        if (begin(false)) {
            repository.reorderWaterTypes(ids, finished(false));
        }
    }

    /**
     * Saves the new order of the add-ons after a drag.
     *
     * @param idsInOrder the add-on ids, first is shown first
     */
    public void reorderAddons(@NonNull List<String> idsInOrder) {
        List<String> ids = List.copyOf(idsInOrder);
        if (begin(false)) {
            repository.reorderAddons(ids, finished(false));
        }
    }

    private void seed() {
        if (!networkStatus.isOnline()) {
            seedError = AppError.of(AppError.Kind.NETWORK, "Offline, cannot create the catalog");
            render();
            return;
        }
        repository.ensureSeeded(result -> {
            // A true or false answer needs no action; only a failure matters.
            seedError = result.isSuccess() ? null : result.getError();
            render();
        });
    }

    private void onCatalog(Result<Catalog> result) {
        latest = result;
        render();
    }

    private void render() {
        Result<Catalog> result = latest;
        if (result == null) {
            state.setValue(seedError != null ? UiState.error(seedError, null) : UiState.loading(null));
            return;
        }
        if (!result.isSuccess()) {
            state.setValue(UiState.error(result.getError(), null));
            return;
        }
        Catalog catalog = Objects.requireNonNull(result.getValue(), "catalog");
        if (isEmpty(catalog) && seedError != null) {
            state.setValue(UiState.error(seedError, catalog));
        } else {
            state.setValue(UiState.success(catalog));
        }
    }

    @NonNull
    private Catalog current() {
        UiState<Catalog> value = state.getValue();
        if (value == null || value.getData() == null) {
            throw new IllegalStateException("The catalog is not loaded yet");
        }
        return value.getData();
    }

    private boolean begin(boolean fromSheet) {
        if (!networkStatus.isOnline()) {
            report(CatalogMessage.ERROR_NEEDS_INTERNET, fromSheet);
            rebind();
            return false;
        }
        saving.setValue(true);
        return true;
    }

    private <T> Callback<T> finished(boolean fromSheet) {
        return result -> {
            saving.setValue(false);
            if (result.isSuccess()) {
                messages.setValue(new ConsumableEvent<>(CatalogMessage.SAVED));
                if (fromSheet) {
                    sheetResults.setValue(new ConsumableEvent<>(CatalogMessage.SAVED));
                }
            } else {
                report(errorMessage(result.getError()), fromSheet);
                rebind();
            }
        };
    }

    private void report(CatalogMessage message, boolean fromSheet) {
        (fromSheet ? sheetResults : messages).setValue(new ConsumableEvent<>(message));
    }

    /** Publishes the stored catalog again so lists drop an edit that was not saved. */
    private void rebind() {
        UiState<Catalog> value = state.getValue();
        if (value != null) {
            state.setValue(value);
        }
    }

    private static CatalogMessage errorMessage(AppError error) {
        return error.getKind() == AppError.Kind.NETWORK
                ? CatalogMessage.ERROR_NEEDS_INTERNET : CatalogMessage.ERROR_GENERIC;
    }

    private static boolean isEmpty(Catalog catalog) {
        return catalog.allSizes().isEmpty() && catalog.allWaterTypes().isEmpty()
                && catalog.allPrices().isEmpty() && catalog.allAddons().isEmpty();
    }

    private static int nextSizeOrder(Catalog catalog) {
        return catalog.allSizes().stream().mapToInt(ContainerSize::getSortOrder).max().orElse(-1) + 1;
    }

    private static int nextTypeOrder(Catalog catalog) {
        return catalog.allWaterTypes().stream().mapToInt(WaterType::getSortOrder).max().orElse(-1) + 1;
    }

    private static int nextAddonOrder(Catalog catalog) {
        return catalog.allAddons().stream().mapToInt(AddonProduct::getSortOrder).max().orElse(-1) + 1;
    }
}
