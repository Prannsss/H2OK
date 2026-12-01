package com.h2ok.prannsss.app.data.fake;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.Payment;
import com.h2ok.prannsss.app.domain.SaleBuilder;
import com.h2ok.prannsss.app.domain.SaleDraft;
import com.h2ok.prannsss.app.domain.Cart;
import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.customer.AdjustmentBuilder;
import com.h2ok.prannsss.app.domain.customer.ContainerBuilder;
import com.h2ok.prannsss.app.domain.customer.CustomerChange;
import com.h2ok.prannsss.app.domain.customer.LinkBuilder;
import com.h2ok.prannsss.app.domain.customer.PaymentBuilder;
import com.h2ok.prannsss.app.domain.customer.RefundMode;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditAdjustReason;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;

/** The Stage 7 behaviour of {@link FakeCustomerRepository}: ledgers, rules, links and orders. */
public class FakeCustomerRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-12-01T09:30:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final PhoneNumber MOBILE = PhoneNumber.parse("0912 345 6789");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeCustomerRepository customers;
    private FakeOrderRepository orders;

    @Before
    public void setUp() {
        customers = new FakeCustomerRepository(CLOCK);
        orders = new FakeOrderRepository(CLOCK);
        orders.link(null, customers);
    }

    private Customer add(String id, String name, long balance, int gallons, long deposit, String uid) {
        Customer c = Customer.builder().id(id).name(name).mobile(MOBILE).creditEnabled(true)
                .creditLimitCentavos(50_000L).balanceCentavos(balance).gallonsHeld(gallons)
                .depositHeldCentavos(deposit).uid(uid).createdAt(NOW.minusSeconds(86_400))
                .owingSince(balance > 0 ? NOW.minusSeconds(86_400) : null).build();
        customers.putCustomer(c);
        return c;
    }

    private static <T> T value(AtomicReference<Result<T>> out) {
        assertTrue(String.valueOf(out.get()), out.get().isSuccess());
        return out.get().getValue();
    }

    private static <T> AppError.Kind errorKind(AtomicReference<Result<T>> out) {
        assertTrue("expected a failure", !out.get().isSuccess());
        return out.get().getError().getKind();
    }

    @Test
    public void paymentOf100OnA300BalanceLeaves200WithBothEntries() {
        Customer c = add("c1", "Ana Reyes", 30_000L, 0, 0L, null);
        CustomerChange pay = new PaymentBuilder(CLOCK, new Random(1)).build(c, 10_000L, PaymentMethod.CASH);
        AtomicReference<Result<Customer>> out = new AtomicReference<>();
        customers.recordPayment(pay, out::set);
        assertEquals(20_000L, value(out).getBalanceCentavos());
        assertEquals(20_000L, customers.getCustomer("c1").getBalanceCentavos());
        assertEquals(1, customers.getCreditEntries("c1").size());
        assertEquals(-10_000L, customers.getCreditEntries("c1").get(0).getAmountCentavos());
    }

    @Test
    public void aStalePaymentLargerThanTheBalanceNowIsRefused() {
        Customer c = add("c1", "Ana Reyes", 30_000L, 0, 0L, null);
        CustomerChange pay = new PaymentBuilder(CLOCK, new Random(1)).build(c, 30_000L, PaymentMethod.CASH);
        add("c1", "Ana Reyes", 10_000L, 0, 0L, null);
        AtomicReference<Result<Customer>> out = new AtomicReference<>();
        customers.recordPayment(pay, out::set);
        assertEquals(AppError.Kind.INVALID_INPUT, errorKind(out));
        assertEquals(10_000L, customers.getCustomer("c1").getBalanceCentavos());
        assertTrue(customers.getCreditEntries("c1").isEmpty());
    }

    @Test
    public void paymentToZeroClearsOwingSince() {
        Customer c = add("c1", "Ana Reyes", 5_000L, 0, 0L, null);
        AtomicReference<Result<Customer>> out = new AtomicReference<>();
        customers.recordPayment(new PaymentBuilder(CLOCK, new Random(1)).build(c, 5_000L, PaymentMethod.GCASH),
                out::set);
        assertNull(value(out).getOwingSince());
    }

    @Test
    public void adjustWritesTheEntryAndChangesTheBalance() {
        Customer c = add("c1", "Ana Reyes", 5_000L, 0, 0L, null);
        AtomicReference<Result<Customer>> out = new AtomicReference<>();
        customers.adjust(new AdjustmentBuilder(CLOCK).build(c, CreditAdjustReason.FORGIVEN, -2_000L, null),
                out::set);
        assertEquals(3_000L, value(out).getBalanceCentavos());
        assertEquals(CreditAdjustReason.FORGIVEN, customers.getCreditEntries("c1").get(0).getAdjustReason());
    }

    @Test
    public void lendAndReturnMoveGallonsAndDeposit() {
        Customer c = add("c1", "Ana Reyes", 0L, 0, 0L, null);
        AtomicReference<Result<Customer>> lent = new AtomicReference<>();
        customers.lend(new ContainerBuilder(CLOCK).lend(c, 2, 15_000L), lent::set);
        assertEquals(2, value(lent).getGallonsHeld());
        assertEquals(30_000L, value(lent).getDepositHeldCentavos());

        AtomicReference<Result<Customer>> back = new AtomicReference<>();
        customers.returnGallons(new ContainerBuilder(CLOCK).returnGallons(value(lent), 1, RefundMode.CASH_BACK),
                back::set);
        assertEquals(1, value(back).getGallonsHeld());
        assertEquals(15_000L, value(back).getDepositHeldCentavos());
        assertEquals(2, customers.getContainerEntries("c1").size());
    }

    @Test
    public void returnOffUtangAlsoWritesTheCreditEntry() {
        Customer c = add("c1", "Ana Reyes", 20_000L, 1, 15_000L, null);
        AtomicReference<Result<Customer>> back = new AtomicReference<>();
        customers.returnGallons(new ContainerBuilder(CLOCK).returnGallons(c, 1, RefundMode.OFF_UTANG),
                back::set);
        assertEquals(5_000L, value(back).getBalanceCentavos());
        assertEquals(0, value(back).getGallonsHeld());
        assertEquals(1, customers.getCreditEntries("c1").size());
    }

    @Test
    public void returningMoreThanHeldNowIsRefused() {
        Customer c = add("c1", "Ana Reyes", 0L, 2, 30_000L, null);
        CustomerChange change = new ContainerBuilder(CLOCK).returnGallons(c, 2, RefundMode.CASH_BACK);
        add("c1", "Ana Reyes", 0L, 1, 15_000L, null);
        AtomicReference<Result<Customer>> out = new AtomicReference<>();
        customers.returnGallons(change, out::set);
        assertEquals(AppError.Kind.INVALID_INPUT, errorKind(out));
        assertEquals(1, customers.getCustomer("c1").getGallonsHeld());
    }

    @Test
    public void closeUtangOnlyAtZero() {
        add("c1", "Ana Reyes", 100L, 0, 0L, null);
        add("c2", "Ben Cruz", 0L, 0, 0L, null);
        AtomicReference<Result<Customer>> owing = new AtomicReference<>();
        customers.closeUtang("c1", owing::set);
        assertEquals(AppError.Kind.INVALID_INPUT, errorKind(owing));
        AtomicReference<Result<Customer>> paid = new AtomicReference<>();
        customers.closeUtang("c2", paid::set);
        assertEquals(NOW, value(paid).getUtangClosedAt());
        AtomicReference<Result<Customer>> missing = new AtomicReference<>();
        customers.closeUtang("nope", missing::set);
        assertEquals(AppError.Kind.NOT_FOUND, errorKind(missing));
    }

    @Test
    public void updateChangesDetailsOnly() {
        add("c1", "Ana Reyes", 7_000L, 1, 15_000L, null);
        Customer edit = customers.getCustomer("c1").toBuilder().name("Ana R. Reyes").address("12 Mabini St")
                .landmark("Blue gate").creditLimitCentavos(80_000L).balanceCentavos(0L).gallonsHeld(9).build();
        AtomicReference<Result<Customer>> out = new AtomicReference<>();
        customers.update(edit, out::set);
        Customer saved = value(out);
        assertEquals("Ana R. Reyes", saved.getName());
        assertEquals("12 Mabini St", saved.getAddress());
        assertEquals(80_000L, saved.getCreditLimitCentavos());
        assertEquals(7_000L, saved.getBalanceCentavos());
        assertEquals(1, saved.getGallonsHeld());
    }

    @Test
    public void createKeepsDetailsAndZeroesTheCounters() {
        Customer fresh = Customer.builder().name("Ana Reyes").mobile(MOBILE).address("12 Mabini St")
                .landmark("Blue gate").creditEnabled(true).creditLimitCentavos(50_000L).balanceCentavos(900L)
                .gallonsHeld(5).createdAt(NOW).build();
        AtomicReference<Result<Customer>> out = new AtomicReference<>();
        customers.create(fresh, out::set);
        Customer saved = value(out);
        assertEquals("12 Mabini St", saved.getAddress());
        assertEquals("Blue gate", saved.getLandmark());
        assertEquals(0L, saved.getBalanceCentavos());
        assertEquals(0, saved.getGallonsHeld());
    }

    @Test
    public void linkMovesEverythingAndHidesTheWalkIn() {
        Customer walkIn = add("w1", "maria dela cruz", 12_000L, 2, 30_000L, null);
        Customer buyer = add("b1", "Maria Dela Cruz", 0L, 0, 0L, "uid-b1");
        AtomicReference<Result<Void>> out = new AtomicReference<>();
        customers.link(new LinkBuilder(CLOCK).build(walkIn, buyer), out::set);
        assertTrue(out.get().isSuccess());
        Customer w = customers.getCustomer("w1");
        Customer b = customers.getCustomer("b1");
        assertEquals("b1", w.getLinkedInto());
        assertEquals(0L, w.getBalanceCentavos());
        assertEquals(0, w.getGallonsHeld());
        assertEquals(12_000L, b.getBalanceCentavos());
        assertEquals(2, b.getGallonsHeld());
        assertEquals(30_000L, b.getDepositHeldCentavos());
        assertEquals(NOW, b.getOwingSince());
        assertEquals(1, customers.getCreditEntries("w1").size());
        assertEquals(1, customers.getCreditEntries("b1").size());
        assertEquals(1, customers.getContainerEntries("w1").size());
        assertEquals(1, customers.getContainerEntries("b1").size());
    }

    @Test
    public void ledgersAreObservedNewestFirst() {
        Customer c = add("c1", "Ana Reyes", 30_000L, 0, 0L, null);
        PaymentBuilder pay = new PaymentBuilder(CLOCK, new Random(1));
        AtomicReference<Result<Customer>> out = new AtomicReference<>();
        customers.recordPayment(pay.build(c, 1_000L, PaymentMethod.CASH), out::set);
        customers.recordPayment(pay.build(value(out), 2_000L, PaymentMethod.CASH), out::set);
        Result<List<CreditEntry>> ledger = customers.observeLedger("c1").getValue();
        assertEquals(2, ledger.getValue().size());
        assertEquals(-2_000L, ledger.getValue().get(0).getAmountCentavos());
        assertTrue(customers.observeContainerLedger("c1").getValue().getValue().isEmpty());
    }

    @Test
    public void aCounterSaleWithBorrowedGallonsReachesTheCustomerAndTheLedger() {
        Customer c = add("c1", "Ana Reyes", 0L, 0, 0L, null);
        SaleBuilder sales = new SaleBuilder(new PriceCalculator(), new StockCalculator(), CLOCK, new Random(3));
        Cart cart = Cart.empty().add(CartLine.refill(SeedCatalog.ROUND5, SeedCatalog.PURIFIED, 2));
        SaleDraft draft = sales.build(cart, SeedCatalog.catalog(), SeedCatalog.fees(),
                Payment.utang(c).withBorrowedGallons(2));
        AtomicReference<Result<Order>> saved = new AtomicReference<>();
        orders.recordSale(draft, saved::set);
        Order order = value(saved);
        Customer after = customers.getCustomer("c1");
        assertEquals(order.getTotalCentavos(), after.getBalanceCentavos());
        assertEquals(2, after.getGallonsHeld());
        assertEquals(30_000L, after.getDepositHeldCentavos());
        List<ContainerEntry> entries = customers.getContainerEntries("c1");
        assertEquals(1, entries.size());
        assertEquals(order.getId(), entries.get(0).getOrderId());
        assertEquals(1, customers.getCreditEntries("c1").size());
        assertEquals(NOW, after.getOwingSince());
    }

    @Test
    public void customerOrdersIncludeLinkedWalkInOrdersAndAppOrders() {
        Customer walkIn = add("w1", "Maria Dela Cruz", 0L, 0, 0L, null);
        Customer buyer = add("b1", "Maria Dela Cruz", 0L, 0, 0L, "uid-b1");
        SaleBuilder sales = new SaleBuilder(new PriceCalculator(), new StockCalculator(), CLOCK, new Random(3));
        Cart cart = Cart.empty().add(CartLine.addon(SeedCatalog.CAP, 1));
        AtomicReference<Result<Order>> a = new AtomicReference<>();
        orders.recordSale(sales.build(cart, SeedCatalog.catalog(), SeedCatalog.fees(),
                Payment.cash(1_000L).forCustomer(walkIn)), a::set);
        AtomicReference<Result<Order>> b = new AtomicReference<>();
        orders.recordSale(sales.build(cart, SeedCatalog.catalog(), SeedCatalog.fees(),
                Payment.cash(1_000L).forCustomer(buyer)), b::set);

        assertEquals(1, customers.observeCustomerOrders("b1").getValue().getValue().size());
        AtomicReference<Result<Void>> linked = new AtomicReference<>();
        customers.link(new LinkBuilder(CLOCK).build(walkIn, buyer), linked::set);
        List<Order> history = customers.observeCustomerOrders("b1").getValue().getValue();
        assertEquals(2, history.size());
        assertEquals(1, customers.observeCustomerOrders("w1").getValue().getValue().size());
    }
}
