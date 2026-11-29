package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Converts {@link InventoryItem} to and from an {@code inventory} document. */
public final class InventoryItemMapper {

    private InventoryItemMapper() {
    }

    /**
     * Converts an item to stored fields, including the on-hand amount. Used for seeding; the app
     * saves edits with {@link #toEditableMap}.
     *
     * @param item the item
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull InventoryItem item) {
        Map<String, Object> map = toEditableMap(item);
        map.put(FirestorePaths.ON_HAND_MILLI, item.getOnHand().getMilli());
        if (item.getLastStockInAt() != null) {
            map.put(FirestorePaths.LAST_STOCK_IN_AT, FieldCodec.timestamp(item.getLastStockInAt()));
        }
        return map;
    }

    /**
     * Converts only the fields the client may edit: name, unit and reorder level. The on-hand
     * amount and last stock-in time are never included.
     *
     * @param item the item
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toEditableMap(@NonNull InventoryItem item) {
        Objects.requireNonNull(item, "item");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.NAME, item.getName());
        map.put(FirestorePaths.UNIT, FieldCodec.write(item.getUnit()));
        map.put(FirestorePaths.REORDER_LEVEL_MILLI, item.getReorderLevel().getMilli());
        return map;
    }

    /**
     * Rebuilds an item. On hand and reorder level default to zero when missing.
     *
     * @param id the document id
     * @param data the document data
     * @return the item
     * @throws IllegalArgumentException if the name or unit is missing or invalid
     */
    @NonNull
    public static InventoryItem fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        return InventoryItem.of(id, MapReader.requireString(data, FirestorePaths.NAME),
                FieldCodec.enumValue(data, FirestorePaths.UNIT, QuantityUnit.class),
                FieldCodec.quantity(data, FirestorePaths.ON_HAND_MILLI, Quantity.ZERO),
                FieldCodec.quantity(data, FirestorePaths.REORDER_LEVEL_MILLI, Quantity.ZERO),
                FieldCodec.optionalInstant(data, FirestorePaths.LAST_STOCK_IN_AT));
    }
}
