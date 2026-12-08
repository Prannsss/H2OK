package com.h2ok.prannsss.app.notifications.push;

import com.h2ok.prannsss.app.notifications.OrderNotificationIds;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.AlertSink;
import com.h2ok.prannsss.app.notifications.AlertTarget;
import com.h2ok.prannsss.app.notifications.NotificationChannelId;
import com.h2ok.prannsss.app.notifications.NotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationType;
import com.h2ok.prannsss.app.notifications.PostingPermission;

import java.util.Map;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Decides what a push message does. It may run on a background thread (the messaging service does), so
 * it reads only thread-safe state and never touches LiveData or Firestore.
 *
 * <p>A message is ignored when nobody is signed in, when the signed-in user's role is not the
 * message's audience (or not known yet), or when the master switch or the kind's switch is off. Owner
 * kinds ({@link PushKind#NEW_ORDER}, {@link PushKind#ORDER_CANCELLED}) become one notification per order
 * with the same id as the in-app new-order alert, so the two replace each other. Buyer
 * {@link PushKind#ORDER_STATUS} messages go to the {@link BuyerOrderTracker}.
 */
@Singleton
public final class PushHandler {

    private final AuthRepository auth;
    private final PushRegistrationStore store;
    private final NotificationPrefs prefs;
    private final AlertSink alerts;
    private final PostingPermission permission;
    private final PushTexts texts;
    private final BuyerOrderTracker tracker;

    /**
     * Creates the handler.
     *
     * @param auth tells who is signed in
     * @param store remembers the signed-in user's role
     * @param prefs the notification switches
     * @param alerts posts owner notifications
     * @param permission tells whether posting is allowed
     * @param texts the app's words
     * @param tracker the buyer's order tracker
     */
    @Inject
    public PushHandler(@NonNull AuthRepository auth, @NonNull PushRegistrationStore store,
            @NonNull NotificationPrefs prefs, @NonNull AlertSink alerts, @NonNull PostingPermission permission,
            @NonNull PushTexts texts, @NonNull BuyerOrderTracker tracker) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.store = Objects.requireNonNull(store, "store");
        this.prefs = Objects.requireNonNull(prefs, "prefs");
        this.alerts = Objects.requireNonNull(alerts, "alerts");
        this.permission = Objects.requireNonNull(permission, "permission");
        this.texts = Objects.requireNonNull(texts, "texts");
        this.tracker = Objects.requireNonNull(tracker, "tracker");
    }

    /**
     * Returns the notification id of an owner's order notification (new order or cancelled).
     *
     * @param orderId the order, required
     * @return the same id the in-app new-order alert uses
     */
    public static int ownerNotificationId(@NonNull String orderId) {
        return OrderNotificationIds.forOwnerOrder(orderId);
    }

    /**
     * Parses and handles the data of a push. Anything not understood is ignored.
     *
     * @param data the data map of the message, may be null
     */
    public void handle(@Nullable Map<String, String> data) {
        PushMessage message = PushMessageParser.parse(data);
        if (message != null) {
            handle(message);
        }
    }

    /**
     * Handles a parsed message.
     *
     * @param message the message, required
     */
    public void handle(@NonNull PushMessage message) {
        Objects.requireNonNull(message, "message");
        String uid = auth.currentUid();
        if (uid == null) {
            return;
        }
        Role role = store.getRole(uid);
        if (role == null || role != message.getKind().getAudience()) {
            return;
        }
        if (message.getKind() == PushKind.ORDER_STATUS) {
            tracker.onStatus(message.getOrderId(), message.getOrderNumber(),
                    Objects.requireNonNull(message.getStatus()), message.getTitle(), message.getBody());
        } else {
            postOwner(message);
        }
    }

    private void postOwner(PushMessage message) {
        if (!prefs.isAllowed(NotificationType.NEW_ORDERS) || !permission.canPost()) {
            return;
        }
        String title = message.getTitle() != null ? message.getTitle()
                : texts.fallbackTitle(message.getKind(), message.getOrderNumber());
        String body = message.getBody() != null ? message.getBody() : texts.fallbackBody(message.getKind());
        alerts.post(new AlertMessage(NotificationChannelId.ORDERS, AlertTarget.OWNER_ORDERS, message.getOrderId(),
                title, body, ownerNotificationId(message.getOrderId())));
    }
}
