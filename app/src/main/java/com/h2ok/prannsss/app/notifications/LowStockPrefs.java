package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import java.util.Set;

/** Device-local memory of the inventory items the owner was already told are low. */
public interface LowStockPrefs {

    /**
     * Returns the remembered ids.
     *
     * @return an unmodifiable set, empty before the first check
     */
    @NonNull
    Set<String> getLowIds();

    /**
     * Replaces the remembered ids.
     *
     * @param lowIds the ids to remember, required
     */
    void setLowIds(@NonNull Set<String> lowIds);
}
