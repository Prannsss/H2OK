package com.h2ok.prannsss.app.ui.owner.catalog;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.Recipe;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;

/**
 * State and actions of the recipe editor ("What one sale uses"): loads the stock items and the
 * recipe of one price pair or add-on, tracks the typed quantities and saves the recipe back.
 * The target comes from the fragment arguments through the saved state.
 */
@HiltViewModel
public class RecipeEditorViewModel extends ViewModel {

    /** Argument: the {@link RecipeTargetKind} name. */
    public static final String ARG_KIND = "recipeKind";
    /** Argument: the size id for a price pair, or the add-on id. */
    public static final String ARG_PRIMARY_ID = "recipePrimaryId";
    /** Argument: the water type id for a price pair. */
    public static final String ARG_SECONDARY_ID = "recipeSecondaryId";

    private static final String NAME_SEPARATOR = " · ";

    private final CatalogRepository catalogRepository;
    private final NetworkStatus networkStatus;
    private final RecipeTargetKind kind;
    private final String primaryId;
    private final String secondaryId;
    private final LiveData<Result<Catalog>> catalogSource;
    private final LiveData<Result<List<InventoryItem>>> itemsSource;
    private final MutableLiveData<UiState<RecipeEditorData>> data =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<RecipeFormState> form =
            new MutableLiveData<>(new RecipeFormState(Set.of(), false, false));
    private final MutableLiveData<ConsumableEvent<CatalogMessage>> messages =
            new MutableLiveData<>();
    private final Observer<Result<Catalog>> catalogObserver = result -> {
        latestCatalog = result;
        load();
    };
    private final Observer<Result<List<InventoryItem>>> itemsObserver = result -> {
        latestItems = result;
        load();
    };
    private final Map<String, Quantity> draft = new LinkedHashMap<>();
    private final Set<String> invalid = new HashSet<>();

    @Nullable
    private Result<Catalog> latestCatalog;
    @Nullable
    private Result<List<InventoryItem>> latestItems;
    @Nullable
    private RecipeEditorData loaded;
    private boolean saving;

    /**
     * Creates the view model and starts loading.
     *
     * @param args the fragment arguments, see the ARG constants
     * @param catalogRepository the catalog store
     * @param inventoryRepository the stock items store
     * @param networkStatus tells whether a write can complete
     */
    @Inject
    public RecipeEditorViewModel(@NonNull SavedStateHandle args,
            @NonNull CatalogRepository catalogRepository,
            @NonNull InventoryRepository inventoryRepository,
            @NonNull NetworkStatus networkStatus) {
        Objects.requireNonNull(args, "args");
        this.catalogRepository = Objects.requireNonNull(catalogRepository, "catalogRepository");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        String kindName = args.get(ARG_KIND);
        String primary = args.get(ARG_PRIMARY_ID);
        if (kindName == null || primary == null) {
            throw new IllegalArgumentException("The recipe editor needs a kind and a target id");
        }
        this.kind = RecipeTargetKind.valueOf(kindName);
        this.primaryId = primary;
        String secondary = args.get(ARG_SECONDARY_ID);
        if (kind == RecipeTargetKind.PRICE && secondary == null) {
            throw new IllegalArgumentException("A price recipe needs a water type id");
        }
        this.secondaryId = secondary == null ? "" : secondary;
        this.catalogSource = catalogRepository.observeCatalog();
        this.itemsSource = Objects.requireNonNull(inventoryRepository, "inventoryRepository")
                .observeItems();
        catalogSource.observeForever(catalogObserver);
        itemsSource.observeForever(itemsObserver);
    }

    @Override
    protected void onCleared() {
        catalogSource.removeObserver(catalogObserver);
        itemsSource.removeObserver(itemsObserver);
    }

    /** Returns the loading, error or loaded editor content. */
    @NonNull
    public LiveData<UiState<RecipeEditorData>> getData() {
        return data;
    }

    /** Returns the form state: invalid lines and whether Save is enabled. */
    @NonNull
    public LiveData<RecipeFormState> getForm() {
        return form;
    }

    /** Returns one-shot messages; {@link CatalogMessage#SAVED} means the editor can close. */
    @NonNull
    public LiveData<ConsumableEvent<CatalogMessage>> getMessages() {
        return messages;
    }

    /**
     * Records the typed quantity of one item. Blank means zero (not used).
     *
     * @param itemId the stock item id
     * @param text the typed quantity: whole pieces, or liters with up to three decimals
     */
    public void setQuantity(@NonNull String itemId, @NonNull String text) {
        if (loaded == null || saving) {
            return;
        }
        if (CatalogValidator.recipeQuantityError(text) != null) {
            invalid.add(itemId);
        } else {
            invalid.remove(itemId);
            draft.put(itemId, CatalogValidator.parseRecipeQuantity(text));
        }
        publishForm();
    }

