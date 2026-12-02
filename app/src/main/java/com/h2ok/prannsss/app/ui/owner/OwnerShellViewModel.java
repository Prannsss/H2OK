package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.ui.owner.inventory.LowStockCounter;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/**
 * State of the owner shell: the low-stock badge, and the background jobs that give counter sales
 * made offline their real order numbers as soon as the app is online, and (once) give older
 * completed orders their completion time for reports.
 */
@HiltViewModel
public class OwnerShellViewModel extends ViewModel {

    private final LowStockCounter lowStockCounter;
    private final OrderRepository orders;
    private final NetworkStatus network;
    private final NetworkStatus.OnlineListener onlineListener = this::onOnlineChanged;
    private boolean assigning;
    private boolean backfillRunning;
    private boolean backfilled;

    /**
     * Creates the view model and starts watching connectivity.
     *
     * @param lowStockCounter counts items at or below their reorder level
     * @param orders assigns pending order numbers
     * @param network tells when the device goes online
     */
    @Inject
    public OwnerShellViewModel(@NonNull LowStockCounter lowStockCounter,
            @NonNull OrderRepository orders, @NonNull NetworkStatus network) {
        this.lowStockCounter = Objects.requireNonNull(lowStockCounter, "lowStockCounter");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.network = Objects.requireNonNull(network, "network");
        network.addOnlineListener(onlineListener);
    }

    /**
     * Returns how many inventory items are low.
     *
     * @return live count
     */
    @NonNull
    public LiveData<Integer> getLowStockCount() {
        return lowStockCounter.getLowCount();
    }

    /**
     * Gives real numbers to sales saved offline, if the device is online and a run is not already
     * going. The screen calls this each time the owner shell starts; it also runs by itself whenever
     * the device goes from offline to online. Failures are not shown: the sales stay pending and
     * the next trigger tries again.
     */
    public void syncPendingNumbers() {
        if (assigning || !network.isOnline()) {
            return;
        }
        assigning = true;
        orders.assignPendingNumbers(result -> {
            assigning = false;
            backfillCompletedAt();
        });
    }

    /**
     * Gives the completion time to older completed orders, once per app start: it runs after the
     * order numbers are assigned, never twice at the same time, and not again once it succeeded. A
     * failure (for example no connection) is not shown; the next trigger tries again.
     */
    private void backfillCompletedAt() {
        if (backfilled || backfillRunning) {
            return;
        }
        backfillRunning = true;
        orders.backfillCompletedAt(result -> {
            backfillRunning = false;
            backfilled = result.isSuccess();
        });
    }

    private void onOnlineChanged(boolean online) {
        if (online) {
            syncPendingNumbers();
        }
    }

    @Override
    protected void onCleared() {
        network.removeOnlineListener(onlineListener);
    }
}
