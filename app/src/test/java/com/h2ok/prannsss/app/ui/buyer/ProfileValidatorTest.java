package com.h2ok.prannsss.app.ui.buyer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.h2ok.prannsss.app.domain.validation.ProfileRules;

import org.junit.Test;

public class ProfileValidatorTest {

    @Test
    public void acceptsOrdinaryName() {
        assertNull(ProfileValidator.checkName("Maria Santos"));
    }

    @Test
    public void rejectsBlankName() {
        assertEquals(ProfileFieldError.NAME_EMPTY, ProfileValidator.checkName("  "));
    }

    @Test
    public void nameLengthLimitIsInclusive() {
        assertNull(ProfileValidator.checkName("a".repeat(ProfileRules.MAX_NAME_LENGTH)));
        assertEquals(ProfileFieldError.NAME_TOO_LONG,
                ProfileValidator.checkName("a".repeat(ProfileRules.MAX_NAME_LENGTH + 1)));
    }

    @Test
    public void acceptsMobileInLocalAndInternationalForms() {
        assertNull(ProfileValidator.checkMobile("0917 123 4567"));
        assertNull(ProfileValidator.checkMobile("+639171234567"));
        assertNull(ProfileValidator.checkMobile("9171234567"));
    }

    @Test
    public void rejectsLandlinesAndShortNumbers() {
        assertEquals(ProfileFieldError.MOBILE_INVALID, ProfileValidator.checkMobile("02 8123 4567"));
        assertEquals(ProfileFieldError.MOBILE_INVALID, ProfileValidator.checkMobile("0917"));
    }

    @Test
    public void blankMobileIsRequiredNotInvalid() {
        assertEquals(ProfileFieldError.MOBILE_REQUIRED, ProfileValidator.checkMobile(""));
    }
}
