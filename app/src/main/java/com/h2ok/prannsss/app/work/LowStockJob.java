package com.h2ok.prannsss.app.work;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.notifications.LowStockAlerter;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * The owner's daily low-stock check, for when the app is closed: reads the inventory once and runs
 * the same {@link LowStockAlerter} as the live watcher. Does nothing for a buyer or when nobody is
 * signed in. Blocking, so call {@link #run()} from a background thread.
 */
public final class LowStockJob {

    /** What the caller should do after a run. */
    public enum Outcome {
        /** Finished, also when there was nothing to do. */
        SUCCESS,
        /** The data could not be read in time; run again later. */
        RETRY
    }

    private final AuthRepository auth;
    private final UserRepository users;
    private final InventoryRepository inventory;
    private final Snapshots snapshots;
    private final LowStockAlerter alerter;

    /**
     * Creates the job.
     *
     * @param auth tells who is signed in
     * @param users supplies the role
     * @param inventory the inventory items
     * @param snapshots reads current values
     * @param alerter decides and posts the alert
     */
    @Inject
    public LowStockJob(@NonNull AuthRepository auth, @NonNull UserRepository users,
            @NonNull InventoryRepository inventory, @NonNull Snapshots snapshots,
            @NonNull LowStockAlerter alerter) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.users = Objects.requireNonNull(users, "users");
        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
        this.alerter = Objects.requireNonNull(alerter, "alerter");
    }

    /**
     * Runs the check once.
     *
     * @return what to do next; never null
     */
    @NonNull
    public Outcome run() {
        String uid = auth.currentUid();
        if (uid == null) {
            return Outcome.SUCCESS;
        }
        Result<UserProfile> profile = snapshots.first(() -> users.observeProfile(uid));
        if (!profile.isSuccess() || profile.getValue() == null) {
            return Outcome.RETRY;
        }
        if (profile.getValue().getRole() != Role.OWNER) {
            return Outcome.SUCCESS;
        }
        Result<List<InventoryItem>> items = snapshots.first(inventory::observeItems);
        if (!items.isSuccess() || items.getValue() == null) {
            return Outcome.RETRY;
        }
        alerter.check(items.getValue());
        return Outcome.SUCCESS;
    }
}
