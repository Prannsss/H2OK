package com.h2ok.prannsss.app.ui.owner.orders;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.CreditRefusedException;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.Settlement;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.order.CompletionBuilder;
import com.h2ok.prannsss.app.domain.order.CompletionResult;
import com.h2ok.prannsss.app.domain.order.OrderAction;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

import javax.inject.Inject;

/**
 * Everything the owner can do to an order, in one place for the list, the detail screen and the
 * sheets: it checks the connection first (owner order actions need one), calls the repository and
 * turns the outcome into an {@link OrderNotice}. It also ignores a second tap on an order whose
 * action is still running. Not thread safe; use it from the main thread.
 */
public final class OwnerOrderActions {

    private final OrderRepository orders;
    private final NetworkStatus network;
    private final CompletionBuilder completion;
    private final Set<String> running = new HashSet<>();

    /**
     * Creates the actions.
     *
     * @param orders where orders are changed
     * @param network tells whether the device is online
     * @param completion works out what completing an order writes
     */
    @Inject
    public OwnerOrderActions(@NonNull OrderRepository orders, @NonNull NetworkStatus network,
            @NonNull CompletionBuilder completion) {
        this.orders = Objects.requireNonNull(orders, "orders");
        this.network = Objects.requireNonNull(network, "network");
        this.completion = Objects.requireNonNull(completion, "completion");
    }

