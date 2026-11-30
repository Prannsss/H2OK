package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.Customer;

import java.util.List;

/**
 * Customers (owner only in Stage 3). Searching is done on the observed list with
 * {@code CustomerSearch.filter}, so the repository only needs to observe, read and create.
 */
public interface CustomerRepository {

    /** Id of a customer that has not been saved yet; same value as {@link Customer#NEW_ID}. */
    String NEW_ID = Customer.NEW_ID;

    /**
     * Observes all customers.
     *
     * @return live customers sorted by name, ignoring case
     */
    @NonNull
    LiveData<Result<List<Customer>>> observeCustomers();

    /**
     * Observes one customer, for example to show the balance after a sale.
     *
     * @param id the customer id, required
     * @return live customer; a failure with NOT_FOUND when it does not exist
     */
    @NonNull
    LiveData<Result<Customer>> observeCustomer(@NonNull String id);

    /**
     * Creates a customer. The customer must have id {@link #NEW_ID}; a real id is generated. Balance,
     * total spent and order count start at zero whatever the input says.
     *
     * @param customer the customer to add
     * @param callback receives the saved customer (with its final id) or an error
     */
    void create(@NonNull Customer customer, @NonNull Callback<Customer> callback);
}
