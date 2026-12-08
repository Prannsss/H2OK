package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Settlement;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;
import com.h2ok.prannsss.app.domain.schedule.OccurrenceToCreate;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.util.Map;
import java.util.Set;

/**
 * Stage 6: demo e-wallet payments are held (PROCESSING) until the owner completes the order, and
 * refunded (REFUNDED) when it is cancelled or declined. The cancel, decline and complete field lists
 * must carry the payment status, because the Security Rules allow exactly that one payment change.
 */
public class HeldPaymentMappersTest {

    private static final Instant AT = Instant.parse("2026-11-30T03:00:00Z");

    private static Order heldGcash() {
        return AppOrderFixtures.placementBuilder().build(
                AppOrderFixtures.deliveryDraft().withPaymentMethod(PaymentMethod.GCASH),
                SeedCatalog.catalog(), AppOrderFixtures.settings(),
                AppOrderFixtures.customer(false, 0L, 0L), AppOrderFixtures.buyer()).withId("order1");
    }

    private static Order scheduledMaya() {
        return ScheduleFixtures.orderBuilder().build(
                new OccurrenceToCreate(ScheduleFixtures.builder("abc", Set.of(DayOfWeek.TUESDAY))
                        .paymentMethod(PaymentMethod.MAYA).build(), ScheduleFixtures.TOMORROW),
                SeedCatalog.catalog(), AppOrderFixtures.settings(), ScheduleFixtures.customer()).getOrder();
    }

    @Test
    public void aHeldOrderIsWrittenProcessing() {
        assertEquals(PaymentStatus.PROCESSING, heldGcash().getPaymentStatus());
        assertEquals("PROCESSING", OrderMapper.toMap(heldGcash()).get("paymentStatus"));
        assertEquals("PROCESSING", OrderMapper.toMap(scheduledMaya()).get("paymentStatus"));
    }

    @Test
    public void cancellingAHeldOrderWritesRefunded() {
        Map<String, Object> fields = OrderMapper.cancelFields(heldGcash().cancelled(AT));

        assertEquals("REFUNDED", fields.get("paymentStatus"));
        assertEquals("CANCELLED", fields.get("status"));
        assertEquals(Set.of("status", "cancelledAt", "statusHistory", "paymentStatus", "eventAt"), fields.keySet());
    }

    @Test
    public void cancellingAScheduledHeldOrderWritesRefunded() {
        Map<String, Object> fields = OrderMapper.cancelFields(scheduledMaya().cancelled(AT));
        assertEquals("REFUNDED", fields.get("paymentStatus"));
    }

    @Test
    public void cancellingACashOrderWritesNoPaymentStatus() {
        Map<String, Object> fields = OrderMapper.cancelFields(
                HandlingFixtures.pending(Fulfilment.DELIVERY).cancelled(AT));

        assertFalse(fields.containsKey("paymentStatus"));
        assertEquals(Set.of("status", "cancelledAt", "statusHistory", "eventAt"), fields.keySet());
    }

    @Test
    public void cancellingAnOldPaidDemoOrderLeavesItPaid() {
        Order legacy = heldGcash().toBuilder().paymentStatus(PaymentStatus.PAID).build();

        Map<String, Object> fields = OrderMapper.cancelFields(legacy.cancelled(AT));

        assertFalse(fields.containsKey("paymentStatus"));
    }

    @Test
    public void decliningAHeldOrderWritesRefunded() {
        Order declined = heldGcash().declined(DeclineReason.OUT_OF_STOCK, null, AT);

        Map<String, Object> fields = OrderMapper.declineFields(declined);

        assertEquals("REFUNDED", fields.get("paymentStatus"));
        assertEquals("DECLINED", fields.get("status"));
        assertEquals(Set.of("status", "statusHistory", "declineReason", "paymentStatus", "eventAt"),
                fields.keySet());
    }

    @Test
    public void decliningACashOrderWritesNoPaymentStatus() {
        Order declined = HandlingFixtures.pending(Fulfilment.DELIVERY).declined(DeclineReason.NO_RIDER, null, AT);
        assertFalse(OrderMapper.declineFields(declined).containsKey("paymentStatus"));
    }

    @Test
    public void completingAHeldOrderWritesPaid() {
        Order out = HandlingFixtures.at(HandlingFixtures.at(HandlingFixtures.at(heldGcash(),
                OrderStatus.ACCEPTED), OrderStatus.PREPARING), OrderStatus.OUT_FOR_DELIVERY);
        Order done = out.completed(Settlement.alreadyPaid(), AT);

        Map<String, Object> fields = OrderMapper.completeFields(done);

        assertEquals("PAID", fields.get("paymentStatus"));
        assertEquals("GCASH", fields.get("paymentMethod"));
        assertTrue(fields.containsKey("stockUsed"));
    }

    @Test
    public void aRefundedOrderReadsBack() {
        Order refunded = heldGcash().cancelled(AT);

        Order back = OrderMapper.fromMap(refunded.getId(), OrderMapper.toMap(refunded));

        assertEquals(PaymentStatus.REFUNDED, back.getPaymentStatus());
        assertTrue(back.isRefundedDemo());
        assertEquals(refunded, back);
    }
}
