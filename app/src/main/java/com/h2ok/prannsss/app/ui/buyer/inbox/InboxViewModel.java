package com.h2ok.prannsss.app.ui.buyer.inbox;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.NotificationRepository;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * State of the buyer's Inbox: the notifications live, newest first, with unread count. Tapping an
 * item marks it read and asks the screen to open the order; "Mark all as read" clears the unread ones.
 */
@HiltViewModel
public class InboxViewModel extends ViewModel {

    private final AuthRepository auth;
    private final NotificationRepository notifications;
    private final Clock clock;
    private final MediatorLiveData<UiState<InboxList>> state = new MediatorLiveData<>();
    private final MutableLiveData<ConsumableEvent<String>> openOrder = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<AppError>> errors = new MutableLiveData<>();

    @Nullable
    private LiveData<Result<List<BuyerNotification>>> source;

    /**
     * Creates the view model and starts following the inbox.
     *
     * @param auth tells who is signed in
     * @param notifications the inbox store
     * @param clock the app clock, for the relative times
     */
    @Inject
    public InboxViewModel(@NonNull AuthRepository auth, @NonNull NotificationRepository notifications,
            @NonNull Clock clock) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.notifications = Objects.requireNonNull(notifications, "notifications");
        this.clock = Objects.requireNonNull(clock, "clock");
        state.setValue(UiState.loading(null));
        attach();
    }

    /**
     * Returns the screen state: loading, the list, or an error.
     *
     * @return live state
     */
    @NonNull
    public LiveData<UiState<InboxList>> getState() {
        return state;
    }

    /**
     * Returns the one-time request to open an order's tracking screen.
     *
     * @return events carrying the order id
     */
    @NonNull
    public LiveData<ConsumableEvent<String>> getOpenOrder() {
        return openOrder;
    }

    /**
     * Returns the one-time errors of writes (marking as read).
     *
     * @return events carrying the error
     */
    @NonNull
    public LiveData<ConsumableEvent<AppError>> getErrors() {
        return errors;
    }

    /**
     * Handles a tap on a notification: marks it read if needed and opens its order.
     *
     * @param notification the tapped notification, required
     */
    public void onNotificationTapped(@NonNull BuyerNotification notification) {
        Objects.requireNonNull(notification, "notification");
        String uid = auth.currentUid();
        if (uid != null && !notification.isRead()) {
            notifications.markRead(uid, notification.getId(), this::reportFailure);
        }
        String orderId = notification.getOrderId();
        if (orderId != null) {
            openOrder.setValue(new ConsumableEvent<>(orderId));
        }
    }

    /** Marks every unread notification as read. */
    public void markAllRead() {
        String uid = auth.currentUid();
        if (uid != null) {
            notifications.markAllRead(uid, this::reportFailure);
        }
    }

    /** Follows the inbox again after an error. */
    public void retry() {
        detach();
        state.setValue(UiState.loading(null));
        attach();
    }

    @Override
    protected void onCleared() {
        detach();
    }

    private void reportFailure(Result<Void> result) {
        if (!result.isSuccess()) {
            errors.setValue(new ConsumableEvent<>(result.getError()));
        }
    }

    private void attach() {
        String uid = auth.currentUid();
        if (uid == null) {
            state.setValue(UiState.error(AppError.of(AppError.Kind.NOT_SIGNED_IN, "No signed-in user"), null));
            return;
        }
        source = notifications.observeInbox(uid);
        state.addSource(source, result -> {
            if (result.isSuccess()) {
                state.setValue(UiState.success(InboxList.of(
                        Objects.requireNonNull(result.getValue(), "inbox"), clock.instant())));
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
