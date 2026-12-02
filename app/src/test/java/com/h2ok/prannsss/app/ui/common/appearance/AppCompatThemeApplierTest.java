package com.h2ok.prannsss.app.ui.common.appearance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.appcompat.app.AppCompatDelegate;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class AppCompatThemeApplierTest {

    private final FakeThemePrefs prefs = new FakeThemePrefs();

    @After
    public void resetNightMode() {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    @Test
    public void everyModeMapsToItsNightMode() {
        assertEquals(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, AppCompatThemeApplier.nightModeOf(ThemeMode.SYSTEM));
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO, AppCompatThemeApplier.nightModeOf(ThemeMode.LIGHT));
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, AppCompatThemeApplier.nightModeOf(ThemeMode.DARK));
    }

    @Test
    public void applyModeSetsTheAppWideNightMode() {
        AppCompatThemeApplier applier = new AppCompatThemeApplier(prefs, () -> true);

        applier.applyMode(ThemeMode.DARK);
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, AppCompatDelegate.getDefaultNightMode());

        applier.applyMode(ThemeMode.LIGHT);
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.getDefaultNightMode());
    }

    @Test
    public void startAppliesTheSavedModeBeforeAnyScreen() {
        prefs.setMode(ThemeMode.DARK);

        new AppCompatThemeApplier(prefs, () -> false)
                .start(androidx.test.core.app.ApplicationProvider.getApplicationContext());

        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, AppCompatDelegate.getDefaultNightMode());
    }

    @Test
    public void theSystemCheckIsTrueFromAndroid12() {
        assertTrue(new SystemDynamicColorSupport().isAvailable());
    }

    @Test
    @Config(sdk = 30)
    public void theSystemCheckIsFalseBelowAndroid12() {
        assertFalse(new SystemDynamicColorSupport().isAvailable());
    }
}
