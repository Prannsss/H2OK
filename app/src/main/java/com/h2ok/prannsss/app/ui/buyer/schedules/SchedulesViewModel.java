package com.h2ok.prannsss.app.ui.buyer.schedules;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.data.repo.ScheduleRepository;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.order.SlotRules;
import com.h2ok.prannsss.app.domain.schedule.Recurrence;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleItems;
import com.h2ok.prannsss.app.domain.schedule.ScheduledOrderIds;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import javax.inject.Inject;

/**
 * State and actions of the Schedules tab: the buyer's schedules with their next delivery, and the
 * actions on one schedule. The dangerous actions (pause, skip, delete) never run directly: the
 * request methods ask the screen to confirm, and the confirm methods do the work.
 */
@HiltViewModel
public class SchedulesViewModel extends ViewModel {

    private static final String ITEM_SEPARATOR = ", ";
    private static final String WATER_SEPARATOR = " · ";

    private final AuthRepository auth;
    private final ScheduleRepository schedules;
    private final OrderRepository orders;
    private final CatalogRepository catalogRepository;
    private final NetworkStatus networkStatus;
    private final Clock clock;

    private final MediatorLiveData<UiState<SchedulesContent>> state = new MediatorLiveData<>();
    private final MutableLiveData<ConsumableEvent<ScheduleConfirmation>> confirmations = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<SchedulesMessage>> messages = new MutableLiveData<>();

    @Nullable
    private LiveData<Result<List<Schedule>>> scheduleSource;
    @Nullable
    private LiveData<Result<List<Order>>> orderSource;
    @Nullable
    private LiveData<Result<Catalog>> catalogSource;
    @Nullable
    private Result<List<Schedule>> latestSchedules;
    private Set<String> latestOrderIds = Set.of();
    @Nullable
    private Catalog latestCatalog;

