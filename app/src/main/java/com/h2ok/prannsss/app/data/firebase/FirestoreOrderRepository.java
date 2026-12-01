package com.h2ok.prannsss.app.data.firebase;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.AggregateSource;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.WriteBatch;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.SaleReversal;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.ContainerEntryType;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.order.CompletionResult;
import com.h2ok.prannsss.app.domain.order.StatusNotice;
import com.h2ok.prannsss.app.domain.report.CompletedAtBackfill;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import javax.inject.Inject;

/**
 * Firestore-backed {@link OrderRepository}.
 *
 * <h2>Writes</h2>
 * A sale and a void are each <b>one {@link WriteBatch}</b>, so the order, its stock movements, the
 * inventory increments, the credit ledger entry and the customer totals are applied together or
 * not at all (spec 9.3). Balances and stock use {@code FieldValue.increment}.
 *
 * <h2>Offline acknowledgement</h2>
 * {@code commit()} does not complete offline until the server is reached, so the callback is
 * delivered by {@link LocalWriteAck}: immediately after {@code commit()} when the device is
 * offline (the batch is already in the local cache and queued for upload), and from the server
 * result when online (with a short timeout for a connection that dropped without notice).
 *
 * <h2>Order numbers</h2>
 * {@code station/counters.nextOrderNumber} is the number the next sale takes. When online, a
 * transaction reads it, uses it for the order and stores it plus one, so numbers are handed out
 * once each in order. If the device is offline, the transaction fails with a network error, or it
 * does not answer within {@link #NUMBER_TIMEOUT_MS}, the sale is saved at once with its
 * {@code OFF-} number and {@code numberPending: true}. {@link #assignPendingNumbers} later gives
 * those orders real numbers, oldest first, one transaction each. If a slow transaction answers
 * after the sale was already saved with its {@code OFF-} number, the late number is applied to that
 * order by a transaction that only writes while the order is still pending; the one case that can
 * leave a gap (never a duplicate) is the app being killed in that moment.
 *
 * <h2>Buyer app orders</h2>
 * {@link #placeOrder} is online only: one transaction reads {@code station/counters} (missing
 * counts as 1), writes the order with its real {@code WR-} number and stores the counter plus one
 * together with {@code lastOrderId}, which lets the security rules tie the counter change to the
 * buyer's own new order. The callback fires after the server committed it. {@link #cancelOrder}
 * reads the server copy in a transaction when online (so an order the owner already accepted gives
 * a clear INVALID_INPUT) and queues a local write when offline. {@link #observeMyOrders} filters by
 * {@code buyerUid}, which the rules require.
 *
 * <h2>Owner handling of app orders (Stage 5)</h2>
 * {@link #advance}, {@link #decline}, {@link #complete}, {@link #setRiderNote} and {@link #voidSale}
 * for an app order are delegated to {@link OwnerOrderActions}: one transaction each, online only
 * (see that class for why), with the buyer's notification written in the same commit.
 * {@link #observeQueue} listens to the app and schedule orders of the last
 * {@link #QUEUE_WINDOW_DAYS} days.
 *
 * <h2>Reports (Stage 8)</h2>
 * Every path to COMPLETED stores {@code completedAt} ({@link OrderMapper#toMap} for counter sales,
 * {@link OrderMapper#completeFields} for the owner completing an app order).
 * {@link #observeCompletedBetween} and {@link #observeVoidedBetween} serve reports;
 * {@link #backfillCompletedAt} fills in the field once for older orders.
 *
 * <h2>Scheduled orders and held demo payments (Stage 6)</h2>
 * {@link #createScheduledOrder} is delegated to {@link ScheduledOrderWriter} (one create-if-absent
 * transaction, online only). A demo GCash / Maya payment is held as PROCESSING when the order is
 * placed; {@link #cancelOrder} (and the owner's decline) write {@code paymentStatus: REFUNDED} together
 * with the status change because {@link OrderMapper#cancelFields} and
 * {@link OrderMapper#declineFields} include it when the domain moved it, and completion writes PAID
 * ({@link OrderMapper#completeFields}).
 */
public final class FirestoreOrderRepository implements OrderRepository {

    /** How long to wait for the number transaction before saving with an OFF- number. */
    static final long NUMBER_TIMEOUT_MS = 6_000L;

