package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

/** The one notification id per order that the in-app alert, the live service and push share. */
public class OrderNotificationIdsTest {

    @Test
    public void theSameOrderAlwaysGetsTheSameId() {
        assertEquals(OrderNotificationIds.forOwnerOrder("abc"), OrderNotificationIds.forOwnerOrder("abc"));
    }

    @Test
    public void differentOrdersGetDifferentIds() {
        assertNotEquals(OrderNotificationIds.forOwnerOrder("abc"), OrderNotificationIds.forOwnerOrder("abd"));
    }

    @Test
    public void theIdIsTheOneTheOwnerAlertHasAlwaysUsed() {
        // Alerts posted by an earlier app version keep being replaced, not doubled.
        assertEquals("order:abc".hashCode(), OrderNotificationIds.forOwnerOrder("abc"));
    }

    @Test(expected = NullPointerException.class)
    public void anOrderIdIsRequired() {
        OrderNotificationIds.forOwnerOrder(null);
    }
}
