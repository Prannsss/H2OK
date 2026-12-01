package com.h2ok.prannsss.app.ui.owner.customers;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/** State of a customer's history: the utang entries and the gallon entries, newest first. */
@HiltViewModel
public class CustomerLedgerViewModel extends ViewModel {

    /** Navigation argument that holds the customer id. */
    public static final String ARG_CUSTOMER_ID = CustomerProfileViewModel.ARG_CUSTOMER_ID;
    /** Navigation argument: true to open on the gallon history. */
    public static final String ARG_SHOW_GALLONS = "showGallons";

    private final LiveData<Result<Customer>> customerSource;
    private final LiveData<Result<List<CreditEntry>>> creditSource;
    private final LiveData<Result<List<ContainerEntry>>> containerSource;
    private final MutableLiveData<UiState<LedgerContent>> content =
            new MutableLiveData<>(UiState.loading(null));
    private final boolean startOnGallons;
    private final Observer<Result<Customer>> customerObserver = result -> {
        customer = result;
        publish();
    };
    private final Observer<Result<List<CreditEntry>>> creditObserver = result -> {
        credit = result;
        publish();
    };
    private final Observer<Result<List<ContainerEntry>>> containerObserver = result -> {
        container = result;
        publish();
    };

    @Nullable
    private Result<Customer> customer;
    @Nullable
    private Result<List<CreditEntry>> credit;
    @Nullable
    private Result<List<ContainerEntry>> container;

    /**
     * Creates the view model and starts observing.
     *
     * @param state holds the customer id and whether to open on gallons
     * @param customers the customer store
     */
    @Inject
    public CustomerLedgerViewModel(@NonNull SavedStateHandle state, @NonNull CustomerRepository customers) {
        String id = Objects.requireNonNull(state, "state").get(ARG_CUSTOMER_ID);
        if (id == null) {
            throw new IllegalArgumentException("Missing argument " + ARG_CUSTOMER_ID);
        }
        Boolean gallons = state.get(ARG_SHOW_GALLONS);
        this.startOnGallons = gallons != null && gallons;
        Objects.requireNonNull(customers, "customers");
        this.customerSource = customers.observeCustomer(id);
        this.creditSource = customers.observeLedger(id);
        this.containerSource = customers.observeContainerLedger(id);
        customerSource.observeForever(customerObserver);
        creditSource.observeForever(creditObserver);
        containerSource.observeForever(containerObserver);
    }

    @Override
    protected void onCleared() {
        customerSource.removeObserver(customerObserver);
        creditSource.removeObserver(creditObserver);
        containerSource.removeObserver(containerObserver);
    }

    /** Returns the loading, failed or loaded history. */
    @NonNull
    public LiveData<UiState<LedgerContent>> getContent() {
        return content;
    }

    /** Returns true when the screen should open on the gallon history. */
    public boolean startsOnGallons() {
        return startOnGallons;
    }

    private void publish() {
        UiState<LedgerContent> previous = content.getValue();
        LedgerContent before = previous == null ? null : previous.getData();
        if (customer == null || credit == null || container == null) {
            return;
        }
        if (!customer.isSuccess()) {
            content.setValue(UiState.error(customer.getError(), before));
            return;
        }
        if (!credit.isSuccess()) {
            content.setValue(UiState.error(credit.getError(), before));
            return;
        }
        if (!container.isSuccess()) {
            content.setValue(UiState.error(container.getError(), before));
            return;
        }
        content.setValue(UiState.success(new LedgerContent(customer.getValue(), credit.getValue(),
                container.getValue())));
    }

    /** The customer with both histories. Immutable. */
    public static final class LedgerContent {
        private final Customer customer;
        private final List<CreditEntry> creditEntries;
        private final List<ContainerEntry> containerEntries;

        /**
         * Creates the content.
         *
         * @param customer the customer, required
         * @param creditEntries the utang entries, newest first, copied
         * @param containerEntries the gallon entries, newest first, copied
         */
        public LedgerContent(@NonNull Customer customer, @NonNull List<CreditEntry> creditEntries,
                @NonNull List<ContainerEntry> containerEntries) {
            this.customer = Objects.requireNonNull(customer, "customer");
            this.creditEntries = List.copyOf(creditEntries);
            this.containerEntries = List.copyOf(containerEntries);
        }

        /** Returns the customer. */
        @NonNull
        public Customer getCustomer() {
            return customer;
        }

        /** Returns the utang entries, newest first. */
        @NonNull
        public List<CreditEntry> getCreditEntries() {
            return creditEntries;
        }

        /** Returns the gallon entries, newest first. */
        @NonNull
        public List<ContainerEntry> getContainerEntries() {
            return containerEntries;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof LedgerContent)) {
                return false;
            }
            LedgerContent other = (LedgerContent) o;
            return customer.equals(other.customer) && creditEntries.equals(other.creditEntries)
                    && containerEntries.equals(other.containerEntries);
        }

        @Override
        public int hashCode() {
            return Objects.hash(customer, creditEntries, containerEntries);
        }

        @NonNull
        @Override
        public String toString() {
            return "LedgerContent{" + customer.getId() + ", " + creditEntries.size() + " utang, "
                    + containerEntries.size() + " gallon entries}";
        }
    }
}
