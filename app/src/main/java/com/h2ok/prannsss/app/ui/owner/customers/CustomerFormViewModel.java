package com.h2ok.prannsss.app.ui.owner.customers;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.text.NameCase;
import com.h2ok.prannsss.app.domain.text.TextNormalizer;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;

/**
 * State and save of the add or edit customer sheet. Names are saved in Title Case, every typed
 * text has its spacing cleaned and the mobile number is saved as {@code +639...}.
 */
@HiltViewModel
public class CustomerFormViewModel extends ViewModel {

    /** Argument that holds the id of the customer to edit; missing when adding. */
    public static final String ARG_CUSTOMER_ID = CustomerProfileViewModel.ARG_CUSTOMER_ID;
    /** Longest accepted name. */
    public static final int MAX_NAME_LENGTH = 40;

    private final String customerId;
    private final CustomerRepository customers;
    private final NetworkStatus networkStatus;
    private final Clock clock;
    private final LiveData<Result<Customer>> customerSource;
    private final LiveData<Result<StationSettings>> settingsSource;
    private final MutableLiveData<Customer> customer = new MutableLiveData<>();
    private final MutableLiveData<Long> defaultLimit =
            new MutableLiveData<>(Customer.DEFAULT_CREDIT_LIMIT_CENTAVOS);
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<CustomerMessage>> failures = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<CustomerMessage>> saved = new MutableLiveData<>();
    private final Observer<Result<Customer>> customerObserver = result -> {
        if (result.isSuccess() && customer.getValue() == null) {
            customer.setValue(result.getValue());
        }
    };
    private final Observer<Result<StationSettings>> settingsObserver = result -> {
        if (result.isSuccess()) {
            defaultLimit.setValue(result.getValue().getDefaultCreditLimitCentavos());
        }
    };

    /**
     * Creates the view model.
     *
     * @param state holds the customer id when editing
     * @param customers the customer store
     * @param station the station settings store, for the default limit
     * @param networkStatus tells whether a write can complete
     * @param clock tells the current time, for the creation time of a new customer
     */
    @Inject
    public CustomerFormViewModel(@NonNull SavedStateHandle state, @NonNull CustomerRepository customers,
            @NonNull StationRepository station, @NonNull NetworkStatus networkStatus,
            @NonNull Clock clock) {
        this.customerId = Objects.requireNonNull(state, "state").get(ARG_CUSTOMER_ID);
        this.customers = Objects.requireNonNull(customers, "customers");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.settingsSource = Objects.requireNonNull(station, "station").observeSettings();
        settingsSource.observeForever(settingsObserver);
        if (customerId != null) {
            customerSource = customers.observeCustomer(customerId);
            customerSource.observeForever(customerObserver);
        } else {
            customerSource = null;
        }
    }

    @Override
    protected void onCleared() {
        settingsSource.removeObserver(settingsObserver);
        if (customerSource != null) {
            customerSource.removeObserver(customerObserver);
        }
    }

    /** Returns true when an existing customer is edited. */
    public boolean isEditing() {
        return customerId != null;
    }

    /** Returns the customer being edited once it is read; stays empty when adding. */
    @NonNull
    public LiveData<Customer> getCustomer() {
        return customer;
    }

    /** Returns the limit new customers start with, from the station settings. */
    @NonNull
    public LiveData<Long> getDefaultLimitCentavos() {
        return defaultLimit;
    }

    /** Returns true while the customer is being saved. */
    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /** Returns one-shot failures to show inside the sheet. */
    @NonNull
    public LiveData<ConsumableEvent<CustomerMessage>> getFailures() {
        return failures;
    }

    /** Emits once after the save worked, with the message to show, so the sheet can close. */
    @NonNull
    public LiveData<ConsumableEvent<CustomerMessage>> getSaved() {
        return saved;
    }

