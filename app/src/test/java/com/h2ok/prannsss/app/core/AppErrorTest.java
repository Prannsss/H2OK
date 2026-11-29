package com.h2ok.prannsss.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class AppErrorTest {

    @Test
    public void keepsKindMessageAndCause() {
        Exception cause = new Exception("boom");
        AppError e = new AppError(AppError.Kind.NOT_FOUND, "missing", cause);
        assertEquals(AppError.Kind.NOT_FOUND, e.getKind());
        assertEquals("missing", e.getMessage());
        assertSame(cause, e.getCause());
    }

    @Test
    public void ofHasNoCause() {
        assertNull(AppError.of(AppError.Kind.CANCELLED, "c").getCause());
    }

    @Test
    public void requiresKindAndMessage() {
        assertThrows(NullPointerException.class, () -> new AppError(null, "m", null));
        assertThrows(NullPointerException.class,
                () -> new AppError(AppError.Kind.UNKNOWN, null, null));
    }

    @Test
    public void equalsComparesFields() {
        assertEquals(AppError.of(AppError.Kind.NETWORK, "a"), AppError.of(AppError.Kind.NETWORK, "a"));
        assertNotEquals(AppError.of(AppError.Kind.NETWORK, "a"), AppError.of(AppError.Kind.UNKNOWN, "a"));
    }
}
