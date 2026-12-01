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
 * Builds the linking of a walk-in record into an app buyer (plan decision D4). The walk-in's utang,
 * deposit and gallons move to the buyer through ledger entries on both sides, with the note
 * {@value #MOVED_NOTE} on the utang entries, and the walk-in is marked {@code linkedInto} the buyer
 * so it is hidden. The walk-in's past orders stay on the walk-in id and are shown in the buyer's
 * history by the repository (see {@code observeCustomerOrders}). A deposit without gallons cannot be
 * written to the container ledger and stays on the walk-in record.
 */
public final class LinkBuilder {

    /** The note of the utang entries written by a link. */
    public static final String MOVED_NOTE = "Moved from walk-in record";

    private final Clock clock;

    /**
     * Creates the builder.
     *
     * @param clock supplies the time, required
     */
    public LinkBuilder(@NonNull Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Builds the link.
     *
     * @param walkIn the walk-in customer as read, required
     * @param buyer the app buyer as read, required
     * @return what to write on both customers
     * @throws CustomerChangeException ALREADY_LINKED when either is already linked, NOT_A_MATCH when
     *         {@link LinkMatcher#isMatch} is false
     */
    @NonNull
    public LinkChange build(@NonNull Customer walkIn, @NonNull Customer buyer) {
        Objects.requireNonNull(walkIn, "walkIn");
        Objects.requireNonNull(buyer, "buyer");
        if (walkIn.isLinked() || buyer.isLinked()) {
            throw new CustomerChangeException(CustomerChangeException.Problem.ALREADY_LINKED,
                    "One of the records is already linked");
        }
        if (!LinkMatcher.isMatch(walkIn, buyer)) {
            throw new CustomerChangeException(CustomerChangeException.Problem.NOT_A_MATCH,
                    "The walk-in and the buyer do not have the same mobile number and name");
        }
        Instant now = clock.instant();
        long balance = walkIn.getBalanceCentavos();
        int gallons = walkIn.getGallonsHeld();
        long deposit = gallons > 0 ? walkIn.getDepositHeldCentavos() : 0L;

        List<CreditEntry> walkInCredit = new ArrayList<>();
        List<CreditEntry> buyerCredit = new ArrayList<>();
        List<ContainerEntry> walkInContainers = new ArrayList<>();
        List<ContainerEntry> buyerContainers = new ArrayList<>();

        Customer walkInAfter = walkIn;
        Customer buyerAfter = buyer;
        if (balance != 0) {
            walkInCredit.add(CreditEntry.adjust(walkIn.getId(), Math.negateExact(balance), null, MOVED_NOTE, now));
            buyerCredit.add(CreditEntry.adjust(buyer.getId(), balance, null, MOVED_NOTE, now));
            walkInAfter = walkInAfter.withBalanceChange(Math.negateExact(balance), now);
            buyerAfter = buyerAfter.withBalanceChange(balance, now);
        }
        if (gallons > 0) {
            walkInContainers.add(ContainerEntry.returned(walkIn.getId(), gallons, deposit, null, now));
            buyerContainers.add(ContainerEntry.lend(buyer.getId(), gallons, deposit, null, now));
            walkInAfter = walkInAfter.toBuilder().gallonsHeld(0)
                    .depositHeldCentavos(Math.subtractExact(walkIn.getDepositHeldCentavos(), deposit)).build();
            buyerAfter = buyerAfter.toBuilder()
                    .gallonsHeld(Math.addExact(buyer.getGallonsHeld(), gallons))
                    .depositHeldCentavos(Math.addExact(buyer.getDepositHeldCentavos(), deposit)).build();
        }
        walkInAfter = walkInAfter.toBuilder().linkedInto(buyer.getId()).build();
        return new LinkChange(new CustomerChange(walkIn, walkInAfter, walkInCredit, walkInContainers, 0L),
                new CustomerChange(buyer, buyerAfter, buyerCredit, buyerContainers, 0L));
    }
}
