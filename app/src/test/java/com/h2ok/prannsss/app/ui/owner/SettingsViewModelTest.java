package com.h2ok.prannsss.app.ui.owner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.ui.common.ProfileSummary;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.owner.inventory.LowStockCounter;

import org.junit.Rule;
import org.junit.Test;

public class SettingsViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private static InventoryItem item(String id, long onHand, long reorder) {
        return InventoryItem.of(id, id, QuantityUnit.PIECES, Quantity.ofUnits(onHand),
                Quantity.ofUnits(reorder), null);
    }

    @Test
    public void signOutSignsOutAndEmitsOnce() {
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn("owner", "owner@example.com");
        SettingsViewModel vm = new SettingsViewModel(auth, new FakeUserRepository(),
                new LowStockCounter(new FakeInventoryRepository()), Runnable::run);
        assertNull(vm.getSignedOut().getValue());

        vm.signOut();

        assertEquals(1, auth.getSignOutCount());
        assertNull(auth.currentUid());
        ConsumableEvent<Boolean> event = vm.getSignedOut().getValue();
        assertNotNull(event.consume());
        assertNull(event.consume());
    }

    @Test
    public void lowStockCountFollowsInventory() {
        FakeInventoryRepository inventory = new FakeInventoryRepository();
        inventory.putItem(item("caps", 10, 50));
        inventory.putItem(item("seals", 5, 50));
        inventory.putItem(item("filters", 9, 2));
        SettingsViewModel vm = new SettingsViewModel(new FakeAuthRepository(), new FakeUserRepository(),
                new LowStockCounter(inventory), Runnable::run);
        int[] latest = {-1};
        Observer<Integer> observer = count -> latest[0] = count;
        vm.getLowStockCount().observeForever(observer);

        assertEquals(2, latest[0]);

        inventory.putItem(item("seals", 80, 50));
        assertEquals(1, latest[0]);
        vm.getLowStockCount().removeObserver(observer);
    }

    @Test
    public void profileStartsWithTheSignInEmail() {
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn("owner", "owner@example.com");
        SettingsViewModel vm = new SettingsViewModel(auth, new FakeUserRepository(),
                new LowStockCounter(new FakeInventoryRepository()), Runnable::run);
        ProfileSummary[] latest = {null};
        vm.getProfile().observeForever(summary -> latest[0] = summary);

        assertEquals(ProfileSummary.ofEmail("owner@example.com"), latest[0]);
    }

    @Test
    public void profileShowsNameEmailAndInitialOnceLoaded() {
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn("owner", "owner@example.com");
        FakeUserRepository users = new FakeUserRepository();
        users.setProfile(UserProfile.builder().uid("owner").role(Role.OWNER)
                .fullName("ana reyes").email("owner@example.com").onboardingComplete(true)
                .build());
        SettingsViewModel vm = new SettingsViewModel(auth, users,
                new LowStockCounter(new FakeInventoryRepository()), Runnable::run);
        ProfileSummary[] latest = {null};
        vm.getProfile().observeForever(summary -> latest[0] = summary);

        assertEquals(new ProfileSummary("A", "ana reyes", "owner@example.com"), latest[0]);
    }

    @Test
    public void profileFallsBackToTheSignInEmailWhenTheProfileFails() {
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn("owner", "owner@example.com");
        FakeUserRepository users = new FakeUserRepository();
        users.emitError("owner", AppError.of(AppError.Kind.UNKNOWN, "boom"));
        SettingsViewModel vm = new SettingsViewModel(auth, users,
                new LowStockCounter(new FakeInventoryRepository()), Runnable::run);
        ProfileSummary[] latest = {null};
        vm.getProfile().observeForever(summary -> latest[0] = summary);

        assertEquals(ProfileSummary.ofEmail("owner@example.com"), latest[0]);
    }
}
