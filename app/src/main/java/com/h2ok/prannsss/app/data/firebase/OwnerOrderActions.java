package com.h2ok.prannsss.app.data.firebase;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Transaction;
import com.google.firebase.firestore.WriteBatch;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.domain.SaleReversal;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.order.CompletionResult;
import com.h2ok.prannsss.app.domain.order.NoticeTexts;
import com.h2ok.prannsss.app.domain.order.OrderTransitions;
import com.h2ok.prannsss.app.domain.order.StatusNotice;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.inject.Inject;

/**
 * The owner's actions on buyers' app orders (Stage 5): accept and move along, decline, complete,
 * void, and the rider note.
 *
 * <h2>Transactions, online only</h2>
 * Advance, decline, complete and void each run <b>one Firestore transaction</b>. It re-reads the
 * order on the server, refuses a stale status with {@code INVALID_INPUT} and a clear message (the
 * buyer cancelled, or another phone already moved it), and writes everything in the same commit: the
 * order change, the buyer's notification and, for complete and void, the stock movements, inventory,
 * credit ledger, container ledger and customer totals. A transaction cannot be queued offline, so
 * when the device is offline these four actions fail at once with a {@code NETWORK} error and write
 * nothing. That is deliberate: they move stock, money and the buyer's view, and a queued write could
 * be applied hours later on an order the buyer cancelled or the other phone completed (a double
 * deduction). The owner is told to reconnect and tap again.
 *
 * <h2>Rider note, queued offline</h2>
 * The rider note changes one text field and moves no money or stock, so when offline it is saved
 * through {@link LocalWriteAck} as a plain batch (the Security Rules still refuse it later if the
 * order has moved on); online it is a transaction that checks the order still takes a note.
 */
public final class OwnerOrderActions {

    private final FirebaseFirestore db;
    private final NetworkStatus network;
    private final SaleReversal saleReversal;
    private final Clock clock;
    private final NoticeTexts noticeTexts;
    private final LocalWriteAck writeAck = new LocalWriteAck(new Handler(Looper.getMainLooper()));

    /**
     * Creates the actions.
     *
     * @param db the Firestore instance
     * @param network tells whether the device is online
     * @param saleReversal computes what a void reverses
     * @param clock gives the time of each action
     * @param noticeTexts the buyer-facing words of each status notification
     */
    @Inject
    public OwnerOrderActions(@NonNull FirebaseFirestore db, @NonNull NetworkStatus network,
            @NonNull SaleReversal saleReversal, @NonNull Clock clock, @NonNull NoticeTexts noticeTexts) {
        this.db = Objects.requireNonNull(db, "db");
        this.network = Objects.requireNonNull(network, "network");
        this.saleReversal = Objects.requireNonNull(saleReversal, "saleReversal");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.noticeTexts = Objects.requireNonNull(noticeTexts, "noticeTexts");
    }

    // ---------------------------------------------------------------- advance

    /**
     * Moves an app order one plain step.
     *
     * @param current the order as the owner saw it
     * @param next the next status
     * @param riderNote an optional rider note, used only when going out for delivery
     * @param callback receives the saved order or an error
     */
    public void advance(@NonNull Order current, @NonNull OrderStatus next, @Nullable String riderNote,
            @NonNull Callback<Order> callback) {
        Objects.requireNonNull(current, "current");
        Objects.requireNonNull(next, "next");
        Objects.requireNonNull(callback, "callback");
        Instant now = clock.instant();
        AppError early = trial(() -> advanced(current, next, riderNote, now));
        if (early != null) {
            callback.onResult(Result.failure(early));
            return;
        }
        DocumentReference ref = orderRef(current.getId());
        runOnline("update this order", callback, txn -> {
            Result<Order> read = readFresh(txn, ref, current.getStatus());
            if (!read.isSuccess()) {
                return read;
            }
            Order stored = read.getValue();
            Order after;
            try {
                after = advanced(stored, next, riderNote, now);
            } catch (IllegalStateException | IllegalArgumentException e) {
                return invalid(e);
            }
            Map<String, Object> fields = OrderMapper.advanceFields(after);
            if (riderNote != null && next == OrderStatus.OUT_FOR_DELIVERY && after.getRiderNote() == null) {
                fields.put(FirestorePaths.RIDER_NOTE, FieldValue.delete());
            }
            txn.update(ref, fields);
            writeNotice(txn, after, now);
            return Result.success(after);
        });
    }

