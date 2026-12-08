package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FieldValue;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.Settlement;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;

import org.junit.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * The Stage 8d {@code eventAt} field: a server timestamp on every write that creates an order or changes
 * its status or payment status, and on no other write (the push worker reads it as its cursor).
 */
public class OrderEventAtMapperTest {

    private static final Instant AT = Instant.parse("2026-12-08T03:00:00Z");
    private static final String EVENT_AT = "eventAt";

    private static Order delivery(OrderStatus status) {
        return HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.DELIVERY), status);
    }

    private static void assertServerTime(Map<String, Object> fields) {
        assertEquals(FieldValue.serverTimestamp(), fields.get(EVENT_AT));
    }

    @Test
    public void aNewOrderIsCreatedWithAServerEventTime() {
        assertServerTime(OrderMapper.toMap(delivery(OrderStatus.PENDING)));
    }

    @Test
    public void everyStatusChangeStampsTheEventTime() {
        Order accepted = delivery(OrderStatus.PENDING).advanced(OrderStatus.ACCEPTED, AT);
        assertServerTime(OrderMapper.advanceFields(accepted));

        Order declined = delivery(OrderStatus.PENDING).declined(DeclineReason.NO_RIDER, null, AT);
        assertServerTime(OrderMapper.declineFields(declined));

        Order out = delivery(OrderStatus.OUT_FOR_DELIVERY);
        Order done = out.completed(Settlement.cash(out.getTotalCentavos()), AT);
        assertServerTime(OrderMapper.completeFields(done));

        Order cancelled = delivery(OrderStatus.PENDING).cancelled(AT);
        assertServerTime(OrderMapper.cancelFields(cancelled));
    }

    @Test
    public void aVoidStampsTheEventTime() {
        Order done = delivery(OrderStatus.OUT_FOR_DELIVERY);
        Order completed = done.completed(Settlement.cash(done.getTotalCentavos()), AT);
        Order voided = completed.voided(com.h2ok.prannsss.app.domain.model.VoidReason.WRONG_ITEM, "", AT);

        assertServerTime(OrderMapper.voidFields(voided));
    }

    @Test
    public void changesThatAreNotEventsDoNotStampIt() {
        Order withNote = delivery(OrderStatus.PREPARING).withRiderNote("Kuya Jun");
        assertFalse(OrderMapper.riderNoteFields(withNote).containsKey(EVENT_AT));
        assertFalse(OrderMapper.completedAtFields(AT).containsKey(EVENT_AT));
    }

    @Test
    public void fieldsOfAnOrderThatDidNotChangeStayEmpty() {
        assertTrue(OrderMapper.declineFields(delivery(OrderStatus.PENDING)).isEmpty());
        assertTrue(OrderMapper.cancelFields(delivery(OrderStatus.PENDING)).isEmpty());
        assertTrue(OrderMapper.completeFields(delivery(OrderStatus.PENDING)).isEmpty());
        assertTrue(OrderMapper.voidFields(delivery(OrderStatus.PENDING)).isEmpty());
    }

    @Test
    public void aStoredEventTimeIsReadBack() {
        Map<String, Object> map = new HashMap<>(OrderMapper.toMap(delivery(OrderStatus.ACCEPTED)));
        map.put(EVENT_AT, new Timestamp(AT.getEpochSecond(), 0));

        assertEquals(AT, OrderMapper.fromMap("o1", map).getEventAt());
    }

    @Test
    public void anOrderWithoutAnEventTimeReadsAsNull() {
        Map<String, Object> map = new HashMap<>(OrderMapper.toMap(delivery(OrderStatus.ACCEPTED)));
        map.remove(EVENT_AT);

        assertNull(OrderMapper.fromMap("o1", map).getEventAt());
    }

    @Test
    public void aServerTimeThatHasNotComeBackYetReadsAsNull() {
        Map<String, Object> map = new HashMap<>(OrderMapper.toMap(delivery(OrderStatus.ACCEPTED)));
        map.put(EVENT_AT, null);

        assertNull(OrderMapper.fromMap("o1", map).getEventAt());
        // The pending sentinel itself (a local write not yet acknowledged) is not a timestamp either.
        map.put(EVENT_AT, FieldValue.serverTimestamp());
        assertNull(OrderMapper.fromMap("o1", map).getEventAt());
    }

    @Test
    public void theEventTimeSurvivesTheOrderBeingCopied() {
        Map<String, Object> map = new HashMap<>(OrderMapper.toMap(delivery(OrderStatus.ACCEPTED)));
        map.put(EVENT_AT, new Timestamp(AT.getEpochSecond(), 0));
        Order order = OrderMapper.fromMap("o1", map);

        assertEquals(AT, order.toBuilder().build().getEventAt());
        assertEquals(order, order.toBuilder().build());
        assertFalse(order.equals(order.toBuilder().eventAt(AT.plusSeconds(1)).build()));
    }
}
