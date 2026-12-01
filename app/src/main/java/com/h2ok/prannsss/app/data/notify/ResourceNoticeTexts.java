package com.h2ok.prannsss.app.data.notify;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.order.NoticeTexts;
import com.h2ok.prannsss.app.domain.order.StatusNotice;

import dagger.hilt.android.qualifiers.ApplicationContext;

import javax.inject.Inject;

/** {@link NoticeTexts} backed by {@code strings_notice.xml}. The words stay in resources. */
public final class ResourceNoticeTexts implements NoticeTexts {

    private final Context context;

    /**
     * Creates the texts.
     *
     * @param appContext the application context
     */
    @Inject
    public ResourceNoticeTexts(@ApplicationContext @NonNull Context appContext) {
        this.context = appContext;
    }

    @NonNull
    @Override
    public String title(@NonNull StatusNotice notice) {
        switch (notice.getKind()) {
            case ACCEPTED:
                return context.getString(R.string.notice_accepted_title);
            case PREPARING:
                return context.getString(R.string.notice_preparing_title);
            case OUT_FOR_DELIVERY:
                return context.getString(R.string.notice_out_for_delivery_title);
            case READY_FOR_PICKUP:
                return context.getString(R.string.notice_ready_for_pickup_title);
            case COMPLETED_DELIVERED:
                return context.getString(R.string.notice_completed_delivered_title);
            case COMPLETED_PICKED_UP:
                return context.getString(R.string.notice_completed_picked_up_title);
            case DECLINED:
                return context.getString(R.string.notice_declined_title);
            case VOIDED:
                return context.getString(R.string.notice_voided_title);
            default:
                throw new IllegalArgumentException("Unknown notice " + notice.getKind());
        }
    }

    @NonNull
    @Override
    public String body(@NonNull StatusNotice notice) {
        String number = notice.getOrderNumber();
        switch (notice.getKind()) {
            case ACCEPTED:
                return context.getString(R.string.notice_accepted_body, number);
            case PREPARING:
                return context.getString(R.string.notice_preparing_body, number);
            case OUT_FOR_DELIVERY:
                return notice.getRiderNote() == null
                        ? context.getString(R.string.notice_out_for_delivery_body, number)
                        : context.getString(R.string.notice_out_for_delivery_body_rider, number,
                                notice.getRiderNote());
            case READY_FOR_PICKUP:
                return context.getString(R.string.notice_ready_for_pickup_body, number);
            case COMPLETED_DELIVERED:
                return context.getString(R.string.notice_completed_delivered_body, number);
            case COMPLETED_PICKED_UP:
                return context.getString(R.string.notice_completed_picked_up_body, number);
            case DECLINED:
                return declinedBody(notice);
            case VOIDED:
                return context.getString(R.string.notice_voided_body, number);
            default:
                throw new IllegalArgumentException("Unknown notice " + notice.getKind());
        }
    }

    private String declinedBody(StatusNotice notice) {
        DeclineReason reason = notice.getDeclineReason();
        String text = reason == null
                ? context.getString(R.string.notice_declined_body_no_reason, notice.getOrderNumber())
                : context.getString(R.string.notice_declined_body, notice.getOrderNumber(), reasonText(notice));
        return notice.isRefundedDemo()
                ? text + " " + context.getString(R.string.notice_declined_refund_suffix) : text;
    }

    private String reasonText(StatusNotice notice) {
        @StringRes int res;
        switch (notice.getDeclineReason()) {
            case OUT_OF_STOCK:
                res = R.string.notice_reason_out_of_stock;
                break;
            case NO_RIDER:
                res = R.string.notice_reason_no_rider;
                break;
            case OUTSIDE_AREA:
                res = R.string.notice_reason_outside_area;
                break;
            case STATION_CLOSED:
                res = R.string.notice_reason_station_closed;
                break;
            default:
                return context.getString(R.string.notice_reason_other, notice.getDeclineNote());
        }
        return context.getString(res);
    }
}
