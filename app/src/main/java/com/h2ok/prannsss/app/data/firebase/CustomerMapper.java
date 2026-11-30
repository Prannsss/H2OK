package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Converts {@link Customer} to and from a {@code customers} document. Reading is lenient about
 * documents a buyer created for themselves in Stage 1 (long or empty names, a missing timestamp).
 */
public final class CustomerMapper {

    private static final int MAX_NAME = 40;
    private static final String UNNAMED = "Customer";

    private CustomerMapper() {
    }

    /**
     * Converts a customer to the fields written when the owner creates it. Includes the empty
     * address, landmark and gallons held so the shape matches buyer-made customers.
     *
     * @param customer the customer
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull Customer customer) {
        Objects.requireNonNull(customer, "customer");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.CUSTOMER_NAME, customer.getName());
        if (customer.getMobile() != null) {
            map.put(FirestorePaths.CUSTOMER_MOBILE, customer.getMobile().e164());
        }
        map.put(FirestorePaths.CUSTOMER_ADDRESS, "");
        map.put(FirestorePaths.CUSTOMER_LANDMARK, "");
        map.put(FirestorePaths.CREDIT_ENABLED, customer.isCreditEnabled());
        map.put(FirestorePaths.CREDIT_LIMIT, customer.getCreditLimitCentavos());
        map.put(FirestorePaths.BALANCE, customer.getBalanceCentavos());
        map.put(FirestorePaths.GALLONS_HELD, 0L);
        map.put(FirestorePaths.TOTAL_SPENT, customer.getTotalSpentCentavos());
        map.put(FirestorePaths.ORDER_COUNT, (long) customer.getOrderCount());
        map.put(FirestorePaths.CREATED_AT, FieldCodec.timestamp(customer.getCreatedAt()));
        return map;
    }

    /**
     * Rebuilds a customer. A blank name becomes "Customer", a name over 40 characters is cut, a
     * mobile that is not a valid Philippine number is dropped, and a missing {@code createdAt}
     * becomes the epoch, so one odd document never hides the whole list.
     *
     * @param id the document id
     * @param data the document data
     * @return the customer
     * @throws IllegalArgumentException if a number field is missing or invalid
     */
    @NonNull
    public static Customer fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        String mobile = MapReader.optionalString(data, FirestorePaths.CUSTOMER_MOBILE);
        Instant createdAt = FieldCodec.optionalInstant(data, FirestorePaths.CREATED_AT);
        return Customer.of(id, cleanName(MapReader.string(data, FirestorePaths.CUSTOMER_NAME, "")),
                mobile != null && PhoneNumber.isValid(mobile) ? PhoneNumber.parse(mobile) : null,
                MapReader.bool(data, FirestorePaths.CREDIT_ENABLED, false),
                MapReader.number(data, FirestorePaths.CREDIT_LIMIT),
                MapReader.number(data, FirestorePaths.BALANCE),
                MapReader.number(data, FirestorePaths.TOTAL_SPENT),
                (int) MapReader.number(data, FirestorePaths.ORDER_COUNT),
                createdAt == null ? Instant.EPOCH : createdAt);
    }

    private static String cleanName(String raw) {
        String name = raw.trim();
        if (name.isEmpty()) {
            return UNNAMED;
        }
        return name.length() > MAX_NAME ? name.substring(0, MAX_NAME).trim() : name;
    }
}
