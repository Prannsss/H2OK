package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.inject.Inject;

/** Firestore-backed {@link CatalogRepository}. */
public final class FirestoreCatalogRepository implements CatalogRepository {

    private final FirebaseFirestore db;

    @Inject
    public FirestoreCatalogRepository(FirebaseFirestore db) {
        this.db = db;
    }

    private CollectionReference col(String name) {
        return db.collection(name);
    }

    @NonNull
    @Override
    public LiveData<Result<Catalog>> observeCatalog() {
        return new CatalogLiveData(
                QueryLiveData.of(col(FirestorePaths.CONTAINER_SIZES),
                        ContainerSizeMapper::fromMap),
                QueryLiveData.of(col(FirestorePaths.WATER_TYPES), WaterTypeMapper::fromMap),
                QueryLiveData.of(col(FirestorePaths.REFILL_PRICES),
                        (id, data) -> RefillPriceMapper.fromMap(data)),
                QueryLiveData.of(col(FirestorePaths.ADDON_PRODUCTS),
                        AddonProductMapper::fromMap));
    }

    @Override
    public void saveSize(@NonNull ContainerSize size, @NonNull Callback<ContainerSize> callback) {
        DocumentReference ref = refFor(FirestorePaths.CONTAINER_SIZES, size.getId());
        ContainerSize saved = ContainerSize.of(ref.getId(), size.getName(), size.getShortName(),
                size.getLiters(), size.getIcon(), size.getSortOrder(), size.isActive());
        deliver(ref.set(ContainerSizeMapper.toMap(saved)), saved, callback);
    }

    @Override
    public void saveWaterType(@NonNull WaterType type, @NonNull Callback<WaterType> callback) {
        DocumentReference ref = refFor(FirestorePaths.WATER_TYPES, type.getId());
        WaterType saved = WaterType.of(ref.getId(), type.getName(), type.getSortOrder(),
                type.isActive());
        deliver(ref.set(WaterTypeMapper.toMap(saved)), saved, callback);
    }

    @Override
    public void savePrice(@NonNull RefillPrice price, @NonNull Callback<Void> callback) {
        TaskResults.deliverVoid(col(FirestorePaths.REFILL_PRICES).document(price.getId())
                .set(RefillPriceMapper.toMap(price)), callback);
    }

    @Override
    public void saveAddon(@NonNull AddonProduct addon, @NonNull Callback<AddonProduct> callback) {
        DocumentReference ref = refFor(FirestorePaths.ADDON_PRODUCTS, addon.getId());
        AddonProduct saved = AddonProduct.of(ref.getId(), addon.getName(),
                addon.getPriceCentavos(), addon.isActive(), addon.getSortOrder(), addon.getRecipe());
        deliver(ref.set(AddonProductMapper.toMap(saved)), saved, callback);
    }

    @Override
    public void reorderSizes(@NonNull List<String> idsInOrder, @NonNull Callback<Void> callback) {
        reorder(FirestorePaths.CONTAINER_SIZES, idsInOrder, callback);
    }

    @Override
    public void reorderWaterTypes(@NonNull List<String> idsInOrder,
            @NonNull Callback<Void> callback) {
        reorder(FirestorePaths.WATER_TYPES, idsInOrder, callback);
    }

    @Override
    public void reorderAddons(@NonNull List<String> idsInOrder, @NonNull Callback<Void> callback) {
        reorder(FirestorePaths.ADDON_PRODUCTS, idsInOrder, callback);
    }

    @Override
    public void ensureSeeded(@NonNull Callback<Boolean> callback) {
        DocumentReference marker = col(FirestorePaths.STATION)
                .document(FirestorePaths.CATALOG_SEED_DOC);
        CatalogSeedData seed = CatalogSeedData.create();
        db.runTransaction(tx -> {
            if (tx.get(marker).exists()) {
                return false;
            }
            Catalog catalog = seed.getCatalog();
            for (ContainerSize s : catalog.allSizes()) {
                tx.set(col(FirestorePaths.CONTAINER_SIZES).document(s.getId()),
                        ContainerSizeMapper.toMap(s));
            }
            for (WaterType t : catalog.allWaterTypes()) {
                tx.set(col(FirestorePaths.WATER_TYPES).document(t.getId()),
                        WaterTypeMapper.toMap(t));
            }
            for (RefillPrice p : catalog.allPrices()) {
                tx.set(col(FirestorePaths.REFILL_PRICES).document(p.getId()),
                        RefillPriceMapper.toMap(p));
            }
            for (AddonProduct a : catalog.allAddons()) {
                tx.set(col(FirestorePaths.ADDON_PRODUCTS).document(a.getId()),
                        AddonProductMapper.toMap(a));
            }
            for (InventoryItem i : seed.getItems()) {
                tx.set(col(FirestorePaths.INVENTORY).document(i.getId()),
                        InventoryItemMapper.toMap(i));
            }
            Map<String, Object> markerData = new HashMap<>();
            markerData.put(FirestorePaths.SEEDED_AT, FieldValue.serverTimestamp());
            tx.set(marker, markerData);
            return true;
        }).addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                callback.onResult(Result.success(t.getResult()));
            } else {
                TaskResults.fail(callback, t.getException());
            }
        });
    }

    private DocumentReference refFor(String collection, String id) {
        return NEW_ID.equals(id) ? col(collection).document() : col(collection).document(id);
    }

    private <T> void deliver(com.google.android.gms.tasks.Task<Void> task, T saved,
            Callback<T> callback) {
        task.addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                callback.onResult(Result.success(saved));
            } else {
                TaskResults.fail(callback, t.getException());
            }
        });
    }

    private void reorder(String collection, List<String> idsInOrder, Callback<Void> callback) {
        Objects.requireNonNull(idsInOrder, "idsInOrder");
        WriteBatch batch = db.batch();
        for (int i = 0; i < idsInOrder.size(); i++) {
            batch.update(col(collection).document(idsInOrder.get(i)),
                    FirestorePaths.SORT_ORDER, i);
        }
        TaskResults.deliverVoid(batch.commit(), callback);
    }
}
