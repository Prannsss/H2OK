package com.h2ok.prannsss.app.ui.owner.orders;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.widget.TextView;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.schedule.OccurrenceToCreate;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.DayOfWeek;

/** The owner's order card carries a "Scheduled" tag when a buyer's schedule created the order. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class ScheduledTagTest {

    /** A pending order the schedule "s1" created, numbered like the owner sees it. */
    public static Order scheduledOrder() {
        Order order = ScheduleFixtures.orderBuilder().build(new OccurrenceToCreate(
                ScheduleFixtures.weekly("s1", DayOfWeek.TUESDAY), ScheduleFixtures.TOMORROW),
                SeedCatalog.catalog(), com.h2ok.prannsss.app.domain.order.AppOrderFixtures.settings(),
                ScheduleFixtures.customer()).getOrder();
        return order.toBuilder().number(OrderNumber.assigned(44)).build();
    }

    private static OrderCardView card(Order order) {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        OrderCardView card = new OrderCardView(activity);
        card.bind(OrderCardModel.of(order, OrderScreenFixtures.NOW));
        return card;
    }

    @Test
    public void aScheduleOrderCardIsTaggedScheduled() {
        Order order = scheduledOrder();
        assertTrue(order.isScheduled());
        assertTrue(OrderCardModel.of(order, OrderScreenFixtures.NOW).isScheduled());

        View tag = card(order).findViewById(R.id.orderCardScheduled);

        assertEquals(View.VISIBLE, tag.getVisibility());
        assertEquals("Scheduled", ((TextView) tag).getText().toString());
    }

    @Test
    public void anOrdinaryOrderCardHasNoTag() {
        Order order = OrderScreenFixtures.pending("o1", 1, Fulfilment.DELIVERY);
        assertFalse(OrderCardModel.of(order, OrderScreenFixtures.NOW).isScheduled());

        View tag = card(order).findViewById(R.id.orderCardScheduled);

        assertEquals(View.GONE, tag.getVisibility());
    }

    @Test
    public void theTagStaysWhileTheOrderIsFresh() {
        Order order = scheduledOrder().toBuilder().createdAt(OrderScreenFixtures.NOW.minusSeconds(10)).build();

        OrderCardView card = card(order);

        assertEquals(View.VISIBLE, card.findViewById(R.id.orderCardFresh).getVisibility());
        assertEquals(View.VISIBLE, card.findViewById(R.id.orderCardScheduled).getVisibility());
    }
}
