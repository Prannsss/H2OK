package com.h2ok.prannsss.app.notifications;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.work.LowStockScheduler;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * The owner side of the low-stock alert while the app is running. {@link #refresh} is called whenever
 * an app screen starts: once the signed-in user is known to be the owner it watches the inventory
 * (every emission goes to {@link LowStockAlerter}) and queues the daily background check; for a buyer,
 * or when nobody is signed in, it watches nothing and cancels the background check. Buyers never
 * schedule or receive the alert.
 */
@Singleton
public final class LowStockWatcher {

    private final AuthRepository auth;
    private final UserRepository users;
    private final InventoryRepository inventory;
    private final LowStockAlerter alerter;
    private final LowStockScheduler scheduler;
    private final NotificationPrefs prefs;

    @Nullable
    private String activeUid;
    private boolean owner;
    private boolean watching;
    private boolean cancelledForSwitch;
    private boolean cancelledWhileSignedOut;
    @Nullable
    private LiveData<Result<UserProfile>> profileSource;
    @Nullable
    private LiveData<Result<List<InventoryItem>>> itemsSource;

    private final Observer<Result<UserProfile>> profileObserver = this::onProfile;
    private final Observer<Result<List<InventoryItem>>> itemsObserver = this::onItems;

    /**
     * Creates the watcher; nothing is observed until {@link #refresh}.
     *
     * @param auth tells who is signed in
     * @param users supplies the role
     * @param inventory the inventory items
     * @param alerter decides and posts the alert
     * @param scheduler queues and cancels the daily check
     * @param prefs the notification switches; Low stock off means no watching and no daily check
     */
    @Inject
    public LowStockWatcher(@NonNull AuthRepository auth, @NonNull UserRepository users,
            @NonNull InventoryRepository inventory, @NonNull LowStockAlerter alerter,
            @NonNull LowStockScheduler scheduler, @NonNull NotificationPrefs prefs) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.users = Objects.requireNonNull(users, "users");
        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.alerter = Objects.requireNonNull(alerter, "alerter");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.prefs = Objects.requireNonNull(prefs, "prefs");
    }

    /** Starts, keeps or stops watching to match who is signed in. Safe to call often. */
    @MainThread
    public void refresh() {
        String uid = auth.currentUid();
        if (uid == null) {
            stopWatching();
            if (!cancelledWhileSignedOut) {
                scheduler.cancel();
                cancelledWhileSignedOut = true;
            }
            return;
        }
        cancelledWhileSignedOut = false;
        if (uid.equals(activeUid)) {
            return;
        }
        stopWatching();
        activeUid = uid;
        profileSource = users.observeProfile(uid);
        profileSource.observeForever(profileObserver);
    }

    /**
     * Call when a notification switch changed: starts watching and queues the daily check when Low
     * stock is on again, stops and cancels them when it is off.
     */
    @MainThread
    public void onPreferencesChanged() {
        if (activeUid != null) {
            apply();
        }
    }

    /**
     * Tells whether the inventory is being watched.
     *
     * @return true while the signed-in user is the owner and Low stock notifications are on
     */
    @MainThread
    public boolean isWatching() {
        return watching;
    }

    private void stopWatching() {
        if (profileSource != null) {
            profileSource.removeObserver(profileObserver);
            profileSource = null;
        }
        detachItems();
        activeUid = null;
        owner = false;
        cancelledForSwitch = false;
    }

    private void detachItems() {
        if (itemsSource != null) {
            itemsSource.removeObserver(itemsObserver);
            itemsSource = null;
        }
        watching = false;
    }

    private void onProfile(Result<UserProfile> result) {
        if (activeUid == null || !result.isSuccess() || result.getValue() == null) {
            return;
        }
        owner = result.getValue().getRole() == Role.OWNER;
        apply();
    }

    private void apply() {
        boolean want = owner && prefs.isAllowed(NotificationType.LOW_STOCK);
        if (want == watching) {
            if (!want && owner && !cancelledForSwitch) {
                // An owner who switched Low stock off earlier: the daily check queued back then must go.
                scheduler.cancel();
                cancelledForSwitch = true;
            }
            return;
        }
        if (want) {
            cancelledForSwitch = false;
            watching = true;
            scheduler.enqueueDaily();
            itemsSource = inventory.observeItems();
            itemsSource.observeForever(itemsObserver);
        } else {
            detachItems();
            scheduler.cancel();
            cancelledForSwitch = owner;
        }
    }

    private void onItems(Result<List<InventoryItem>> result) {
        if (result.isSuccess() && result.getValue() != null) {
            alerter.check(result.getValue());
        }
    }
}
