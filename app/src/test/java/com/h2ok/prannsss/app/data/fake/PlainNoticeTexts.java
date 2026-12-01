package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.order.NoticeTexts;
import com.h2ok.prannsss.app.domain.order.StatusNotice;

/**
 * Plain-English {@link NoticeTexts} for tests (the app uses {@code ResourceNoticeTexts}). The titles
 * are the ones in spec section 5; the bodies carry the order number and, where relevant, the rider
 * note and the decline reason.
 */
public final class PlainNoticeTexts implements NoticeTexts {

    @NonNull
    @Override
    public String title(@NonNull StatusNotice notice) {
        switch (notice.getKind()) {
            case ACCEPTED:
                return "Station said yes";
            case PREPARING:
                return "Gallons being filled";
            case OUT_FOR_DELIVERY:
                return "On the way";
            case READY_FOR_PICKUP:
                return "Ready at the station";
            case COMPLETED_DELIVERED:
                return "Delivered and paid";
            case COMPLETED_PICKED_UP:
                return "Picked up and paid";
            case DECLINED:
                return "Station couldn't take it";
            default:
                return "Voided by the station";
        }
    }

    @NonNull
    @Override
    public String body(@NonNull StatusNotice notice) {
        String base = "Order " + notice.getOrderNumber() + " " + notice.getKind();
        if (notice.getRiderNote() != null) {
            base += " Rider: " + notice.getRiderNote();
        }
        if (notice.getDeclineReason() != null) {
            base += " " + notice.getDeclineReason()
                    + (notice.getDeclineNote() == null || notice.getDeclineNote().isEmpty()
                            ? "" : " (" + notice.getDeclineNote() + ")");
        }
        if (notice.isRefundedDemo()) {
            base += " Refunded (demo)";
        }
        return base;
    }
}
