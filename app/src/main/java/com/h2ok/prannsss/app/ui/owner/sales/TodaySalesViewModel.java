package com.h2ok.prannsss.app.ui.owner.sales;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * State of today's sales: the day's total and per-method split, and the list of sales. "Today" is
 * the day in Philippine time; call {@link #onResume()} when the screen comes back so a new day
 * starts a fresh list.
 */
@HiltViewModel
public class TodaySalesViewModel extends ViewModel {

    private final Clock clock;
    private final ZoneId zone = SalesFormats.ZONE;
    private final MutableLiveData<LocalDate> day = new MutableLiveData<>();
    private final MediatorLiveData<UiState<TodaySales>> state = new MediatorLiveData<>();

    /**
     * Creates the view model and starts observing today's sales.
     *
     * @param orders where the orders live
     * @param clock tells what day it is
     */
    @Inject
    public TodaySalesViewModel(@NonNull OrderRepository orders, @NonNull Clock clock) {
        Objects.requireNonNull(orders, "orders");
        this.clock = Objects.requireNonNull(clock, "clock");
        state.setValue(UiState.loading(null));
        LiveData<Result<List<Order>>> source = Transformations.switchMap(day,
                ignored -> orders.observeTodaySales(zone));
        state.addSource(source, this::onOrders);
        day.setValue(today());
    }

    /**
     * Returns the state: loading, today's sales, or an error.
     *
     * @return live state
     */
    @NonNull
    public LiveData<UiState<TodaySales>> getState() {
        return state;
    }

    /** Starts a fresh list when midnight has passed since the screen was last shown. */
    public void onResume() {
        LocalDate now = today();
        if (!now.equals(day.getValue())) {
            day.setValue(now);
        }
    }

    /** Loads today's sales again after an error. */
    public void retry() {
        state.setValue(UiState.loading(null));
        day.setValue(today());
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(zone));
    }

    private void onOrders(Result<List<Order>> result) {
        if (result.isSuccess()) {
            state.setValue(UiState.success(TodaySales.of(
                    Objects.requireNonNull(result.getValue()))));
        } else {
            state.setValue(UiState.error(result.getError(), null));
        }
    }
}
