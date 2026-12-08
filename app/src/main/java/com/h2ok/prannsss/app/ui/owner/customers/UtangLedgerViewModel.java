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

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/** State of the Utang ledger: who owes, the largest balance first, and the total. */
@HiltViewModel
public class UtangLedgerViewModel extends ViewModel implements ScreenVisibility {

    private final CustomerRepository customers;
    private final Clock clock;
    private final MutableLiveData<UiState<CustomersContent>> content =
            new MutableLiveData<>(UiState.loading(null));
    private final PausableSource<Result<List<Customer>>> subscription =
            new PausableSource<>(this::onCustomers);

    /**
     * Creates the view model and starts observing the customers.
     *
     * @param customers the customer store
     * @param clock tells the current time, to show how long each customer has owed
     */
    @Inject
    public UtangLedgerViewModel(@NonNull CustomerRepository customers, @NonNull Clock clock) {
        this.customers = Objects.requireNonNull(customers, "customers");
        this.clock = Objects.requireNonNull(clock, "clock");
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

    /** Returns the loading, failed or loaded ledger. */
    @NonNull
    public LiveData<UiState<CustomersContent>> getContent() {
        return content;
    }

    /** Returns the current moment, to show "owing since" ages. */
    @NonNull
    public Instant now() {
        return clock.instant();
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
        UiState<CustomersContent> state = content.getValue();
        if (result.isSuccess()) {
            content.setValue(UiState.success(CustomerListBuilder.utangLedger(result.getValue())));
        } else {
            content.setValue(UiState.error(result.getError(), state == null ? null : state.getData()));
        }
    }
}
