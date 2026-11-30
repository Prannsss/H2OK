package com.h2ok.prannsss.app.ui.buyer.orders;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/** State of the Orders tab: the signed-in buyer's orders, in progress and past, live. */
@HiltViewModel
public class OrdersViewModel extends ViewModel {

    private final AuthRepository auth;
    private final OrderRepository orders;
    private final MediatorLiveData<UiState<OrdersList>> state = new MediatorLiveData<>();

    @Nullable
    private LiveData<Result<List<Order>>> source;

    /**
     * Creates the view model and starts following the orders.
     *
     * @param auth tells who is signed in
     * @param orders the order store
     */
    @Inject
    public OrdersViewModel(@NonNull AuthRepository auth, @NonNull OrderRepository orders) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.orders = Objects.requireNonNull(orders, "orders");
        state.setValue(UiState.loading(null));
        attach();
    }

    /**
     * Returns the screen state: loading, the sections, or an error.
     *
     * @return live state
     */
    @NonNull
    public LiveData<UiState<OrdersList>> getState() {
        return state;
    }

    /** Follows the orders again after an error. */
    public void retry() {
        detach();
        state.setValue(UiState.loading(null));
        attach();
    }

    @Override
    protected void onCleared() {
        detach();
    }

    private void attach() {
        String uid = auth.currentUid();
        if (uid == null) {
            state.setValue(UiState.error(
                    AppError.of(AppError.Kind.NOT_SIGNED_IN, "No signed-in user"), null));
            return;
        }
        source = orders.observeMyOrders(uid);
        state.addSource(source, result -> {
            if (result.isSuccess()) {
                state.setValue(UiState.success(OrdersList.of(
                        Objects.requireNonNull(result.getValue(), "orders"))));
            } else {
                state.setValue(UiState.error(result.getError(), null));
            }
        });
    }

    private void detach() {
        if (source != null) {
            state.removeSource(source);
            source = null;
        }
    }
}
