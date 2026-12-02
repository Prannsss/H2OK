package com.h2ok.prannsss.app.ui.owner.reports;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeExpenseRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.report.ReportRange;
import com.h2ok.prannsss.app.ui.owner.dashboard.MutableClock;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Orders, expenses, stock-ins, payments and fake repositories for the Reports tests and previews. */
public final class ReportsFixtures {

    /** 28 December 2026, 10:00 in Manila. */
    public static final Instant NOW = manila("2026-12-28T10:00");

    /** Name of a product with a comma, to test CSV quoting. */
    public static final String COMMA_PRODUCT = "Round 5 gal, Purified";

    private static final long REFILL_PRICE = 2_500L;
    private static final long CAP_PRICE = 1_000L;
    private static final long DELIVERY_FEE = 2_000L;

    private ReportsFixtures() {
    }

    /** A Manila wall-clock time such as {@code 2026-12-01T09:30} as an instant. */
    public static Instant manila(String localDateTime) {
        return LocalDateTime.parse(localDateTime).atZone(ReportRange.ZONE).toInstant();
    }

    /** A clock fixed at {@link #NOW}. */
    public static MutableClock clock() {
        return new MutableClock(NOW);
    }

    /** A refill line of the comma product. */
    public static OrderLine refill(int qty) {
        return OrderLine.of(LineKind.REFILL, "round5_purified", COMMA_PRODUCT, qty, REFILL_PRICE);
    }

    /** A cap add-on line. */
    public static OrderLine cap(int qty) {
        return OrderLine.of(LineKind.ADDON, "cap", "Cap", qty, CAP_PRICE);
    }

