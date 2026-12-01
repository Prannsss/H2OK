package com.h2ok.prannsss.app.domain.customer;

import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

/** Shared builders for the customer domain tests. */
final class CustomerFixtures {

    static final Instant EARLIER = Instant.parse("2026-11-01T08:00:00Z");
    static final Instant NOW = Instant.parse("2026-12-01T09:30:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    static final long DEPOSIT = 15_000L;
    static final PhoneNumber MOBILE = PhoneNumber.parse("0912 345 6789");

    private CustomerFixtures() {
    }

    /** A walk-in customer with utang on, a PHP 500 limit and the given balance. */
    static Customer walkIn(String id, String name, long balance) {
        return Customer.builder().id(id).name(name).mobile(MOBILE).creditEnabled(true)
                .creditLimitCentavos(50_000L).balanceCentavos(balance).createdAt(EARLIER)
                .owingSince(balance > 0 ? EARLIER : null).build();
    }

    /** Same as {@link #walkIn} but with an app account. */
    static Customer buyer(String id, String name, long balance) {
        return walkIn(id, name, balance).toBuilder().uid("uid-" + id).build();
    }

    static Customer withGallons(Customer c, int gallons, long deposit) {
        return c.toBuilder().gallonsHeld(gallons).depositHeldCentavos(deposit).build();
    }
}
