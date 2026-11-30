package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import com.google.firebase.Timestamp;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import org.junit.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public class CustomerAndCreditMappersTest {

    private static final Instant AT = Instant.parse("2026-11-30T03:00:00Z");

    @Test
    public void customerWriteFieldsMatchTheSharedShape() {
        Customer c = Customer.create("Aling Nena", PhoneNumber.parse("0917 123 4567"), true, 50_000L, AT);
        Map<String, Object> map = CustomerMapper.toMap(c);
        assertEquals("Aling Nena", map.get("name"));
        assertEquals("+639171234567", map.get("mobile"));
        assertEquals("", map.get("address"));
        assertEquals("", map.get("landmark"));
        assertEquals(true, map.get("creditEnabled"));
        assertEquals(50_000L, map.get("creditLimit"));
        assertEquals(0L, map.get("balance"));
        assertEquals(0L, map.get("gallonsHeld"));
        assertEquals(0L, map.get("totalSpent"));
        assertEquals(0L, map.get("orderCount"));
        assertEquals(new Timestamp(AT.getEpochSecond(), 0), map.get("createdAt"));
    }

    @Test
    public void customerRoundTripKeepsBalanceAndTotals() {
        Customer c = Customer.of("c1", "Aling Nena", PhoneNumber.parse("+639171234567"), true, 50_000L,
                12_000L, 99_000L, 7, AT);
        Map<String, Object> map = CustomerMapper.toMap(c);
        map.put("balance", 12_000L);
        map.put("totalSpent", 99_000L);
        map.put("orderCount", 7L);
        assertEquals(c, CustomerMapper.fromMap("c1", map));
    }

    @Test
    public void customerWithoutMobileOmitsTheField() {
        Customer c = Customer.create("Walk-in Joe", null, false, 0L, AT);
        Map<String, Object> map = CustomerMapper.toMap(c);
        assertFalse(map.containsKey("mobile"));
        assertNull(CustomerMapper.fromMap("c2", map).getMobile());
    }

    @Test
    public void buyerMadeCustomerWithOddValuesStillReads() {
        Map<String, Object> data = new HashMap<>();
        data.put("uid", "b1");
        data.put("name", "");
        data.put("mobile", "not a number");
        data.put("creditEnabled", false);
        data.put("creditLimit", 50_000L);
        data.put("balance", 0L);
        data.put("totalSpent", 0L);
        data.put("orderCount", 0L);
        Customer c = CustomerMapper.fromMap("b1", data);
        assertEquals("Customer", c.getName());
        assertNull(c.getMobile());
        assertEquals(Instant.EPOCH, c.getCreatedAt());

        data.put("name", "A very long full name that goes past forty characters for sure");
        assertEquals(40, CustomerMapper.fromMap("b1", data).getName().length());
    }

    @Test
    public void customerMissingCreditLimitIsRejected() {
        Map<String, Object> data = new HashMap<>();
        data.put("name", "X");
        assertThrows(IllegalArgumentException.class, () -> CustomerMapper.fromMap("c1", data));
    }

    @Test
    public void creditChargeRoundTrip() {
        CreditEntry charge = CreditEntry.charge("c1", 6_500L, null, AT).withOrderId("o1");
        Map<String, Object> map = CreditEntryMapper.toMap(charge);
        assertEquals("charge", map.get("type"));
        assertEquals(6_500L, map.get("amount"));
        assertEquals("o1", map.get("orderId"));
        assertEquals("c1", map.get("customerId"));
        assertFalse(map.containsKey("note"));
        assertEquals(charge.withId("l1"), CreditEntryMapper.fromMap("l1", map));
    }

    @Test
    public void creditAdjustKeepsSignedAmountAndNote() {
        CreditEntry adjust = CreditEntry.adjust("c1", -6_500L, "o1", "Void WR-0042: WRONG_ITEM", AT);
        Map<String, Object> map = CreditEntryMapper.toMap(adjust);
        assertEquals("adjust", map.get("type"));
        assertEquals(-6_500L, map.get("amount"));
        CreditEntry back = CreditEntryMapper.fromMap("l2", map);
        assertEquals(CreditEntryType.ADJUST, back.getType());
        assertEquals(-6_500L, back.getAmountCentavos());
        assertEquals("Void WR-0042: WRONG_ITEM", back.getNote());
    }

    @Test
    public void creditEntryWithUnknownTypeIsRejected() {
        Map<String, Object> map = new HashMap<>(CreditEntryMapper.toMap(CreditEntry.charge("c1", 100L, null, AT)));
        map.put("type", "refund");
        assertThrows(IllegalArgumentException.class, () -> CreditEntryMapper.fromMap("l1", map));
    }
}
