package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.SaleDraft;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.VoidReason;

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
        recordSale(draft.getOrder(), draft.getStockMovements(), draft.getCreditEntry(), callback);
    }

    /**
     * Voids a COMPLETED order in one batched write. The implementation computes the reversal with
     * {@code SaleReversal.reverse(order, reason, note, now)} and writes: the order as VOIDED (reason,
     * note, time, status history), one VOID_REVERSAL movement per item with the inventory increments,
     * and for utang the ADJUST entry with the customer's balance decrease. For an order with a
     * customer it also takes the total off {@code totalSpent} and 1 off {@code orderCount}.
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
}
