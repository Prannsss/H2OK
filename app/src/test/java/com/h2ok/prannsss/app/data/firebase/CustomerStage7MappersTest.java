package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FieldValue;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.CreditAdjustReason;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.StatusChange;

import org.junit.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Stage 7 fields of the customer, credit entry and counter-sale mappers. */
public class CustomerStage7MappersTest {

    private static final Instant AT = Instant.parse("2026-12-01T03:00:00Z");
    private static final Instant SINCE = Instant.parse("2026-11-20T03:00:00Z");

    private static Map<String, Object> base() {
        Map<String, Object> data = new HashMap<>();
        data.put("name", "Maria Dela Cruz");
        data.put("creditEnabled", true);
        data.put("creditLimit", 50_000L);
        data.put("balance", 12_000L);
        data.put("totalSpent", 99_000L);
        data.put("orderCount", 7L);
        data.put("createdAt", new Timestamp(AT.getEpochSecond(), 0));
        return data;
    }

    // ---- customers

    @Test
    public void stage7FieldsAreRead() {
        Map<String, Object> data = base();
        data.put("mobile", "+639171234567");
        data.put("address", "5 Mabini St");
        data.put("landmark", "Blue gate");
        data.put("gallonsHeld", 2L);
        data.put("depositHeld", 30_000L);
        data.put("owingSince", new Timestamp(SINCE.getEpochSecond(), 0));
        data.put("utangClosedAt", new Timestamp(AT.getEpochSecond(), 0));
        data.put("uid", "b1");
        data.put("linkedInto", "b9");
        Customer c = CustomerMapper.fromMap("b1", data);
        assertEquals("5 Mabini St", c.getAddress());
        assertEquals("Blue gate", c.getLandmark());
        assertEquals(2, c.getGallonsHeld());
        assertEquals(30_000L, c.getDepositHeldCentavos());
        assertEquals(SINCE, c.getOwingSince());
        assertEquals(AT, c.getUtangClosedAt());
        assertEquals("b1", c.getUid());
        assertTrue(c.isAppBuyer());
        assertEquals("b9", c.getLinkedInto());
        assertTrue(c.isLinked());
    }

    @Test
    public void olderDocumentsWithoutStage7FieldsStillRead() {
        Customer c = CustomerMapper.fromMap("w1", base());
        assertEquals("", c.getAddress());
        assertEquals("", c.getLandmark());
        assertEquals(0, c.getGallonsHeld());
        assertEquals(0L, c.getDepositHeldCentavos());
        assertNull(c.getOwingSince());
        assertNull(c.getUtangClosedAt());
        assertNull(c.getLinkedInto());
        assertFalse(c.isLinked());
    }

    @Test
    public void aWalkInWithoutUidIsNotAnAppBuyer() {
        // Buyer-made documents always carry their uid (the rules require it), so a missing uid is
        // a walk-in; the document id is not used as a uid.
        assertNull(CustomerMapper.fromMap("someAutoId", base()).getUid());
        assertFalse(CustomerMapper.fromMap("someAutoId", base()).isAppBuyer());
    }

    @Test
    public void negativeStoredGallonsAreReadAsZero() {
        Map<String, Object> data = base();
        data.put("gallonsHeld", -1L);
        data.put("depositHeld", -5L);
        Customer c = CustomerMapper.fromMap("w1", data);
        assertEquals(0, c.getGallonsHeld());
        assertEquals(0L, c.getDepositHeldCentavos());
    }

    @Test
    public void createWritesAddressLandmarkAndZeroDeposit() {
        Customer c = Customer.builder().name("Aling Nena").mobile(PhoneNumber.parse("0917 123 4567"))
                .creditEnabled(true).creditLimitCentavos(50_000L).createdAt(AT)
                .address("5 Mabini St").landmark("Blue gate").build();
        Map<String, Object> map = CustomerMapper.toMap(c);
        assertEquals("5 Mabini St", map.get("address"));
        assertEquals("Blue gate", map.get("landmark"));
        assertEquals(0L, map.get("depositHeld"));
        assertFalse(map.containsKey("uid"));
        assertFalse(map.containsKey("linkedInto"));
        assertFalse(map.containsKey("lastLedgerId"));
    }

    @Test
    public void detailsMapHasOnlyTheEditableFields() {
        Customer c = Customer.builder().id("w1").name("Aling Nena").mobile(PhoneNumber.parse("0917 123 4567"))
                .creditEnabled(true).creditLimitCentavos(80_000L).createdAt(AT).balanceCentavos(5_000L)
                .gallonsHeld(3).address("9 Rizal Ave").landmark("Red roof").build();
        Map<String, Object> map = CustomerMapper.detailsMap(c);
        assertEquals(6, map.size());
        assertEquals("Aling Nena", map.get("name"));
        assertEquals("+639171234567", map.get("mobile"));
        assertEquals("9 Rizal Ave", map.get("address"));
        assertEquals("Red roof", map.get("landmark"));
        assertEquals(true, map.get("creditEnabled"));
        assertEquals(80_000L, map.get("creditLimit"));
    }

    @Test
    public void detailsMapDeletesAMobileThatWasRemoved() {
        Customer c = Customer.builder().id("w1").name("Aling Nena").createdAt(AT).build();
        assertEquals(FieldValue.delete(), CustomerMapper.detailsMap(c).get("mobile"));
    }

