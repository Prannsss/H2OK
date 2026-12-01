package com.h2ok.prannsss.app.data.fake;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.maintenance.DueStatus;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.AdjustReason;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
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
import com.h2ok.prannsss.app.domain.report.ReportRange;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public class FakeReportRepositoriesTest {

    private static final Instant NOW = Instant.parse("2026-12-01T02:00:00Z");
    private static final ReportRange DEC_1 = ReportRange.day(LocalDate.of(2026, 12, 1));

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private static Instant manila(String local) {
        return LocalDateTime.parse(local).atZone(ReportRange.ZONE).toInstant();
    }

    private static <T> T run(java.util.function.Consumer<Callback<T>> call) {
        AtomicReference<Result<T>> out = new AtomicReference<>();
        call.accept(out::set);
        assertTrue(String.valueOf(out.get()), out.get().isSuccess());
        return out.get().getValue();
    }

    private static <T> AppError.Kind failureOf(java.util.function.Consumer<Callback<T>> call) {
        AtomicReference<Result<T>> out = new AtomicReference<>();
        call.accept(out::set);
        assertFalse(out.get().isSuccess());
        return out.get().getError().getKind();
    }

    private static Expense draft(String date, ExpenseCategory category, long amount) {
        return new Expense.Builder().date(LocalDate.parse(date)).category(category).amountCentavos(amount)
                .createdAt(NOW).updatedAt(NOW).build();
    }

    private static Order walkIn(String id, String at, Instant completedAt) {
        Instant created = manila(at);
        return new Order.Builder().id(id).number(OrderNumber.assigned(1)).channel(Channel.WALK_IN)
                .fulfilment(Fulfilment.PICKUP).status(OrderStatus.COMPLETED).paymentStatus(PaymentStatus.PAID)
                .paymentMethod(PaymentMethod.CASH)
                .lines(List.of(OrderLine.of(LineKind.ADDON, "cap", "Cap", 1, 1_000L)))
                .subtotalCentavos(1_000L).totalCentavos(1_000L).createdAt(created).completedAt(completedAt)
                .statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, created))).build();
    }

    // --- expenses ---

    @Test
    public void expensesAreCreatedUpdatedAndDeleted() {
        FakeExpenseRepository repo = new FakeExpenseRepository(clock);
        Expense created = run((Callback<Expense> cb) -> repo.save(draft("2026-12-01", ExpenseCategory.RENT, 1_000L), cb));
        assertEquals("expense1", created.getId());
        assertEquals(NOW, created.getCreatedAt());

        Expense updated = run((Callback<Expense> cb) -> repo.save(created.toBuilder().amountCentavos(2_000L).build(), cb));
        assertEquals("expense1", updated.getId());
        assertEquals(2_000L, updated.getAmountCentavos());
        assertEquals(1, repo.getAll().size());

        run((Callback<Void> cb) -> repo.delete("expense1", cb));
        assertTrue(repo.getAll().isEmpty());
        assertEquals(AppError.Kind.NOT_FOUND, failureOf((Callback<Void> cb) -> repo.delete("expense1", cb)));
        assertEquals(AppError.Kind.NOT_FOUND, failureOf((Callback<Expense> cb) -> repo.save(created, cb)));
    }

    @Test
    public void observedExpensesHonourTheRangeAndStayLive() {
        FakeExpenseRepository repo = new FakeExpenseRepository(clock);
        var december = repo.observeExpenses(ReportRange.month(YearMonth.of(2026, 12)));
        var november = repo.observeExpenses(ReportRange.month(YearMonth.of(2026, 11)));
        assertTrue(december.getValue().getValue().isEmpty());

        run((Callback<Expense> cb) -> repo.save(draft("2026-12-01", ExpenseCategory.RENT, 1_000L), cb));
        run((Callback<Expense> cb) -> repo.save(draft("2026-12-15", ExpenseCategory.SUPPLIES, 2_000L), cb));
        run((Callback<Expense> cb) -> repo.save(draft("2026-11-30", ExpenseCategory.RENT, 3_000L), cb));

        List<Expense> dec = december.getValue().getValue();
        assertEquals(2, dec.size());
        assertEquals(LocalDate.of(2026, 12, 15), dec.get(0).getDate());
        assertEquals(1, november.getValue().getValue().size());
    }

    @Test
    public void expenseWritesFailWithTheSetError() {
        FakeExpenseRepository repo = new FakeExpenseRepository(clock);
        repo.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));
        assertEquals(AppError.Kind.NETWORK,
                failureOf((Callback<Expense> cb) -> repo.save(draft("2026-12-01", ExpenseCategory.RENT, 1L), cb)));
        assertEquals(AppError.Kind.NETWORK, failureOf((Callback<Void> cb) -> repo.delete("x", cb)));
    }

    // --- maintenance ---

    private static MaintenanceTask task(String name, LocalDate due) {
        return new MaintenanceTask.Builder().name(name).intervalDays(10).nextDue(due).createdAt(NOW)
                .updatedAt(NOW).build();
    }

    @Test
    public void presetsAreSeededOnlyWhenEmpty() {
        FakeMaintenanceRepository repo = new FakeMaintenanceRepository(clock);
        run(repo::seedPresetsIfEmpty);
        List<MaintenanceTask> tasks = repo.observeTasks().getValue().getValue();
        assertEquals(3, tasks.size());
        // Sorted by next due date: sanitation 7 days, filter 30, UV lamp 90.
        assertEquals("Sanitation", tasks.get(0).getName());
        assertEquals("UV lamp check", tasks.get(2).getName());

        run(repo::seedPresetsIfEmpty);
        assertEquals(3, repo.observeTasks().getValue().getValue().size());
    }

    @Test
    public void presetsAreNotSeededWhenTheOwnerAlreadyHasATask() {
        FakeMaintenanceRepository repo = new FakeMaintenanceRepository(clock);
        run((Callback<MaintenanceTask> cb) -> repo.save(task("Own task", LocalDate.of(2026, 12, 20)), cb));
        run(repo::seedPresetsIfEmpty);
        assertEquals(1, repo.observeTasks().getValue().getValue().size());
    }

    @Test
    public void markDoneMovesTheDueDateAndTheListReorders() {
        FakeMaintenanceRepository repo = new FakeMaintenanceRepository(clock);
        MaintenanceTask a = run((Callback<MaintenanceTask> cb) -> repo.save(task("A", LocalDate.of(2026, 11, 20)), cb));
        run((Callback<MaintenanceTask> cb) -> repo.save(task("B", LocalDate.of(2026, 12, 5)), cb));
        assertEquals("A", repo.observeTasks().getValue().getValue().get(0).getName());
        assertEquals(DueStatus.OVERDUE, DueStatus.of(a, LocalDate.of(2026, 12, 1)));

        MaintenanceTask done = run((Callback<MaintenanceTask> cb) -> repo.markDone(a, LocalDate.of(2026, 12, 1), cb));
        assertEquals(LocalDate.of(2026, 12, 1), done.getLastDone());
        assertEquals(LocalDate.of(2026, 12, 11), done.getNextDue());
        assertEquals("B", repo.observeTasks().getValue().getValue().get(0).getName());
    }

    @Test
    public void maintenanceDeleteAndNotFound() {
        FakeMaintenanceRepository repo = new FakeMaintenanceRepository(clock);
        MaintenanceTask a = run((Callback<MaintenanceTask> cb) -> repo.save(task("A", LocalDate.of(2026, 12, 5)), cb));
        assertEquals(AppError.Kind.NOT_FOUND,
                failureOf((Callback<MaintenanceTask> cb) -> repo.markDone(task("Ghost", LocalDate.of(2026, 12, 5)).toBuilder().id("zzz").build(),
                        LocalDate.of(2026, 12, 1), cb)));
        run((Callback<Void> cb) -> repo.delete(a.getId(), cb));
        assertTrue(repo.observeTasks().getValue().getValue().isEmpty());
        assertEquals(AppError.Kind.NOT_FOUND, failureOf((Callback<Void> cb) -> repo.delete(a.getId(), cb)));
    }

    // --- orders by completion time ---

    @Test
    public void completedBetweenUsesCompletedAtWithAnExclusiveEnd() {
        FakeOrderRepository orders = new FakeOrderRepository(clock);
        orders.putOrder(walkIn("in", "2026-12-01T00:00", manila("2026-12-01T00:00")));
        orders.putOrder(walkIn("last", "2026-12-01T23:59", manila("2026-12-01T23:59")));
        orders.putOrder(walkIn("next", "2026-12-02T00:00", manila("2026-12-02T00:00")));
        orders.putOrder(walkIn("before", "2026-11-30T23:59", manila("2026-11-30T23:59")));
        var live = orders.observeCompletedBetween(DEC_1.getStart(), DEC_1.getEnd());
        List<Order> got = live.getValue().getValue();
        assertEquals(2, got.size());
        assertEquals("last", got.get(0).getId());
        assertEquals("in", got.get(1).getId());
    }

    @Test
    public void completedBetweenStaysLiveAndSkipsVoidedOrders() {
        FakeOrderRepository orders = new FakeOrderRepository(clock);
        var live = orders.observeCompletedBetween(DEC_1.getStart(), DEC_1.getEnd());
        assertTrue(live.getValue().getValue().isEmpty());
        Order sale = walkIn("w1", "2026-12-01T10:00", manila("2026-12-01T10:00"));
        orders.putOrder(sale);
        assertEquals(1, live.getValue().getValue().size());
        orders.putOrder(sale.voided(VoidReason.WRONG_ITEM, null, manila("2026-12-01T11:00")));
        assertTrue(live.getValue().getValue().isEmpty());
    }

    @Test
    public void voidedBetweenUsesVoidedAt() {
        FakeOrderRepository orders = new FakeOrderRepository(clock);
        Order soldYesterday = walkIn("w1", "2026-11-30T10:00", manila("2026-11-30T10:00"))
                .voided(VoidReason.WRONG_ITEM, null, manila("2026-12-01T09:00"));
        Order voidedTomorrow = walkIn("w2", "2026-12-01T10:00", manila("2026-12-01T10:00"))
                .voided(VoidReason.WRONG_ITEM, null, manila("2026-12-02T09:00"));
        orders.putOrder(soldYesterday);
        orders.putOrder(voidedTomorrow);
        var live = orders.observeVoidedBetween(DEC_1.getStart(), DEC_1.getEnd());
        assertEquals(1, live.getValue().getValue().size());
        assertEquals("w1", live.getValue().getValue().get(0).getId());
    }

    @Test
    public void ordersWithoutCompletedAtAreHiddenUntilTheBackfillRuns() {
        FakeOrderRepository orders = new FakeOrderRepository(clock);
        orders.putOrder(walkIn("old", "2026-12-01T10:00", null));
        orders.putOrder(walkIn("new", "2026-12-01T11:00", manila("2026-12-01T11:00")));
        var live = orders.observeCompletedBetween(DEC_1.getStart(), DEC_1.getEnd());
        assertEquals(1, live.getValue().getValue().size());

        int updated = run(orders::backfillCompletedAt);
        assertEquals(1, updated);
        assertEquals(manila("2026-12-01T10:00"), orders.getOrder("old").getCompletedAt());
        assertEquals(2, live.getValue().getValue().size());

        assertEquals(0, (int) run(orders::backfillCompletedAt));
    }

    @Test
    public void backfillLeavesOrdersItCannotWorkOut() {
        FakeOrderRepository orders = new FakeOrderRepository(clock);
        Order pending = new Order.Builder().id("p").number(OrderNumber.assigned(2)).channel(Channel.WALK_IN)
                .fulfilment(Fulfilment.PICKUP).status(OrderStatus.COMPLETED).paymentStatus(PaymentStatus.PAID)
                .paymentMethod(PaymentMethod.CASH)
                .lines(List.of(OrderLine.of(LineKind.ADDON, "cap", "Cap", 1, 1_000L)))
                .subtotalCentavos(1_000L).totalCentavos(1_000L).createdAt(NOW).build();
        orders.putOrder(pending);
        // A walk-in falls back to its creation time, so it is filled in.
        assertEquals(1, (int) run(orders::backfillCompletedAt));
        assertEquals(NOW, orders.getOrder("p").getCompletedAt());
    }

    @Test
    public void advancingAStoredOrderToCompletedStampsCompletedAt() {
        FakeOrderRepository orders = new FakeOrderRepository(clock);
        Order app = new Order.Builder().id("a1").number(OrderNumber.assigned(3)).channel(Channel.APP)
                .fulfilment(Fulfilment.PICKUP).status(OrderStatus.READY_FOR_PICKUP)
                .paymentStatus(PaymentStatus.UNPAID).paymentMethod(PaymentMethod.CASH)
                .lines(List.of(OrderLine.of(LineKind.ADDON, "cap", "Cap", 1, 1_000L)))
                .subtotalCentavos(1_000L).totalCentavos(1_000L).createdAt(NOW).buyerUid("b1")
                .customer("c1", "Ana").build();
        orders.putOrder(app);
        orders.advance("a1", OrderStatus.COMPLETED, PaymentStatus.PAID);
        assertEquals(NOW, orders.getOrder("a1").getCompletedAt());
        assertNull(app.getCompletedAt());
    }

    // --- stock-ins ---

    @Test
    public void stockInsBetweenReturnsOnlyStockInsInTheRange() {
        FakeInventoryRepository inventory = new FakeInventoryRepository();
        inventory.putItem(InventoryItem.of("caps", "Caps", QuantityUnit.PIECES, Quantity.ZERO,
                Quantity.ofUnits(10), null));
        var live = inventory.observeStockInsBetween(DEC_1.getStart(), DEC_1.getEnd());
        assertTrue(live.getValue().getValue().isEmpty());

        run((Callback<Void> cb) -> inventory.record(StockMovement.stockIn("caps", Quantity.ofUnits(50), 25_000L,
                manila("2026-12-01T09:00"), "Supplier"), cb));
        run((Callback<Void> cb) -> inventory.record(StockMovement.stockIn("caps", Quantity.ofUnits(5), null,
                manila("2026-12-01T10:00"), ""), cb));
        run((Callback<Void> cb) -> inventory.record(StockMovement.stockIn("caps", Quantity.ofUnits(5), 100L,
                manila("2026-12-02T00:00"), ""), cb));
        run((Callback<Void> cb) -> inventory.record(StockMovement.adjust("caps", Quantity.ofUnits(-1), AdjustReason.DAMAGED, "",
                manila("2026-12-01T12:00")), cb));

        List<StockMovement> got = live.getValue().getValue();
        assertEquals(2, got.size());
        assertEquals(manila("2026-12-01T10:00"), got.get(0).getAt());
        assertEquals(Long.valueOf(25_000L), got.get(1).getCostCentavos());
    }

    // --- credit payments ---

    @Test
    public void creditPaymentsBetweenReturnsPaymentsInTheRangeOnly() {
        FakeCustomerRepository customers = new FakeCustomerRepository(clock);
        var live = customers.observeCreditPaymentsBetween(DEC_1.getStart(), DEC_1.getEnd());
        assertTrue(live.getValue().getValue().isEmpty());

        customers.recordCreditEntry(CreditEntry.payment("c1", 10_000L, PaymentMethod.CASH, null, null,
                manila("2026-12-01T09:00")).withId("p1"));
        customers.recordCreditEntry(CreditEntry.payment("c2", 5_000L, PaymentMethod.CASH, null, null,
                manila("2026-12-01T15:00")).withId("p2"));
        customers.recordCreditEntry(CreditEntry.payment("c1", 7_000L, PaymentMethod.CASH, null, null,
                manila("2026-12-02T00:00")).withId("p3"));
        customers.recordCreditEntry(CreditEntry.charge("c1", 9_000L, null, manila("2026-12-01T10:00"))
                .withId("ch1"));

        List<CreditEntry> got = live.getValue().getValue();
        assertEquals(2, got.size());
        assertEquals("p2", got.get(0).getId());
        assertEquals("p1", got.get(1).getId());
    }
}
