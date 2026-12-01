package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;

import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import org.junit.Test;

import java.time.Instant;
import java.util.List;

/** Stage 7 behaviour of {@link CustomerSearch}: clean spacing, Title Case names, mobile digits, hidden links. */
public class CustomerSearchSpacingTest {

    private static final Instant T = Instant.parse("2026-12-01T08:00:00Z");
    private static final Customer MARIA = Customer.create("Maria Dela Cruz",
            PhoneNumber.parse("0912 345 6789"), true, 50_000L, T).withId("c1");
    private static final Customer PEDRO = Customer.create("Pedro Peña",
            PhoneNumber.parse("0928 111 2222"), false, 0L, T).withId("c2");
    private static final List<Customer> ALL = List.of(MARIA, PEDRO);

    @Test
    public void queryAndNamesAreMatchedIgnoringExtraSpacesAndCase() {
        assertEquals(List.of(MARIA), CustomerSearch.filter(ALL, "  maria    dela  CRUZ "));
        assertEquals(List.of(MARIA), CustomerSearch.filter(ALL, "dela\tcruz"));
    }

    @Test
    public void findsNamesWithAccentedLetters() {
        assertEquals(List.of(PEDRO), CustomerSearch.filter(ALL, "peña"));
        assertEquals(List.of(PEDRO), CustomerSearch.filter(ALL, "PEÑA"));
    }

    @Test
    public void mobileFindsEveryFormOfTheSameNumber() {
        assertEquals(List.of(MARIA), CustomerSearch.filter(ALL, "+63 912 345 6789"));
        assertEquals(List.of(MARIA), CustomerSearch.filter(ALL, "09123456789"));
        assertEquals(List.of(MARIA), CustomerSearch.filter(ALL, "912-345"));
        assertEquals(List.of(MARIA), CustomerSearch.filter(ALL, "6789"));
    }

    @Test
    public void linkedWalkInRecordsAreHidden() {
        Customer linked = MARIA.toBuilder().linkedInto("b1").build();
        assertEquals(List.of(PEDRO), CustomerSearch.filter(List.of(linked, PEDRO), ""));
        assertEquals(List.of(), CustomerSearch.filter(List.of(linked, PEDRO), "maria"));
        assertEquals(List.of(PEDRO), CustomerSearch.visible(List.of(linked, PEDRO)));
    }
}
