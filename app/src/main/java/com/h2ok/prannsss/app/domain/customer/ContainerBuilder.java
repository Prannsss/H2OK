package com.h2ok.prannsss.app.domain.customer;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Builds lending and taking back station gallons outside of orders (from the customer's profile).
 * Lending charges the deposit per gallon and adds the gallons; returning removes the gallons and
 * refunds the deposit they carry, in cash or off the customer's utang (plan decision D2).
 */
public final class ContainerBuilder {

    private static final String REFUND_NOTE = "Gallon deposit refunded";

    private final Clock clock;

    /**
     * Creates the builder.
     *
     * @param clock supplies the time, required
     */
    public ContainerBuilder(@NonNull Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Lends gallons. The deposit is {@code qty * depositPerGallonCentavos}, paid in cash.
     *
     * @param customer the customer as read, required
     * @param qty how many gallons, at least 1
     * @param depositPerGallonCentavos the station's deposit per gallon, zero or more
     * @return a LEND container entry; the customer holds {@code qty} more gallons and that deposit more
     * @throws CustomerChangeException QTY_NOT_POSITIVE
     */
    @NonNull
    public CustomerChange lend(@NonNull Customer customer, int qty, long depositPerGallonCentavos) {
        Objects.requireNonNull(customer, "customer");
        requirePositive(qty);
        if (depositPerGallonCentavos < 0) {
            throw new IllegalArgumentException("deposit must be >= 0: " + depositPerGallonCentavos);
        }
        long deposit = Math.multiplyExact(depositPerGallonCentavos, (long) qty);
        Instant now = clock.instant();
        Customer after = customer.toBuilder()
                .gallonsHeld(Math.addExact(customer.getGallonsHeld(), qty))
                .depositHeldCentavos(Math.addExact(customer.getDepositHeldCentavos(), deposit))
                .build();
        ContainerEntry entry = ContainerEntry.lend(customer.getId(), qty, deposit, null, now);
        return new CustomerChange(customer, after, List.of(), List.of(entry), 0L);
    }

    /**
     * Takes gallons back and refunds their deposit. The refund is the deposit held divided over
     * the gallons held (so returning every gallon refunds exactly the whole deposit; with one
     * price it equals {@code qty * price}).
     *
     * <p>With {@link RefundMode#OFF_UTANG} the refund lowers the balance, up to the balance, through a
     * PAYMENT credit entry without a payment method; any rest is cash back. With
     * {@link RefundMode#CASH_BACK} the whole refund is cash back and the balance is untouched.
     *
     * @param customer the customer as read, required
     * @param qty how many gallons come back, from 1 to the gallons held
     * @param mode how the deposit is refunded, required
     * @return a RETURN container entry and, for OFF_UTANG on a customer who owes, a PAYMENT entry
     * @throws CustomerChangeException QTY_NOT_POSITIVE or MORE_THAN_HELD
     */
    @NonNull
    public CustomerChange returnGallons(@NonNull Customer customer, int qty, @NonNull RefundMode mode) {
        Objects.requireNonNull(customer, "customer");
        Objects.requireNonNull(mode, "mode");
        requirePositive(qty);
        int held = customer.getGallonsHeld();
        if (qty > held) {
            throw new CustomerChangeException(CustomerChangeException.Problem.MORE_THAN_HELD,
                    "Cannot take back " + qty + " gallons, the customer holds " + held);
        }
        long deposit = customer.getDepositHeldCentavos();
        long refund = qty == held ? deposit : Math.multiplyExact(deposit, (long) qty) / held;
        Instant now = clock.instant();
        long offUtang = 0L;
        if (mode == RefundMode.OFF_UTANG) {
            offUtang = Math.min(refund, Math.max(0L, customer.getBalanceCentavos()));
        }
        Customer base = offUtang > 0 ? customer.withBalanceChange(-offUtang, now) : customer;
        Customer after = base.toBuilder()
                .gallonsHeld(held - qty)
                .depositHeldCentavos(deposit - refund)
                .build();
        List<CreditEntry> credit = new ArrayList<>();
        if (offUtang > 0) {
            credit.add(CreditEntry.payment(customer.getId(), offUtang, null, null, REFUND_NOTE, now));
        }
        ContainerEntry entry = ContainerEntry.returned(customer.getId(), qty, refund, null, now);
        return new CustomerChange(customer, after, credit, List.of(entry), refund - offUtang);
    }

    private static void requirePositive(int qty) {
        if (qty < 1) {
            throw new CustomerChangeException(CustomerChangeException.Problem.QTY_NOT_POSITIVE,
                    "Gallons must be at least 1: " + qty);
        }
    }
}
