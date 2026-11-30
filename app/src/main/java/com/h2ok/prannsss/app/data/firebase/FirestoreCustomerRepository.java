package com.h2ok.prannsss.app.data.firebase;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.domain.model.Customer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import javax.inject.Inject;

/** Firestore-backed {@link CustomerRepository}. */
public final class FirestoreCustomerRepository implements CustomerRepository {

    private final FirebaseFirestore db;
    private final NetworkStatus network;
    private final LocalWriteAck writeAck = new LocalWriteAck(new Handler(Looper.getMainLooper()));

    /**
     * Creates the repository.
     *
     * @param db the Firestore instance
     * @param network tells whether the device is online
     */
    @Inject
    public FirestoreCustomerRepository(@NonNull FirebaseFirestore db, @NonNull NetworkStatus network) {
        this.db = Objects.requireNonNull(db, "db");
        this.network = Objects.requireNonNull(network, "network");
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
        // Balance, total spent and order count always start at zero, whatever the input says.
        Customer fresh = Customer.of(ref.getId(), customer.getName(), customer.getMobile(),
                customer.isCreditEnabled(), customer.getCreditLimitCentavos(), 0L, 0L, 0,
                customer.getCreatedAt());
        // Offline the set() task would wait for the server; LocalWriteAck answers once it is local.
        writeAck.deliver(ref.set(CustomerMapper.toMap(fresh)), network.isOnline(), fresh, callback);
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
