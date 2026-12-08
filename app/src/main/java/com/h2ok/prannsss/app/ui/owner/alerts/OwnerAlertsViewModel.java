package com.h2ok.prannsss.app.ui.owner.alerts;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.data.repo.MaintenanceRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.report.OwnerAlerts;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.util.Objects;

import javax.inject.Inject;

/**
 * State of the owner's Alerts screen: new orders, orders cancelled today, low stock and
 * maintenance due, all worked out live from the order queue, inventory and maintenance tasks.
 * Listening stops while the screen is out of sight.
 */
@HiltViewModel
public class OwnerAlertsViewModel extends ViewModel implements ScreenVisibility {

    private final MutableLiveData<UiState<OwnerAlerts>> state = new MutableLiveData<>(UiState.loading(null));
    private final AlertsFeed feed;

    /**
     * Creates the view model and starts following the data.
     *
     * @param orders where the order queue lives
     * @param inventory where the items live
     * @param maintenance where the maintenance tasks live
     * @param clock tells what day it is
     */
    @Inject
    public OwnerAlertsViewModel(@NonNull OrderRepository orders, @NonNull InventoryRepository inventory,
            @NonNull MaintenanceRepository maintenance, @NonNull Clock clock) {
        feed = new AlertsFeed(orders, inventory, maintenance, clock, state::setValue);
        feed.start();
    }

    /**
     * Returns the loading, failed or loaded alerts.
     *
     * @return the state
     */
    @NonNull
    public LiveData<UiState<OwnerAlerts>> getState() {
        return state;
    }

    /** Follows the data again after an error. */
    public void retry() {
        state.setValue(UiState.loading(null));
        feed.start();
    }

    @Override
    public void onScreenShown() {
        feed.resume();
    }

    @Override
    public void onScreenHidden() {
        feed.pause();
    }

    @Override
    protected void onCleared() {
        feed.stop();
    }
}
