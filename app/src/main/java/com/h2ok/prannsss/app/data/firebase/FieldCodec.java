package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.Timestamp;
import com.h2ok.prannsss.app.domain.model.Quantity;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;

/** Package-private helpers for the Stage 2 field conventions: milli quantities, enums, timestamps. */
final class FieldCodec {

    private FieldCodec() {
    }

    /** Reads a required quantity stored as a milli-unit long. */
    @NonNull
    static Quantity quantity(Map<String, Object> map, String key) {
        return Quantity.ofMilli(MapReader.number(map, key));
    }

    /** Reads an optional quantity, using the fallback when the field is missing. */
    @NonNull
    static Quantity quantity(Map<String, Object> map, String key, Quantity fallback) {
        return map.get(key) instanceof Number ? quantity(map, key) : fallback;
    }

    /** Reads an optional integer, using the fallback when the field is missing. */
    static int integer(Map<String, Object> map, String key, int fallback) {
        Object v = map.get(key);
        return v instanceof Number ? ((Number) v).intValue() : fallback;
    }

    /** Writes an enum as its lowercase name. */
    @NonNull
    static String write(@NonNull Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Reads a lowercase enum string.
     *
     * @throws IllegalArgumentException if the field is missing or not a constant of the enum
     */
    @NonNull
    static <E extends Enum<E>> E enumValue(Map<String, Object> map, String key, Class<E> type) {
        String text = MapReader.requireString(map, key);
        try {
            return Enum.valueOf(type, text.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Unknown " + type.getSimpleName() + " in field " + key + ": " + text, e);
        }
    }

    /** Converts an instant to a Firestore timestamp. */
    @NonNull
    static Timestamp timestamp(@NonNull Instant instant) {
        return new Timestamp(instant.getEpochSecond(), instant.getNano());
    }

    /**
     * Reads a required timestamp field.
     *
     * @throws IllegalArgumentException if missing or not a timestamp
     */
    @NonNull
    static Instant instant(Map<String, Object> map, String key) {
        Instant value = optionalInstant(map, key);
        if (value == null) {
            throw new IllegalArgumentException("Missing or invalid timestamp: " + key);
        }
        return value;
    }

    /** Reads an optional timestamp field; null when missing. */
    @Nullable
    static Instant optionalInstant(Map<String, Object> map, String key) {
        Object v = map.get(key);
        if (v == null) {
            return null;
        }
        if (!(v instanceof Timestamp)) {
            throw new IllegalArgumentException("Invalid timestamp: " + key);
        }
        Timestamp t = (Timestamp) v;
        return Instant.ofEpochSecond(t.getSeconds(), t.getNanoseconds());
    }
}
