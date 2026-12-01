package com.h2ok.prannsss.app.ui.buyer.schedules;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.schedule.ScheduleDraft;
import com.h2ok.prannsss.app.domain.schedule.ScheduleDraftError;
import com.h2ok.prannsss.app.ui.buyer.order.DraftIssue;
import com.h2ok.prannsss.app.ui.buyer.order.OrderAddonRow;
import com.h2ok.prannsss.app.ui.buyer.order.OrderSizeRow;
import com.h2ok.prannsss.app.ui.buyer.order.OrderTypeOption;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** Everything the schedule editor draws, as one immutable snapshot built by its view model. */
public final class ScheduleEditorState {

    /** Whether the data the screen needs has arrived. */
    public enum Status {
        /** The catalog, station, profile or schedule is still loading. */
        LOADING,
        /** The schedule can be edited. */
        READY,
        /** Something could not be loaded. */
        ERROR
    }

    private final Status status;
    private final AppError error;
    private final boolean editing;
    private final ScheduleDraft draft;
    private final LocalDate today;
    private final List<OrderSizeRow> sizes;
    private final List<OrderTypeOption> waterTypes;
    private final List<OrderAddonRow> addons;
    private final DraftIssue issue;
    private final Fees fees;
    private final List<Address> addresses;
    private final List<DeliverySlot> slots;
    private final List<SchedulePayOption> payOptions;
    private final Long previewCentavos;
    private final List<ScheduleDraftError> errors;
    private final boolean showErrors;
    private final boolean saving;

