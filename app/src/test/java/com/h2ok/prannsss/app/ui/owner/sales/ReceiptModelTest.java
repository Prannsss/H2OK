package com.h2ok.prannsss.app.ui.owner.sales;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.VoidReason;

import org.junit.Test;

import java.time.Instant;

public class ReceiptModelTest {

    private static final Instant AT = SalesFixtures.SALE_TIME;

    private static ReceiptModel receipt(Order order) {
        return ReceiptModel.from(order, "H2OK", "0995 395 2134");
    }

    @Test
    public void cashWalkInShowsCashAndChange() {
        ReceiptModel model = receipt(SalesFixtures.cashSale("o1", 42, AT));

        assertEquals("WR-0042", model.getNumberText());
        assertFalse(model.isNumberPending());
        assertEquals("H2OK", model.getStationName());
        assertEquals(2, model.getLines().size());
        assertEquals(6_500L, model.getTotalCentavos());
        assertEquals(PaymentMethod.CASH, model.getPaymentMethod());
        assertEquals(Long.valueOf(10_000L), model.getCashReceivedCentavos());
        assertEquals(Long.valueOf(3_500L), model.getChangeCentavos());
        assertNull(model.getPaymentRef());
        assertFalse(model.isDemoPayment());
        assertTrue(model.isVoidable());
        assertFalse(model.isVoided());
    }

    @Test
    public void gcashShowsTheReferenceAndIsDemo() {
        ReceiptModel model = receipt(SalesFixtures.gcashSale("o1", 7, AT));

        assertEquals(PaymentMethod.GCASH, model.getPaymentMethod());
        assertEquals("GC-DEMO-4F7K2Q", model.getPaymentRef());
        assertTrue(model.isDemoPayment());
        assertNull(model.getCashReceivedCentavos());
    }

    @Test
    public void utangShowsTheCustomer() {
        ReceiptModel model = receipt(SalesFixtures.utangSale("o1", 8, AT, "c1", "Aling Nena"));

        assertEquals(PaymentMethod.UTANG, model.getPaymentMethod());
        assertEquals("Aling Nena", model.getCustomerName());
    }

    @Test
    public void offlineSaleKeepsItsPendingNumber() {
        ReceiptModel model = receipt(SalesFixtures.pendingSale("o1", AT));

        assertTrue(model.isNumberPending());
        assertTrue(model.getNumberText().startsWith("OFF-"));
    }

    @Test
    public void voidedSaleCarriesReasonAndCannotBeVoidedAgain() {
        Order voided = SalesFixtures.voided(SalesFixtures.cashSale("o1", 42, AT),
                VoidReason.OTHER, "Customer changed mind");

        ReceiptModel model = receipt(voided);

        assertTrue(model.isVoided());
        assertFalse(model.isVoidable());
        assertEquals(VoidReason.OTHER, model.getVoidReason());
        assertEquals("Customer changed mind", model.getVoidNote());
    }

    @Test
    public void linesKeepQuantityNameAndPrices() {
        ReceiptLineModel line = receipt(SalesFixtures.cashSale("o1", 1, AT)).getLines().get(0);

        assertEquals(2, line.getQty());
        assertEquals("Round 5-gal · Purified", line.getName());
        assertEquals(3_000L, line.getUnitPriceCentavos());
        assertEquals(6_000L, line.getLineTotalCentavos());
    }

    @Test
    public void equalOrdersMakeEqualReceipts() {
        Order order = SalesFixtures.cashSale("o1", 1, AT);

        assertEquals(receipt(order), receipt(order));
        assertEquals(receipt(order).hashCode(), receipt(order).hashCode());
    }
}
