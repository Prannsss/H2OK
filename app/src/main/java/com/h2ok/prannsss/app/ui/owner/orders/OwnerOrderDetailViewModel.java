package com.h2ok.prannsss.app.ui.owner.orders;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.order.OrderAction;
import com.h2ok.prannsss.app.domain.order.OrderTransitions;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/**
 * State of one order on the owner's detail screen. The order follows the repository live, so the
 * status, timeline and buttons change as soon as anything moves the order, here or on another
 * device.
 */
@HiltViewModel
public class OwnerOrderDetailViewModel extends ViewModel {

    /** Navigation argument that holds the order id. */
    public static final String ARG_ORDER_ID = "orderId";

    private final OrderRepository orders;
    private final CustomerRepository customers;
    private final OwnerOrderActions actions;
    private final String orderId;
    private final MediatorLiveData<UiState<OrderDetail>> state = new MediatorLiveData<>();
    private final MutableLiveData<ConsumableEvent<OrderEvent>> events = new MutableLiveData<>();
    private final MutableLiveData<String> customerId = new MutableLiveData<>();

    @Nullable
    private LiveData<Result<Order>> orderSource;
    @Nullable
    private Result<Order> latestOrder;
    @Nullable
    private Result<Customer> latestCustomer;

    /**
     * Creates the view model and starts following the order and its customer.
     *
     * @param handle holds the order id
     * @param orders where the order lives
     * @param customers where the customer's mobile number lives
     * @param actions the owner's order actions
     */
    @Inject
    public OwnerOrderDetailViewModel(@NonNull SavedStateHandle handle,
            @NonNull OrderRepository orders, @NonNull CustomerRepository customers,
            @NonNull OwnerOrderActions actions) {
        Objects.requireNonNull(handle, "handle");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.customers = Objects.requireNonNull(customers, "customers");
        this.actions = Objects.requireNonNull(actions, "actions");
        String id = handle.get(ARG_ORDER_ID);
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("The order detail needs the argument " + ARG_ORDER_ID);
        }
        this.orderId = id;
        state.setValue(UiState.loading(null));
        attachOrder();
        state.addSource(Transformations.switchMap(customerId, customers::observeCustomer),
                result -> {
                    latestCustomer = result;
                    publish();
                });
    }

    /**
     * Returns the screen state: loading, the order detail, or an error.
     *
     * @return live state
     */
    @NonNull
    public LiveData<UiState<OrderDetail>> getState() {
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

    /** Follows the order again after an error or a stale change. */
    public void retry() {
        if (orderSource != null) {
            state.removeSource(orderSource);
        }
        state.setValue(UiState.loading(null));
        latestOrder = null;
        attachOrder();
    }

    /** Runs the primary action: a simple step at once, Complete and the delivery note in a sheet. */
    public void onPrimaryAction() {
        Order order = currentOrder();
        OrderAction action = order == null ? null : OrderTransitions.primaryAction(order);
        if (order != null && action != null) {
            run(order, action);
        }
    }

    /**
     * Runs an entry of the overflow menu.
     *
     * @param item the chosen entry, required
     */
    public void onOverflow(@NonNull OrderDetail.Overflow item) {
        Order order = currentOrder();
        if (order == null) {
            return;
        }
        switch (Objects.requireNonNull(item, "item")) {
            case RIDER_NOTE:
                events.setValue(new ConsumableEvent<>(
                        OrderEvent.opening(OrderSheetKind.RIDER_NOTE, order.getId())));
                break;
            case DECLINE:
                run(order, OrderAction.DECLINE);
                break;
            case VOID:
                run(order, OrderAction.VOID);
                break;
            default:
                throw new IllegalStateException("Unknown menu entry " + item);
        }
    }

    private void run(Order order, OrderAction action) {
        actions.perform(order, action, event -> {
            events.setValue(new ConsumableEvent<>(event));
            OrderNotice notice = event.getNotice();
            if (notice != null && notice.getKind() == OrderNotice.Kind.STALE) {
                retry();
            }
        });
    }

    @Nullable
    private Order currentOrder() {
        Result<Order> result = latestOrder;
        return result != null && result.isSuccess() ? result.getValue() : null;
    }

    private void attachOrder() {
        orderSource = orders.observeOrder(orderId);
        state.addSource(orderSource, result -> {
            latestOrder = result;
            if (result.isSuccess()) {
                String customer = Objects.requireNonNull(result.getValue()).getCustomerId();
                if (customer != null && !customer.equals(customerId.getValue())) {
                    latestCustomer = null;
                    customerId.setValue(customer);
                }
            }
            publish();
        });
    }

    private void publish() {
        Result<Order> orderResult = latestOrder;
        if (orderResult == null) {
            return;
        }
        if (!orderResult.isSuccess()) {
            state.setValue(UiState.error(orderResult.getError(), null));
            return;
        }
        Result<Customer> customerResult = latestCustomer;
        Customer customer = customerResult != null && customerResult.isSuccess()
                ? customerResult.getValue() : null;
        state.setValue(UiState.success(OrderDetail.of(
                Objects.requireNonNull(orderResult.getValue()),
                customer == null ? null : customer.getMobile())));
    }
}
