package com.h2ok.prannsss.app.domain.order;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.data.fake.PlainNoticeTexts;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.VoidReason;

import org.junit.Test;

public class StatusNoticeTest {

    private final PlainNoticeTexts texts = new PlainNoticeTexts();

    private static Order delivery() {
        return HandlingFixtures.pending(Fulfilment.DELIVERY);
    }

    private static Order completed(Fulfilment fulfilment) {
        return HandlingFixtures.completedPaid(fulfilment);
    }

    @Test
    public void pendingAndCancelledNeedNoNotice() {
        assertNull(StatusNotice.of(delivery()));
        assertNull(StatusNotice.of(delivery().cancelled(HandlingFixtures.LATER)));
    }

    @Test
    public void everyBuyerVisibleStatusHasItsKind() {
        assertEquals(NoticeKind.ACCEPTED, StatusNotice.of(HandlingFixtures.at(delivery(), OrderStatus.ACCEPTED)).getKind());
        assertEquals(NoticeKind.PREPARING,
                StatusNotice.of(HandlingFixtures.at(delivery(), OrderStatus.PREPARING)).getKind());
        assertEquals(NoticeKind.OUT_FOR_DELIVERY,
                StatusNotice.of(HandlingFixtures.at(delivery(), OrderStatus.OUT_FOR_DELIVERY)).getKind());
        assertEquals(NoticeKind.READY_FOR_PICKUP, StatusNotice.of(HandlingFixtures.at(
                HandlingFixtures.pending(Fulfilment.PICKUP), OrderStatus.READY_FOR_PICKUP)).getKind());
        assertEquals(NoticeKind.COMPLETED_DELIVERED, StatusNotice.of(completed(Fulfilment.DELIVERY)).getKind());
        assertEquals(NoticeKind.COMPLETED_DELIVERED, StatusNotice.of(completed(Fulfilment.FETCH_REFILL)).getKind());
        assertEquals(NoticeKind.COMPLETED_PICKED_UP, StatusNotice.of(completed(Fulfilment.PICKUP)).getKind());
        assertEquals(NoticeKind.DECLINED,
                StatusNotice.of(delivery().declined(DeclineReason.NO_RIDER, null, HandlingFixtures.LATER)).getKind());
        assertEquals(NoticeKind.VOIDED, StatusNotice.of(completed(Fulfilment.DELIVERY)
                .voided(VoidReason.WRONG_ITEM, null, HandlingFixtures.LATER)).getKind());
    }

    @Test
    public void titlesMatchTheSpec() {
        assertEquals("Station said yes", title(HandlingFixtures.at(delivery(), OrderStatus.ACCEPTED)));
        assertEquals("Gallons being filled", title(HandlingFixtures.at(delivery(), OrderStatus.PREPARING)));
        assertEquals("On the way", title(HandlingFixtures.at(delivery(), OrderStatus.OUT_FOR_DELIVERY)));
        assertEquals("Ready at the station", title(HandlingFixtures.at(
                HandlingFixtures.pending(Fulfilment.PICKUP), OrderStatus.READY_FOR_PICKUP)));
        assertEquals("Delivered and paid", title(completed(Fulfilment.DELIVERY)));
        assertEquals("Picked up and paid", title(completed(Fulfilment.PICKUP)));
        assertEquals("Voided by the station", title(completed(Fulfilment.DELIVERY)
                .voided(VoidReason.OTHER, "oops", HandlingFixtures.LATER)));
    }

    private String title(Order order) {
        return texts.title(StatusNotice.of(order));
    }

    @Test
    public void riderNoteIsCarriedOnlyWhenOutForDelivery() {
        Order out = HandlingFixtures.at(delivery(), OrderStatus.OUT_FOR_DELIVERY).withRiderNote("Kuya Jun, blue motorbike");
        StatusNotice notice = StatusNotice.of(out);
        assertEquals("Kuya Jun, blue motorbike", notice.getRiderNote());
        assertTrue(texts.body(notice).contains("Kuya Jun, blue motorbike"));
        Order accepted = HandlingFixtures.at(delivery(), OrderStatus.ACCEPTED).withRiderNote("Kuya Jun");
        assertNull(StatusNotice.of(accepted).getRiderNote());
        assertNull(StatusNotice.of(HandlingFixtures.at(delivery(), OrderStatus.OUT_FOR_DELIVERY)).getRiderNote());
    }

    @Test
    public void declineCarriesTheReasonAndNote() {
        Order declined = delivery().declined(DeclineReason.OTHER, "Power outage", HandlingFixtures.LATER);
        StatusNotice notice = StatusNotice.of(declined);
        assertEquals(DeclineReason.OTHER, notice.getDeclineReason());
        assertEquals("Power outage", notice.getDeclineNote());
        assertFalse(notice.isRefundedDemo());
        assertEquals("Station couldn't take it", texts.title(notice));
        assertTrue(texts.body(notice).contains("Power outage"));
        StatusNotice stock = StatusNotice.of(delivery().declined(DeclineReason.OUT_OF_STOCK, null,
                HandlingFixtures.LATER));
        assertEquals(DeclineReason.OUT_OF_STOCK, stock.getDeclineReason());
        assertTrue(texts.body(stock).contains("OUT_OF_STOCK"));
    }

    @Test
    public void decliningADemoPaidOrderSaysRefundedDemo() {
        Order gcash = HandlingFixtures.pending(Fulfilment.DELIVERY, PaymentMethod.GCASH, 0)
                .declined(DeclineReason.STATION_CLOSED, null, HandlingFixtures.LATER);
        StatusNotice notice = StatusNotice.of(gcash);
        assertTrue(notice.isRefundedDemo());
        assertTrue(texts.body(notice).contains("Refunded (demo)"));
    }

    @Test
    public void toNotificationBuildsAnUnreadInboxEntryForTheOrder() {
        Order accepted = HandlingFixtures.at(delivery(), OrderStatus.ACCEPTED);
        BuyerNotification n = StatusNotice.of(accepted).toNotification(texts, HandlingFixtures.LATER);
        assertEquals("Station said yes", n.getTitle());
        assertEquals(accepted.getId(), n.getOrderId());
        assertEquals(BuyerNotification.NEW_ID, n.getId());
        assertFalse(n.isRead());
        assertEquals(HandlingFixtures.LATER, n.getCreatedAt());
        assertTrue(n.getBody().contains(accepted.getNumber().getValue()));
    }
}
