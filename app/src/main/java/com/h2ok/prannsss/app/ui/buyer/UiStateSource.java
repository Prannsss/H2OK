package com.h2ok.prannsss.app.ui.buyer;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Turns a repository {@code LiveData<Result<T>>} into a {@code LiveData<UiState<T>>} that can be
 * re-attached, for a "Try again" button.
 *
 * @param <T> the data type
 */
final class UiStateSource<T> {

    private final MediatorLiveData<UiState<T>> state = new MediatorLiveData<>();
    private final Supplier<LiveData<Result<T>>> factory;
    private LiveData<Result<T>> current;

    UiStateSource(@NonNull Supplier<LiveData<Result<T>>> factory) {
        this.factory = Objects.requireNonNull(factory, "factory");
        state.setValue(UiState.loading(null));
        attach();
    }

    @NonNull
    LiveData<UiState<T>> getState() {
        return state;
    }

    /** Drops the old subscription and listens again, showing the loading state meanwhile. */
    void reload() {
        if (current != null) {
            state.removeSource(current);
        }
        state.setValue(UiState.loading(lastData()));
        attach();
    }

    /** Emits the current state again so views can drop edits that were not saved. */
    void republish() {
        state.setValue(state.getValue());
    }

    private void attach() {
        current = factory.get();
        state.addSource(current, result -> {
            if (result.isSuccess()) {
                T value = result.getValue();
                if (value != null) {
                    state.setValue(UiState.success(value));
                }
            } else {
                state.setValue(UiState.error(result.getError(), lastData()));
            }
        });
    }

    private T lastData() {
        UiState<T> last = state.getValue();
        return last == null ? null : last.getData();
    }
}
