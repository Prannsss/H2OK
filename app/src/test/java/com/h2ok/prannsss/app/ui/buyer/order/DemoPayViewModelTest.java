package com.h2ok.prannsss.app.ui.buyer.order;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class DemoPayViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeDelayedExecutor executor;
    private DemoPayViewModel viewModel;

    @Before
    public void setUp() {
        executor = new FakeDelayedExecutor();
        viewModel = new DemoPayViewModel(executor);
    }

    @Test
    public void startsIdleAndSimulatesNoFailure() {
        assertEquals(DemoPayState.IDLE, viewModel.getState().getValue());
        assertFalse(viewModel.isSimulateFailure());
    }

    @Test
    public void payingProcessesForAboutOneAndAHalfSecondsThenSucceeds() {
        viewModel.pay();

        assertEquals(DemoPayState.PROCESSING, viewModel.getState().getValue());
        assertEquals(1_500L, executor.getLastDelayMillis());

        executor.runAll();

        assertEquals(DemoPayState.SUCCESS, viewModel.getState().getValue());
    }

    @Test
    public void tappingPayAgainWhileProcessingDoesNothing() {
        viewModel.pay();
        viewModel.pay();

        assertEquals(1, executor.pendingCount());
    }

    @Test
    public void theSimulatedFailureFailsAndAllowsAnotherTry() {
        viewModel.setSimulateFailure(true);
        viewModel.pay();
        executor.runAll();

        assertEquals(DemoPayState.FAILED, viewModel.getState().getValue());

        viewModel.setSimulateFailure(false);
        viewModel.pay();
        assertEquals(DemoPayState.PROCESSING, viewModel.getState().getValue());
        executor.runAll();

        assertEquals(DemoPayState.SUCCESS, viewModel.getState().getValue());
    }

    @Test
    public void payingAfterSuccessDoesNothing() {
        viewModel.pay();
        executor.runAll();

        viewModel.pay();

        assertEquals(0, executor.pendingCount());
        assertEquals(DemoPayState.SUCCESS, viewModel.getState().getValue());
    }

    @Test
    public void clearingTheViewModelCancelsTheWaitingPayment() {
        viewModel.pay();

        viewModel.onCleared();

        assertEquals(0, executor.pendingCount());
    }
}