    /** Most orders one backfill batch writes (a Firestore batch allows 500). */
    static final int BACKFILL_BATCH_SIZE = 400;

    private static final String TAG = "FirestoreOrderRepo";

    private final FirebaseFirestore db;
    private final NetworkStatus network;
    private final SaleReversal saleReversal;
    private final Clock clock;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final LocalWriteAck writeAck = new LocalWriteAck(mainHandler);
    private final OwnerOrderActions ownerActions;
    private final ScheduledOrderWriter scheduledOrders;

    /**
     * Creates the repository.
     *
     * @param db the Firestore instance
     * @param network tells whether the device is online
     * @param saleReversal computes what a void reverses
     * @param clock gives the time of a void and today's date
     * @param ownerActions the owner's transactional actions on app orders
     * @param scheduledOrders creates the orders schedules make (create-if-absent)
     */
    @Inject
    public FirestoreOrderRepository(@NonNull FirebaseFirestore db, @NonNull NetworkStatus network,
            @NonNull SaleReversal saleReversal, @NonNull Clock clock,
            @NonNull OwnerOrderActions ownerActions, @NonNull ScheduledOrderWriter scheduledOrders) {
        this.ownerActions = Objects.requireNonNull(ownerActions, "ownerActions");
        this.scheduledOrders = Objects.requireNonNull(scheduledOrders, "scheduledOrders");
        this.db = Objects.requireNonNull(db, "db");
        this.network = Objects.requireNonNull(network, "network");
        this.saleReversal = Objects.requireNonNull(saleReversal, "saleReversal");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    // ---------------------------------------------------------------- record a sale

    @Override
    public void recordSale(@NonNull Order order, @NonNull List<StockMovement> stockMovements,
            @Nullable CreditEntry creditEntry, @NonNull Callback<Order> callback) {
        recordSale(order, stockMovements, creditEntry, null, callback);
    }

    @Override
    public void recordSale(@NonNull Order order, @NonNull List<StockMovement> stockMovements,
            @Nullable CreditEntry creditEntry, @Nullable ContainerEntry lend,
            @NonNull Callback<Order> callback) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(stockMovements, "stockMovements");
        Objects.requireNonNull(callback, "callback");
        String problem = saleProblem(order, stockMovements, creditEntry, lend);
        if (problem != null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT, problem)));
            return;
        }
        DocumentReference orderRef = db.collection(FirestorePaths.ORDERS).document();
        Order withId = order.withId(orderRef.getId());
        List<StockMovement> movements = List.copyOf(stockMovements);
        if (!network.isOnline()) {
            commitSale(withId, movements, creditEntry, lend, false, callback);
            return;
        }
        saveWithNextNumber(orderRef, withId, movements, creditEntry, lend, callback);
    }

    private void saveWithNextNumber(DocumentReference orderRef, Order order,
            List<StockMovement> movements, CreditEntry creditEntry, ContainerEntry lend,
            Callback<Order> callback) {
        AtomicBoolean decided = new AtomicBoolean(false);
        Runnable timeout = () -> {
            if (decided.compareAndSet(false, true)) {
                commitSale(order, movements, creditEntry, lend, true, callback);
            }
        };
        mainHandler.postDelayed(timeout, NUMBER_TIMEOUT_MS);
        takeNextNumber().addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                int number = t.getResult();
                if (decided.compareAndSet(false, true)) {
                    mainHandler.removeCallbacks(timeout);
                    commitSale(order.withNumber(OrderNumber.assigned(number)), movements,
                            creditEntry, lend, true, callback);
                } else {
                    applyLateNumber(orderRef, number);
                }
            } else if (decided.compareAndSet(false, true)) {
                mainHandler.removeCallbacks(timeout);
                AppError error = ErrorMapper.map(t.getException());
                if (error.getKind() == AppError.Kind.NETWORK) {
                    commitSale(order, movements, creditEntry, lend, false, callback);
                } else {
                    callback.onResult(Result.failure(error));
                }
            } else {
                Log.w(TAG, "Number transaction failed after the sale was saved", t.getException());
            }
        });
    }

    private void commitSale(Order order, List<StockMovement> movements, CreditEntry creditEntry,
            ContainerEntry lend, boolean online, Callback<Order> callback) {
        // An utang sale also keeps owingSince; that needs the balance before the sale, which is read
        // from the local cache (no wait, works offline). When the customer is not cached the sale is
        // still saved, only owingSince is left for the next change to set.
        cachedCustomer(creditEntry == null ? null : order.getCustomerId(), before -> {
            DocumentReference orderRef = db.collection(FirestorePaths.ORDERS).document(order.getId());
            WriteBatch batch = db.batch();
            batch.set(orderRef, OrderMapper.toMap(order));
            addStockWrites(batch, movements);
            Map<String, Object> customerUpdate = new HashMap<>();
            if (creditEntry != null) {
                CreditEntry linked = creditEntry.withOrderId(order.getId());
                DocumentReference ledger = db.collection(FirestorePaths.CREDIT_LEDGER).document();
                batch.set(ledger, CreditEntryMapper.toMap(linked));
                CustomerFields.balanceChange(customerUpdate, linked.getAmountCentavos(), before,
                        clock.instant(), ledger.getId());
            }
            if (lend != null) {
                ContainerEntry linkedLend = lend.withOrderId(order.getId());
                DocumentReference ledger = db.collection(FirestorePaths.CONTAINER_LEDGER).document();
                batch.set(ledger, ContainerEntryMapper.toMap(linkedLend));
                CustomerFields.containerChange(customerUpdate, linkedLend.getGallonsDelta(),
                        linkedLend.getDepositCentavos(), ledger.getId());
            }
            if (order.getCustomerId() != null) {
                customerUpdate.put(FirestorePaths.TOTAL_SPENT,
                        FieldValue.increment(order.getTotalCentavos()));
                customerUpdate.put(FirestorePaths.ORDER_COUNT, FieldValue.increment(1L));
                batch.update(db.collection(FirestorePaths.CUSTOMERS).document(order.getCustomerId()),
                        customerUpdate);
            }
            writeAck.deliver(batch.commit(), online, order, callback);
        });
    }

    /** Reads a customer from the local cache; hands null when there is none or it cannot be read. */
    private void cachedCustomer(@Nullable String customerId, Consumer<Customer> then) {
        if (customerId == null) {
            then.accept(null);
            return;
        }
        db.collection(FirestorePaths.CUSTOMERS).document(customerId).get(Source.CACHE)
                .addOnCompleteListener(t -> {
                    Customer found = null;
                    if (t.isSuccessful() && t.getResult().exists() && t.getResult().getData() != null) {
                        try {
                            found = CustomerMapper.fromMap(customerId, t.getResult().getData());
                        } catch (RuntimeException e) {
                            Log.w(TAG, "Cached customer could not be read", e);
                        }
                    }
                    then.accept(found);
                });
    }

    private void addStockWrites(WriteBatch batch, List<StockMovement> movements) {
        for (StockMovement m : movements) {
            batch.set(db.collection(FirestorePaths.STOCK_MOVEMENTS).document(),
                    StockMovementMapper.toMap(m));
        }
        for (Map.Entry<String, Long> e : SaleWriteMath.stockDeltas(movements).entrySet()) {
            batch.update(db.collection(FirestorePaths.INVENTORY).document(e.getKey()),
                    FirestorePaths.ON_HAND_MILLI, FieldValue.increment(e.getValue()));
        }
    }

    @Nullable
    private static String saleProblem(Order order, List<StockMovement> movements,
            @Nullable CreditEntry credit, @Nullable ContainerEntry lend) {
        if (!Order.NEW_ID.equals(order.getId())) {
            return "A new sale must have the id " + Order.NEW_ID;
        }
        if (order.getChannel() != Channel.WALK_IN || order.getStatus() != OrderStatus.COMPLETED) {
            return "Only completed walk-in sales can be recorded here";
        }
        for (StockMovement m : movements) {
            if (m.getType() != StockMovementType.SALE) {
                return "A sale can only have sale stock movements";
            }
        }
        boolean utang = order.getPaymentMethod() == PaymentMethod.UTANG;
        if (utang != (credit != null)) {
            return "An utang sale needs a credit entry, and only an utang sale has one";
        }
        if (credit != null && !credit.getCustomerId().equals(order.getCustomerId())) {
            return "The credit entry belongs to another customer";
        }
        if (lend != null) {
            if (lend.getType() != ContainerEntryType.LEND
                    || !lend.getCustomerId().equals(order.getCustomerId())) {
                return "The gallon entry must be a lend for the sale's customer";
            }
            if (lend.getQty() != order.getBorrowedGallons()
                    || lend.getDepositCentavos() != order.getDepositCentavos()) {
                return "The gallon entry must match the order's borrowed gallons and deposit";
            }
        } else if (order.getBorrowedGallons() > 0) {
            return "An order with borrowed gallons needs its gallon entry";
        }
        return null;
    }

    // ---------------------------------------------------------------- order numbers

    /** Hands out the next number in one transaction; creates the counter on first use. */
    private Task<Integer> takeNextNumber() {
        DocumentReference counters = countersRef();
        return db.runTransaction(txn -> {
            DocumentSnapshot snap = txn.get(counters);
            SaleWriteMath.NumberTake take = SaleWriteMath.takeNumber(
                    snap.exists() ? snap.getLong(FirestorePaths.NEXT_ORDER_NUMBER) : null);
            Map<String, Object> next = new HashMap<>();
            next.put(FirestorePaths.NEXT_ORDER_NUMBER, take.getNextToStore());
            if (snap.exists()) {
                txn.update(counters, next);
            } else {
                txn.set(counters, next);
            }
            return take.getNumber();
        });
    }

    /** A number came back after the sale was saved with OFF-: use it if still pending. */
    private void applyLateNumber(DocumentReference orderRef, int number) {
        db.runTransaction(txn -> {
            DocumentSnapshot order = txn.get(orderRef);
            if (order.exists() && Boolean.TRUE.equals(order.getBoolean(FirestorePaths.NUMBER_PENDING))) {
                txn.update(orderRef, numberFields(number));
            }
            return null;
        }).addOnCompleteListener(t -> {
            if (!t.isSuccessful()) {
                Log.w(TAG, "Could not apply a late order number " + number, t.getException());
            }
        });
    }

    private static Map<String, Object> numberFields(int number) {
        Map<String, Object> fields = new HashMap<>();
        fields.put(FirestorePaths.NUMBER, OrderNumber.assigned(number).getValue());
        fields.put(FirestorePaths.NUMBER_PENDING, false);
        return fields;
    }

    @Override
    public void assignPendingNumbers(@NonNull Callback<Integer> callback) {
        Objects.requireNonNull(callback, "callback");
        if (!network.isOnline()) {
            callback.onResult(Result.failure(
                    AppError.of(AppError.Kind.NETWORK, "Order numbers can be assigned when online")));
            return;
        }
        // Source.SERVER so a stale cache can never hide or invent pending orders.
        db.collection(FirestorePaths.ORDERS)
                .whereEqualTo(FirestorePaths.NUMBER_PENDING, true)
                .orderBy(FirestorePaths.CREATED_AT, Query.Direction.ASCENDING)
                .get(Source.SERVER)
                .addOnCompleteListener(t -> {
                    if (!t.isSuccessful()) {
                        TaskResults.fail(callback, t.getException());
                        return;
                    }
                    QuerySnapshot snap = t.getResult();
                    List<DocumentReference> refs = new ArrayList<>();
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        refs.add(doc.getReference());
                    }
                    assignNext(refs, 0, 0, callback);
                });
    }

    /** Assigns numbers one order at a time so the counter is read, used and advanced in order. */
    private void assignNext(List<DocumentReference> refs, int index, int assigned,
            Callback<Integer> callback) {
        if (index >= refs.size()) {
            callback.onResult(Result.success(assigned));
            return;
        }
        DocumentReference orderRef = refs.get(index);
        DocumentReference counters = countersRef();
        db.runTransaction(txn -> {
            DocumentSnapshot counter = txn.get(counters);
            DocumentSnapshot order = txn.get(orderRef);
            if (!order.exists() || !Boolean.TRUE.equals(order.getBoolean(FirestorePaths.NUMBER_PENDING))) {
                return 0; // already numbered elsewhere: do not use up a number
            }
            SaleWriteMath.NumberTake take = SaleWriteMath.takeNumber(
                    counter.exists() ? counter.getLong(FirestorePaths.NEXT_ORDER_NUMBER) : null);
            Map<String, Object> next = new HashMap<>();
            next.put(FirestorePaths.NEXT_ORDER_NUMBER, take.getNextToStore());
            if (counter.exists()) {
                txn.update(counters, next);
            } else {
                txn.set(counters, next);
            }
            txn.update(orderRef, numberFields(take.getNumber()));
            return 1;
        }).addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                assignNext(refs, index + 1, assigned + t.getResult(), callback);
            } else {
                TaskResults.fail(callback, t.getException());
            }
        });
    }

    private DocumentReference countersRef() {
        return db.collection(FirestorePaths.STATION).document(FirestorePaths.COUNTERS_DOC);
    }

    // ---------------------------------------------------------------- void

    @Override
    public void voidSale(@NonNull Order order, @NonNull VoidReason reason, @Nullable String note,
            @NonNull Callback<Void> callback) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(callback, "callback");
        if (order.getChannel().isBuyerOrder()) {
            ownerActions.voidOrder(order, reason, note, callback);
            return;
        }
        SaleReversal.Reversal reversal;
        try {
            reversal = saleReversal.reverse(order, reason, note, clock.instant());
        } catch (IllegalStateException | IllegalArgumentException e) {
            callback.onResult(Result.failure(
                    new AppError(AppError.Kind.INVALID_INPUT, e.getMessage(), e)));
            return;
        }
        Order voided = reversal.getVoidedOrder();
        CreditEntry credit = reversal.getCreditEntry();
        ContainerEntry back = reversal.getContainerEntry();
        // Taking an utang sale off the balance may clear owingSince; see commitSale.
        cachedCustomer(credit == null ? null : order.getCustomerId(), before -> {
            WriteBatch batch = db.batch();
            batch.update(db.collection(FirestorePaths.ORDERS).document(order.getId()),
                    OrderMapper.voidFields(voided));
            addStockWrites(batch, reversal.getStockMovements());
            Map<String, Object> customerUpdate = new HashMap<>();
            if (credit != null) {
                DocumentReference ledger = db.collection(FirestorePaths.CREDIT_LEDGER).document();
                batch.set(ledger, CreditEntryMapper.toMap(credit));
                CustomerFields.balanceChange(customerUpdate, credit.getAmountCentavos(), before,
                        clock.instant(), ledger.getId());
            }
            if (back != null) {
                DocumentReference ledger = db.collection(FirestorePaths.CONTAINER_LEDGER).document();
                batch.set(ledger, ContainerEntryMapper.toMap(back));
                CustomerFields.containerChange(customerUpdate, back.getGallonsDelta(),
                        Math.negateExact(back.getDepositCentavos()), ledger.getId());
            }
            if (order.getCustomerId() != null) {
                customerUpdate.put(FirestorePaths.TOTAL_SPENT,
                        FieldValue.increment(Math.negateExact(order.getTotalCentavos())));
                customerUpdate.put(FirestorePaths.ORDER_COUNT, FieldValue.increment(-1L));
                batch.update(db.collection(FirestorePaths.CUSTOMERS).document(order.getCustomerId()),
                        customerUpdate);
            }
            writeAck.deliver(batch.commit(), network.isOnline(), null, callback);
        });
    }

    // ---------------------------------------------------------------- buyer app orders

    @Override
    public void placeOrder(@NonNull Order order, @NonNull Callback<Order> callback) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(callback, "callback");
        String problem = appOrderProblem(order);
        if (problem != null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT, problem)));
            return;
        }
        if (!network.isOnline()) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NETWORK,
                    "You need an internet connection to place an order")));
            return;
        }
        DocumentReference orderRef = db.collection(FirestorePaths.ORDERS).document();
        DocumentReference counters = countersRef();
        // One transaction: read the counter, save the order with the real number, advance the
        // counter. Firestore only reports success once the server has committed it.
        db.runTransaction(txn -> {
            DocumentSnapshot counter = txn.get(counters);
            SaleWriteMath.NumberTake take = SaleWriteMath.takeNumber(
                    counter.exists() ? counter.getLong(FirestorePaths.NEXT_ORDER_NUMBER) : null);
            Order numbered = order.withId(orderRef.getId())
                    .withNumber(OrderNumber.assigned(take.getNumber()));
            txn.set(orderRef, OrderMapper.toMap(numbered));
            Map<String, Object> next = new HashMap<>();
            next.put(FirestorePaths.NEXT_ORDER_NUMBER, take.getNextToStore());
            next.put(FirestorePaths.LAST_ORDER_ID, orderRef.getId());
            if (counter.exists()) {
                txn.update(counters, next);
            } else {
                txn.set(counters, next);
            }
            return numbered;
        }).addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                callback.onResult(Result.success(t.getResult()));
            } else {
                TaskResults.fail(callback, t.getException());
            }
        });
    }

    @Nullable
    private static String appOrderProblem(Order order) {
        if (!Order.NEW_ID.equals(order.getId())) {
            return "A new order must have the id " + Order.NEW_ID;
        }
        if (order.getChannel() != Channel.APP || order.getStatus() != OrderStatus.PENDING) {
            return "Only a pending app order can be placed here";
        }
        if (order.getBuyerUid() == null || !order.getBuyerUid().equals(order.getCustomerId())) {
            return "An app order needs a buyer who is also its customer";
        }
        return null;
    }

    /** What the cancel transaction found. */
    private enum CancelOutcome {
        CANCELLED, NOT_FOUND, NOT_PENDING
    }

    @Override
    public void cancelOrder(@NonNull Order order, @NonNull Callback<Void> callback) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(callback, "callback");
        if (!order.isCancellable()) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                    "This order can no longer be cancelled")));
            return;
        }
        DocumentReference ref = db.collection(FirestorePaths.ORDERS).document(order.getId());
        Instant now = clock.instant();
        if (!network.isOnline()) {
            // Offline: queue the cancel locally (the rules still refuse it later if the owner
            // already accepted the order).
            WriteBatch batch = db.batch();
            batch.update(ref, OrderMapper.cancelFields(order.cancelled(now)));
            writeAck.deliver(batch.commit(), false, null, callback);
            return;
        }
        // Online: read the server copy first so "already accepted" is a clear error.
        db.runTransaction(txn -> {
            DocumentSnapshot snap = txn.get(ref);
            if (!snap.exists() || snap.getData() == null) {
                return CancelOutcome.NOT_FOUND;
            }
            Order current = OrderMapper.fromMap(snap.getId(), snap.getData());
            if (!current.isCancellable()) {
                return CancelOutcome.NOT_PENDING;
            }
            txn.update(ref, OrderMapper.cancelFields(current.cancelled(now)));
            return CancelOutcome.CANCELLED;
        }).addOnCompleteListener(t -> {
            if (!t.isSuccessful()) {
                TaskResults.fail(callback, t.getException());
            } else if (t.getResult() == CancelOutcome.CANCELLED) {
                callback.onResult(Result.success(null));
            } else if (t.getResult() == CancelOutcome.NOT_FOUND) {
                callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "Order not found")));
            } else {
                callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                        "The station already handled this order, so it can no longer be cancelled")));
            }
        });
    }

    @NonNull
    @Override
    public LiveData<Result<List<Order>>> observeMyOrders(@NonNull String buyerUid) {
        Objects.requireNonNull(buyerUid, "buyerUid");
        // The buyerUid filter is required by the rules (a buyer may only list their own orders).
        Query query = db.collection(FirestorePaths.ORDERS)
                .whereEqualTo(FirestorePaths.BUYER_UID, buyerUid)
                .orderBy(FirestorePaths.CREATED_AT, Query.Direction.DESCENDING);
        return QueryLiveData.of(query, OrderMapper::fromMap);
    }

    // ---------------------------------------------------------------- owner handling (Stage 5)

    @NonNull
    @Override
    public LiveData<Result<List<Order>>> observeQueue() {
        Instant cutoff = clock.instant().minus(Duration.ofDays(QUEUE_WINDOW_DAYS));
        // channel == app plus a createdAt range uses the (channel, createdAt desc) index.
        Query query = db.collection(FirestorePaths.ORDERS)
                .whereIn(FirestorePaths.CHANNEL, List.of(FieldCodec.write(Channel.APP),
                        FieldCodec.write(Channel.SCHEDULE)))
                .whereGreaterThanOrEqualTo(FirestorePaths.CREATED_AT, FieldCodec.timestamp(cutoff))
                .orderBy(FirestorePaths.CREATED_AT, Query.Direction.DESCENDING);
        return QueryLiveData.of(query, OrderMapper::fromMap);
    }

    @Override
    public void createScheduledOrder(@NonNull Order order, @Nullable StatusNotice notice,
            @NonNull Callback<Boolean> callback) {
        scheduledOrders.create(order, notice, callback);
    }

    @Override
    public void advance(@NonNull Order current, @NonNull OrderStatus next, @Nullable String riderNote,
            @NonNull Callback<Order> callback) {
        ownerActions.advance(current, next, riderNote, callback);
    }

    @Override
    public void decline(@NonNull Order current, @NonNull DeclineReason reason, @Nullable String note,
            @NonNull Callback<Order> callback) {
        ownerActions.decline(current, reason, note, callback);
    }

    @Override
    public void complete(@NonNull CompletionResult result, @NonNull Callback<Order> callback) {
        ownerActions.complete(result, callback);
    }

    @Override
    public void setRiderNote(@NonNull Order order, @NonNull String note, @NonNull Callback<Void> callback) {
        ownerActions.setRiderNote(order, note, callback);
    }

    // ---------------------------------------------------------------- observe

    @NonNull
    @Override
    public LiveData<Result<List<Order>>> observeTodaySales(@NonNull ZoneId zone) {
        SaleWriteMath.DayRange today = SaleWriteMath.today(zone, clock);
        Query query = db.collection(FirestorePaths.ORDERS)
                .whereEqualTo(FirestorePaths.CHANNEL, FieldCodec.write(Channel.WALK_IN))
                .whereGreaterThanOrEqualTo(FirestorePaths.CREATED_AT,
                        FieldCodec.timestamp(today.getStart()))
                .whereLessThan(FirestorePaths.CREATED_AT, FieldCodec.timestamp(today.getEnd()))
                .orderBy(FirestorePaths.CREATED_AT, Query.Direction.DESCENDING);
        return QueryLiveData.of(query, OrderMapper::fromMap);
    }

    // ---------------------------------------------------------------- reports (Stage 8)

    @NonNull
    @Override
    public LiveData<Result<List<Order>>> observeCompletedBetween(@NonNull Instant start,
            @NonNull Instant end) {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        // status == COMPLETED plus a completedAt range uses the (status, completedAt desc) index.
        Query query = db.collection(FirestorePaths.ORDERS)
                .whereEqualTo(FirestorePaths.STATUS, OrderStatus.COMPLETED.name())
                .whereGreaterThanOrEqualTo(FirestorePaths.COMPLETED_AT, FieldCodec.timestamp(start))
                .whereLessThan(FirestorePaths.COMPLETED_AT, FieldCodec.timestamp(end))
                .orderBy(FirestorePaths.COMPLETED_AT, Query.Direction.DESCENDING);
        return QueryLiveData.of(query, OrderMapper::fromMap);
    }

    @NonNull
    @Override
    public LiveData<Result<List<Order>>> observeVoidedBetween(@NonNull Instant start,
            @NonNull Instant end) {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        // Only voided orders have voidedAt, so a range on it alone finds them (no composite index).
        Query query = db.collection(FirestorePaths.ORDERS)
                .whereGreaterThanOrEqualTo(FirestorePaths.VOIDED_AT, FieldCodec.timestamp(start))
                .whereLessThan(FirestorePaths.VOIDED_AT, FieldCodec.timestamp(end))
                .orderBy(FirestorePaths.VOIDED_AT, Query.Direction.DESCENDING);
        return QueryLiveData.of(query, OrderMapper::fromMap);
    }

    /**
     * Gives {@code completedAt} to older COMPLETED and VOIDED orders. Reading every such order at
     * each app start would use up the free reads, so for each status two cheap counts are compared
     * first: all orders with that status against those that already have {@code completedAt}
     * (a range from the epoch uses the same (status, completedAt) index). Only when they differ are
     * the orders of that status read once, the ones that {@link CompletedAtBackfill#needsBackfill}
     * are written in batches of at most {@link #BACKFILL_BATCH_SIZE}.
     */
    @Override
    public void backfillCompletedAt(@NonNull Callback<Integer> callback) {
        Objects.requireNonNull(callback, "callback");
        if (!network.isOnline()) {
            callback.onResult(Result.failure(
                    AppError.of(AppError.Kind.NETWORK, "Completion times can be filled in when online")));
            return;
        }
        backfillStatus(0, 0, callback);
    }

    private static final OrderStatus[] BACKFILL_STATUSES = {OrderStatus.COMPLETED, OrderStatus.VOIDED};

    private void backfillStatus(int statusIndex, int updated, Callback<Integer> callback) {
        if (statusIndex >= BACKFILL_STATUSES.length) {
            callback.onResult(Result.success(updated));
            return;
        }
        String status = BACKFILL_STATUSES[statusIndex].name();
        Query all = db.collection(FirestorePaths.ORDERS).whereEqualTo(FirestorePaths.STATUS, status);
        Query withTime = all.whereGreaterThan(FirestorePaths.COMPLETED_AT, FieldCodec.timestamp(Instant.EPOCH));
        all.count().get(AggregateSource.SERVER).addOnCompleteListener(totalTask -> {
            if (!totalTask.isSuccessful()) {
                TaskResults.fail(callback, totalTask.getException());
                return;
            }
            withTime.count().get(AggregateSource.SERVER).addOnCompleteListener(doneTask -> {
                if (!doneTask.isSuccessful()) {
                    TaskResults.fail(callback, doneTask.getException());
                } else if (doneTask.getResult().getCount() >= totalTask.getResult().getCount()) {
                    backfillStatus(statusIndex + 1, updated, callback);
                } else {
                    backfillRead(all, statusIndex, updated, callback);
                }
            });
        });
    }

    private void backfillRead(Query all, int statusIndex, int updated, Callback<Integer> callback) {
        all.get(Source.SERVER).addOnCompleteListener(t -> {
            if (!t.isSuccessful()) {
                TaskResults.fail(callback, t.getException());
                return;
            }
            Map<DocumentReference, Instant> toWrite = new LinkedHashMap<>();
            for (DocumentSnapshot doc : t.getResult().getDocuments()) {
                try {
                    Order order = OrderMapper.fromMap(doc.getId(), doc.getData());
                    if (CompletedAtBackfill.needsBackfill(order)) {
                        toWrite.put(doc.getReference(), CompletedAtBackfill.backfillFor(order));
                    }
                } catch (RuntimeException e) {
                    Log.w(TAG, "Order " + doc.getId() + " could not be read for the backfill", e);
                }
            }
            writeBackfill(new ArrayList<>(toWrite.entrySet()), 0, statusIndex, updated, callback);
        });
    }

    /** Writes one batch of at most {@link #BACKFILL_BATCH_SIZE}, then the next, then the next status. */
    private void writeBackfill(List<Map.Entry<DocumentReference, Instant>> entries, int from,
            int statusIndex, int updated, Callback<Integer> callback) {
        if (from >= entries.size()) {
            backfillStatus(statusIndex + 1, updated, callback);
            return;
        }
        int to = Math.min(from + BACKFILL_BATCH_SIZE, entries.size());
        WriteBatch batch = db.batch();
        for (Map.Entry<DocumentReference, Instant> e : entries.subList(from, to)) {
            batch.update(e.getKey(), OrderMapper.completedAtFields(e.getValue()));
        }
        batch.commit().addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                writeBackfill(entries, to, statusIndex, updated + (to - from), callback);
            } else {
                TaskResults.fail(callback, t.getException());
            }
        });
    }

    @NonNull
    @Override
    public LiveData<Result<Order>> observeOrder(@NonNull String id) {
        Objects.requireNonNull(id, "id");
        DocumentReference ref = db.collection(FirestorePaths.ORDERS).document(id);
        return new SnapshotLiveData<>(sink -> ref.addSnapshotListener((snap, error) -> {
            if (error != null) {
                sink.accept(Result.failure(ErrorMapper.map(error)));
            } else if (snap == null || !snap.exists() || snap.getData() == null) {
                sink.accept(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "Order not found")));
            } else {
                try {
                    sink.accept(Result.success(OrderMapper.fromMap(snap.getId(), snap.getData())));
                } catch (RuntimeException e) {
                    sink.accept(Result.failure(TaskResults.corrupt(e)));
                }
            }
        }));
    }
}
