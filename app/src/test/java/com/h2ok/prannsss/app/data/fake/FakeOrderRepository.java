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
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.order.CompletionResult;
import com.h2ok.prannsss.app.domain.order.NoticeTexts;
import com.h2ok.prannsss.app.domain.order.OrderTransitions;
import com.h2ok.prannsss.app.domain.order.StatusNotice;
import com.h2ok.prannsss.app.domain.report.CompletedAtBackfill;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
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
 *
 * <p>Order handling (Stage 5): {@link #observeQueue}, {@link #advance(Order, OrderStatus, String,
 * Callback)}, {@link #decline}, {@link #complete} and {@link #setRiderNote} follow the real contract
 * (stale status gives INVALID_INPUT). After each buyer-visible change a notification is added to the
 * {@link #linkNotifications linked} {@link FakeNotificationRepository}, if any.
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
    private final MutableLiveData<Result<List<Order>>> queueLive = new MutableLiveData<>();
    private final List<RangeLive> completedLive = new ArrayList<>();
    private final List<RangeLive> voidedLive = new ArrayList<>();
    private final List<ContainerEntry> containerEntries = new ArrayList<>();
    private NoticeTexts texts = new PlainNoticeTexts();
    private FakeNotificationRepository notifications;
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
        if (customerRepository != null) {
            customerRepository.linkOrders(() -> List.copyOf(orders.values()));
        }
    }

    /**
     * Links the fake inbox so buyer-visible status changes add a notification, as the real batched
     * writes do.
     *
     * @param repository the inbox, or null to stop notifying
     */
    public void linkNotifications(@Nullable FakeNotificationRepository repository) {
        this.notifications = repository;
    }

    /** Replaces the words used for notifications (plain English by default). */
    public void setNoticeTexts(@NonNull NoticeTexts value) {
        this.texts = value;
    }

    /** Returns every container ledger entry saved so far (lends at completion, returns at void). */
    @NonNull
    public List<ContainerEntry> getSavedContainerEntries() {
        return List.copyOf(containerEntries);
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
        if (status == OrderStatus.COMPLETED) {
            b.completedAt(clock.instant());
        }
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
    public void createScheduledOrder(@NonNull Order order, @Nullable StatusNotice notice,
            @NonNull Callback<Boolean> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        if (offline) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NETWORK, "Booking needs a connection")));
            return;
        }
        if (order.getChannel() != Channel.SCHEDULE || order.getStatus() != OrderStatus.PENDING
                || !order.isNumberPending()) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                    "A scheduled order must be SCHEDULE, PENDING and have a pending number")));
            return;
        }
        if (orders.containsKey(order.getId())) {
            callback.onResult(Result.success(false));
            return;
        }
        OrderNumber number = OrderNumber.assigned(nextNumber++);
        Order saved = order.withNumber(number);
        orders.put(saved.getId(), saved);
        if (notifications != null && notice != null) {
            notifications.add(saved.getBuyerUid(),
                    notice.withOrderNumber(number.getValue()).toNotification(texts, clock.instant()));
        }
        publish();
        callback.onResult(Result.success(true));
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
        recordSale(order, stockMovements, creditEntry, null, callback);
    }

    @Override
    public void recordSale(@NonNull Order order, @NonNull List<StockMovement> stockMovements,
            @Nullable CreditEntry creditEntry, @Nullable ContainerEntry lend, @NonNull Callback<Order> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        String problem = checkSale(order, stockMovements, creditEntry, lend);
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
            if (customers != null) {
                customers.recordCreditEntry(entry);
            }
        }
        if (lend != null) {
            saveContainerEntry(lend.withOrderId(saved.getId()));
        }
        if (customers != null && saved.getCustomerId() != null) {
            customers.applySale(saved.getCustomerId(), balanceDelta, saved.getTotalCentavos(), 1);
        }
        publish();
        callback.onResult(Result.success(saved));
    }

    private void saveContainerEntry(ContainerEntry entry) {
        ContainerEntry saved = entry.withId("container" + (++idCounter));
        containerEntries.add(saved);
        if (customers != null) {
            customers.recordContainerEntry(saved);
        }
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
            if (customers != null) {
                customers.recordCreditEntry(entry);
            }
        }
        if (result.getContainerEntry() != null) {
            saveContainerEntry(result.getContainerEntry());
        }
        if (customers != null && stored.getCustomerId() != null) {
            customers.applySale(stored.getCustomerId(), balanceDelta, -stored.getTotalCentavos(), -1);
        }
        notifyBuyer(result.getVoidedOrder());
        publish();
        callback.onResult(Result.success(null));
    }

    @NonNull
    @Override
    public LiveData<Result<List<Order>>> observeQueue() {
        publish();
        return queueLive;
    }

    @Override
    public void advance(@NonNull Order current, @NonNull OrderStatus next, @Nullable String riderNote,
            @NonNull Callback<Order> callback) {
        Order stored = storedFor(current, callback);
        if (stored == null) {
            return;
        }
        try {
            Order moved = stored.advanced(next, clock.instant());
            if (riderNote != null && next == OrderStatus.OUT_FOR_DELIVERY) {
                moved = moved.toBuilder().riderNote(riderNote).build();
            }
            save(moved, callback);
        } catch (IllegalStateException | IllegalArgumentException e) {
            callback.onResult(Result.failure(new AppError(AppError.Kind.INVALID_INPUT, e.getMessage(), e)));
        }
    }

    @Override
    public void decline(@NonNull Order current, @NonNull DeclineReason reason, @Nullable String note,
            @NonNull Callback<Order> callback) {
        Order stored = storedFor(current, callback);
        if (stored == null) {
            return;
        }
        try {
            save(stored.declined(reason, note, clock.instant()), callback);
        } catch (IllegalStateException | IllegalArgumentException e) {
            callback.onResult(Result.failure(new AppError(AppError.Kind.INVALID_INPUT, e.getMessage(), e)));
        }
    }

    @Override
    public void complete(@NonNull CompletionResult result, @NonNull Callback<Order> callback) {
        Order stored = lookup(result.getOrder().getId(), callback);
        if (stored == null) {
            return;
        }
        if (!OrderTransitions.canMove(stored, Role.OWNER,
                OrderStatus.COMPLETED)) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                    "The order cannot be completed from " + stored.getStatus())));
            return;
        }
        movements.addAll(result.getStockMovements());
        if (inventory != null) {
            result.getStockMovements().forEach(inventory::applyOrderMovement);
        }
        if (result.getCreditEntry() != null) {
            CreditEntry entry = result.getCreditEntry().withId("credit" + (++idCounter));
            creditEntries.add(entry);
            if (customers != null) {
                customers.recordCreditEntry(entry);
            }
        }
        if (result.getContainerEntry() != null) {
            saveContainerEntry(result.getContainerEntry());
        }
        if (customers != null && result.getOrder().getCustomerId() != null) {
            customers.applySale(result.getOrder().getCustomerId(), result.getBalanceDeltaCentavos(),
                    result.getSpentDeltaCentavos(), result.getOrderCountDelta());
        }
        save(result.getOrder(), callback);
    }

    @Override
    public void setRiderNote(@NonNull Order order, @NonNull String note, @NonNull Callback<Void> callback) {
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
            orders.put(stored.getId(), stored.withRiderNote(note));
        } catch (IllegalStateException | IllegalArgumentException e) {
            callback.onResult(Result.failure(new AppError(AppError.Kind.INVALID_INPUT, e.getMessage(), e)));
            return;
        }
        publish();
        callback.onResult(Result.success(null));
    }

    /** Returns the stored order if it exists and still has the status the caller saw, else answers. */
    private Order storedFor(Order current, Callback<Order> callback) {
        Order stored = lookup(current.getId(), callback);
        if (stored == null) {
            return null;
        }
        if (stored.getStatus() != current.getStatus()) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                    "The order is now " + stored.getStatus() + ", not " + current.getStatus())));
            return null;
        }
        return stored;
    }

    private Order lookup(String id, Callback<Order> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return null;
        }
        Order stored = orders.get(id);
        if (stored == null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No order " + id)));
        }
        return stored;
    }

    private void save(Order saved, Callback<Order> callback) {
        orders.put(saved.getId(), saved);
        notifyBuyer(saved);
        publish();
        callback.onResult(Result.success(saved));
    }

    private void notifyBuyer(Order saved) {
        StatusNotice notice = StatusNotice.of(saved);
        if (notifications != null && notice != null && saved.getBuyerUid() != null) {
            notifications.add(saved.getBuyerUid(), notice.toNotification(texts, clock.instant()));
        }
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

    private static String checkSale(Order order, List<StockMovement> stockMovements, CreditEntry creditEntry,
            ContainerEntry lend) {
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
        if (lend != null && (!lend.getCustomerId().equals(order.getCustomerId())
                || lend.getQty() != order.getBorrowedGallons()
                || lend.getDepositCentavos() != order.getDepositCentavos())) {
            return "The lend entry must match the order's customer, gallons and deposit";
        }
        if (lend == null && order.getBorrowedGallons() > 0) {
            return "An order with borrowed gallons needs a lend entry";
        }
        return null;
    }

    /** A live list of orders for a time range. */
    private static final class RangeLive {
        private final Instant start;
        private final Instant end;
        private final MutableLiveData<Result<List<Order>>> live = new MutableLiveData<>();

        RangeLive(Instant start, Instant end) {
            this.start = start;
            this.end = end;
        }
    }

    @NonNull
    @Override
    public LiveData<Result<List<Order>>> observeCompletedBetween(@NonNull Instant start, @NonNull Instant end) {
        RangeLive range = new RangeLive(start, end);
        completedLive.add(range);
        publishRanges();
        return range.live;
    }

    @NonNull
    @Override
    public LiveData<Result<List<Order>>> observeVoidedBetween(@NonNull Instant start, @NonNull Instant end) {
        RangeLive range = new RangeLive(start, end);
        voidedLive.add(range);
        publishRanges();
        return range.live;
    }

    /**
     * Sets {@code completedAt} on COMPLETED and VOIDED orders that lack it, as the real backfill does
     * ({@code CompletedAtBackfill}); orders whose time cannot be worked out are left alone.
     */
    @Override
    public void backfillCompletedAt(@NonNull Callback<Integer> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        int updated = 0;
        for (Map.Entry<String, Order> e : orders.entrySet()) {
            if (CompletedAtBackfill.needsBackfill(e.getValue())) {
                e.setValue(CompletedAtBackfill.apply(e.getValue()));
                updated++;
            }
        }
        publish();
        callback.onResult(Result.success(updated));
    }

    private void publishRanges() {
        for (RangeLive r : completedLive) {
            List<Order> list = new ArrayList<>();
            for (Order o : orders.values()) {
                Instant at = o.getCompletedAt();
                if (o.getStatus() == OrderStatus.COMPLETED && at != null && !at.isBefore(r.start)
                        && at.isBefore(r.end)) {
                    list.add(o);
                }
            }
            list.sort(Comparator.comparing(Order::getCompletedAt).reversed());
            r.live.setValue(Result.success(List.copyOf(list)));
        }
        for (RangeLive r : voidedLive) {
            List<Order> list = new ArrayList<>();
            for (Order o : orders.values()) {
                Instant at = o.getVoidedAt();
                if (o.getStatus() == OrderStatus.VOIDED && at != null && !at.isBefore(r.start)
                        && at.isBefore(r.end)) {
                    list.add(o);
                }
            }
            list.sort(Comparator.comparing(Order::getVoidedAt).reversed());
            r.live.setValue(Result.success(List.copyOf(list)));
        }
    }

    private void publish() {
        publishRanges();
        if (customers != null) {
            customers.ordersChanged();
        }
        Instant oldest = clock.instant().minus(Duration.ofDays(QUEUE_WINDOW_DAYS));
        List<Order> queue = new ArrayList<>();
        for (Order o : orders.values()) {
            if (o.getChannel().isBuyerOrder() && !o.getCreatedAt().isBefore(oldest)) {
                queue.add(o);
            }
        }
        queue.sort(Comparator.comparing(Order::getCreatedAt).reversed());
        queueLive.setValue(Result.success(List.copyOf(queue)));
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
