package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class UserProfileTest {

    private static UserProfile.Builder buyer(String name) {
        return UserProfile.builder().uid("uid1").role(Role.BUYER).fullName(name).email("m@example.com");
    }

    @Test
    public void initialIsUpperCaseFirstLetter() {
        assertEquals("M", buyer("maria santos").build().initial());
        assertEquals("M", buyer("  Maria").build().initial());
    }

    @Test
    public void initialFallsBackToQuestionMarkForBlankName() {
        assertEquals("?", buyer("").build().initial());
        assertEquals("?", buyer("   ").build().initial());
    }

    @Test
    public void firstNameIsFirstWord() {
        assertEquals("Maria", buyer("Maria Santos").build().firstName());
        assertEquals("Maria", buyer("Maria").build().firstName());
        assertEquals("", buyer("").build().firstName());
    }

    @Test
    public void ownerRoleIsReported() {
        assertTrue(buyer("x").role(Role.OWNER).build().isOwner());
        assertFalse(buyer("x").build().isOwner());
    }

    @Test
    public void builderDefaultsAndRequiredFields() {
        UserProfile profile = buyer("Ana").build();
        assertNull(profile.getMobile());
        assertNull(profile.getPrivacyConsentAt());
        assertFalse(profile.isOnboardingComplete());
        assertEquals("uid1", profile.getUid());
    }

    @Test(expected = IllegalStateException.class)
    public void buildWithoutRoleFails() {
        UserProfile.builder().uid("u").fullName("x").email("e").build();
    }

    @Test(expected = IllegalStateException.class)
    public void buildWithoutUidFails() {
        UserProfile.builder().role(Role.BUYER).fullName("x").email("e").build();
    }

    @Test
    public void toBuilderChangesOnlyWhatIsSet() {
        UserProfile original = buyer("Ana").mobile(PhoneNumber.parse("0917 123 4567")).build();
        UserProfile done = original.toBuilder().onboardingComplete(true).build();
        assertTrue(done.isOnboardingComplete());
        assertEquals(original.getMobile(), done.getMobile());
        assertEquals(original.getFullName(), done.getFullName());
        assertFalse(original.isOnboardingComplete());
    }

    @Test
    public void equalityByValue() {
        assertEquals(buyer("Ana").build(), buyer("Ana").build());
        assertFalse(buyer("Ana").build().equals(buyer("Ben").build()));
    }
}
