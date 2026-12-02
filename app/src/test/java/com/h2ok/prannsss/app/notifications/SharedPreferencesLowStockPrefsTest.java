package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Set;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SharedPreferencesLowStockPrefsTest {

    private Context context;

    @Before
    public void clearStore() {
        context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences("h2ok_low_stock", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @Test
    public void startsEmpty() {
        assertTrue(new SharedPreferencesLowStockPrefs(context).getLowIds().isEmpty());
    }

    @Test
    public void theIdsSurviveANewInstance() {
        new SharedPreferencesLowStockPrefs(context).setLowIds(Set.of("caps", "film"));

        assertEquals(Set.of("caps", "film"), new SharedPreferencesLowStockPrefs(context).getLowIds());
    }

    @Test
    public void settingEmptyForgetsEverything() {
        SharedPreferencesLowStockPrefs prefs = new SharedPreferencesLowStockPrefs(context);
        prefs.setLowIds(Set.of("caps"));

        prefs.setLowIds(Set.of());

        assertTrue(prefs.getLowIds().isEmpty());
    }
}
