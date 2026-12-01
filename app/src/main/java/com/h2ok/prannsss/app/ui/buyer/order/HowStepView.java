package com.h2ok.prannsss.app.ui.buyer.order;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ViewOrderHowBinding;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.order.SlotOption;
import com.h2ok.prannsss.app.ui.components.ChoiceCardView;
import com.h2ok.prannsss.app.ui.components.ChoiceGroupView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Step 2 of a new order: pickup, delivery or fetch and refill; for the last two the address, the
 * date and the time slot; and how many station gallons to borrow.
 */
public class HowStepView extends LinearLayout {

    /** Hears what the buyer changed in step 2. */
    public interface Listener {
        /**
         * A fulfilment option was picked.
         *
         * @param fulfilment pickup, delivery or fetch and refill
         */
        void onFulfilmentSelected(@NonNull Fulfilment fulfilment);

        /**
         * An address was picked.
         *
         * @param address the saved address
         */
        void onAddressSelected(@NonNull Address address);

        /** The buyer wants to add an address. */
        void onAddAddressClicked();

        /**
         * A date chip was picked.
         *
         * @param date the date
         */
        void onDateSelected(@NonNull LocalDate date);

        /**
         * A slot chip was picked.
         *
         * @param slot the slot with its date
         */
        void onSlotSelected(@NonNull SlotOption slot);

        /**
         * The borrowed gallons stepper changed.
         *
         * @param gallons the new count
         */
        void onBorrowedChanged(int gallons);
    }

    private final ViewOrderHowBinding binding;
    @Nullable
    private Listener listener;
    private boolean rendering;

