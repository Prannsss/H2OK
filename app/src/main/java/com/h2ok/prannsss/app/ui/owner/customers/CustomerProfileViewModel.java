package com.h2ok.prannsss.app.ui.owner.customers;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.domain.customer.AdjustmentBuilder;
import com.h2ok.prannsss.app.domain.customer.CloseUtang;
import com.h2ok.prannsss.app.domain.customer.ContainerBuilder;
import com.h2ok.prannsss.app.domain.customer.CustomerChange;
import com.h2ok.prannsss.app.domain.customer.CustomerChangeException;
import com.h2ok.prannsss.app.domain.customer.LinkBuilder;
import com.h2ok.prannsss.app.domain.customer.LinkChange;
import com.h2ok.prannsss.app.domain.customer.LinkMatcher;
import com.h2ok.prannsss.app.domain.customer.PaymentBuilder;
import com.h2ok.prannsss.app.domain.customer.RefundMode;
import com.h2ok.prannsss.app.domain.model.CreditAdjustReason;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import javax.inject.Inject;

/**
 * State and actions of one customer profile: the customer, the "Same person?" match, the recent
 * orders, and recording payments, adjustments, lending and returning gallons, closing utang and
 * linking. Every action is built by a domain builder first, so the rules (a payment is at most the
 * balance, gallons returned are at most the gallons held) are checked before anything is saved.
 */
@HiltViewModel
public class CustomerProfileViewModel extends ViewModel {

    /** Navigation argument that holds the customer id. */
    public static final String ARG_CUSTOMER_ID = "customerId";
    /** How many recent orders the profile lists. */
    public static final int RECENT_ORDERS = 5;

    private final String customerId;
    private final CustomerRepository customers;
    private final NetworkStatus networkStatus;
    private final Clock clock;
    private final PaymentBuilder paymentBuilder;
    private final AdjustmentBuilder adjustmentBuilder;
    private final ContainerBuilder containerBuilder;
    private final CloseUtang closer;
    private final LinkBuilder linkBuilder;
    private final LiveData<Result<Customer>> customerSource;
    private final LiveData<Result<List<Customer>>> allSource;
    private final LiveData<Result<List<Order>>> ordersSource;
    private final LiveData<Result<StationSettings>> settingsSource;
    private final MutableLiveData<UiState<CustomerProfileContent>> content =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<CustomerMessage>> messages = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<CustomerMessage>> formFailures =
            new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<Boolean>> saved = new MutableLiveData<>();
    private final Observer<Result<Customer>> customerObserver = result -> {
        customerResult = result;
        publish();
    };
    private final Observer<Result<List<Customer>>> allObserver = result -> {
        allResult = result;
        publish();
    };
    private final Observer<Result<List<Order>>> ordersObserver = result -> {
        ordersResult = result;
        publish();
    };
    private final Observer<Result<StationSettings>> settingsObserver = result -> {
        settingsResult = result;
        publish();
    };

    @Nullable
    private Result<Customer> customerResult;
    @Nullable
    private Result<List<Customer>> allResult;
    @Nullable
    private Result<List<Order>> ordersResult;
    @Nullable
    private Result<StationSettings> settingsResult;

