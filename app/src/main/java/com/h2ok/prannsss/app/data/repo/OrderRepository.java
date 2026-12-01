package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.SaleDraft;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.order.CompletionResult;
import com.h2ok.prannsss.app.domain.order.StatusNotice;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/**
 * Orders and counter sales (owner only in Stage 3). Every business action is one batched write, so
 * it also works offline: the callback must fire when the write is accepted locally, not only when
 * the server confirms it.
 */
public interface OrderRepository {

    /** Id of an order that has not been saved yet; same value as {@link Order#NEW_ID}. */
    String NEW_ID = Order.NEW_ID;

    /**
     * Saves a counter sale in one batched write: the order, one stock movement per item, the
     * inventory decrements, and for utang the ledger entry plus the customer's balance. For an order
     * with a customer it also adds the total to the customer's {@code totalSpent} and 1 to
     * {@code orderCount}.
     *
     * <p>The order must have id {@link #NEW_ID}; the implementation generates the id. It assigns the
     * real {@code WR-} number from the {@code station/counters} transaction when online; when offline
     * it keeps the order's pending {@code OFF-} number (so the saved order reports
     * {@link Order#isNumberPending()}) until {@link #assignPendingNumbers} runs. The credit entry, if
     * given, is saved with the new order's id ({@code CreditEntry#withOrderId}).
     *
     * @param order the order to save, with id {@link #NEW_ID}
     * @param stockMovements the SALE movements to apply ({@code SaleDraft#getStockMovements()})
     * @param creditEntry the CHARGE entry for an utang sale, or null
     * @param callback receives the saved order (final id and number) or an error
     */
    void recordSale(@NonNull Order order, @NonNull List<StockMovement> stockMovements,
            @Nullable CreditEntry creditEntry, @NonNull Callback<Order> callback);

    /**
     * Saves a built sale; same as {@link #recordSale(Order, List, CreditEntry, Callback)} with the
     * parts of the draft.
     *
     * @param draft the sale from {@code SaleBuilder}
     * @param callback receives the saved order or an error
     */
    default void recordSale(@NonNull SaleDraft draft, @NonNull Callback<Order> callback) {
        recordSale(draft.getOrder(), draft.getStockMovements(), draft.getCreditEntry(),
                draft.getContainerEntry(), callback);
    }

