package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.domain.model.Customer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** In-memory {@link CustomerRepository}; starts empty. */
public class FakeCustomerRepository implements CustomerRepository {

    private final Map<String, Customer> customers = new TreeMap<>();
    private final MutableLiveData<Result<List<Customer>>> listLive = new MutableLiveData<>();
    private final Map<String, MutableLiveData<Result<Customer>>> singleLive = new HashMap<>();
    private AppError failure;
    private int idCounter;

    /** Creates an empty fake. */
    public FakeCustomerRepository() {
        publish();
    }

    /** Puts a customer directly (keeping its id and balance), for test setup. */
    public void putCustomer(@NonNull Customer customer) {
        customers.put(customer.getId(), customer);
        publish();
    }

    /** Returns the stored customer, or null. */
    @Nullable
    public Customer getCustomer(@NonNull String id) {
        return customers.get(id);
    }

    /** Makes every write fail with the error; null clears. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    /**
     * Applies the effect of a sale or void on a customer, as the real batched write does.
     *
     * @param customerId the customer
     * @param balanceDelta signed change to the balance (a credit entry amount), 0 for none
     * @param spentDelta signed change to total spent
     * @param orderDelta change to the order count
     */
    public void applySale(@NonNull String customerId, long balanceDelta, long spentDelta, int orderDelta) {
        Customer c = customers.get(customerId);
        if (c == null) {
            return;
        }
        customers.put(customerId, Customer.of(c.getId(), c.getName(), c.getMobile(), c.isCreditEnabled(),
                c.getCreditLimitCentavos(), c.getBalanceCentavos() + balanceDelta,
                c.getTotalSpentCentavos() + spentDelta, c.getOrderCount() + orderDelta, c.getCreatedAt()));
        publish();
    }

    @NonNull
    @Override
    public LiveData<Result<List<Customer>>> observeCustomers() {
        return listLive;
    }

    @NonNull
    @Override
    public LiveData<Result<Customer>> observeCustomer(@NonNull String id) {
        MutableLiveData<Result<Customer>> live = singleLive.computeIfAbsent(id, k -> new MutableLiveData<>());
        publishOne(id);
        return live;
    }

    @Override
    public void create(@NonNull Customer customer, @NonNull Callback<Customer> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        if (!NEW_ID.equals(customer.getId())) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                    "A new customer must have id " + NEW_ID)));
            return;
        }
        Customer saved = Customer.of("cust" + (++idCounter), customer.getName(), customer.getMobile(),
                customer.isCreditEnabled(), customer.getCreditLimitCentavos(), 0L, 0L, 0,
                customer.getCreatedAt());
        customers.put(saved.getId(), saved);
        publish();
        callback.onResult(Result.success(saved));
    }

    private void publish() {
        List<Customer> list = new ArrayList<>(customers.values());
        list.sort(Comparator.comparing(c -> c.getName().toLowerCase(Locale.ROOT)));
        listLive.setValue(Result.success(List.copyOf(list)));
        for (String id : new ArrayList<>(singleLive.keySet())) {
            publishOne(id);
        }
    }

    private void publishOne(String id) {
        MutableLiveData<Result<Customer>> live = singleLive.get(id);
        if (live == null) {
            return;
        }
        Customer c = customers.get(id);
        live.setValue(c == null
                ? Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No customer " + id))
                : Result.success(c));
    }
}