    /**
     * Checks the typed values and saves the customer.
     *
     * @param rawName the typed name
     * @param rawMobile the typed mobile in any common form, blank when none
     * @param rawAddress the typed address, may be blank
     * @param rawLandmark the typed landmark, may be blank
     * @param creditEnabled whether utang is on
     * @param limitCentavos the typed limit, null when empty
     * @return the problems found; empty when the save started
     */
    @NonNull
    public Set<CustomerFormError> save(@NonNull String rawName, @NonNull String rawMobile,
            @NonNull String rawAddress, @NonNull String rawLandmark, boolean creditEnabled,
            @Nullable Long limitCentavos) {
        String name = NameCase.title(Objects.requireNonNull(rawName, "rawName"));
        String address = TextNormalizer.singleLine(Objects.requireNonNull(rawAddress, "rawAddress"));
        String landmark = TextNormalizer.singleLine(Objects.requireNonNull(rawLandmark, "rawLandmark"));
        String mobileText = TextNormalizer.singleLine(Objects.requireNonNull(rawMobile, "rawMobile"));
        Set<CustomerFormError> errors = EnumSet.noneOf(CustomerFormError.class);
        if (name.isEmpty()) {
            errors.add(CustomerFormError.NAME_REQUIRED);
        } else if (name.length() > MAX_NAME_LENGTH) {
            errors.add(CustomerFormError.NAME_TOO_LONG);
        }
        PhoneNumber mobile = null;
        if (!mobileText.isEmpty()) {
            mobile = PhoneNumber.parseFlexible(mobileText);
            if (mobile == null) {
                errors.add(CustomerFormError.MOBILE_INVALID);
            }
        }
        if (address.length() > Customer.MAX_TEXT_LENGTH) {
            errors.add(CustomerFormError.ADDRESS_TOO_LONG);
        }
        if (landmark.length() > Customer.MAX_TEXT_LENGTH) {
            errors.add(CustomerFormError.LANDMARK_TOO_LONG);
        }
        if (creditEnabled && (limitCentavos == null || limitCentavos <= 0L)) {
            errors.add(CustomerFormError.LIMIT_REQUIRED);
        }
        if (!errors.isEmpty()) {
            return errors;
        }
        long limit = limitCentavos == null ? defaultLimitValue() : limitCentavos;
        if (!networkStatus.isOnline()) {
            failures.setValue(new ConsumableEvent<>(CustomerMessage.NEEDS_INTERNET));
            return errors;
        }
        if (isEditing()) {
            saveEdit(name, mobile, address, landmark, creditEnabled, limit);
        } else {
            Customer fresh = Customer.create(name, mobile, creditEnabled, limit, clock.instant())
                    .toBuilder().address(address).landmark(landmark).build();
            saving.setValue(true);
            customers.create(fresh, result -> finish(result, CustomerMessage.CUSTOMER_ADDED));
        }
        return errors;
    }

    private void saveEdit(String name, @Nullable PhoneNumber mobile, String address, String landmark,
            boolean creditEnabled, long limit) {
        Customer existing = customer.getValue();
        if (existing == null) {
            failures.setValue(new ConsumableEvent<>(CustomerMessage.NOT_FOUND));
            return;
        }
        Customer edited = existing.toBuilder().name(name).mobile(mobile).address(address)
                .landmark(landmark).creditEnabled(creditEnabled).creditLimitCentavos(limit).build();
        saving.setValue(true);
        customers.update(edited, result -> finish(result, CustomerMessage.DETAILS_SAVED));
    }

    private long defaultLimitValue() {
        Long value = defaultLimit.getValue();
        return value == null ? Customer.DEFAULT_CREDIT_LIMIT_CENTAVOS : value;
    }

    private void finish(Result<Customer> result, CustomerMessage success) {
        saving.setValue(false);
        if (result.isSuccess()) {
            saved.setValue(new ConsumableEvent<>(success));
        } else {
            AppError error = result.getError();
            failures.setValue(new ConsumableEvent<>(CustomerMessage.of(error)));
        }
    }
}
