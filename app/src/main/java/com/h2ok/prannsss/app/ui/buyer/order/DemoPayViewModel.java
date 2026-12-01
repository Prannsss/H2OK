package com.h2ok.prannsss.app.ui.buyer.order;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/**
 * State of the demo pay sheet: waits for Pay, "processes" for about 1.5 seconds and then succeeds,
 * or fails when the debug-only switch asks for it. No money moves and nothing is sent anywhere.
 */
@HiltViewModel
public class DemoPayViewModel extends ViewModel {

    /** How long the fake payment takes. */
    public static final long PROCESSING_MILLIS = 1_500L;

    private final DelayedExecutor executor;
    private final MutableLiveData<DemoPayState> state = new MutableLiveData<>(DemoPayState.IDLE);
    private boolean simulateFailure;
    @Nullable
    private DelayedExecutor.Cancellable pending;

    /**
     * Creates the view model.
     *
     * @param executor waits for the fake processing time
     */
    @Inject
    public DemoPayViewModel(@NonNull DelayedExecutor executor) {
        this.executor = Objects.requireNonNull(executor, "executor");
    }

    /** Returns where the demo payment is. */
    @NonNull
    public LiveData<DemoPayState> getState() {
        return state;
    }

    /**
     * Makes the next payment fail. The sheet only offers this in debug builds.
     *
     * @param value true to fail the next payment
     */
    public void setSimulateFailure(boolean value) {
        this.simulateFailure = value;
    }

    /** Returns true when the next payment will fail. */
    public boolean isSimulateFailure() {
        return simulateFailure;
    }

    /** Starts the fake payment; ignored while processing or after success. */
    public void pay() {
        DemoPayState current = state.getValue();
        if (current == DemoPayState.PROCESSING || current == DemoPayState.SUCCESS) {
            return;
        }
        state.setValue(DemoPayState.PROCESSING);
        pending = executor.postDelayed(this::finish, PROCESSING_MILLIS);
    }

    private void finish() {
        pending = null;
        state.setValue(simulateFailure ? DemoPayState.FAILED : DemoPayState.SUCCESS);
    }

    @Override
    protected void onCleared() {
        if (pending != null) {
            pending.cancel();
            pending = null;
        }
    }
}
