package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.customer.CustomerChange;
import com.h2ok.prannsss.app.domain.customer.LinkChange;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;

import java.time.Instant;
import java.util.List;

/**
 * Customers and their utang and gallon ledgers. Searching is done on the observed list with
 * {@code CustomerSearch.filter}, so the repository observes, reads and writes.
 *
 * <p><b>Stage 7 writes.</b> Every action is built first by a domain builder
 * ({@code PaymentBuilder}, {@code AdjustmentBuilder}, {@code ContainerBuilder}, {@code LinkBuilder})
 * and the repository saves the result in one batched write: the ledger entries (new ids, saved with
 * their customer id) and the customer's running totals as increments of the change's deltas, plus the
 * new {@code owingSince} and {@code utangClosedAt} from {@link CustomerChange#getAfter()}. The
 * methods below fail with {@code UNKNOWN} until a real implementation overrides them.
 */
public interface CustomerRepository {

    /** Id of a customer that has not been saved yet; same value as {@link Customer#NEW_ID}. */
    String NEW_ID = Customer.NEW_ID;

    /**
     * Observes all customers, including walk-in records that were linked into an app buyer (they have
     * {@code linkedInto} set; {@code CustomerSearch.visible} hides them).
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
     * total spent, order count, gallons held and deposit held start at zero whatever the input says;
     * name, mobile, address, landmark and the credit settings are saved.
     *
     * @param customer the customer to add
     * @param callback receives the saved customer (with its final id) or an error
     */
    void create(@NonNull Customer customer, @NonNull Callback<Customer> callback);

    /**
     * Saves the details the owner may edit: name, mobile, address, landmark, creditEnabled and
     * creditLimit. Balance, gallons, deposit and the other counters are not touched.
     *
     * @param customer the customer with its real id and the new details
     * @param callback receives the saved customer or an error (NOT_FOUND when it does not exist)
     */
    default void update(@NonNull Customer customer, @NonNull Callback<Customer> callback) {
        fail(callback, "update");
    }

    /**
     * Saves a payment built by {@code PaymentBuilder}: the PAYMENT credit entry and the lower balance
     * (owingSince cleared at 0). Refused with INVALID_INPUT when the payment is more than the balance
     * now (the rules refuse it too).
     *
     * @param change the payment
     * @param callback receives the customer after the payment or an error
     */
    default void recordPayment(@NonNull CustomerChange change, @NonNull Callback<Customer> callback) {
        fail(callback, "recordPayment");
    }

    /**
     * Saves an adjustment built by {@code AdjustmentBuilder}: the ADJUST credit entry and the new
     * balance. Refused with INVALID_INPUT when the balance would go below 0.
     *
     * @param change the adjustment
     * @param callback receives the customer after the adjustment or an error
     */
    default void adjust(@NonNull CustomerChange change, @NonNull Callback<Customer> callback) {
        fail(callback, "adjust");
    }

    /**
     * Saves gallons lent from the profile, built by {@code ContainerBuilder#lend}: the LEND container
     * entry with the customer's gallonsHeld and depositHeld increased.
     *
     * @param change the lending
     * @param callback receives the customer after the lending or an error
     */
    default void lend(@NonNull CustomerChange change, @NonNull Callback<Customer> callback) {
        fail(callback, "lend");
    }

    /**
     * Saves gallons taken back, built by {@code ContainerBuilder#returnGallons}: the RETURN container
     * entry (gallonsHeld and depositHeld decreased) and, for a refund taken off the utang, the PAYMENT
     * credit entry with the lower balance. Refused with INVALID_INPUT when more gallons than held come
     * back.
     *
     * @param change the return
     * @param callback receives the customer after the return or an error
     */
    default void returnGallons(@NonNull CustomerChange change, @NonNull Callback<Customer> callback) {
        fail(callback, "returnGallons");
    }

    /**
     * Closes a customer's utang: sets {@code utangClosedAt}. Allowed only when the balance is 0 (the
     * implementation checks it in a transaction; the rules enforce it too). See {@code CloseUtang} for
     * the domain rule. A later utang charge reopens it.
     *
     * @param id the customer id, required
     * @param callback receives the customer after closing, or INVALID_INPUT when the balance is not 0
     */
    default void closeUtang(@NonNull String id, @NonNull Callback<Customer> callback) {
        fail(callback, "closeUtang");
    }

    /**
     * Links a walk-in record into an app buyer in one commit: both customers' balance, gallons and
     * deposit change with their matching ledger entries, and the walk-in gets {@code linkedInto}.
     *
     * @param change what {@code LinkBuilder} built
     * @param callback receives success or an error
     */
    default void link(@NonNull LinkChange change, @NonNull Callback<Void> callback) {
        fail(callback, "link");
    }

    /**
     * Observes a customer's utang ledger.
     *
     * @param customerId the customer id, required
     * @return live entries, newest first; a failure with UNKNOWN until implemented
     */
    @NonNull
    default LiveData<Result<List<CreditEntry>>> observeLedger(@NonNull String customerId) {
        return new MutableLiveData<>(Result.failure(
                AppError.of(AppError.Kind.UNKNOWN, "observeLedger is not implemented")));
    }

    /**
     * Observes a customer's gallon ledger (lends and returns, from orders and from the profile).
     *
     * @param customerId the customer id, required
     * @return live entries, newest first; a failure with UNKNOWN until implemented
     */
    @NonNull
    default LiveData<Result<List<ContainerEntry>>> observeContainerLedger(@NonNull String customerId) {
        return new MutableLiveData<>(Result.failure(
                AppError.of(AppError.Kind.UNKNOWN, "observeContainerLedger is not implemented")));
    }

    /**
     * Observes the orders of a customer for the profile's recent orders: the customer's walk-in orders,
     * their app orders (by the buyer's uid) and the orders of every walk-in record linked into them.
     *
     * @param customerId the customer id, required
     * @return live orders, newest first; a failure with UNKNOWN until implemented
     */
    @NonNull
    default LiveData<Result<List<Order>>> observeCustomerOrders(@NonNull String customerId) {
        return new MutableLiveData<>(Result.failure(
                AppError.of(AppError.Kind.UNKNOWN, "observeCustomerOrders is not implemented")));
    }

    /**
     * Observes the utang payments (ledger entries of type PAYMENT) of every customer whose time is in
     * {@code [start, end)}, live, so a report can show the utang collected ({@code UtangCollected}).
     *
     * <p>The default implementation emits an {@code UNKNOWN} failure; real implementations override
     * it.
     *
     * @param start the first moment, inclusive, required
     * @param end the end, exclusive, required
     * @return live entries, newest first
     */
    @NonNull
    default LiveData<Result<List<CreditEntry>>> observeCreditPaymentsBetween(@NonNull Instant start,
            @NonNull Instant end) {
        return new MutableLiveData<>(Result.failure(
                AppError.of(AppError.Kind.UNKNOWN, "observeCreditPaymentsBetween is not implemented")));
    }

    /**
     * Reports a method that is not implemented.
     *
     * @param callback the callback to fail
     * @param method the method name for the message
     * @param <T> the callback's value type
     */
    private static <T> void fail(Callback<T> callback, String method) {
        callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN, method + " is not implemented")));
    }
}
