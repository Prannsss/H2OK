package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.Cart;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.order.OrderDraft;
import com.h2ok.prannsss.app.domain.order.SlotOption;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * What a schedule delivers each time: containers per size (all of one water type) and add-on
 * quantities, the same shape as the items of an {@code OrderDraft}. Immutable. Quantities are above
 * zero; there are never borrowed gallons.
 */
public final class ScheduleItems {

    private final Map<String, Integer> sizeQuantities;
    private final String waterTypeId;
    private final Map<String, Integer> addonQuantities;

    private ScheduleItems(Map<String, Integer> sizes, String waterTypeId, Map<String, Integer> addons) {
        this.sizeQuantities = Collections.unmodifiableMap(new LinkedHashMap<>(sizes));
        this.waterTypeId = waterTypeId;
        this.addonQuantities = Collections.unmodifiableMap(new LinkedHashMap<>(addons));
        for (int quantity : sizeQuantities.values()) {
            requirePositive(quantity);
        }
        for (int quantity : addonQuantities.values()) {
            requirePositive(quantity);
        }
        if (isEmpty()) {
            throw new IllegalArgumentException("a schedule needs at least one item");
        }
        if (lineCount() > Cart.MAX_LINES) {
            throw new IllegalArgumentException("a schedule holds at most " + Cart.MAX_LINES + " products");
        }
        if (!sizeQuantities.isEmpty() && (waterTypeId == null || waterTypeId.isBlank())) {
            throw new IllegalArgumentException("containers need a water type");
        }
    }

    /**
     * Creates the items.
     *
     * @param sizeQuantities size id to quantity (each above zero), may be empty when add-ons are given
     * @param waterTypeId the water type of every container; required when there are containers
     * @param addonQuantities add-on id to quantity (each above zero), may be empty
     * @return the items
     * @throws IllegalArgumentException if nothing is chosen, a quantity is not positive, there are more
     *         than {@code Cart.MAX_LINES} products, or containers have no water type
     */
    @NonNull
    public static ScheduleItems of(@NonNull Map<String, Integer> sizeQuantities, @Nullable String waterTypeId,
            @NonNull Map<String, Integer> addonQuantities) {
        return new ScheduleItems(Objects.requireNonNull(sizeQuantities, "sizeQuantities"), waterTypeId,
                Objects.requireNonNull(addonQuantities, "addonQuantities"));
    }

    /**
     * Returns the containers per size.
     *
     * @return size id to quantity, unmodifiable, in insertion order
     */
    @NonNull
    public Map<String, Integer> getSizeQuantities() {
        return sizeQuantities;
    }

    /**
     * Returns the water type of every container.
     *
     * @return the type id, or null when there are no containers
     */
    @Nullable
    public String getWaterTypeId() {
        return waterTypeId;
    }

    /**
     * Returns the add-ons.
     *
     * @return add-on id to quantity, unmodifiable
     */
    @NonNull
    public Map<String, Integer> getAddonQuantities() {
        return addonQuantities;
    }

    /**
     * Tells whether nothing is chosen. Never true for a built instance.
     *
     * @return true when there are no containers and no add-ons
     */
    public boolean isEmpty() {
        return sizeQuantities.isEmpty() && addonQuantities.isEmpty();
    }

    /**
     * Returns how many different products there are.
     *
     * @return sizes plus add-ons
     */
    public int lineCount() {
        return sizeQuantities.size() + addonQuantities.size();
    }

    /**
     * Builds an {@link OrderDraft} with these items and no borrowed gallons.
     *
     * @param fulfilment how it is fulfilled, required
     * @param address the delivery address, required
     * @param slot the date and window, required
     * @param paymentMethod how it is paid, required
     * @return the draft
     */
    @NonNull
    public OrderDraft toOrderDraft(@NonNull Fulfilment fulfilment, @NonNull Address address,
            @NonNull SlotOption slot, @NonNull PaymentMethod paymentMethod) {
        OrderDraft draft = OrderDraft.empty().withWaterType(waterTypeId);
        for (Map.Entry<String, Integer> e : sizeQuantities.entrySet()) {
            draft = draft.withSizeQuantity(e.getKey(), e.getValue());
        }
        for (Map.Entry<String, Integer> e : addonQuantities.entrySet()) {
            draft = draft.withAddonQuantity(e.getKey(), e.getValue());
        }
        return draft.withFulfilment(fulfilment).withAddress(address).withSlot(slot)
                .withPaymentMethod(paymentMethod);
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantities must be above zero: " + quantity);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ScheduleItems)) {
            return false;
        }
        ScheduleItems other = (ScheduleItems) o;
        return sizeQuantities.equals(other.sizeQuantities) && Objects.equals(waterTypeId, other.waterTypeId)
                && addonQuantities.equals(other.addonQuantities);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sizeQuantities, waterTypeId, addonQuantities);
    }

    @Override
    public String toString() {
        return "ScheduleItems{sizes=" + sizeQuantities + ", type=" + waterTypeId + ", addons="
                + addonQuantities + '}';
    }
}