    /** A completed order paid with a method, completed at a Manila time. */
    public static Order sale(String id, String at, Channel channel, Fulfilment fulfilment, PaymentMethod method,
            OrderLine... lines) {
        Instant time = manila(at);
        long subtotal = 0L;
        for (OrderLine line : lines) {
            subtotal += line.getLineTotalCentavos();
        }
        long fee = fulfilment == Fulfilment.DELIVERY ? DELIVERY_FEE : 0L;
        PaymentStatus payment = method == PaymentMethod.UTANG ? PaymentStatus.ON_CREDIT : PaymentStatus.PAID;
        Order.Builder b = new Order.Builder().id(id)
                .number(OrderNumber.assigned(Math.abs(id.hashCode() % 9000) + 1)).channel(channel)
                .fulfilment(fulfilment).status(OrderStatus.COMPLETED).paymentStatus(payment)
                .paymentMethod(method).lines(List.of(lines)).subtotalCentavos(subtotal)
                .deliveryFeeCentavos(fee).totalCentavos(subtotal + fee).createdAt(time).completedAt(time)
                .statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, time)));
        if (method.isDemo()) {
            b.paymentRef("DEMO-1234");
        }
        if (channel != Channel.WALK_IN) {
            b.buyerUid("buyer1").customer("c1", "Ana Reyes");
            if (fulfilment != Fulfilment.PICKUP) {
                b.deliveryAddress(Address.builder().id("a1").line("12 Rizal St").barangay("San Jose")
                        .city("Antipolo").landmark("Blue gate").isDefault(true).build());
                b.slot(time.minusSeconds(7_200L), time.plusSeconds(3_600L));
            }
        } else if (method == PaymentMethod.UTANG) {
            b.customer("c1", "Ana Reyes");
        }
        return b.build();
    }

    /** A walk-in cash sale of refills. */
    public static Order walkIn(String id, String at, int refills) {
        return sale(id, at, Channel.WALK_IN, Fulfilment.PICKUP, PaymentMethod.CASH, refill(refills));
    }

    /** Voids a completed order at a Manila time. */
    public static Order voidedAt(Order completed, String at) {
        return completed.voided(VoidReason.WRONG_ITEM, null, manila(at));
    }

    /** An expense on a date. */
    public static Expense expense(String id, String date, ExpenseCategory category, long centavos, String note) {
        Instant created = manila(date + "T09:00");
        return new Expense.Builder().id(id).date(LocalDate.parse(date)).category(category).amountCentavos(centavos)
                .note(note).createdAt(created).updatedAt(created).build();
    }

    /** A stock-in with a cost. */
    public static StockMovement stockIn(String id, String at, long costCentavos) {
        return StockMovement.stockIn("caps", Quantity.ofUnits(100), costCentavos, manila(at), "").withId(id);
    }

    /** A utang payment of pesos. */
    public static CreditEntry payment(String id, long pesos, PaymentMethod method, String at) {
        return CreditEntry.payment("c1", pesos * 100L, method, method.isDemo() ? "DEMO-1" : null, null, manila(at))
                .withId(id);
    }

    /** A busy December: sales every day, demo payments, one void, expenses, stock-ins and utang payments. */
    public static List<Order> busyMonthOrders() {
        List<Order> list = new ArrayList<>();
        for (int day = 1; day <= 27; day++) {
            String d = String.format("2026-12-%02d", day);
            list.add(sale("w" + day + "a", d + "T08:15", Channel.WALK_IN, Fulfilment.PICKUP, PaymentMethod.CASH,
                    refill(2 + day % 4)));
            list.add(sale("w" + day + "b", d + "T15:40", Channel.WALK_IN, Fulfilment.PICKUP, PaymentMethod.CASH,
                    refill(3), cap(1)));
            if (day % 3 == 0) {
                list.add(sale("g" + day, d + "T11:20", Channel.WALK_IN, Fulfilment.PICKUP, PaymentMethod.GCASH,
                        refill(4)));
            }
            if (day % 5 == 0) {
                list.add(sale("m" + day, d + "T12:05", Channel.WALK_IN, Fulfilment.PICKUP, PaymentMethod.MAYA,
                        refill(2)));
            }
            if (day % 7 == 0) {
                list.add(sale("u" + day, d + "T13:30", Channel.WALK_IN, Fulfilment.PICKUP, PaymentMethod.UTANG,
                        refill(5)));
            }
            if (day % 4 == 0) {
                list.add(sale("a" + day, d + "T16:10", Channel.APP, Fulfilment.DELIVERY, PaymentMethod.CASH,
                        refill(3)));
            }
        }
        Order wrong = sale("void1", "2026-12-12T09:10", Channel.WALK_IN, Fulfilment.PICKUP, PaymentMethod.CASH,
                refill(2));
        list.add(voidedAt(wrong, "2026-12-12T09:25"));
        return list;
    }

    /** The expenses of the busy December. */
    public static List<Expense> busyMonthExpenses() {
        return List.of(
                expense("e1", "2026-12-05", ExpenseCategory.ELECTRICITY, 320_000L, null),
                expense("e2", "2026-12-01", ExpenseCategory.RENT, 500_000L, null),
                expense("e3", "2026-12-15", ExpenseCategory.SALARIES, 600_000L, null),
                expense("e4", "2026-12-18", ExpenseCategory.FUEL_DELIVERY, 120_000L, "Tricycle fuel"),
                expense("e5", "2026-12-20", ExpenseCategory.OTHER, 45_000L, "Signboard"));
    }

    /** Two stock-ins with a cost, shown as automatic Stock purchases. */
    public static List<StockMovement> busyMonthStockIns() {
        return List.of(stockIn("s1", "2026-12-03T09:00", 450_000L), stockIn("s2", "2026-12-15T09:00", 380_000L));
    }

    /** Three utang payments, one of them demo GCash. */
    public static List<CreditEntry> busyMonthPayments() {
        return List.of(payment("p1", 500, PaymentMethod.CASH, "2026-12-08T10:00"),
                payment("p2", 300, PaymentMethod.GCASH, "2026-12-14T10:00"),
                payment("p3", 250, PaymentMethod.CASH, "2026-12-22T10:00"));
    }

    /** Repositories to hand to a view model. */
    public static final class Sources {
        /** The orders. */
        public final OrdersSource orders;
        /** The expenses. */
        public final FakeExpenseRepository expenses;
        /** The stock-ins. */
        public final StockInSource inventory;
        /** The utang payments. */
        public final PaymentSource customers;

        /** Creates empty repositories on a clock. */
        public Sources(java.time.Clock clock) {
            orders = new OrdersSource(clock);
            expenses = new FakeExpenseRepository(clock);
            inventory = new StockInSource();
            customers = new PaymentSource(clock);
        }

        /** Fills the busy December. */
        public Sources withBusyMonth() {
            for (Order order : busyMonthOrders()) {
                orders.putOrder(order);
            }
            for (Expense e : busyMonthExpenses()) {
                expenses.putExpense(e);
            }
            inventory.stockIns.addAll(busyMonthStockIns());
            customers.payments.addAll(busyMonthPayments());
            return this;
        }
    }

    /** Orders that can fail or never answer. */
    public static class OrdersSource extends FakeOrderRepository {
        /** When true the completed-orders source fails. */
        public boolean failCompleted;
        /** When true the completed-orders source never answers (stays loading). */
        public boolean hangCompleted;

        /** Creates the source. */
        public OrdersSource(java.time.Clock clock) {
            super(clock);
        }

        @NonNull
        @Override
        public LiveData<Result<List<Order>>> observeCompletedBetween(@NonNull Instant start, @NonNull Instant end) {
            if (failCompleted) {
                return new MutableLiveData<>(Result.failure(AppError.of(AppError.Kind.NETWORK, "offline")));
            }
            if (hangCompleted) {
                return new MutableLiveData<>();
            }
            return super.observeCompletedBetween(start, end);
        }
    }

    /** Stock-ins held in a list, filtered by range, that can fail. */
    public static class StockInSource extends FakeInventoryRepository {
        /** The stock-ins. */
        public final List<StockMovement> stockIns = new ArrayList<>();
        /** When true the source fails. */
        public boolean fail;

        @NonNull
        @Override
        public LiveData<Result<List<StockMovement>>> observeStockInsBetween(@NonNull Instant start,
                @NonNull Instant end) {
            if (fail) {
                return new MutableLiveData<>(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "broken")));
            }
            List<StockMovement> inRange = new ArrayList<>();
            for (StockMovement m : stockIns) {
                if (!m.getAt().isBefore(start) && m.getAt().isBefore(end)) {
                    inRange.add(m);
                }
            }
            return new MutableLiveData<>(Result.success(List.copyOf(inRange)));
        }
    }

    /** Utang payments held in a list, filtered by range, that can fail. */
    public static class PaymentSource extends FakeCustomerRepository {
        /** The payments. */
        public final List<CreditEntry> payments = new ArrayList<>();
        /** When true the source fails. */
        public boolean fail;

        /** Creates the source. */
        public PaymentSource(java.time.Clock clock) {
            super(clock);
        }

        @NonNull
        @Override
        public LiveData<Result<List<CreditEntry>>> observeCreditPaymentsBetween(@NonNull Instant start,
                @NonNull Instant end) {
            if (fail) {
                return new MutableLiveData<>(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "broken")));
            }
            List<CreditEntry> inRange = new ArrayList<>();
            for (CreditEntry e : payments) {
                if (!e.getAt().isBefore(start) && e.getAt().isBefore(end)) {
                    inRange.add(e);
                }
            }
            return new MutableLiveData<>(Result.success(List.copyOf(inRange)));
        }
    }
}
