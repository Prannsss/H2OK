package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.h2ok.prannsss.app.domain.validation.ProfileRules;

import org.junit.Test;

public class ProfileRulesTest {

    @Test
    public void acceptsOrdinaryName() {
        assertNull(ProfileRules.checkName("Maria Santos"));
    }

    @Test
    public void blankNameIsRequired() {
        assertEquals(ProfileRules.Problem.REQUIRED, ProfileRules.checkName("  "));
        assertEquals(ProfileRules.Problem.REQUIRED, ProfileRules.checkName(""));
    }

    @Test
    public void nameLengthLimitIsInclusiveAndIgnoresOuterSpaces() {
        assertNull(ProfileRules.checkName("a".repeat(ProfileRules.MAX_NAME_LENGTH)));
        assertNull(ProfileRules.checkName("  " + "a".repeat(ProfileRules.MAX_NAME_LENGTH) + " "));
        assertEquals(ProfileRules.Problem.TOO_LONG,
                ProfileRules.checkName("a".repeat(ProfileRules.MAX_NAME_LENGTH + 1)));
    }

    @Test
    public void maxNameLengthIsSixty() {
        assertEquals(60, ProfileRules.MAX_NAME_LENGTH);
    }

    @Test
    public void acceptsMobileInLocalAndInternationalForms() {
        assertNull(ProfileRules.checkMobile("0917 123 4567"));
        assertNull(ProfileRules.checkMobile("+639171234567"));
        assertNull(ProfileRules.checkMobile("9171234567"));
    }

    @Test
    public void blankMobileIsRequiredNotInvalid() {
        assertEquals(ProfileRules.Problem.REQUIRED, ProfileRules.checkMobile(""));
        assertEquals(ProfileRules.Problem.REQUIRED, ProfileRules.checkMobile("   "));
    }

    @Test
    public void landlinesAndShortNumbersAreInvalid() {
        assertEquals(ProfileRules.Problem.INVALID, ProfileRules.checkMobile("02 8123 4567"));
        assertEquals(ProfileRules.Problem.INVALID, ProfileRules.checkMobile("0917"));
    }

    @Test
    public void requiredFieldsRejectBlankOnly() {
        assertEquals(ProfileRules.Problem.REQUIRED, ProfileRules.checkRequired("  "));
        assertNull(ProfileRules.checkRequired(" 1 Rizal St "));
    }

    @Test
    public void mobileAcceptsEveryFlexibleForm() {
        assertNull(ProfileRules.checkMobile("+63 912 345 6789"));
        assertNull(ProfileRules.checkMobile("63 912 345 6789"));
        assertNull(ProfileRules.checkMobile("0912-345-6789"));
        assertEquals(ProfileRules.Problem.INVALID, ProfileRules.checkMobile("+63 912 345"));
    }
}
