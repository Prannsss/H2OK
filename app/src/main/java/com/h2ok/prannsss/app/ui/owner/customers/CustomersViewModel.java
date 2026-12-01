package com.h2ok.prannsss.app.ui.owner.customers;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/** State of the Customers tab: the searched and filtered list and the total utang. */
@HiltViewModel
public class CustomersViewModel extends ViewModel {

    private final CustomerRepository customers;
    private final MutableLiveData<UiState<CustomersContent>> content =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<CustomerFilter> filter = new MutableLiveData<>(CustomerFilter.ALL);
    private final Observer<Result<List<Customer>>> observer = this::onCustomers;

    private LiveData<Result<List<Customer>>> source;
    private List<Customer> latest;
    private String query = "";
    private CustomerFilter currentFilter = CustomerFilter.ALL;

    /**
     * Creates the view model and starts observing the customers.
     *
     * @param customers the customer store
     */
    @Inject
    public CustomersViewModel(@NonNull CustomerRepository customers) {
        this.customers = Objects.requireNonNull(customers, "customers");
        attach();
    }

    @Override
    protected void onCleared() {
        source.removeObserver(observer);
    }

    /** Returns the loading, failed or loaded list. */
    @NonNull
    public LiveData<UiState<CustomersContent>> getContent() {
        return content;
    }

    /** Returns the chosen filter chip. */
    @NonNull
    public LiveData<CustomerFilter> getFilter() {
        return filter;
    }

    /**
     * Sets what was typed in the search field.
     *
     * @param text the text, may be empty
     */
    public void setQuery(@NonNull String text) {
        String value = Objects.requireNonNull(text, "text");
        if (!value.equals(query)) {
            query = value;
            publish();
        }
    }

    /**
     * Chooses a filter chip.
     *
     * @param value the filter, required
     */
    public void setFilter(@NonNull CustomerFilter value) {
        currentFilter = Objects.requireNonNull(value, "value");
        filter.setValue(value);
        publish();
    }

    /** Starts listening again after a failure. */
    public void retry() {
        UiState<CustomersContent> state = content.getValue();
        content.setValue(UiState.loading(state == null ? null : state.getData()));
        source.removeObserver(observer);
        attach();
    }

    private void attach() {
        source = customers.observeCustomers();
        source.observeForever(observer);
    }

    private void onCustomers(Result<List<Customer>> result) {
        if (result.isSuccess()) {
            latest = result.getValue();
            publish();
            return;
        }
        UiState<CustomersContent> state = content.getValue();
        content.setValue(UiState.error(result.getError(), state == null ? null : state.getData()));
    }

    private void publish() {
        if (latest != null) {
            content.setValue(UiState.success(
                    CustomerListBuilder.customers(latest, query, currentFilter)));
        }
    }
}
