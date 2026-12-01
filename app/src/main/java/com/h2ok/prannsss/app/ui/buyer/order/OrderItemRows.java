package com.h2ok.prannsss.app.ui.buyer.order;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;
import com.h2ok.prannsss.app.domain.order.OrderDraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Works out what step 1 offers for a draft: which sizes can be ordered with the chosen water type,
 * which water types fit the chosen sizes, and the add-on rows. Pure Java, no Android.
 */
public final class OrderItemRows {

    private OrderItemRows() {
    }

    /** Returns one row per active size that is offered in at least one water type. */
    @NonNull
    public static List<OrderSizeRow> sizeRows(@NonNull Catalog catalog, @NonNull OrderDraft draft) {
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(draft, "draft");
        String typeId = draft.getWaterTypeId();
        String typeName = typeId == null ? null
                : catalog.findWaterType(typeId).map(WaterType::getName).orElse(null);
        List<OrderSizeRow> rows = new ArrayList<>();
        for (ContainerSize size : catalog.activeSizes()) {
            Long cheapest = cheapestPrice(catalog, size.getId());
            if (cheapest == null) {
                continue;
            }
            boolean enabled = typeId == null || catalog.isOffered(size.getId(), typeId);
            Long price = null;
            boolean from = false;
            if (typeId == null) {
                price = cheapest;
                from = true;
            } else if (enabled) {
                price = catalog.findPrice(size.getId(), typeId).map(RefillPrice::getPriceCentavos).orElse(null);
            }
            rows.add(new OrderSizeRow(size.getId(), size.getName(), draft.getSizeQuantity(size.getId()),
                    enabled, price, from, enabled ? null : typeName));
        }
        return rows;
    }

    /** Returns the water types offered in at least one active size; disabled when a chosen size lacks them. */
    @NonNull
    public static List<OrderTypeOption> typeOptions(@NonNull Catalog catalog, @NonNull OrderDraft draft) {
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(draft, "draft");
        List<OrderTypeOption> options = new ArrayList<>();
        for (WaterType type : catalog.activeWaterTypes()) {
            boolean offeredAnywhere = false;
            for (ContainerSize size : catalog.activeSizes()) {
                offeredAnywhere |= catalog.isOffered(size.getId(), type.getId());
            }
            if (!offeredAnywhere) {
                continue;
            }
            options.add(new OrderTypeOption(type.getId(), type.getName(),
                    type.getId().equals(draft.getWaterTypeId()), fitsChosenSizes(catalog, draft, type.getId())));
        }
        return options;
    }

    /** Returns one row per active add-on. */
    @NonNull
    public static List<OrderAddonRow> addonRows(@NonNull Catalog catalog, @NonNull OrderDraft draft) {
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(draft, "draft");
        List<OrderAddonRow> rows = new ArrayList<>();
        for (AddonProduct addon : catalog.activeAddons()) {
            rows.add(new OrderAddonRow(addon.getId(), addon.getName(), addon.getPriceCentavos(),
                    draft.getAddonQuantity(addon.getId())));
        }
        return rows;
    }

    /** Returns true when every chosen size is offered in the water type. */
    public static boolean fitsChosenSizes(@NonNull Catalog catalog, @NonNull OrderDraft draft,
            @NonNull String typeId) {
        for (Map.Entry<String, Integer> entry : draft.getSizeQuantities().entrySet()) {
            if (!catalog.isOffered(entry.getKey(), typeId)) {
                return false;
            }
        }
        return true;
    }

    /** Returns the first water type (in catalog order) that the size is offered in, or null. */
    @Nullable
    public static String firstTypeFor(@NonNull Catalog catalog, @NonNull String sizeId) {
        for (WaterType type : catalog.activeWaterTypes()) {
            if (catalog.isOffered(sizeId, type.getId())) {
                return type.getId();
            }
        }
        return null;
    }

    @Nullable
    private static Long cheapestPrice(Catalog catalog, String sizeId) {
        Long lowest = null;
        for (WaterType type : catalog.activeWaterTypes()) {
            Long price = catalog.findPrice(sizeId, type.getId()).map(RefillPrice::getPriceCentavos).orElse(null);
            if (price != null && (lowest == null || price < lowest)) {
                lowest = price;
            }
        }
        return lowest;
    }
}
