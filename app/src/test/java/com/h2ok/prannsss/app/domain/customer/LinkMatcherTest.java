package com.h2ok.prannsss.app.domain.customer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import org.junit.Test;

import java.util.List;

public class LinkMatcherTest {

    private static final Customer WALK_IN = CustomerFixtures.walkIn("w1", "Maria Dela Cruz", 10_000L);
    private static final Customer BUYER = CustomerFixtures.buyer("b1", "Maria Dela Cruz", 0L);

    @Test
    public void sameMobileAndNameMatch() {
        assertTrue(LinkMatcher.isMatch(WALK_IN, BUYER));
    }

    @Test
    public void namesMatchInTitleCaseWhateverTheSpacingAndCase() {
        Customer messy = WALK_IN.toBuilder().name("  maria   DELA  cruz ").build();
        assertTrue(LinkMatcher.isMatch(messy, BUYER));
    }

    @Test
    public void mobileMatchesWhateverTheTypedFormat() {
        Customer other = WALK_IN.toBuilder().mobile(PhoneNumber.parseFlexible("+63 912-345-6789")).build();
        assertTrue(LinkMatcher.isMatch(other, BUYER));
    }

    @Test
    public void differentMobileDoesNotMatch() {
        Customer other = WALK_IN.toBuilder().mobile(PhoneNumber.parse("09999999999")).build();
        assertFalse(LinkMatcher.isMatch(other, BUYER));
    }

    @Test
    public void differentNameDoesNotMatch() {
        Customer other = WALK_IN.toBuilder().name("Maria Santos").build();
        assertFalse(LinkMatcher.isMatch(other, BUYER));
    }

    @Test
    public void noMobileDoesNotMatch() {
        Customer none = WALK_IN.toBuilder().mobile(null).build();
        assertFalse(LinkMatcher.isMatch(none, BUYER.toBuilder().mobile(null).build()));
    }

    @Test
    public void twoWalkInsOrTwoBuyersDoNotMatch() {
        assertFalse(LinkMatcher.isMatch(WALK_IN, WALK_IN.toBuilder().id("w2").build()));
        assertFalse(LinkMatcher.isMatch(BUYER, BUYER.toBuilder().id("b2").build()));
    }

    @Test
    public void swappedRolesDoNotMatch() {
        assertFalse(LinkMatcher.isMatch(BUYER, WALK_IN));
    }

    @Test
    public void linkedRecordsDoNotMatch() {
        assertFalse(LinkMatcher.isMatch(WALK_IN.toBuilder().linkedInto("b9").build(), BUYER));
    }

    @Test
    public void candidatesForABuyerAreTheMatchingWalkIns() {
        Customer second = WALK_IN.toBuilder().id("w2").build();
        Customer unrelated = CustomerFixtures.walkIn("w3", "Pedro Santos", 0L);
        List<Customer> found = LinkMatcher.candidates(BUYER, List.of(WALK_IN, unrelated, second, BUYER));
        assertEquals(List.of(WALK_IN, second), found);
    }

    @Test
    public void candidatesForAWalkInAreTheMatchingBuyers() {
        Customer unrelated = CustomerFixtures.buyer("b2", "Pedro Santos", 0L);
        List<Customer> found = LinkMatcher.candidates(WALK_IN, List.of(unrelated, BUYER, WALK_IN));
        assertEquals(List.of(BUYER), found);
    }

    @Test
    public void noCandidatesGivesAnEmptyList() {
        assertTrue(LinkMatcher.candidates(WALK_IN, List.of(WALK_IN)).isEmpty());
    }
}
