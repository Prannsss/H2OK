package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.SlotRules;

import java.util.List;

/** In-memory {@link StationRepository}; starts with no settings document. */
public class FakeStationRepository implements StationRepository {

    private final MutableLiveData<Result<StationSettings>> live = new MutableLiveData<>();
    private AppError failure;
    private int ensureDefaultsCount;

    /** Creates the fake with a missing settings document (observers get NOT_FOUND). */
    public FakeStationRepository() {
        live.setValue(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No settings")));
    }

    /** Stores settings and notifies observers. */
    public void setSettings(@NonNull StationSettings settings) {
        live.setValue(Result.success(settings));
    }

    /** Makes save and ensureDefaults fail with the error; null clears. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    public int getEnsureDefaultsCount() {
        return ensureDefaultsCount;
    }

    @NonNull
    @Override
    public LiveData<Result<StationSettings>> observeSettings() {
        return live;
    }

    @Override
    public void save(@NonNull StationSettings settings, @NonNull Callback<Void> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        live.setValue(Result.success(settings));
        callback.onResult(Result.success(null));
    }

    @Override
    public void ensureDefaults(@NonNull Callback<Void> callback) {
        ensureDefaultsCount++;
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        Result<StationSettings> current = live.getValue();
        if (current == null || !current.isSuccess()) {
            live.setValue(Result.success(StationSettings.defaults()));
        }
        callback.onResult(Result.success(null));
    }

    @Override
    public void saveSlots(@NonNull List<DeliverySlot> slots, @NonNull Callback<Void> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        List<DeliverySlot> normalized;
        try {
            normalized = SlotRules.normalize(slots);
        } catch (IllegalArgumentException e) {
            callback.onResult(Result.failure(new AppError(AppError.Kind.INVALID_INPUT, e.getMessage(), e)));
            return;
        }
        Result<StationSettings> current = live.getValue();
        StationSettings base = current != null && current.isSuccess() ? current.getValue()
                : StationSettings.defaults();
        live.setValue(Result.success(base.toBuilder().slots(normalized).build()));
        callback.onResult(Result.success(null));
    }
}
