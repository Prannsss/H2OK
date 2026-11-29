package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.StationSettings;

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
     * Saves the settings (owner only).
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
}
