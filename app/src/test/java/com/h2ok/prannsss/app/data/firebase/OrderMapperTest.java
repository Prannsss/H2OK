package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;

import org.junit.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OrderMapperTest {

    private static final Instant T0 = Instant.parse("2026-11-30T01:02:03Z");
    private static final Instant T1 = Instant.parse("2026-11-30T02:00:00Z");

    private static Order.Builder walkIn(PaymentMethod method, PaymentStatus payment) {
        return new Order.Builder().id("o1").number(OrderNumber.assigned(42)).channel(Channel.WALK_IN)
                .fulfilment(Fulfilment.PICKUP).status(OrderStatus.COMPLETED).paymentStatus(payment)
                .paymentMethod(method)
                .lines(List.of(OrderLine.of(LineKind.REFILL, "s1_t1", "Round 18.9 L Purified", 2, 2500),
                        OrderLine.of(LineKind.ADDON, "cap", "Cap", 1, 1500)))
                .subtotalCentavos(6500).totalCentavos(6500).createdAt(T0)
                .statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, T0)))
                .stockUsed(Map.of("water", Quantity.ofMilli(37_800), "caps", Quantity.ofMilli(1_000)));
    }

    @Test
    public void cashSaleRoundTripsWithStockAndLines() {
        Order order = walkIn(PaymentMethod.CASH, PaymentStatus.PAID).cash(10_000L, 3_500L).build();
        Map<String, Object> map = OrderMapper.toMap(order);

        assertEquals("WR-0042", map.get("number"));
        assertEquals(false, map.get("numberPending"));
        assertEquals("walk_in", map.get("channel"));
        assertEquals("pickup", map.get("fulfilment"));
        assertEquals("COMPLETED", map.get("status"));
        assertEquals("PAID", map.get("paymentStatus"));
        assertEquals("CASH", map.get("paymentMethod"));
        assertEquals(false, map.get("isDemoPayment"));
        assertEquals(10_000L, map.get("cashReceived"));
        assertEquals(3_500L, map.get("change"));
        assertEquals(6500L, map.get("subtotal"));
        assertEquals(6500L, map.get("total"));
        assertEquals(37_800L, ((Map<?, ?>) map.get("stockUsed")).get("water"));
        assertEquals(new Timestamp(T0.getEpochSecond(), 0), map.get("createdAt"));
        assertFalse(map.containsKey("customerId"));
        assertFalse(map.containsKey("voidReason"));
        assertFalse(map.containsKey("paymentRef"));

        assertEquals(order, OrderMapper.fromMap("o1", map));
    }

    @Test
    public void linesKeepKindQtyAndUnitPrice() {
        Map<String, Object> map = OrderMapper.toMap(walkIn(PaymentMethod.CASH, PaymentStatus.PAID).build());
        Map<?, ?> first = (Map<?, ?>) ((List<?>) map.get("lines")).get(0);
        assertEquals("refill", first.get("kind"));
        assertEquals("s1_t1", first.get("refId"));
        assertEquals("Round 18.9 L Purified", first.get("name"));
        assertEquals(2, first.get("qty"));
        assertEquals(2500L, first.get("unitPrice"));
        assertEquals("addon", ((Map<?, ?>) ((List<?>) map.get("lines")).get(1)).get("kind"));
    }

    @Test
    public void demoEWalletKeepsReferenceAndDemoFlag() {
        Order order = walkIn(PaymentMethod.GCASH, PaymentStatus.PAID).paymentRef("GC-DEMO-4F7K2Q").build();
        Map<String, Object> map = OrderMapper.toMap(order);
        assertEquals("GC-DEMO-4F7K2Q", map.get("paymentRef"));
        assertEquals(true, map.get("isDemoPayment"));
        assertFalse(map.containsKey("cashReceived"));
        Order back = OrderMapper.fromMap("o1", map);
        assertEquals(order, back);
        assertTrue(back.isDemoPayment());
    }

    @Test
    public void pendingNumberAndUtangCustomerRoundTrip() {
        Order order = walkIn(PaymentMethod.UTANG, PaymentStatus.ON_CREDIT)
                .number(OrderNumber.pending("4F7K2Q")).customer("c1", "Aling Nena").build();
        Map<String, Object> map = OrderMapper.toMap(order);
        assertEquals("OFF-4F7K2Q", map.get("number"));
        assertEquals(true, map.get("numberPending"));
        assertEquals("c1", map.get("customerId"));
        assertEquals("Aling Nena", map.get("customerName"));
        Order back = OrderMapper.fromMap("o1", map);
        assertEquals(order, back);
        assertTrue(back.isNumberPending());
        assertEquals("c1", back.getCustomerId());
    }

    @Test
    public void voidedOrderRoundTripsAndVoidFieldsAreSeparate() {
        Order voided = walkIn(PaymentMethod.CASH, PaymentStatus.PAID).cash(7_000L, 500L).build()
                .voided(VoidReason.OTHER, "Customer changed mind", T1);
        Map<String, Object> map = OrderMapper.toMap(voided);
        assertEquals("VOIDED", map.get("status"));
        assertEquals("OTHER", map.get("voidReason"));
        assertEquals("Customer changed mind", map.get("voidNote"));
        assertEquals(2, ((List<?>) map.get("statusHistory")).size());
        assertEquals(voided, OrderMapper.fromMap("o1", map));

        Map<String, Object> fields = OrderMapper.voidFields(voided);
        // Stage 8d: a void also stamps eventAt (the 6th field).
        assertEquals(6, fields.size());
        assertTrue(fields.containsKey("voidedAt"));
        assertTrue(fields.containsKey("eventAt"));
        assertTrue(OrderMapper.voidFields(walkIn(PaymentMethod.CASH, PaymentStatus.PAID).build()).isEmpty());
    }

    @Test
    public void voidedWithoutNoteReadsAsEmptyNote() {
        Order voided = walkIn(PaymentMethod.CASH, PaymentStatus.PAID).build()
                .voided(VoidReason.WRONG_ITEM, null, T1);
        Map<String, Object> map = OrderMapper.toMap(voided);
        assertEquals("", map.get("voidNote"));
        Order back = OrderMapper.fromMap("o1", map);
        assertEquals("", back.getVoidNote());
        assertEquals(VoidReason.WRONG_ITEM, back.getVoidReason());
        assertEquals(T1, back.getVoidedAt());
    }

    @Test
    public void absentOptionalFieldsReadAsNull() {
        Map<String, Object> map = OrderMapper.toMap(walkIn(PaymentMethod.CASH, PaymentStatus.PAID).build());
        map.remove("stockUsed");
        Order back = OrderMapper.fromMap("o1", map);
        assertNull(back.getCashReceivedCentavos());
        assertNull(back.getCustomerId());
        assertTrue(back.getStockUsed().isEmpty());
    }

    @Test
    public void unknownEnumIsRejected() {
        Map<String, Object> map = new HashMap<>(
                OrderMapper.toMap(walkIn(PaymentMethod.CASH, PaymentStatus.PAID).build()));
        map.put("status", "TELEPORTED");
        assertThrows(IllegalArgumentException.class, () -> OrderMapper.fromMap("o1", map));
    }

    @Test
    public void missingLinesOrNumberAreRejected() {
        Map<String, Object> noLines = new HashMap<>(
                OrderMapper.toMap(walkIn(PaymentMethod.CASH, PaymentStatus.PAID).build()));
        noLines.remove("lines");
        assertThrows(IllegalArgumentException.class, () -> OrderMapper.fromMap("o1", noLines));
        Map<String, Object> noNumber = new HashMap<>(
                OrderMapper.toMap(walkIn(PaymentMethod.CASH, PaymentStatus.PAID).build()));
        noNumber.remove("number");
        assertThrows(IllegalArgumentException.class, () -> OrderMapper.fromMap("o1", noNumber));
    }

    @Test
    public void totalsThatBreakOrderRulesAreRejected() {
        Map<String, Object> map = new HashMap<>(
                OrderMapper.toMap(walkIn(PaymentMethod.CASH, PaymentStatus.PAID).build()));
        map.put("subtotal", 1L);
        assertThrows(IllegalArgumentException.class, () -> OrderMapper.fromMap("o1", map));
    }

    // ---------------------------------------------------------------- app orders

    @Test
    public void deliveryAppOrderRoundTrips() {
        Order order = AppOrderFixtures.placedDelivery().withId("o9")
                .withNumber(OrderNumber.assigned(43));
        Map<String, Object> map = OrderMapper.toMap(order);

        assertEquals("app", map.get("channel"));
        assertEquals("delivery", map.get("fulfilment"));
        assertEquals("PENDING", map.get("status"));
        assertEquals("UNPAID", map.get("paymentStatus"));
        assertEquals("WR-0043", map.get("number"));
        assertEquals(AppOrderFixtures.BUYER_UID, map.get("buyerUid"));
        assertEquals(AppOrderFixtures.BUYER_UID, map.get("customerId"));
        assertEquals(order.getDeliveryFeeCentavos(), map.get("deliveryFee"));
        assertEquals(0L, map.get("fetchFee"));
        assertEquals(0L, map.get("deposit"));
        assertEquals(0L, map.get("borrowedGallons"));
        assertTrue(map.get("slotStart") instanceof Timestamp);
        assertTrue(map.get("slotEnd") instanceof Timestamp);
        assertFalse(map.containsKey("cancelledAt"));
        @SuppressWarnings("unchecked")
        Map<String, Object> address = (Map<String, Object>) map.get("address");
        assertEquals("12 Rizal St", address.get("line"));
        assertEquals("San Jose", address.get("barangay"));
        assertEquals("Antipolo", address.get("city"));
        assertEquals("Blue gate", address.get("landmark"));

        Order back = OrderMapper.fromMap("o9", map);
        assertEquals(order.getBuyerUid(), back.getBuyerUid());
        assertEquals(order.getDeliveryFeeCentavos(), back.getDeliveryFeeCentavos());
        assertEquals(order.getTotalCentavos(), back.getTotalCentavos());
        assertEquals(order.getSlotStart(), back.getSlotStart());
        assertEquals(order.getSlotEnd(), back.getSlotEnd());
        assertEquals("12 Rizal St", back.getDeliveryAddress().getLine());
        assertEquals("Blue gate", back.getDeliveryAddress().getLandmark());
        assertEquals(order.getStatusHistory(), back.getStatusHistory());
        assertEquals(order.getLines(), back.getLines());
        assertNull(back.getCancelledAt());
    }

    @Test
    public void pickupAppOrderWithDepositAndDemoPaymentRoundTrips() {
        Order order = new Order.Builder().id("o2").number(OrderNumber.assigned(7)).channel(Channel.APP)
                .fulfilment(Fulfilment.PICKUP).status(OrderStatus.PENDING)
                .paymentStatus(PaymentStatus.PAID).paymentMethod(PaymentMethod.GCASH)
                .paymentRef("GC-DEMO-4F7K2Q")
                .lines(List.of(OrderLine.of(LineKind.REFILL, "s1_t1", "Round 5 gal", 2, 2500)))
                .subtotalCentavos(5000).depositCentavos(15_000).borrowedGallons(1)
                .totalCentavos(20_000).buyerUid("b1").customer("b1", "Maria").createdAt(T0)
                .statusHistory(List.of(new StatusChange(OrderStatus.PENDING, T0))).build();
        Map<String, Object> map = OrderMapper.toMap(order);

        assertEquals(15_000L, map.get("deposit"));
        assertEquals(1L, map.get("borrowedGallons"));
        assertFalse(map.containsKey("slotStart"));
        assertFalse(map.containsKey("address"));

        Order back = OrderMapper.fromMap("o2", map);
        assertEquals(15_000L, back.getDepositCentavos());
        assertEquals(1, back.getBorrowedGallons());
        assertNull(back.getSlotStart());
        assertNull(back.getDeliveryAddress());
        assertEquals("GC-DEMO-4F7K2Q", back.getPaymentRef());
        assertTrue(back.isDemoPayment());
    }

    @Test
    public void cancelledOrderStoresCancelFieldsAndRoundTrips() {
        Order cancelled = AppOrderFixtures.placedDelivery().withId("o9")
                .withNumber(OrderNumber.assigned(43)).cancelled(T1);
        Map<String, Object> fields = OrderMapper.cancelFields(cancelled);

        // Stage 8d: a cancel also stamps eventAt (the 4th field).
        assertEquals(4, fields.size());
        assertTrue(fields.containsKey("eventAt"));
        assertEquals("CANCELLED", fields.get("status"));
        assertEquals(new Timestamp(T1.getEpochSecond(), 0), fields.get("cancelledAt"));
        assertEquals(2, ((List<?>) fields.get("statusHistory")).size());

        Order back = OrderMapper.fromMap("o9", OrderMapper.toMap(cancelled));
        assertEquals(OrderStatus.CANCELLED, back.getStatus());
        assertEquals(T1, back.getCancelledAt());
        assertEquals(2, back.getStatusHistory().size());
    }

    @Test
    public void cancelFieldsAreEmptyForAnOrderThatIsNotCancelled() {
        assertTrue(OrderMapper.cancelFields(AppOrderFixtures.placedDelivery()).isEmpty());
    }

    @Test
    public void walkInDocumentsHaveNoAppFieldsAndReadBackWithDefaults() {
        Map<String, Object> map = OrderMapper.toMap(walkIn(PaymentMethod.CASH, PaymentStatus.PAID).build());
        for (String key : List.of("buyerUid", "deliveryFee", "fetchFee", "deposit", "borrowedGallons",
                "slotStart", "slotEnd", "address", "cancelledAt")) {
            assertFalse(key, map.containsKey(key));
        }
        Order back = OrderMapper.fromMap("o1", map);
        assertNull(back.getBuyerUid());
        assertEquals(0L, back.getDeliveryFeeCentavos());
        assertEquals(0, back.getBorrowedGallons());
        assertNull(back.getDeliveryAddress());
    }
}