    // ---- credit entries

    @Test
    public void paymentKeepsMethodAndDemoReference() {
        CreditEntry payment = CreditEntry.payment("c1", 10_000L, PaymentMethod.GCASH, "GC-DEMO-4F7K2Q", null, AT);
        Map<String, Object> map = CreditEntryMapper.toMap(payment);
        assertEquals("payment", map.get("type"));
        assertEquals(-10_000L, map.get("amount"));
        assertEquals("gcash", map.get("paymentMethod"));
        assertEquals("GC-DEMO-4F7K2Q", map.get("paymentRef"));
        assertFalse(map.containsKey("adjustReason"));
        assertFalse(map.containsKey("note"));
        assertEquals(payment.withId("l1"), CreditEntryMapper.fromMap("l1", map));
    }

    @Test
    public void cashPaymentHasNoReference() {
        CreditEntry payment = CreditEntry.payment("c1", 500L, PaymentMethod.CASH, null, null, AT);
        Map<String, Object> map = CreditEntryMapper.toMap(payment);
        assertEquals("cash", map.get("paymentMethod"));
        assertFalse(map.containsKey("paymentRef"));
        CreditEntry back = CreditEntryMapper.fromMap("l1", map);
        assertEquals(PaymentMethod.CASH, back.getPaymentMethod());
        assertNull(back.getPaymentRef());
    }

    @Test
    public void aRefundPaymentHasNoMethod() {
        CreditEntry refund = CreditEntry.payment("c1", 500L, null, null, "Gallon deposit refunded", AT);
        Map<String, Object> map = CreditEntryMapper.toMap(refund);
        assertFalse(map.containsKey("paymentMethod"));
        assertEquals("Gallon deposit refunded", map.get("note"));
        assertNull(CreditEntryMapper.fromMap("l1", map).getPaymentMethod());
    }

    @Test
    public void ownerAdjustKeepsReasonAndNote() {
        CreditEntry adjust = CreditEntry.ownerAdjust("c1", -300L, CreditAdjustReason.RETURNED_ITEM, "Brought a cap back", AT);
        Map<String, Object> map = CreditEntryMapper.toMap(adjust);
        assertEquals("adjust", map.get("type"));
        assertEquals("returned_item", map.get("adjustReason"));
        assertEquals("Brought a cap back", map.get("note"));
        CreditEntry back = CreditEntryMapper.fromMap("l2", map);
        assertEquals(CreditEntryType.ADJUST, back.getType());
        assertEquals(CreditAdjustReason.RETURNED_ITEM, back.getAdjustReason());
        assertEquals(adjust.withId("l2"), back);
    }

    @Test
    public void olderEntriesWithoutTheNewFieldsStillRead() {
        Map<String, Object> map = CreditEntryMapper.toMap(CreditEntry.charge("c1", 6_500L, null, AT));
        CreditEntry back = CreditEntryMapper.fromMap("l1", map);
        assertNull(back.getPaymentMethod());
        assertNull(back.getPaymentRef());
        assertNull(back.getAdjustReason());
    }

    @Test
    public void anUnknownPaymentMethodOrReasonIsRejected() {
        Map<String, Object> payment = new HashMap<>(CreditEntryMapper.toMap(
                CreditEntry.payment("c1", 500L, PaymentMethod.CASH, null, null, AT)));
        payment.put("paymentMethod", "cheque");
        assertThrows(IllegalArgumentException.class, () -> CreditEntryMapper.fromMap("l1", payment));
        Map<String, Object> adjust = new HashMap<>(CreditEntryMapper.toMap(
                CreditEntry.ownerAdjust("c1", 100L, CreditAdjustReason.OTHER, "Note", AT)));
        adjust.put("adjustReason", "because");
        assertThrows(IllegalArgumentException.class, () -> CreditEntryMapper.fromMap("l2", adjust));
    }

    // ---- counter sale that lends gallons

    private static Order.Builder walkInSale() {
        return new Order.Builder().id("o1").number(OrderNumber.assigned(42)).channel(Channel.WALK_IN)
                .fulfilment(Fulfilment.PICKUP).status(OrderStatus.COMPLETED).paymentStatus(PaymentStatus.PAID)
                .paymentMethod(PaymentMethod.CASH)
                .lines(List.of(OrderLine.of(LineKind.REFILL, "s1_t1", "Round 18.9 L Purified", 1, 2500)))
                .subtotalCentavos(2500).totalCentavos(2500).createdAt(AT)
                .statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, AT)))
                .stockUsed(Map.of("water", Quantity.ofMilli(18_900)));
    }

    @Test
    public void aCounterSaleWithoutBorrowedGallonsHasNoDepositFields() {
        Map<String, Object> map = OrderMapper.toMap(walkInSale().build());
        assertFalse(map.containsKey("deposit"));
        assertFalse(map.containsKey("borrowedGallons"));
    }

    @Test
    public void aCounterSaleThatLendsGallonsWritesDepositAndGallons() {
        Order order = walkInSale().customer("w1", "Maria").totalCentavos(17_500).depositCentavos(15_000).borrowedGallons(1).build();
        Map<String, Object> map = OrderMapper.toMap(order);
        assertEquals(15_000L, map.get("deposit"));
        assertEquals(1L, map.get("borrowedGallons"));
        assertEquals(order, OrderMapper.fromMap("o1", map));
    }
}
