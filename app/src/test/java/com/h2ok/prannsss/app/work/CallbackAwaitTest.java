package com.h2ok.prannsss.app.work;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;

import org.junit.Test;

public class CallbackAwaitTest {

    @Test
    public void returnsAResultGivenAtOnce() {
        Result<Boolean> result = CallbackAwait.result(cb -> cb.onResult(Result.success(true)), 200L);

        assertTrue(result.getValue());
    }

    @Test
    public void returnsAResultGivenFromAnotherThread() {
        Result<String> result = CallbackAwait.result(cb -> new Thread(() -> {
            try {
                Thread.sleep(30);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            cb.onResult(Result.success("done"));
        }).start(), 5_000L);

        assertEquals("done", result.getValue());
    }

    @Test
    public void timesOutWithANetworkError() {
        Result<String> result = CallbackAwait.<String>result(cb -> { }, 50L);

        assertEquals(AppError.Kind.NETWORK, result.getError().getKind());
    }

    @Test
    public void onlyTheFirstResultCounts() {
        Result<String> result = CallbackAwait.result(cb -> {
            cb.onResult(Result.success("a"));
            cb.onResult(Result.success("b"));
        }, 200L);

        assertEquals("a", result.getValue());
    }
}
