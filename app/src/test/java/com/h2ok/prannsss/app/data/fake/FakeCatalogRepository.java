package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/** In-memory {@link CatalogRepository}; starts empty and unseeded. */
public class FakeCatalogRepository implements CatalogRepository {

    private final Map<String, ContainerSize> sizes = new LinkedHashMap<>();
    private final Map<String, WaterType> types = new LinkedHashMap<>();
    private final Map<String, RefillPrice> prices = new LinkedHashMap<>();
    private final Map<String, AddonProduct> addons = new LinkedHashMap<>();
    private final MutableLiveData<Result<Catalog>> live = new MutableLiveData<>();
    private AppError failure;
    private boolean seeded;
    private int idCounter;
    private int seedCount;

    /** Creates an empty, unseeded fake. */
    public FakeCatalogRepository() {
        publish();
    }

    /** Makes every write fail with the error; null clears. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    /** Returns how many times {@link #ensureSeeded} actually seeded. */
    public int getSeedCount() {
        return seedCount;
    }

    @NonNull
    @Override
    public LiveData<Result<Catalog>> observeCatalog() {
        return live;
    }

    @Override
    public void saveSize(@NonNull ContainerSize size, @NonNull Callback<ContainerSize> callback) {
        if (fail(callback)) {
            return;
        }
        ContainerSize saved = NEW_ID.equals(size.getId())
                ? ContainerSize.of(nextId("size"), size.getName(), size.getShortName(),
                        size.getLiters(), size.getIcon(), size.getSortOrder(), size.isActive())
                : size;
        sizes.put(saved.getId(), saved);
        publish();
        callback.onResult(Result.success(saved));
    }

    @Override
    public void saveWaterType(@NonNull WaterType type, @NonNull Callback<WaterType> callback) {
        if (fail(callback)) {
            return;
        }
        WaterType saved = NEW_ID.equals(type.getId())
                ? WaterType.of(nextId("type"), type.getName(), type.getSortOrder(), type.isActive())
                : type;
        types.put(saved.getId(), saved);
        publish();
        callback.onResult(Result.success(saved));
    }

    @Override
    public void savePrice(@NonNull RefillPrice price, @NonNull Callback<Void> callback) {
        if (fail(callback)) {
            return;
        }
        prices.put(price.getId(), price);
        publish();
        callback.onResult(Result.success(null));
    }

    @Override
    public void saveAddon(@NonNull AddonProduct addon, @NonNull Callback<AddonProduct> callback) {
        if (fail(callback)) {
            return;
        }
        AddonProduct saved = NEW_ID.equals(addon.getId())
                ? AddonProduct.of(nextId("addon"), addon.getName(), addon.getPriceCentavos(),
                        addon.isActive(), addon.getSortOrder(), addon.getRecipe())
                : addon;
        addons.put(saved.getId(), saved);
        publish();
        callback.onResult(Result.success(saved));
    }

    @Override
    public void reorderSizes(@NonNull List<String> idsInOrder, @NonNull Callback<Void> callback) {
        reorder(sizes, idsInOrder, (s, i) -> s.withSortOrder(i), callback);
    }

    @Override
    public void reorderWaterTypes(@NonNull List<String> idsInOrder,
            @NonNull Callback<Void> callback) {
        reorder(types, idsInOrder, (t, i) -> t.withSortOrder(i), callback);
    }

    @Override
    public void reorderAddons(@NonNull List<String> idsInOrder, @NonNull Callback<Void> callback) {
        reorder(addons, idsInOrder, (a, i) -> a.withSortOrder(i), callback);
    }

    @Override
    public void ensureSeeded(@NonNull Callback<Boolean> callback) {
        if (fail(callback)) {
            return;
        }
        if (seeded) {
            callback.onResult(Result.success(false));
            return;
        }
        Catalog seed = CatalogSeedData.create().getCatalog();
        seed.allSizes().forEach(s -> sizes.put(s.getId(), s));
        seed.allWaterTypes().forEach(t -> types.put(t.getId(), t));
        seed.allPrices().forEach(p -> prices.put(p.getId(), p));
        seed.allAddons().forEach(a -> addons.put(a.getId(), a));
        seeded = true;
        seedCount++;
        publish();
        callback.onResult(Result.success(true));
    }

    /** Applies a new sort order to the items with the given ids; unknown ids fail the call. */
    private <T> void reorder(Map<String, T> store, List<String> ids,
            ReorderFunction<T> withOrder, Callback<Void> callback) {
        if (fail(callback)) {
            return;
        }
        for (String id : ids) {
            if (!store.containsKey(id)) {
                callback.onResult(Result.failure(
                        AppError.of(AppError.Kind.NOT_FOUND, "No document " + id)));
                return;
            }
        }
        for (int i = 0; i < ids.size(); i++) {
            store.put(ids.get(i), withOrder.apply(store.get(ids.get(i)), i));
        }
        publish();
        callback.onResult(Result.success(null));
    }

    private interface ReorderFunction<T> {
        T apply(T item, int order);
    }

    private boolean fail(Callback<?> callback) {
        if (failure == null) {
            return false;
        }
        callback.onResult(Result.failure(failure));
        return true;
    }

    private String nextId(String prefix) {
        idCounter++;
        return prefix + idCounter;
    }

    private void publish() {
        live.setValue(Result.success(Catalog.of(
                sorted(sizes.values(), ContainerSize::getSortOrder),
                sorted(types.values(), WaterType::getSortOrder),
                new ArrayList<>(prices.values()),
                sorted(addons.values(), AddonProduct::getSortOrder))));
    }

    private static <T> List<T> sorted(Iterable<T> items, ToIntFunction<T> order) {
        List<T> out = new ArrayList<>();
        items.forEach(out::add);
        out.sort(Comparator.comparingInt(order));
        return out;
    }
}
