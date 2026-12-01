package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.StationSettings;

import java.util.List;

/** The station's shared settings. */
public interface StationRepository {

    /**
     * Observes the station settings.
     *
     * @return live settings
     */
    @NonNull
    LiveData<Result<StationSettings>> observeSettings();

    /**
     * Saves the settings (owner only). Stage 7 reuses this call for the default utang limit for new
     * customers: change {@code StationSettings#getDefaultCreditLimitCentavos()} with
     * {@code settings.toBuilder().defaultCreditLimitCentavos(...)} and save. The field is already
     * stored in {@code station/settings} ({@code defaultCreditLimit}).
     *
     * @param settings the new settings
     * @param callback receives success or an error
     */
    void save(@NonNull StationSettings settings, @NonNull Callback<Void> callback);

    /**
     * Creates the default settings if none exist yet; does nothing otherwise.
     *
     * @param callback receives success or an error
     */
    void ensureDefaults(@NonNull Callback<Void> callback);

    /**
     * Saves only the delivery slots (owner only), keeping the other settings. If the settings
     * document does not exist yet it is created from the defaults with these slots. Slots are
     * sorted by start time and must not overlap (see {@code SlotRules.normalize}).
     *
     * <p>The default implementation fails with {@code UNKNOWN}; real implementations override it.
     *
     * @param slots the daily windows buyers can choose, may be empty
     * @param callback receives success or an error
     */
    default void saveSlots(@NonNull List<DeliverySlot> slots, @NonNull Callback<Void> callback) {
        callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "saveSlots is not implemented")));
    }
}
