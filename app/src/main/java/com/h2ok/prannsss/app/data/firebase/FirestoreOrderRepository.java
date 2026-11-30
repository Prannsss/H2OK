package com.h2ok.prannsss.app.data.firebase;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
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
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;
import com.h2ok.prannsss.app.domain.model.VoidReason;

import java.time.Clock;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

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
 */
public final class FirestoreOrderRepository implements OrderRepository {

    /** How long to wait for the number transaction before saving with an OFF- number. */
    static final long NUMBER_TIMEOUT_MS = 6_000L;

    private static final String TAG = "FirestoreOrderRepo";

    private final FirebaseFirestore db;
    private final NetworkStatus network;
    private final SaleReversal saleReversal;
    private final Clock clock;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final LocalWriteAck writeAck = new LocalWriteAck(mainHandler);

    /**
     * Creates the repository.
     *
     * @param db the Firestore instance
     * @param network tells whether the device is online
     * @param saleReversal computes what a void reverses
     * @param clock gives the time of a void and today's date
     */
    @Inject
    public FirestoreOrderRepository(@NonNull FirebaseFirestore db, @NonNull NetworkStatus network,
            @NonNull SaleReversal saleReversal, @NonNull Clock clock) {
        this.db = Objects.requireNonNull(db, "db");
        this.network = Objects.requireNonNull(network, "network");
        this.saleReversal = Objects.requireNonNull(saleReversal, "saleReversal");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    // ---------------------------------------------------------------- record a sale

    @Override
    public void recordSale(@NonNull Order order, @NonNull List<StockMovement> stockMovements,
            @Nullable CreditEntry creditEntry, @NonNull Callback<Order> callback) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(stockMovements, "stockMovements");
        Objects.requireNonNull(callback, "callback");
        String problem = saleProblem(order, stockMovements, creditEntry);
        if (problem != null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT, problem)));
            return;
        }
        DocumentReference orderRef = db.collection(FirestorePaths.ORDERS).document();
        Order withId = order.withId(orderRef.getId());
        List<StockMovement> movements = List.copyOf(stockMovements);
        if (!network.isOnline()) {
            commitSale(withId, movements, creditEntry, false, callback);
            return;
        }
        saveWithNextNumber(orderRef, withId, movements, creditEntry, callback);
    }

    private void saveWithNextNumber(DocumentReference orderRef, Order order,
            List<StockMovement> movements, CreditEntry creditEntry, Callback<Order> callback) {
        AtomicBoolean decided = new AtomicBoolean(false);
        Runnable timeout = () -> {
            if (decided.compareAndSet(false, true)) {
                commitSale(order, movements, creditEntry, true, callback);
            }
        };
        mainHandler.postDelayed(timeout, NUMBER_TIMEOUT_MS);
        takeNextNumber().addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                int number = t.getResult();
                if (decided.compareAndSet(false, true)) {
                    mainHandler.removeCallbacks(timeout);
                    commitSale(order.withNumber(OrderNumber.assigned(number)), movements,
                            creditEntry, true, callback);
                } else {
                    applyLateNumber(orderRef, number);
                }
            } else if (decided.compareAndSet(false, true)) {
                mainHandler.removeCallbacks(timeout);
                AppError error = ErrorMapper.map(t.getException());
                if (error.getKind() == AppError.Kind.NETWORK) {
                    commitSale(order, movements, creditEntry, false, callback);
                } else {
                    callback.onResult(Result.failure(error));
                }
            } else {
                Log.w(TAG, "Number transaction failed after the sale was saved", t.getException());
            }
        });
    }

    private void commitSale(Order order, List<StockMovement> movements, CreditEntry creditEntry,
            boolean online, Callback<Order> callback) {
        DocumentReference orderRef = db.collection(FirestorePaths.ORDERS).document(order.getId());
        WriteBatch batch = db.batch();
        batch.set(orderRef, OrderMapper.toMap(order));
        addStockWrites(batch, movements);
        Map<String, Object> customerUpdate = new HashMap<>();
        if (creditEntry != null) {
            CreditEntry linked = creditEntry.withOrderId(order.getId());
            batch.set(db.collection(FirestorePaths.CREDIT_LEDGER).document(),
                    CreditEntryMapper.toMap(linked));
            customerUpdate.put(FirestorePaths.BALANCE,
                    FieldValue.increment(linked.getAmountCentavos()));
        }
        if (order.getCustomerId() != null) {
            customerUpdate.put(FirestorePaths.TOTAL_SPENT,
                    FieldValue.increment(order.getTotalCentavos()));
            customerUpdate.put(FirestorePaths.ORDER_COUNT, FieldValue.increment(1L));
            batch.update(db.collection(FirestorePaths.CUSTOMERS).document(order.getCustomerId()),
                    customerUpdate);
        }
        writeAck.deliver(batch.commit(), online, order, callback);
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
            @Nullable CreditEntry credit) {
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
        SaleReversal.Reversal reversal;
        try {
            reversal = saleReversal.reverse(order, reason, note, clock.instant());
        } catch (IllegalStateException | IllegalArgumentException e) {
            callback.onResult(Result.failure(
                    new AppError(AppError.Kind.INVALID_INPUT, e.getMessage(), e)));
            return;
        }
        Order voided = reversal.getVoidedOrder();
        WriteBatch batch = db.batch();
        batch.update(db.collection(FirestorePaths.ORDERS).document(order.getId()),
                OrderMapper.voidFields(voided));
        addStockWrites(batch, reversal.getStockMovements());
        Map<String, Object> customerUpdate = new HashMap<>();
        CreditEntry credit = reversal.getCreditEntry();
        if (credit != null) {
            batch.set(db.collection(FirestorePaths.CREDIT_LEDGER).document(),
                    CreditEntryMapper.toMap(credit));
            customerUpdate.put(FirestorePaths.BALANCE,
                    FieldValue.increment(credit.getAmountCentavos()));
        }
        if (order.getCustomerId() != null) {
            customerUpdate.put(FirestorePaths.TOTAL_SPENT,
                    FieldValue.increment(Math.negateExact(order.getTotalCentavos())));
            customerUpdate.put(FirestorePaths.ORDER_COUNT, FieldValue.increment(-1L));
            batch.update(db.collection(FirestorePaths.CUSTOMERS).document(order.getCustomerId()),
                    customerUpdate);
        }
        writeAck.deliver(batch.commit(), network.isOnline(), null, callback);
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
