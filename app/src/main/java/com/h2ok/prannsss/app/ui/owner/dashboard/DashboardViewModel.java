package com.h2ok.prannsss.app.ui.owner.dashboard;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.order.Greeting;
import com.h2ok.prannsss.app.domain.report.DashboardSummary;
import com.h2ok.prannsss.app.domain.report.ReportRange;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;

/**
 * State of the owner's Dashboard: today's completed sales, the open order queue and the inventory
 * are followed live and worked out into a {@link DashboardSummary}. A source that fails is left
 * out and reported in {@link DashboardContent#getFailed()} while the rest stays on screen; only
 * when every source fails is the whole state an error. "Today" is the Manila day of the clock:
 * call {@link #refresh()} when the screen comes back and about once a minute so a new day starts
 * fresh.
 */
@HiltViewModel
public class DashboardViewModel extends ViewModel {

    /** How many next deliveries the Dashboard lists. */
    public static final int NEXT_DELIVERIES_LIMIT = 3;

    private final AuthRepository auth;
    private final UserRepository users;
    private final OrderRepository orders;
    private final InventoryRepository inventory;
    private final Clock clock;
    private final MutableLiveData<LocalDate> day = new MutableLiveData<>();
    private final MediatorLiveData<UiState<DashboardContent>> state = new MediatorLiveData<>();

    @Nullable
    private Result<List<Order>> queueResult;
    @Nullable
    private Result<List<Order>> completedResult;
    @Nullable
    private Result<List<InventoryItem>> itemsResult;
    @Nullable
    private Result<UserProfile> profileResult;
    @Nullable
    private LiveData<Result<List<Order>>> queueSource;
    @Nullable
    private LiveData<Result<List<Order>>> completedSource;
    @Nullable
    private LiveData<Result<List<InventoryItem>>> itemsSource;
    @Nullable
    private LiveData<Result<UserProfile>> profileSource;

    /**
     * Creates the view model and starts following the data.
     *
     * @param auth tells who is signed in
     * @param users the profile store, for the first name
     * @param orders where the orders live
     * @param inventory where the inventory items live
     * @param clock tells what day it is
     */
    @Inject
    public DashboardViewModel(@NonNull AuthRepository auth, @NonNull UserRepository users,
            @NonNull OrderRepository orders, @NonNull InventoryRepository inventory, @NonNull Clock clock) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.users = Objects.requireNonNull(users, "users");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.clock = Objects.requireNonNull(clock, "clock");
        state.setValue(UiState.loading(null));
        day.setValue(today());
        attach();
    }

    /**
     * Returns the screen state: loading, the dashboard, or an error when nothing could be read.
     *
     * @return live state
     */
    @NonNull
    public LiveData<UiState<DashboardContent>> getState() {
        return state;
    }

    /**
     * Brings the screen up to date with the clock: a new day starts a fresh list of sales, and the
     * greeting and the current hour follow the time. Call it on resume and about once a minute.
     */
    public void refresh() {
        LocalDate now = today();
        if (!now.equals(day.getValue())) {
            completedResult = null;
            day.setValue(now);
            return;
        }
        publish();
    }

    /** Follows all the sources again after an error. */
    public void retry() {
        detach();
        queueResult = null;
        completedResult = null;
        itemsResult = null;
        profileResult = null;
        state.setValue(UiState.loading(null));
        day.setValue(today());
        attach();
    }

    @Override
    protected void onCleared() {
        detach();
    }

    private LocalDate today() {
        return clock.instant().atZone(ReportRange.ZONE).toLocalDate();
    }

    private void attach() {
        queueSource = orders.observeQueue();
        completedSource = Transformations.switchMap(day, date -> {
            ReportRange range = ReportRange.day(date);
            return orders.observeCompletedBetween(range.getStart(), range.getEnd());
        });
        itemsSource = inventory.observeItems();
        state.addSource(queueSource, result -> {
            queueResult = result;
            publish();
        });
        state.addSource(completedSource, result -> {
            completedResult = result;
            publish();
        });
        state.addSource(itemsSource, result -> {
            itemsResult = result;
            publish();
        });
        String uid = auth.currentUid();
        if (uid != null) {
            profileSource = users.observeProfile(uid);
            state.addSource(profileSource, result -> {
                profileResult = result;
                publish();
            });
        }
    }

    private void detach() {
        removeSource(queueSource);
        removeSource(completedSource);
        removeSource(itemsSource);
        removeSource(profileSource);
        queueSource = null;
        completedSource = null;
        itemsSource = null;
        profileSource = null;
    }

    private <T> void removeSource(@Nullable LiveData<T> source) {
        if (source != null) {
            state.removeSource(source);
        }
    }

    private void publish() {
        Result<List<Order>> queue = queueResult;
        Result<List<Order>> completed = completedResult;
        Result<List<InventoryItem>> items = itemsResult;
        if (queue == null || completed == null || items == null) {
            return;
        }
        Set<DashboardSource> failed = EnumSet.noneOf(DashboardSource.class);
        AppError firstError = null;
        if (!completed.isSuccess()) {
            failed.add(DashboardSource.SALES);
            firstError = completed.getError();
        }
        if (!queue.isSuccess()) {
            failed.add(DashboardSource.ORDERS);
            firstError = firstError == null ? queue.getError() : firstError;
        }
        if (!items.isSuccess()) {
            failed.add(DashboardSource.STOCK);
            firstError = firstError == null ? items.getError() : firstError;
        }
        if (failed.size() == DashboardSource.values().length) {
            state.setValue(UiState.error(Objects.requireNonNull(firstError, "error"), null));
            return;
        }
        Instant now = clock.instant();
        Map<String, Order> merged = new LinkedHashMap<>();
        addAll(merged, queue);
        addAll(merged, completed);
        List<InventoryItem> stock = items.isSuccess()
                ? Objects.requireNonNull(items.getValue(), "items") : List.of();
        DashboardSummary summary = DashboardSummary.of(new ArrayList<>(merged.values()), stock, clock,
                NEXT_DELIVERIES_LIMIT);
        Result<UserProfile> profile = profileResult;
        String firstName = profile != null && profile.isSuccess()
                ? Objects.requireNonNull(profile.getValue(), "profile").firstName() : "";
        int hour = now.atZone(ReportRange.ZONE).getHour();
        state.setValue(UiState.success(new DashboardContent(summary, Greeting.periodAt(now), firstName,
                failed, hour)));
    }

    /** Adds the orders of a result by id, so an order in both lists counts once. */
    private static void addAll(Map<String, Order> into, Result<List<Order>> result) {
        if (!result.isSuccess()) {
            return;
        }
        for (Order order : Objects.requireNonNull(result.getValue(), "orders")) {
            into.put(order.getId(), order);
        }
    }
}
