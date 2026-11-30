package com.h2ok.prannsss.app.ui.common;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DirtyTrackerTest {

    @Test
    public void startsClean() {
        DirtyTracker tracker = DirtyTracker.startingWith("Caps", "10");

        assertFalse(tracker.isDirty("Caps", "10"));
    }

    @Test
    public void anyChangedFieldMakesItDirty() {
        DirtyTracker tracker = DirtyTracker.startingWith("Caps", "10");

        assertTrue(tracker.isDirty("Caps", "11"));
        assertTrue(tracker.isDirty("Lids", "10"));
    }

    @Test
    public void changingBackIsClean() {
        DirtyTracker tracker = DirtyTracker.startingWith("Caps");

        assertTrue(tracker.isDirty("Capsx"));
        assertFalse(tracker.isDirty("Caps"));
    }

    @Test
    public void surroundingSpacesAndNullDoNotCount() {
        DirtyTracker tracker = DirtyTracker.startingWith("  Caps ", null, "");

        assertFalse(tracker.isDirty("Caps", "", null));
        assertFalse(tracker.isDirty("Caps", "   ", " "));
    }

    @Test
    public void emptyFormStartsClean() {
        assertFalse(DirtyTracker.startingWith("", "").isDirty("", ""));
        assertTrue(DirtyTracker.startingWith("", "").isDirty("x", ""));
    }

    @Test
    public void wrongNumberOfFieldsIsAProgrammingError() {
        DirtyTracker tracker = DirtyTracker.startingWith("a", "b");

        assertThrows(IllegalArgumentException.class, () -> tracker.isDirty("a"));
    }
}
