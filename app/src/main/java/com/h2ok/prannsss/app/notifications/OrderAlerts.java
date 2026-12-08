package com.h2ok.prannsss.app.notifications;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.NotificationRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.notifications.push.BuyerOrderTracker;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * App-scoped live listeners behind the system notifications (spec section 7: no push, only while
 * the app process is alive).
 *
 * <p>{@link #refresh} is called whenever the app shows a screen ({@link AppAlertCoordinator}). It
 * starts listening once someone is signed in, with what to listen to chosen by role: the buyer's
 * inbox, or the owner's order queue. It stops when nobody is signed in. The listeners use
 * {@code observeForever}, so they keep running while the app is in the background but its process is
 * alive. Which updates alert is decided by {@link AlertEngine}.
 */
@Singleton
public final class OrderAlerts {

    private final AuthRepository auth;
    private final UserRepository users;
    private final NotificationRepository notifications;
    private final OrderRepository orders;
    private final AlertEngine engine;
    @Nullable
    private final BuyerOrderTracker tracker;

    private volatile ViewingProbe probe = orderId -> false;

    @Nullable
    private String activeUid;
    @Nullable
    private Role activeRole;
    @Nullable
    private LiveData<Result<UserProfile>> profileSource;
    @Nullable
    private LiveData<Result<List<BuyerNotification>>> inboxSource;
    @Nullable
    private LiveData<Result<List<Order>>> queueSource;
    @Nullable
    private LiveData<Result<List<Order>>> myOrdersSource;

    private final Observer<Result<UserProfile>> profileObserver = this::onProfile;
    private final Observer<Result<List<BuyerNotification>>> inboxObserver = this::onInbox;
    private final Observer<Result<List<Order>>> queueObserver = this::onQueue;
    private final Observer<Result<List<Order>>> myOrdersObserver = this::onMyOrders;

    /**
     * Creates the listeners holder; nothing is observed until {@link #refresh}.
     *
     * @param auth tells who is signed in
     * @param users supplies the role
     * @param notifications the buyer's inbox
     * @param orders the owner's queue
     * @param sink shows the alerts
     * @param permission tells whether posting is allowed
     * @param texts the owner alert words
     */
    public OrderAlerts(@NonNull AuthRepository auth, @NonNull UserRepository users,
            @NonNull NotificationRepository notifications, @NonNull OrderRepository orders,
            @NonNull AlertSink sink, @NonNull PostingPermission permission, @NonNull AlertTexts texts) {
        this(auth, users, notifications, orders, sink, permission, texts, null);
    }

    /**
     * Creates the listeners holder with the buyer's order tracker; nothing is observed until {@link #refresh}.
     *
     * @param auth tells who is signed in
     * @param users supplies the role
     * @param notifications the buyer's inbox
     * @param orders the owner's queue and the buyer's orders
     * @param sink shows the alerts
     * @param permission tells whether posting is allowed
     * @param texts the owner alert words
     * @param tracker the buyer's order tracker notification, or null for none
     */
    @Inject
    public OrderAlerts(@NonNull AuthRepository auth, @NonNull UserRepository users,
            @NonNull NotificationRepository notifications, @NonNull OrderRepository orders,
            @NonNull AlertSink sink, @NonNull PostingPermission permission, @NonNull AlertTexts texts,
            @Nullable BuyerOrderTracker tracker) {
        this.tracker = tracker;
        this.auth = Objects.requireNonNull(auth, "auth");
        this.users = Objects.requireNonNull(users, "users");
        this.notifications = Objects.requireNonNull(notifications, "notifications");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.engine = new AlertEngine(sink, permission, texts,
                id -> probe.isViewingOrder(id) || (tracker != null && tracker.isTracking(id)));
    }

    /**
     * Starts, keeps or stops the listeners to match who is signed in. Safe to call often.
     *
     * @param viewing tells which order screen is in front, used to skip a redundant buyer alert
     */
    @MainThread
    public void refresh(@NonNull ViewingProbe viewing) {
        this.probe = Objects.requireNonNull(viewing, "viewing");
        String uid = auth.currentUid();
        if (uid == null) {
            stop();
            return;
        }
        if (uid.equals(activeUid)) {
            return;
        }
        stop();
        activeUid = uid;
        profileSource = users.observeProfile(uid);
        profileSource.observeForever(profileObserver);
    }

    /**
     * Tells whether listeners are running.
     *
     * @return true after a sign-in was seen and before it ended
     */
    @MainThread
    public boolean isListening() {
        return activeUid != null;
    }

    /** Stops every listener and forgets what was seen. */
    @MainThread
    public void stop() {
        detachRoleSources();
        if (profileSource != null) {
            profileSource.removeObserver(profileObserver);
            profileSource = null;
        }
        activeUid = null;
        activeRole = null;
        engine.reset();
        if (tracker != null) {
            tracker.reset();
        }
    }

    private void onProfile(Result<UserProfile> result) {
        if (activeUid == null || !result.isSuccess() || result.getValue() == null) {
            return;
        }
        Role role = result.getValue().getRole();
        if (role == activeRole) {
            return;
        }
        detachRoleSources();
        engine.reset();
        if (tracker != null) {
            tracker.reset();
        }
        activeRole = role;
        if (role == Role.OWNER) {
            queueSource = orders.observeQueue();
            queueSource.observeForever(queueObserver);
        } else {
            inboxSource = notifications.observeInbox(activeUid);
            inboxSource.observeForever(inboxObserver);
            if (tracker != null) {
                myOrdersSource = orders.observeMyOrders(activeUid);
                myOrdersSource.observeForever(myOrdersObserver);
            }
        }
    }

    private void detachRoleSources() {
        if (inboxSource != null) {
            inboxSource.removeObserver(inboxObserver);
            inboxSource = null;
        }
        if (queueSource != null) {
            queueSource.removeObserver(queueObserver);
            queueSource = null;
        }
        if (myOrdersSource != null) {
            myOrdersSource.removeObserver(myOrdersObserver);
            myOrdersSource = null;
        }
    }

    private void onInbox(Result<List<BuyerNotification>> result) {
        if (result.isSuccess() && result.getValue() != null) {
            engine.onBuyerInbox(result.getValue());
        }
    }

    private void onMyOrders(Result<List<Order>> result) {
        if (tracker != null && result.isSuccess() && result.getValue() != null) {
            tracker.onBuyerOrders(result.getValue());
        }
    }

    private void onQueue(Result<List<Order>> result) {
        if (result.isSuccess() && result.getValue() != null) {
            engine.onOwnerQueue(result.getValue());
        }
    }
}
