package com.h2ok.prannsss.app.ui.owner.orders;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.order.OrderAction;
import com.h2ok.prannsss.app.domain.order.OrderQueue;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * State of the owner's Orders tab: the live queue grouped into New, Active and Done, the chosen
 * segment, and the one-tap actions on the cards. The screen calls {@link #regroup()} every minute
 * so the "New order" highlight and the Done window stay right without a new order arriving.
 */
@HiltViewModel
public class OwnerOrdersViewModel extends ViewModel {

    private final OrderRepository orders;
    private final OwnerOrderActions actions;
    private final Clock clock;
    private final MediatorLiveData<UiState<OrdersContent>> state = new MediatorLiveData<>();
    private final MutableLiveData<ConsumableEvent<OrderEvent>> events = new MutableLiveData<>();

    @Nullable
    private LiveData<Result<List<Order>>> source;
    @Nullable
    private Result<List<Order>> latest;
    private OrderQueue.Segment segment = OrderQueue.Segment.NEW;

    /**
     * Creates the view model and starts following the queue.
     *
     * @param orders where the owner's orders live
     * @param actions the owner's order actions
     * @param clock tells the current time
     */
    @Inject
    public OwnerOrdersViewModel(@NonNull OrderRepository orders, @NonNull OwnerOrderActions actions,
            @NonNull Clock clock) {
        this.orders = Objects.requireNonNull(orders, "orders");
        this.actions = Objects.requireNonNull(actions, "actions");
        this.clock = Objects.requireNonNull(clock, "clock");
        state.setValue(UiState.loading(null));
        attach();
    }

    /**
     * Returns the screen state: loading, the grouped orders, or an error.
     *
     * @return live state
     */
    @NonNull
    public LiveData<UiState<OrdersContent>> getState() {
        return state;
    }

    /**
     * Returns the one-time events: messages to show and sheets to open.
     *
     * @return live events
     */
    @NonNull
    public LiveData<ConsumableEvent<OrderEvent>> getEvents() {
        return events;
    }

    /**
     * Returns the chosen segment.
     *
     * @return New, Active or Done
     */
    @NonNull
    public OrderQueue.Segment getSegment() {
        return segment;
    }

    /**
     * Chooses which segment to list.
     *
     * @param chosen the segment, required
     */
    public void selectSegment(@NonNull OrderQueue.Segment chosen) {
        segment = Objects.requireNonNull(chosen, "chosen");
        publish();
    }

    /** Groups the orders again with the current time. Call it about once a minute. */
    public void regroup() {
        publish();
    }

    /** Follows the queue again after an error. */
    public void retry() {
        if (source != null) {
            state.removeSource(source);
        }
        state.setValue(UiState.loading(null));
        latest = null;
        attach();
    }

    /**
     * Runs the primary action of an order card: a simple step happens at once, Complete and the
     * delivery note open a sheet.
     *
     * @param orderId the order, required
     * @param action the action the card showed, required
     */
    public void onPrimaryAction(@NonNull String orderId, @NonNull OrderAction action) {
        Order order = find(Objects.requireNonNull(orderId, "orderId"));
        if (order == null) {
            return;
        }
        actions.perform(order, action, event -> {
            events.setValue(new ConsumableEvent<>(event));
            OrderNotice notice = event.getNotice();
            if (notice != null && notice.getKind() == OrderNotice.Kind.STALE) {
                publish();
            }
        });
    }

    private void attach() {
        source = orders.observeQueue();
        state.addSource(source, result -> {
            latest = result;
            publish();
        });
    }

    @Nullable
    private Order find(String orderId) {
        Result<List<Order>> result = latest;
        if (result == null || !result.isSuccess()) {
            return null;
        }
        for (Order order : Objects.requireNonNull(result.getValue())) {
            if (order.getId().equals(orderId)) {
                return order;
            }
        }
        return null;
    }

    private void publish() {
        Result<List<Order>> result = latest;
        if (result == null) {
            return;
        }
        if (!result.isSuccess()) {
            state.setValue(UiState.error(result.getError(), null));
            return;
        }
        Instant now = clock.instant();
        OrderQueue queue = OrderQueue.of(Objects.requireNonNull(result.getValue()), now);
        List<OrderCardModel> cards = new ArrayList<>();
        for (Order order : queue.get(segment)) {
            cards.add(OrderCardModel.of(order, now));
        }
        state.setValue(UiState.success(new OrdersContent(segment,
                queue.count(OrderQueue.Segment.NEW), queue.count(OrderQueue.Segment.ACTIVE),
                queue.count(OrderQueue.Segment.DONE), cards)));
    }
}
