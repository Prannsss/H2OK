package com.h2ok.prannsss.app.ui.owner.reports;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.report.ReportLabels;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;

import javax.inject.Inject;

/** {@link ReportLabels} backed by string resources (English). */
public final class ResourceReportLabels implements ReportLabels {

    private final Context context;

    /**
     * Creates the labels.
     *
     * @param context any context, required
     */
    @Inject
    public ResourceReportLabels(@NonNull @ApplicationContext Context context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @NonNull
    @Override
    public String category(@NonNull ExpenseCategory category) {
        return text(categoryRes(category));
    }

    @NonNull
    @Override
    public String channel(@NonNull Channel channel) {
        switch (Objects.requireNonNull(channel, "channel")) {
            case APP:
                return text(R.string.reports_channel_app);
            case WALK_IN:
                return text(R.string.reports_channel_walk_in);
            case SCHEDULE:
                return text(R.string.reports_channel_scheduled);
            default:
                throw new IllegalArgumentException("Unknown channel " + channel);
        }
    }

    @NonNull
    @Override
    public String fulfilment(@NonNull Fulfilment fulfilment) {
        switch (Objects.requireNonNull(fulfilment, "fulfilment")) {
            case PICKUP:
                return text(R.string.reports_fulfilment_pickup);
            case DELIVERY:
                return text(R.string.reports_fulfilment_delivery);
            case FETCH_REFILL:
                return text(R.string.reports_fulfilment_fetch);
            default:
                throw new IllegalArgumentException("Unknown fulfilment " + fulfilment);
        }
    }

    @NonNull
    @Override
    public String paymentMethod(@NonNull PaymentMethod method) {
        switch (Objects.requireNonNull(method, "method")) {
            case CASH:
                return text(R.string.owner_orders_pay_cash);
            case GCASH:
                return text(R.string.owner_orders_pay_gcash);
            case MAYA:
                return text(R.string.owner_orders_pay_maya);
            case UTANG:
                return text(R.string.owner_orders_pay_utang);
            default:
                throw new IllegalArgumentException("Unknown payment method " + method);
        }
    }

    @NonNull
    @Override
    public String status(@NonNull OrderStatus status) {
        switch (Objects.requireNonNull(status, "status")) {
            case PENDING:
                return text(R.string.owner_orders_status_pending);
            case ACCEPTED:
                return text(R.string.owner_orders_status_accepted);
            case PREPARING:
                return text(R.string.owner_orders_status_preparing);
            case OUT_FOR_DELIVERY:
                return text(R.string.owner_orders_status_out_for_delivery);
            case READY_FOR_PICKUP:
                return text(R.string.owner_orders_status_ready_for_pickup);
            case COMPLETED:
                return text(R.string.owner_orders_status_completed);
            case CANCELLED:
                return text(R.string.owner_orders_status_cancelled);
            case DECLINED:
                return text(R.string.owner_orders_status_declined);
            case VOIDED:
                return text(R.string.owner_orders_status_voided);
            default:
                throw new IllegalArgumentException("Unknown status " + status);
        }
    }

    /**
     * Returns the string resource of an expense category, for screens that list categories.
     *
     * @param category the category, required
     * @return a string resource id
     */
    @StringRes
    public static int categoryRes(@NonNull ExpenseCategory category) {
        switch (Objects.requireNonNull(category, "category")) {
            case STOCK_PURCHASES:
                return R.string.reports_category_stock_purchases;
            case ELECTRICITY:
                return R.string.reports_category_electricity;
            case WATER_SOURCE:
                return R.string.reports_category_water_source;
            case RENT:
                return R.string.reports_category_rent;
            case SALARIES:
                return R.string.reports_category_salaries;
            case FUEL_DELIVERY:
                return R.string.reports_category_fuel_delivery;
            case REPAIRS_MAINTENANCE:
                return R.string.reports_category_repairs;
            case SUPPLIES:
                return R.string.reports_category_supplies;
            case OTHER:
                return R.string.reports_category_other;
            default:
                throw new IllegalArgumentException("Unknown category " + category);
        }
    }

    private String text(@StringRes int id) {
        return context.getString(id);
    }
}
