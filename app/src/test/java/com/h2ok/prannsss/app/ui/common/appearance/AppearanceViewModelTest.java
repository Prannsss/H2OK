package com.h2ok.prannsss.app.ui.common.appearance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import org.junit.Rule;
import org.junit.Test;

public class AppearanceViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final FakeNavigationPrefs prefs = new FakeNavigationPrefs();
    private final AppearanceViewModel viewModel = new AppearanceViewModel(prefs);

    @Test
    public void startsWithCompactAndLabels() {
        NavigationAppearance appearance = viewModel.getAppearance().getValue();
        assertEquals(NavigationStyle.COMPACT, appearance.getStyle());
        assertTrue(appearance.isShowLabels());
    }

    @Test
    public void selectStyleSavesAndEmits() {
        viewModel.selectStyle(NavigationStyle.FLOAT);

        assertEquals(NavigationStyle.FLOAT, viewModel.getAppearance().getValue().getStyle());
        assertEquals(1, prefs.getWriteCount());
    }

    @Test
    public void selectingTheCurrentStyleDoesNotWrite() {
        viewModel.selectStyle(NavigationStyle.COMPACT);

        assertEquals(0, prefs.getWriteCount());
    }

    @Test
    public void hidingLabelsKeepsTheStyle() {
        viewModel.selectStyle(NavigationStyle.FLOAT);

        viewModel.setShowLabels(false);

        NavigationAppearance appearance = viewModel.getAppearance().getValue();
        assertFalse(appearance.isShowLabels());
        assertEquals(NavigationStyle.FLOAT, appearance.getStyle());
    }

    @Test
    public void unchangedLabelChoiceDoesNotWrite() {
        viewModel.setShowLabels(true);

        assertEquals(0, prefs.getWriteCount());
    }

    @Test(expected = NullPointerException.class)
    public void nullStyleIsRejected() {
        viewModel.selectStyle(null);
    }
}
