package com.h2ok.prannsss.app.ui.common.appearance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SharedPreferencesThemePrefsTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private Context context;

    @Before
    public void clearStore() {
        context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences("h2ok_appearance", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @Test
    public void defaultsToSystemWithDynamicColorOff() {
        SharedPreferencesThemePrefs prefs = new SharedPreferencesThemePrefs(context);

        assertEquals(ThemeSettings.DEFAULT, prefs.get());
        assertEquals(ThemeSettings.DEFAULT, prefs.observe().getValue());
    }

    @Test
    public void choicesSurviveANewInstance() {
        SharedPreferencesThemePrefs first = new SharedPreferencesThemePrefs(context);
        first.setMode(ThemeMode.DARK);
        first.setDynamicColor(true);

        ThemeSettings restored = new SharedPreferencesThemePrefs(context).get();

        assertEquals(ThemeMode.DARK, restored.getMode());
        assertTrue(restored.isDynamicColor());
    }

    @Test
    public void settingsEmitWhenTheyChange() {
        SharedPreferencesThemePrefs prefs = new SharedPreferencesThemePrefs(context);

        prefs.setMode(ThemeMode.LIGHT);

        assertEquals(ThemeMode.LIGHT, prefs.observe().getValue().getMode());
        assertFalse(prefs.observe().getValue().isDynamicColor());
    }

    @Test
    public void unknownSavedModeFallsBackToSystem() {
        context.getSharedPreferences("h2ok_appearance", Context.MODE_PRIVATE).edit()
                .putString("theme_mode", "SEPIA").commit();

        assertEquals(ThemeMode.SYSTEM, new SharedPreferencesThemePrefs(context).get().getMode());
    }

    @Test
    public void themeChoicesDoNotDisturbTheNavigationChoices() {
        new SharedPreferencesNavigationPrefs(context).setStyle(NavigationStyle.FLOAT);

        new SharedPreferencesThemePrefs(context).setMode(ThemeMode.DARK);

        assertEquals(NavigationStyle.FLOAT,
                new SharedPreferencesNavigationPrefs(context).observe().getValue().getStyle());
    }
}
