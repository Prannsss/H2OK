package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.ContainerEntryType;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.Settlement;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.order.CompletionBuilder;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.TreeMap;

/** Voiding a completed app order reverses stock, utang and the gallon lend. */
public class AppOrderReversalTest {

    private static final Instant COMPLETED_AT = Instant.parse("2026-11-30T05:00:00Z");
    private static final Instant VOIDED_AT = Instant.parse("2026-11-30T07:00:00Z");

    private final CompletionBuilder completion = new CompletionBuilder(new StockCalculator(),
            Clock.fixed(COMPLETED_AT, ZoneOffset.UTC));
    private final SaleReversal reversal = new SaleReversal();

    private Order completed(PaymentMethod method, int borrowed, Settlement settlement) {
        Order out = HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.DELIVERY, method, borrowed),
                OrderStatus.OUT_FOR_DELIVERY);
        return completion.build(out, SeedCatalog.catalog(), HandlingFixtures.creditCustomer(0L), settlement)
                .getOrder();
    }

    @Test
    public void voidPutsBackExactlyTheStockUsed() {
        Order done = completed(PaymentMethod.CASH, 0, Settlement.cash(null));
        SaleReversal.Reversal result = reversal.reverse(done, VoidReason.WRONG_ITEM, null, VOIDED_AT);
        assertEquals(OrderStatus.VOIDED, result.getVoidedOrder().getStatus());
        Map<String, Quantity> back = new TreeMap<>();
        for (StockMovement m : result.getStockMovements()) {
            assertEquals(StockMovementType.VOID_REVERSAL, m.getType());
            back.put(m.getItemId(), m.getQty());
        }
        assertEquals(done.getStockUsed(), back);
        assertTrue(!back.isEmpty());
        assertNull(result.getCreditEntry());
        assertNull(result.getContainerEntry());
    }

    @Test
    public void voidReversesTheUtangCharge() {
        Order done = completed(PaymentMethod.UTANG, 0, Settlement.utang());
        SaleReversal.Reversal result = reversal.reverse(done, VoidReason.CUSTOMER_RETURNED, null, VOIDED_AT);
        assertNotNull(result.getCreditEntry());
        assertEquals(CreditEntryType.ADJUST, result.getCreditEntry().getType());
        assertEquals(-done.getTotalCentavos(), result.getCreditEntry().getAmountCentavos());
        assertEquals(done.getId(), result.getCreditEntry().getOrderId());
    }

    @Test
    public void voidTakesBackTheBorrowedGallonsAndRefundsTheDeposit() {
        Order done = completed(PaymentMethod.CASH, 2, Settlement.cash(null));
        SaleReversal.Reversal result = reversal.reverse(done, VoidReason.OTHER, "Customer changed mind",
                VOIDED_AT);
        assertNotNull(result.getContainerEntry());
        assertEquals(ContainerEntryType.RETURN, result.getContainerEntry().getType());
        assertEquals(2, result.getContainerEntry().getQty());
        assertEquals(done.getDepositCentavos(), result.getContainerEntry().getDepositCentavos());
        assertEquals(done.getId(), result.getContainerEntry().getOrderId());
        assertEquals(-2, result.getContainerEntry().getGallonsDelta());
        assertEquals(VOIDED_AT, result.getContainerEntry().getAt());
    }

    @Test
    public void voidOfDemoPaidOrderTouchesNoCredit() {
        Order done = completed(PaymentMethod.GCASH, 0, Settlement.alreadyPaid());
        SaleReversal.Reversal result = reversal.reverse(done, VoidReason.WRONG_AMOUNT, null, VOIDED_AT);
        assertNull(result.getCreditEntry());
        assertEquals(done.getStockUsed().size(), result.getStockMovements().size());
    }
}
