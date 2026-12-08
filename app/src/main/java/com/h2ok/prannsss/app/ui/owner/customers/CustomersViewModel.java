package com.h2ok.prannsss.app.ui.owner.customers;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;
import com.h2ok.prannsss.app.ui.common.PausableSource;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/** State of the Customers tab: the searched and filtered list and the total utang. */
@HiltViewModel
public class CustomersViewModel extends ViewModel implements ScreenVisibility {

    private final CustomerRepository customers;
    private final MutableLiveData<UiState<CustomersContent>> content =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<CustomerFilter> filter = new MutableLiveData<>(CustomerFilter.ALL);
    private final PausableSource<Result<List<Customer>>> subscription =
            new PausableSource<>(this::onCustomers);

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
        subscription.detach();
    }

    @Override
    public void onScreenShown() {
        subscription.resume();
    }

    @Override
    public void onScreenHidden() {
        subscription.pause();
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
        subscription.detach();
        attach();
    }

    private void attach() {
        subscription.attach(customers.observeCustomers());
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
