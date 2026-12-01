package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.ContainerEntryType;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Converts {@link ContainerEntry} to and from a {@code containerLedger} document: customerId, type
 * ({@code lend} or {@code return}), qty, deposit in centavos, optional orderId and the time.
 */
public final class ContainerEntryMapper {

    private ContainerEntryMapper() {
    }

    /**
     * Converts an entry to stored fields. The order id is omitted when absent.
     *
     * @param entry the entry
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull ContainerEntry entry) {
        Objects.requireNonNull(entry, "entry");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.CUSTOMER_ID, entry.getCustomerId());
        map.put(FirestorePaths.TYPE, FieldCodec.write(entry.getType()));
        map.put(FirestorePaths.CONTAINER_QTY, (long) entry.getQty());
        map.put(FirestorePaths.CONTAINER_DEPOSIT, entry.getDepositCentavos());
        if (entry.getOrderId() != null) {
            map.put(FirestorePaths.LEDGER_ORDER_ID, entry.getOrderId());
        }
        map.put(FirestorePaths.AT, FieldCodec.timestamp(entry.getAt()));
        return map;
    }

    /**
     * Rebuilds an entry. A missing deposit counts as zero.
     *
     * @param id the document id
     * @param data the document data
     * @return the entry
     * @throws IllegalArgumentException if a required field is missing or invalid
     */
    @NonNull
    public static ContainerEntry fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        Object deposit = data.get(FirestorePaths.CONTAINER_DEPOSIT);
        return ContainerEntry.restore(id, MapReader.requireString(data, FirestorePaths.CUSTOMER_ID),
                FieldCodec.enumValue(data, FirestorePaths.TYPE, ContainerEntryType.class),
                (int) MapReader.number(data, FirestorePaths.CONTAINER_QTY),
                deposit instanceof Number ? ((Number) deposit).longValue() : 0L,
                MapReader.optionalString(data, FirestorePaths.LEDGER_ORDER_ID),
                FieldCodec.instant(data, FirestorePaths.AT));
    }
}