    /**
     * Creates the view model and starts observing.
     *
     * @param state holds the customer id passed to the screen
     * @param customers the customer store
     * @param station the station settings store, for the deposit per gallon
     * @param networkStatus tells whether a write can complete
     * @param clock tells the current time
     * @param paymentBuilder builds payments
     * @param adjustmentBuilder builds adjustments
     * @param containerBuilder builds lending and returning
     * @param closeUtang builds the closing of utang
     * @param linkBuilder builds the link of a walk-in into an app buyer
     */
    @Inject
    public CustomerProfileViewModel(@NonNull SavedStateHandle state,
            @NonNull CustomerRepository customers, @NonNull StationRepository station,
            @NonNull NetworkStatus networkStatus, @NonNull Clock clock,
            @NonNull PaymentBuilder paymentBuilder, @NonNull AdjustmentBuilder adjustmentBuilder,
            @NonNull ContainerBuilder containerBuilder, @NonNull CloseUtang closeUtang,
            @NonNull LinkBuilder linkBuilder) {
        String id = Objects.requireNonNull(state, "state").get(ARG_CUSTOMER_ID);
        if (id == null) {
            throw new IllegalArgumentException("Missing argument " + ARG_CUSTOMER_ID);
        }
        this.customerId = id;
        this.customers = Objects.requireNonNull(customers, "customers");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.paymentBuilder = Objects.requireNonNull(paymentBuilder, "paymentBuilder");
        this.adjustmentBuilder = Objects.requireNonNull(adjustmentBuilder, "adjustmentBuilder");
        this.containerBuilder = Objects.requireNonNull(containerBuilder, "containerBuilder");
        this.closer = Objects.requireNonNull(closeUtang, "closeUtang");
        this.linkBuilder = Objects.requireNonNull(linkBuilder, "linkBuilder");
        this.customerSource = customers.observeCustomer(id);
        this.allSource = customers.observeCustomers();
        this.ordersSource = customers.observeCustomerOrders(id);
        this.settingsSource = Objects.requireNonNull(station, "station").observeSettings();
        customerSource.observeForever(customerObserver);
        allSource.observeForever(allObserver);
        ordersSource.observeForever(ordersObserver);
        settingsSource.observeForever(settingsObserver);
    }

    @Override
    protected void onCleared() {
        customerSource.removeObserver(customerObserver);
        allSource.removeObserver(allObserver);
        ordersSource.removeObserver(ordersObserver);
        settingsSource.removeObserver(settingsObserver);
    }

    /** Returns the id of the customer shown. */
    @NonNull
    public String getCustomerId() {
        return customerId;
    }

    /** Returns the loading, failed or loaded profile. */
    @NonNull
    public LiveData<UiState<CustomerProfileContent>> getContent() {
        return content;
    }

    /** Returns true while an action is being saved. */
    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /** Returns one-shot messages for the profile's Snackbar. */
    @NonNull
    public LiveData<ConsumableEvent<CustomerMessage>> getMessages() {
        return messages;
    }

    /** Returns one-shot failures of a sheet, shown inside the open sheet. */
    @NonNull
    public LiveData<ConsumableEvent<CustomerMessage>> getFormFailures() {
        return formFailures;
    }

    /** Emits once after a sheet's action was saved, so the sheet can close. */
    @NonNull
    public LiveData<ConsumableEvent<Boolean>> getSaved() {
        return saved;
    }

    /** Returns the current moment, to show "owing since" ages. */
    @NonNull
    public Instant now() {
        return clock.instant();
    }

    /**
     * Returns the customer as last read.
     *
     * @return the customer, or null while it is loading or missing
     */
    @Nullable
    public Customer currentCustomer() {
        return customerResult != null && customerResult.isSuccess() ? customerResult.getValue() : null;
    }

    /** Starts listening again after a failure. */
    public void retry() {
        customerSource.removeObserver(customerObserver);
        customerSource.observeForever(customerObserver);
    }

    // ---- Checks (what a sheet asks before it shows the confirmation) ----

    /**
     * Checks a payment without saving it.
     *
     * @param amountCentavos the typed amount, null when empty
     * @param method how it is paid, required
     * @return the problem, or null when the payment is fine
     */
    @Nullable
    public CustomerMessage checkPayment(@Nullable Long amountCentavos, @NonNull PaymentMethod method) {
        return problemOf(() -> buildPayment(amountCentavos, method));
    }

    /**
     * Checks an adjustment without saving it.
     *
     * @param reason the chosen reason, null when none is chosen
     * @param signedCentavos the change in what is owed, null when the amount is empty
     * @param note the typed note, may be empty
     * @return the problem, or null when the adjustment is fine
     */
    @Nullable
    public CustomerMessage checkAdjustment(@Nullable CreditAdjustReason reason,
            @Nullable Long signedCentavos, @NonNull String note) {
        return problemOf(() -> buildAdjustment(reason, signedCentavos, note));
    }

    /**
     * Checks lending gallons without saving.
     *
     * @param qty how many gallons
     * @return the problem, or null when it is fine
     */
    @Nullable
    public CustomerMessage checkLend(int qty) {
        return problemOf(() -> buildLend(qty));
    }

    /**
     * Checks taking gallons back without saving.
     *
     * @param qty how many gallons
     * @param mode how the deposit is refunded
     * @return the problem, or null when it is fine
     */
    @Nullable
    public CustomerMessage checkReturn(int qty, @NonNull RefundMode mode) {
        return problemOf(() -> buildReturn(qty, mode));
    }

