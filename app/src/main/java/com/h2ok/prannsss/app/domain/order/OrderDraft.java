package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What a buyer has chosen so far in the three-step New order flow. Immutable: every {@code with...}
 * method returns a new draft, so the ViewModel can keep it in a {@code LiveData}.
 *
 * <p>Step 1 (What): a quantity per container size, one water type for all of them, and add-on
 * quantities. Step 2 (How): fulfilment, address, time slot and borrowed gallons. Step 3 (Pay): the
 * payment method. A new draft is empty, PICKUP, paid in CASH, borrowing nothing.
 *
 * <p>The draft is only data; {@link OrderDraftPricer} prices it and {@link OrderPlacementBuilder}
 * checks it and turns it into an order. A quantity of 0 removes the entry.
 */
public final class OrderDraft {

    private static final OrderDraft EMPTY = new OrderDraft(Collections.emptyMap(), null,
            Collections.emptyMap(), Fulfilment.PICKUP, null, null, 0, PaymentMethod.CASH);

    private final Map<String, Integer> sizeQuantities;
    private final String waterTypeId;
    private final Map<String, Integer> addonQuantities;
    private final Fulfilment fulfilment;
    private final Address address;
    private final SlotOption slot;
    private final int borrowedGallons;
    private final PaymentMethod paymentMethod;

    private OrderDraft(Map<String, Integer> sizeQuantities, String waterTypeId,
            Map<String, Integer> addonQuantities, Fulfilment fulfilment, Address address, SlotOption slot,
            int borrowedGallons, PaymentMethod paymentMethod) {
        this.sizeQuantities = Collections.unmodifiableMap(new LinkedHashMap<>(sizeQuantities));
        this.waterTypeId = waterTypeId;
        this.addonQuantities = Collections.unmodifiableMap(new LinkedHashMap<>(addonQuantities));
        this.fulfilment = Objects.requireNonNull(fulfilment, "fulfilment");
        this.address = address;
        this.slot = slot;
        this.borrowedGallons = borrowedGallons;
        this.paymentMethod = Objects.requireNonNull(paymentMethod, "paymentMethod");
    }

    /**
     * Returns the empty draft: nothing chosen, PICKUP, CASH, no borrowed gallons.
     *
     * @return the starting draft
     */
    @NonNull
    public static OrderDraft empty() {
        return EMPTY;
    }

    /**
     * Sets how many containers of a size, for the draft's water type.
     *
     * @param sizeId the container size id, required
     * @param quantity zero or more; zero removes the size
     * @return the new draft
     * @throws IllegalArgumentException if the quantity is negative
     */
    @NonNull
    public OrderDraft withSizeQuantity(@NonNull String sizeId, int quantity) {
        return new OrderDraft(updated(sizeQuantities, sizeId, quantity), waterTypeId, addonQuantities,
                fulfilment, address, slot, borrowedGallons, paymentMethod);
    }

    /**
     * Sets the water type used for every container size.
     *
     * @param typeId the water type id, or null to clear it
     * @return the new draft
     */
    @NonNull
    public OrderDraft withWaterType(@Nullable String typeId) {
        return new OrderDraft(sizeQuantities, typeId, addonQuantities, fulfilment, address, slot,
                borrowedGallons, paymentMethod);
    }

    /**
     * Sets how many of an add-on (a new container, a cap...).
     *
     * @param addonId the add-on product id, required
     * @param quantity zero or more; zero removes the add-on
     * @return the new draft
     * @throws IllegalArgumentException if the quantity is negative
     */
    @NonNull
    public OrderDraft withAddonQuantity(@NonNull String addonId, int quantity) {
        return new OrderDraft(sizeQuantities, waterTypeId, updated(addonQuantities, addonId, quantity),
                fulfilment, address, slot, borrowedGallons, paymentMethod);
    }

    /**
     * Sets how the order is fulfilled. The address and slot are kept, so switching back and forth
     * does not lose them; they are ignored for PICKUP (address) or optional (slot).
     *
     * @param value the fulfilment, required
     * @return the new draft
     */
    @NonNull
    public OrderDraft withFulfilment(@NonNull Fulfilment value) {
        return new OrderDraft(sizeQuantities, waterTypeId, addonQuantities, value, address, slot,
                borrowedGallons, paymentMethod);
    }

    /**
     * Sets the delivery address.
     *
     * @param value the address, or null to clear it
     * @return the new draft
     */
    @NonNull
    public OrderDraft withAddress(@Nullable Address value) {
        return new OrderDraft(sizeQuantities, waterTypeId, addonQuantities, fulfilment, value, slot,
                borrowedGallons, paymentMethod);
    }

    /**
     * Sets the time slot.
     *
     * @param value the date and window, or null to clear it
     * @return the new draft
     */
    @NonNull
    public OrderDraft withSlot(@Nullable SlotOption value) {
        return new OrderDraft(sizeQuantities, waterTypeId, addonQuantities, fulfilment, address, value,
                borrowedGallons, paymentMethod);
    }

    /**
     * Sets how many station gallons the buyer borrows (each adds the deposit). The upper limit, the
     * number of 5-gallon containers, is checked by {@link OrderDraftPricer}.
     *
     * @param value zero or more
     * @return the new draft
     * @throws IllegalArgumentException if negative
     */
    @NonNull
    public OrderDraft withBorrowedGallons(int value) {
        if (value < 0) {
            throw new IllegalArgumentException("borrowedGallons must be >= 0: " + value);
        }
        return new OrderDraft(sizeQuantities, waterTypeId, addonQuantities, fulfilment, address, slot,
                value, paymentMethod);
    }

