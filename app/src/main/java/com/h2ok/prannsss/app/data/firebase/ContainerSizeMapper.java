package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.ContainerSize;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Converts {@link ContainerSize} to and from a {@code containerSizes} document. */
public final class ContainerSizeMapper {

    private ContainerSizeMapper() {
    }

    /**
     * Converts a size to stored fields (the id is the document id, not a field).
     *
     * @param size the size
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull ContainerSize size) {
        Objects.requireNonNull(size, "size");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.NAME, size.getName());
        map.put(FirestorePaths.SHORT_NAME, size.getShortName());
        map.put(FirestorePaths.LITERS_MILLI, size.getLiters().getMilli());
        map.put(FirestorePaths.ICON, size.getIcon());
        map.put(FirestorePaths.SORT_ORDER, size.getSortOrder());
        map.put(FirestorePaths.ACTIVE, size.isActive());
        return map;
    }

    /**
     * Rebuilds a size. A missing short name falls back to the name, icon to empty, sort order to 0
     * and active to true.
     *
     * @param id the document id
     * @param data the document data
     * @return the size
     * @throws IllegalArgumentException if a required field is missing or invalid
     */
    @NonNull
    public static ContainerSize fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        String name = MapReader.requireString(data, FirestorePaths.NAME);
        return ContainerSize.of(id, name,
                MapReader.string(data, FirestorePaths.SHORT_NAME, name),
                FieldCodec.quantity(data, FirestorePaths.LITERS_MILLI),
                MapReader.string(data, FirestorePaths.ICON, ""),
                FieldCodec.integer(data, FirestorePaths.SORT_ORDER, 0),
                MapReader.bool(data, FirestorePaths.ACTIVE, true));
    }
}
