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
 * How many alerts need the owner's action (new orders, low stock, maintenance due), for the badge
 * on the Dashboard bell. A failure leaves the last count (0 at first). Listening stops while the
 * Dashboard is out of sight.
 */
@HiltViewModel
public class AlertCountViewModel extends ViewModel implements ScreenVisibility {

    private final MutableLiveData<Integer> count = new MutableLiveData<>(0);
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
    public AlertCountViewModel(@NonNull OrderRepository orders, @NonNull InventoryRepository inventory,
            @NonNull MaintenanceRepository maintenance, @NonNull Clock clock) {
        feed = new AlertsFeed(orders, inventory, maintenance, clock, this::onState);
        feed.start();
    }

    /**
     * Returns the number of alerts that need action.
     *
     * @return live count, never null
     */
    @NonNull
    public LiveData<Integer> getCount() {
        return count;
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

    private void onState(UiState<OwnerAlerts> state) {
        OwnerAlerts alerts = state.getData();
        if (alerts != null && !Objects.equals(count.getValue(), alerts.getBadgeCount())) {
            count.setValue(alerts.getBadgeCount());
        }
    }
}
