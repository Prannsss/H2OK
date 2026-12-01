package com.h2ok.prannsss.app.ui.buyer.order;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.domain.PriceBreakdown;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.order.OrderDraft;
import com.h2ok.prannsss.app.domain.order.ReorderResult;
import com.h2ok.prannsss.app.domain.order.SlotOption;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** Everything the new-order screen draws, as one immutable snapshot built by {@link NewOrderViewModel}. */
public final class NewOrderState {

    /** Whether the data the screen needs has arrived. */
    public enum Status {
        /** The catalog, station or profile is still loading. */
        LOADING,
        /** The order can be edited. */
        READY,
        /** The catalog, station or profile could not be loaded. */
        ERROR
    }

    private final Status status;
    private final AppError error;
    private final OrderStep step;
    private final OrderDraft draft;
    private final boolean online;
    private final boolean placing;
    private final List<OrderSizeRow> sizes;
    private final List<OrderTypeOption> waterTypes;
    private final List<OrderAddonRow> addons;
    private final PriceBreakdown quote;
    private final DraftIssue issue;
    private final Fees fees;
    private final List<Address> addresses;
    private final Address address;
    private final List<LocalDate> dates;
    private final LocalDate today;
    private final LocalDate selectedDate;
    private final List<SlotOption> slots;
    private final SlotOption slot;
    private final int maxBorrow;
    private final List<OrderPayOption> payOptions;
    private final boolean canNext;
    private final boolean canPlace;
    private final List<ReorderResult.DroppedItem> dropped;

    private NewOrderState(Builder b) {
        this.status = Objects.requireNonNull(b.status, "status");
        this.error = b.error;
        this.step = Objects.requireNonNull(b.step, "step");
        this.draft = Objects.requireNonNull(b.draft, "draft");
        this.online = b.online;
        this.placing = b.placing;
        this.sizes = List.copyOf(b.sizes);
        this.waterTypes = List.copyOf(b.waterTypes);
        this.addons = List.copyOf(b.addons);
        this.quote = b.quote;
        this.issue = b.issue;
        this.fees = Objects.requireNonNull(b.fees, "fees");
        this.addresses = List.copyOf(b.addresses);
        this.address = b.address;
        this.dates = List.copyOf(b.dates);
        this.today = Objects.requireNonNull(b.today, "today");
        this.selectedDate = b.selectedDate;
        this.slots = List.copyOf(b.slots);
        this.slot = b.slot;
        this.maxBorrow = b.maxBorrow;
        this.payOptions = List.copyOf(b.payOptions);
        this.canNext = b.canNext;
        this.canPlace = b.canPlace;
        this.dropped = List.copyOf(b.dropped);
    }

    /** Returns the loading status. */
    @NonNull
    public Status getStatus() {
        return status;
    }

    /** Returns why loading failed, or null. */
    @Nullable
    public AppError getError() {
        return error;
    }

    /** Returns the step on show. */
    @NonNull
    public OrderStep getStep() {
        return step;
    }

    /** Returns the order being built. */
    @NonNull
    public OrderDraft getDraft() {
        return draft;
    }

    /** Returns true while the device is online; ordering needs a connection. */
    public boolean isOnline() {
        return online;
    }

    /** Returns true while the order is being sent. */
    public boolean isPlacing() {
        return placing;
    }

    /** Returns the container sizes that can be ordered, in catalog order. */
    @NonNull
    public List<OrderSizeRow> getSizes() {
        return sizes;
    }

    /** Returns the water types of the single-select group. */
    @NonNull
    public List<OrderTypeOption> getWaterTypes() {
        return waterTypes;
    }

    /** Returns the add-ons. */
    @NonNull
    public List<OrderAddonRow> getAddons() {
        return addons;
    }

    /** Returns the price of the current draft, or null when it is empty or cannot be priced. */
    @Nullable
    public PriceBreakdown getQuote() {
        return quote;
    }

    /** Returns why the items cannot be priced, or null. */
    @Nullable
    public DraftIssue getIssue() {
        return issue;
    }

    /** Returns the station's fees, for the per-container labels of step 2. */
    @NonNull
    public Fees getFees() {
        return fees;
    }

    /** Returns the buyer's saved addresses, default first. */
    @NonNull
    public List<Address> getAddresses() {
        return addresses;
    }

    /** Returns the chosen delivery address, or null. */
    @Nullable
    public Address getAddress() {
        return address;
    }

    /** Returns the dates that have at least one slot left. */
    @NonNull
    public List<LocalDate> getDates() {
        return dates;
    }

    /** Returns today in the station's time zone. */
    @NonNull
    public LocalDate getToday() {
        return today;
    }

    /** Returns the date whose slots are shown, or null when no date has slots. */
    @Nullable
    public LocalDate getSelectedDate() {
        return selectedDate;
    }

