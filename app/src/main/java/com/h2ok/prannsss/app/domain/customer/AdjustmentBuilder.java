package com.h2ok.prannsss.app.domain.customer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.CreditAdjustReason;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.text.TextNormalizer;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Builds a manual adjustment of what a customer owes (plan decision D7). The owner picks a reason
 * (Correction, Forgiven, Returned item, Other), the amount and the direction; the balance can never
 * go below 0. The reason Other needs a note.
 */
public final class AdjustmentBuilder {

    private final Clock clock;

    /**
     * Creates the builder.
     *
     * @param clock supplies the time, required
     */
    public AdjustmentBuilder(@NonNull Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Builds an adjustment.
     *
     * @param customer the customer as read, required
     * @param reason why, required
     * @param deltaCentavos the signed change in what is owed: positive raises it, negative lowers it
     * @param note what the owner wrote, may be null or blank except for OTHER; its spacing is cleaned
     * @return the ADJUST credit entry and the customer with the new balance
     * @throws CustomerChangeException AMOUNT_ZERO, NOTE_REQUIRED, NOTE_TOO_LONG or BELOW_ZERO
     */
    @NonNull
    public CustomerChange build(@NonNull Customer customer, @NonNull CreditAdjustReason reason,
            long deltaCentavos, @Nullable String note) {
        Objects.requireNonNull(customer, "customer");
        Objects.requireNonNull(reason, "reason");
        if (deltaCentavos == 0) {
            throw new CustomerChangeException(CustomerChangeException.Problem.AMOUNT_ZERO,
                    "The adjustment must not be zero");
        }
        String clean = note == null ? "" : TextNormalizer.singleLine(note);
        if (reason == CreditAdjustReason.OTHER && clean.isEmpty()) {
            throw new CustomerChangeException(CustomerChangeException.Problem.NOTE_REQUIRED,
                    "A note is required for the reason OTHER");
        }
        if (clean.length() > CreditEntry.MAX_NOTE_LENGTH) {
            throw new CustomerChangeException(CustomerChangeException.Problem.NOTE_TOO_LONG,
                    "The note is longer than " + CreditEntry.MAX_NOTE_LENGTH + " characters");
        }
        long next = Math.addExact(customer.getBalanceCentavos(), deltaCentavos);
        if (next < 0) {
            throw new CustomerChangeException(CustomerChangeException.Problem.BELOW_ZERO,
                    "The balance cannot go below zero");
        }
        Instant now = clock.instant();
        CreditEntry entry = CreditEntry.ownerAdjust(customer.getId(), deltaCentavos, reason,
                clean.isEmpty() ? defaultNote(reason) : clean, now);
        return new CustomerChange(customer, customer.withBalanceChange(deltaCentavos, now), List.of(entry),
                List.of(), 0L);
    }

    private static String defaultNote(CreditAdjustReason reason) {
        switch (reason) {
            case CORRECTION:
                return "Correction";
            case FORGIVEN:
                return "Forgiven";
            case RETURNED_ITEM:
                return "Returned item";
            default:
                return "Other";
        }
    }
}
