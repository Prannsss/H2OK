package com.h2ok.prannsss.app.data.firebase;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Transaction;
import com.google.firebase.firestore.WriteBatch;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.domain.customer.CustomerChange;
import com.h2ok.prannsss.app.domain.customer.LinkChange;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import javax.inject.Inject;

/**
 * Firestore-backed {@link CustomerRepository}.
 *
 * <h2>Writes</h2>
 * <ul>
 *   <li>{@link #create} and {@link #update} (names, contact details, credit settings) move no money,
 *       so they go through {@link LocalWriteAck} and work offline.</li>
 *   <li>{@link #recordPayment}, {@link #adjust}, {@link #lend}, {@link #returnGallons},
 *       {@link #closeUtang} and {@link #link} <b>need a connection</b>. Each is one transaction that
 *       reads the customer from the server, re-checks the change against it (a payment never takes the
 *       balance below zero, gallons returned never exceed gallons held, a close needs balance 0), and
 *       writes the ledger entries and the customer's increments together. Online only because a
 *       payment queued offline could be refused later by the rules (another device changed the
 *       balance) and then vanish from the owner's books without notice; a transaction answers at once
 *       with the truth.</li>
 *   <li>Every balance, gallons or deposit change names its new ledger entry in
 *       {@code lastLedgerId} / {@code lastContainerId}, which the Security Rules check (see
 *       {@link CustomerFields}).</li>
 * </ul>
 */
public final class FirestoreCustomerRepository implements CustomerRepository {

    /** Most orders the profile lists. */
    static final int ORDERS_LIMIT = 50;
    /** Most linked walk-in records read (an {@code in} query takes at most 10 values on older SDKs). */
    static final int MAX_LINKED = 9;

    private final FirebaseFirestore db;
    private final NetworkStatus network;
    private final Clock clock;
    private final LocalWriteAck writeAck = new LocalWriteAck(new Handler(Looper.getMainLooper()));

