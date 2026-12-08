package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.Executor;

/** Guards the rule behind off-main snapshot conversion: in order, stale results dropped. */
public class OrderedDeliveryTest {

    /** Runs tasks only when told to, so a test controls which one finishes first. */
    private static final class ManualExecutor implements Executor {
        private final Deque<Runnable> queue = new ArrayDeque<>();

        @Override
        public void execute(Runnable command) {
            queue.add(command);
        }

        void runNext() {
            queue.removeFirst().run();
        }

        void runLast() {
            queue.removeLast().run();
        }

        void runAll() {
            while (!queue.isEmpty()) {
                runNext();
            }
        }
    }

    @Test
    public void resultsArriveInTheOrderTheyWereSubmitted() {
        ManualExecutor work = new ManualExecutor();
        OrderedDelivery delivery = new OrderedDelivery(work, Runnable::run);
        List<Integer> seen = new ArrayList<>();

        delivery.submit(() -> 1, seen::add);
        delivery.submit(() -> 2, seen::add);
        delivery.submit(() -> 3, seen::add);
        work.runAll();

        assertEquals(List.of(1, 2, 3), seen);
    }

    @Test
    public void aSlowOlderResultThatFinishesLastIsDropped() {
        ManualExecutor work = new ManualExecutor();
        OrderedDelivery delivery = new OrderedDelivery(work, Runnable::run);
        List<String> seen = new ArrayList<>();

        delivery.submit(() -> "old", seen::add);
        delivery.submit(() -> "new", seen::add);
        work.runLast();
        work.runNext();

        assertEquals("the older snapshot must not overwrite the newer one", List.of("new"), seen);
    }

    @Test
    public void dropPendingForgetsResultsStillInFlight() {
        ManualExecutor work = new ManualExecutor();
        OrderedDelivery delivery = new OrderedDelivery(work, Runnable::run);
        List<String> seen = new ArrayList<>();

        delivery.submit(() -> "before", seen::add);
        delivery.dropPending();
        delivery.submit(() -> "after", seen::add);
        work.runAll();

        assertEquals(List.of("after"), seen);
    }

    @Test
    public void theJobRunsOnTheWorkExecutorAndDeliveryOnTheMainExecutor() {
        ManualExecutor work = new ManualExecutor();
        ManualExecutor main = new ManualExecutor();
        OrderedDelivery delivery = new OrderedDelivery(work, main);
        List<String> seen = new ArrayList<>();

        delivery.submit(() -> "x", seen::add);
        assertTrue("nothing runs before the worker is asked", seen.isEmpty());
        work.runNext();
        assertTrue("the result waits for the main thread", seen.isEmpty());
        main.runNext();
        assertEquals(List.of("x"), seen);
    }
}
