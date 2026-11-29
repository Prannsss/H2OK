package com.h2ok.prannsss.app.ui.common.appearance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NavigationAppearanceTest {

    @Test
    public void defaultIsCompactWithLabels() {
        assertEquals(NavigationStyle.COMPACT, NavigationAppearance.DEFAULT.getStyle());
        assertTrue(NavigationAppearance.DEFAULT.isShowLabels());
    }

    @Test
    public void withersReturnChangedCopies() {
        NavigationAppearance floating = NavigationAppearance.DEFAULT.withStyle(NavigationStyle.FLOAT);

        assertEquals(NavigationStyle.FLOAT, floating.getStyle());
        assertEquals(NavigationStyle.COMPACT, NavigationAppearance.DEFAULT.getStyle());
        assertNotEquals(floating, NavigationAppearance.DEFAULT);
        assertEquals(new NavigationAppearance(NavigationStyle.FLOAT, true), floating);
        assertEquals(new NavigationAppearance(NavigationStyle.FLOAT, true).hashCode(),
                floating.hashCode());
    }

    @Test(expected = NullPointerException.class)
    public void nullStyleIsRejected() {
        new NavigationAppearance(null, true);
    }
}