    /**
     * Returns the quantity of an item as currently typed.
     *
     * @param itemId the stock item id
     * @return the quantity, zero when the item is not used
     */
    @NonNull
    public Quantity currentQuantity(@NonNull String itemId) {
        return draft.getOrDefault(itemId, Quantity.ZERO);
    }

    /** Saves the recipe onto the price pair or add-on, when the form is valid and changed. */
    public void save() {
        RecipeFormState current = form.getValue();
        if (loaded == null || current == null || !current.canSave()) {
            return;
        }
        if (!networkStatus.isOnline()) {
            messages.setValue(new ConsumableEvent<>(CatalogMessage.ERROR_NEEDS_INTERNET));
            return;
        }
        Recipe recipe = Recipe.of(draft);
        Catalog catalog = Objects.requireNonNull(latestCatalog.getValue(), "catalog");
        saving = true;
        publishForm();
        if (kind == RecipeTargetKind.PRICE) {
            RefillPrice price = PriceLookup.find(catalog, primaryId, secondaryId)
                    .map(p -> p.withRecipe(recipe))
                    .orElseGet(() -> RefillPrice.of(primaryId, secondaryId, 0L, false, recipe));
            catalogRepository.savePrice(price, finished());
        } else {
            AddonProduct addon = catalog.findAddon(primaryId).orElse(null);
            if (addon == null) {
                saving = false;
                publishForm();
                messages.setValue(new ConsumableEvent<>(CatalogMessage.ERROR_GENERIC));
                return;
            }
            catalogRepository.saveAddon(addon.withRecipe(recipe), finished());
        }
    }

    private <T> Callback<T> finished() {
        return result -> {
            saving = false;
            if (result.isSuccess()) {
                RecipeEditorData old = Objects.requireNonNull(loaded, "loaded");
                loaded = new RecipeEditorData(old.getTargetName(), old.getItems(),
                        Recipe.of(draft));
                publishForm();
                messages.setValue(new ConsumableEvent<>(CatalogMessage.SAVED));
            } else {
                publishForm();
                messages.setValue(new ConsumableEvent<>(
                        result.getError().getKind() == AppError.Kind.NETWORK
                                ? CatalogMessage.ERROR_NEEDS_INTERNET
                                : CatalogMessage.ERROR_GENERIC));
            }
        };
    }

    private void load() {
        if (loaded != null) {
            return;
        }
        Result<Catalog> catalogResult = latestCatalog;
        Result<List<InventoryItem>> itemsResult = latestItems;
        if (catalogResult != null && !catalogResult.isSuccess()) {
            data.setValue(UiState.error(catalogResult.getError(), null));
            return;
        }
        if (itemsResult != null && !itemsResult.isSuccess()) {
            data.setValue(UiState.error(itemsResult.getError(), null));
            return;
        }
        if (catalogResult == null || itemsResult == null) {
            return;
        }
        Catalog catalog = Objects.requireNonNull(catalogResult.getValue(), "catalog");
        String name;
        Recipe recipe;
        if (kind == RecipeTargetKind.PRICE) {
            ContainerSize size = catalog.findSize(primaryId).orElse(null);
            WaterType type = catalog.findWaterType(secondaryId).orElse(null);
            if (size == null || type == null) {
                data.setValue(UiState.error(
                        AppError.of(AppError.Kind.NOT_FOUND, "Unknown size or water type"), null));
                return;
            }
            name = size.getShortName() + NAME_SEPARATOR + type.getName();
            recipe = PriceLookup.find(catalog, primaryId, secondaryId)
                    .map(RefillPrice::getRecipe).orElse(Recipe.empty());
        } else {
            AddonProduct addon = catalog.findAddon(primaryId).orElse(null);
            if (addon == null) {
                data.setValue(UiState.error(
                        AppError.of(AppError.Kind.NOT_FOUND, "Unknown add-on"), null));
                return;
            }
            name = addon.getName();
            recipe = addon.getRecipe();
        }
        loaded = new RecipeEditorData(name,
                Objects.requireNonNull(itemsResult.getValue(), "items"), recipe);
        draft.clear();
        draft.putAll(recipe.getItems());
        data.setValue(UiState.success(loaded));
        publishForm();
    }

    private void publishForm() {
        RecipeEditorData base = loaded;
        boolean dirty = base != null && !Recipe.of(draft).equals(base.getRecipe());
        form.setValue(new RecipeFormState(invalid, dirty, saving));
    }
}