    /**
     * Works out what taking gallons back would do, for the preview in the Return sheet.
     *
     * @param qty how many gallons
     * @param mode how the deposit is refunded
     * @return the change, or null when the numbers are not valid
     */
    @Nullable
    public CustomerChange previewReturn(int qty, @NonNull RefundMode mode) {
        try {
            return buildReturn(qty, mode);
        } catch (CustomerChangeException e) {
            return null;
        }
    }

    // ---- Actions ----

    /**
     * Records a payment of utang.
     *
     * @param amountCentavos the amount, null when empty
     * @param method cash, GCash or Maya
     */
    public void recordPayment(@Nullable Long amountCentavos, @NonNull PaymentMethod method) {
        submit(() -> buildPayment(amountCentavos, method), customers::recordPayment,
                CustomerMessage.PAYMENT_SAVED, true);
    }

    /**
     * Records an adjustment of utang.
     *
     * @param reason the reason, null when none is chosen
     * @param signedCentavos the change in what is owed, null when empty
     * @param note the typed note
     */
    public void adjust(@Nullable CreditAdjustReason reason, @Nullable Long signedCentavos,
            @NonNull String note) {
        submit(() -> buildAdjustment(reason, signedCentavos, note), customers::adjust,
                CustomerMessage.ADJUSTMENT_SAVED, true);
    }

    /**
     * Lends gallons and keeps their deposit.
     *
     * @param qty how many gallons
     */
    public void lend(int qty) {
        submit(() -> buildLend(qty), customers::lend, CustomerMessage.GALLONS_LENT, true);
    }

    /**
     * Takes gallons back and refunds their deposit.
     *
     * @param qty how many gallons
     * @param mode cash back or off the utang
     */
    public void returnGallons(int qty, @NonNull RefundMode mode) {
        submit(() -> buildReturn(qty, mode), customers::returnGallons,
                CustomerMessage.GALLONS_RETURNED, true);
    }

    /** Closes the utang of a customer who owes nothing. */
    public void closeUtang() {
        Customer customer = currentCustomer();
        if (customer == null) {
            messages.setValue(new ConsumableEvent<>(CustomerMessage.NOT_FOUND));
            return;
        }
        try {
            closer.build(customer);
        } catch (CustomerChangeException e) {
            messages.setValue(new ConsumableEvent<>(CustomerMessage.of(e.getProblem())));
            return;
        }
        if (!networkStatus.isOnline()) {
            messages.setValue(new ConsumableEvent<>(CustomerMessage.NEEDS_INTERNET));
            return;
        }
        saving.setValue(true);
        customers.closeUtang(customerId, result -> finish(result.isSuccess() ? null : result.getError(),
                CustomerMessage.UTANG_CLOSED, false));
    }

    /** Links the walk-in record and the app account that look like the same person. */
    public void link() {
        Customer customer = currentCustomer();
        Customer other = samePerson();
        if (customer == null || other == null) {
            messages.setValue(new ConsumableEvent<>(CustomerMessage.NOT_A_MATCH));
            return;
        }
        Customer walkIn = customer.isAppBuyer() ? other : customer;
        Customer buyer = customer.isAppBuyer() ? customer : other;
        LinkChange change;
        try {
            change = linkBuilder.build(walkIn, buyer);
        } catch (CustomerChangeException e) {
            messages.setValue(new ConsumableEvent<>(CustomerMessage.of(e.getProblem())));
            return;
        }
        if (!networkStatus.isOnline()) {
            messages.setValue(new ConsumableEvent<>(CustomerMessage.NEEDS_INTERNET));
            return;
        }
        saving.setValue(true);
        customers.link(change, result -> finish(result.isSuccess() ? null : result.getError(),
                CustomerMessage.LINKED, false));
    }

    // ---- Internals ----

