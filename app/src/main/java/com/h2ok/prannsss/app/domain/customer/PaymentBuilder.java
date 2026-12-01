package com.h2ok.prannsss.app.domain.customer;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.DemoReference;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Builds the recording of a payment on a customer's utang: partial or full, in cash or with a
 * GCash or Maya demo payment. A payment larger than the balance is refused (plan decision D1), so
 * the sheet offers the full balance as the most.
 */
public final class PaymentBuilder {

    private final Clock clock;
    private final Random random;

    /**
     * Creates the builder.
     *
     * @param clock supplies the time, required
     * @param random supplies the demo payment reference, required
     */
    public PaymentBuilder(@NonNull Clock clock, @NonNull Random random) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.random = Objects.requireNonNull(random, "random");
    }

    /**
     * Builds a payment.
     *
     * @param customer the customer as read, required
     * @param amountCentavos the amount paid, above zero and at most the balance
     * @param method CASH, GCASH or MAYA; the e-wallets get a demo reference like {@code GC-DEMO-AB12CD}
     * @return the PAYMENT credit entry (negative amount) and the customer with the lower balance
     * @throws CustomerChangeException AMOUNT_NOT_POSITIVE, NOTHING_OWED or OVER_BALANCE
     * @throws IllegalArgumentException if the method is UTANG
     */
    @NonNull
    public CustomerChange build(@NonNull Customer customer, long amountCentavos, @NonNull PaymentMethod method) {
        Objects.requireNonNull(customer, "customer");
        Objects.requireNonNull(method, "method");
        if (method == PaymentMethod.UTANG) {
            throw new IllegalArgumentException("UTANG is not a way to pay utang");
        }
        if (amountCentavos <= 0) {
            throw new CustomerChangeException(CustomerChangeException.Problem.AMOUNT_NOT_POSITIVE,
                    "The payment must be above zero: " + amountCentavos);
        }
        long balance = customer.getBalanceCentavos();
        if (balance <= 0) {
            throw new CustomerChangeException(CustomerChangeException.Problem.NOTHING_OWED,
                    "The customer owes nothing");
        }
        if (amountCentavos > balance) {
            throw new CustomerChangeException(CustomerChangeException.Problem.OVER_BALANCE,
                    "The payment " + amountCentavos + " is more than the balance " + balance);
        }
        Instant now = clock.instant();
        String ref = method.isDemo() ? DemoReference.generate(method, random) : null;
        CreditEntry entry = CreditEntry.payment(customer.getId(), amountCentavos, method, ref, null, now);
        Customer after = customer.withBalanceChange(-amountCentavos, now);
        return new CustomerChange(customer, after, List.of(entry), List.of(), 0L);
    }
}
