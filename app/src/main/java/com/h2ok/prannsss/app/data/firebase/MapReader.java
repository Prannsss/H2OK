package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/** Package-private helpers for reading typed values out of Firestore maps. */
final class MapReader {

    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.ROOT);

    private MapReader() {
    }

    @NonNull
    static String string(Map<String, Object> map, String key, String fallback) {
        Object v = map.get(key);
        return v instanceof String ? (String) v : fallback;
    }

    @NonNull
    static String requireString(Map<String, Object> map, String key) {
        Object v = map.get(key);
        if (!(v instanceof String)) {
            throw new IllegalArgumentException("Missing or invalid field: " + key);
        }
        return (String) v;
    }

    @Nullable
    static String optionalString(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v instanceof String && !((String) v).isEmpty() ? (String) v : null;
    }

    static boolean bool(Map<String, Object> map, String key, boolean fallback) {
        Object v = map.get(key);
        return v instanceof Boolean ? (Boolean) v : fallback;
    }

    static long number(Map<String, Object> map, String key) {
        Object v = map.get(key);
        if (!(v instanceof Number)) {
            throw new IllegalArgumentException("Missing or invalid number: " + key);
        }
        return ((Number) v).longValue();
    }

    @SuppressWarnings("unchecked")
    @NonNull
    static Map<String, Object> map(Object value, String what) {
        if (!(value instanceof Map)) {
            throw new IllegalArgumentException("Missing or invalid map: " + what);
        }
        return (Map<String, Object>) value;
    }

    @NonNull
    static LocalTime time(Map<String, Object> map, String key) {
        return parseTime(requireString(map, key));
    }

    @Nullable
    static LocalTime optionalTime(Map<String, Object> map, String key) {
        String text = optionalString(map, key);
        return text == null ? null : parseTime(text);
    }

    @NonNull
    static LocalTime parseTime(String text) {
        try {
            return LocalTime.parse(text, TIME);
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid time: " + text, e);
        }
    }

    @NonNull
    static String formatTime(LocalTime time) {
        return TIME.format(time);
    }
}
