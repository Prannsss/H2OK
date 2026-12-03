package com.h2ok.prannsss.app.work;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.domain.schedule.Reminder;
import com.h2ok.prannsss.app.domain.schedule.ReminderPlanner;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.AlertSink;
import com.h2ok.prannsss.app.notifications.AlertTarget;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationChannelId;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public class ReminderJobTest {

    /** Monday 19:00 in Manila: the evening before Tuesday's delivery. */
    private static final Instant TUESDAY_REMINDER = Instant.parse("2026-11-30T11:00:00Z");
    /** The Monday after: the evening before the next Tuesday's delivery. */
    private static final Instant NEXT_TUESDAY_REMINDER = Instant.parse("2026-12-07T11:00:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final RecordingQueue queue = new RecordingQueue();
    private final List<AlertMessage> posted = new ArrayList<>();
    private boolean canPost = true;
    private WorkFixture f;

    @Before
    public void setUp() {
        f = new WorkFixture();
        f.signInAs(WorkFixture.BUYER_UID);
    }

    private ReminderJob job(Instant now) {
        AlertSink sink = posted::add;
        return new ReminderJob(f.auth, f.users, f.schedules, f.orders, f.catalog, f.station, new ReminderPlanner(),
                f.snapshots, queue, ReminderJobTest::messageFor, sink, () -> canPost,
                Clock.fixed(now, ZoneOffset.UTC), new FakeNotificationPrefs());
    }

    private static AlertMessage messageFor(Reminder reminder) {
        AlertTarget target = reminder.getOrderId() == null ? AlertTarget.BUYER_SCHEDULES : AlertTarget.BUYER_TRACKING;
        return new AlertMessage(NotificationChannelId.REMINDERS, target, reminder.getOrderId(),
                "Reminder " + reminder.getScheduleId(), "body", 1);
    }

    private Schedule tuesday(String id) {
        return ScheduleFixtures.weekly(id, DayOfWeek.TUESDAY);
    }

    @Test
    public void planningQueuesTheEveningBeforeTheNextDelivery() {
        f.schedules.seed(tuesday("s1"));

        ReminderJob.Outcome outcome = job(ScheduleFixtures.NOW).run(null);

        assertEquals(ReminderJob.Outcome.SUCCESS, outcome);
        assertEquals(List.of(TUESDAY_REMINDER), queue.scheduled);
        assertEquals(0, queue.cancelCount);
        assertTrue(posted.isEmpty());
    }

    @Test
    public void nothingIsQueuedForAPausedSchedule() {
        f.schedules.seed(tuesday("s1").withActive(false, ScheduleFixtures.NOW));

        job(ScheduleFixtures.NOW).run(null);

        assertTrue(queue.scheduled.isEmpty());
        assertEquals(1, queue.cancelCount);
    }

    @Test
    public void aSkippedDayMovesTheReminderToTheNextDelivery() {
        f.schedules.seed(tuesday("s1").withSkipDate(LocalDate.of(2026, 12, 1), ScheduleFixtures.NOW));

        job(ScheduleFixtures.NOW).run(null);

        assertEquals(List.of(NEXT_TUESDAY_REMINDER), queue.scheduled);
    }

    @Test
    public void planningAgainAfterAChangeReplacesTheQueuedMoment() {
        f.schedules.seed(tuesday("s1"));
        job(ScheduleFixtures.NOW).run(null);
        f.schedules.seed(tuesday("s1").withSkipDate(LocalDate.of(2026, 12, 1), ScheduleFixtures.NOW));

        job(ScheduleFixtures.NOW).run(null);

        assertEquals(List.of(TUESDAY_REMINDER, NEXT_TUESDAY_REMINDER), queue.scheduled);
        assertEquals(NEXT_TUESDAY_REMINDER, queue.current);
    }

    @Test
    public void whenItsTimeComesTheReminderIsShownAndTheNextOneIsQueued() {
        f.schedules.seed(tuesday("s1"));

        ReminderJob.Outcome outcome = job(TUESDAY_REMINDER.plusSeconds(30)).run(TUESDAY_REMINDER);

        assertEquals(ReminderJob.Outcome.SUCCESS, outcome);
        assertEquals(1, posted.size());
        assertEquals(AlertTarget.BUYER_SCHEDULES, posted.get(0).getTarget());
        assertNull(posted.get(0).getOrderId());
        assertEquals(NotificationChannelId.REMINDERS, posted.get(0).getChannel());
        assertEquals(List.of(NEXT_TUESDAY_REMINDER), queue.scheduled);
    }

    @Test
    public void aReminderForAnExistingOrderOpensItsTracking() {
        f.schedules.seed(tuesday("s1"));
        f.signInAs(WorkFixture.OWNER_UID);
        f.job().run();
        f.signInAs(WorkFixture.BUYER_UID);

        job(TUESDAY_REMINDER.plusSeconds(30)).run(TUESDAY_REMINDER);

        assertEquals(1, posted.size());
        assertEquals(AlertTarget.BUYER_TRACKING, posted.get(0).getTarget());
        assertEquals("sched_s1_20261201", posted.get(0).getOrderId());
    }

    @Test
    public void severalDeliveriesOnTheSameEveningAreAllShown() {
        f.schedules.seed(tuesday("s1"));
        f.schedules.seed(tuesday("s2"));

        job(TUESDAY_REMINDER.plusSeconds(30)).run(TUESDAY_REMINDER);

        assertEquals(2, posted.size());
    }

    @Test
    public void aSchedulePausedAfterQueuingStaysSilent() {
        f.schedules.seed(tuesday("s1").withActive(false, ScheduleFixtures.NOW));

        job(TUESDAY_REMINDER.plusSeconds(30)).run(TUESDAY_REMINDER);

        assertTrue(posted.isEmpty());
        assertTrue(queue.scheduled.isEmpty());
        assertEquals(1, queue.cancelCount);
    }

    @Test
    public void aCancelledOrderStaysSilent() {
        f.schedules.seed(tuesday("s1"));
        f.signInAs(WorkFixture.OWNER_UID);
        f.job().run();
        f.orders.putOrder(f.orders.getOrder("sched_s1_20261201").cancelled(ScheduleFixtures.NOW));
        f.signInAs(WorkFixture.BUYER_UID);

        job(TUESDAY_REMINDER.plusSeconds(30)).run(TUESDAY_REMINDER);

        assertTrue(posted.isEmpty());
    }

    @Test
    public void withoutPermissionNothingIsShownButTheNextOneIsStillQueued() {
        f.schedules.seed(tuesday("s1"));
        canPost = false;

        job(TUESDAY_REMINDER.plusSeconds(30)).run(TUESDAY_REMINDER);

        assertTrue(posted.isEmpty());
        assertEquals(List.of(NEXT_TUESDAY_REMINDER), queue.scheduled);
    }

    @Test
    public void aRunThatCameFarTooLateShowsNothing() {
        f.schedules.seed(tuesday("s1"));

        job(TUESDAY_REMINDER.plus(ReminderTiming.MAX_LATE).plusSeconds(60)).run(TUESDAY_REMINDER);

        assertTrue(posted.isEmpty());
    }

    @Test
    public void anOwnersPhoneDoesNotRemindAndClearsTheQueue() {
        f.schedules.seed(tuesday("s1"));
        f.signInAs(WorkFixture.OWNER_UID);

        job(ScheduleFixtures.NOW).run(null);

        assertTrue(queue.scheduled.isEmpty());
        assertEquals(1, queue.cancelCount);
    }

    @Test
    public void signingOutClearsTheQueue() {
        f.auth.setSignedIn(null, null);

        job(ScheduleFixtures.NOW).run(null);

        assertEquals(1, queue.cancelCount);
    }

    /** Remembers every moment it was asked to queue; only the last one is "waiting". */
    private static final class RecordingQueue implements ReminderQueue {

        final List<Instant> scheduled = new ArrayList<>();
        Instant current;
        int cancelCount;

        @Override
        public void scheduleFire(@NonNull Instant fireAt, @NonNull Instant now) {
            scheduled.add(fireAt);
            current = fireAt;
        }

        @Override
        public void cancelFire() {
            cancelCount++;
            current = null;
        }
    }
}