    /**
     * Creates the view model and starts following the schedules.
     *
     * @param auth tells who is signed in
     * @param schedules the schedule store
     * @param orders the order store, to know which deliveries already have an order
     * @param catalogRepository the catalog, to name the items
     * @param networkStatus changes need a connection
     * @param clock tells what time it is
     */
    @Inject
    public SchedulesViewModel(@NonNull AuthRepository auth, @NonNull ScheduleRepository schedules,
            @NonNull OrderRepository orders, @NonNull CatalogRepository catalogRepository,
            @NonNull NetworkStatus networkStatus, @NonNull Clock clock) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.schedules = Objects.requireNonNull(schedules, "schedules");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.catalogRepository = Objects.requireNonNull(catalogRepository, "catalogRepository");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.clock = Objects.requireNonNull(clock, "clock");
        state.setValue(UiState.loading(null));
        attach();
    }

    /** Returns the screen state: loading, the schedules, or an error. */
    @NonNull
    public LiveData<UiState<SchedulesContent>> getState() {
        return state;
    }

    /** Returns one-shot questions to ask before a change. */
    @NonNull
    public LiveData<ConsumableEvent<ScheduleConfirmation>> getConfirmations() {
        return confirmations;
    }

    /** Returns one-shot notes for a Snackbar. */
    @NonNull
    public LiveData<ConsumableEvent<SchedulesMessage>> getMessages() {
        return messages;
    }

    /** Follows the schedules again after an error. */
    public void retry() {
        detach();
        state.setValue(UiState.loading(null));
        attach();
    }

    /**
     * Handles the on/off switch. Turning a schedule on happens at once; turning it off first asks
     * the screen to confirm.
     *
     * @param scheduleId the schedule
     * @param active true to turn it on, false to turn it off
     */
    public void requestSetActive(@NonNull String scheduleId, boolean active) {
        Objects.requireNonNull(scheduleId, "scheduleId");
        Schedule schedule = find(scheduleId);
        if (schedule == null || schedule.isActive() == active) {
            return;
        }
        if (active) {
            run(callback -> schedules.setActive(scheduleId, true, callback), SchedulesMessage.RESUMED);
        } else {
            confirmations.setValue(new ConsumableEvent<>(
                    new ScheduleConfirmation(ScheduleConfirmation.Kind.PAUSE, scheduleId, null)));
        }
        publish();
    }

    /**
     * Turns a schedule off after the buyer confirmed.
     *
     * @param scheduleId the schedule
     */
    public void confirmPause(@NonNull String scheduleId) {
        run(callback -> schedules.setActive(Objects.requireNonNull(scheduleId, "scheduleId"), false, callback),
                SchedulesMessage.PAUSED);
    }

    /**
     * Asks to skip the next delivery of a schedule: the first delivery that has no order yet.
     *
     * @param scheduleId the schedule
     */
    public void requestSkip(@NonNull String scheduleId) {
        Schedule schedule = find(Objects.requireNonNull(scheduleId, "scheduleId"));
        if (schedule == null) {
            return;
        }
        Optional<Schedule> skipping = schedule.skippingNext(clock.instant(), datesWithOrders(schedule));
        if (skipping.isEmpty()) {
            messages.setValue(new ConsumableEvent<>(SchedulesMessage.NOTHING_TO_SKIP));
            return;
        }
        confirmations.setValue(new ConsumableEvent<>(new ScheduleConfirmation(
                ScheduleConfirmation.Kind.SKIP, scheduleId, skipping.get().getSkipDate())));
    }

    /**
     * Skips the next delivery after the buyer confirmed.
     *
     * @param scheduleId the schedule
     */
    public void confirmSkip(@NonNull String scheduleId) {
        Schedule schedule = find(Objects.requireNonNull(scheduleId, "scheduleId"));
        if (schedule == null) {
            return;
        }
        Optional<Schedule> skipping = schedule.skippingNext(clock.instant(), datesWithOrders(schedule));
        if (skipping.isEmpty()) {
            messages.setValue(new ConsumableEvent<>(SchedulesMessage.NOTHING_TO_SKIP));
            return;
        }
        LocalDate date = skipping.get().getSkipDate();
        run(callback -> schedules.setSkipDate(scheduleId, date, callback), SchedulesMessage.SKIPPED);
    }

    /**
     * Puts a skipped delivery back.
     *
     * @param scheduleId the schedule
     */
    public void undoSkip(@NonNull String scheduleId) {
        run(callback -> schedules.setSkipDate(Objects.requireNonNull(scheduleId, "scheduleId"), null, callback),
                SchedulesMessage.SKIP_UNDONE);
    }

    /**
     * Asks to delete a schedule.
     *
     * @param scheduleId the schedule
     */
    public void requestDelete(@NonNull String scheduleId) {
        if (find(Objects.requireNonNull(scheduleId, "scheduleId")) == null) {
            return;
        }
        confirmations.setValue(new ConsumableEvent<>(
                new ScheduleConfirmation(ScheduleConfirmation.Kind.DELETE, scheduleId, null)));
    }

    /**
     * Deletes a schedule after the buyer confirmed.
     *
     * @param scheduleId the schedule
     */
    public void confirmDelete(@NonNull String scheduleId) {
        run(callback -> schedules.delete(Objects.requireNonNull(scheduleId, "scheduleId"), callback),
                SchedulesMessage.DELETED);
    }

    @Override
    protected void onCleared() {
        detach();
    }

    private void run(java.util.function.Consumer<Callback<Void>> action, SchedulesMessage success) {
        if (!networkStatus.isOnline()) {
            messages.setValue(new ConsumableEvent<>(SchedulesMessage.NEEDS_INTERNET));
            publish();
            return;
        }
        action.accept(result -> {
            if (result.isSuccess()) {
                messages.setValue(new ConsumableEvent<>(success));
            } else {
                AppError error = Objects.requireNonNull(result.getError(), "error");
                messages.setValue(new ConsumableEvent<>(error.getKind() == AppError.Kind.NETWORK
                        ? SchedulesMessage.NEEDS_INTERNET : SchedulesMessage.FAILED));
            }
            publish();
        });
    }

    private void attach() {
        String uid = auth.currentUid();
        if (uid == null) {
            state.setValue(UiState.error(AppError.of(AppError.Kind.NOT_SIGNED_IN, "No signed-in user"), null));
            return;
        }
        scheduleSource = schedules.observeMySchedules(uid);
        orderSource = orders.observeMyOrders(uid);
        catalogSource = catalogRepository.observeCatalog();
        state.addSource(scheduleSource, result -> {
            latestSchedules = result;
            publish();
        });
        state.addSource(orderSource, result -> {
            latestOrderIds = result.isSuccess() && result.getValue() != null
                    ? ScheduledOrderIds.of(result.getValue()) : Set.of();
            publish();
        });
        state.addSource(catalogSource, result -> {
            latestCatalog = result.isSuccess() ? result.getValue() : null;
            publish();
        });
    }

    private void detach() {
        if (scheduleSource != null) {
            state.removeSource(scheduleSource);
            scheduleSource = null;
        }
        if (orderSource != null) {
            state.removeSource(orderSource);
            orderSource = null;
        }
        if (catalogSource != null) {
            state.removeSource(catalogSource);
            catalogSource = null;
        }
        latestSchedules = null;
    }

    private void publish() {
        Result<List<Schedule>> result = latestSchedules;
        if (result == null) {
            return;
        }
        if (!result.isSuccess()) {
            state.setValue(UiState.error(Objects.requireNonNull(result.getError(), "error"), null));
            return;
        }
        Instant now = clock.instant();
        LocalDate today = SlotRules.today(now);
        List<ScheduleCardModel> cards = new ArrayList<>();
        for (Schedule schedule : Objects.requireNonNull(result.getValue(), "schedules")) {
            cards.add(card(schedule, now, today));
        }
        state.setValue(UiState.success(new SchedulesContent(cards)));
    }

    private ScheduleCardModel card(Schedule schedule, Instant now, LocalDate today) {
        LocalDate next = schedule.isActive()
                ? Recurrence.nextDeliveryFrom(schedule, today).orElse(null) : null;
        LocalDate skipping = schedule.isActive() && schedule.getSkipDate() != null
                && !schedule.getSkipDate().isBefore(today) ? schedule.getSkipDate() : null;
        boolean canSkip = schedule.isActive()
                && schedule.skippingNext(now, datesWithOrders(schedule)).isPresent();
        return new ScheduleCardModel(schedule, summary(schedule.getItems()), next, skipping, canSkip);
    }

    private Set<LocalDate> datesWithOrders(Schedule schedule) {
        return ScheduledOrderIds.datesOf(schedule.getId(), latestOrderIds);
    }

    @Nullable
    private Schedule find(String scheduleId) {
        Result<List<Schedule>> result = latestSchedules;
        if (result == null || !result.isSuccess() || result.getValue() == null) {
            return null;
        }
        for (Schedule schedule : result.getValue()) {
            if (schedule.getId().equals(scheduleId)) {
                return schedule;
            }
        }
        return null;
    }

    private String summary(ScheduleItems items) {
        Catalog catalog = latestCatalog;
        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, Integer> size : items.getSizeQuantities().entrySet()) {
            String name = catalog == null ? size.getKey()
                    : catalog.findSize(size.getKey()).map(s -> s.getName()).orElse(size.getKey());
            appendLine(text, ITEM_SEPARATOR, size.getValue(), name);
        }
        String typeId = items.getWaterTypeId();
        if (typeId != null && !items.getSizeQuantities().isEmpty()) {
            String name = catalog == null ? typeId
                    : catalog.findWaterType(typeId).map(t -> t.getName()).orElse(typeId);
            text.append(WATER_SEPARATOR).append(name);
        }
        for (Map.Entry<String, Integer> addon : items.getAddonQuantities().entrySet()) {
            String name = catalog == null ? addon.getKey()
                    : catalog.findAddon(addon.getKey()).map(a -> a.getName()).orElse(addon.getKey());
            appendLine(text, text.length() == 0 ? "" : ITEM_SEPARATOR, addon.getValue(), name);
        }
        return text.toString();
    }

    private static void appendLine(StringBuilder text, String separator, int quantity, String name) {
        if (text.length() > 0) {
            text.append(separator);
        }
        text.append(quantity).append(" × ").append(name);
    }
}
