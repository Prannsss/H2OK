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

@RunWith(RobolectricTestRunner.class)
public class SharedPreferencesNavigationPrefsTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private Context context;

    @Before
    public void clearStore() {
        context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences("h2ok_appearance", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @Test
    public void defaultsToCompactWithLabels() {
        SharedPreferencesNavigationPrefs prefs = new SharedPreferencesNavigationPrefs(context);

        assertEquals(NavigationAppearance.DEFAULT, prefs.observe().getValue());
    }

    @Test
    public void choicesSurviveANewInstance() {
        SharedPreferencesNavigationPrefs first = new SharedPreferencesNavigationPrefs(context);
        first.setStyle(NavigationStyle.FLOAT);
        first.setShowLabels(false);

        NavigationAppearance restored = new SharedPreferencesNavigationPrefs(context)
                .observe().getValue();

        assertEquals(NavigationStyle.FLOAT, restored.getStyle());
        assertFalse(restored.isShowLabels());
    }

    @Test
    public void unknownSavedStyleFallsBackToDefault() {
        context.getSharedPreferences("h2ok_appearance", Context.MODE_PRIVATE).edit()
                .putString("navigation_style", "SIDEWAYS").commit();

        NavigationAppearance loaded = new SharedPreferencesNavigationPrefs(context)
                .observe().getValue();

        assertEquals(NavigationStyle.COMPACT, loaded.getStyle());
        assertTrue(loaded.isShowLabels());
    }
}