    private static Order advanced(Order base, OrderStatus next, @Nullable String riderNote, Instant now) {
        Order with = base;
        if (riderNote != null && next == OrderStatus.OUT_FOR_DELIVERY
                && OrderTransitions.canEditRiderNote(base)) {
            with = base.withRiderNote(riderNote);
        }
        return with.advanced(next, now);
    }

    // ---------------------------------------------------------------- decline

    /**
     * Declines a PENDING app order.
     *
     * @param current the order as the owner saw it
     * @param reason why
     * @param note a note, required for OTHER
     * @param callback receives the saved order or an error
     */
    public void decline(@NonNull Order current, @NonNull DeclineReason reason, @Nullable String note,
            @NonNull Callback<Order> callback) {
        Objects.requireNonNull(current, "current");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(callback, "callback");
        Instant now = clock.instant();
        AppError early = trial(() -> current.declined(reason, note, now));
        if (early != null) {
            callback.onResult(Result.failure(early));
            return;
        }
        DocumentReference ref = orderRef(current.getId());
        runOnline("decline this order", callback, txn -> {
            Result<Order> read = readFresh(txn, ref, current.getStatus());
            if (!read.isSuccess()) {
                return read;
            }
            Order after;
            try {
                after = read.getValue().declined(reason, note, now);
            } catch (IllegalStateException | IllegalArgumentException e) {
                return invalid(e);
            }
            txn.update(ref, OrderMapper.declineFields(after));
            writeNotice(txn, after, now);
            return Result.success(after);
        });
    }

    // ---------------------------------------------------------------- complete

