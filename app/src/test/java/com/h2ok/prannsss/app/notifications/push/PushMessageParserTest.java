package com.h2ok.prannsss.app.notifications.push;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.h2ok.prannsss.app.domain.model.OrderStatus;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class PushMessageParserTest {

    private static Map<String, String> data(String kind, String orderId) {
        Map<String, String> map = new HashMap<>();
        if (kind != null) {
            map.put("kind", kind);
        }
        if (orderId != null) {
            map.put("orderId", orderId);
        }
        return map;
    }

    @Test
    public void parsesANewOrder() {
        Map<String, String> map = data("NEW_ORDER", "o1");
        map.put("orderNumber", "WR-0142");
        map.put("customerName", "Ana");
        map.put("title", "New order WR-0142");
        map.put("body", "2 x 5 gal");

        PushMessage message = PushMessageParser.parse(map);

        assertEquals(PushKind.NEW_ORDER, message.getKind());
        assertEquals("o1", message.getOrderId());
        assertEquals("WR-0142", message.getOrderNumber());
        assertEquals("Ana", message.getCustomerName());
        assertEquals("New order WR-0142", message.getTitle());
        assertEquals("2 x 5 gal", message.getBody());
        assertNull(message.getStatus());
    }

    @Test
    public void parsesAStatusMessage() {
        Map<String, String> map = data("ORDER_STATUS", "o1");
        map.put("status", "OUT_FOR_DELIVERY");

        PushMessage message = PushMessageParser.parse(map);

        assertEquals(PushKind.ORDER_STATUS, message.getKind());
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, message.getStatus());
    }

    @Test
    public void parsesCancelledWithoutStatus() {
        assertEquals(PushKind.ORDER_CANCELLED, PushMessageParser.parse(data("ORDER_CANCELLED", "o1")).getKind());
    }

    @Test
    public void nullOrEmptyDataIsIgnored() {
        assertNull(PushMessageParser.parse(null));
        assertNull(PushMessageParser.parse(new HashMap<>()));
    }

    @Test
    public void missingOrUnknownKindIsIgnored() {
        assertNull(PushMessageParser.parse(data(null, "o1")));
        assertNull(PushMessageParser.parse(data("SOMETHING_NEW", "o1")));
        assertNull(PushMessageParser.parse(data("", "o1")));
        assertNull(PushMessageParser.parse(data("new_order", "o1")));
    }

    @Test
    public void missingOrBlankOrderIdIsIgnored() {
        assertNull(PushMessageParser.parse(data("NEW_ORDER", null)));
        assertNull(PushMessageParser.parse(data("NEW_ORDER", "  ")));
    }

    @Test
    public void statusMessageWithMissingOrUnknownStatusIsIgnored() {
        assertNull(PushMessageParser.parse(data("ORDER_STATUS", "o1")));
        Map<String, String> unknown = data("ORDER_STATUS", "o1");
        unknown.put("status", "TELEPORTED");
        assertNull(PushMessageParser.parse(unknown));
        Map<String, String> blank = data("ORDER_STATUS", "o1");
        blank.put("status", " ");
        assertNull(PushMessageParser.parse(blank));
    }

    @Test
    public void unknownStatusOnAnOwnerKindIsHarmless() {
        Map<String, String> map = data("NEW_ORDER", "o1");
        map.put("status", "TELEPORTED");

        PushMessage message = PushMessageParser.parse(map);

        assertEquals(PushKind.NEW_ORDER, message.getKind());
        assertNull(message.getStatus());
    }

    @Test
    public void blankOptionalFieldsBecomeNull() {
        Map<String, String> map = data("NEW_ORDER", "o1");
        map.put("title", " ");
        map.put("body", "");
        map.put("orderNumber", " ");

        PushMessage message = PushMessageParser.parse(map);

        assertNull(message.getTitle());
        assertNull(message.getBody());
        assertNull(message.getOrderNumber());
    }

    @Test
    public void everyKindHasItsAudience() {
        assertEquals("owner", PushKind.NEW_ORDER.getAudience().wireValue());
        assertEquals("owner", PushKind.ORDER_CANCELLED.getAudience().wireValue());
        assertEquals("buyer", PushKind.ORDER_STATUS.getAudience().wireValue());
    }
}
