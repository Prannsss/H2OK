package com.h2ok.prannsss.app.ui.owner.counter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Money;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.domain.CustomerSearch;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.text.NameCase;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;

/**
 * State and actions of the customer picker: the searchable customer list and the quick
 * "New customer" form (name, optional mobile, credit on or off and the limit).
 */
@HiltViewModel
public class CustomerPickerViewModel extends ViewModel {

    /** The longest customer name accepted. */
    public static final int MAX_NAME_LENGTH = 40;

    private final CustomerRepository repository;
    private final Clock clock;
    private final LiveData<Result<List<Customer>>> source;
    private final MutableLiveData<UiState<List<Customer>>> customers =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<Boolean> creating = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<Customer>> created = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<Boolean>> createFailures = new MutableLiveData<>();
    private final Observer<Result<List<Customer>>> observer = this::onCustomers;

    private String query = "";
    @Nullable
    private Result<List<Customer>> latest;

    /**
     * Creates the view model and starts watching the customers.
     *
     * @param repository the customer store
     * @param clock gives the creation time of a new customer
     */
    @Inject
    public CustomerPickerViewModel(@NonNull CustomerRepository repository, @NonNull Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.source = repository.observeCustomers();
        source.observeForever(observer);
    }

    @Override
    protected void onCleared() {
        source.removeObserver(observer);
    }

    /** Returns the customers matching the search, loading or failed. */
    @NonNull
    public LiveData<UiState<List<Customer>>> getCustomers() {
        return customers;
    }

    /** Returns true while the "New customer" form is showing. */
    @NonNull
    public LiveData<Boolean> getCreating() {
        return creating;
    }

    /** Returns true while a new customer is being saved. */
    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /** Returns the customer just created, once. */
    @NonNull
    public LiveData<ConsumableEvent<Customer>> getCreated() {
        return created;
    }

    /** Returns an event each time creating a customer failed. */
    @NonNull
    public LiveData<ConsumableEvent<Boolean>> getCreateFailures() {
        return createFailures;
    }

    /**
     * Filters the list by name or mobile number.
     *
     * @param text what the owner typed, may be blank
     */
    public void setQuery(@NonNull String text) {
        query = Objects.requireNonNull(text, "text");
        render();
    }

    /**
     * Shows or hides the "New customer" form.
     *
     * @param showForm true to show the form
     */
    public void setCreating(boolean showForm) {
        creating.setValue(showForm);
    }

    /**
     * Checks the form and, when it is valid, saves the new customer.
     *
     * @param name the typed name
     * @param mobile the typed mobile number, may be blank
     * @param creditEnabled whether utang is allowed
     * @param limitText the typed credit limit in pesos; ignored when credit is off
     * @return the problems found; empty when the customer is being saved
     */
    @NonNull
    public Set<CustomerInputError> createCustomer(@NonNull String name, @NonNull String mobile,
            boolean creditEnabled, @NonNull String limitText) {
        Set<CustomerInputError> errors = EnumSet.noneOf(CustomerInputError.class);
        String trimmedName = NameCase.title(Objects.requireNonNull(name, "name"));
        if (trimmedName.isEmpty()) {
            errors.add(CustomerInputError.NAME_REQUIRED);
        } else if (trimmedName.length() > MAX_NAME_LENGTH) {
            errors.add(CustomerInputError.NAME_TOO_LONG);
        }
        PhoneNumber phone = null;
        if (!Objects.requireNonNull(mobile, "mobile").trim().isEmpty()) {
            if (PhoneNumber.isValid(mobile)) {
                phone = PhoneNumber.parse(mobile);
            } else {
                errors.add(CustomerInputError.MOBILE_INVALID);
            }
        }
        long limit = creditEnabled ? 0L : Customer.DEFAULT_CREDIT_LIMIT_CENTAVOS;
        if (creditEnabled) {
            try {
                limit = Money.parse(Objects.requireNonNull(limitText, "limitText"));
            } catch (IllegalArgumentException e) {
                errors.add(CustomerInputError.LIMIT_INVALID);
            }
        }
        if (!errors.isEmpty() || Boolean.TRUE.equals(saving.getValue())) {
            return Collections.unmodifiableSet(errors);
        }
        saving.setValue(true);
        Customer toSave = Customer.create(trimmedName, phone, creditEnabled, limit, clock.instant());
        repository.create(toSave, result -> {
            saving.setValue(false);
            if (result.isSuccess()) {
                creating.setValue(false);
                created.setValue(new ConsumableEvent<>(
                        Objects.requireNonNull(result.getValue(), "customer")));
            } else {
                createFailures.setValue(new ConsumableEvent<>(Boolean.TRUE));
            }
        });
        return Collections.unmodifiableSet(errors);
    }

    private void onCustomers(Result<List<Customer>> result) {
        latest = result;
        render();
    }

    private void render() {
        Result<List<Customer>> result = latest;
        if (result == null) {
            return;
        }
        if (!result.isSuccess()) {
            customers.setValue(UiState.error(result.getError(), null));
            return;
        }
        List<Customer> all = Objects.requireNonNull(result.getValue(), "customers");
        customers.setValue(UiState.success(List.copyOf(CustomerSearch.filter(all, query))));
    }
}
