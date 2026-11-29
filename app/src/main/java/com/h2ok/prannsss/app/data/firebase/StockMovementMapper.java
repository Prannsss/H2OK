package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.AdjustReason;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Converts {@link StockMovement} to and from a {@code stockMovements} document. */
public final class StockMovementMapper {

    private StockMovementMapper() {
    }

    /**
     * Converts a movement to stored fields. Cost and reason are omitted when absent.
     *
     * @param m the movement
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull StockMovement m) {
        Objects.requireNonNull(m, "movement");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.ITEM_ID, m.getItemId());
        map.put(FirestorePaths.TYPE, FieldCodec.write(m.getType()));
        map.put(FirestorePaths.QTY_MILLI, m.getQty().getMilli());
        if (m.getCostCentavos() != null) {
            map.put(FirestorePaths.COST, m.getCostCentavos());
        }
        if (m.getReason() != null) {
            map.put(FirestorePaths.REASON, FieldCodec.write(m.getReason()));
        }
        map.put(FirestorePaths.NOTE, m.getNote());
        map.put(FirestorePaths.AT, FieldCodec.timestamp(m.getAt()));
        return map;
    }

    /**
     * Rebuilds a movement. The note defaults to empty.
     *
     * @param id the document id
     * @param data the document data
     * @return the movement
     * @throws IllegalArgumentException if a required field is missing or invalid, or an enum
     *         string is unknown
     */
    @NonNull
    public static StockMovement fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        AdjustReason reason = data.get(FirestorePaths.REASON) == null ? null
                : FieldCodec.enumValue(data, FirestorePaths.REASON, AdjustReason.class);
        Long cost = data.get(FirestorePaths.COST) == null ? null
                : MapReader.number(data, FirestorePaths.COST);
        return StockMovement.restore(id, MapReader.requireString(data, FirestorePaths.ITEM_ID),
                FieldCodec.enumValue(data, FirestorePaths.TYPE, StockMovementType.class),
                FieldCodec.quantity(data, FirestorePaths.QTY_MILLI), cost, reason,
                MapReader.string(data, FirestorePaths.NOTE, ""),
                FieldCodec.instant(data, FirestorePaths.AT));
    }
}
