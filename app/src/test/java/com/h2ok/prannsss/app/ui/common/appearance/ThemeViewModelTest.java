package com.h2ok.prannsss.app.ui.common.appearance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class ThemeViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final FakeThemePrefs prefs = new FakeThemePrefs();
    private final List<ThemeMode> applied = new ArrayList<>();

    private ThemeViewModel viewModel(boolean dynamicAvailable) {
        return new ThemeViewModel(prefs, applied::add, () -> dynamicAvailable);
    }

    @Test
    public void startsFollowingTheSystemWithDynamicColorOff() {
        ThemeSettings settings = viewModel(true).getSettings().getValue();

        assertEquals(ThemeMode.SYSTEM, settings.getMode());
        assertFalse(settings.isDynamicColor());
    }

    @Test
    public void choosingAModeSavesAndAppliesIt() {
        ThemeViewModel viewModel = viewModel(true);

        viewModel.selectMode(ThemeMode.DARK);

        assertEquals(ThemeMode.DARK, viewModel.getSettings().getValue().getMode());
        assertEquals(List.of(ThemeMode.DARK), applied);
    }

    @Test
    public void choosingTheCurrentModeDoesNothing() {
        viewModel(true).selectMode(ThemeMode.SYSTEM);

        assertEquals(0, prefs.getWriteCount());
        assertTrue(applied.isEmpty());
    }

    @Test
    public void changingTheModeKeepsDynamicColor() {
        ThemeViewModel viewModel = viewModel(true);
        viewModel.setDynamicColor(true);

        viewModel.selectMode(ThemeMode.LIGHT);

        assertTrue(viewModel.getSettings().getValue().isDynamicColor());
    }

    @Test
    public void dynamicColorOnReportsAChangeSoTheScreenRecreates() {
        ThemeViewModel viewModel = viewModel(true);

        assertTrue(viewModel.setDynamicColor(true));

        assertTrue(viewModel.getSettings().getValue().isDynamicColor());
        assertTrue(applied.isEmpty());
    }

    @Test
    public void dynamicColorUnchangedReportsNoChange() {
        ThemeViewModel viewModel = viewModel(true);

        assertFalse(viewModel.setDynamicColor(false));
        assertEquals(0, prefs.getWriteCount());
    }

    @Test
    public void dynamicColorOffAgainIsSaved() {
        ThemeViewModel viewModel = viewModel(true);
        viewModel.setDynamicColor(true);

        assertTrue(viewModel.setDynamicColor(false));

        assertFalse(viewModel.getSettings().getValue().isDynamicColor());
    }

    @Test
    public void theSwitchIsOfferedOnlyWhenThePhoneSupportsIt() {
        assertTrue(viewModel(true).isDynamicColorAvailable());
        assertFalse(viewModel(false).isDynamicColorAvailable());
    }

    @Test
    public void dynamicColorCannotBeTurnedOnBelowAndroid12() {
        ThemeViewModel viewModel = viewModel(false);

        assertFalse(viewModel.setDynamicColor(true));

        assertFalse(viewModel.getSettings().getValue().isDynamicColor());
        assertEquals(0, prefs.getWriteCount());
    }

    @Test(expected = NullPointerException.class)
    public void nullModeIsRejected() {
        viewModel(true).selectMode(null);
    }
}
