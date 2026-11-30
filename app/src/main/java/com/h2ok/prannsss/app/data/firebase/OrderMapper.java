package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Channel;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Converts {@link Order} to and from an {@code orders} document. Status, payment and void enums are
 * stored as their upper-case names (as in the spec), channel, fulfilment and line kind as lower-case.
 * Stock used is a map of item id to milli-units. Absent optional fields are not written.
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
        map.putAll(voidFields(order));
        return map;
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
        return b.build();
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
