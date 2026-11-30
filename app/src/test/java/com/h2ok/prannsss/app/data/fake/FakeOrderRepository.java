package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.SaleReversal;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;
import com.h2ok.prannsss.app.domain.model.VoidReason;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory {@link OrderRepository}. App orders: {@link #placeOrder} assigns the next {@code WR-}
 * number at once (and fails with NETWORK while offline), {@link #cancelOrder} cancels PENDING orders
 * only, {@link #observeMyOrders} lists a buyer's orders newest first, and {@link #advance} moves an
 * order through the owner's statuses for test setup. Assigns {@code WR-0001}, {@code WR-0002}... in order, or keeps
 * the pending {@code OFF-} number while {@link #setOffline(boolean) offline}. Optionally applies the
 * stock and customer effects to a linked {@link FakeInventoryRepository} and
 * {@link FakeCustomerRepository}. The clock decides what "today" is.
 */
public class FakeOrderRepository implements OrderRepository {

    private final Clock clock;
    private final SaleReversal reversal = new SaleReversal();
    private final Map<String, Order> orders = new LinkedHashMap<>();
    private final List<StockMovement> movements = new ArrayList<>();
    private final List<CreditEntry> creditEntries = new ArrayList<>();
    private final Map<String, MutableLiveData<Result<Order>>> singleLive = new HashMap<>();
    private final Map<ZoneId, MutableLiveData<Result<List<Order>>>> todayLive = new HashMap<>();
    private final Map<String, MutableLiveData<Result<List<Order>>>> myOrdersLive = new HashMap<>();
    private FakeInventoryRepository inventory;
    private FakeCustomerRepository customers;
    private AppError failure;
    private boolean offline;
    private int nextNumber = 1;
    private int idCounter;

    /** Creates an empty fake that uses the system clock. */
    public FakeOrderRepository() {
        this(Clock.systemDefaultZone());
    }

    /**
     * Creates an empty fake.
     *
     * @param clock decides what "today" is
     */
    public FakeOrderRepository(@NonNull Clock clock) {
        this.clock = clock;
    }

    /** Links fakes so sales and voids also change stock and customers; either may be null. */
    public void link(@Nullable FakeInventoryRepository inventoryRepository,
            @Nullable FakeCustomerRepository customerRepository) {
        this.inventory = inventoryRepository;
        this.customers = customerRepository;
    }

    /** Makes every write fail with the error; null clears. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    /** While offline, new sales keep their pending number and {@link #assignPendingNumbers} fails. */
    public void setOffline(boolean value) {
        this.offline = value;
    }

    /** Returns every stock movement saved so far (sales and void reversals), oldest first. */
    @NonNull
    public List<StockMovement> getSavedMovements() {
        return List.copyOf(movements);
    }

    /** Returns every credit entry saved so far, oldest first. */
    @NonNull
    public List<CreditEntry> getSavedCreditEntries() {
        return List.copyOf(creditEntries);
    }

    /** Returns the stored order, or null. */
    @Nullable
    public Order getOrder(@NonNull String id) {
        return orders.get(id);
    }

    /** Puts an order directly (keeping its id and number), for test setup. */
    public void putOrder(@NonNull Order order) {
        orders.put(order.getId(), order);
        publish();
    }

    /**
     * Moves a stored order to another status, as the owner would in Stage 5: the status changes and a
     * history entry is added. For test setup; it does not check the status flow.
     *
     * @param id the order id
     * @param status the new status (not CANCELLED, use {@link #cancelOrder})
     * @param paymentStatus the payment status to set, or null to keep it
     */
    public void advance(@NonNull String id, @NonNull OrderStatus status, @Nullable PaymentStatus paymentStatus) {
        Order stored = orders.get(id);
        if (stored == null) {
            throw new IllegalArgumentException("No order " + id);
        }
        List<StatusChange> history = new ArrayList<>(stored.getStatusHistory());
        history.add(new StatusChange(status, clock.instant()));
        Order.Builder b = stored.toBuilder().status(status).statusHistory(history);
        if (paymentStatus != null) {
            b.paymentStatus(paymentStatus);
        }
        orders.put(id, b.build());
        publish();
    }

    @Override
    public void placeOrder(@NonNull Order order, @NonNull Callback<Order> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        if (offline) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NETWORK, "Ordering needs a connection")));
            return;
        }
        if (!NEW_ID.equals(order.getId()) || order.getChannel() != Channel.APP
                || order.getStatus() != OrderStatus.PENDING || !order.isNumberPending()) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                    "A new app order must be NEW, APP, PENDING and have a pending number")));
            return;
        }
        Order saved = order.withNumber(OrderNumber.assigned(nextNumber++)).withId("order" + (++idCounter));
        orders.put(saved.getId(), saved);
        publish();
        callback.onResult(Result.success(saved));
    }

    @Override
    public void cancelOrder(@NonNull Order order, @NonNull Callback<Void> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        Order stored = orders.get(order.getId());
        if (stored == null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No order " + order.getId())));
            return;
        }
        try {
            orders.put(stored.getId(), stored.cancelled(clock.instant()));
        } catch (IllegalStateException e) {
            callback.onResult(Result.failure(new AppError(AppError.Kind.INVALID_INPUT, e.getMessage(), e)));
            return;
        }
        publish();
        callback.onResult(Result.success(null));
    }

    @NonNull
    @Override
    public LiveData<Result<List<Order>>> observeMyOrders(@NonNull String buyerUid) {
        MutableLiveData<Result<List<Order>>> live = myOrdersLive.computeIfAbsent(buyerUid,
                k -> new MutableLiveData<>());
        publish();
        return live;
    }

    @Override
    public void recordSale(@NonNull Order order, @NonNull List<StockMovement> stockMovements,
            @Nullable CreditEntry creditEntry, @NonNull Callback<Order> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        String problem = checkSale(order, stockMovements, creditEntry);
        if (problem != null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT, problem)));
            return;
        }
        OrderNumber number = offline || !order.getNumber().isPending()
                ? order.getNumber() : OrderNumber.assigned(nextNumber++);
        Order saved = order.withNumber(number).withId("order" + (++idCounter));
        orders.put(saved.getId(), saved);
        movements.addAll(stockMovements);
        if (inventory != null) {
            stockMovements.forEach(inventory::applyOrderMovement);
        }
        long balanceDelta = 0L;
        if (creditEntry != null) {
            CreditEntry entry = creditEntry.withOrderId(saved.getId()).withId("credit" + (++idCounter));
            creditEntries.add(entry);
            balanceDelta = entry.getAmountCentavos();
        }
        if (customers != null && saved.getCustomerId() != null) {
            customers.applySale(saved.getCustomerId(), balanceDelta, saved.getTotalCentavos(), 1);
        }
        publish();
        callback.onResult(Result.success(saved));
    }

    @Override
    public void voidSale(@NonNull Order order, @NonNull VoidReason reason, @Nullable String note,
            @NonNull Callback<Void> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        Order stored = orders.get(order.getId());
        if (stored == null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No order " + order.getId())));
            return;
        }
        SaleReversal.Reversal result;
        try {
            result = reversal.reverse(stored, reason, note, clock.instant());
        } catch (IllegalStateException | IllegalArgumentException e) {
            callback.onResult(Result.failure(new AppError(AppError.Kind.INVALID_INPUT, e.getMessage(), e)));
            return;
        }
        orders.put(stored.getId(), result.getVoidedOrder());
        movements.addAll(result.getStockMovements());
        if (inventory != null) {
            result.getStockMovements().forEach(inventory::applyOrderMovement);
        }
        long balanceDelta = 0L;
        if (result.getCreditEntry() != null) {
            CreditEntry entry = result.getCreditEntry().withId("credit" + (++idCounter));
            creditEntries.add(entry);
            balanceDelta = entry.getAmountCentavos();
        }
        if (customers != null && stored.getCustomerId() != null) {
            customers.applySale(stored.getCustomerId(), balanceDelta, -stored.getTotalCentavos(), -1);
        }
        publish();
        callback.onResult(Result.success(null));
    }

    @NonNull
    @Override
    public LiveData<Result<List<Order>>> observeTodaySales(@NonNull ZoneId zone) {
        MutableLiveData<Result<List<Order>>> live = todayLive.computeIfAbsent(zone, k -> new MutableLiveData<>());
        publish();
        return live;
    }

    @NonNull
    @Override
    public LiveData<Result<Order>> observeOrder(@NonNull String id) {
        MutableLiveData<Result<Order>> live = singleLive.computeIfAbsent(id, k -> new MutableLiveData<>());
        publish();
        return live;
    }

    @Override
    public void assignPendingNumbers(@NonNull Callback<Integer> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        if (offline) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NETWORK, "Offline")));
            return;
        }
        List<Order> pending = new ArrayList<>();
        for (Order o : orders.values()) {
            if (o.isNumberPending()) {
                pending.add(o);
            }
        }
        pending.sort(Comparator.comparing(Order::getCreatedAt));
        for (Order o : pending) {
            orders.put(o.getId(), o.withNumber(OrderNumber.assigned(nextNumber++)));
        }
        publish();
        callback.onResult(Result.success(pending.size()));
    }

    private static String checkSale(Order order, List<StockMovement> stockMovements, CreditEntry creditEntry) {
        if (!NEW_ID.equals(order.getId())) {
            return "A new sale must have id " + NEW_ID;
        }
        if (order.getStatus() != OrderStatus.COMPLETED) {
            return "A counter sale must be COMPLETED";
        }
        for (StockMovement m : stockMovements) {
            if (m.getType() != StockMovementType.SALE) {
                return "Only SALE movements can be recorded with a sale";
            }
        }
        boolean onCredit = order.getPaymentStatus() == PaymentStatus.ON_CREDIT;
        if (onCredit != (creditEntry != null)) {
            return "An utang sale needs a credit entry and no other sale may have one";
        }
        if (creditEntry != null && !creditEntry.getCustomerId().equals(order.getCustomerId())) {
            return "The credit entry must be for the order's customer";
        }
        return null;
    }

    private void publish() {
        for (Map.Entry<ZoneId, MutableLiveData<Result<List<Order>>>> e : todayLive.entrySet()) {
            LocalDate today = LocalDate.now(clock.withZone(e.getKey()));
            List<Order> list = new ArrayList<>();
            for (Order o : orders.values()) {
                if (o.getCreatedAt().atZone(e.getKey()).toLocalDate().equals(today)) {
                    list.add(o);
                }
            }
            list.sort(Comparator.comparing(Order::getCreatedAt).reversed());
            e.getValue().setValue(Result.success(List.copyOf(list)));
        }
        for (Map.Entry<String, MutableLiveData<Result<List<Order>>>> e : myOrdersLive.entrySet()) {
            List<Order> list = new ArrayList<>();
            for (Order o : orders.values()) {
                if (e.getKey().equals(o.getBuyerUid())) {
                    list.add(o);
                }
            }
            list.sort(Comparator.comparing(Order::getCreatedAt).reversed());
            e.getValue().setValue(Result.success(List.copyOf(list)));
        }
        for (Map.Entry<String, MutableLiveData<Result<Order>>> e : singleLive.entrySet()) {
            Order o = orders.get(e.getKey());
            e.getValue().setValue(o == null
                    ? Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No order " + e.getKey()))
                    : Result.success(o));
        }
    }
}
