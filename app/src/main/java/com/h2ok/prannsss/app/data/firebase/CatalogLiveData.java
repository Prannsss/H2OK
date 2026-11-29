package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Combines the four catalog collections into one {@link Catalog}. It emits only after every
 * collection has delivered, and a failure of any collection is emitted as a failure. The source
 * listeners run only while this LiveData is observed.
 */
final class CatalogLiveData extends MediatorLiveData<Result<Catalog>> {

    private Result<List<ContainerSize>> sizes;
    private Result<List<WaterType>> types;
    private Result<List<RefillPrice>> prices;
    private Result<List<AddonProduct>> addons;

    CatalogLiveData(@NonNull LiveData<Result<List<ContainerSize>>> sizeSource,
            @NonNull LiveData<Result<List<WaterType>>> typeSource,
            @NonNull LiveData<Result<List<RefillPrice>>> priceSource,
            @NonNull LiveData<Result<List<AddonProduct>>> addonSource) {
        addSource(sizeSource, r -> {
            sizes = r;
            combine();
        });
        addSource(typeSource, r -> {
            types = r;
            combine();
        });
        addSource(priceSource, r -> {
            prices = r;
            combine();
        });
        addSource(addonSource, r -> {
            addons = r;
            combine();
        });
    }

    private static <T> List<T> sorted(List<T> list, Comparator<T> order) {
        List<T> copy = new ArrayList<>(list);
        copy.sort(order);
        return copy;
    }

    private void combine() {
        if (sizes == null || types == null || prices == null || addons == null) {
            return;
        }
        for (Result<?> r : new Result<?>[] {sizes, types, prices, addons}) {
            if (!r.isSuccess()) {
                setValue(Result.failure(r.getError()));
                return;
            }
        }
        try {
            setValue(Result.success(Catalog.of(
                    sorted(sizes.getValue(), Comparator.comparingInt(ContainerSize::getSortOrder)),
                    sorted(types.getValue(), Comparator.comparingInt(WaterType::getSortOrder)),
                    prices.getValue(),
                    sorted(addons.getValue(), Comparator.comparingInt(AddonProduct::getSortOrder)))));
        } catch (IllegalArgumentException e) {
            setValue(Result.failure(TaskResults.corrupt(e)));
        }
    }
}
