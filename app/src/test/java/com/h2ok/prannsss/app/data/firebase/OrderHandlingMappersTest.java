package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FieldValue;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.ContainerEntryType;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.Settlement;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;

import org.junit.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Stage 5 field mappers: owner handling fields on orders, the container ledger and notifications. */
public class OrderHandlingMappersTest {

    private static final Instant AT = Instant.parse("2026-11-30T03:00:00Z");
    private static final Timestamp AT_TS = new Timestamp(AT.getEpochSecond(), 0);

    private static Order delivery(OrderStatus status) {
        return HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.DELIVERY), status);
    }

    // ---------------------------------------------------------------- order: decline and rider note

    @Test
    public void declinedOrderStoresReasonAndNoteAndRoundTrips() {
        Order declined = delivery(OrderStatus.PENDING).declined(DeclineReason.OTHER, "Water cut", AT);
        Map<String, Object> map = OrderMapper.toMap(declined);

        assertEquals("DECLINED", map.get("status"));
        assertEquals("OTHER", map.get("declineReason"));
        assertEquals("Water cut", map.get("declineNote"));

        Order back = OrderMapper.fromMap(declined.getId(), map);
        assertEquals(DeclineReason.OTHER, back.getDeclineReason());
        assertEquals("Water cut", back.getDeclineNote());
        assertEquals(declined, back);
    }

    @Test
    public void declineWithoutNoteLeavesTheNoteOutAndReadsBackEmpty() {
        Order declined = delivery(OrderStatus.PENDING).declined(DeclineReason.NO_RIDER, null, AT);
        Map<String, Object> fields = OrderMapper.declineFields(declined);

        assertFalse(fields.containsKey("declineNote"));
        assertEquals("NO_RIDER", fields.get("declineReason"));
        Order back = OrderMapper.fromMap(declined.getId(), OrderMapper.toMap(declined));
        assertEquals(DeclineReason.NO_RIDER, back.getDeclineReason());
        assertEquals("", back.getDeclineNote());
    }

    @Test
    public void declineFieldsAreOnlyWhatTheDeclineChanges() {
        Order declined = delivery(OrderStatus.PENDING).declined(DeclineReason.OUT_OF_STOCK, "", AT);
        Map<String, Object> fields = OrderMapper.declineFields(declined);

        // Stage 8d: status, history, reason and eventAt.
        assertEquals(4, fields.size());
        assertTrue(fields.containsKey("eventAt"));
        assertEquals("DECLINED", fields.get("status"));
        assertEquals(declined.getStatusHistory().size(), ((List<?>) fields.get("statusHistory")).size());
        assertTrue(OrderMapper.declineFields(delivery(OrderStatus.PENDING)).isEmpty());
    }

    @Test
    public void riderNoteIsStoredAndReadBack() {
        Order withNote = delivery(OrderStatus.PREPARING).withRiderNote("Kuya Jun, blue motorbike");
        Map<String, Object> map = OrderMapper.toMap(withNote);

        assertEquals("Kuya Jun, blue motorbike", map.get("riderNote"));
        assertEquals("Kuya Jun, blue motorbike", OrderMapper.fromMap(withNote.getId(), map).getRiderNote());
        assertFalse(OrderMapper.toMap(delivery(OrderStatus.PREPARING)).containsKey("riderNote"));
        assertNull(OrderMapper.fromMap("o1", OrderMapper.toMap(delivery(OrderStatus.PREPARING))).getRiderNote());
    }

    @Test
    public void riderNoteFieldsWriteTheNoteOrDeleteIt() {
        Order withNote = delivery(OrderStatus.ACCEPTED).withRiderNote("Ate Lyn");
        Map<String, Object> set = OrderMapper.riderNoteFields(withNote);
        assertEquals(1, set.size());
        assertEquals("Ate Lyn", set.get("riderNote"));

        Map<String, Object> cleared = OrderMapper.riderNoteFields(withNote.withRiderNote("  "));
        assertEquals(1, cleared.size());
        assertTrue(cleared.get("riderNote") instanceof FieldValue);
        assertEquals(FieldValue.delete(), cleared.get("riderNote"));
    }

    // ---------------------------------------------------------------- order: advance and complete

    @Test
    public void advanceFieldsAreStatusAndHistoryAndTheRiderNoteWhenSet() {
        Order accepted = delivery(OrderStatus.PENDING).advanced(OrderStatus.ACCEPTED, AT);
        Map<String, Object> fields = OrderMapper.advanceFields(accepted);

        // Stage 8d: status, history and eventAt.
        assertEquals(3, fields.size());
        assertTrue(fields.containsKey("eventAt"));
        assertEquals("ACCEPTED", fields.get("status"));
        assertEquals(accepted.getStatusHistory().size(), ((List<?>) fields.get("statusHistory")).size());
        assertEquals(delivery(OrderStatus.PENDING).getStatusHistory().size() + 1,
                accepted.getStatusHistory().size());

        Order out = delivery(OrderStatus.PREPARING).withRiderNote("Kuya Jun")
                .advanced(OrderStatus.OUT_FOR_DELIVERY, AT);
        Map<String, Object> outFields = OrderMapper.advanceFields(out);
        assertEquals(4, outFields.size());
        assertEquals("Kuya Jun", outFields.get("riderNote"));
    }

    @Test
    public void completeFieldsForCashCarryPaymentCashAndStock() {
        Order out = delivery(OrderStatus.OUT_FOR_DELIVERY);
        Order done = out.completed(Settlement.cash(out.getTotalCentavos() + 500), AT);
        Map<String, Object> fields = OrderMapper.completeFields(done);

        assertEquals("COMPLETED", fields.get("status"));
        assertEquals("PAID", fields.get("paymentStatus"));
        assertEquals("CASH", fields.get("paymentMethod"));
        assertEquals(out.getTotalCentavos() + 500, fields.get("cashReceived"));
        assertEquals(500L, fields.get("change"));
        assertTrue(fields.get("stockUsed") instanceof Map);
        // Stage 8: completion also writes completedAt; Stage 8d adds eventAt (the 9th field).
        assertEquals(AT_TS, fields.get("completedAt"));
        assertTrue(fields.containsKey("eventAt"));
        assertEquals(9, fields.size());
    }

    @Test
    public void completeFieldsForUtangAndDemoHaveNoCash() {
        Order utang = delivery(OrderStatus.OUT_FOR_DELIVERY).completed(Settlement.utang(), AT);
        Map<String, Object> fields = OrderMapper.completeFields(utang);
        assertEquals("ON_CREDIT", fields.get("paymentStatus"));
        assertEquals("UTANG", fields.get("paymentMethod"));
        assertFalse(fields.containsKey("cashReceived"));
        assertFalse(fields.containsKey("change"));

        Order cashNoAmount = delivery(OrderStatus.OUT_FOR_DELIVERY).completed(Settlement.cash(null), AT);
        assertFalse(OrderMapper.completeFields(cashNoAmount).containsKey("cashReceived"));
        assertEquals(PaymentStatus.PAID, cashNoAmount.getPaymentStatus());
        assertEquals(PaymentMethod.CASH, cashNoAmount.getPaymentMethod());
    }

    @Test
    public void completeFieldsAreEmptyForAnOrderThatIsNotCompleted() {
        assertTrue(OrderMapper.completeFields(delivery(OrderStatus.OUT_FOR_DELIVERY)).isEmpty());
    }

    @Test
    public void stockUsedIsWrittenInMilliUnits() {
        Order out = delivery(OrderStatus.OUT_FOR_DELIVERY);
        Map<String, Quantity> stock = new HashMap<>();
        stock.put("water", Quantity.parse("56.7"));
        Order done = out.completed(Settlement.cash(null), AT).toBuilder().stockUsed(stock).build();

        Map<?, ?> used = (Map<?, ?>) OrderMapper.completeFields(done).get("stockUsed");
        assertEquals(56_700L, used.get("water"));
    }

    // ---------------------------------------------------------------- container ledger

    @Test
    public void lendEntryUsesTheLedgerShapeAndRoundTrips() {
        ContainerEntry lend = ContainerEntry.lend("b1", 2, 30_000L, "o1", AT);
        Map<String, Object> map = ContainerEntryMapper.toMap(lend);

        assertEquals("b1", map.get("customerId"));
        assertEquals("lend", map.get("type"));
        assertEquals(2L, map.get("qty"));
        assertEquals(30_000L, map.get("deposit"));
        assertEquals("o1", map.get("orderId"));
        assertEquals(AT_TS, map.get("at"));
        assertEquals(6, map.size());

        ContainerEntry back = ContainerEntryMapper.fromMap("e1", map);
        assertEquals(lend.withId("e1"), back);
        assertEquals(2, back.getGallonsDelta());
    }

    @Test
    public void returnEntryWithoutOrderLeavesTheOrderOut() {
        ContainerEntry back = ContainerEntry.returned("b1", 1, 15_000L, null, AT);
        Map<String, Object> map = ContainerEntryMapper.toMap(back);

        assertEquals("return", map.get("type"));
        assertFalse(map.containsKey("orderId"));
        ContainerEntry read = ContainerEntryMapper.fromMap("e2", map);
        assertEquals(ContainerEntryType.RETURN, read.getType());
        assertNull(read.getOrderId());
        assertEquals(-1, read.getGallonsDelta());
    }

    @Test
    public void containerEntryMissingDepositReadsAsZeroAndBadDataIsRejected() {
        Map<String, Object> map = ContainerEntryMapper.toMap(ContainerEntry.lend("b1", 1, 0L, null, AT));
        map.remove("deposit");
        assertEquals(0L, ContainerEntryMapper.fromMap("e", map).getDepositCentavos());

        Map<String, Object> noQty = new HashMap<>(map);
        noQty.remove("qty");
        assertThrows(IllegalArgumentException.class, () -> ContainerEntryMapper.fromMap("e", noQty));
        Map<String, Object> badType = new HashMap<>(map);
        badType.put("type", "sell");
        assertThrows(IllegalArgumentException.class, () -> ContainerEntryMapper.fromMap("e", badType));
        Map<String, Object> zeroQty = new HashMap<>(map);
        zeroQty.put("qty", 0L);
        assertThrows(IllegalArgumentException.class, () -> ContainerEntryMapper.fromMap("e", zeroQty));
    }

    // ---------------------------------------------------------------- buyer notifications

    @Test
    public void notificationUsesTheInboxShapeAndRoundTrips() {
        BuyerNotification n = BuyerNotification.forOrder("Order accepted", "WR-0007 is accepted.", "o1", AT)
                .withId("n1");
        Map<String, Object> map = BuyerNotificationMapper.toMap(n);

        assertEquals("Order accepted", map.get("title"));
        assertEquals("WR-0007 is accepted.", map.get("body"));
        assertEquals("o1", map.get("orderId"));
        assertEquals(false, map.get("read"));
        assertEquals(AT_TS, map.get("createdAt"));
        assertEquals(5, map.size());
        assertEquals(n, BuyerNotificationMapper.fromMap("n1", map));
    }

    @Test
    public void readFlagAndMissingFieldsAreHandled() {
        BuyerNotification read = BuyerNotification.forOrder("T", "B", "o1", AT).withId("n1").asRead();
        assertEquals(true, BuyerNotificationMapper.toMap(read).get("read"));
        assertTrue(BuyerNotificationMapper.fromMap("n1", BuyerNotificationMapper.toMap(read)).isRead());

        Map<String, Object> sparse = new HashMap<>();
        sparse.put("title", "Hello");
        sparse.put("createdAt", AT_TS);
        BuyerNotification n = BuyerNotificationMapper.fromMap("n2", sparse);
        assertFalse(n.isRead());
        assertEquals("", n.getBody());
        assertNull(n.getOrderId());

        Map<String, Object> noTitle = new HashMap<>(sparse);
        noTitle.remove("title");
        assertThrows(IllegalArgumentException.class, () -> BuyerNotificationMapper.fromMap("n3", noTitle));
        Map<String, Object> noTime = new HashMap<>(sparse);
        noTime.remove("createdAt");
        assertThrows(IllegalArgumentException.class, () -> BuyerNotificationMapper.fromMap("n3", noTime));
    }

    // ---------------------------------------------------------------- stale status check

    @Test
    public void staleCheckPassesWhenTheStatusIsStillWhatTheOwnerSaw() {
        assertNull(OwnerOrderActions.staleError(delivery(OrderStatus.PENDING), OrderStatus.PENDING));
    }

    @Test
    public void staleCheckNamesBothStatusesAndTheOrderNumber() {
        Order stored = delivery(OrderStatus.ACCEPTED);
        AppError error = OwnerOrderActions.staleError(stored, OrderStatus.PENDING);

        assertNotNull(error);
        assertEquals(AppError.Kind.INVALID_INPUT, error.getKind());
        assertTrue(error.getMessage().contains(stored.getNumber().getValue()));
        assertTrue(error.getMessage().contains("ACCEPTED"));
        assertTrue(error.getMessage().contains("PENDING"));
    }
}
