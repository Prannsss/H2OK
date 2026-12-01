package com.h2ok.prannsss.app.ui.buyer.credit;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import javax.inject.Inject;

/**
 * State of the buyer's read-only history screen: the same summary as on Profile, the utang ledger
 * and the gallons ledger, each newest first. The buyer can only ever read their own record.
 */
@HiltViewModel
public class CreditHistoryViewModel extends ViewModel {

    private static final Comparator<HistoryRow> NEWEST_FIRST =
            Comparator.comparing(HistoryRow::getAt).reversed();

    private final LiveData<BuyerCreditSummary> summary;
    private final LiveData<UiState<List<HistoryRow>>> utang;
    private final LiveData<UiState<List<HistoryRow>>> gallons;

    /**
     * Creates the view model and starts watching the buyer's record and both ledgers.
     *
     * @param authRepository gives the signed-in buyer
     * @param customerRepository the customer store, read only
     */
    @Inject
    public CreditHistoryViewModel(@NonNull AuthRepository authRepository,
            @NonNull CustomerRepository customerRepository) {
        Objects.requireNonNull(authRepository, "authRepository");
        Objects.requireNonNull(customerRepository, "customerRepository");
        String uid = authRepository.currentUid();
        if (uid == null) {
            MutableLiveData<BuyerCreditSummary> none = new MutableLiveData<>();
            this.summary = none;
            this.utang = signedOut();
            this.gallons = signedOut();
            return;
        }
        LiveData<Result<Customer>> customer = customerRepository.observeCustomer(uid);
        this.summary = Transformations.map(customer, result ->
                result == null || !result.isSuccess() || result.getValue() == null
                        ? null : BuyerCreditSummary.from(result.getValue()));
        this.utang = Transformations.map(customerRepository.observeLedger(uid),
                result -> toState(result, HistoryRow::of));
        this.gallons = Transformations.map(customerRepository.observeContainerLedger(uid),
                result -> toState(result, HistoryRow::of));
    }

    /** Returns the balance and gallons summary, or null while loading or when there is no record. */
    @NonNull
    public LiveData<BuyerCreditSummary> getSummary() {
        return summary;
    }

    /** Returns the utang history, newest first. */
    @NonNull
    public LiveData<UiState<List<HistoryRow>>> getUtang() {
        return utang;
    }

    /** Returns the gallons history, newest first. */
    @NonNull
    public LiveData<UiState<List<HistoryRow>>> getGallons() {
        return gallons;
    }

    private static LiveData<UiState<List<HistoryRow>>> signedOut() {
        return new MutableLiveData<>(UiState.error(
                AppError.of(AppError.Kind.NOT_SIGNED_IN, "No signed-in user"), null));
    }

    private static <T> UiState<List<HistoryRow>> toState(Result<List<T>> result,
            Function<T, HistoryRow> mapper) {
        if (result == null) {
            return UiState.loading(null);
        }
        if (!result.isSuccess()) {
            return UiState.error(result.getError(), null);
        }
        List<HistoryRow> rows = new ArrayList<>();
        for (T entry : Objects.requireNonNull(result.getValue(), "entries")) {
            rows.add(mapper.apply(entry));
        }
        rows.sort(NEWEST_FIRST);
        return UiState.success(List.copyOf(rows));
    }
}
