package com.h2ok.prannsss.app.ui.owner.counter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Money;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.CashTender;
import com.h2ok.prannsss.app.domain.ChangeCalculator;
import com.h2ok.prannsss.app.domain.CreditCheck;
import com.h2ok.prannsss.app.domain.CreditRefusedException;
import com.h2ok.prannsss.app.domain.NotOfferedException;
import com.h2ok.prannsss.app.domain.Payment;
import com.h2ok.prannsss.app.domain.SaleBuilder;
import com.h2ok.prannsss.app.domain.SaleDraft;
import com.h2ok.prannsss.app.domain.customer.CustomerChangeException;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * State and actions of the payment sheet: the payment method, the cash typed or the customer
 * chosen for utang, and charging the sale. A sale works offline: the repository keeps the
 * temporary number until the app is online again.
 */
@HiltViewModel
public class PaymentViewModel extends ViewModel {

    private static final long PESO_CENTAVOS = Money.CENTAVOS_PER_PESO;

    private final OrderRepository orderRepository;
    private final SaleBuilder saleBuilder;
    private final MutableLiveData<PaymentState> state = new MutableLiveData<>();
    private final MutableLiveData<Boolean> charging = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<SaleMessage>> failures = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<Order>> completed = new MutableLiveData<>();

    @Nullable
    private SaleContext context;
    private PaymentMethod method = PaymentMethod.CASH;
    private String cashText = "";
    @Nullable
    private Customer customer;
    private int borrowedGallons;
    private int pendingBorrow;

    /**
     * Creates the view model.
     *
     * @param orderRepository saves the sale
     * @param saleBuilder turns the cart and payment into a sale
     */
    @Inject
    public PaymentViewModel(@NonNull OrderRepository orderRepository,
            @NonNull SaleBuilder saleBuilder) {
        this.orderRepository = Objects.requireNonNull(orderRepository, "orderRepository");
        this.saleBuilder = Objects.requireNonNull(saleBuilder, "saleBuilder");
    }

    /**
     * Starts the payment for a cart. Later calls are ignored, so a rotation keeps what was typed.
     *
     * @param saleContext the cart, catalog, fees and total
     */
    public void start(@NonNull SaleContext saleContext) {
        if (context == null) {
            context = Objects.requireNonNull(saleContext, "saleContext");
            recompute();
        }
    }

    /** Returns true once {@link #start} has been called. */
    public boolean isStarted() {
        return context != null;
    }

    /** Returns the sheet state; nothing is emitted before {@link #start}. */
    @NonNull
    public LiveData<PaymentState> getState() {
        return state;
    }

    /** Returns true while the sale is being saved. */
    @NonNull
    public LiveData<Boolean> getCharging() {
        return charging;
    }

    /** Returns one-shot reasons why a sale failed. */
    @NonNull
    public LiveData<ConsumableEvent<SaleMessage>> getFailures() {
        return failures;
    }

    /** Returns the saved order once a sale went through, once. */
    @NonNull
    public LiveData<ConsumableEvent<Order>> getCompleted() {
        return completed;
    }

    /**
     * Chooses how the sale is paid.
     *
     * @param newMethod cash, GCash, Maya or utang
     */
    public void selectMethod(@NonNull PaymentMethod newMethod) {
        method = Objects.requireNonNull(newMethod, "newMethod");
        recompute();
    }

    /**
     * Sets the cash text the owner typed.
     *
     * @param text the typed peso amount, may be blank
     */
    public void setCashText(@NonNull String text) {
        cashText = Objects.requireNonNull(text, "text");
        recompute();
    }

    /**
     * Sets the cash from an amount field.
     *
     * @param centavos the amount typed, or null while the field is empty
     */
    public void setCashAmount(@Nullable Long centavos) {
        cashText = centavos == null ? "" : PesoFormatter.formatPlain(centavos);
        recompute();
    }

    /**
     * Fills the cash with a quick amount.
     *
     * @param centavos the amount, normally from {@link PaymentState#getQuickAmounts()}
     */
    public void selectQuickAmount(long centavos) {
        cashText = centavos % PESO_CENTAVOS == 0L
                ? String.valueOf(centavos / PESO_CENTAVOS) : PesoFormatter.formatPlain(centavos);
        recompute();
    }

    /**
     * Chooses the customer whose utang pays for the sale.
     *
     * @param chosen the customer
     */
    public void selectCustomer(@NonNull Customer chosen) {
        customer = Objects.requireNonNull(chosen, "chosen");
        if (pendingBorrow > 0) {
            borrowedGallons = Math.min(pendingBorrow, maxBorrowedGallons());
            pendingBorrow = 0;
        }
        recompute();
    }

