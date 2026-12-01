package com.h2ok.prannsss.app.domain.customer;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Customer;

import java.time.Clock;
import java.util.List;
import java.util.Objects;

/**
 * Closes a customer's utang (plan decision D8). Only a fully paid utang (balance 0) can be closed.
 * Closing removes the customer from the Utang ledger list and keeps their history; a new utang
 * charge reopens it ({@link Customer#withBalanceChange}).
 */
public final class CloseUtang {

    private final Clock clock;

    /**
     * Creates the builder.
     *
     * @param clock supplies the time, required
     */
    public CloseUtang(@NonNull Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Builds the closing.
     *
     * @param customer the customer as read, required
     * @return a change without ledger entries whose customer has {@code utangClosedAt} set
     * @throws CustomerChangeException BALANCE_NOT_ZERO or ALREADY_CLOSED
     */
    @NonNull
    public CustomerChange build(@NonNull Customer customer) {
        Objects.requireNonNull(customer, "customer");
        if (customer.getBalanceCentavos() != 0L) {
            throw new CustomerChangeException(CustomerChangeException.Problem.BALANCE_NOT_ZERO,
                    "Utang can be closed only at zero, the balance is " + customer.getBalanceCentavos());
        }
        if (customer.getUtangClosedAt() != null) {
            throw new CustomerChangeException(CustomerChangeException.Problem.ALREADY_CLOSED,
                    "The utang is already closed");
        }
        Customer after = customer.toBuilder().utangClosedAt(clock.instant()).owingSince(null).build();
        return new CustomerChange(customer, after, List.of(), List.of(), 0L);
    }
}
