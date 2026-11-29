package com.h2ok.prannsss.app.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/**
 * An immutable outcome of an asynchronous operation: either a value or an {@link AppError}.
 *
 * @param <T> the value type
 */
public final class Result<T> {

    private final T value;
    private final AppError error;

    private Result(@Nullable T value, @Nullable AppError error) {
        this.value = value;
        this.error = error;
    }

    /**
     * Creates a successful result.
     *
     * @param value the value; may be null for {@code Result<Void>}
     * @param <T> the value type
     * @return a success
     */
    @NonNull
    public static <T> Result<T> success(@Nullable T value) {
        return new Result<>(value, null);
    }

    /**
     * Creates a failed result.
     *
     * @param error the error, not null
     * @param <T> the value type
     * @return a failure
     */
    @NonNull
    public static <T> Result<T> failure(@NonNull AppError error) {
        return new Result<>(null, Objects.requireNonNull(error, "error"));
    }

    /**
     * Tells whether the operation succeeded.
     *
     * @return true for a success
     */
    public boolean isSuccess() {
        return error == null;
    }

    /**
     * Returns the value of a success.
     *
     * @return the value (null only for {@code Result<Void>})
     * @throws IllegalStateException if this is a failure
     */
    @Nullable
    public T getValue() {
        if (error != null) {
            throw new IllegalStateException("Result is a failure: " + error);
        }
        return value;
    }

    /**
     * Returns the error of a failure.
     *
     * @return the error
     * @throws IllegalStateException if this is a success
     */
    @NonNull
    public AppError getError() {
        if (error == null) {
            throw new IllegalStateException("Result is a success");
        }
        return error;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Result)) {
            return false;
        }
        Result<?> other = (Result<?>) o;
        return Objects.equals(value, other.value) && Objects.equals(error, other.error);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value, error);
    }

    @NonNull
    @Override
    public String toString() {
        return error == null ? "Success(" + value + ")" : "Failure(" + error + ")";
    }
}
