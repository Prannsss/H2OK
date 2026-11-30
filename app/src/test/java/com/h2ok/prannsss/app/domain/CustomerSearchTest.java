package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;

import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import org.junit.Test;

import java.time.Instant;
import java.util.List;

public class CustomerSearchTest {

    private static final Instant T = Instant.parse("2026-11-30T08:00:00Z");
    private static final Customer ANA = Customer.of("1", "Ana Reyes", PhoneNumber.parse("0917 123 4567"), true,
            50_000L, 0L, 0L, 0, T);
    private static final Customer BEN = Customer.of("2", "Ben Cruz", PhoneNumber.parse("09281234567"), true,
            50_000L, 0L, 0L, 0, T);
    private static final Customer NO_PHONE = Customer.of("3", "Carla", null, false, 0L, 0L, 0L, 0, T);
    private static final List<Customer> ALL = List.of(ANA, BEN, NO_PHONE);

    @Test
    public void blankQueryKeepsEveryone() {
        assertEquals(ALL, CustomerSearch.filter(ALL, "  "));
        assertEquals(ALL, CustomerSearch.filter(ALL, null));
    }

    @Test
    public void matchesNameIgnoringCase() {
        assertEquals(List.of(ANA), CustomerSearch.filter(ALL, "rEyes"));
    }

    @Test
    public void matchesMobileInAnyFormat() {
        assertEquals(List.of(ANA), CustomerSearch.filter(ALL, "0917"));
        assertEquals(List.of(ANA), CustomerSearch.filter(ALL, "917 123"));
        assertEquals(List.of(BEN), CustomerSearch.filter(ALL, "+63 928"));
    }

    @Test
    public void noMatchGivesEmptyList() {
        assertEquals(List.of(), CustomerSearch.filter(ALL, "zzz"));
    }
}
