package com.h2ok.prannsss.app.ui.owner.customers;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/** State and save of Settings, Credit: the utang limit new customers start with. */
@HiltViewModel
public class DefaultCreditLimitViewModel extends ViewModel {

    private final StationRepository station;
    private final NetworkStatus networkStatus;
    private final LiveData<Result<StationSettings>> source;
    private final MutableLiveData<Long> limit = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<CustomerMessage>> failures = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<CustomerMessage>> saved = new MutableLiveData<>();
    @Nullable
    private StationSettings latest;
    private final Observer<Result<StationSettings>> observer = result -> {
        latest = result.isSuccess() ? result.getValue() : null;
        if (latest != null) {
            limit.setValue(latest.getDefaultCreditLimitCentavos());
        }
    };

    /**
     * Creates the view model and starts observing the station settings.
     *
     * @param station the station settings store
     * @param networkStatus tells whether a write can complete
     */
    @Inject
    public DefaultCreditLimitViewModel(@NonNull StationRepository station,
            @NonNull NetworkStatus networkStatus) {
        this.station = Objects.requireNonNull(station, "station");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.source = station.observeSettings();
        source.observeForever(observer);
    }

    @Override
    protected void onCleared() {
        source.removeObserver(observer);
    }

    /** Returns the default limit in centavos; empty until the station settings are read. */
    @NonNull
    public LiveData<Long> getLimitCentavos() {
        return limit;
    }

    /** Returns true while the limit is being saved. */
    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /** Returns one-shot failures to show inside the sheet. */
    @NonNull
    public LiveData<ConsumableEvent<CustomerMessage>> getFailures() {
        return failures;
    }

    /** Emits once after the limit was saved, so the sheet can close. */
    @NonNull
    public LiveData<ConsumableEvent<CustomerMessage>> getSaved() {
        return saved;
    }

    /**
     * Saves the default limit.
     *
     * @param centavos the typed limit, null when empty
     * @return false when the amount is missing or zero and nothing was saved
     */
    public boolean save(@Nullable Long centavos) {
        if (centavos == null || centavos <= 0L) {
            return false;
        }
        StationSettings current = latest;
        if (current == null) {
            failures.setValue(new ConsumableEvent<>(CustomerMessage.STATION_UNAVAILABLE));
            return true;
        }
        if (!networkStatus.isOnline()) {
            failures.setValue(new ConsumableEvent<>(CustomerMessage.NEEDS_INTERNET));
            return true;
        }
        saving.setValue(true);
        station.save(current.toBuilder().defaultCreditLimitCentavos(centavos).build(), result -> {
            saving.setValue(false);
            if (result.isSuccess()) {
                saved.setValue(new ConsumableEvent<>(CustomerMessage.DEFAULT_LIMIT_SAVED));
            } else {
                failures.setValue(new ConsumableEvent<>(CustomerMessage.of(result.getError())));
            }
        });
        return true;
    }
}
