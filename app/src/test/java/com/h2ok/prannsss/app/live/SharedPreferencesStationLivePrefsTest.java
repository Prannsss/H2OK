package com.h2ok.prannsss.app.live;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.LocalDate;

/** The live choices are saved on the phone: on by default, and "Stop for today" is remembered as a date. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SharedPreferencesStationLivePrefsTest {

    private final Context context = ApplicationProvider.getApplicationContext();

    @Test
    public void itIsOnByDefaultAndNeverStopped() {
        SharedPreferencesStationLivePrefs prefs = new SharedPreferencesStationLivePrefs(context);

        assertTrue(prefs.isEnabled());
        assertTrue(Boolean.TRUE.equals(prefs.observeEnabled().getValue()));
        assertNull(prefs.getStoppedFor());
    }

    @Test
    public void theSwitchSurvivesANewInstance() {
        new SharedPreferencesStationLivePrefs(context).setEnabled(false);

        SharedPreferencesStationLivePrefs again = new SharedPreferencesStationLivePrefs(context);

        assertFalse(again.isEnabled());
        assertFalse(Boolean.TRUE.equals(again.observeEnabled().getValue()));
    }

    @Test
    public void theStopDaySurvivesANewInstance() {
        new SharedPreferencesStationLivePrefs(context).setStoppedFor(LocalDate.of(2026, 12, 8));

        assertEquals(LocalDate.of(2026, 12, 8), new SharedPreferencesStationLivePrefs(context).getStoppedFor());
    }
}
