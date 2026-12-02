package com.h2ok.prannsss.app.ui.owner.reports;

import android.content.Context;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.databinding.FragmentOwnerReportsBinding;
import com.h2ok.prannsss.app.databinding.ItemReportErrorBinding;
import com.h2ok.prannsss.app.databinding.ItemReportRowBinding;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.report.ExpenseSummary;
import com.h2ok.prannsss.app.domain.report.NetResult;
import com.h2ok.prannsss.app.domain.report.ReportRange;
import com.h2ok.prannsss.app.domain.report.SalesReport;
import com.h2ok.prannsss.app.domain.report.UtangCollected;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.MaterialAttrs;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.motion.CountUpAnimator;

import java.io.File;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Renders {@link ReportsViewModel} into the Reports layout and forwards taps to a {@link Host}. The
 * fragment supplies the host for what needs the window: the date picker, navigation and sharing.
 */
public final class ReportsScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Asks for a custom range with a date-range picker.
         *
         * @param current the range now shown, to start the picker on
         * @param today the last day that can be picked
         */
        void chooseCustomRange(@NonNull ReportRange current, @NonNull LocalDate today);

        /**
         * Opens the receipt of a walk-in sale.
         *
         * @param orderId the order id
         */
        void openReceipt(@NonNull String orderId);

        /**
         * Opens the detail of an app order.
         *
         * @param orderId the order id
         */
        void openOrder(@NonNull String orderId);

        /**
         * Shares the exported file with another app.
         *
         * @param file the file in the cache folder
         * @param range the range it covers
         */
        void shareReport(@NonNull File file, @NonNull ReportRange range);

        /**
         * Tells the owner something short.
         *
         * @param message a string resource id
         */
        void showMessage(@StringRes int message);
    }

    /** From this font scale the range buttons and row values stack so text never squeezes. */
    private static final float STACK_FONT_SCALE = 1.5f;

    private final FragmentOwnerReportsBinding binding;
    private final ReportsViewModel viewModel;
    private final Context context;
    private final Host host;
    private boolean syncing;

    private ReportsScreen(FragmentOwnerReportsBinding binding, ReportsViewModel viewModel, Host host) {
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
    public static void bind(@NonNull FragmentOwnerReportsBinding binding, @NonNull ReportsViewModel viewModel,
            @NonNull LifecycleOwner owner, @NonNull Host host) {
        ReportsScreen screen = new ReportsScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        if (context.getResources().getConfiguration().fontScale >= STACK_FONT_SCALE) {
            binding.reportsRangeGroup.setOrientation(LinearLayout.VERTICAL);
            for (int i = 0; i < binding.reportsRangeGroup.getChildCount(); i++) {
                View button = binding.reportsRangeGroup.getChildAt(i);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                button.setLayoutParams(params);
            }
        }
        binding.reportsRangeGroup.addOnButtonCheckedListener(this::onRangeButton);
        binding.reportsPrevious.setOnClickListener(v -> viewModel.previous());
        binding.reportsNext.setOnClickListener(v -> viewModel.next());
        binding.reportsPeriod.setOnClickListener(v -> {
            ReportRange current = viewModel.getRange().getValue();
            if (current != null && current.getKind() == ReportRange.Kind.CUSTOM) {
                host.chooseCustomRange(current, viewModel.getToday());
            }
        });
        binding.reportsExport.setOnClickListener(v -> viewModel.export());
        viewModel.getRange().observe(owner, this::renderRange);
        viewModel.getState().observe(owner, this::render);
        viewModel.getExported().observe(owner, this::renderExport);
    }

    // ---- Range picker ----

    private void onRangeButton(MaterialButtonToggleGroup group, int checkedId, boolean checked) {
        if (!checked || syncing) {
            return;
        }
        if (checkedId == R.id.reportsRangeDay) {
            viewModel.selectKind(ReportRange.Kind.DAY);
        } else if (checkedId == R.id.reportsRangeWeek) {
            viewModel.selectKind(ReportRange.Kind.WEEK);
        } else if (checkedId == R.id.reportsRangeMonth) {
            viewModel.selectKind(ReportRange.Kind.MONTH);
        } else if (checkedId == R.id.reportsRangeCustom) {
            ReportRange current = viewModel.getRange().getValue();
            if (current != null) {
                // The toggle only shows Custom once a range has been picked.
                binding.getRoot().post(() -> syncToggle(current));
                host.chooseCustomRange(current, viewModel.getToday());
            }
        }
    }

    private void renderRange(ReportRange range) {
        syncToggle(range);
        binding.reportsPeriod.setText(ReportPeriodLabels.of(range, viewModel.getToday()));
        boolean custom = range.getKind() == ReportRange.Kind.CUSTOM;
        binding.reportsPeriod.setClickable(custom);
        binding.reportsPeriod.setMinHeight(context.getResources().getDimensionPixelSize(R.dimen.touch_target_min));
        binding.reportsPrevious.setEnabled(viewModel.canStep());
        binding.reportsNext.setEnabled(viewModel.canGoNext());
    }

    private void syncToggle(ReportRange range) {
        int id;
        switch (range.getKind()) {
            case DAY:
                id = R.id.reportsRangeDay;
                break;
            case WEEK:
                id = R.id.reportsRangeWeek;
                break;
            case MONTH:
                id = R.id.reportsRangeMonth;
                break;
            default:
                id = R.id.reportsRangeCustom;
                break;
        }
        syncing = true;
        binding.reportsRangeGroup.check(id);
        syncing = false;
    }

    // ---- State ----

    private void render(UiState<ReportContent> state) {
        ReportContent data = state.getData();
        boolean loading = data == null;
        binding.reportsLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.reportsContent.setVisibility(loading ? View.GONE : View.VISIBLE);
        binding.reportsExport.setEnabled(data != null && data.isExportable());
        if (data == null) {
            return;
        }
        renderErrors(data);
        renderSales(data);
        renderEmptyAndSections(data);
        renderExpenses(data);
        renderNet(data);
        renderUtang(data);
        renderProducts(data);
        renderMethods(data);
        renderCategories(data);
        renderVoided(data);
    }

    private void renderErrors(ReportContent data) {
        binding.reportsErrors.removeAllViews();
        addError(data, ReportSource.SALES, R.string.reports_error_sales);
        addError(data, ReportSource.EXPENSES, R.string.reports_error_expenses);
        addError(data, ReportSource.UTANG, R.string.reports_error_utang);
    }

    private void addError(ReportContent data, ReportSource source, @StringRes int message) {
        if (data.isAvailable(source)) {
            return;
        }
        ItemReportErrorBinding card = ItemReportErrorBinding.inflate(LayoutInflater.from(context),
                binding.reportsErrors, false);
        card.reportErrorText.setText(message);
        card.reportErrorRetry.setOnClickListener(v -> viewModel.retry());
        binding.reportsErrors.addView(card.getRoot());
    }

    private void renderSales(ReportContent data) {
        SalesReport sales = data.getSales();
        binding.reportsSalesCard.setVisibility(sales == null ? View.GONE : View.VISIBLE);
        if (sales == null) {
            return;
        }
        int orders = sales.getOrderCount();
        int refills = (int) sales.getRefillCount();
        int deliveries = sales.getDeliveryCount();
        CountUpAnimator.animateMoney(binding.reportsSalesTotal, sales.getTotalCentavos(), true);
        binding.reportsSalesCounts.setText(context.getString(R.string.reports_counts_joined,
                context.getResources().getQuantityString(R.plurals.reports_sales_orders, orders, orders),
                context.getResources().getQuantityString(R.plurals.reports_sales_refills, refills, refills),
                context.getResources().getQuantityString(R.plurals.reports_sales_deliveries, deliveries,
                        deliveries)));
        long deposits = sales.getDepositsCentavos();
        binding.reportsDepositsNote.setVisibility(deposits > 0 ? View.VISIBLE : View.GONE);
        binding.reportsDepositsNote.setText(context.getString(R.string.reports_deposits_note,
                PesoFormatter.format(deposits)));
    }

    private void renderEmptyAndSections(ReportContent data) {
        SalesReport sales = data.getSales();
        boolean noSales = sales != null && sales.getOrderCount() == 0;
        binding.reportsEmptyCard.setVisibility(noSales ? View.VISIBLE : View.GONE);
        if (data.isEmpty()) {
            binding.reportsDepositsNote.setVisibility(View.GONE);
        }
    }

    private void renderExpenses(ReportContent data) {
        ExpenseSummary expenses = data.getExpenses();
        boolean show = expenses != null && !data.isEmpty();
        binding.reportsExpensesCard.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            CountUpAnimator.animateMoney(binding.reportsExpensesTotal, expenses.getTotalCentavos(), true);
        }
    }

    private void renderNet(ReportContent data) {
        NetResult net = data.getNet();
        boolean show = net != null && !data.isEmpty();
        binding.reportsNetCard.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) {
            return;
        }
        boolean loss = net.isLoss();
        CountUpAnimator.animateMoney(binding.reportsNetTotal, net.getNetCentavos(), true);
        binding.reportsNetNote.setText(loss ? R.string.reports_net_loss_note : R.string.reports_net_profit_note);
        binding.reportsNetCard.setCardBackgroundColor(color(loss ? MaterialAttrs.ERROR_CONTAINER
                : com.google.android.material.R.attr.colorSurfaceContainerLow));
        int main = color(loss ? MaterialAttrs.ON_ERROR_CONTAINER : MaterialAttrs.ON_SURFACE);
        int soft = color(loss ? MaterialAttrs.ON_ERROR_CONTAINER : MaterialAttrs.ON_SURFACE_VARIANT);
        binding.reportsNetTotal.setTextColor(main);
        binding.reportsNetLabel.setTextColor(soft);
        binding.reportsNetNote.setTextColor(soft);
    }

    private void renderUtang(ReportContent data) {
        UtangCollected utang = data.getUtang();
        boolean show = utang != null && !data.isEmpty();
        binding.reportsUtangCard.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            CountUpAnimator.animateMoney(binding.reportsUtangTotal, utang.getTotalCentavos(), true);
            int count = utang.getCount();
            binding.reportsUtangCount.setText(
                    context.getResources().getQuantityString(R.plurals.reports_utang_payments, count, count));
        }
    }

    // ---- Lists ----

    private void renderProducts(ReportContent data) {
        SalesReport sales = data.getSales();
        boolean show = sales != null && sales.getOrderCount() > 0;
        binding.reportsProductsSection.setVisibility(show ? View.VISIBLE : View.GONE);
        binding.reportsProductsList.removeAllViews();
        if (!show) {
            return;
        }
        for (SalesReport.ProductSales product : sales.getProducts()) {
            addRow(binding.reportsProductsList, product.getName(),
                    context.getString(R.string.reports_product_quantity, product.getQuantity()), false,
                    PesoFormatter.format(product.getTotalCentavos()), null, null);
        }
    }

    private void renderMethods(ReportContent data) {
        SalesReport sales = data.getSales();
        boolean show = sales != null && sales.getOrderCount() > 0;
        binding.reportsMethodsSection.setVisibility(show ? View.VISIBLE : View.GONE);
        binding.reportsMethodsList.removeAllViews();
        if (!show) {
            return;
        }
        for (SalesReport.MethodSales method : sales.getMethods()) {
            int count = method.getCount();
            addRow(binding.reportsMethodsList, context.getString(methodName(method.getMethod())),
                    context.getResources().getQuantityString(R.plurals.reports_sales_orders, count, count),
                    method.isDemo(), PesoFormatter.format(method.getTotalCentavos()), null, null);
        }
    }

    private void renderCategories(ReportContent data) {
        ExpenseSummary expenses = data.getExpenses();
        boolean show = expenses != null && !data.isEmpty();
        binding.reportsCategoriesSection.setVisibility(show ? View.VISIBLE : View.GONE);
        binding.reportsCategoriesList.removeAllViews();
        if (!show) {
            return;
        }
        boolean any = !expenses.getCategories().isEmpty();
        binding.reportsCategoriesEmpty.setVisibility(any ? View.GONE : View.VISIBLE);
        binding.reportsCategoriesCard.setVisibility(any ? View.VISIBLE : View.GONE);
        for (ExpenseSummary.CategoryTotal total : expenses.getCategories()) {
            int count = total.getCount();
            boolean automatic = !total.getCategory().isManual();
            addRow(binding.reportsCategoriesList, context.getString(ResourceReportLabels.categoryRes(total.getCategory())),
                    context.getResources().getQuantityString(R.plurals.reports_category_entries, count, count),
                    false, PesoFormatter.format(total.getTotalCentavos()), automatic ? R.string.reports_tag_automatic : 0,
                    null);
        }
    }

    private void renderVoided(ReportContent data) {
        SalesReport sales = data.getSales();
        boolean show = sales != null && sales.getVoidedCount() > 0;
        binding.reportsVoidedSection.setVisibility(show ? View.VISIBLE : View.GONE);
        binding.reportsVoidedList.removeAllViews();
        if (!show) {
            return;
        }
        int count = sales.getVoidedCount();
        binding.reportsVoidedSummary.setText(context.getResources().getQuantityString(
                R.plurals.reports_voided_summary, count, count,
                PesoFormatter.format(sales.getVoidedTotalCentavos())));
        for (Order order : sales.getVoidedOrders()) {
            String number = order.getNumber().getValue();
            String total = PesoFormatter.format(order.getTotalCentavos());
            View row = addRow(binding.reportsVoidedList, context.getString(R.string.reports_voided_row_title, number),
                    null, false, total, 0, v -> open(order));
            row.setContentDescription(context.getString(R.string.reports_voided_row_description, number, total));
        }
    }

    private void open(Order order) {
        if (order.getChannel() == Channel.WALK_IN) {
            host.openReceipt(order.getId());
        } else {
            host.openOrder(order.getId());
        }
    }

    /** Adds a row to a list; a tap listener makes the row a button with a ripple. */
    private View addRow(LinearLayout list, String title, @Nullable String subtitle, boolean demo, String value,
            @Nullable Integer tagRes, @Nullable View.OnClickListener onClick) {
        ItemReportRowBinding row = ItemReportRowBinding.inflate(LayoutInflater.from(context), list, false);
        row.reportRowTitle.setText(title);
        row.reportRowSubtitle.setVisibility(subtitle == null ? View.GONE : View.VISIBLE);
        row.reportRowSubtitle.setText(subtitle);
        row.reportRowValue.setText(value);
        if (context.getResources().getConfiguration().fontScale >= STACK_FONT_SCALE) {
            LinearLayout root = (LinearLayout) row.getRoot();
            root.setOrientation(LinearLayout.VERTICAL);
            root.setGravity(android.view.Gravity.START);
            View texts = root.getChildAt(0);
            texts.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            row.reportRowValue.setGravity(android.view.Gravity.START);
        }
        int tag = demo ? R.string.reports_tag_demo : tagRes == null ? 0 : tagRes;
        row.reportRowTag.setVisibility(tag == 0 ? View.GONE : View.VISIBLE);
        if (tag != 0) {
            row.reportRowTag.setText(tag);
        }
        if (onClick != null) {
            TypedValue ripple = new TypedValue();
            context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
            row.getRoot().setBackgroundResource(ripple.resourceId);
            row.getRoot().setOnClickListener(onClick);
        }
        list.addView(row.getRoot());
        return row.getRoot();
    }

    @StringRes
    private static int methodName(PaymentMethod method) {
        switch (method) {
            case CASH:
                return R.string.counter_pay_cash;
            case GCASH:
                return R.string.counter_pay_gcash;
            case MAYA:
                return R.string.counter_pay_maya;
            default:
                return R.string.counter_pay_utang;
        }
    }

    private int color(@AttrRes int attr) {
        return MaterialColors.getColor(binding.getRoot(), attr);
    }

    // ---- Export ----

    private void renderExport(@Nullable ConsumableEvent<Result<File>> event) {
        if (event == null) {
            return;
        }
        Result<File> result = event.consume();
        if (result == null) {
            return;
        }
        ReportRange range = viewModel.getRange().getValue();
        if (result.isSuccess() && result.getValue() != null && range != null) {
            host.shareReport(result.getValue(), range);
        } else {
            host.showMessage(R.string.reports_export_error);
        }
    }
}
