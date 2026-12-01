package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FieldValue;
import com.h2ok.prannsss.app.domain.customer.AdjustmentBuilder;
import com.h2ok.prannsss.app.domain.customer.ContainerBuilder;
import com.h2ok.prannsss.app.domain.customer.CustomerChange;
import com.h2ok.prannsss.app.domain.customer.LinkBuilder;
import com.h2ok.prannsss.app.domain.customer.LinkChange;
import com.h2ok.prannsss.app.domain.customer.PaymentBuilder;
import com.h2ok.prannsss.app.domain.customer.RefundMode;
import com.h2ok.prannsss.app.domain.model.CreditAdjustReason;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** The customer fields written with each ledger entry (what the Security Rules check). */
public class CustomerFieldsTest {

    private static final Instant NOW = Instant.parse("2026-12-01T03:00:00Z");
    private static final Instant SINCE = Instant.parse("2026-11-20T03:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final long DEPOSIT = 15_000L;

    private static Customer.Builder maria() {
        return Customer.builder().id("w1").name("Maria Dela Cruz").mobile(PhoneNumber.parse("0917 123 4567"))
                .creditEnabled(true).creditLimitCentavos(50_000L).createdAt(SINCE);
    }

    private static Customer owing(long balance) {
        return maria().balanceCentavos(balance).owingSince(balance > 0 ? SINCE : null).build();
    }

    private static CustomerChange payment(Customer c, long amount) {
        return new PaymentBuilder(CLOCK, new Random(1)).build(c, amount, PaymentMethod.CASH);
    }

    // ---- balance

    @Test
    public void aPartPaymentIncrementsTheBalanceAndNamesItsEntry() {
        Map<String, Object> fields = new HashMap<>();
        CustomerFields.balanceChange(fields, -10_000L, owing(30_000L), NOW, "led1");
        assertTrue(fields.get("balance") instanceof FieldValue);
        assertEquals("led1", fields.get("lastLedgerId"));
        assertFalse(fields.containsKey("utangClosedAt"));
        assertFalse("still owing, so owingSince stays", fields.containsKey("owingSince"));
    }

    @Test
    public void payingEverythingClearsOwingSince() {
        Map<String, Object> fields = new HashMap<>();
        CustomerFields.balanceChange(fields, -30_000L, owing(30_000L), NOW, "led1");
        assertEquals(FieldValue.delete(), fields.get("owingSince"));
    }

    @Test
    public void aFirstChargeSetsOwingSinceAndReopensAClosedUtang() {
        Customer closed = maria().utangClosedAt(SINCE).build();
        Map<String, Object> fields = new HashMap<>();
        CustomerFields.balanceChange(fields, 6_500L, closed, NOW, "led1");
        assertEquals(new Timestamp(NOW.getEpochSecond(), 0), fields.get("owingSince"));
        assertEquals(FieldValue.delete(), fields.get("utangClosedAt"));
    }

    @Test
    public void aFurtherChargeKeepsTheOldOwingSince() {
        Map<String, Object> fields = new HashMap<>();
        CustomerFields.balanceChange(fields, 6_500L, owing(30_000L), NOW, "led1");
        assertFalse(fields.containsKey("owingSince"));
    }

    @Test
    public void aChargeWithoutTheCustomerStillReopensButLeavesOwingSince() {
        Map<String, Object> fields = new HashMap<>();
        CustomerFields.balanceChange(fields, 6_500L, null, NOW, "led1");
        assertEquals(FieldValue.delete(), fields.get("utangClosedAt"));
        assertFalse(fields.containsKey("owingSince"));
        assertEquals("led1", fields.get("lastLedgerId"));
    }

    @Test
    public void noBalanceChangeWritesNothing() {
        Map<String, Object> fields = new HashMap<>();
        CustomerFields.balanceChange(fields, 0L, owing(30_000L), NOW, "led1");
        assertTrue(fields.isEmpty());
    }

    // ---- gallons

    @Test
    public void lendingNamesItsContainerEntryAndMovesGallonsAndDeposit() {
        Map<String, Object> fields = new HashMap<>();
        CustomerFields.containerChange(fields, 2, 30_000L, "ct1");
        assertTrue(fields.get("gallonsHeld") instanceof FieldValue);
        assertTrue(fields.get("depositHeld") instanceof FieldValue);
        assertEquals("ct1", fields.get("lastContainerId"));
        assertFalse(fields.containsKey("balance"));
    }

    @Test
    public void noGallonChangeWritesNothing() {
        Map<String, Object> fields = new HashMap<>();
        CustomerFields.containerChange(fields, 0, 0L, "ct1");
        assertTrue(fields.isEmpty());
    }

    // ---- whole changes

    @Test
    public void aPaymentChangeWritesOnlyTheBalanceFields() {
        Customer c = owing(30_000L);
        CustomerChange change = payment(c, 10_000L);
        assertNull(CustomerFields.problem(c, change));
        Map<String, Object> fields = CustomerFields.changeFields(c, change, NOW, "led1", null);
        assertTrue(fields.containsKey("balance"));
        assertEquals("led1", fields.get("lastLedgerId"));
        assertFalse(fields.containsKey("gallonsHeld"));
        assertFalse(fields.containsKey("lastContainerId"));
        assertFalse(fields.containsKey("linkedInto"));
    }

    @Test
    public void aReturnRefundedOffTheUtangWritesBothPointers() {
        Customer c = maria().balanceCentavos(20_000L).owingSince(SINCE).gallonsHeld(2)
                .depositHeldCentavos(2 * DEPOSIT).build();
        CustomerChange change = new ContainerBuilder(CLOCK).returnGallons(c, 1, RefundMode.OFF_UTANG);
        assertNull(CustomerFields.problem(c, change));
        Map<String, Object> fields = CustomerFields.changeFields(c, change, NOW, "led1", "ct1");
        assertEquals("led1", fields.get("lastLedgerId"));
        assertEquals("ct1", fields.get("lastContainerId"));
        assertTrue(fields.containsKey("balance"));
        assertTrue(fields.containsKey("gallonsHeld"));
        assertTrue(fields.containsKey("depositHeld"));
    }

    @Test
    public void aPaymentLargerThanTheFreshBalanceIsRefused() {
        Customer seen = owing(30_000L);
        CustomerChange change = payment(seen, 30_000L);
        Customer fresh = owing(10_000L); // another payment came in meanwhile
        assertNotNull(CustomerFields.problem(fresh, change));
        assertTrue(CustomerFields.problem(fresh, change).contains("below zero"));
    }

    @Test
    public void takingBackMoreGallonsThanNowHeldIsRefused() {
        Customer seen = maria().gallonsHeld(2).depositHeldCentavos(2 * DEPOSIT).build();
        CustomerChange change = new ContainerBuilder(CLOCK).returnGallons(seen, 2, RefundMode.CASH_BACK);
        Customer fresh = maria().gallonsHeld(1).depositHeldCentavos(DEPOSIT).build();
        assertNotNull(CustomerFields.problem(fresh, change));
    }

    @Test
    public void aReturnIsRefusedWhenTheDepositChangedSinceItWasBuilt() {
        Customer seen = maria().gallonsHeld(2).depositHeldCentavos(2 * DEPOSIT).build();
        CustomerChange change = new ContainerBuilder(CLOCK).returnGallons(seen, 1, RefundMode.CASH_BACK);
        Customer fresh = maria().gallonsHeld(2).depositHeldCentavos(DEPOSIT).build();
        assertNotNull(CustomerFields.problem(fresh, change));
    }

    @Test
    public void aLendAndAnAdjustPassOnTheFreshCustomer() {
        Customer c = owing(5_000L);
        assertNull(CustomerFields.problem(c, new ContainerBuilder(CLOCK).lend(c, 2, DEPOSIT)));
        assertNull(CustomerFields.problem(c, new AdjustmentBuilder(CLOCK)
                .build(c, CreditAdjustReason.FORGIVEN, -5_000L, "Forgiven")));
    }

    // ---- link

    @Test
    public void linkingSetsLinkedIntoOnTheWalkInAndMovesTheUtangToTheBuyer() {
        Customer walkIn = maria().balanceCentavos(30_000L).owingSince(SINCE).gallonsHeld(2)
                .depositHeldCentavos(2 * DEPOSIT).build();
        Customer buyer = maria().id("b1").uid("b1").creditEnabled(true).build();
        LinkChange link = new LinkBuilder(CLOCK).build(walkIn, buyer);

        assertNull(CustomerFields.problem(walkIn, link.getWalkIn()));
        assertNull(CustomerFields.problem(buyer, link.getBuyer()));
        Map<String, Object> walkInFields = CustomerFields.changeFields(walkIn, link.getWalkIn(), NOW, "wl", "wc");
        Map<String, Object> buyerFields = CustomerFields.changeFields(buyer, link.getBuyer(), NOW, "bl", "bc");
        assertEquals("b1", walkInFields.get("linkedInto"));
        assertEquals(FieldValue.delete(), walkInFields.get("owingSince"));
        assertEquals("wl", walkInFields.get("lastLedgerId"));
        assertFalse(buyerFields.containsKey("linkedInto"));
        assertEquals(new Timestamp(NOW.getEpochSecond(), 0), buyerFields.get("owingSince"));
        assertEquals("bc", buyerFields.get("lastContainerId"));
    }

    @Test
    public void aChangeBuiltBeforeTheRecordWasLinkedIsRefused() {
        Customer walkIn = owing(5_000L);
        CustomerChange change = payment(walkIn, 1_000L);
        Customer linkedNow = walkIn.toBuilder().linkedInto("b1").build();
        // A payment does not link, but the record is already gone into another customer.
        assertNotNull(CustomerFields.problem(linkedNow, change));
    }

    // ---- the resulting customer

    @Test
    public void theResultingCustomerAppliesTheDeltasToTheFreshCopy() {
        Customer seen = owing(30_000L);
        CustomerChange change = payment(seen, 30_000L);
        Customer fresh = owing(30_000L);
        Customer after = CustomerFields.resulting(fresh, change, NOW);
        assertEquals(0L, after.getBalanceCentavos());
        assertNull(after.getOwingSince());
    }

    @Test
    public void theResultingCustomerAfterALendHoldsMoreGallons() {
        Customer c = maria().gallonsHeld(1).depositHeldCentavos(DEPOSIT).build();
        Customer after = CustomerFields.resulting(c, new ContainerBuilder(CLOCK).lend(c, 2, DEPOSIT), NOW);
        assertEquals(3, after.getGallonsHeld());
        assertEquals(3 * DEPOSIT, after.getDepositHeldCentavos());
    }
}
