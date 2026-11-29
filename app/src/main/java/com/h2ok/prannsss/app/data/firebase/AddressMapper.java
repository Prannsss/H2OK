package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Address;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Converts {@link Address} to and from an address document map. */
public final class AddressMapper {

    private AddressMapper() {
    }

    /**
     * Converts an address to its stored fields (without id and createdAt).
     *
     * @param address the address
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull Address address) {
        Objects.requireNonNull(address, "address");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.LINE, address.getLine());
        map.put(FirestorePaths.BARANGAY, address.getBarangay());
        map.put(FirestorePaths.CITY, address.getCity());
        map.put(FirestorePaths.LANDMARK, address.getLandmark());
        map.put(FirestorePaths.IS_DEFAULT, address.isDefault());
        return map;
    }

    /**
     * Rebuilds an address.
     *
     * @param id the document id
     * @param data the document data
     * @return the address
     * @throws IllegalArgumentException if line, barangay or city is missing or blank
     */
    @NonNull
    public static Address fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        return Address.builder()
                .id(id)
                .line(MapReader.string(data, FirestorePaths.LINE, ""))
                .barangay(MapReader.string(data, FirestorePaths.BARANGAY, ""))
                .city(MapReader.string(data, FirestorePaths.CITY, ""))
                .landmark(MapReader.string(data, FirestorePaths.LANDMARK, ""))
                .isDefault(MapReader.bool(data, FirestorePaths.IS_DEFAULT, false))
                .build();
    }
}
