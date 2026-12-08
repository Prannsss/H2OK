package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FieldValue;

import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.report.CompletedAtBackfill;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Converts {@link Order} to and from an {@code orders} document. Status, payment and void enums are
 * stored as their upper-case names (as in the spec), channel, fulfilment and line kind as lower-case.
 * Stock used is a map of item id to milli-units. Absent optional fields are not written. App orders
 * also store buyerUid, deliveryFee, fetchFee, deposit, borrowedGallons, slotStart/slotEnd (timestamps),
 * address {line, barangay, city, landmark} and cancelledAt; walk-in documents never get these.
 * Stage 5 adds declineReason (upper-case name), declineNote and riderNote, written only when present.
 * Stage 8 adds completedAt (timestamp), written when an order is completed (and by the one-time
 * backfill for older ones).
 * Stage 8d adds eventAt, a server timestamp set on creation and on every change of status or payment
 * status (never by a rider-note change, a number assignment or the completedAt backfill).
 */
public final class OrderMapper {

    private OrderMapper() {
    }

    /**
     * Converts an order to its stored fields, including {@code numberPending} and the void fields
     * when the order is voided.
     *
     * @param order the order
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull Order order) {
        Objects.requireNonNull(order, "order");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.NUMBER, order.getNumber().getValue());
        map.put(FirestorePaths.NUMBER_PENDING, order.isNumberPending());
        map.put(FirestorePaths.CHANNEL, FieldCodec.write(order.getChannel()));
        map.put(FirestorePaths.FULFILMENT, FieldCodec.write(order.getFulfilment()));
        map.put(FirestorePaths.STATUS, order.getStatus().name());
        map.put(FirestorePaths.PAYMENT_STATUS, order.getPaymentStatus().name());
        map.put(FirestorePaths.PAYMENT_METHOD, order.getPaymentMethod().name());
        map.put(FirestorePaths.IS_DEMO_PAYMENT, order.isDemoPayment());
        if (order.getPaymentRef() != null) {
            map.put(FirestorePaths.PAYMENT_REF, order.getPaymentRef());
        }
        if (order.getCashReceivedCentavos() != null) {
            map.put(FirestorePaths.CASH_RECEIVED, order.getCashReceivedCentavos());
            map.put(FirestorePaths.CHANGE, order.getChangeCentavos());
        }
        List<Object> lines = new ArrayList<>();
        for (OrderLine line : order.getLines()) {
            lines.add(lineToMap(line));
        }
        map.put(FirestorePaths.LINES, lines);
        map.put(FirestorePaths.SUBTOTAL, order.getSubtotalCentavos());
        map.put(FirestorePaths.TOTAL, order.getTotalCentavos());
        if (order.getCustomerId() != null) {
            map.put(FirestorePaths.CUSTOMER_ID, order.getCustomerId());
        }
        if (order.getCustomerName() != null) {
            map.put(FirestorePaths.CUSTOMER_DISPLAY_NAME, order.getCustomerName());
        }
        map.put(FirestorePaths.CREATED_AT, FieldCodec.timestamp(order.getCreatedAt()));
        map.put(FirestorePaths.STATUS_HISTORY, historyToList(order.getStatusHistory()));
        Map<String, Object> stock = new HashMap<>();
        for (Map.Entry<String, Quantity> e : order.getStockUsed().entrySet()) {
            stock.put(e.getKey(), e.getValue().getMilli());
        }
        map.put(FirestorePaths.STOCK_USED, stock);
        if (order.getCompletedAt() != null) {
            map.put(FirestorePaths.COMPLETED_AT, FieldCodec.timestamp(order.getCompletedAt()));
        }
        map.putAll(voidFields(order));
        map.put(FirestorePaths.EVENT_AT, FieldValue.serverTimestamp());
        if (order.getChannel().isBuyerOrder()) {
            map.putAll(appFields(order));
        } else if (order.getBorrowedGallons() > 0) {
            // Stage 7: a counter sale that lends gallons records the deposit and the gallons.
            map.put(FirestorePaths.DEPOSIT_PAID, order.getDepositCentavos());
            map.put(FirestorePaths.BORROWED_GALLONS, (long) order.getBorrowedGallons());
        }
        return map;
    }

    /**
     * Returns the fields only an app (buyer) order has: buyer, fees, deposit, borrowed gallons, the
     * slot, the address and the cancel time. Walk-in documents never get these, except the deposit and borrowed gallons of a
     * counter sale that lends gallons (see {@link #toMap}).
     */
    private static Map<String, Object> appFields(Order order) {
        Map<String, Object> map = new HashMap<>();
        if (order.getBuyerUid() != null) {
            map.put(FirestorePaths.BUYER_UID, order.getBuyerUid());
        }
        if (order.getScheduleId() != null) {
            map.put(FirestorePaths.SCHEDULE_ID, order.getScheduleId());
        }
        map.put(FirestorePaths.DELIVERY_FEE_PAID, order.getDeliveryFeeCentavos());
        map.put(FirestorePaths.FETCH_FEE_PAID, order.getFetchFeeCentavos());
        map.put(FirestorePaths.DEPOSIT_PAID, order.getDepositCentavos());
        map.put(FirestorePaths.BORROWED_GALLONS, (long) order.getBorrowedGallons());
        if (order.getSlotStart() != null && order.getSlotEnd() != null) {
            map.put(FirestorePaths.SLOT_START_AT, FieldCodec.timestamp(order.getSlotStart()));
            map.put(FirestorePaths.SLOT_END_AT, FieldCodec.timestamp(order.getSlotEnd()));
        }
        if (order.getDeliveryAddress() != null) {
            Address a = order.getDeliveryAddress();
            Map<String, Object> address = new HashMap<>();
            address.put(FirestorePaths.LINE, a.getLine());
            address.put(FirestorePaths.BARANGAY, a.getBarangay());
            address.put(FirestorePaths.CITY, a.getCity());
            address.put(FirestorePaths.LANDMARK, a.getLandmark());
            map.put(FirestorePaths.DELIVERY_ADDRESS, address);
        }
        if (order.getCancelledAt() != null) {
            map.put(FirestorePaths.CANCELLED_AT, FieldCodec.timestamp(order.getCancelledAt()));
        }
        if (order.getDeclineReason() != null) {
            map.putAll(declineExtras(order));
        }
        if (order.getRiderNote() != null) {
            map.put(FirestorePaths.RIDER_NOTE, order.getRiderNote());
        }
        return map;
    }