    private ScheduleEditorState(Builder b) {
        this.status = Objects.requireNonNull(b.status, "status");
        this.error = b.error;
        this.editing = b.editing;
        this.draft = Objects.requireNonNull(b.draft, "draft");
        this.today = Objects.requireNonNull(b.today, "today");
        this.sizes = List.copyOf(b.sizes);
        this.waterTypes = List.copyOf(b.waterTypes);
        this.addons = List.copyOf(b.addons);
        this.issue = b.issue;
        this.fees = Objects.requireNonNull(b.fees, "fees");
        this.addresses = List.copyOf(b.addresses);
        this.slots = List.copyOf(b.slots);
        this.payOptions = List.copyOf(b.payOptions);
        this.previewCentavos = b.previewCentavos;
        this.errors = List.copyOf(b.errors);
        this.showErrors = b.showErrors;
        this.saving = b.saving;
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

    /** Returns true when an existing schedule is being edited. */
    public boolean isEditing() {
        return editing;
    }

    /** Returns the schedule being built. */
    @NonNull
    public ScheduleDraft getDraft() {
        return draft;
    }

    /** Returns today in the station's time zone. */
    @NonNull
    public LocalDate getToday() {
        return today;
    }

    /** Returns the container sizes that can be chosen. */
    @NonNull
    public List<OrderSizeRow> getSizes() {
        return sizes;
    }

    /** Returns the water type choices. */
    @NonNull
    public List<OrderTypeOption> getWaterTypes() {
        return waterTypes;
    }

    /** Returns the add-on rows. */
    @NonNull
    public List<OrderAddonRow> getAddons() {
        return addons;
    }

    /** Returns why the items cannot be used, or null. */
    @Nullable
    public DraftIssue getIssue() {
        return issue;
    }

    /** Returns the station's fees, for the per-container labels. */
    @NonNull
    public Fees getFees() {
        return fees;
    }

    /** Returns the addresses to choose from, default first; includes the chosen one. */
    @NonNull
    public List<Address> getAddresses() {
        return addresses;
    }

    /** Returns the station's time windows. */
    @NonNull
    public List<DeliverySlot> getSlots() {
        return slots;
    }

    /** Returns the payment choices. */
    @NonNull
    public List<SchedulePayOption> getPayOptions() {
        return payOptions;
    }

    /** Returns the price of one delivery at today's prices, or null when it cannot be priced. */
    @Nullable
    public Long getPreviewCentavos() {
        return previewCentavos;
    }

    /** Returns everything that is wrong with the draft. */
    @NonNull
    public List<ScheduleDraftError> getErrors() {
        return errors;
    }

    /** Returns true once the buyer tried to save, so the problems are shown. */
    public boolean isShowErrors() {
        return showErrors;
    }

    /** Returns true while the schedule is being saved. */
    public boolean isSaving() {
        return saving;
    }

    /**
     * Tells whether an error is to be shown now: the problems of the items always, the rest once
     * the buyer tried to save.
     *
     * @param candidate the error
     * @return true when the screen should show its message
     */
    public boolean shows(@NonNull ScheduleDraftError candidate) {
        if (!errors.contains(candidate)) {
            return false;
        }
        switch (candidate) {
            case TOO_MANY_LINES:
            case MISSING_WATER_TYPE:
            case ITEM_NOT_OFFERED:
                return true;
            default:
                return showErrors;
        }
    }

    /** Builds a {@link ScheduleEditorState}. */
    public static final class Builder {
        private Status status = Status.LOADING;
        private AppError error;
        private boolean editing;
        private ScheduleDraft draft = ScheduleDraft.empty();
        private LocalDate today = LocalDate.of(1970, 1, 1);
        private List<OrderSizeRow> sizes = List.of();
        private List<OrderTypeOption> waterTypes = List.of();
        private List<OrderAddonRow> addons = List.of();
        private DraftIssue issue;
        private Fees fees = Fees.of(0L, 0L, 0L);
        private List<Address> addresses = List.of();
        private List<DeliverySlot> slots = List.of();
        private List<SchedulePayOption> payOptions = List.of();
        private Long previewCentavos;
        private List<ScheduleDraftError> errors = List.of();
        private boolean showErrors;
        private boolean saving;

        /** Sets the status. */
        public Builder status(@NonNull Status value) {
            this.status = value;
            return this;
        }

        /** Sets the load error. */
        public Builder error(@Nullable AppError value) {
            this.error = value;
            return this;
        }

        /** Sets the editing flag. */
        public Builder editing(boolean value) {
            this.editing = value;
            return this;
        }

        /** Sets the draft and today. */
        public Builder draft(@NonNull ScheduleDraft value, @NonNull LocalDate day) {
            this.draft = value;
            this.today = day;
            return this;
        }

        /** Sets the item rows and the live issue. */
        public Builder items(@NonNull List<OrderSizeRow> sizeRows, @NonNull List<OrderTypeOption> types,
                @NonNull List<OrderAddonRow> addonRows, @Nullable DraftIssue liveIssue) {
            this.sizes = sizeRows;
            this.waterTypes = types;
            this.addons = addonRows;
            this.issue = liveIssue;
            return this;
        }

        /** Sets the fees. */
        public Builder fees(@NonNull Fees value) {
            this.fees = value;
            return this;
        }

        /** Sets the addresses, the slots and the payment options. */
        public Builder choices(@NonNull List<Address> addressList, @NonNull List<DeliverySlot> slotList,
                @NonNull List<SchedulePayOption> pay) {
            this.addresses = addressList;
            this.slots = slotList;
            this.payOptions = pay;
            return this;
        }

        /** Sets the price preview. */
        public Builder preview(@Nullable Long centavos) {
            this.previewCentavos = centavos;
            return this;
        }

        /** Sets the validation errors and whether to show them. */
        public Builder errors(@NonNull List<ScheduleDraftError> list, boolean show) {
            this.errors = list;
            this.showErrors = show;
            return this;
        }

        /** Sets the saving flag. */
        public Builder saving(boolean value) {
            this.saving = value;
            return this;
        }

        /** Builds the state. */
        @NonNull
        public ScheduleEditorState build() {
            return new ScheduleEditorState(this);
        }
    }
}
