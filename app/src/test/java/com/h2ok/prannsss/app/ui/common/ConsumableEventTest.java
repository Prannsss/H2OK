package com.h2ok.prannsss.app.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class ConsumableEventTest {

    @Test
    public void consumeReturnsContentOnce() {
        ConsumableEvent<String> event = new ConsumableEvent<>("hello");
        assertEquals("hello", event.peek());
        assertEquals("hello", event.consume());
        assertNull(event.consume());
        assertEquals("hello", event.peek());
    }

    @Test(expected = NullPointerException.class)
    public void rejectsNullContent() {
        new ConsumableEvent<String>(null);
    }
}
