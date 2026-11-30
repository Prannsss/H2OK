package com.h2ok.prannsss.app.ui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ConfirmSpecTest {

    private static ConfirmSpec.Builder complete() {
        return ConfirmSpec.builder().title("Are you sure you want to sign out?")
                .message("You can sign back in.").confirmLabel("Sign out").cancelLabel("Cancel");
    }

    @Test
    public void buildsAnImmutableSpec() {
        ConfirmSpec spec = complete().destructive(true).build();

        assertEquals("Are you sure you want to sign out?", spec.getTitle());
        assertEquals("You can sign back in.", spec.getMessage());
        assertEquals("Sign out", spec.getConfirmLabel());
        assertEquals("Cancel", spec.getCancelLabel());
        assertTrue(spec.isDestructive());
    }

    @Test
    public void isNotDestructiveByDefault() {
        assertFalse(complete().build().isDestructive());
    }

    @Test
    public void everyTextIsRequired() {
        assertThrows(NullPointerException.class, () -> ConfirmSpec.builder().message("m")
                .confirmLabel("c").cancelLabel("x").build());
        assertThrows(IllegalArgumentException.class, () -> complete().message("  ").build());
        assertThrows(IllegalArgumentException.class, () -> complete().confirmLabel("").build());
    }

    @Test
    public void equalSpecsAreEqual() {
        assertEquals(complete().build(), complete().build());
        assertEquals(complete().build().hashCode(), complete().build().hashCode());
        assertNotEquals(complete().build(), complete().destructive(true).build());
    }

    @Test
    public void titleFollowsTheAreYouSurePattern() {
        assertEquals("Are you sure you want to turn off 5 gal Round?",
                ConfirmSpec.titleFor("Are you sure you want to %1$s?", "turn off 5 gal Round"));
    }
}