    private static Map<String, Object> declineExtras(Order order) {
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.DECLINE_REASON, order.getDeclineReason().name());
        if (order.getDeclineNote() != null && !order.getDeclineNote().isEmpty()) {
            map.put(FirestorePaths.DECLINE_NOTE, order.getDeclineNote());
        }
        return map;
    }

    /**
     * Returns only the fields that change when the owner moves an order one plain step (accept,
     * start preparing, out for delivery, ready for pickup): the status, the status history and the
     * rider note when the order has one.
     *
     * @param order the order after the step
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> advanceFields(@NonNull Order order) {
        Objects.requireNonNull(order, "order");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.STATUS, order.getStatus().name());
        map.put(FirestorePaths.STATUS_HISTORY, historyToList(order.getStatusHistory()));
        map.put(FirestorePaths.EVENT_AT, FieldValue.serverTimestamp());
        if (order.getRiderNote() != null) {
            map.put(FirestorePaths.RIDER_NOTE, order.getRiderNote());
        }
        return map;
    }

    /**
     * Returns only the fields that change when the owner declines an order: status, history, the
     * decline reason and its note (the note is left out when empty), plus {@code paymentStatus:
     * REFUNDED} when a held (PROCESSING) demo payment is released.
     *
     * @param order the declined order
     * @return a mutable map; empty when the order is not declined
     */
    @NonNull
    public static Map<String, Object> declineFields(@NonNull Order order) {
        Objects.requireNonNull(order, "order");
        Map<String, Object> map = new HashMap<>();
        if (order.getStatus() != OrderStatus.DECLINED || order.getDeclineReason() == null) {
            return map;
        }
        map.put(FirestorePaths.STATUS, order.getStatus().name());
        map.put(FirestorePaths.STATUS_HISTORY, historyToList(order.getStatusHistory()));
        map.putAll(declineExtras(order));
        putRefund(map, order);
        map.put(FirestorePaths.EVENT_AT, FieldValue.serverTimestamp());
        return map;
    }

    /**
     * Returns the one field a rider-note change writes: the note, or a delete marker when the order
     * has no note any more (a blank note clears it).
     *
     * @param order the order with its new rider note
     * @return a mutable map with only {@code riderNote}
     */
    @NonNull
    public static Map<String, Object> riderNoteFields(@NonNull Order order) {
        Objects.requireNonNull(order, "order");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.RIDER_NOTE,
                order.getRiderNote() == null ? FieldValue.delete() : order.getRiderNote());
        return map;
    }

    /**
     * Returns only the fields that change when the owner completes an app order: status, history,
     * payment status and method, cash received and change when given, the stock used and the
     * completion time ({@code completedAt}).
     *
     * @param order the completed order
     * @return a mutable map; empty when the order is not completed
     */
    @NonNull
    public static Map<String, Object> completeFields(@NonNull Order order) {
        Objects.requireNonNull(order, "order");
        Map<String, Object> map = new HashMap<>();
        if (order.getStatus() != OrderStatus.COMPLETED) {
            return map;
        }
        map.put(FirestorePaths.STATUS, order.getStatus().name());
        map.put(FirestorePaths.STATUS_HISTORY, historyToList(order.getStatusHistory()));
        map.put(FirestorePaths.PAYMENT_STATUS, order.getPaymentStatus().name());
        map.put(FirestorePaths.PAYMENT_METHOD, order.getPaymentMethod().name());
        if (order.getCashReceivedCentavos() != null) {
            map.put(FirestorePaths.CASH_RECEIVED, order.getCashReceivedCentavos());
            map.put(FirestorePaths.CHANGE, order.getChangeCentavos());
        }
        Map<String, Object> stock = new HashMap<>();
        for (Map.Entry<String, Quantity> e : order.getStockUsed().entrySet()) {
            stock.put(e.getKey(), e.getValue().getMilli());
        }
        map.put(FirestorePaths.STOCK_USED, stock);
        Instant completedAt = CompletedAtBackfill.effectiveCompletedAt(order);
        if (completedAt != null) {
            map.put(FirestorePaths.COMPLETED_AT, FieldCodec.timestamp(completedAt));
        }
        map.put(FirestorePaths.EVENT_AT, FieldValue.serverTimestamp());
        return map;
    }

    /**
     * Returns the one field the backfill of an older completed order writes.
     *
     * @param completedAt the time to store, required
     * @return a mutable map with only {@code completedAt}
     */
    @NonNull
    public static Map<String, Object> completedAtFields(@NonNull Instant completedAt) {
        Objects.requireNonNull(completedAt, "completedAt");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.COMPLETED_AT, FieldCodec.timestamp(completedAt));
        return map;
    }

    /**
     * Returns only the fields that change when a buyer cancels: status, cancel time and the status
     * history, plus {@code paymentStatus: REFUNDED} when a held (PROCESSING) demo payment is released.
     * Empty when the order is not cancelled.
     *
     * @param order the cancelled order
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> cancelFields(@NonNull Order order) {
        Objects.requireNonNull(order, "order");
        Map<String, Object> map = new HashMap<>();
        if (order.getStatus() != OrderStatus.CANCELLED || order.getCancelledAt() == null) {
            return map;
        }
        map.put(FirestorePaths.STATUS, order.getStatus().name());
        map.put(FirestorePaths.CANCELLED_AT, FieldCodec.timestamp(order.getCancelledAt()));
        map.put(FirestorePaths.STATUS_HISTORY, historyToList(order.getStatusHistory()));
        putRefund(map, order);
        map.put(FirestorePaths.EVENT_AT, FieldValue.serverTimestamp());
        return map;
    }

    /** A held (PROCESSING) demo payment that was released is written as REFUNDED with the status. */
    private static void putRefund(Map<String, Object> map, Order order) {
        if (order.getPaymentStatus() == PaymentStatus.REFUNDED) {
            map.put(FirestorePaths.PAYMENT_STATUS, order.getPaymentStatus().name());
        }
    }

    /**
     * Returns only the fields that change when an order is voided: status, reason, note, time and
     * the status history. Empty when the order is not voided.
     *
     * @param order the voided order
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> voidFields(@NonNull Order order) {
        Objects.requireNonNull(order, "order");
        Map<String, Object> map = new HashMap<>();
        if (order.getStatus() != OrderStatus.VOIDED) {
            return map;
        }
        map.put(FirestorePaths.STATUS, order.getStatus().name());
        map.put(FirestorePaths.VOID_REASON, order.getVoidReason().name());
        map.put(FirestorePaths.VOID_NOTE, order.getVoidNote());
        map.put(FirestorePaths.VOIDED_AT, FieldCodec.timestamp(order.getVoidedAt()));
        map.put(FirestorePaths.STATUS_HISTORY, historyToList(order.getStatusHistory()));
        map.put(FirestorePaths.EVENT_AT, FieldValue.serverTimestamp());
        return map;
    }

    /**
     * Rebuilds an order. The number is parsed from {@code number}; whether it is pending follows
     * from the number itself.
     *
     * @param id the document id
     * @param data the document data
     * @return the order
     * @throws IllegalArgumentException if a required field is missing or invalid, an enum string is
     *         unknown, or the data breaks an order rule
     */
    @NonNull
    public static Order fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        Order.Builder b = new Order.Builder()
                .id(id)
                .number(OrderNumber.parse(MapReader.requireString(data, FirestorePaths.NUMBER)))
                .channel(FieldCodec.enumValue(data, FirestorePaths.CHANNEL, Channel.class))
                .fulfilment(FieldCodec.enumValue(data, FirestorePaths.FULFILMENT, Fulfilment.class))
                .status(FieldCodec.enumValue(data, FirestorePaths.STATUS, OrderStatus.class))
                .paymentStatus(FieldCodec.enumValue(data, FirestorePaths.PAYMENT_STATUS,
                        PaymentStatus.class))
                .paymentMethod(FieldCodec.enumValue(data, FirestorePaths.PAYMENT_METHOD,
                        PaymentMethod.class))
                .paymentRef(MapReader.optionalString(data, FirestorePaths.PAYMENT_REF))
                .lines(linesFromList(data.get(FirestorePaths.LINES)))
                .subtotalCentavos(MapReader.number(data, FirestorePaths.SUBTOTAL))
                .totalCentavos(MapReader.number(data, FirestorePaths.TOTAL))
                .customer(MapReader.optionalString(data, FirestorePaths.CUSTOMER_ID),
                        MapReader.optionalString(data, FirestorePaths.CUSTOMER_DISPLAY_NAME))
                .createdAt(FieldCodec.instant(data, FirestorePaths.CREATED_AT))
                .statusHistory(historyFromList(data.get(FirestorePaths.STATUS_HISTORY)))
                .stockUsed(stockFromMap(data.get(FirestorePaths.STOCK_USED)));
        if (data.get(FirestorePaths.CASH_RECEIVED) instanceof Number) {
            b.cash(MapReader.number(data, FirestorePaths.CASH_RECEIVED),
                    MapReader.number(data, FirestorePaths.CHANGE));
        }
        if (data.get(FirestorePaths.VOID_REASON) != null) {
            b.voidReason(FieldCodec.enumValue(data, FirestorePaths.VOID_REASON, VoidReason.class))
                    .voidNote(MapReader.string(data, FirestorePaths.VOID_NOTE, ""))
                    .voidedAt(FieldCodec.instant(data, FirestorePaths.VOIDED_AT));
        }
        b.buyerUid(MapReader.optionalString(data, FirestorePaths.BUYER_UID))
                .scheduleId(MapReader.optionalString(data, FirestorePaths.SCHEDULE_ID))
                .deliveryFeeCentavos(optionalNumber(data, FirestorePaths.DELIVERY_FEE_PAID))
                .fetchFeeCentavos(optionalNumber(data, FirestorePaths.FETCH_FEE_PAID))
                .depositCentavos(optionalNumber(data, FirestorePaths.DEPOSIT_PAID))
                .borrowedGallons((int) optionalNumber(data, FirestorePaths.BORROWED_GALLONS))
                .slot(FieldCodec.optionalInstant(data, FirestorePaths.SLOT_START_AT),
                        FieldCodec.optionalInstant(data, FirestorePaths.SLOT_END_AT))
                .cancelledAt(FieldCodec.optionalInstant(data, FirestorePaths.CANCELLED_AT))
                .completedAt(FieldCodec.optionalInstant(data, FirestorePaths.COMPLETED_AT))
                .eventAt(eventAtOf(data))
                .riderNote(MapReader.optionalString(data, FirestorePaths.RIDER_NOTE));
        if (data.get(FirestorePaths.DECLINE_REASON) != null) {
            b.declineReason(FieldCodec.enumValue(data, FirestorePaths.DECLINE_REASON, DeclineReason.class))
                    .declineNote(MapReader.string(data, FirestorePaths.DECLINE_NOTE, ""));
        }
        if (data.get(FirestorePaths.DELIVERY_ADDRESS) != null) {
            Map<String, Object> a = MapReader.map(data.get(FirestorePaths.DELIVERY_ADDRESS),
                    FirestorePaths.DELIVERY_ADDRESS);
            b.deliveryAddress(Address.builder()
                    .line(MapReader.string(a, FirestorePaths.LINE, ""))
                    .barangay(MapReader.string(a, FirestorePaths.BARANGAY, ""))
                    .city(MapReader.string(a, FirestorePaths.CITY, ""))
                    .landmark(MapReader.string(a, FirestorePaths.LANDMARK, ""))
                    .build());
        }
        return b.build();
    }

    /** eventAt is written as a server timestamp; until the server answers it may be missing. */
    private static Instant eventAtOf(Map<String, Object> data) {
        return data.get(FirestorePaths.EVENT_AT) instanceof Timestamp
                ? FieldCodec.optionalInstant(data, FirestorePaths.EVENT_AT) : null;
    }

    private static long optionalNumber(Map<String, Object> data, String key) {
        return data.get(key) instanceof Number ? ((Number) data.get(key)).longValue() : 0L;
    }

    private static Map<String, Object> lineToMap(OrderLine line) {
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.LINE_KIND, FieldCodec.write(line.getKind()));
        map.put(FirestorePaths.LINE_REF_ID, line.getRefId());
        map.put(FirestorePaths.LINE_NAME, line.getName());
        map.put(FirestorePaths.LINE_QTY, line.getQty());
        map.put(FirestorePaths.LINE_UNIT_PRICE, line.getUnitPriceCentavos());
        return map;
    }

    private static List<OrderLine> linesFromList(Object value) {
        List<OrderLine> lines = new ArrayList<>();
        for (Object item : requireList(value, FirestorePaths.LINES)) {
            Map<String, Object> m = MapReader.map(item, FirestorePaths.LINES);
            lines.add(OrderLine.of(
                    FieldCodec.enumValue(m, FirestorePaths.LINE_KIND, LineKind.class),
                    MapReader.requireString(m, FirestorePaths.LINE_REF_ID),
                    MapReader.requireString(m, FirestorePaths.LINE_NAME),
                    (int) MapReader.number(m, FirestorePaths.LINE_QTY),
                    MapReader.number(m, FirestorePaths.LINE_UNIT_PRICE)));
        }
        return lines;
    }

    private static List<Object> historyToList(List<StatusChange> history) {
        List<Object> out = new ArrayList<>();
        for (StatusChange change : history) {
            Map<String, Object> m = new HashMap<>();
            m.put(FirestorePaths.HISTORY_STATUS, change.getStatus().name());
            m.put(FirestorePaths.HISTORY_AT, FieldCodec.timestamp(change.getAt()));
            out.add(m);
        }
        return out;
    }

    private static List<StatusChange> historyFromList(Object value) {
        List<StatusChange> out = new ArrayList<>();
        for (Object item : requireList(value, FirestorePaths.STATUS_HISTORY)) {
            Map<String, Object> m = MapReader.map(item, FirestorePaths.STATUS_HISTORY);
            out.add(new StatusChange(
                    FieldCodec.enumValue(m, FirestorePaths.HISTORY_STATUS, OrderStatus.class),
                    FieldCodec.instant(m, FirestorePaths.HISTORY_AT)));
        }
        return out;
    }

    private static Map<String, Quantity> stockFromMap(Object value) {
        Map<String, Quantity> out = new HashMap<>();
        if (value == null) {
            return out;
        }
        for (Map.Entry<String, Object> e : MapReader.map(value, FirestorePaths.STOCK_USED).entrySet()) {
            if (!(e.getValue() instanceof Number)) {
                throw new IllegalArgumentException("Invalid stock used for item " + e.getKey());
            }
            out.put(e.getKey(), Quantity.ofMilli(((Number) e.getValue()).longValue()));
        }
        return out;
    }

    private static List<?> requireList(Object value, String what) {
        if (!(value instanceof List)) {
            throw new IllegalArgumentException("Missing or invalid list: " + what);
        }
        return (List<?>) value;
    }
}