    /**
     * Creates the repository.
     *
     * @param db the Firestore instance
     * @param network tells whether the device is online
     * @param clock gives the time of changes
     */
    @Inject
    public FirestoreCustomerRepository(@NonNull FirebaseFirestore db, @NonNull NetworkStatus network,
            @NonNull Clock clock) {
        this.db = Objects.requireNonNull(db, "db");
        this.network = Objects.requireNonNull(network, "network");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @NonNull
    @Override
    public LiveData<Result<List<Customer>>> observeCustomers() {
        // Sorted here, ignoring case, so it needs no index and "juan" sorts with "Juan".
        Query query = db.collection(FirestorePaths.CUSTOMERS);
        return new SortedCustomers(QueryLiveData.of(query, CustomerMapper::fromMap));
    }

    @NonNull
    @Override
    public LiveData<Result<Customer>> observeCustomer(@NonNull String id) {
        Objects.requireNonNull(id, "id");
        DocumentReference ref = db.collection(FirestorePaths.CUSTOMERS).document(id);
        return new SnapshotLiveData<>(sink -> ref.addSnapshotListener((snap, error) -> {
            if (error != null) {
                sink.accept(Result.failure(ErrorMapper.map(error)));
            } else if (snap == null || !snap.exists() || snap.getData() == null) {
                sink.accept(Result.failure(
                        AppError.of(AppError.Kind.NOT_FOUND, "Customer not found")));
            } else {
                try {
                    sink.accept(Result.success(CustomerMapper.fromMap(snap.getId(), snap.getData())));
                } catch (RuntimeException e) {
                    sink.accept(Result.failure(TaskResults.corrupt(e)));
                }
            }
        }));
    }

    @Override
    public void create(@NonNull Customer customer, @NonNull Callback<Customer> callback) {
        Objects.requireNonNull(customer, "customer");
        Objects.requireNonNull(callback, "callback");
        if (!Customer.NEW_ID.equals(customer.getId())) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                    "A new customer must have the id " + Customer.NEW_ID)));
            return;
        }
        DocumentReference ref = db.collection(FirestorePaths.CUSTOMERS).document();
        // Balance, total spent, order count, gallons and deposit always start at zero, whatever the
        // input says; the owner-made record is a walk-in, so it has no uid and is not linked.
        Customer fresh = Customer.builder().id(ref.getId()).name(customer.getName())
                .mobile(customer.getMobile()).creditEnabled(customer.isCreditEnabled())
                .creditLimitCentavos(customer.getCreditLimitCentavos()).createdAt(customer.getCreatedAt())
                .address(customer.getAddress()).landmark(customer.getLandmark()).build();
        // Offline the set() task would wait for the server; LocalWriteAck answers once it is local.
        writeAck.deliver(ref.set(CustomerMapper.toMap(fresh)), network.isOnline(), fresh, callback);
    }

    @Override
    public void update(@NonNull Customer customer, @NonNull Callback<Customer> callback) {
        Objects.requireNonNull(customer, "customer");
        Objects.requireNonNull(callback, "callback");
        if (Customer.NEW_ID.equals(customer.getId())) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                    "Save the customer before editing it")));
            return;
        }
        DocumentReference ref = db.collection(FirestorePaths.CUSTOMERS).document(customer.getId());
        WriteBatch batch = db.batch();
        batch.update(ref, CustomerMapper.detailsMap(customer));
        writeAck.deliver(batch.commit(), network.isOnline(), customer, callback);
    }

    // ---------------------------------------------------------------- money and gallons (online)

    @Override
    public void recordPayment(@NonNull CustomerChange change, @NonNull Callback<Customer> callback) {
        saveChange(change, callback, "record a payment");
    }

    @Override
    public void adjust(@NonNull CustomerChange change, @NonNull Callback<Customer> callback) {
        saveChange(change, callback, "adjust the utang");
    }

    @Override
    public void lend(@NonNull CustomerChange change, @NonNull Callback<Customer> callback) {
        saveChange(change, callback, "lend gallons");
    }

    @Override
    public void returnGallons(@NonNull CustomerChange change, @NonNull Callback<Customer> callback) {
        saveChange(change, callback, "take gallons back");
    }

    private void saveChange(CustomerChange change, Callback<Customer> callback, String what) {
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(callback, "callback");
        if (offline(callback, what)) {
            return;
        }
        DocumentReference ref = db.collection(FirestorePaths.CUSTOMERS).document(change.getCustomerId());
        Instant now = clock.instant();
        runOnline(callback, txn -> {
            Result<Customer> read = read(txn, ref);
            if (!read.isSuccess()) {
                return read;
            }
            Customer fresh = read.getValue();
            String problem = CustomerFields.problem(fresh, change);
            if (problem != null) {
                return Result.failure(AppError.of(AppError.Kind.INVALID_INPUT, problem));
            }
            writeChange(txn, ref, fresh, change, now);
            return Result.success(CustomerFields.resulting(fresh, change, now));
        });
    }

    /** Writes one customer's part of a change: its ledger entries, then the customer fields. */
    private void writeChange(Transaction txn, DocumentReference ref, Customer fresh, CustomerChange change,
            Instant now) {
        String ledgerId = null;
        for (CreditEntry entry : change.getCreditEntries()) {
            DocumentReference ledger = db.collection(FirestorePaths.CREDIT_LEDGER).document();
            txn.set(ledger, CreditEntryMapper.toMap(entry));
            ledgerId = ledger.getId();
        }
        String containerId = null;
        for (ContainerEntry entry : change.getContainerEntries()) {
            DocumentReference ledger = db.collection(FirestorePaths.CONTAINER_LEDGER).document();
            txn.set(ledger, ContainerEntryMapper.toMap(entry));
            containerId = ledger.getId();
        }
        Map<String, Object> fields = CustomerFields.changeFields(fresh, change, now, ledgerId, containerId);
        if (!fields.isEmpty()) {
            txn.update(ref, fields);
        }
    }

    @Override
    public void closeUtang(@NonNull String id, @NonNull Callback<Customer> callback) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(callback, "callback");
        if (offline(callback, "close the utang")) {
            return;
        }
        DocumentReference ref = db.collection(FirestorePaths.CUSTOMERS).document(id);
        Instant now = clock.instant();
        runOnline(callback, txn -> {
            Result<Customer> read = read(txn, ref);
            if (!read.isSuccess()) {
                return read;
            }
            Customer fresh = read.getValue();
            if (fresh.getBalanceCentavos() != 0L) {
                return Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                        "The utang can be closed only when nothing is owed"));
            }
            if (fresh.getUtangClosedAt() != null) {
                return Result.success(fresh);
            }
            Map<String, Object> fields = new HashMap<>();
            fields.put(FirestorePaths.UTANG_CLOSED_AT, FieldCodec.timestamp(now));
            txn.update(ref, fields);
            return Result.success(fresh.toBuilder().utangClosedAt(now).build());
        });
    }

    @Override
    public void link(@NonNull LinkChange change, @NonNull Callback<Void> callback) {
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(callback, "callback");
        Callback<Customer> done = r -> callback.onResult(
                r.isSuccess() ? Result.success(null) : Result.failure(r.getError()));
        if (offline(done, "link these customers")) {
            return;
        }
        DocumentReference walkInRef = db.collection(FirestorePaths.CUSTOMERS)
                .document(change.getWalkIn().getCustomerId());
        DocumentReference buyerRef = db.collection(FirestorePaths.CUSTOMERS)
                .document(change.getBuyer().getCustomerId());
        Instant now = clock.instant();
        runOnline(done, txn -> {
            Result<Customer> walkIn = read(txn, walkInRef);
            Result<Customer> buyer = read(txn, buyerRef);
            if (!walkIn.isSuccess()) {
                return walkIn;
            }
            if (!buyer.isSuccess()) {
                return buyer;
            }
            Customer walkInNow = walkIn.getValue();
            Customer buyerNow = buyer.getValue();
            if (walkInNow.isLinked() || buyerNow.isLinked()) {
                return Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                        "One of the records is already linked"));
            }
            Customer walkInSeen = change.getWalkIn().getBefore();
            if (walkInNow.getBalanceCentavos() != walkInSeen.getBalanceCentavos()
                    || walkInNow.getGallonsHeld() != walkInSeen.getGallonsHeld()
                    || walkInNow.getDepositHeldCentavos() != walkInSeen.getDepositHeldCentavos()) {
                return Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                        "The utang or gallons changed while you were looking. Check and try again"));
            }
            String problem = CustomerFields.problem(walkInNow, change.getWalkIn());
            if (problem == null) {
                problem = CustomerFields.problem(buyerNow, change.getBuyer());
            }
            if (problem != null) {
                return Result.failure(AppError.of(AppError.Kind.INVALID_INPUT, problem));
            }
            writeChange(txn, walkInRef, walkInNow, change.getWalkIn(), now);
            writeChange(txn, buyerRef, buyerNow, change.getBuyer(), now);
            return Result.success(buyerNow);
        });
    }

    private boolean offline(Callback<?> callback, String what) {
        if (network.isOnline()) {
            return false;
        }
        callback.onResult(Result.failure(AppError.of(AppError.Kind.NETWORK,
                "You need an internet connection to " + what + ". Reconnect and try again.")));
        return true;
    }

    private void runOnline(Callback<Customer> callback, Transaction.Function<Result<Customer>> body) {
        db.runTransaction(body).addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                callback.onResult(t.getResult());
            } else {
                TaskResults.fail(callback, t.getException());
            }
        });
    }

    private static Result<Customer> read(Transaction txn, DocumentReference ref)
            throws FirebaseFirestoreException {
        DocumentSnapshot snap = txn.get(ref);
        if (!snap.exists() || snap.getData() == null) {
            return Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "Customer not found"));
        }
        try {
            return Result.success(CustomerMapper.fromMap(snap.getId(), snap.getData()));
        } catch (RuntimeException e) {
            return Result.failure(TaskResults.corrupt(e));
        }
    }

    // ---------------------------------------------------------------- reads

    @NonNull
    @Override
    public LiveData<Result<List<CreditEntry>>> observeLedger(@NonNull String customerId) {
        Objects.requireNonNull(customerId, "customerId");
        // Uses the (customerId, at desc) index; a buyer's own query passes the read rule because it
        // filters on their own customerId.
        Query query = db.collection(FirestorePaths.CREDIT_LEDGER)
                .whereEqualTo(FirestorePaths.CUSTOMER_ID, customerId)
                .orderBy(FirestorePaths.AT, Query.Direction.DESCENDING);
        return QueryLiveData.of(query, CreditEntryMapper::fromMap);
    }

    @NonNull
    @Override
    public LiveData<Result<List<CreditEntry>>> observeCreditPaymentsBetween(@NonNull Instant start,
            @NonNull Instant end) {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        // Owner reports only. type == payment plus an at range uses the (type, at desc) index.
        Query query = db.collection(FirestorePaths.CREDIT_LEDGER)
                .whereEqualTo(FirestorePaths.TYPE, FieldCodec.write(CreditEntryType.PAYMENT))
                .whereGreaterThanOrEqualTo(FirestorePaths.AT, FieldCodec.timestamp(start))
                .whereLessThan(FirestorePaths.AT, FieldCodec.timestamp(end))
                .orderBy(FirestorePaths.AT, Query.Direction.DESCENDING);
        return QueryLiveData.of(query, CreditEntryMapper::fromMap);
    }

    @NonNull
    @Override
    public LiveData<Result<List<ContainerEntry>>> observeContainerLedger(@NonNull String customerId) {
        Objects.requireNonNull(customerId, "customerId");
        Query query = db.collection(FirestorePaths.CONTAINER_LEDGER)
                .whereEqualTo(FirestorePaths.CUSTOMER_ID, customerId)
                .orderBy(FirestorePaths.AT, Query.Direction.DESCENDING);
        return QueryLiveData.of(query, ContainerEntryMapper::fromMap);
    }

    @NonNull
    @Override
    public LiveData<Result<List<Order>>> observeCustomerOrders(@NonNull String customerId) {
        Objects.requireNonNull(customerId, "customerId");
        // The walk-in records linked into this customer are found first, then the orders of the
        // customer (app orders carry the buyer's uid as customerId) and of those records are
        // listened to together, newest first. Uses the (customerId, createdAt desc) index.
        Query linkedQuery = db.collection(FirestorePaths.CUSTOMERS)
                .whereEqualTo(FirestorePaths.LINKED_INTO, customerId);
        LiveData<Result<List<String>>> linked = QueryLiveData.of(linkedQuery, (id, data) -> id);
        return Transformations.switchMap(linked, result -> {
            if (!result.isSuccess()) {
                return new MutableLiveData<>(Result.<List<Order>>failure(result.getError()));
            }
            List<String> ids = new ArrayList<>();
            ids.add(customerId);
            List<String> walkIns = result.getValue();
            ids.addAll(walkIns.subList(0, Math.min(walkIns.size(), MAX_LINKED)));
            Query orders = db.collection(FirestorePaths.ORDERS)
                    .whereIn(FirestorePaths.CUSTOMER_ID, ids)
                    .orderBy(FirestorePaths.CREATED_AT, Query.Direction.DESCENDING)
                    .limit(ORDERS_LIMIT);
            return QueryLiveData.of(orders, OrderMapper::fromMap);
        });
    }

    /** Sorts customers by name, ignoring case, then by id. */
    private static final class SortedCustomers
            extends MediatorLiveData<Result<List<Customer>>> {

        SortedCustomers(LiveData<Result<List<Customer>>> source) {
            addSource(source, result -> {
                if (!result.isSuccess()) {
                    setValue(result);
                    return;
                }
                List<Customer> sorted = new ArrayList<>(result.getValue());
                sorted.sort(Comparator
                        .comparing((Customer c) -> c.getName().toLowerCase(Locale.ROOT))
                        .thenComparing(Customer::getId));
                setValue(Result.success(List.copyOf(sorted)));
            });
        }
    }
}
