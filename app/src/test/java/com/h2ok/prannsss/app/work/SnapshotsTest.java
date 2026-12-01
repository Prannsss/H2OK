package com.h2ok.prannsss.app.work;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;

import org.junit.Rule;
import org.junit.Test;

public class SnapshotsTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final Snapshots snapshots = new Snapshots(Runnable::run, 300L);

    @Test
    public void returnsTheValueThatIsAlreadyThere() {
        MutableLiveData<Result<String>> live = new MutableLiveData<>(Result.success("now"));

        Result<String> result = snapshots.first(() -> live);

        assertEquals("now", result.getValue());
        assertFalse(live.hasObservers());
    }

    @Test
    public void waitsWhileLoadingAndReturnsTheFirstValueOnly() throws InterruptedException {
        MutableLiveData<Result<String>> live = new MutableLiveData<>();
        Thread later = new Thread(() -> {
            sleep(50);
            live.postValue(Result.success("first"));
            live.postValue(Result.success("second"));
        });
        later.start();

        Result<String> result = new Snapshots(Runnable::run, 5_000L).first(() -> live);
        later.join();

        assertEquals("first", result.getValue());
        assertFalse(live.hasObservers());
    }

    @Test
    public void aFailureIsAlsoAFirstResult() {
        AppError error = AppError.of(AppError.Kind.PERMISSION_DENIED, "no");
        MutableLiveData<Result<String>> live = new MutableLiveData<>(Result.failure(error));

        Result<String> result = snapshots.first(() -> live);

        assertEquals(AppError.Kind.PERMISSION_DENIED, result.getError().getKind());
    }

    @Test
    public void timesOutWithANetworkErrorAndLetsGoOfTheLiveData() {
        MutableLiveData<Result<String>> live = new MutableLiveData<>();

        Result<String> result = snapshots.first(() -> live);

        assertFalse(result.isSuccess());
        assertEquals(AppError.Kind.NETWORK, result.getError().getKind());
        assertFalse(live.hasObservers());
    }

    @Test
    public void aValueThatArrivesAfterTheTimeoutIsIgnored() {
        MutableLiveData<Result<String>> live = new MutableLiveData<>();
        snapshots.first(() -> live);

        live.setValue(Result.success("late"));

        assertFalse(live.hasObservers());
    }

    @Test
    public void interruptionGivesACancelledError() {
        MutableLiveData<Result<String>> live = new MutableLiveData<>();
        Thread.currentThread().interrupt();

        Result<String> result = new Snapshots(Runnable::run, 5_000L).first(() -> live);

        assertEquals(AppError.Kind.CANCELLED, result.getError().getKind());
        assertTrue(Thread.interrupted());
    }

    @Test(expected = IllegalArgumentException.class)
    public void aTimeoutMustBePositive() {
        new Snapshots(Runnable::run, 0L);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
