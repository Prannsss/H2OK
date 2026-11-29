package com.h2ok.prannsss.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ResultTest {

    @Test
    public void successHoldsValue() {
        Result<String> r = Result.success("x");
        assertTrue(r.isSuccess());
        assertEquals("x", r.getValue());
        assertThrows(IllegalStateException.class, r::getError);
    }

    @Test
    public void successMayBeNullForVoid() {
        Result<Void> r = Result.success(null);
        assertTrue(r.isSuccess());
        assertNull(r.getValue());
    }

    @Test
    public void failureHoldsError() {
        AppError e = AppError.of(AppError.Kind.NETWORK, "offline");
        Result<String> r = Result.failure(e);
        assertFalse(r.isSuccess());
        assertSame(e, r.getError());
        assertThrows(IllegalStateException.class, r::getValue);
    }

    @Test
    public void failureRejectsNullError() {
        assertThrows(NullPointerException.class, () -> Result.failure(null));
    }

    @Test
    public void equalsAndHashCode() {
        assertEquals(Result.success(1), Result.success(1));
        assertEquals(Result.success(1).hashCode(), Result.success(1).hashCode());
        AppError e = AppError.of(AppError.Kind.UNKNOWN, "m");
        assertEquals(Result.failure(e), Result.failure(AppError.of(AppError.Kind.UNKNOWN, "m")));
    }
}
