package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.firebase.firestore.FieldValue;
import com.h2ok.prannsss.app.domain.model.DeviceRegistration;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.notifications.EmailType;
import com.h2ok.prannsss.app.notifications.NotificationSettings;
import com.h2ok.prannsss.app.notifications.NotificationType;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Stage 8d mappers: the push device document and the notification switches mirror. */
public class PushDataMappersTest {

    private static DeviceRegistration device() {
        return DeviceRegistration.of("u1", "dev-1", "fcm-token", Role.BUYER, "0.1.0");
    }

    // ---------------------------------------------------------------- devices

    @Test
    public void aDeviceDocumentHasExactlyTheFiveKeysTheRulesAllow() {
        Map<String, Object> map = DeviceMapper.toMap(device());

        assertEquals(Set.of("token", "platform", "role", "appVersion", "updatedAt"), map.keySet());
        assertEquals("fcm-token", map.get("token"));
        assertEquals("android", map.get("platform"));
        assertEquals("buyer", map.get("role"));
        assertEquals("0.1.0", map.get("appVersion"));
        assertEquals(FieldValue.serverTimestamp(), map.get("updatedAt"));
    }

    @Test
    public void theOwnerRoleIsWrittenAsOwner() {
        DeviceRegistration owner = DeviceRegistration.of("u1", "dev-1", "t", Role.OWNER, "0.1.0");

        assertEquals("owner", DeviceMapper.toMap(owner).get("role"));
    }

    @Test
    public void aRegistrationRejectsBlankOrTooLongValues() {
        assertThrows(IllegalArgumentException.class,
                () -> DeviceRegistration.of("u1", "dev-1", " ", Role.BUYER, "1"));
        assertThrows(IllegalArgumentException.class,
                () -> DeviceRegistration.of("", "dev-1", "t", Role.BUYER, "1"));
        assertThrows(IllegalArgumentException.class,
                () -> DeviceRegistration.of("u1", "d".repeat(129), "t", Role.BUYER, "1"));
        assertThrows(IllegalArgumentException.class,
                () -> DeviceRegistration.of("u1", "dev-1", "t".repeat(4097), Role.BUYER, "1"));
        assertThrows(IllegalArgumentException.class,
                () -> DeviceRegistration.of("u1", "dev-1", "t", Role.BUYER, "v".repeat(65)));
        assertEquals(4096, DeviceRegistration.of("u1", "dev-1", "t".repeat(4096), Role.BUYER, "1")
                .getToken().length());
    }

    @Test
    public void aRegistrationNeverPrintsItsToken() {
        assertFalse(device().toString().contains("fcm-token"));
        assertEquals(device(), device());
        assertEquals(device().hashCode(), device().hashCode());
    }

    // ---------------------------------------------------------------- notification prefs

    @Test
    public void theMirrorHasTheExactShapeTheRulesAllow() {
        Map<String, Object> map = NotificationPrefsMapper.toMap(NotificationSettings.allOn());

        assertEquals(Set.of("master", "types", "email"), map.keySet());
        assertEquals(true, map.get("master"));
        Map<?, ?> types = (Map<?, ?>) map.get("types");
        assertEquals(Set.of("NEW_ORDERS", "LOW_STOCK", "MAINTENANCE", "ORDER_UPDATES", "DELIVERY_REMINDERS"),
                types.keySet());
        Map<?, ?> email = (Map<?, ?>) map.get("email");
        assertEquals(Set.of("ON_THE_WAY", "DELIVERED"), email.keySet());
        for (Object value : types.values()) {
            assertEquals(Boolean.TRUE, value);
        }
        for (Object value : email.values()) {
            assertEquals(Boolean.TRUE, value);
        }
    }

    @Test
    public void switchesThatAreOffAreWrittenAsFalse() {
        NotificationSettings settings = NotificationSettings.allOn().withMaster(false)
                .withType(NotificationType.NEW_ORDERS, false).withEmail(EmailType.DELIVERED, false);
        Map<String, Object> map = NotificationPrefsMapper.toMap(settings);

        assertEquals(false, map.get("master"));
        assertEquals(false, ((Map<?, ?>) map.get("types")).get("NEW_ORDERS"));
        assertEquals(true, ((Map<?, ?>) map.get("types")).get("ORDER_UPDATES"));
        assertEquals(true, ((Map<?, ?>) map.get("email")).get("ON_THE_WAY"));
        assertEquals(false, ((Map<?, ?>) map.get("email")).get("DELIVERED"));
    }

    @Test
    public void theMirrorRoundTrips() {
        NotificationSettings settings = NotificationSettings.allOn()
                .withType(NotificationType.LOW_STOCK, false).withType(NotificationType.ORDER_UPDATES, false)
                .withEmail(EmailType.ON_THE_WAY, false);

        assertEquals(settings, NotificationPrefsMapper.fromMap(NotificationPrefsMapper.toMap(settings)));
    }

    @Test
    public void anAbsentOrIncompleteMirrorMeansEverythingOn() {
        assertEquals(NotificationSettings.allOn(), NotificationPrefsMapper.fromMap(null));
        assertEquals(NotificationSettings.allOn(), NotificationPrefsMapper.fromMap("garbage"));
        assertEquals(NotificationSettings.allOn(), NotificationPrefsMapper.fromMap(new HashMap<>()));

        Map<String, Object> partial = new HashMap<>();
        partial.put("master", false);
        NotificationSettings read = NotificationPrefsMapper.fromMap(partial);
        assertFalse(read.isMasterEnabled());
        assertTrue(read.isTypeEnabled(NotificationType.NEW_ORDERS));
        assertTrue(read.isEmailEnabled(EmailType.DELIVERED));
    }
}