    /**
     * Saves a counter sale that may also lend gallons (Stage 7): everything
     * {@link #recordSale(Order, List, CreditEntry, Callback)} writes, and, when {@code lend} is given,
     * the LEND entry in {@code containerLedger} (saved with the new order's id,
     * {@code ContainerEntry#withOrderId}) with the customer's {@code gallonsHeld} and
     * {@code depositHeld} increased by its quantity and deposit, in the same batch. The order's total
     * already includes the deposit, so the utang charge, {@code totalSpent} and the cash change use it.
     *
     * <p>The default implementation delegates to the four-argument method when {@code lend} is null
     * and fails with {@code UNKNOWN} otherwise; real implementations override it.
     *
     * @param order the order to save, with id {@link #NEW_ID}
     * @param stockMovements the SALE movements to apply
     * @param creditEntry the CHARGE entry for an utang sale, or null
     * @param lend the LEND entry for borrowed gallons ({@code SaleDraft#getContainerEntry()}), or null
     * @param callback receives the saved order or an error
     */
    default void recordSale(@NonNull Order order, @NonNull List<StockMovement> stockMovements,
            @Nullable CreditEntry creditEntry, @Nullable ContainerEntry lend, @NonNull Callback<Order> callback) {
        if (lend == null) {
            recordSale(order, stockMovements, creditEntry, callback);
        } else {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN,
                    "recordSale with borrowed gallons is not implemented")));
        }
    }

    /**
     * Voids a COMPLETED order (a counter sale or an app order) in one batched write. The implementation computes the reversal with
     * {@code SaleReversal.reverse(order, reason, note, now)} and writes: the order as VOIDED (reason,
     * note, time, status history), one VOID_REVERSAL movement per item with the inventory increments,
     * and for utang the ADJUST entry with the customer's balance decrease. For an order with a
     * customer it also takes the total off {@code totalSpent} and 1 off {@code orderCount}.
     *
     * <p><b>App orders</b> (Stage 5): the same call. The reversal also carries
     * {@code Reversal#getContainerEntry()}, a RETURN entry that takes back the borrowed gallons and
     * refunds their deposit (write it to {@code containerLedger} and decrease the customer's
     * {@code gallonsHeld}), and the buyer gets a "Voided by the station" notification in the same
     * batch.
     *
     * @param order the order to void, as last read
     * @param reason why, required
     * @param note a note, required when the reason is OTHER
     * @param callback receives success, or an error (INVALID_INPUT if the order is not COMPLETED or
     *        the note is missing, NOT_FOUND if the order no longer exists)
     */
    void voidSale(@NonNull Order order, @NonNull VoidReason reason, @Nullable String note,
            @NonNull Callback<Void> callback);

    /**
     * Observes the orders created today in the given time zone, newest first, voided ones included
     * (their status is VOIDED). The day is worked out when this is called; observe again after
     * midnight.
     *
     * @param zone the station's time zone, required
     * @return live orders of today
     */
    @NonNull
    LiveData<Result<List<Order>>> observeTodaySales(@NonNull ZoneId zone);

    /**
     * Observes one order.
     *
     * @param id the order id, required
     * @return live order; a failure with NOT_FOUND when it does not exist
     */
    @NonNull
    LiveData<Result<Order>> observeOrder(@NonNull String id);

    /**
     * Gives real {@code WR-} numbers to orders still holding a pending {@code OFF-} number, oldest
     * first, each from the counter transaction. Call when the app is online.
     *
     * @param callback receives how many numbers were assigned (0 when none were pending), or an
     *        error such as NETWORK when offline
     */
    void assignPendingNumbers(@NonNull Callback<Integer> callback);

    /**
     * Places a buyer's app order. Online only (spec section 9.5): when the device cannot reach the
     * server the callback gets a {@code NETWORK} error and nothing is saved.
     *
     * <p>The order must come from {@code OrderPlacementBuilder}: id {@link #NEW_ID}, channel APP,
     * status PENDING, a pending {@code OFF-} number and a buyer uid. In one transaction the
     * implementation reads {@code station/counters}, adds 1, and saves the order with the real
     * {@code WR-} number, so the buyer sees the number at once. Customer balances and stock are not
     * touched (utang is charged when the owner completes the order, Stage 5).
     *
     * <p>The default implementation fails with {@code UNKNOWN}; real implementations override it.
     *
     * @param order the order to save
     * @param callback receives the saved order (real id and {@code WR-} number) or an error
     */
    default void placeOrder(@NonNull Order order, @NonNull Callback<Order> callback) {
        callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "placeOrder is not implemented")));
    }

    /**
     * Cancels the buyer's own order. Only a PENDING order can be cancelled; once the owner has
     * accepted it the callback gets {@code INVALID_INPUT} (the rules refuse it too). The saved order
     * gets status CANCELLED, {@code cancelledAt} and a CANCELLED history entry, as built by
     * {@link Order#cancelled}.
     *
     * <p>The default implementation fails with {@code UNKNOWN}; real implementations override it.
     *
     * @param order the order to cancel (its id is used)
     * @param callback receives success, {@code NOT_FOUND}, {@code INVALID_INPUT} or another error
     */
    default void cancelOrder(@NonNull Order order, @NonNull Callback<Void> callback) {
        callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "cancelOrder is not implemented")));
    }

    /**
     * Observes one buyer's orders, newest first (by creation time), live, in every status.
     *
     * <p>The default implementation emits an {@code UNKNOWN} failure; real implementations override
     * it.
     *
     * @param buyerUid the buyer's Firebase uid, required
     * @return live orders; the list is empty when the buyer has none
     */
    @NonNull
    default LiveData<Result<List<Order>>> observeMyOrders(@NonNull String buyerUid) {
        return new MutableLiveData<>(Result.failure(
                AppError.of(AppError.Kind.UNKNOWN, "observeMyOrders is not implemented")));
    }

    /** Days of orders {@link #observeQueue()} keeps: today, the 7 days before it, and a day of slack. */
    int QUEUE_WINDOW_DAYS = 8;

    /**
     * Observes the owner's order queue: every APP order created in the last
     * {@value #QUEUE_WINDOW_DAYS} days, in every status, live. Group and sort it with
     * {@code OrderQueue.of(orders, now)}; the repository does not sort. A new buyer order appears
     * within seconds, so the Orders tab can ring and notify.
     *
     * <p>The default implementation emits an {@code UNKNOWN} failure; real implementations override
     * it.
     *
     * @return live app orders in any order; the list is empty when there are none
     */
    @NonNull
    default LiveData<Result<List<Order>>> observeQueue() {
        return new MutableLiveData<>(Result.failure(
                AppError.of(AppError.Kind.UNKNOWN, "observeQueue is not implemented")));
    }

    /**
     * Moves an app order one plain step: ACCEPTED, PREPARING, then OUT_FOR_DELIVERY or
     * READY_FOR_PICKUP, using {@code Order#advanced}. In one batched write it saves the new status
     * with its history entry (and the rider note when given) and writes the buyer's notification
     * ({@code StatusNotice.of(saved).toNotification(...)}) to {@code users/{buyerUid}/notifications}.
     *
     * <p>The stored status must still equal {@code current}'s status; otherwise (someone else moved
     * it, or the buyer cancelled) the callback gets {@code INVALID_INPUT}. {@code NOT_FOUND} when the
     * order no longer exists.
     *
     * <p>The default implementation fails with {@code UNKNOWN}; real implementations override it.
     *
     * @param current the order as the owner saw it, required
     * @param next ACCEPTED, PREPARING, OUT_FOR_DELIVERY or READY_FOR_PICKUP; the move must be allowed
     *        by {@code OrderTransitions} (else {@code INVALID_INPUT})
     * @param riderNote an optional rider note (at most 120 characters), only used when {@code next}
     *        is OUT_FOR_DELIVERY; null keeps the note already on the order
     * @param callback receives the saved order or an error
     */
    default void advance(@NonNull Order current, @NonNull OrderStatus next, @Nullable String riderNote,
            @NonNull Callback<Order> callback) {
        callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "advance is not implemented")));
    }

    /**
     * Declines a PENDING app order with a reason, using {@code Order#declined}. One batched write: the
     * DECLINED status with reason, note and history, and the buyer's notification (which says the
     * demo payment is refunded when it was paid with a demo e-wallet). Stock and balances are not
     * touched (nothing was deducted yet).
     *
     * <p>Errors as for {@link #advance}: {@code INVALID_INPUT} when the stored order is no longer
     * PENDING (for example the buyer cancelled) or the note is missing for OTHER.
     *
     * <p>The default implementation fails with {@code UNKNOWN}; real implementations override it.
     *
     * @param current the order as the owner saw it, required
     * @param reason why, required
     * @param note a note, required for {@link DeclineReason#OTHER}
     * @param callback receives the saved order or an error
     */
    default void decline(@NonNull Order current, @NonNull DeclineReason reason, @Nullable String note,
            @NonNull Callback<Order> callback) {
        callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "decline is not implemented")));
    }

    /**
     * Completes an app order (decision D1: stock is deducted now). One batched write with everything
     * in the {@link CompletionResult}: the completed order (status, history, payment, cash received
     * and change, {@code stockUsed}), one SALE movement per item with the inventory decrements, for
     * utang the CHARGE entry and the customer's balance, for borrowed gallons the LEND entry in
     * {@code containerLedger} and the customer's {@code gallonsHeld}, the customer's
     * {@code totalSpent} and {@code orderCount}, and the buyer's notification.
     *
     * <p>Errors as for {@link #advance}; the utang limit is also enforced by the Security Rules, so a
     * stale balance gives {@code PERMISSION_DENIED}.
     *
     * <p>The default implementation fails with {@code UNKNOWN}; real implementations override it.
     *
     * @param result what {@code CompletionBuilder#build} worked out, required
     * @param callback receives the saved order or an error
     */
    default void complete(@NonNull CompletionResult result, @NonNull Callback<Order> callback) {
        callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "complete is not implemented")));
    }

    /**
     * Sets or clears the rider note the buyer sees on tracking, using {@code Order#withRiderNote}.
     * Allowed while a delivered order is ACCEPTED, PREPARING or OUT_FOR_DELIVERY; it writes no
     * notification and no history entry.
     *
     * <p>The default implementation fails with {@code UNKNOWN}; real implementations override it.
     *
     * @param order the order, required
     * @param note the note (at most 120 characters); blank clears it
     * @param callback receives success, {@code INVALID_INPUT} (not allowed now or too long),
     *        {@code NOT_FOUND}, or another error
     */
    default void setRiderNote(@NonNull Order order, @NonNull String note, @NonNull Callback<Void> callback) {
        callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "setRiderNote is not implemented")));
    }

    /**
     * Creates the order of a repeating schedule for one date, only if it does not exist yet
     * (create-if-absent), together with the buyer's "booked" inbox note, in one transaction. This is
     * what keeps an occurrence from being created twice when the buyer's phone and the owner's phone
     * both run the job.
     *
     * <p>The order comes from {@code ScheduleOrderBuilder}: a fixed id
     * {@code sched_{scheduleId}_{yyyyMMdd}}, channel SCHEDULE, PENDING, with a pending number. In
     * the transaction the implementation reads the order id first: when it already exists (even
     * cancelled) nothing is written and the callback gets {@code false}. Otherwise it assigns the real
     * {@code WR-} number from {@code station/counters}, writes the order and the buyer's counters,
     * turns {@code notice} into a notification with {@link
     * StatusNotice#withOrderNumber the real number} and writes it
     * (notice may be null for no note). It needs a connection (a transaction) and fails with NETWORK
     * offline. The planner decides when an occurrence is worth creating; the repository does not
     * re-check hours or the lead time.
     *
     * <p>The default implementation fails with {@code UNKNOWN}; real implementations override it.
     *
     * @param order the SCHEDULE order, required
     * @param notice the buyer's inbox message ({@code StatusNotice.booked}), or null for none
     * @param callback receives true when the order was created, false when it already existed, or an
     *        error
     */
    default void createScheduledOrder(@NonNull Order order,
            @Nullable StatusNotice notice, @NonNull Callback<Boolean> callback) {
        callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "createScheduledOrder is not supported")));
    }

    /**
     * Observes the COMPLETED orders (walk-in, app and scheduled) whose {@code completedAt} is in
     * {@code [start, end)}, live, for reports. Orders completed before {@code completedAt} existed
     * only show up after {@link #backfillCompletedAt}.
     *
     * <p>The default implementation emits an {@code UNKNOWN} failure; real implementations override
     * it.
     *
     * @param start the first moment, inclusive, required
     * @param end the end, exclusive, required
     * @return live orders in any order; empty when there are none
     */
    @NonNull
    default LiveData<Result<List<Order>>> observeCompletedBetween(@NonNull Instant start, @NonNull Instant end) {
        return new MutableLiveData<>(Result.failure(
                AppError.of(AppError.Kind.UNKNOWN, "observeCompletedBetween is not implemented")));
    }

    /**
     * Observes the VOIDED orders whose {@code voidedAt} is in {@code [start, end)}, live, for the
     * voids list of a report.
     *
     * <p>The default implementation emits an {@code UNKNOWN} failure; real implementations override
     * it.
     *
     * @param start the first moment, inclusive, required
     * @param end the end, exclusive, required
     * @return live orders in any order; empty when there are none
     */
    @NonNull
    default LiveData<Result<List<Order>>> observeVoidedBetween(@NonNull Instant start, @NonNull Instant end) {
        return new MutableLiveData<>(Result.failure(
                AppError.of(AppError.Kind.UNKNOWN, "observeVoidedBetween is not implemented")));
    }

    /**
     * Sets {@code completedAt} once on older COMPLETED (and VOIDED) orders that lack it, using
     * {@code CompletedAtBackfill.backfillFor}. Orders it cannot work out are left alone. Safe to call
     * again: orders that already have the field are not touched.
     *
     * <p>The default implementation fails with {@code UNKNOWN}; real implementations override it.
     *
     * @param callback receives how many orders were updated (0 when none), or an error
     */
    default void backfillCompletedAt(@NonNull Callback<Integer> callback) {
        callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "backfillCompletedAt is not implemented")));
    }
}