    /**
     * Runs the owner's action on an order: simple steps run at once; the others ask for a sheet.
     *
     * @param order the order as the owner sees it, required
     * @param action what the owner chose, required
     * @param sink receives the message or the sheet to open, once
     */
    public void perform(@NonNull Order order, @NonNull OrderAction action,
            @NonNull Consumer<OrderEvent> sink) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(sink, "sink");
        switch (Objects.requireNonNull(action, "action")) {
            case ACCEPT:
            case START_PREPARING:
            case READY_FOR_PICKUP:
                advance(order, action.getTarget(), null, notice -> sink.accept(OrderEvent.showing(notice)));
                break;
            case OUT_FOR_DELIVERY:
                sink.accept(OrderEvent.opening(OrderSheetKind.DISPATCH_NOTE, order.getId()));
                break;
            case COMPLETE:
                sink.accept(OrderEvent.opening(OrderSheetKind.COMPLETE, order.getId()));
                break;
            case DECLINE:
                sink.accept(OrderEvent.opening(OrderSheetKind.DECLINE, order.getId()));
                break;
            case VOID:
                sink.accept(OrderEvent.opening(OrderSheetKind.VOID, order.getId()));
                break;
            default:
                throw new IllegalStateException("Unknown action " + action);
        }
    }

    /**
     * Moves an order one plain step (accepted, preparing, out for delivery, ready for pickup).
     *
     * @param order the order as the owner sees it, required
     * @param next the status to move to, required
     * @param riderNote an optional rider note, only used for out for delivery
     * @param sink receives the outcome
     */
    public void advance(@NonNull Order order, @NonNull OrderStatus next, @Nullable String riderNote,
            @NonNull Consumer<OrderNotice> sink) {
        this.<Order>execute(order, sink, successKind(next), false,
                done -> orders.advance(order, next, riderNote, done));
    }

    /**
     * Declines a PENDING order.
     *
     * @param order the order as the owner sees it, required
     * @param reason why, required
     * @param note a note, required for {@link DeclineReason#OTHER}
     * @param sink receives the outcome
     */
    public void decline(@NonNull Order order, @NonNull DeclineReason reason, @Nullable String note,
            @NonNull Consumer<OrderNotice> sink) {
        this.<Order>execute(order, sink, OrderNotice.Kind.DECLINED, false,
                done -> orders.decline(order, reason, note, done));
    }

    /**
     * Voids a completed order.
     *
     * @param order the order as the owner sees it, required
     * @param reason why, required
     * @param note a note, required for {@link VoidReason#OTHER}
     * @param sink receives the outcome
     */
    public void voidOrder(@NonNull Order order, @NonNull VoidReason reason, @Nullable String note,
            @NonNull Consumer<OrderNotice> sink) {
        this.<Void>execute(order, sink, OrderNotice.Kind.VOIDED, false,
                done -> orders.voidSale(order, reason, note, done));
    }

    /**
     * Sets or clears the rider note.
     *
     * @param order the order as the owner sees it, required
     * @param note the note, blank clears it
     * @param sink receives the outcome
     */
    public void setRiderNote(@NonNull Order order, @NonNull String note,
            @NonNull Consumer<OrderNotice> sink) {
        this.<Void>execute(order, sink, OrderNotice.Kind.RIDER_NOTE_SAVED, false,
                done -> orders.setRiderNote(order, note, done));
    }

    /**
     * Completes an order with the chosen settlement.
     *
     * @param order the order as the owner sees it, required
     * @param catalog the catalog with the recipes, required
     * @param customer the order's customer as last read, required
     * @param settlement how the payment is settled, required
     * @param sink receives the outcome
     */
    public void complete(@NonNull Order order, @NonNull Catalog catalog, @NonNull Customer customer,
            @NonNull Settlement settlement, @NonNull Consumer<OrderNotice> sink) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(sink, "sink");
        if (!network.isOnline()) {
            sink.accept(notice(OrderNotice.Kind.NEEDS_INTERNET, order));
            return;
        }
        CompletionResult result;
        try {
            result = completion.build(order, catalog, customer, settlement);
        } catch (CreditRefusedException e) {
            sink.accept(notice(OrderNotice.Kind.CREDIT_REFUSED, order));
            return;
        } catch (IllegalStateException | IllegalArgumentException e) {
            sink.accept(notice(OrderNotice.Kind.STALE, order));
            return;
        }
        boolean utang = settlement.getKind() == Settlement.Kind.UTANG;
        this.<Order>execute(order, sink, OrderNotice.Kind.COMPLETED, utang, done -> orders.complete(result, done));
    }

    /**
     * Maps a repository failure to the message the owner sees.
     *
     * @param error the failure, required
     * @param utang true when the failed action put the order on utang (a refused write then means
     *        the customer's balance changed)
     * @return the kind of message
     */
    @NonNull
    static OrderNotice.Kind failureKind(@NonNull AppError error, boolean utang) {
        switch (Objects.requireNonNull(error, "error").getKind()) {
            case NETWORK:
                return OrderNotice.Kind.NEEDS_INTERNET;
            case INVALID_INPUT:
            case NOT_FOUND:
                return OrderNotice.Kind.STALE;
            case PERMISSION_DENIED:
                return utang ? OrderNotice.Kind.CREDIT_REFUSED : OrderNotice.Kind.FAILED;
            default:
                return OrderNotice.Kind.FAILED;
        }
    }

    @NonNull
    private static OrderNotice.Kind successKind(@NonNull OrderStatus next) {
        switch (next) {
            case ACCEPTED:
                return OrderNotice.Kind.ACCEPTED;
            case PREPARING:
                return OrderNotice.Kind.PREPARING;
            case OUT_FOR_DELIVERY:
                return OrderNotice.Kind.OUT_FOR_DELIVERY;
            case READY_FOR_PICKUP:
                return OrderNotice.Kind.READY_FOR_PICKUP;
            default:
                throw new IllegalArgumentException("Not a plain step: " + next);
        }
    }

    private static OrderNotice notice(OrderNotice.Kind kind, Order order) {
        return OrderNotice.of(kind, order.getNumber().getValue());
    }

    private <T> void execute(Order order, Consumer<OrderNotice> sink, OrderNotice.Kind success,
            boolean utang, Consumer<Callback<T>> call) {
        Objects.requireNonNull(sink, "sink");
        if (!network.isOnline()) {
            sink.accept(notice(OrderNotice.Kind.NEEDS_INTERNET, order));
            return;
        }
        if (!running.add(order.getId())) {
            return;
        }
        call.accept(result -> {
            running.remove(order.getId());
            sink.accept(notice(result.isSuccess() ? success : failureKind(result.getError(), utang),
                    order));
        });
    }
}
