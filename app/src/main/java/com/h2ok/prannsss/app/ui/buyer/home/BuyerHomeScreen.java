package com.h2ok.prannsss.app.ui.buyer.home;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.TextViewCompat;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentBuyerHomeBinding;
import com.h2ok.prannsss.app.databinding.ItemBuyerPriceAddonBinding;
import com.h2ok.prannsss.app.databinding.ItemBuyerPriceSizeBinding;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.order.Greeting;
import com.h2ok.prannsss.app.domain.order.OrderProgress;
import com.h2ok.prannsss.app.ui.buyer.orders.BuyerOrderLabels;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.MaterialAttrs;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.StatusChip;
import com.h2ok.prannsss.app.ui.motion.MeterAnimator;
import com.h2ok.prannsss.app.ui.owner.StationStatusTexts;
import com.h2ok.prannsss.app.ui.owner.StationStatusUi;
import com.h2ok.prannsss.app.ui.owner.sales.SaleItemSummary;

import java.time.Clock;
import java.util.Objects;

/**
 * Renders {@link BuyerHomeViewModel} into the Home layout and forwards taps to a {@link Host}.
 * The screen only draws state; where a tap leads is up to the host.
 */
public final class BuyerHomeScreen {

    /** What a tap on Home leads to. */
    public interface Host {
        /**
         * Opens the tracking screen of an order.
         *
         * @param orderId the order id
         */
        void openTracking(@NonNull String orderId);

        /**
         * Starts a new order pre-filled from a past order, for review.
         *
         * @param orderId the id of the order to repeat
         */
        void openReorder(@NonNull String orderId);

        /** Starts a new, empty order. */
        void openNewOrder();

        /** Opens the notification inbox (the bell). */
        void openInbox();
    }

    private final FragmentBuyerHomeBinding binding;
    private final BuyerHomeViewModel viewModel;
    private final Host host;
    private final Clock clock;
    private final Context context;

