package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.UUID;

/** The device id is a random UUID that is created once and then stays. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SharedPreferencesDeviceIdProviderTest {

    private Context context;

    @Before
    public void clearStore() {
        context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences("h2ok_device", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @Test
    public void theIdIsARandomUuid() {
        String id = new SharedPreferencesDeviceIdProvider(context).getDeviceId();

        assertNotNull(id);
        assertEquals(id, UUID.fromString(id).toString());
    }

    @Test
    public void theIdStaysTheSameAcrossCallsAndNewInstances() {
        SharedPreferencesDeviceIdProvider first = new SharedPreferencesDeviceIdProvider(context);
        String id = first.getDeviceId();

        assertEquals(id, first.getDeviceId());
        assertEquals(id, new SharedPreferencesDeviceIdProvider(context).getDeviceId());
    }

    @Test
    public void clearingTheAppDataGivesANewId() {
        String before = new SharedPreferencesDeviceIdProvider(context).getDeviceId();
        context.getSharedPreferences("h2ok_device", Context.MODE_PRIVATE).edit().clear().commit();

        assertNotEquals(before, new SharedPreferencesDeviceIdProvider(context).getDeviceId());
    }
}