    /**
     * Sets how the buyer pays.
     *
     * @param value the method, required
     * @return the new draft
     */
    @NonNull
    public OrderDraft withPaymentMethod(@NonNull PaymentMethod value) {
        return new OrderDraft(sizeQuantities, waterTypeId, addonQuantities, fulfilment, address, slot,
                borrowedGallons, Objects.requireNonNull(value, "paymentMethod"));
    }

    /**
     * Returns the containers chosen per size.
     *
     * @return size id to quantity (all above zero), in the order they were first set, unmodifiable
     */
    @NonNull
    public Map<String, Integer> getSizeQuantities() {
        return sizeQuantities;
    }

    /**
     * Returns the quantity of one size.
     *
     * @param sizeId the size id, required
     * @return the quantity, 0 when not chosen
     */
    public int getSizeQuantity(@NonNull String sizeId) {
        return sizeQuantities.getOrDefault(Objects.requireNonNull(sizeId, "sizeId"), 0);
    }

    /**
     * Returns the water type used for every container.
     *
     * @return the type id, or null when none is chosen yet
     */
    @Nullable
    public String getWaterTypeId() {
        return waterTypeId;
    }

    /**
     * Returns the add-ons chosen.
     *
     * @return add-on id to quantity (all above zero), unmodifiable
     */
    @NonNull
    public Map<String, Integer> getAddonQuantities() {
        return addonQuantities;
    }

    /**
     * Returns the quantity of one add-on.
     *
     * @param addonId the add-on id, required
     * @return the quantity, 0 when not chosen
     */
    public int getAddonQuantity(@NonNull String addonId) {
        return addonQuantities.getOrDefault(Objects.requireNonNull(addonId, "addonId"), 0);
    }

    /**
     * Returns how the order is fulfilled.
     *
     * @return the fulfilment
     */
    @NonNull
    public Fulfilment getFulfilment() {
        return fulfilment;
    }

    /**
     * Returns the chosen delivery address.
     *
     * @return the address, or null
     */
    @Nullable
    public Address getAddress() {
        return address;
    }

    /**
     * Returns the chosen time slot.
     *
     * @return the slot, or null
     */
    @Nullable
    public SlotOption getSlot() {
        return slot;
    }

    /**
     * Returns the borrowed station gallons.
     *
     * @return zero or more
     */
    public int getBorrowedGallons() {
        return borrowedGallons;
    }

    /**
     * Returns the payment method.
     *
     * @return the method
     */
    @NonNull
    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    /**
     * Tells whether nothing is in the order yet (no containers and no add-ons).
     *
     * @return true when empty
     */
    public boolean isEmpty() {
        return sizeQuantities.isEmpty() && addonQuantities.isEmpty();
    }

    /**
     * Returns the number of containers chosen across all sizes.
     *
     * @return the container count
     */
    public int containerCount() {
        int sum = 0;
        for (int quantity : sizeQuantities.values()) {
            sum = Math.addExact(sum, quantity);
        }
        return sum;
    }

    /**
     * Returns how many different products the order holds: sizes plus add-ons. An order may hold at
     * most {@code Cart.MAX_LINES}.
     *
     * @return the line count
     */
    public int lineCount() {
        return sizeQuantities.size() + addonQuantities.size();
    }

    /**
     * Turns the draft into cart lines for {@code PriceCalculator}: one refill line per size (with
     * the draft's water type), then one add-on line each.
     *
     * @return the lines, empty for an empty draft
     * @throws OrderDraftException with MISSING_WATER_TYPE if containers are chosen without a water type
     */
    @NonNull
    public List<CartLine> toCartLines() {
        List<CartLine> lines = new ArrayList<>();
        if (!sizeQuantities.isEmpty()) {
            if (waterTypeId == null) {
                throw new OrderDraftException(OrderDraftException.Reason.MISSING_WATER_TYPE,
                        "Choose a water type");
            }
            for (Map.Entry<String, Integer> e : sizeQuantities.entrySet()) {
                lines.add(CartLine.refill(e.getKey(), waterTypeId, e.getValue()));
            }
        }
        for (Map.Entry<String, Integer> e : addonQuantities.entrySet()) {
            lines.add(CartLine.addon(e.getKey(), e.getValue()));
        }
        return List.copyOf(lines);
    }

    private static Map<String, Integer> updated(Map<String, Integer> source, String id, int quantity) {
        Objects.requireNonNull(id, "id");
        if (quantity < 0) {
            throw new IllegalArgumentException("quantity must be >= 0: " + quantity);
        }
        Map<String, Integer> copy = new LinkedHashMap<>(source);
        if (quantity == 0) {
            copy.remove(id);
        } else {
            copy.put(id, quantity);
        }
        return copy;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderDraft)) {
            return false;
        }
        OrderDraft other = (OrderDraft) o;
        return borrowedGallons == other.borrowedGallons && sizeQuantities.equals(other.sizeQuantities)
                && Objects.equals(waterTypeId, other.waterTypeId)
                && addonQuantities.equals(other.addonQuantities) && fulfilment == other.fulfilment
                && Objects.equals(address, other.address) && Objects.equals(slot, other.slot)
                && paymentMethod == other.paymentMethod;
    }

    @Override
    public int hashCode() {
        return Objects.hash(sizeQuantities, waterTypeId, addonQuantities, fulfilment, address, slot,
                borrowedGallons, paymentMethod);
    }

    @Override
    public String toString() {
        return "OrderDraft{sizes=" + sizeQuantities + ", type=" + waterTypeId + ", addons=" + addonQuantities
                + ", " + fulfilment + ", slot=" + slot + ", borrowed=" + borrowedGallons + ", "
                + paymentMethod + '}';
    }
}
