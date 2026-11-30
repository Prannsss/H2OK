package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.WaterType;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Converts {@link WaterType} to and from a {@code waterTypes} document. */
public final class WaterTypeMapper {

    private WaterTypeMapper() {
    }

    /**
     * Converts a water type to stored fields.
     *
     * @param type the water type
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull WaterType type) {
        Objects.requireNonNull(type, "type");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.NAME, type.getName());
        map.put(FirestorePaths.SORT_ORDER, type.getSortOrder());
        map.put(FirestorePaths.ACTIVE, type.isActive());
        return map;
    }

    /**
     * Rebuilds a water type. Sort order defaults to 0 and active to true.
     *
     * @param id the document id
     * @param data the document data
     * @return the water type
     * @throws IllegalArgumentException if the name is missing or invalid
     */
    @NonNull
    public static WaterType fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        return WaterType.of(id, MapReader.requireString(data, FirestorePaths.NAME),
                FieldCodec.integer(data, FirestorePaths.SORT_ORDER, 0),
                MapReader.bool(data, FirestorePaths.ACTIVE, true));
    }
}
