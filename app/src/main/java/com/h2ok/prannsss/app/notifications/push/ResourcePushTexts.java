package com.h2ok.prannsss.app.notifications.push;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.R;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link PushTexts} from the string resources. */
@Singleton
public final class ResourcePushTexts implements PushTexts {

    private final Context context;

    /**
     * Creates the texts.
     *
     * @param context the application context, required
     */
    @Inject
    public ResourcePushTexts(@NonNull @ApplicationContext Context context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @NonNull
    @Override
    public String trackerTitle(@NonNull OrderTrackerPlan.Label label, @Nullable String orderNumber) {
        String step = context.getString(stepRes(label));
        return orderNumber == null ? step : context.getString(R.string.push_tracker_title, step, orderNumber);
    }

    @NonNull
    @Override
    public String trackerBody(@NonNull OrderTrackerPlan.Label label) {
        switch (Objects.requireNonNull(label, "label")) {
            case ACCEPTED:
                return context.getString(R.string.push_tracker_body_accepted);
            case PREPARING:
                return context.getString(R.string.push_tracker_body_preparing);
            case OUT_FOR_DELIVERY:
                return context.getString(R.string.push_tracker_body_out_for_delivery);
            case READY_FOR_PICKUP:
                return context.getString(R.string.push_tracker_body_ready_for_pickup);
            case DELIVERED:
            default:
                return context.getString(R.string.push_tracker_body_delivered);
        }
    }

    @NonNull
    @Override
    public String fallbackTitle(@NonNull PushKind kind, @Nullable String orderNumber) {
        String number = orderNumber == null ? context.getString(R.string.push_fallback_order_number) : orderNumber;
        switch (Objects.requireNonNull(kind, "kind")) {
            case NEW_ORDER:
                return context.getString(R.string.push_fallback_new_order_title, number);
            case ORDER_CANCELLED:
                return context.getString(R.string.push_fallback_cancelled_title, number);
            case ORDER_STATUS:
            default:
                return context.getString(R.string.push_fallback_status_title, number);
        }
    }

    @NonNull
    @Override
    public String fallbackBody(@NonNull PushKind kind) {
        switch (Objects.requireNonNull(kind, "kind")) {
            case NEW_ORDER:
                return context.getString(R.string.push_fallback_new_order_body);
            case ORDER_CANCELLED:
                return context.getString(R.string.push_fallback_cancelled_body);
            case ORDER_STATUS:
            default:
                return context.getString(R.string.push_fallback_status_body);
        }
    }

    private static int stepRes(OrderTrackerPlan.Label label) {
        switch (Objects.requireNonNull(label, "label")) {
            case ACCEPTED:
                return R.string.push_tracker_step_accepted;
            case PREPARING:
                return R.string.push_tracker_step_preparing;
            case OUT_FOR_DELIVERY:
                return R.string.push_tracker_step_out_for_delivery;
            case READY_FOR_PICKUP:
                return R.string.push_tracker_step_ready_for_pickup;
            case DELIVERED:
            default:
                return R.string.push_tracker_step_delivered;
        }
    }
}
