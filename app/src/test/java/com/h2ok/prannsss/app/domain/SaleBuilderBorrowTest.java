package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.customer.CustomerChangeException;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.ContainerEntryType;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;

/** Counter sales that also lend station gallons to a chosen customer (Stage 7). */
public class SaleBuilderBorrowTest {

    private static final Instant NOW = Instant.parse("2026-12-01T09:30:00Z");
    private static final CartLine ROUND_PURIFIED = CartLine.refill(SeedCatalog.ROUND5, SeedCatalog.PURIFIED, 1);
    private static final CartLine CAP = CartLine.addon(SeedCatalog.CAP, 1);

    private final SaleBuilder builder = new SaleBuilder(new PriceCalculator(), new StockCalculator(),
            Clock.fixed(NOW, ZoneOffset.UTC), new Random(42));

    /** Two refills (PHP 60) and a cap (PHP 5): PHP 65. */
    private static Cart cart() {
        return Cart.empty().add(ROUND_PURIFIED).add(ROUND_PURIFIED).add(CAP);
    }

    private static Customer customer(long limit, long balance) {
        return Customer.of("c1", "Ana Reyes", null, true, limit, balance, 0L, 0, NOW);
    }

    private SaleDraft build(Payment payment) {
        return builder.build(cart(), SeedCatalog.catalog(), SeedCatalog.fees(), payment);
    }

    @Test
    public void cashSaleWithOneBorrowedGallonAddsTheDepositToTheTotal() {
        SaleDraft draft = build(Payment.cash(30_000L).forCustomer(customer(50_000L, 0L)).withBorrowedGallons(1));
        Order order = draft.getOrder();
        assertEquals(6_500L, order.getSubtotalCentavos());
        assertEquals(15_000L, order.getDepositCentavos());
        assertEquals(1, order.getBorrowedGallons());
        assertEquals(21_500L, order.getTotalCentavos());
        assertEquals(Long.valueOf(8_500L), order.getChangeCentavos());
        assertEquals("c1", order.getCustomerId());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        assertEquals(2, order.getLines().size());
    }

    @Test
    public void producesALendEntryForTheCustomer() {
        SaleDraft draft = build(Payment.cash(40_000L).forCustomer(customer(50_000L, 0L)).withBorrowedGallons(2));
        ContainerEntry lend = draft.getContainerEntry();
        assertNotNull(lend);
        assertEquals(ContainerEntryType.LEND, lend.getType());
        assertEquals("c1", lend.getCustomerId());
        assertEquals(2, lend.getQty());
        assertEquals(30_000L, lend.getDepositCentavos());
        assertEquals(NOW, lend.getAt());
        assertEquals(36_500L, draft.getOrder().getTotalCentavos());
    }

    @Test
    public void utangSaleChargesTheTotalWithTheDeposit() {
        Customer customer = customer(50_000L, 10_000L);
        SaleDraft draft = build(Payment.utang(customer).withBorrowedGallons(1));
        CreditEntry charge = draft.getCreditEntry();
        assertNotNull(charge);
        assertEquals(21_500L, charge.getAmountCentavos());
        assertEquals(PaymentMethod.UTANG, draft.getOrder().getPaymentMethod());
        assertEquals(PaymentStatus.ON_CREDIT, draft.getOrder().getPaymentStatus());
    }

    @Test
    public void utangCheckCountsTheDeposit() {
        Customer customer = customer(25_000L, 5_000L);
        assertThrows(CreditRefusedException.class, () -> build(Payment.utang(customer).withBorrowedGallons(1)));
        assertNotNull(build(Payment.utang(customer)).getCreditEntry());
    }

    @Test
    public void borrowingNeedsACustomer() {
        CustomerChangeException e = assertThrows(CustomerChangeException.class,
                () -> build(Payment.cash(30_000L).withBorrowedGallons(1)));
        assertEquals(CustomerChangeException.Problem.CUSTOMER_REQUIRED, e.getProblem());
    }

    @Test
    public void cannotBorrowMoreGallonsThanContainersRefilled() {
        assertThrows(IllegalArgumentException.class,
                () -> build(Payment.cash(99_999L).forCustomer(customer(0L, 0L)).withBorrowedGallons(3)));
    }

    @Test
    public void noBorrowingKeepsTheSaleExactlyAsBefore() {
        SaleDraft draft = build(Payment.cash(10_000L));
        assertNull(draft.getContainerEntry());
        assertEquals(0, draft.getOrder().getBorrowedGallons());
        assertEquals(0L, draft.getOrder().getDepositCentavos());
        assertEquals(6_500L, draft.getOrder().getTotalCentavos());
    }

    @Test
    public void paymentKeepsTheBorrowedGallonsWhenTheCustomerIsSet() {
        Payment payment = Payment.cash(1L).withBorrowedGallons(2).forCustomer(customer(0L, 0L));
        assertEquals(2, payment.getBorrowedGallons());
        assertTrue(payment.toString().contains("borrow=2"));
        assertEquals(0, Payment.cash(1L).getBorrowedGallons());
        assertThrows(IllegalArgumentException.class, () -> Payment.cash(1L).withBorrowedGallons(-1));
    }
}
