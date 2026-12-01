package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.report.LowStockCrossing;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Posts the owner's low-stock notification once per crossing (plan decision D6). Both the live
 * watcher and the daily worker call {@link #check}; the remembered ids ({@link LowStockPrefs}) make
 * the second caller find nothing new, so an item is announced once until it recovers and drops again.
 * Several items that cross together become one notification that lists them.
 *
 * <p>An item already low the first time it is seen counts as a crossing, so the owner hears about it
 * once. Without the posting permission nothing is shown and the items are <em>not</em> remembered,
 * so they are announced as soon as posting is possible. Pure Java: Android sits behind the interfaces.
 */
@Singleton
public final class LowStockAlerter {

    /** The one notification id, so a later crossing replaces the earlier note instead of piling up. */
    static final int NOTIFICATION_ID = "low_stock".hashCode();

    private final LowStockPrefs prefs;
    private final AlertSink sink;
    private final PostingPermission permission;
    private final LowStockTexts texts;

    /**
     * Creates the alerter.
     *
     * @param prefs the remembered low ids
     * @param sink shows the alert
     * @param permission tells whether posting is allowed
     * @param texts the alert words
     */
    @Inject
    public LowStockAlerter(@NonNull LowStockPrefs prefs, @NonNull AlertSink sink,
            @NonNull PostingPermission permission, @NonNull LowStockTexts texts) {
        this.prefs = Objects.requireNonNull(prefs, "prefs");
        this.sink = Objects.requireNonNull(sink, "sink");
        this.permission = Objects.requireNonNull(permission, "permission");
        this.texts = Objects.requireNonNull(texts, "texts");
    }

    /**
     * Compares the inventory with what the owner was already told and posts what is new. Safe to
     * call from any thread; calls do not overlap.
     *
     * @param items the current inventory, required
     * @return how many items were announced
     */
    public synchronized int check(@NonNull List<InventoryItem> items) {
        Objects.requireNonNull(items, "items");
        LowStockCrossing crossing = LowStockCrossing.detect(prefs.getLowIds(), items);
        List<InventoryItem> fresh = crossing.getNewlyLow();
        Set<String> remember = new HashSet<>(crossing.getLowIds());
        int announced = 0;
        if (!fresh.isEmpty()) {
            if (permission.canPost()) {
                sink.post(new AlertMessage(NotificationChannelId.STOCK_ALERTS, AlertTarget.OWNER_INVENTORY, null,
                        texts.title(fresh), texts.body(fresh), NOTIFICATION_ID));
                announced = fresh.size();
            } else {
                for (InventoryItem item : fresh) {
                    remember.remove(item.getId());
                }
            }
        }
        if (!remember.equals(prefs.getLowIds())) {
            prefs.setLowIds(remember);
        }
        return announced;
    }
}
