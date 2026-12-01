package com.h2ok.prannsss.app.ui.owner.dashboard;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Test clock the test can set to any moment. */
public final class MutableClock extends Clock {

    private Instant now;

    /** Creates the clock at a moment. */
    public MutableClock(Instant start) {
        this.now = start;
    }

    /** Moves the clock to a moment. */
    public void set(Instant moment) {
        now = moment;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        return now;
    }
}