    private BuyerHomeScreen(FragmentBuyerHomeBinding binding, BuyerHomeViewModel viewModel,
            Host host, Clock clock) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.clock = clock;
        this.context = binding.getRoot().getContext();
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host receives the taps
     * @param clock tells today, for the order's time window
     */
    public static void bind(@NonNull FragmentBuyerHomeBinding binding,
            @NonNull BuyerHomeViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull Host host, @NonNull Clock clock) {
        BuyerHomeScreen screen = new BuyerHomeScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"),
                Objects.requireNonNull(host, "host"), Objects.requireNonNull(clock, "clock"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.buyerHomeOrderButton.setOnClickListener(v -> host.openNewOrder());
        binding.buyerHomeBell.setOnClickListener(v -> host.openInbox());
        binding.buyerHomeRetry.setOnClickListener(v -> viewModel.retry());
        viewModel.getState().observe(owner, this::render);
    }

    private void render(UiState<BuyerHomeState> state) {
        boolean loaded = state.getStatus() == UiState.Status.SUCCESS && state.getData() != null;
        binding.buyerHomeScroll.setVisibility(loaded ? View.VISIBLE : View.GONE);
        binding.buyerHomeLoading.setVisibility(
                state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        boolean failed = state.getStatus() == UiState.Status.ERROR;
        binding.buyerHomeError.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.buyerHomeOrderButton.setVisibility(failed ? View.GONE : View.VISIBLE);
        if (failed) {
            binding.buyerHomeErrorText.setText(ErrorMessages.messageFor(
                    Objects.requireNonNull(state.getError(), "error")));
        }
        if (loaded) {
            show(state.getData());
        }
    }

    private void show(BuyerHomeState home) {
        binding.buyerHomeGreeting.setText(greetingText(home.getGreeting()));
        showStation(home.getStation());
        showActiveOrder(home.getActiveOrder());
        showReorder(home.getReorderOrder());
        binding.buyerHomeEmptyCard.setVisibility(
                home.getActiveOrder() == null && home.getReorderOrder() == null
                        ? View.VISIBLE : View.GONE);
        showPrices(home.getPrices());
    }

    private String greetingText(Greeting greeting) {
        boolean named = !greeting.getFirstName().isEmpty();
        switch (greeting.getPeriod()) {
            case MORNING:
                return named ? context.getString(R.string.buyer_home_greeting_morning,
                        greeting.getFirstName()) : context.getString(R.string.buyer_home_greeting_morning_anon);
            case AFTERNOON:
                return named ? context.getString(R.string.buyer_home_greeting_afternoon,
                        greeting.getFirstName()) : context.getString(R.string.buyer_home_greeting_afternoon_anon);
            case EVENING:
            default:
                return named ? context.getString(R.string.buyer_home_greeting_evening,
                        greeting.getFirstName()) : context.getString(R.string.buyer_home_greeting_evening_anon);
        }
    }

    private void showStation(@Nullable StationStatusUi status) {
        if (status == null) {
            binding.buyerHomeStationChip.setVisibility(View.GONE);
            binding.buyerHomeStationNext.setVisibility(View.GONE);
            return;
        }
        int label;
        StatusChip.Tone tone;
        switch (status.getState()) {
            case OPEN:
                label = R.string.buyer_home_station_open;
                tone = StatusChip.Tone.SUCCESS;
                break;
            case ON_BREAK:
                label = R.string.buyer_home_station_break;
                tone = StatusChip.Tone.WARNING;
                break;
            case CLOSED_TODAY:
                label = R.string.buyer_home_station_closed_today;
                tone = StatusChip.Tone.ERROR;
                break;
            case CLOSED:
            default:
                label = R.string.buyer_home_station_closed;
                tone = StatusChip.Tone.NEUTRAL;
                break;
        }
        binding.buyerHomeStationChip.setText(label);
        binding.buyerHomeStationChip.setTone(tone);
        binding.buyerHomeStationChip.setVisibility(View.VISIBLE);
        binding.buyerHomeStationNext.setText(StationStatusTexts.nextChange(context, status));
        binding.buyerHomeStationNext.setVisibility(View.VISIBLE);
    }

    private void showActiveOrder(@Nullable Order order) {
        int visibility = order == null ? View.GONE : View.VISIBLE;
        binding.buyerHomeActiveCard.setVisibility(visibility);
        binding.buyerHomeOnTheWayNote.setVisibility(visibility);
        if (order == null) {
            binding.buyerHomeActiveCard.setOnClickListener(null);
            return;
        }
        binding.buyerHomeActiveOverline.setText(context.getString(R.string.buyer_home_active_overline,
                order.getNumber().getValue(),
                context.getString(BuyerOrderLabels.fulfilmentLabel(order.getFulfilment()))));
        binding.buyerHomeActiveStatus.setText(BuyerOrderLabels.statusLabel(order));
        binding.buyerHomeActiveItems.setText(SaleItemSummary.of(order.getLines()));
        String slot = BuyerOrderLabels.slotWindow(context, order, clock.instant());
        binding.buyerHomeActiveSlot.setText(slot);
        binding.buyerHomeActiveSlot.setVisibility(slot == null ? View.GONE : View.VISIBLE);
        MeterAnimator.animateTo(binding.buyerHomeActiveProgress, OrderProgress.percent(order));
        binding.buyerHomeActiveProgress.setContentDescription(context.getString(
                R.string.buyer_home_active_progress, context.getString(BuyerOrderLabels.statusLabel(order))));
        binding.buyerHomeActiveCard.setOnClickListener(v -> host.openTracking(order.getId()));
    }

    private void showReorder(@Nullable Order order) {
        binding.buyerHomeReorderCard.setVisibility(order == null ? View.GONE : View.VISIBLE);
        if (order == null) {
            binding.buyerHomeReorderCard.setOnClickListener(null);
            binding.buyerHomeReorderButton.setOnClickListener(null);
            return;
        }
        binding.buyerHomeReorderItems.setText(SaleItemSummary.of(order.getLines()));
        binding.buyerHomeReorderMeta.setText(context.getString(R.string.buyer_home_reorder_meta,
                order.getNumber().getValue(), BuyerOrderLabels.date(order.getCreatedAt())));
        View.OnClickListener reorder = v -> host.openReorder(order.getId());
        binding.buyerHomeReorderCard.setOnClickListener(reorder);
        binding.buyerHomeReorderButton.setOnClickListener(reorder);
    }

    private void showPrices(PriceBoard board) {
        ViewGroup list = binding.buyerHomePricesList;
        list.removeAllViews();
        binding.buyerHomePricesEmpty.setVisibility(board.isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = LayoutInflater.from(context);
        for (PriceBoard.SizeRow size : board.getSizes()) {
            ItemBuyerPriceSizeBinding row = ItemBuyerPriceSizeBinding.inflate(inflater, list, false);
            row.priceSizeName.setText(size.getSizeName());
            for (PriceBoard.TypePrice price : size.getPrices()) {
                StatusChip chip = new StatusChip(row.priceSizeChips.getContext());
                chip.setText(context.getString(R.string.buyer_home_price_chip, price.getTypeName(),
                        PesoFormatter.format(price.getPriceCentavos())));
                row.priceSizeChips.addView(chip);
            }
            list.addView(row.getRoot());
        }
        if (!board.getAddons().isEmpty()) {
            TextView header = new TextView(context);
            header.setText(R.string.buyer_home_prices_addons);
            TextViewCompat.setTextAppearance(header,
                    R.style.TextAppearance_H2OK_TitleSmall_Emphasized);
            header.setTextColor(MaterialColors.getColor(header, MaterialAttrs.ON_SURFACE));
            ViewGroup.MarginLayoutParams params = new ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.topMargin = context.getResources().getDimensionPixelSize(R.dimen.space_lg);
            list.addView(header, params);
            for (PriceBoard.AddonRow addon : board.getAddons()) {
                ItemBuyerPriceAddonBinding row = ItemBuyerPriceAddonBinding.inflate(inflater, list, false);
                row.priceAddonName.setText(addon.getName());
                row.priceAddonPrice.setText(PesoFormatter.format(addon.getPriceCentavos()));
                list.addView(row.getRoot());
            }
        }
    }
}
