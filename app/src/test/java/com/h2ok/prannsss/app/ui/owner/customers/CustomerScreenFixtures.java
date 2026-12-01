package com.h2ok.prannsss.app.ui.owner.customers;

import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

/** Shared customers and a fixed clock for the customer screen tests and previews. */
public final class CustomerScreenFixtures {

    /** The moment every test runs at. */
    public static final Instant NOW = Instant.parse("2026-12-01T09:30:00Z");
    /** A fixed clock at {@link #NOW}. */
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    /** When the sample customers joined. */
    public static final Instant JOINED = Instant.parse("2026-09-12T03:00:00Z");
    /** The station deposit per gallon of the default settings. */
    public static final long DEPOSIT = 15_000L;
    /** A mobile number the samples share. */
    public static final PhoneNumber MARIA_MOBILE = PhoneNumber.parse("0912 345 6789");

    private CustomerScreenFixtures() {
    }

    /** A walk-in customer with utang on, a ₱500 limit and the given id, name and balance. */
    public static Customer walkIn(String id, String name, long balance) {
        return Customer.builder().id(id).name(name).mobile(MARIA_MOBILE).creditEnabled(true)
                .creditLimitCentavos(50_000L).balanceCentavos(balance).createdAt(JOINED)
                .owingSince(balance > 0 ? Instant.parse("2026-11-19T03:00:00Z") : null).build();
    }

    /** Same as {@link #walkIn} but with an app account. */
    public static Customer buyer(String id, String name, long balance) {
        return walkIn(id, name, balance).toBuilder().uid("uid-" + id).build();
    }

    /** The customer holding gallons with their deposit. */
    public static Customer holding(Customer customer, int gallons, long deposit) {
        return customer.toBuilder().gallonsHeld(gallons).depositHeldCentavos(deposit).build();
    }

    /** A customer with a limit of ₱100.00 and the given balance, to test the Near and Limit chips. */
    public static Customer withLimit100(String id, long balance) {
        return walkIn(id, "Customer " + id, balance).toBuilder().creditLimitCentavos(10_000L).build();
    }
}
