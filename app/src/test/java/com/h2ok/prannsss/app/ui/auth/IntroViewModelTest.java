package com.h2ok.prannsss.app.ui.auth;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class IntroViewModelTest {

    @Test
    public void hasThreeSlidesAndLastPageIsTheThird() {
        IntroViewModel vm = new IntroViewModel(new FakeIntroSeenStore(false));
        assertEquals(3, vm.getSlides().size());
        assertFalse(vm.isLastPage(0));
        assertFalse(vm.isLastPage(1));
        assertTrue(vm.isLastPage(2));
    }

    @Test
    public void markSeenPersists() {
        FakeIntroSeenStore store = new FakeIntroSeenStore(false);
        new IntroViewModel(store).markSeen();
        assertTrue(store.isIntroSeen());
    }
}