    /**
     * Completes an app order with everything the completion works out.
     *
     * @param result what {@code CompletionBuilder} built
     * @param callback receives the saved order or an error
     */
    public void complete(@NonNull CompletionResult result, @NonNull Callback<Order> callback) {
        Objects.requireNonNull(result, "result");
        Objects.requireNonNull(callback, "callback");
        Order done = result.getOrder();
        if (!done.getChannel().isBuyerOrder() || done.getStatus() != OrderStatus.COMPLETED) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                    "Only a completed app order can be saved here")));
            return;
        }
        Instant now = clock.instant();
        OrderStatus expected = OrderTransitions.handoverStatus(done.getFulfilment());
        DocumentReference ref = orderRef(done.getId());
        runOnline("complete this order", callback, txn -> {
            Result<Order> read = readFresh(txn, ref, expected);
            if (!read.isSuccess()) {
                return read;
            }
            // Reads come before writes: the customer is read for owingSince / utangClosedAt.
            Customer before = readCustomer(txn, done.getCustomerId());
            txn.update(ref, OrderMapper.completeFields(done));
            writeStock(txn, result.getStockMovements());
            String orderId = done.getId();
            Map<String, Object> customer = new HashMap<>();
            CreditEntry credit = result.getCreditEntry();
            if (credit != null) {
                DocumentReference ledger = db.collection(FirestorePaths.CREDIT_LEDGER).document();
                txn.set(ledger, CreditEntryMapper.toMap(credit.withOrderId(orderId)));
                CustomerFields.balanceChange(customer, result.getBalanceDeltaCentavos(), before, now,
                        ledger.getId());
            }
            ContainerEntry lend = result.getContainerEntry();
            if (lend != null) {
                DocumentReference ledger = db.collection(FirestorePaths.CONTAINER_LEDGER).document();
                txn.set(ledger, ContainerEntryMapper.toMap(lend.withOrderId(orderId)));
                CustomerFields.containerChange(customer, result.getGallonsHeldDelta(),
                        lend.getDepositCentavos(), ledger.getId());
            }
            putIncrement(customer, FirestorePaths.TOTAL_SPENT, result.getSpentDeltaCentavos());
            putIncrement(customer, FirestorePaths.ORDER_COUNT, result.getOrderCountDelta());
            if (done.getCustomerId() != null && !customer.isEmpty()) {
                txn.update(db.collection(FirestorePaths.CUSTOMERS).document(done.getCustomerId()), customer);
            }
            writeNotice(txn, done, now);
            return Result.success(done);
        });
    }

    // ---------------------------------------------------------------- void

    /**
     * Voids a completed app order and reverses its stock, utang and borrowed gallons.
     *
     * @param order the order as last read
     * @param reason why
     * @param note a note, required for OTHER
     * @param callback receives success or an error
     */
    public void voidOrder(@NonNull Order order, @NonNull VoidReason reason, @Nullable String note,
            @NonNull Callback<Void> callback) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(callback, "callback");
        Instant now = clock.instant();
        AppError early = trial(() -> saleReversal.reverse(order, reason, note, now));
        if (early != null) {
            callback.onResult(Result.failure(early));
            return;
        }
        DocumentReference ref = orderRef(order.getId());
        Callback<Order> done = r -> callback.onResult(
                r.isSuccess() ? Result.success(null) : Result.failure(r.getError()));
        runOnline("void this order", done, txn -> {
            Result<Order> read = readFresh(txn, ref, OrderStatus.COMPLETED);
            if (!read.isSuccess()) {
                return read;
            }
            SaleReversal.Reversal reversal;
            try {
                reversal = saleReversal.reverse(read.getValue(), reason, note, now);
            } catch (IllegalStateException | IllegalArgumentException e) {
                return invalid(e);
            }
            Order voided = reversal.getVoidedOrder();
            Customer before = readCustomer(txn, voided.getCustomerId());
            txn.update(ref, OrderMapper.voidFields(voided));
            writeStock(txn, reversal.getStockMovements());
            Map<String, Object> customer = new HashMap<>();
            CreditEntry credit = reversal.getCreditEntry();
            if (credit != null) {
                DocumentReference ledger = db.collection(FirestorePaths.CREDIT_LEDGER).document();
                txn.set(ledger, CreditEntryMapper.toMap(credit));
                CustomerFields.balanceChange(customer, credit.getAmountCentavos(), before, now,
                        ledger.getId());
            }
            ContainerEntry back = reversal.getContainerEntry();
            if (back != null) {
                DocumentReference ledger = db.collection(FirestorePaths.CONTAINER_LEDGER).document();
                txn.set(ledger, ContainerEntryMapper.toMap(back));
                CustomerFields.containerChange(customer, back.getGallonsDelta(),
                        Math.negateExact(back.getDepositCentavos()), ledger.getId());
            }
            putIncrement(customer, FirestorePaths.TOTAL_SPENT, Math.negateExact(voided.getTotalCentavos()));
            putIncrement(customer, FirestorePaths.ORDER_COUNT, -1L);
            if (voided.getCustomerId() != null) {
                txn.update(db.collection(FirestorePaths.CUSTOMERS).document(voided.getCustomerId()), customer);
            }
            writeNotice(txn, voided, now);
            return Result.success(voided);
        });
    }

    // ---------------------------------------------------------------- rider note

    /**
     * Sets or clears the rider note. Online it checks the stored order still takes a note; offline
     * it is queued as a plain write (see the class comment).
     *
     * @param order the order
     * @param note the note, blank clears it
     * @param callback receives success or an error
     */
    public void setRiderNote(@NonNull Order order, @NonNull String note, @NonNull Callback<Void> callback) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(note, "note");
        Objects.requireNonNull(callback, "callback");
        Order updated;
        try {
            updated = order.withRiderNote(note);
        } catch (IllegalStateException | IllegalArgumentException e) {
            callback.onResult(Result.failure(new AppError(AppError.Kind.INVALID_INPUT, e.getMessage(), e)));
            return;
        }
        DocumentReference ref = orderRef(order.getId());
        if (!network.isOnline()) {
            WriteBatch batch = db.batch();
            batch.update(ref, OrderMapper.riderNoteFields(updated));
            writeAck.deliver(batch.commit(), false, null, callback);
            return;
        }
        Callback<Order> done = r -> callback.onResult(
                r.isSuccess() ? Result.success(null) : Result.failure(r.getError()));
        runOnline("save the rider note", done, txn -> {
            DocumentSnapshot snap = txn.get(ref);
            Result<Order> read = parse(snap);
            if (!read.isSuccess()) {
                return read;
            }
            Order after;
            try {
                after = read.getValue().withRiderNote(note);
            } catch (IllegalStateException | IllegalArgumentException e) {
                return invalid(e);
            }
            txn.update(ref, OrderMapper.riderNoteFields(after));
            return Result.success(after);
        });
    }

    // ---------------------------------------------------------------- shared

    /** What a Firestore transaction body does; returns a failure to stop without writing. */
    @FunctionalInterface
    private interface Body extends Transaction.Function<Result<Order>> {
    }

    private void runOnline(String what, Callback<Order> callback, Body body) {
        if (!network.isOnline()) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NETWORK,
                    "You need an internet connection to " + what + ". Reconnect and try again.")));
            return;
        }
        db.runTransaction(body).addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                callback.onResult(t.getResult());
            } else {
                TaskResults.fail(callback, t.getException());
            }
        });
    }

    private Result<Order> readFresh(Transaction txn, DocumentReference ref, OrderStatus expected)
            throws FirebaseFirestoreException {
        Result<Order> read = parse(txn.get(ref));
        if (!read.isSuccess()) {
            return read;
        }
        AppError stale = staleError(read.getValue(), expected);
        return stale == null ? read : Result.failure(stale);
    }

    private static Result<Order> parse(DocumentSnapshot snap) {
        if (!snap.exists() || snap.getData() == null) {
            return Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "Order not found"));
        }
        try {
            Order stored = OrderMapper.fromMap(snap.getId(), snap.getData());
            if (!stored.getChannel().isBuyerOrder()) {
                return Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                        "Only app orders are handled here"));
            }
            return Result.success(stored);
        } catch (RuntimeException e) {
            return Result.failure(TaskResults.corrupt(e));
        }
    }

    /**
     * Compares the stored status with the one the owner acted on.
     *
     * @param stored the order read from the server
     * @param expected the status the owner saw
     * @return null when they match, otherwise an INVALID_INPUT error that names both
     */
    @Nullable
    static AppError staleError(@NonNull Order stored, @NonNull OrderStatus expected) {
        if (stored.getStatus() == expected) {
            return null;
        }
        return AppError.of(AppError.Kind.INVALID_INPUT, "Order " + stored.getNumber().getValue()
                + " changed to " + stored.getStatus() + " while you were looking at it (you saw "
                + expected + "). Check it and try again.");
    }

    private void writeNotice(Transaction txn, Order after, Instant now) {
        StatusNotice notice = StatusNotice.of(after);
        if (notice == null || after.getBuyerUid() == null) {
            return;
        }
        BuyerNotification notification = notice.toNotification(noticeTexts, now);
        DocumentReference ref = db.collection(FirestorePaths.USERS).document(after.getBuyerUid())
                .collection(FirestorePaths.NOTIFICATIONS).document();
        txn.set(ref, BuyerNotificationMapper.toMap(notification));
    }

    private void writeStock(Transaction txn, List<StockMovement> movements) {
        for (StockMovement m : movements) {
            txn.set(db.collection(FirestorePaths.STOCK_MOVEMENTS).document(), StockMovementMapper.toMap(m));
        }
        for (Map.Entry<String, Long> e : SaleWriteMath.stockDeltas(movements).entrySet()) {
            Map<String, Object> inc = new HashMap<>();
            inc.put(FirestorePaths.ON_HAND_MILLI, FieldValue.increment(e.getValue()));
            txn.update(db.collection(FirestorePaths.INVENTORY).document(e.getKey()), inc);
        }
    }

    /** Reads the customer inside a transaction; null when there is none or it cannot be read. */
    @Nullable
    private Customer readCustomer(Transaction txn, @Nullable String customerId)
            throws FirebaseFirestoreException {
        if (customerId == null) {
            return null;
        }
        DocumentSnapshot snap = txn.get(db.collection(FirestorePaths.CUSTOMERS).document(customerId));
        if (!snap.exists() || snap.getData() == null) {
            return null;
        }
        try {
            return CustomerMapper.fromMap(snap.getId(), snap.getData());
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static void putIncrement(Map<String, Object> fields, String key, long delta) {
        if (delta != 0L) {
            fields.put(key, FieldValue.increment(delta));
        }
    }

    private DocumentReference orderRef(String id) {
        return db.collection(FirestorePaths.ORDERS).document(id);
    }

    private static Result<Order> invalid(RuntimeException e) {
        return Result.failure(new AppError(AppError.Kind.INVALID_INPUT, e.getMessage(), e));
    }

    /** Runs a domain check and returns the INVALID_INPUT error it throws, or null. */
    @Nullable
    private static AppError trial(Runnable check) {
        try {
            check.run();
            return null;
        } catch (IllegalStateException | IllegalArgumentException e) {
            return new AppError(AppError.Kind.INVALID_INPUT, String.valueOf(e.getMessage()), e);
        }
    }
}
