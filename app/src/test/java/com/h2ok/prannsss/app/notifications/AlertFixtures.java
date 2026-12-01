package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.ui.buyer.BuyerFixtures;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Test helpers for the notification tests. */
final class AlertFixtures {

    static final Instant NOW = AppOrderFixtures.NOW;

    private AlertFixtures() {
    }

    static BuyerNotification note(String id, boolean read, int minutesAgo) {
        return BuyerNotification.restore(id, "Title " + id, "Body " + id, "order-" + id, read,
                NOW.minusSeconds(minutesAgo * 60L));
    }

    static Order order(String id, int sequence, OrderStatus status) {
        return BuyerFixtures.cashOrder(id, sequence, status, NOW);
    }

    /** Words for tests. */
    static final class PlainTexts implements AlertTexts {
        @NonNull
        @Override
        public String newOrderTitle(@NonNull String orderNumber) {
            return "New order " + orderNumber;
        }

        @NonNull
        @Override
        public String fulfilmentLabel(@NonNull Fulfilment fulfilment) {
            return fulfilment == Fulfilment.DELIVERY ? "Delivery" : "Pickup";
        }
    }

    /** Remembers what was posted. */
    static final class RecordingSink implements AlertSink {
        final List<AlertMessage> posted = new ArrayList<>();

        @Override
        public void post(@NonNull AlertMessage message) {
            posted.add(message);
        }
    }
}
