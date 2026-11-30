package com.h2ok.prannsss.app.ui.owner.catalog;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/** State and actions of the Fees tab: delivery fee, Fetch and Refill fee and gallon deposit. */
@HiltViewModel
public class FeesViewModel extends ViewModel {

    private final StationRepository repository;
    private final NetworkStatus networkStatus;
    private final LiveData<Result<StationSettings>> source;
    private final MutableLiveData<UiState<StationSettings>> state =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<ConsumableEvent<CatalogMessage>> messages =
            new MutableLiveData<>();
    private final Observer<Result<StationSettings>> observer = this::onSettings;

    @Nullable
    private StationSettings current;
    private boolean defaultsRequested;

    /**
     * Creates the view model and starts observing the station settings.
     *
     * @param repository the station settings store
     * @param networkStatus tells whether a write can complete
     */
    @Inject
    public FeesViewModel(@NonNull StationRepository repository,
            @NonNull NetworkStatus networkStatus) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.source = repository.observeSettings();
        source.observeForever(observer);
    }

    @Override
    protected void onCleared() {
        source.removeObserver(observer);
    }

    /** Returns the loading, error or loaded station settings. */
    @NonNull
    public LiveData<UiState<StationSettings>> getState() {
        return state;
    }

    /** Returns one-shot messages for a Snackbar. */
    @NonNull
    public LiveData<ConsumableEvent<CatalogMessage>> getMessages() {
        return messages;
    }

    /** Tries loading again after an error. */
    public void retry() {
        state.setValue(UiState.loading(null));
        repository.ensureDefaults(result -> {
            if (!result.isSuccess()) {
                state.setValue(UiState.error(result.getError(), current));
            }
        });
    }

    /**
     * Validates and saves one fee. Nothing is written when the amount did not change.
     *
     * @param kind which fee
     * @param raw the typed amount in pesos
     * @return null when accepted, otherwise why it was rejected
     */
    @Nullable
    public FieldError submit(@NonNull FeeKind kind, @NonNull String raw) {
        Objects.requireNonNull(kind, "kind");
        FieldError error = CatalogValidator.priceError(Objects.requireNonNull(raw, "raw"));
        if (error != null) {
            return error;
        }
        StationSettings settings = requireSettings();
        long centavos = CatalogValidator.parsePriceCentavos(raw);
        StationSettings.Builder builder = settings.toBuilder();
        switch (kind) {
            case DELIVERY:
                builder.deliveryFeeCentavos(centavos);
                break;
            case FETCH:
                builder.fetchFeeCentavos(centavos);
                break;
            case DEPOSIT:
            default:
                builder.depositCentavos(centavos);
                break;
        }
        StationSettings updated = builder.build();
        if (!updated.equals(settings)) {
            save(updated);
        }
        return null;
    }

    private void save(StationSettings updated) {
        if (!networkStatus.isOnline()) {
            // Put the last saved values back on screen and say why nothing happened.
            state.setValue(UiState.success(requireSettings()));
            messages.setValue(new ConsumableEvent<>(CatalogMessage.ERROR_NEEDS_INTERNET));
            return;
        }
        repository.save(updated, result -> {
            if (result.isSuccess()) {
                apply(updated);
                messages.setValue(new ConsumableEvent<>(CatalogMessage.SAVED));
            } else {
                state.setValue(UiState.success(requireSettings()));
                messages.setValue(new ConsumableEvent<>(
                        result.getError().getKind() == AppError.Kind.NETWORK
                                ? CatalogMessage.ERROR_NEEDS_INTERNET
                                : CatalogMessage.ERROR_GENERIC));
            }
        });
    }

    private void onSettings(Result<StationSettings> result) {
        if (result.isSuccess()) {
            apply(Objects.requireNonNull(result.getValue(), "settings"));
            return;
        }
        AppError error = result.getError();
        if (error.getKind() == AppError.Kind.NOT_FOUND && !defaultsRequested) {
            defaultsRequested = true;
            retry();
            return;
        }
        state.setValue(UiState.error(error, current));
    }

    private void apply(StationSettings settings) {
        current = settings;
        state.setValue(UiState.success(settings));
    }

    @NonNull
    private StationSettings requireSettings() {
        if (current == null) {
            throw new IllegalStateException("Station settings are not loaded yet");
        }
        return current;
    }
}
