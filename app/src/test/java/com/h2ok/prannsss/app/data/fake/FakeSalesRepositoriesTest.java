package com.h2ok.prannsss.app.data.fake;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.VoidReason;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public class FakeSalesRepositoriesTest {

    private static final Instant NOW = Instant.parse("2026-11-30T09:30:00Z");
    private static final Instant YESTERDAY = Instant.parse("2026-11-29T09:30:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeOrderRepository orders;
    private FakeCustomerRepository customers;
    private FakeInventoryRepository inventory;

    @Before
    public void setUp() {
        orders = new FakeOrderRepository(Clock.fixed(NOW, ZoneOffset.UTC));
        customers = new FakeCustomerRepository();
        inventory = new FakeInventoryRepository();
    }

    private static Order sale(String pendingSuffix, Instant at, boolean utang) {
        Order.Builder b = new Order.Builder()
                .number(OrderNumber.pending(pendingSuffix))
                .channel(Channel.WALK_IN)
                .fulfilment(Fulfilment.PICKUP)
                .status(OrderStatus.COMPLETED)
                .lines(List.of(OrderLine.of(LineKind.ADDON, "cap", "Cap", 2, 500L)))
                .subtotalCentavos(1_000L)
                .totalCentavos(1_000L)
                .createdAt(at)
                .statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, at)))
                .stockUsed(Map.of("caps", Quantity.ofUnits(2)));
        if (utang) {
            return b.paymentMethod(PaymentMethod.UTANG).paymentStatus(PaymentStatus.ON_CREDIT)
                    .customer("cust1", "Ana").build();
        }
        return b.paymentMethod(PaymentMethod.CASH).paymentStatus(PaymentStatus.PAID).cash(1_000L, 0L).build();
    }

    private static List<StockMovement> movements(Instant at) {
        return List.of(StockMovement.sale("caps", Quantity.ofUnits(2), "Walk-in sale", at));
    }

    private Order record(Order order, CreditEntry credit) {
        AtomicReference<Result<Order>> out = new AtomicReference<>();
        orders.recordSale(order, movements(order.getCreatedAt()), credit, out::set);
        assertTrue(String.valueOf(out.get()), out.get().isSuccess());
        return out.get().getValue();
    }

    @Test
    public void onlineSalesGetSequentialWrNumbers() {
        Order first = record(sale("AAAAAA", NOW, false), null);
        Order second = record(sale("BBBBBB", NOW, false), null);
        assertEquals("WR-0001", first.getNumber().getValue());
        assertEquals("WR-0002", second.getNumber().getValue());
        assertFalse(first.getId().equals(second.getId()));
    }

    @Test
    public void offlineSalesKeepPendingNumberUntilAssigned() {
        orders.setOffline(true);
        Order a = record(sale("AAAAAA", NOW, false), null);
        Order b = record(sale("BBBBBB", NOW.plusSeconds(60), false), null);
        assertTrue(a.isNumberPending());
        assertEquals("OFF-AAAAAA", a.getNumber().getValue());

        AtomicReference<Result<Integer>> offlineTry = new AtomicReference<>();
        orders.assignPendingNumbers(offlineTry::set);
        assertEquals(AppError.Kind.NETWORK, offlineTry.get().getError().getKind());

        orders.setOffline(false);
        AtomicReference<Result<Integer>> assigned = new AtomicReference<>();
        orders.assignPendingNumbers(assigned::set);
        assertEquals(Integer.valueOf(2), assigned.get().getValue());
        assertEquals("WR-0001", orders.getOrder(a.getId()).getNumber().getValue());
        assertEquals("WR-0002", orders.getOrder(b.getId()).getNumber().getValue());

        AtomicReference<Result<Integer>> again = new AtomicReference<>();
        orders.assignPendingNumbers(again::set);
        assertEquals(Integer.valueOf(0), again.get().getValue());
    }

    @Test
    public void todaySalesListsOnlyTodayNewestFirstAndKeepsVoided() {
        Order old = record(sale("AAAAAA", YESTERDAY, false), null);
        Order early = record(sale("BBBBBB", NOW.minusSeconds(600), false), null);
        Order late = record(sale("CCCCCC", NOW, false), null);
        List<Order> today = orders.observeTodaySales(ZoneOffset.UTC).getValue().getValue();
        assertEquals(List.of(late.getId(), early.getId()), List.of(today.get(0).getId(), today.get(1).getId()));
        assertEquals(2, today.size());
        assertFalse(today.stream().anyMatch(o -> o.getId().equals(old.getId())));

        orders.voidSale(late, VoidReason.WRONG_ITEM, null, r -> { });
        today = orders.observeTodaySales(ZoneOffset.UTC).getValue().getValue();
        assertEquals(OrderStatus.VOIDED, today.get(0).getStatus());
    }

    @Test
    public void observeOrderFollowsChanges() {
        Order saved = record(sale("AAAAAA", NOW, false), null);
        assertEquals(OrderStatus.COMPLETED, orders.observeOrder(saved.getId()).getValue().getValue().getStatus());
        orders.voidSale(saved, VoidReason.WRONG_ITEM, null, r -> { });
        assertEquals(OrderStatus.VOIDED, orders.observeOrder(saved.getId()).getValue().getValue().getStatus());
        assertEquals(AppError.Kind.NOT_FOUND, orders.observeOrder("nope").getValue().getError().getKind());
    }

    @Test
    public void saleAndVoidMoveStockAndCreditWhenLinked() {
        orders.link(inventory, customers);
        inventory.putItem(InventoryItem.of("caps", "Caps", QuantityUnit.PIECES, Quantity.ofUnits(10),
                Quantity.ofUnits(2), null));
        customers.putCustomer(Customer.of("cust1", "Ana", null, true, 50_000L, 0L, 0L, 0, NOW));

        CreditEntry charge = CreditEntry.charge("cust1", 1_000L, "Walk-in sale", NOW);
        Order saved = record(sale("AAAAAA", NOW, true), charge);
        assertEquals(Quantity.ofUnits(8), onHand("caps"));
        assertEquals(1_000L, customers.getCustomer("cust1").getBalanceCentavos());
        assertEquals(1_000L, customers.getCustomer("cust1").getTotalSpentCentavos());
        assertEquals(1, customers.getCustomer("cust1").getOrderCount());
        assertEquals(saved.getId(), orders.getSavedCreditEntries().get(0).getOrderId());

        AtomicReference<Result<Void>> voided = new AtomicReference<>();
        orders.voidSale(saved, VoidReason.CUSTOMER_RETURNED, null, voided::set);
        assertTrue(voided.get().isSuccess());
        assertEquals(Quantity.ofUnits(10), onHand("caps"));
        assertEquals(0L, customers.getCustomer("cust1").getBalanceCentavos());
        assertEquals(0L, customers.getCustomer("cust1").getTotalSpentCentavos());
        assertEquals(0, customers.getCustomer("cust1").getOrderCount());
    }

    @Test
    public void voidRulesAreEnforced() {
        Order saved = record(sale("AAAAAA", NOW, false), null);
        AtomicReference<Result<Void>> noNote = new AtomicReference<>();
        orders.voidSale(saved, VoidReason.OTHER, "", noNote::set);
        assertEquals(AppError.Kind.INVALID_INPUT, noNote.get().getError().getKind());

        orders.voidSale(saved, VoidReason.WRONG_ITEM, null, r -> { });
        AtomicReference<Result<Void>> twice = new AtomicReference<>();
        orders.voidSale(saved, VoidReason.WRONG_ITEM, null, twice::set);
        assertEquals(AppError.Kind.INVALID_INPUT, twice.get().getError().getKind());
    }

    @Test
    public void invalidSalesAreRefusedAndFailuresAreInjected() {
        Order saved = record(sale("AAAAAA", NOW, false), null);
        AtomicReference<Result<Order>> again = new AtomicReference<>();
        orders.recordSale(saved, movements(NOW), null, again::set);
        assertEquals(AppError.Kind.INVALID_INPUT, again.get().getError().getKind());

        AtomicReference<Result<Order>> noCredit = new AtomicReference<>();
        orders.recordSale(sale("CCCCCC", NOW, true), movements(NOW), null, noCredit::set);
        assertEquals(AppError.Kind.INVALID_INPUT, noCredit.get().getError().getKind());

        orders.setFailure(AppError.of(AppError.Kind.PERMISSION_DENIED, "no"));
        AtomicReference<Result<Order>> failed = new AtomicReference<>();
        orders.recordSale(sale("DDDDDD", NOW, false), movements(NOW), null, failed::set);
        assertEquals(AppError.Kind.PERMISSION_DENIED, failed.get().getError().getKind());
    }

    @Test
    public void customersAreCreatedSortedAndObservable() {
        AtomicReference<Result<Customer>> zed = new AtomicReference<>();
        customers.create(Customer.create("Zed", null, false, 0L, NOW), zed::set);
        AtomicReference<Result<Customer>> ana = new AtomicReference<>();
        customers.create(Customer.create("ana", null, true, 50_000L, NOW), ana::set);
        assertEquals("cust1", zed.get().getValue().getId());

        List<Customer> list = customers.observeCustomers().getValue().getValue();
        assertEquals("ana", list.get(0).getName());
        assertEquals("Zed", list.get(1).getName());
        assertEquals("ana", customers.observeCustomer(ana.get().getValue().getId()).getValue().getValue().getName());
        assertEquals(AppError.Kind.NOT_FOUND, customers.observeCustomer("nope").getValue().getError().getKind());
    }

    @Test
    public void customerCreateRejectsSavedIdAndInjectsFailure() {
        Customer existing = Customer.of("x1", "Ana", null, true, 0L, 0L, 0L, 0, NOW);
        AtomicReference<Result<Customer>> out = new AtomicReference<>();
        customers.create(existing, out::set);
        assertEquals(AppError.Kind.INVALID_INPUT, out.get().getError().getKind());

        customers.setFailure(AppError.of(AppError.Kind.NETWORK, "down"));
        customers.create(Customer.create("Ben", null, true, 0L, NOW), out::set);
        assertEquals(AppError.Kind.NETWORK, out.get().getError().getKind());
    }

    private Quantity onHand(String itemId) {
        return inventory.observeItems().getValue().getValue().stream()
                .filter(i -> i.getId().equals(itemId)).findFirst().orElseThrow().getOnHand();
    }
}
