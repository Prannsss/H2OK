package com.h2ok.prannsss.app.ui.buyer.home;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.order.BuyerOrders;
import com.h2ok.prannsss.app.domain.order.Greeting;
import com.h2ok.prannsss.app.domain.order.SlotRules;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.owner.StationStatusCalculator;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * State of the buyer Home screen: greeting, station status, the active order, the order that
 * "Reorder last" repeats and today's prices. Everything follows the live repositories. The orders
 * are the core of the screen, so a failure there is an error; the profile, station settings and
 * catalog degrade quietly (no name, no chip, no prices).
 */
@HiltViewModel
public class BuyerHomeViewModel extends ViewModel {

    private static final long MILLIS_PER_MINUTE = 60_000L;

    private final AuthRepository auth;
    private final UserRepository users;
    private final OrderRepository orders;
    private final StationRepository station;
    private final CatalogRepository catalog;
    private final Clock clock;
    private final MediatorLiveData<UiState<BuyerHomeState>> state = new MediatorLiveData<>();

    @Nullable
    private Result<UserProfile> profileResult;
    @Nullable
    private Result<List<Order>> ordersResult;
    @Nullable
    private Result<StationSettings> stationResult;
    @Nullable
    private Result<Catalog> catalogResult;
    @Nullable
    private LiveData<Result<UserProfile>> profileSource;
    @Nullable
    private LiveData<Result<List<Order>>> ordersSource;
    @Nullable
    private LiveData<Result<StationSettings>> stationSource;
    @Nullable
    private LiveData<Result<Catalog>> catalogSource;

    /**
     * Creates the view model and starts following the data.
     *
     * @param auth tells who is signed in
     * @param users the profile store
     * @param orders the order store
     * @param station the station settings store
     * @param catalog the catalog store
     * @param clock the clock that tells the current time
     */
    @Inject
    public BuyerHomeViewModel(@NonNull AuthRepository auth, @NonNull UserRepository users,
            @NonNull OrderRepository orders, @NonNull StationRepository station,
            @NonNull CatalogRepository catalog, @NonNull Clock clock) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.users = Objects.requireNonNull(users, "users");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.station = Objects.requireNonNull(station, "station");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.clock = Objects.requireNonNull(clock, "clock");
        state.setValue(UiState.loading(null));
        attach();
    }

    /**
     * Returns the screen state: loading, the Home content, or an error.
     *
     * @return live state
     */
    @NonNull
    public LiveData<UiState<BuyerHomeState>> getState() {
        return state;
    }

    /** Follows the data again after an error. */
    public void retry() {
        detach();
        profileResult = null;
        ordersResult = null;
        stationResult = null;
        catalogResult = null;
        state.setValue(UiState.loading(null));
        attach();
    }

    /** Re-evaluates the greeting and the station status against the clock. */
    public void refresh() {
        publish();
    }

    /**
     * Returns how long until the clock shows the next whole minute.
     *
     * @return milliseconds
     */
    public long millisUntilNextMinute() {
        return MILLIS_PER_MINUTE - Math.floorMod(clock.millis(), MILLIS_PER_MINUTE);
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
        profileSource = users.observeProfile(uid);
        ordersSource = orders.observeMyOrders(uid);
        stationSource = station.observeSettings();
        catalogSource = catalog.observeCatalog();
        state.addSource(profileSource, result -> {
            profileResult = result;
            publish();
        });
        state.addSource(ordersSource, result -> {
            ordersResult = result;
            publish();
        });
        state.addSource(stationSource, result -> {
            stationResult = result;
            publish();
        });
        state.addSource(catalogSource, result -> {
            catalogResult = result;
            publish();
        });
    }

    private void detach() {
        removeSource(profileSource);
        removeSource(ordersSource);
        removeSource(stationSource);
        removeSource(catalogSource);
        profileSource = null;
        ordersSource = null;
        stationSource = null;
        catalogSource = null;
    }

    private <T> void removeSource(@Nullable LiveData<T> source) {
        if (source != null) {
            state.removeSource(source);
        }
    }

    private void publish() {
        if (ordersResult == null || profileResult == null || stationResult == null
                || catalogResult == null) {
            return;
        }
        if (!ordersResult.isSuccess()) {
            state.setValue(UiState.error(ordersResult.getError(), null));
            return;
        }
        Instant now = clock.instant();
        List<Order> list = Objects.requireNonNull(ordersResult.getValue(), "orders");
        Greeting greeting = profileResult.isSuccess()
                ? Greeting.of(now, Objects.requireNonNull(profileResult.getValue(), "profile"))
                : Greeting.of(now, "");
        StationSettings settings = stationResult.isSuccess() ? stationResult.getValue() : null;
        LocalDateTime local = LocalDateTime.ofInstant(now, SlotRules.STATION_ZONE);
        PriceBoard prices = catalogResult.isSuccess()
                ? PriceBoard.from(Objects.requireNonNull(catalogResult.getValue(), "catalog"))
                : PriceBoard.from(Catalog.of(List.of(), List.of(), List.of(), List.of()));
        state.setValue(UiState.success(new BuyerHomeState(greeting,
                settings == null ? null : StationStatusCalculator.evaluate(settings, local),
                BuyerOrders.activeOrder(list), BuyerOrders.reorderCandidate(list), prices)));
    }
}
