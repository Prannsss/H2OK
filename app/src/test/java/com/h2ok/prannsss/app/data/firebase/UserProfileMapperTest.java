package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import org.junit.Test;

import java.time.Instant;
import java.util.Map;

public class UserProfileMapperTest {

    @Test
    public void roundTripFull() {
        UserProfile p = UserProfile.builder().uid("u1").role(Role.BUYER).fullName("Maria Cruz")
                .mobile(PhoneNumber.parse("0917 123 4567")).email("m@x.com")
                .onboardingComplete(true).privacyConsentAt(Instant.parse("2026-11-29T01:02:03.5Z"))
                .build();
        Map<String, Object> map = UserProfileMapper.toMap(p);
        assertEquals("+639171234567", map.get("mobile"));
        assertEquals("buyer", map.get("role"));
        assertEquals(p, UserProfileMapper.fromMap("u1", map));
    }

    @Test
    public void roundTripNullMobileAndConsent() {
        UserProfile p = UserProfile.builder().uid("u2").role(Role.OWNER).fullName("Owner")
                .email("o@x.com").onboardingComplete(true).build();
        Map<String, Object> map = UserProfileMapper.toMap(p);
        assertNull(map.get("mobile"));
        UserProfile back = UserProfileMapper.fromMap("u2", map);
        assertEquals(p, back);
        assertNull(back.getMobile());
    }

    @Test
    public void missingRoleIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> UserProfileMapper.fromMap("u", Map.of("fullName", "x")));
    }
}
