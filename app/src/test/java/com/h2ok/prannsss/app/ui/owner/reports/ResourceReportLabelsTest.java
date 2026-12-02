package com.h2ok.prannsss.app.ui.owner.reports;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.HashSet;
import java.util.Set;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ResourceReportLabelsTest {

    private ResourceReportLabels labels;

    @Before
    public void setUp() {
        Context context = RuntimeEnvironment.getApplication();
        labels = new ResourceReportLabels(context);
    }

    @Test
    public void everyCategoryHasItsOwnLabel() {
        Set<String> seen = new HashSet<>();
        for (ExpenseCategory category : ExpenseCategory.values()) {
            String text = labels.category(category);
            assertFalse(category + " has no label", text.isEmpty());
            assertTrue(category + " shares a label", seen.add(text));
        }
        assertEquals("Stock purchases", labels.category(ExpenseCategory.STOCK_PURCHASES));
        assertEquals("Fuel & delivery", labels.category(ExpenseCategory.FUEL_DELIVERY));
        assertEquals("Repairs & maintenance", labels.category(ExpenseCategory.REPAIRS_MAINTENANCE));
    }

    @Test
    public void channelsAndFulfilmentsUseThePlanWords() {
        assertEquals("Walk-in", labels.channel(Channel.WALK_IN));
        assertEquals("App", labels.channel(Channel.APP));
        assertEquals("Scheduled", labels.channel(Channel.SCHEDULE));
        assertEquals("Pickup", labels.fulfilment(Fulfilment.PICKUP));
        assertEquals("Delivery", labels.fulfilment(Fulfilment.DELIVERY));
        assertEquals("Fetch & refill", labels.fulfilment(Fulfilment.FETCH_REFILL));
    }

    @Test
    public void paymentMethodsMarkTheDemoOnes() {
        assertEquals("Cash", labels.paymentMethod(PaymentMethod.CASH));
        assertEquals("GCash (demo)", labels.paymentMethod(PaymentMethod.GCASH));
        assertEquals("Maya (demo)", labels.paymentMethod(PaymentMethod.MAYA));
        assertEquals("Utang", labels.paymentMethod(PaymentMethod.UTANG));
    }

    @Test
    public void everyStatusHasALabel() {
        for (OrderStatus status : OrderStatus.values()) {
            assertFalse(status + " has no label", labels.status(status).isEmpty());
        }
        assertEquals("Completed", labels.status(OrderStatus.COMPLETED));
        assertEquals("Voided", labels.status(OrderStatus.VOIDED));
    }
}
