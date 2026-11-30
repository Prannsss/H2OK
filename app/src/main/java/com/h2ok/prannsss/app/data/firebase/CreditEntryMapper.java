package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Converts {@link CreditEntry} to and from a {@code creditLedger} document. The amount is the
 * signed change to the customer's balance; the type is stored lower-case.
 */
public final class CreditEntryMapper {

    private CreditEntryMapper() {
    }

    /**
     * Converts an entry to stored fields. The order id and note are omitted when absent.
     *
     * @param entry the entry
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull CreditEntry entry) {
        Objects.requireNonNull(entry, "entry");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.CUSTOMER_ID, entry.getCustomerId());
        map.put(FirestorePaths.TYPE, FieldCodec.write(entry.getType()));
        map.put(FirestorePaths.LEDGER_AMOUNT, entry.getAmountCentavos());
        if (entry.getOrderId() != null) {
            map.put(FirestorePaths.LEDGER_ORDER_ID, entry.getOrderId());
        }
        if (!entry.getNote().isEmpty()) {
            map.put(FirestorePaths.NOTE, entry.getNote());
        }
        map.put(FirestorePaths.AT, FieldCodec.timestamp(entry.getAt()));
        return map;
    }

    /**
     * Rebuilds an entry.
     *
     * @param id the document id
     * @param data the document data
     * @return the entry
     * @throws IllegalArgumentException if a required field is missing or invalid
     */
    @NonNull
    public static CreditEntry fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        return CreditEntry.restore(id, MapReader.requireString(data, FirestorePaths.CUSTOMER_ID),
                FieldCodec.enumValue(data, FirestorePaths.TYPE, CreditEntryType.class),
                MapReader.number(data, FirestorePaths.LEDGER_AMOUNT),
                MapReader.optionalString(data, FirestorePaths.LEDGER_ORDER_ID),
                MapReader.string(data, FirestorePaths.NOTE, ""),
                FieldCodec.instant(data, FirestorePaths.AT));
    }
}
