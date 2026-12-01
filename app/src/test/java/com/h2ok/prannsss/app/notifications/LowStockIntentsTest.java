package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.ui.owner.OwnerActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class LowStockIntentsTest {

    private final Context context = ApplicationProvider.getApplicationContext();

    private AlertMessage lowStock() {
        return new AlertMessage(NotificationChannelId.STOCK_ALERTS, AlertTarget.OWNER_INVENTORY, null, "t", "b", 1);
    }

    @Test
    public void aLowStockAlertOpensTheOwnerActivityOnInventory() {
        Intent intent = NotificationIntents.forAlert(context, lowStock());

        assertEquals(OwnerActivity.class.getName(), intent.getComponent().getClassName());
        assertTrue(NotificationIntents.opensOwnerInventory(intent));
        assertFalse(NotificationIntents.opensOwnerOrders(intent));
    }

    @Test
    public void consumeRemovesTheInventoryExtra() {
        Intent intent = NotificationIntents.forAlert(context, lowStock());

        NotificationIntents.consume(intent);

        assertFalse(NotificationIntents.opensOwnerInventory(intent));
    }

    @Test
    public void theStockAlertsChannelIsItsOwnAndNotLoud() {
        assertEquals("stock_alerts", NotificationChannelId.STOCK_ALERTS.getId());
        assertFalse(NotificationChannelId.STOCK_ALERTS.isHighImportance());
    }
}
