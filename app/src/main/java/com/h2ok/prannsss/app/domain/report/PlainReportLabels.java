package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

/** Plain English {@link ReportLabels}, for tests and as a fallback. */
public final class PlainReportLabels implements ReportLabels {

    /** Creates the labels. */
    public PlainReportLabels() {
        // stateless
    }

    @NonNull
    @Override
    public String category(@NonNull ExpenseCategory category) {
        switch (category) {
            case STOCK_PURCHASES:
                return "Stock purchases";
            case ELECTRICITY:
                return "Electricity";
            case WATER_SOURCE:
                return "Water source";
            case RENT:
                return "Rent";
            case SALARIES:
                return "Salaries";
            case FUEL_DELIVERY:
                return "Fuel & delivery";
            case REPAIRS_MAINTENANCE:
                return "Repairs & maintenance";
            case SUPPLIES:
                return "Supplies";
            default:
                return "Other";
        }
    }

    @NonNull
    @Override
    public String channel(@NonNull Channel channel) {
        switch (channel) {
            case APP:
                return "App";
            case WALK_IN:
                return "Walk-in";
            default:
                return "Schedule";
        }
    }

    @NonNull
    @Override
    public String fulfilment(@NonNull Fulfilment fulfilment) {
        switch (fulfilment) {
            case PICKUP:
                return "Pickup";
            case DELIVERY:
                return "Delivery";
            default:
                return "Fetch & Refill";
        }
    }

    @NonNull
    @Override
    public String paymentMethod(@NonNull PaymentMethod method) {
        switch (method) {
            case CASH:
                return "Cash";
            case GCASH:
                return "GCash";
            case MAYA:
                return "Maya";
            default:
                return "Utang";
        }
    }

    @NonNull
    @Override
    public String status(@NonNull OrderStatus status) {
        switch (status) {
            case PENDING:
                return "Pending";
            case ACCEPTED:
                return "Accepted";
            case PREPARING:
                return "Preparing";
            case OUT_FOR_DELIVERY:
                return "Out for delivery";
            case READY_FOR_PICKUP:
                return "Ready for pickup";
            case COMPLETED:
                return "Completed";
            case CANCELLED:
                return "Cancelled";
            case DECLINED:
                return "Declined";
            default:
                return "Voided";
        }
    }
}
