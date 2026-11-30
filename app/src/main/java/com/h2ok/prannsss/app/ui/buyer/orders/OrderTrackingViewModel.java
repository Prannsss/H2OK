package com.h2ok.prannsss.app.ui.buyer.orders;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/**
 * State and actions of the order tracking screen. The order follows the repository live, so the
 * timeline moves on, and the Cancel button disappears, as soon as the owner changes the status.
 */
@HiltViewModel
public class OrderTrackingViewModel extends ViewModel {

    /** Navigation argument that holds the order id. */
    public static final String ARG_ORDER_ID = "orderId";

    private final OrderRepository orders;
    private final NetworkStatus networkStatus;
    private final String orderId;
    private final MediatorLiveData<UiState<OrderTracking>> state = new MediatorLiveData<>();
    private final MutableLiveData<Boolean> cancelling = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<TrackingMessage>> messages = new MutableLiveData<>();

    @Nullable
    private LiveData<Result<Order>> orderSource;
    @Nullable
    private Result<Order> latestOrder;
    @Nullable
    private Result<StationSettings> latestStation;
    @Nullable
    private Order currentOrder;

    /**
     * Creates the view model and starts following the order and the station settings.
     *
     * @param handle holds the order id
     * @param orders where the order lives
     * @param station where the station phone lives
     * @param networkStatus tells whether a cancel can complete
     */
    @Inject
    public OrderTrackingViewModel(@NonNull SavedStateHandle handle, @NonNull OrderRepository orders,
            @NonNull StationRepository station, @NonNull NetworkStatus networkStatus) {
        Objects.requireNonNull(handle, "handle");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        String id = handle.get(ARG_ORDER_ID);
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Tracking needs the argument " + ARG_ORDER_ID);
        }
        this.orderId = id;
        state.setValue(UiState.loading(null));
        attachOrder();
        state.addSource(Objects.requireNonNull(station, "station").observeSettings(), result -> {
            latestStation = result;
            publish();
        });
    }

    /**
     * Returns the screen state: loading, the order with its timeline, or an error.
     *
     * @return live state
     */
    @NonNull
    public LiveData<UiState<OrderTracking>> getState() {
        return state;
    }

    /**
     * Tells whether a cancel is running.
     *
     * @return live flag
     */
    @NonNull
    public LiveData<Boolean> getCancelling() {
        return cancelling;
    }

    /**
     * Returns one-shot messages for a Snackbar.
     *
     * @return live events
     */
    @NonNull
    public LiveData<ConsumableEvent<TrackingMessage>> getMessages() {
        return messages;
    }

    /** Follows the order again after an error. */
    public void retry() {
        if (orderSource != null) {
            state.removeSource(orderSource);
        }
        state.setValue(UiState.loading(null));
        latestOrder = null;
        attachOrder();
    }

    /**
     * Cancels the order. Only a PENDING order can be cancelled, and it needs a connection. The
     * screen asks the buyer to confirm before calling this.
     */
    public void cancelOrder() {
        Order order = currentOrder;
        if (order == null || !order.isCancellable() || Boolean.TRUE.equals(cancelling.getValue())) {
            return;
        }
        if (!networkStatus.isOnline()) {
            messages.setValue(new ConsumableEvent<>(TrackingMessage.ERROR_NEEDS_INTERNET));
            return;
        }
        cancelling.setValue(true);
        orders.cancelOrder(order, result -> {
            cancelling.setValue(false);
            if (result.isSuccess()) {
                messages.setValue(new ConsumableEvent<>(TrackingMessage.ORDER_CANCELLED));
            } else {
                messages.setValue(new ConsumableEvent<>(failureMessage(result.getError())));
            }
        });
    }

    private static TrackingMessage failureMessage(AppError error) {
        switch (error.getKind()) {
            case NETWORK:
                return TrackingMessage.ERROR_NEEDS_INTERNET;
            case PERMISSION_DENIED:
            case INVALID_INPUT:
                return TrackingMessage.CANNOT_CANCEL;
            default:
                return TrackingMessage.ERROR_GENERIC;
        }
    }

    private void attachOrder() {
        orderSource = orders.observeOrder(orderId);
        state.addSource(orderSource, result -> {
            latestOrder = result;
            publish();
        });
    }

    private void publish() {
        Result<Order> orderResult = latestOrder;
        if (orderResult == null) {
            return;
        }
        if (!orderResult.isSuccess()) {
            currentOrder = null;
            state.setValue(UiState.error(orderResult.getError(), null));
            return;
        }
        Order order = Objects.requireNonNull(orderResult.getValue(), "order");
        currentOrder = order;
        Result<StationSettings> stationResult = latestStation;
        StationSettings settings = stationResult != null && stationResult.isSuccess()
                ? stationResult.getValue() : null;
        state.setValue(UiState.success(
                new OrderTracking(order, settings == null ? null : settings.getPhone())));
    }
}
