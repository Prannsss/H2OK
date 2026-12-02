package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

@RunWith(AndroidJUnit4.class)
@Config(sdk = 36)
public class SharedPreferencesPresetSeedMarkerTest {

    @Test
    public void notSeededOnAFreshInstall() {
        Context context = ApplicationProvider.getApplicationContext();
        assertFalse(new SharedPreferencesPresetSeedMarker(context).isSeeded());
    }

    @Test
    public void markSeededSurvivesANewInstanceSoDeletedTasksStayDeleted() {
        Context context = ApplicationProvider.getApplicationContext();
        new SharedPreferencesPresetSeedMarker(context).markSeeded();
        assertTrue(new SharedPreferencesPresetSeedMarker(context).isSeeded());
    }
}
