package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.Cart;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.OrderDraft;
import com.h2ok.prannsss.app.domain.order.SlotOption;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * What a buyer has chosen so far in the schedule editor. Immutable: every {@code with...} method
 * returns a new draft, so the ViewModel can keep it in a {@code LiveData}. A new draft is empty,
 * DELIVERY, weekly, paid in CASH, with no days, address, window or start date.
 *
 * <p>{@link #validate} lists what is still wrong; {@link #toSchedule} builds the {@link Schedule}.
 * To edit a saved schedule start from {@link #fromSchedule}: saving keeps its id, on/off switch,
 * skip date and creation time, and a start date in the past is accepted (it was valid when saved).
 * A quantity of 0 removes the entry.
 */
public final class ScheduleDraft {

    private static final ScheduleDraft EMPTY = new ScheduleDraft(null, Collections.emptyMap(), null,
            Collections.emptyMap(), Fulfilment.DELIVERY, null, null, EnumSet.noneOf(DayOfWeek.class), 1, null,
            PaymentMethod.CASH);

    private final Schedule base;
    private final Map<String, Integer> sizeQuantities;
    private final String waterTypeId;
    private final Map<String, Integer> addonQuantities;
    private final Fulfilment fulfilment;
    private final Address address;
    private final DeliverySlot slot;
    private final Set<DayOfWeek> daysOfWeek;
    private final int intervalWeeks;
    private final LocalDate startDate;
    private final PaymentMethod paymentMethod;

    private ScheduleDraft(Schedule base, Map<String, Integer> sizeQuantities, String waterTypeId,
            Map<String, Integer> addonQuantities, Fulfilment fulfilment, Address address, DeliverySlot slot,
            Set<DayOfWeek> daysOfWeek, int intervalWeeks, LocalDate startDate, PaymentMethod paymentMethod) {
        this.base = base;
        this.sizeQuantities = Collections.unmodifiableMap(new LinkedHashMap<>(sizeQuantities));
        this.waterTypeId = waterTypeId;
        this.addonQuantities = Collections.unmodifiableMap(new LinkedHashMap<>(addonQuantities));
        this.fulfilment = Objects.requireNonNull(fulfilment, "fulfilment");
        this.address = address;
        this.slot = slot;
        this.daysOfWeek = Collections.unmodifiableSet(daysOfWeek.isEmpty() ? EnumSet.noneOf(DayOfWeek.class)
                : EnumSet.copyOf(daysOfWeek));
        this.intervalWeeks = intervalWeeks;
        this.startDate = startDate;
        this.paymentMethod = Objects.requireNonNull(paymentMethod, "paymentMethod");
    }

    /**
     * Returns the empty draft for a new schedule.
     *
     * @return the starting draft
     */
    @NonNull
    public static ScheduleDraft empty() {
        return EMPTY;
    }

    /**
     * Starts editing a saved schedule.
     *
     * @param schedule the schedule, required
     * @return a draft holding all its values
     */
    @NonNull
    public static ScheduleDraft fromSchedule(@NonNull Schedule schedule) {
        Objects.requireNonNull(schedule, "schedule");
        ScheduleItems items = schedule.getItems();
        return new ScheduleDraft(schedule, items.getSizeQuantities(), items.getWaterTypeId(),
                items.getAddonQuantities(), schedule.getFulfilment(), schedule.getAddress(), schedule.getSlot(),
                schedule.getDaysOfWeek(), schedule.getIntervalWeeks(), schedule.getStartDate(),
                schedule.getPaymentMethod());
    }

    /**
     * Sets how many containers of a size, for the draft's water type.
     *
     * @param sizeId the container size id, required
     * @param quantity zero or more; zero removes the size
     * @return the new draft
     * @throws IllegalArgumentException if negative
     */
    @NonNull
    public ScheduleDraft withSizeQuantity(@NonNull String sizeId, int quantity) {
        return copy(updated(sizeQuantities, sizeId, quantity), waterTypeId, addonQuantities, fulfilment, address,
                slot, daysOfWeek, intervalWeeks, startDate, paymentMethod);
    }

    /**
     * Sets the water type used for every container size.
     *
     * @param typeId the type id, or null to clear it
     * @return the new draft
     */
    @NonNull
    public ScheduleDraft withWaterType(@Nullable String typeId) {
        return copy(sizeQuantities, typeId, addonQuantities, fulfilment, address, slot, daysOfWeek,
                intervalWeeks, startDate, paymentMethod);
    }

    /**
     * Sets how many of an add-on.
     *
     * @param addonId the add-on id, required
     * @param quantity zero or more; zero removes the add-on
     * @return the new draft
     * @throws IllegalArgumentException if negative
     */
    @NonNull
    public ScheduleDraft withAddonQuantity(@NonNull String addonId, int quantity) {
        return copy(sizeQuantities, waterTypeId, updated(addonQuantities, addonId, quantity), fulfilment, address,
                slot, daysOfWeek, intervalWeeks, startDate, paymentMethod);
    }

    /**
     * Sets the fulfilment. PICKUP can be set (so the editor can show the error) but is rejected by
     * {@link #validate}.
     *
     * @param value the fulfilment, required
     * @return the new draft
     */
    @NonNull
    public ScheduleDraft withFulfilment(@NonNull Fulfilment value) {
        return copy(sizeQuantities, waterTypeId, addonQuantities, value, address, slot, daysOfWeek,
                intervalWeeks, startDate, paymentMethod);
    }

    /**
     * Sets the address.
     *
     * @param value the address, or null to clear it
     * @return the new draft
     */
    @NonNull
    public ScheduleDraft withAddress(@Nullable Address value) {
        return copy(sizeQuantities, waterTypeId, addonQuantities, fulfilment, value, slot, daysOfWeek,
                intervalWeeks, startDate, paymentMethod);
    }

    /**
     * Sets the daily time window.
     *
     * @param value the window, or null to clear it
     * @return the new draft
     */
    @NonNull
    public ScheduleDraft withSlot(@Nullable DeliverySlot value) {
        return copy(sizeQuantities, waterTypeId, addonQuantities, fulfilment, address, value, daysOfWeek,
                intervalWeeks, startDate, paymentMethod);
    }

    /**
     * Sets the weekdays.
     *
     * @param value the days, may be empty, required
     * @return the new draft
     */
    @NonNull
    public ScheduleDraft withDaysOfWeek(@NonNull Set<DayOfWeek> value) {
        return copy(sizeQuantities, waterTypeId, addonQuantities, fulfilment, address, slot,
                Objects.requireNonNull(value, "value"), intervalWeeks, startDate, paymentMethod);
    }

    /**
     * Turns one weekday on or off (a chip tap).
     *
     * @param day the weekday, required
     * @param selected true to include it
     * @return the new draft
     */
    @NonNull
    public ScheduleDraft withDay(@NonNull DayOfWeek day, boolean selected) {
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        days.addAll(daysOfWeek);
        if (selected) {
            days.add(Objects.requireNonNull(day, "day"));
        } else {
            days.remove(day);
        }
        return withDaysOfWeek(days);
    }

    /**
     * Sets weekly or every other week.
     *
     * @param value 1 or 2
     * @return the new draft
     * @throws IllegalArgumentException if not 1 or 2
     */
    @NonNull
    public ScheduleDraft withIntervalWeeks(int value) {
        if (value < 1 || value > Schedule.MAX_INTERVAL_WEEKS) {
            throw new IllegalArgumentException("intervalWeeks must be 1 or 2: " + value);
        }
        return copy(sizeQuantities, waterTypeId, addonQuantities, fulfilment, address, slot, daysOfWeek, value,
                startDate, paymentMethod);
    }

    /**
     * Sets the start date.
     *
     * @param value the date, or null to clear it
     * @return the new draft
     */
    @NonNull
    public ScheduleDraft withStartDate(@Nullable LocalDate value) {
        return copy(sizeQuantities, waterTypeId, addonQuantities, fulfilment, address, slot, daysOfWeek,
                intervalWeeks, value, paymentMethod);
    }

    /**
     * Sets how each order is paid.
     *
     * @param value CASH, UTANG, GCASH or MAYA, required
     * @return the new draft
     */
    @NonNull
    public ScheduleDraft withPaymentMethod(@NonNull PaymentMethod value) {
        return copy(sizeQuantities, waterTypeId, addonQuantities, fulfilment, address, slot, daysOfWeek,
                intervalWeeks, startDate, Objects.requireNonNull(value, "value"));
    }

    /**
     * Lists everything still wrong, in screen order: items, fulfilment, address, window, days, start date.
     *
     * @param catalog today's catalog (what is offered), required
     * @param settings the station settings (its daily slots), required
     * @param today today's date at the station, required; a new schedule may not start before it
     * @return the errors; empty when the draft can be saved
     */
    @NonNull
    public List<ScheduleDraftError> validate(@NonNull Catalog catalog, @NonNull StationSettings settings,
            @NonNull LocalDate today) {
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(today, "today");
        List<ScheduleDraftError> errors = new ArrayList<>();
        if (sizeQuantities.isEmpty() && addonQuantities.isEmpty()) {
            errors.add(ScheduleDraftError.NO_ITEMS);
        } else {
            if (sizeQuantities.size() + addonQuantities.size() > Cart.MAX_LINES) {
                errors.add(ScheduleDraftError.TOO_MANY_LINES);
            }
            if (!sizeQuantities.isEmpty() && (waterTypeId == null || waterTypeId.isBlank())) {
                errors.add(ScheduleDraftError.MISSING_WATER_TYPE);
            } else if (!allOffered(catalog)) {
                errors.add(ScheduleDraftError.ITEM_NOT_OFFERED);
            }
        }
        if (fulfilment == Fulfilment.PICKUP) {
            errors.add(ScheduleDraftError.PICKUP_NOT_ALLOWED);
        }
        if (address == null) {
            errors.add(ScheduleDraftError.MISSING_ADDRESS);
        }
        if (slot == null) {
            errors.add(ScheduleDraftError.MISSING_SLOT);
        } else if (!settings.getSlots().contains(slot)) {
            errors.add(ScheduleDraftError.SLOT_NOT_OFFERED);
        }
        if (daysOfWeek.isEmpty()) {
            errors.add(ScheduleDraftError.NO_DAYS);
        }
        if (startDate == null) {
            errors.add(ScheduleDraftError.MISSING_START_DATE);
        } else if (base == null && startDate.isBefore(today)) {
            errors.add(ScheduleDraftError.START_IN_PAST);
        }
        return List.copyOf(errors);
    }

    /**
     * Builds the schedule. A new draft gets id {@link Schedule#NEW_ID}, is active, has no skip date
     * and is created now; an edited one keeps the saved schedule's id, on/off switch, skip date and
     * creation time. The buyer fields of an edited schedule are kept too.
     *
     * @param buyerUid the buyer's uid, required
     * @param customerId the buyer's customer id, required
     * @param customerName the customer's name, required
     * @param now the time of the change, required
     * @param catalog today's catalog, required
     * @param settings the station settings, required
     * @param today today's date at the station, required
     * @return the schedule
     * @throws ScheduleDraftException if {@link #validate} finds anything wrong
     */
    @NonNull
    public Schedule toSchedule(@NonNull String buyerUid, @NonNull String customerId, @NonNull String customerName,
            @NonNull Instant now, @NonNull Catalog catalog, @NonNull StationSettings settings,
            @NonNull LocalDate today) {
        List<ScheduleDraftError> errors = validate(catalog, settings, today);
        if (!errors.isEmpty()) {
            throw new ScheduleDraftException(errors);
        }
        Objects.requireNonNull(now, "now");
        Schedule.Builder builder = base == null
                ? Schedule.builder().buyerUid(buyerUid).customer(customerId, customerName).createdAt(now)
                : base.toBuilder();
        return builder.items(ScheduleItems.of(sizeQuantities, waterTypeId, addonQuantities))
                .fulfilment(fulfilment).address(address).slot(slot).daysOfWeek(daysOfWeek)
                .intervalWeeks(intervalWeeks).startDate(startDate).paymentMethod(paymentMethod)
                .updatedAt(now).build();
    }

    /**
     * Turns the draft into an {@link OrderDraft} for one sample date, so the editor can show a
     * running total with {@code OrderDraftPricer.quote}. Missing parts stay missing.
     *
     * @param date the date to book the window on, required
     * @return the order draft (no borrowed gallons)
     */
    @NonNull
    public OrderDraft toOrderDraft(@NonNull LocalDate date) {
        OrderDraft draft = OrderDraft.empty().withWaterType(waterTypeId);
        for (Map.Entry<String, Integer> e : sizeQuantities.entrySet()) {
            draft = draft.withSizeQuantity(e.getKey(), e.getValue());
        }
        for (Map.Entry<String, Integer> e : addonQuantities.entrySet()) {
            draft = draft.withAddonQuantity(e.getKey(), e.getValue());
        }
        return draft.withFulfilment(fulfilment).withAddress(address)
                .withSlot(slot == null ? null : SlotOption.of(date, slot)).withPaymentMethod(paymentMethod);
    }

    /**
     * Tells whether this draft edits a saved schedule.
     *
     * @return true when started with {@link #fromSchedule}
     */
    public boolean isEditing() {
        return base != null;
    }

    /**
     * Returns the containers per size.
     *
     * @return size id to quantity, unmodifiable
     */
    @NonNull
    public Map<String, Integer> getSizeQuantities() {
        return sizeQuantities;
    }

    /**
     * Returns the water type.
     *
     * @return the id, or null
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
     * Returns the fulfilment.
     *
     * @return the fulfilment
     */
    @NonNull
    public Fulfilment getFulfilment() {
        return fulfilment;
    }

    /**
     * Returns the address.
     *
     * @return the address, or null
     */
    @Nullable
    public Address getAddress() {
        return address;
    }

    /**
     * Returns the daily window.
     *
     * @return the slot, or null
     */
    @Nullable
    public DeliverySlot getSlot() {
        return slot;
    }

    /**
     * Returns the chosen weekdays.
     *
     * @return the days, unmodifiable
     */
    @NonNull
    public Set<DayOfWeek> getDaysOfWeek() {
        return daysOfWeek;
    }

    /**
     * Returns the interval.
     *
     * @return 1 or 2
     */
    public int getIntervalWeeks() {
        return intervalWeeks;
    }

    /**
     * Returns the start date.
     *
     * @return the date, or null
     */
    @Nullable
    public LocalDate getStartDate() {
        return startDate;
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

    private boolean allOffered(Catalog catalog) {
        for (String sizeId : sizeQuantities.keySet()) {
            if (waterTypeId == null || !catalog.isOffered(sizeId, waterTypeId)) {
                return false;
            }
        }
        for (String addonId : addonQuantities.keySet()) {
            if (!catalog.findAddon(addonId).map(a -> a.isActive()).orElse(false)) {
                return false;
            }
        }
        return true;
    }

    private ScheduleDraft copy(Map<String, Integer> sizes, String typeId, Map<String, Integer> addons,
            Fulfilment newFulfilment, Address newAddress, DeliverySlot newSlot, Set<DayOfWeek> days, int interval,
            LocalDate start, PaymentMethod method) {
        return new ScheduleDraft(base, sizes, typeId, addons, newFulfilment, newAddress, newSlot, days, interval,
                start, method);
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
        if (!(o instanceof ScheduleDraft)) {
            return false;
        }
        ScheduleDraft other = (ScheduleDraft) o;
        return intervalWeeks == other.intervalWeeks && Objects.equals(base, other.base)
                && sizeQuantities.equals(other.sizeQuantities) && Objects.equals(waterTypeId, other.waterTypeId)
                && addonQuantities.equals(other.addonQuantities) && fulfilment == other.fulfilment
                && Objects.equals(address, other.address) && Objects.equals(slot, other.slot)
                && daysOfWeek.equals(other.daysOfWeek) && Objects.equals(startDate, other.startDate)
                && paymentMethod == other.paymentMethod;
    }

    @Override
    public int hashCode() {
        return Objects.hash(base, sizeQuantities, waterTypeId, addonQuantities, fulfilment, address, slot,
                daysOfWeek, intervalWeeks, startDate, paymentMethod);
    }

    @Override
    public String toString() {
        return "ScheduleDraft{sizes=" + sizeQuantities + ", type=" + waterTypeId + ", addons=" + addonQuantities
                + ", " + fulfilment + ", " + slot + ", " + daysOfWeek + " every " + intervalWeeks + "w from "
                + startDate + ", " + paymentMethod + '}';
    }
}
