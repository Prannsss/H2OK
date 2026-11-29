package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;

import java.util.List;

/** The station's catalog: container sizes, water types, refill prices and add-on products. */
public interface CatalogRepository {

    /**
     * Id to give a new item so the repository generates a real id when saving. The saved item
     * returned in the callback carries the generated id.
     */
    String NEW_ID = "new";

    /**
     * Observes the whole catalog. Emits once all four collections have loaded, then on every change.
     *
     * @return live catalog, lists sorted by sort order
     */
    @NonNull
    LiveData<Result<Catalog>> observeCatalog();

    /**
     * Saves a container size (owner only). An item with id {@link #NEW_ID} is created with a
     * generated id.
     *
     * @param size the size
     * @param callback receives the saved size (with its final id) or an error
     */
    void saveSize(@NonNull ContainerSize size, @NonNull Callback<ContainerSize> callback);

    /**
     * Saves a water type (owner only). An item with id {@link #NEW_ID} gets a generated id.
     *
     * @param type the water type
     * @param callback receives the saved type (with its final id) or an error
     */
    void saveWaterType(@NonNull WaterType type, @NonNull Callback<WaterType> callback);

    /**
     * Saves a refill price (owner only); the document id is {@link RefillPrice#getId()}.
     *
     * @param price the price
     * @param callback receives success or an error
     */
    void savePrice(@NonNull RefillPrice price, @NonNull Callback<Void> callback);

    /**
     * Saves an add-on product (owner only). An item with id {@link #NEW_ID} gets a generated id.
     *
     * @param addon the add-on
     * @param callback receives the saved add-on (with its final id) or an error
     */
    void saveAddon(@NonNull AddonProduct addon, @NonNull Callback<AddonProduct> callback);

    /**
     * Rewrites the sort order of the sizes to match the given order, in one batch.
     *
     * @param idsInOrder size ids, first is shown first
     * @param callback receives success or an error
     */
    void reorderSizes(@NonNull List<String> idsInOrder, @NonNull Callback<Void> callback);

    /**
     * Rewrites the sort order of the water types, in one batch.
     *
     * @param idsInOrder water type ids, first is shown first
     * @param callback receives success or an error
     */
    void reorderWaterTypes(@NonNull List<String> idsInOrder, @NonNull Callback<Void> callback);

    /**
     * Rewrites the sort order of the add-ons, in one batch.
     *
     * @param idsInOrder add-on ids, first is shown first
     * @param callback receives success or an error
     */
    void reorderAddons(@NonNull List<String> idsInOrder, @NonNull Callback<Void> callback);

    /**
     * Creates the starter catalog and inventory items once (owner only). Does nothing when the
     * seed marker already exists.
     *
     * @param callback receives true when it seeded, false when already seeded, or an error
     */
    void ensureSeeded(@NonNull Callback<Boolean> callback);
}
