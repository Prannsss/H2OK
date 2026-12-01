package com.h2ok.prannsss.app.ui.owner.orders;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Money;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.CashTender;
import com.h2ok.prannsss.app.domain.CreditCheck;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.Settlement;
import com.h2ok.prannsss.app.domain.order.OrderTransitions;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * State and actions of the Complete sheet: how the payment is settled (cash with an optional
 * change helper, utang with the credit check, or already paid by a demo e-wallet) and completing
 * the order. An utang order over the limit is blocked until the owner collects cash instead.
 */
@HiltViewModel
public class CompleteViewModel extends ViewModel {

    private final OwnerOrderActions actions;
    private final MediatorLiveData<UiState<CompleteState>> state = new MediatorLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<OrderNotice>> outcomes = new MutableLiveData<>();
    private final MutableLiveData<String> customerId = new MutableLiveData<>();

    @Nullable
    private Result<Order> latestOrder;
    @Nullable
    private Result<Catalog> latestCatalog;
    @Nullable
    private Result<Customer> latestCustomer;
    private String cashText = "";
    private boolean switchedToCash;

    /**
     * Creates the view model and starts following the order, the catalog and the customer.
     *
     * @param handle holds the order id
     * @param orders where the order lives
     * @param catalog where the recipes live (stock is deducted by them)
     * @param customers where the customer's balance and limit live
     * @param actions the owner's order actions
     */
    @Inject
    public CompleteViewModel(@NonNull SavedStateHandle handle, @NonNull OrderRepository orders,
            @NonNull CatalogRepository catalog, @NonNull CustomerRepository customers,
            @NonNull OwnerOrderActions actions) {
        Objects.requireNonNull(handle, "handle");
        this.actions = Objects.requireNonNull(actions, "actions");
        String id = handle.get(OrderFormViewModel.ARG_ORDER_ID);
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Complete needs the argument "
                    + OrderFormViewModel.ARG_ORDER_ID);
        }
        state.setValue(UiState.loading(null));
        state.addSource(Objects.requireNonNull(orders, "orders").observeOrder(id), result -> {
            latestOrder = result;
            if (result.isSuccess()) {
                String customer = Objects.requireNonNull(result.getValue()).getCustomerId();
                if (customer != null && !customer.equals(customerId.getValue())) {
                    latestCustomer = null;
                    customerId.setValue(customer);
                }
            }
            publish();
        });
        state.addSource(Objects.requireNonNull(catalog, "catalog").observeCatalog(), result -> {
            latestCatalog = result;
            publish();
        });
        state.addSource(Transformations.switchMap(customerId,
                Objects.requireNonNull(customers, "customers")::observeCustomer), result -> {
                    latestCustomer = result;
                    publish();
                });
    }

    /**
     * Returns what the sheet shows.
     *
     * @return live state: loading, the settlement choices, or an error
     */
    @NonNull
    public LiveData<UiState<CompleteState>> getState() {
        return state;
    }

    /**
     * Tells whether the order is being completed.
     *
     * @return live flag
     */
    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /**
     * Returns the outcome of completing, once: the success message or why it failed.
     *
     * @return live events
     */
    @NonNull
    public LiveData<ConsumableEvent<OrderNotice>> getOutcomes() {
        return outcomes;
    }

    /**
     * Sets the cash the owner typed.
     *
     * @param text the typed peso amount, may be blank
     */
    public void setCashText(@NonNull String text) {
        cashText = Objects.requireNonNull(text, "text");
        publish();
    }

    /**
     * Fills the cash with a chip amount.
     *
     * @param centavos the amount, normally from {@link CompleteState#getQuickAmounts()}
     */
    public void selectQuickAmount(long centavos) {
        cashText = centavos % Money.CENTAVOS_PER_PESO == 0L
                ? String.valueOf(centavos / Money.CENTAVOS_PER_PESO) : PesoFormatter.formatPlain(centavos);
        publish();
    }

    /** Collects an utang order in cash instead of charging the customer's balance. */
    public void collectCashInstead() {
        switchedToCash = true;
        publish();
    }

    /** Goes back to charging an utang order to the customer's balance. */
    public void chargeToUtangInstead() {
        switchedToCash = false;
        cashText = "";
        publish();
    }

    /**
     * Tells whether the owner changed anything since the sheet opened, so closing it should ask.
     *
     * @return true when cash was typed or the payment was switched
     */
    public boolean isDirty() {
        return switchedToCash || !cashText.trim().isEmpty();
    }

    /** Completes the order with the current choice. Does nothing unless it can be completed. */
    public void complete() {
        UiState<CompleteState> current = state.getValue();
        Result<Catalog> catalog = latestCatalog;
        if (current == null || current.getData() == null || catalog == null || !catalog.isSuccess()
                || Boolean.TRUE.equals(saving.getValue())) {
            return;
        }
        CompleteState shown = current.getData();
        if (!shown.canComplete()) {
            return;
        }
        saving.setValue(true);
        actions.complete(shown.getOrder(), Objects.requireNonNull(catalog.getValue()),
                shown.getCustomer(), settlementOf(shown), notice -> {
                    saving.setValue(false);
                    outcomes.setValue(new ConsumableEvent<>(notice));
                });
    }

    private static Settlement settlementOf(CompleteState shown) {
        switch (shown.getMode()) {
            case CASH:
                return Settlement.cash(shown.getCashCentavos());
            case UTANG:
                return Settlement.utang();
            case ALREADY_PAID:
                return Settlement.alreadyPaid();
            default:
                throw new IllegalStateException("Unknown mode " + shown.getMode());
        }
    }

    private void publish() {
        Result<Order> orderResult = latestOrder;
        Result<Catalog> catalogResult = latestCatalog;
        Result<Customer> customerResult = latestCustomer;
        AppError failure = firstFailure(orderResult, catalogResult, customerResult);
        if (failure != null) {
            state.setValue(UiState.error(failure, null));
            return;
        }
        if (orderResult == null || catalogResult == null || customerResult == null) {
            return;
        }
        state.setValue(UiState.success(build(Objects.requireNonNull(orderResult.getValue()),
                Objects.requireNonNull(customerResult.getValue()))));
    }

    @Nullable
    private static AppError firstFailure(@Nullable Result<?>... results) {
        for (Result<?> result : results) {
            if (result != null && !result.isSuccess()) {
                return result.getError();
            }
        }
        return null;
    }

    private CompleteState build(Order order, Customer customer) {
        long total = order.getTotalCentavos();
        PaymentMethod method = order.getPaymentMethod();
        CompleteState.Mode mode;
        if (method.isDemo()) {
            mode = CompleteState.Mode.ALREADY_PAID;
        } else if (method == PaymentMethod.UTANG && !switchedToCash) {
            mode = CompleteState.Mode.UTANG;
        } else {
            mode = CompleteState.Mode.CASH;
        }
        CashTender tender = new CashTender(total);
        Long cash = parseCash(cashText);
        long shortfall = cash == null ? 0L : tender.shortfall(cash);
        long change = cash == null || shortfall > 0L ? 0L : tender.change(cash);
        CreditCheck check = method == PaymentMethod.UTANG ? CreditCheck.evaluate(customer, total) : null;
        boolean completable = OrderTransitions.canMove(order, Role.OWNER, OrderStatus.COMPLETED);
        boolean can;
        switch (mode) {
            case CASH:
                boolean blank = cashText.trim().isEmpty();
                can = completable && (blank || (cash != null && shortfall == 0L));
                break;
            case UTANG:
                can = completable && check != null && check.isAllowed();
                break;
            default:
                can = completable;
                break;
        }
        List<Long> quick = tender.quickAmounts();
        return new CompleteState(order, customer, mode, cashText, cash, quick, change, shortfall,
                check, switchedToCash && method == PaymentMethod.UTANG, can);
    }

    @Nullable
    private static Long parseCash(String text) {
        if (text.trim().isEmpty()) {
            return null;
        }
        try {
            return Money.parse(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