    /** Returns the slots left on the selected date. */
    @NonNull
    public List<SlotOption> getSlots() {
        return slots;
    }

    /** Returns the chosen slot, or null. */
    @Nullable
    public SlotOption getSlot() {
        return slot;
    }

    /** Returns how many station gallons the buyer may borrow with these items. */
    public int getMaxBorrow() {
        return maxBorrow;
    }

    /** Returns the payment methods to show. */
    @NonNull
    public List<OrderPayOption> getPayOptions() {
        return payOptions;
    }

    /** Returns true when the Next button works for the current step. */
    public boolean canNext() {
        return canNext;
    }

    /** Returns true when the order can be placed now (step 3 only). */
    public boolean canPlace() {
        return canPlace;
    }

    /** Returns the items a reorder had to leave out. */
    @NonNull
    public List<ReorderResult.DroppedItem> getDropped() {
        return dropped;
    }

    /** Returns true when today has no slot left although other days have or have not. */
    public boolean isTodayWithoutSlots() {
        return !dates.contains(today);
    }

    /** Returns the chosen payment method. */
    @NonNull
    public PaymentMethod getPaymentMethod() {
        return draft.getPaymentMethod();
    }

    private Object[] key() {
        return new Object[] {status, error, step, draft, online, placing, sizes, waterTypes, addons, quote,
                issue, fees, addresses, address, dates, today, selectedDate, slots, slot, maxBorrow,
                payOptions, canNext, canPlace, dropped};
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof NewOrderState && Arrays.equals(key(), ((NewOrderState) o).key());
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(key());
    }

    @NonNull
    @Override
    public String toString() {
        return "NewOrderState{" + status + ", " + step + ", " + draft + ", canNext=" + canNext + '}';
    }

    /** Collects the fields of a {@link NewOrderState}. */
    static final class Builder {
        private Status status = Status.LOADING;
        private AppError error;
        private OrderStep step = OrderStep.WHAT;
        private OrderDraft draft = OrderDraft.empty();
        private boolean online = true;
        private boolean placing;
        private List<OrderSizeRow> sizes = List.of();
        private List<OrderTypeOption> waterTypes = List.of();
        private List<OrderAddonRow> addons = List.of();
        private PriceBreakdown quote;
        private DraftIssue issue;
        private Fees fees = Fees.of(0L, 0L, 0L);
        private List<Address> addresses = List.of();
        private Address address;
        private List<LocalDate> dates = List.of();
        private LocalDate today = LocalDate.of(1970, 1, 1);
        private LocalDate selectedDate;
        private List<SlotOption> slots = List.of();
        private SlotOption slot;
        private int maxBorrow;
        private List<OrderPayOption> payOptions = List.of();
        private boolean canNext;
        private boolean canPlace;
        private List<ReorderResult.DroppedItem> dropped = List.of();

        Builder status(Status value) {
            this.status = value;
            return this;
        }

        Builder error(@Nullable AppError value) {
            this.error = value;
            return this;
        }

        Builder step(OrderStep value) {
            this.step = value;
            return this;
        }

        Builder draft(OrderDraft value) {
            this.draft = value;
            return this;
        }

        Builder online(boolean value) {
            this.online = value;
            return this;
        }

        Builder placing(boolean value) {
            this.placing = value;
            return this;
        }

        Builder items(List<OrderSizeRow> sizeRows, List<OrderTypeOption> typeOptions,
                List<OrderAddonRow> addonRows) {
            this.sizes = sizeRows;
            this.waterTypes = typeOptions;
            this.addons = addonRows;
            return this;
        }

        Builder quote(@Nullable PriceBreakdown value, @Nullable DraftIssue draftIssue) {
            this.quote = value;
            this.issue = draftIssue;
            return this;
        }

        Builder fees(Fees value) {
            this.fees = value;
            return this;
        }

        Builder addresses(List<Address> list, @Nullable Address chosen) {
            this.addresses = list;
            this.address = chosen;
            return this;
        }

        Builder slots(LocalDate todayDate, List<LocalDate> withSlots, @Nullable LocalDate chosenDate,
                List<SlotOption> options, @Nullable SlotOption chosen) {
            this.today = todayDate;
            this.dates = withSlots;
            this.selectedDate = chosenDate;
            this.slots = options;
            this.slot = chosen;
            return this;
        }

        Builder maxBorrow(int value) {
            this.maxBorrow = value;
            return this;
        }

        Builder payOptions(List<OrderPayOption> value) {
            this.payOptions = value;
            return this;
        }

        Builder actions(boolean next, boolean place) {
            this.canNext = next;
            this.canPlace = place;
            return this;
        }

        Builder dropped(List<ReorderResult.DroppedItem> value) {
            this.dropped = value;
            return this;
        }

        NewOrderState build() {
            return new NewOrderState(this);
        }
    }
}