    /**
     * Creates the step.
     *
     * @param context the view context
     */
    public HowStepView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the step from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public HowStepView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        binding = ViewOrderHowBinding.inflate(LayoutInflater.from(context), this);
        binding.howFulfilmentGroup.setAlwaysStacked(true);
        binding.howFulfilmentGroup.setOnChoiceSelectedListener(id -> {
            if (!rendering && listener != null) {
                listener.onFulfilmentSelected(Fulfilment.valueOf(id));
            }
        });
        binding.howAddAddress.setOnClickListener(v -> {
            if (listener != null) {
                listener.onAddAddressClicked();
            }
        });
        binding.howBorrowStepper.setOnValueChangeListener((view, value) -> {
            if (!rendering && listener != null) {
                listener.onBorrowedChanged(value);
            }
        });
    }

    /**
     * Sets the listener.
     *
     * @param listener the listener, or null to remove it
     */
    public void setListener(@Nullable Listener listener) {
        this.listener = listener;
    }

    /**
     * Draws step 2 for a state.
     *
     * @param state the screen state
     */
    public void render(@NonNull NewOrderState state) {
        Objects.requireNonNull(state, "state");
        rendering = true;
        try {
            Fulfilment fulfilment = state.getDraft().getFulfilment();
            renderFulfilment(state, fulfilment);
            boolean delivering = fulfilment != Fulfilment.PICKUP;
            binding.howDeliverySection.setVisibility(delivering ? VISIBLE : GONE);
            if (delivering) {
                renderAddresses(state);
                renderDates(state);
                renderSlots(state);
            }
            renderBorrow(state);
        } finally {
            rendering = false;
        }
    }

    private void renderFulfilment(NewOrderState state, Fulfilment chosen) {
        Context context = getContext();
        Fees fees = state.getFees();
        List<ChoiceGroupView.Choice> choices = new ArrayList<>();
        for (Fulfilment option : Fulfilment.values()) {
            String fee;
            switch (option) {
                case DELIVERY:
                    fee = context.getString(R.string.order_how_fee_each,
                            PesoFormatter.format(fees.getDeliveryPerContainerCentavos()));
                    break;
                case FETCH_REFILL:
                    fee = context.getString(R.string.order_how_fee_each,
                            PesoFormatter.format(fees.getFetchPerContainerCentavos()));
                    break;
                default:
                    fee = context.getString(R.string.order_how_pickup_fee);
                    break;
            }
            String label = context.getString(R.string.order_how_choice,
                    context.getString(OrderTexts.fulfilmentName(option)), fee);
            choices.add(new ChoiceGroupView.Choice(option.name(), label, true, option == chosen));
        }
        binding.howFulfilmentGroup.setChoices(choices);
        binding.howFulfilmentHelp.setText(OrderTexts.fulfilmentHelp(chosen));
    }

    private void renderAddresses(NewOrderState state) {
        Context context = getContext();
        List<Address> addresses = state.getAddresses();
        Address chosen = state.getAddress();
        binding.howAddressList.removeAllViews();
        for (Address address : addresses) {
            ChoiceCardView card = (ChoiceCardView) LayoutInflater.from(context)
                    .inflate(R.layout.item_choice_card, binding.howAddressList, false);
            boolean checked = chosen != null && chosen.singleLine().equals(address.singleLine());
            card.setContent(address.getLine(), OrderTexts.addressDetail(context, address), checked, true, false);
            card.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onAddressSelected(address);
                }
            });
            binding.howAddressList.addView(card);
        }
        binding.howAddressNone.setVisibility(addresses.isEmpty() ? VISIBLE : GONE);
    }

    private void renderDates(NewOrderState state) {
        Context context = getContext();
        ChipGroup group = binding.howDateChips;
        group.setSelectionRequired(false);
        group.removeAllViews();
        LocalDate selected = state.getSelectedDate();
        for (LocalDate date : state.getDates()) {
            Chip chip = newChip();
            chip.setText(OrderTexts.dateChip(context, date, state.getToday()));
            chip.setChecked(date.equals(selected));
            chip.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onDateSelected(date);
                }
            });
            group.addView(chip);
        }
        group.setSelectionRequired(selected != null);
        String note = null;
        if (state.getDates().isEmpty()) {
            note = context.getString(R.string.order_slot_none_week);
        } else if (state.isTodayWithoutSlots()) {
            note = context.getString(R.string.order_slot_none_today);
        }
        binding.howDateNote.setText(note);
        binding.howDateNote.setVisibility(note == null ? GONE : VISIBLE);
    }

    private void renderSlots(NewOrderState state) {
        ChipGroup group = binding.howSlotChips;
        group.setSelectionRequired(false);
        group.removeAllViews();
        SlotOption chosen = state.getSlot();
        for (SlotOption slot : state.getSlots()) {
            Chip chip = newChip();
            chip.setText(OrderTexts.slot(slot));
            chip.setChecked(slot.equals(chosen));
            chip.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onSlotSelected(slot);
                }
            });
            group.addView(chip);
        }
        group.setSelectionRequired(chosen != null);
        boolean hasSlots = !state.getSlots().isEmpty();
        binding.howSlotTitle.setVisibility(hasSlots ? VISIBLE : GONE);
        group.setVisibility(hasSlots ? VISIBLE : GONE);
        binding.howSlotHint.setVisibility(hasSlots && chosen == null ? VISIBLE : GONE);
    }

    private void renderBorrow(NewOrderState state) {
        int max = state.getMaxBorrow();
        binding.howBorrowSection.setVisibility(max > 0 ? VISIBLE : View.GONE);
        binding.howBorrowStepper.setMaxValue(max);
        binding.howBorrowStepper.setValue(state.getDraft().getBorrowedGallons());
        binding.howBorrowDeposit.setText(getContext().getString(R.string.order_borrow_deposit,
                PesoFormatter.format(depositPerGallon(state))));
    }

    private static long depositPerGallon(NewOrderState state) {
        return state.getFees().getDepositPerGallonCentavos();
    }

    private Chip newChip() {
        return (Chip) LayoutInflater.from(getContext()).inflate(R.layout.item_order_chip, binding.howDateChips,
                false);
    }
}
