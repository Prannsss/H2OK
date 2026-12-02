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

    @Nullable
    private String activeUid;
    private boolean watching;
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
     */
    @Inject
    public LowStockWatcher(@NonNull AuthRepository auth, @NonNull UserRepository users,
            @NonNull InventoryRepository inventory, @NonNull LowStockAlerter alerter,
            @NonNull LowStockScheduler scheduler) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.users = Objects.requireNonNull(users, "users");
        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.alerter = Objects.requireNonNull(alerter, "alerter");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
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
     * Tells whether the inventory is being watched.
     *
     * @return true while the signed-in user is the owner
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
        boolean owner = result.getValue().getRole() == Role.OWNER;
        if (owner == watching) {
            return;
        }
        if (owner) {
            watching = true;
            scheduler.enqueueDaily();
            itemsSource = inventory.observeItems();
            itemsSource.observeForever(itemsObserver);
        } else {
            detachItems();
            scheduler.cancel();
        }
    }

    private void onItems(Result<List<InventoryItem>> result) {
        if (result.isSuccess() && result.getValue() != null) {
            alerter.check(result.getValue());
        }
    }
}
