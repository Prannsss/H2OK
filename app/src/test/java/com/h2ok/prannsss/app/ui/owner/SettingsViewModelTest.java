package com.h2ok.prannsss.app.ui.owner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;

import org.junit.Rule;
import org.junit.Test;

public class SettingsViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    @Test
    public void signOutSignsOutAndEmitsOnce() {
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn("owner", "owner@example.com");
        SettingsViewModel vm = new SettingsViewModel(auth);
        assertNull(vm.getSignedOut().getValue());

        vm.signOut();

        assertEquals(1, auth.getSignOutCount());
        assertNull(auth.currentUid());
        ConsumableEvent<Boolean> event = vm.getSignedOut().getValue();
        assertNotNull(event.consume());
        assertNull(event.consume());
    }
}