    /**
     * Sets how many station gallons are borrowed with this sale. Borrowing needs a customer, for
     * any payment method: with none chosen the request is remembered, nothing is borrowed yet and
     * false is returned so the screen opens the customer picker. Choosing the customer then
     * applies it.
     *
     * @param gallons the wanted gallons, clamped to 0 up to the refilled containers in the cart
     * @return false when a customer must be chosen first, true when the number was applied
     */
    public boolean setBorrowedGallons(int gallons) {
        int wanted = Math.max(0, Math.min(gallons, maxBorrowedGallons()));
        if (wanted > 0 && customer == null) {
            pendingBorrow = wanted;
            recompute();
            return false;
        }
        pendingBorrow = 0;
        borrowedGallons = wanted;
        recompute();
        return true;
    }

    /** Charges the sale with the current choice. Does nothing unless {@link PaymentState#canCharge()}. */
    public void charge() {
        PaymentState current = state.getValue();
        SaleContext sale = context;
        if (current == null || sale == null || !current.canCharge() || isCharging()) {
            return;
        }
        SaleDraft draft;
        try {
            draft = saleBuilder.build(sale.getCart(), sale.getCatalog(), sale.getFees(),
                    toPayment(current));
        } catch (CreditRefusedException e) {
            failures.setValue(new ConsumableEvent<>(
                    e.getCheck().getOutcome() == CreditCheck.Outcome.CREDIT_OFF
                            ? SaleMessage.CREDIT_OFF : SaleMessage.OVER_LIMIT));
            return;
        } catch (ChangeCalculator.InsufficientCashException e) {
            failures.setValue(new ConsumableEvent<>(SaleMessage.NOT_ENOUGH_CASH));
            return;
        } catch (NotOfferedException e) {
            failures.setValue(new ConsumableEvent<>(SaleMessage.NOT_OFFERED));
            return;
        } catch (CustomerChangeException e) {
            failures.setValue(new ConsumableEvent<>(SaleMessage.BORROW_NEEDS_CUSTOMER));
            return;
        } catch (IllegalArgumentException e) {
            failures.setValue(new ConsumableEvent<>(
                    borrowedGallons > maxBorrowedGallons()
                            ? SaleMessage.BORROW_TOO_MANY : SaleMessage.EMPTY_CART));
            return;
        }
        charging.setValue(true);
        orderRepository.recordSale(draft, result -> {
            charging.setValue(false);
            if (result.isSuccess()) {
                completed.setValue(new ConsumableEvent<>(
                        Objects.requireNonNull(result.getValue(), "order")));
            } else {
                failures.setValue(new ConsumableEvent<>(SaleMessage.SAVE_FAILED));
            }
        });
    }

    /**
     * Tells whether the owner changed anything since the sheet opened, so closing it should ask.
     *
     * @return true when the method, cash or customer differs from the start
     */
    public boolean isDirty() {
        return method != PaymentMethod.CASH || !cashText.trim().isEmpty() || customer != null
                || borrowedGallons > 0;
    }

    private boolean isCharging() {
        return Boolean.TRUE.equals(charging.getValue());
    }

    private Payment toPayment(PaymentState current) {
        Payment payment;
        switch (current.getMethod()) {
            case CASH:
                payment = Payment.cash(Objects.requireNonNull(current.getCashCentavos(), "cash"));
                break;
            case UTANG:
                payment = Payment.utang(Objects.requireNonNull(current.getCustomer(), "customer"));
                break;
            case GCASH:
            case MAYA:
                payment = Payment.eWallet(current.getMethod());
                break;
            default:
                throw new IllegalStateException("Unknown payment method " + current.getMethod());
        }
        int borrowed = current.getBorrowedGallons();
        if (borrowed > 0) {
            Customer buyer = Objects.requireNonNull(current.getCustomer(), "customer");
            if (current.getMethod() != PaymentMethod.UTANG) {
                payment = payment.forCustomer(buyer);
            }
            payment = payment.withBorrowedGallons(borrowed);
        }
        return payment;
    }

    private int maxBorrowedGallons() {
        return context == null ? 0 : context.getRefilledContainers();
    }

    private void recompute() {
        SaleContext sale = context;
        if (sale == null) {
            return;
        }
        long deposit = Math.multiplyExact(sale.getDepositPerGallonCentavos(), (long) borrowedGallons);
        long total = Math.addExact(sale.getTotalCentavos(), deposit);
        CashTender tender = new CashTender(total);
        Long cash = parseCash(cashText);
        long change = 0L;
        long shortfall = 0L;
        if (cash != null) {
            shortfall = tender.shortfall(cash);
            change = shortfall == 0L ? tender.change(cash) : 0L;
        }
        CreditCheck check = customer == null ? null : CreditCheck.evaluate(customer, total);
        boolean can;
        switch (method) {
            case CASH:
                can = cash != null && shortfall == 0L;
                break;
            case UTANG:
                can = check != null && check.isAllowed();
                break;
            default:
                can = true;
                break;
        }
        if (borrowedGallons > 0 && customer == null) {
            can = false;
        }
        List<Long> quick = tender.quickAmounts();
        state.setValue(new PaymentState(method, total, cashText, cash, quick, change, shortfall,
                customer, check, can, borrowedGallons, maxBorrowedGallons(),
                sale.getDepositPerGallonCentavos()));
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