    @Nullable
    private Customer samePerson() {
        Customer customer = currentCustomer();
        if (customer == null || allResult == null || !allResult.isSuccess()) {
            return null;
        }
        List<Customer> candidates = LinkMatcher.candidates(customer, allResult.getValue());
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private long depositPerGallon() {
        return settingsResult != null && settingsResult.isSuccess()
                ? settingsResult.getValue().getDepositCentavos() : -1L;
    }

    private Customer requireCustomer() {
        Customer customer = currentCustomer();
        if (customer == null) {
            throw new CustomerChangeException(CustomerChangeException.Problem.CUSTOMER_REQUIRED,
                    "The customer is not loaded");
        }
        return customer;
    }

    private CustomerChange buildPayment(@Nullable Long amount, PaymentMethod method) {
        return paymentBuilder.build(requireCustomer(), amount == null ? 0L : amount, method);
    }

    private CustomerChange buildAdjustment(@Nullable CreditAdjustReason reason, @Nullable Long signed,
            String note) {
        Customer customer = requireCustomer();
        if (signed == null || signed == 0L) {
            throw new CustomerChangeException(CustomerChangeException.Problem.AMOUNT_ZERO,
                    "The adjustment is empty");
        }
        if (reason == null) {
            throw new MissingReasonException();
        }
        return adjustmentBuilder.build(customer, reason, signed, note);
    }

    private CustomerChange buildLend(int qty) {
        Customer customer = requireCustomer();
        long deposit = depositPerGallon();
        if (deposit < 0L) {
            throw new IllegalStateException("The station deposit is not loaded");
        }
        return containerBuilder.lend(customer, qty, deposit);
    }

    private CustomerChange buildReturn(int qty, RefundMode mode) {
        return containerBuilder.returnGallons(requireCustomer(), qty, mode);
    }

    @Nullable
    private CustomerMessage problemOf(Supplier<CustomerChange> builder) {
        try {
            builder.get();
            return null;
        } catch (CustomerChangeException e) {
            return CustomerMessage.of(e.getProblem());
        } catch (MissingReasonException e) {
            return CustomerMessage.REASON_REQUIRED;
        } catch (IllegalStateException e) {
            return CustomerMessage.STATION_UNAVAILABLE;
        }
    }

    private void submit(Supplier<CustomerChange> builder,
            BiConsumer<CustomerChange, Callback<Customer>> save, CustomerMessage success,
            boolean inSheet) {
        CustomerChange change;
        try {
            change = builder.get();
        } catch (CustomerChangeException e) {
            fail(CustomerMessage.of(e.getProblem()), inSheet);
            return;
        } catch (MissingReasonException e) {
            fail(CustomerMessage.REASON_REQUIRED, inSheet);
            return;
        } catch (IllegalStateException e) {
            fail(CustomerMessage.STATION_UNAVAILABLE, inSheet);
            return;
        }
        if (!networkStatus.isOnline()) {
            fail(CustomerMessage.NEEDS_INTERNET, inSheet);
            return;
        }
        saving.setValue(true);
        save.accept(change, result -> finish(result.isSuccess() ? null : result.getError(), success,
                inSheet));
    }

    private void finish(@Nullable AppError error, CustomerMessage success, boolean inSheet) {
        saving.setValue(false);
        if (error != null) {
            fail(CustomerMessage.of(error), inSheet);
            return;
        }
        messages.setValue(new ConsumableEvent<>(success));
        if (inSheet) {
            saved.setValue(new ConsumableEvent<>(Boolean.TRUE));
        }
    }

    private void fail(CustomerMessage message, boolean inSheet) {
        (inSheet ? formFailures : messages).setValue(new ConsumableEvent<>(message));
    }

    private void publish() {
        UiState<CustomerProfileContent> previous = content.getValue();
        CustomerProfileContent before = previous == null ? null : previous.getData();
        if (customerResult == null) {
            return;
        }
        if (!customerResult.isSuccess()) {
            content.setValue(UiState.error(customerResult.getError(), before));
            return;
        }
        Customer customer = customerResult.getValue();
        List<Order> orders = ordersResult != null && ordersResult.isSuccess()
                ? ordersResult.getValue() : List.of();
        content.setValue(UiState.success(new CustomerProfileContent(customer, samePerson(),
                orders.subList(0, Math.min(RECENT_ORDERS, orders.size())), depositPerGallon())));
    }

    /** Raised when an adjustment has no reason chosen yet. */
    private static final class MissingReasonException extends IllegalStateException {
        private static final long serialVersionUID = 1L;

        MissingReasonException() {
            super("Choose a reason");
        }
    }
}
