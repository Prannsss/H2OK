package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.ui.buyer.BuyerActivity;
import com.h2ok.prannsss.app.ui.owner.OwnerActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class NotificationIntentsTest {

    private final Context context = ApplicationProvider.getApplicationContext();

    @Test
    public void buyerAlertOpensTheBuyerActivityWithTheOrder() {
        AlertMessage message = new AlertMessage(NotificationChannelId.ORDERS, AlertTarget.BUYER_TRACKING,
                "order-7", "t", "b", 1);

        Intent intent = NotificationIntents.forAlert(context, message);

        assertEquals(BuyerActivity.class.getName(), intent.getComponent().getClassName());
        assertEquals("order-7", NotificationIntents.trackingOrderId(intent));
        assertFalse(NotificationIntents.opensOwnerOrders(intent));
    }

    @Test
    public void buyerAlertWithoutAnOrderCarriesNoExtra() {
        AlertMessage message = new AlertMessage(NotificationChannelId.ORDERS, AlertTarget.BUYER_TRACKING,
                null, "t", "b", 1);

        assertNull(NotificationIntents.trackingOrderId(NotificationIntents.forAlert(context, message)));
    }

    @Test
    public void ownerAlertOpensTheOwnerActivityOnOrders() {
        AlertMessage message = new AlertMessage(NotificationChannelId.ORDERS, AlertTarget.OWNER_ORDERS,
                "o1", "t", "b", 1);

        Intent intent = NotificationIntents.forAlert(context, message);

        assertEquals(OwnerActivity.class.getName(), intent.getComponent().getClassName());
        assertTrue(NotificationIntents.opensOwnerOrders(intent));
        assertNull(NotificationIntents.trackingOrderId(intent));
    }

    @Test
    public void consumeRemovesTheExtras() {
        Intent intent = NotificationIntents.forAlert(context, new AlertMessage(NotificationChannelId.ORDERS,
                AlertTarget.BUYER_TRACKING, "order-7", "t", "b", 1));

        NotificationIntents.consume(intent);

        assertNull(NotificationIntents.trackingOrderId(intent));
    }
}
