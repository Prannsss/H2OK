package com.h2ok.prannsss.app.ui.buyer.credit;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.domain.model.Customer;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/**
 * Feeds the Utang and Gallons cards on the buyer Profile. The station keeps one customer record
 * per app buyer, with the buyer's uid as its id; this view model only reads it. A missing record
 * or a failure just hides the cards.
 */
@HiltViewModel
public class BuyerCreditViewModel extends ViewModel {

    private final LiveData<BuyerCreditSummary> summary;

    /**
     * Creates the view model and starts watching the buyer's record.
     *
     * @param authRepository gives the signed-in buyer
     * @param customerRepository the customer store, read only
     */
    @Inject
    public BuyerCreditViewModel(@NonNull AuthRepository authRepository,
            @NonNull CustomerRepository customerRepository) {
        Objects.requireNonNull(authRepository, "authRepository");
        Objects.requireNonNull(customerRepository, "customerRepository");
        String uid = authRepository.currentUid();
        LiveData<Result<Customer>> source = uid == null
                ? new MutableLiveData<>() : customerRepository.observeCustomer(uid);
        this.summary = Transformations.map(source, BuyerCreditViewModel::toSummary);
    }

    /**
     * Returns the cards' data; the value is null while loading, when the buyer has no record at the
     * station yet, or when reading failed.
     */
    @NonNull
    public LiveData<BuyerCreditSummary> getSummary() {
        return summary;
    }

    private static BuyerCreditSummary toSummary(Result<Customer> result) {
        if (result == null || !result.isSuccess() || result.getValue() == null) {
            return null;
        }
        return BuyerCreditSummary.from(result.getValue());
    }
}
