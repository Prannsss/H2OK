package com.h2ok.prannsss.app.ui.owner.dashboard;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentOwnerDashboardBinding;
import com.h2ok.prannsss.app.databinding.ItemDashboardDeliveryBinding;
import com.h2ok.prannsss.app.domain.order.Greeting;
import com.h2ok.prannsss.app.domain.order.OrderQueue;
import com.h2ok.prannsss.app.domain.report.DashboardSummary;
import com.h2ok.prannsss.app.domain.report.ReportRange;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.motion.CountUpAnimator;
import com.h2ok.prannsss.app.ui.owner.TimeFormats;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Renders {@link DashboardViewModel} into the Dashboard layout and forwards taps to a {@link Host}.
 * The fragment supplies the host for what needs navigation.
 */
public final class DashboardScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Opens the Orders tab on a segment.
         *
         * @param segment the segment to show
         */
        void openOrders(@NonNull OrderQueue.Segment segment);

        /** Opens the Inventory list. */
        void openInventory();

        /**
         * Opens an order's detail.
         *
         * @param orderId the order id
         */
        void openOrder(@NonNull String orderId);

        /** Opens Reports. */
        void openReports();

        /** Opens Expenses. */
        void openExpenses();

        /** Opens Maintenance. */
        void openMaintenance();
    }

    /** From this font scale the tiles stack one under the other so values never squeeze. */
    private static final float STACK_TILES_FONT_SCALE = 1.5f;
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH);

    private final FragmentOwnerDashboardBinding binding;
    private final DashboardViewModel viewModel;
    private final Context context;
    private final Host host;

    private DashboardScreen(FragmentOwnerDashboardBinding binding, DashboardViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.context = binding.getRoot().getContext();
        this.host = host;
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentOwnerDashboardBinding binding,
            @NonNull DashboardViewModel viewModel, @NonNull LifecycleOwner owner, @NonNull Host host) {
        DashboardScreen screen = new DashboardScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.dashboardRetry.setOnClickListener(v -> viewModel.retry());
        binding.dashboardPartialRetry.setOnClickListener(v -> viewModel.retry());
        binding.dashboardTileNew.setOnClickListener(v -> host.openOrders(OrderQueue.Segment.NEW));
        binding.dashboardTileOut.setOnClickListener(v -> host.openOrders(OrderQueue.Segment.ACTIVE));
        binding.dashboardTileUnpaid.setOnClickListener(v -> host.openOrders(OrderQueue.Segment.ACTIVE));
        binding.dashboardLowStock.setOnClickListener(v -> host.openInventory());
        binding.dashboardLowStock.setContentDescription(context.getString(R.string.dashboard_banner_description));
        binding.dashboardLinkReports.setOnClickListener(v -> host.openReports());
        binding.dashboardLinkExpenses.setOnClickListener(v -> host.openExpenses());
        binding.dashboardLinkMaintenance.setOnClickListener(v -> host.openMaintenance());
        if (context.getResources().getConfiguration().fontScale >= STACK_TILES_FONT_SCALE) {
            stackTiles();
        }
        viewModel.getState().observe(owner, this::render);
    }

    private void stackTiles() {
        binding.dashboardTilesTop.setOrientation(LinearLayout.VERTICAL);
        for (View tile : new View[] {binding.dashboardTileNew, binding.dashboardTileOut}) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.topMargin = tile == binding.dashboardTileNew ? 0
                    : context.getResources().getDimensionPixelSize(R.dimen.space_sm);
            tile.setLayoutParams(params);
        }
    }

    private void render(UiState<DashboardContent> state) {
        DashboardContent data = state.getData();
        boolean loading = state.isLoading() && data == null;
        boolean failed = state.getError() != null && data == null;
        binding.dashboardLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.dashboardError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (state.getError() != null) {
            binding.dashboardErrorText.setText(ErrorMessages.messageFor(state.getError()));
        }
        binding.dashboardContent.setVisibility(data == null ? View.GONE : View.VISIBLE);
        if (data == null) {
            return;
        }
        renderHeader(data);
        renderFailures(data);
        renderSales(data);
        renderTiles(data);
        renderLowStock(data);
        renderNext(data);
    }

    private void renderHeader(DashboardContent data) {
        binding.dashboardGreeting.setText(greetingText(data.getPeriod(), data.getFirstName()));
        LocalDate today = data.getSummary().getToday();
        binding.dashboardDate.setText(DATE_FORMAT.format(today));
    }

    private String greetingText(Greeting.Period period, String firstName) {
        boolean named = !firstName.isEmpty();
        switch (period) {
            case MORNING:
                return named ? context.getString(R.string.buyer_home_greeting_morning, firstName)
                        : context.getString(R.string.buyer_home_greeting_morning_anon);
            case AFTERNOON:
                return named ? context.getString(R.string.buyer_home_greeting_afternoon, firstName)
                        : context.getString(R.string.buyer_home_greeting_afternoon_anon);
            case EVENING:
            default:
                return named ? context.getString(R.string.buyer_home_greeting_evening, firstName)
                        : context.getString(R.string.buyer_home_greeting_evening_anon);
        }
    }

    private void renderFailures(DashboardContent data) {
        StringBuilder lines = new StringBuilder();
        appendFailure(lines, data, DashboardSource.SALES, R.string.dashboard_error_sales);
        appendFailure(lines, data, DashboardSource.ORDERS, R.string.dashboard_error_orders);
        appendFailure(lines, data, DashboardSource.STOCK, R.string.dashboard_error_stock);
        binding.dashboardPartialError.setVisibility(lines.length() == 0 ? View.GONE : View.VISIBLE);
        binding.dashboardPartialErrorText.setText(lines);
    }

    private void appendFailure(StringBuilder lines, DashboardContent data, DashboardSource source, int message) {
        if (data.isAvailable(source)) {
            return;
        }
        if (lines.length() > 0) {
            lines.append('\n');
        }
        lines.append(context.getString(message));
    }

    private void renderSales(DashboardContent data) {
        boolean available = data.isAvailable(DashboardSource.SALES);
        binding.dashboardSalesCard.setVisibility(available ? View.VISIBLE : View.GONE);
        if (!available) {
            return;
        }
        DashboardSummary summary = data.getSummary();
        // Counts up on the first show and when the total changes; an identical refresh does nothing.
        CountUpAnimator.animateMoney(binding.dashboardSalesTotal, summary.getTodayTotalCentavos(), true);
        int refills = (int) summary.getTodayRefillCount();
        int deliveries = summary.getTodayDeliveryCount();
        binding.dashboardSalesCounts.setText(context.getString(R.string.dashboard_counts_joined,
                context.getResources().getQuantityString(R.plurals.dashboard_sales_refills, refills, refills),
                context.getResources().getQuantityString(R.plurals.dashboard_sales_deliveries, deliveries,
                        deliveries)));
        binding.dashboardHourlyBars.setData(summary.getHourlyTotals(), data.getChartFirstHour(),
                data.getChartLastHour(), data.getCurrentHour());
    }

    private void renderTiles(DashboardContent data) {
        boolean available = data.isAvailable(DashboardSource.ORDERS);
        binding.dashboardTiles.setVisibility(available ? View.VISIBLE : View.GONE);
        if (!available) {
            return;
        }
        DashboardSummary summary = data.getSummary();
        binding.dashboardTileNew.setCount(context.getString(R.string.dashboard_tile_new),
                summary.getNewCount(), true);
        binding.dashboardTileOut.setCount(context.getString(R.string.dashboard_tile_out),
                summary.getOutNowCount(), true);
        binding.dashboardTileUnpaid.setMoney(context.getString(R.string.dashboard_tile_unpaid),
                summary.getUnpaidCentavos(), true);
    }

    private void renderLowStock(DashboardContent data) {
        int low = data.getSummary().getLowStockItems().size();
        binding.dashboardLowStock.setLowCount(data.isAvailable(DashboardSource.STOCK) ? low : 0);
    }

    private void renderNext(DashboardContent data) {
        boolean available = data.isAvailable(DashboardSource.ORDERS);
        binding.dashboardNextSection.setVisibility(available ? View.VISIBLE : View.GONE);
        binding.dashboardNextList.removeAllViews();
        if (!available) {
            return;
        }
        List<DashboardSummary.NextDelivery> next = data.getSummary().getNextDeliveries();
        binding.dashboardNextEmpty.setVisibility(next.isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = LayoutInflater.from(context);
        for (DashboardSummary.NextDelivery delivery : next) {
            ItemDashboardDeliveryBinding row = ItemDashboardDeliveryBinding.inflate(inflater,
                    binding.dashboardNextList, false);
            bindDelivery(row, delivery);
            binding.dashboardNextList.addView(row.getRoot());
        }
    }

    private void bindDelivery(ItemDashboardDeliveryBinding row, DashboardSummary.NextDelivery delivery) {
        String window = windowText(delivery.getSlotStart(), delivery.getSlotEnd());
        String customer = delivery.getCustomerName() == null || delivery.getCustomerName().isEmpty()
                ? context.getString(R.string.dashboard_next_customer_fallback) : delivery.getCustomerName();
        row.dashboardDeliveryWindow.setText(window);
        row.dashboardDeliveryCustomer.setText(customer);
        row.dashboardDeliveryItems.setText(delivery.getItemSummary());
        String landmark = delivery.getLandmark();
        boolean hasLandmark = landmark != null && !landmark.isEmpty();
        row.dashboardDeliveryLandmark.setVisibility(hasLandmark ? View.VISIBLE : View.GONE);
        if (hasLandmark) {
            row.dashboardDeliveryLandmark.setText(context.getString(R.string.dashboard_next_landmark, landmark));
        }
        row.getRoot().setContentDescription(context.getString(R.string.dashboard_next_description, window,
                customer, delivery.getItemSummary()));
        row.getRoot().setOnClickListener(v -> host.openOrder(delivery.getOrderId()));
    }

    private String windowText(Instant start, @Nullable Instant end) {
        String from = TimeFormats.format(start.atZone(ReportRange.ZONE).toLocalTime());
        if (end == null) {
            return from;
        }
        return context.getString(R.string.dashboard_next_window, from,
                TimeFormats.format(end.atZone(ReportRange.ZONE).toLocalTime()));
    }
}
