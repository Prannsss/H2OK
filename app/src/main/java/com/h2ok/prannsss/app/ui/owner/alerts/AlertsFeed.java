package com.h2ok.prannsss.app.ui.owner.alerts;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.data.repo.MaintenanceRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.report.OwnerAlerts;
import com.h2ok.prannsss.app.ui.common.PausableSource;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Follows the orders, inventory and maintenance tasks and turns them into {@link OwnerAlerts}.
 * A source that fails counts as empty; only when all three fail is the result an error. Each
 * source can be paused while its screen is out of sight (see {@link PausableSource}). Shared by
 * the Alerts screen and the Dashboard bell.
 */
final class AlertsFeed {

    private final OrderRepository orders;
    private final InventoryRepository inventory;
    private final MaintenanceRepository maintenance;
    private final Clock clock;
    private final Consumer<UiState<OwnerAlerts>> output;
    private final PausableSource<Result<List<Order>>> orderSource = new PausableSource<>(this::onOrders);
    private final PausableSource<Result<List<InventoryItem>>> itemSource = new PausableSource<>(this::onItems);
    private final PausableSource<Result<List<MaintenanceTask>>> taskSource = new PausableSource<>(this::onTasks);

    @Nullable
    private Result<List<Order>> latestOrders;
    @Nullable
    private Result<List<InventoryItem>> latestItems;
    @Nullable
    private Result<List<MaintenanceTask>> latestTasks;

    AlertsFeed(@NonNull OrderRepository orders, @NonNull InventoryRepository inventory,
            @NonNull MaintenanceRepository maintenance, @NonNull Clock clock,
            @NonNull Consumer<UiState<OwnerAlerts>> output) {
        this.orders = Objects.requireNonNull(orders, "orders");
        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.maintenance = Objects.requireNonNull(maintenance, "maintenance");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.output = Objects.requireNonNull(output, "output");
    }

    /** Starts following all three sources, forgetting what was read before. */
    void start() {
        latestOrders = null;
        latestItems = null;
        latestTasks = null;
        orderSource.attach(orders.observeQueue());
        itemSource.attach(inventory.observeItems());
        taskSource.attach(maintenance.observeTasks());
    }

    /** Stops listening while the screen is out of sight. */
    void pause() {
        orderSource.pause();
        itemSource.pause();
        taskSource.pause();
    }

    /** Listens again; the last values arrive at once, and the ages are worked out afresh. */
    void resume() {
        orderSource.resume();
        itemSource.resume();
        taskSource.resume();
        publish();
    }

    /** Lets go of every source for good. */
    void stop() {
        orderSource.detach();
        itemSource.detach();
        taskSource.detach();
    }

    private void onOrders(Result<List<Order>> result) {
        latestOrders = result;
        publish();
    }

    private void onItems(Result<List<InventoryItem>> result) {
        latestItems = result;
        publish();
    }

    private void onTasks(Result<List<MaintenanceTask>> result) {
        latestTasks = result;
        publish();
    }

    private void publish() {
        Result<List<Order>> o = latestOrders;
        Result<List<InventoryItem>> i = latestItems;
        Result<List<MaintenanceTask>> t = latestTasks;
        if (o == null || i == null || t == null) {
            return;
        }
        if (!o.isSuccess() && !i.isSuccess() && !t.isSuccess()) {
            AppError error = Objects.requireNonNull(o.getError(), "error");
            output.accept(UiState.error(error, null));
            return;
        }
        output.accept(UiState.success(OwnerAlerts.of(valueOrEmpty(o), valueOrEmpty(i), valueOrEmpty(t),
                clock.instant())));
    }

    private static <T> List<T> valueOrEmpty(Result<List<T>> result) {
        return result.isSuccess() ? Objects.requireNonNull(result.getValue(), "value") : List.of();
    }
}
