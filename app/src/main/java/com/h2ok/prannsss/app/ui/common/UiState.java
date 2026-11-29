package com.h2ok.prannsss.app.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.core.AppError;

import java.util.Objects;

/**
 * Immutable screen state for one piece of data: loading, loaded with a value, or failed.
 *
 * @param <T> the data type
 */
public final class UiState<T> {

    /** Which phase the state is in. */
    public enum Status { LOADING, SUCCESS, ERROR }

    private final Status status;
    @Nullable private final T data;
    @Nullable private final AppError error;

    private UiState(@NonNull Status status, @Nullable T data, @Nullable AppError error) {
        this.status = status;
        this.data = data;
        this.error = error;
    }

    /** Loading, optionally keeping the last value on screen. */
    @NonNull
    public static <T> UiState<T> loading(@Nullable T previous) {
        return new UiState<>(Status.LOADING, previous, null);
    }

    /** Loaded. */
    @NonNull
    public static <T> UiState<T> success(@NonNull T data) {
        return new UiState<>(Status.SUCCESS, Objects.requireNonNull(data, "data"), null);
    }

    /** Failed, optionally keeping the last value on screen. */
    @NonNull
    public static <T> UiState<T> error(@NonNull AppError error, @Nullable T previous) {
        return new UiState<>(Status.ERROR, previous, Objects.requireNonNull(error, "error"));
    }

    @NonNull
    public Status getStatus() {
        return status;
    }

    @Nullable
    public T getData() {
        return data;
    }

    @Nullable
    public AppError getError() {
        return error;
    }

    public boolean isLoading() {
        return status == Status.LOADING;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof UiState)) {
            return false;
        }
        UiState<?> other = (UiState<?>) o;
        return status == other.status && Objects.equals(data, other.data)
                && Objects.equals(error, other.error);
    }

    @Override
    public int hashCode() {
        return Objects.hash(status, data, error);
    }

    @NonNull
    @Override
    public String toString() {
        return "UiState{" + status + ", data=" + data + ", error=" + error + '}';
    }
}
