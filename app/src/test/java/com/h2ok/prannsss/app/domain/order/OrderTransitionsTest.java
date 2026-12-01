package com.h2ok.prannsss.app.domain.order;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Channel;

import org.junit.Test;

import java.util.List;

public class OrderTransitionsTest {

    private static Order at(Fulfilment fulfilment, OrderStatus status) {
        return HandlingFixtures.at(HandlingFixtures.pending(fulfilment), status);
    }

    private static Order completed(Fulfilment fulfilment) {
        return HandlingFixtures.completedPaid(fulfilment);
    }

    @Test
    public void ownerPathForDeliveryFollowsTheSpec() {
        assertEquals(List.of(OrderStatus.ACCEPTED, OrderStatus.DECLINED),
                OrderTransitions.allowedNext(at(Fulfilment.DELIVERY, OrderStatus.PENDING), Role.OWNER));
        assertEquals(List.of(OrderStatus.PREPARING),
                OrderTransitions.allowedNext(at(Fulfilment.DELIVERY, OrderStatus.ACCEPTED), Role.OWNER));
        assertEquals(List.of(OrderStatus.OUT_FOR_DELIVERY),
                OrderTransitions.allowedNext(at(Fulfilment.DELIVERY, OrderStatus.PREPARING), Role.OWNER));
        assertEquals(List.of(OrderStatus.COMPLETED),
                OrderTransitions.allowedNext(at(Fulfilment.DELIVERY, OrderStatus.OUT_FOR_DELIVERY), Role.OWNER));
        assertEquals(List.of(OrderStatus.VOIDED),
                OrderTransitions.allowedNext(completed(Fulfilment.DELIVERY), Role.OWNER));
    }

    @Test
    public void fetchAndRefillGoesOutForDeliveryToo() {
        assertEquals(List.of(OrderStatus.OUT_FOR_DELIVERY),
                OrderTransitions.allowedNext(at(Fulfilment.FETCH_REFILL, OrderStatus.PREPARING), Role.OWNER));
    }

    @Test
    public void pickupGoesToReadyForPickup() {
        assertEquals(List.of(OrderStatus.READY_FOR_PICKUP),
                OrderTransitions.allowedNext(at(Fulfilment.PICKUP, OrderStatus.PREPARING), Role.OWNER));
        assertEquals(List.of(OrderStatus.COMPLETED),
                OrderTransitions.allowedNext(at(Fulfilment.PICKUP, OrderStatus.READY_FOR_PICKUP), Role.OWNER));
    }

    @Test
    public void ownerCannotSkipOrGoBackOrUseTheOtherHandover() {
        Order accepted = at(Fulfilment.DELIVERY, OrderStatus.ACCEPTED);
        assertFalse(OrderTransitions.canMove(accepted, Role.OWNER, OrderStatus.OUT_FOR_DELIVERY));
        assertFalse(OrderTransitions.canMove(accepted, Role.OWNER, OrderStatus.COMPLETED));
        assertFalse(OrderTransitions.canMove(accepted, Role.OWNER, OrderStatus.PENDING));
        assertFalse(OrderTransitions.canMove(accepted, Role.OWNER, OrderStatus.DECLINED));
        assertFalse(OrderTransitions.canMove(at(Fulfilment.PICKUP, OrderStatus.PREPARING), Role.OWNER,
                OrderStatus.OUT_FOR_DELIVERY));
        assertFalse(OrderTransitions.canMove(at(Fulfilment.DELIVERY, OrderStatus.PREPARING), Role.OWNER,
                OrderStatus.READY_FOR_PICKUP));
        assertFalse(OrderTransitions.canMove(at(Fulfilment.DELIVERY, OrderStatus.PENDING), Role.OWNER,
                OrderStatus.PREPARING));
        assertFalse(OrderTransitions.canMove(at(Fulfilment.DELIVERY, OrderStatus.PENDING), Role.OWNER,
                OrderStatus.CANCELLED));
    }

    @Test
    public void finishedOrdersHaveNoOwnerMovesExceptVoidOfCompleted() {
        Order cancelled = HandlingFixtures.pending(Fulfilment.DELIVERY).cancelled(HandlingFixtures.LATER);
        assertTrue(OrderTransitions.allowedNext(cancelled, Role.OWNER).isEmpty());
        Order declined = HandlingFixtures.pending(Fulfilment.DELIVERY)
                .declined(com.h2ok.prannsss.app.domain.model.DeclineReason.NO_RIDER, null, HandlingFixtures.LATER);
        assertTrue(OrderTransitions.allowedNext(declined, Role.OWNER).isEmpty());
        Order voided = completed(Fulfilment.DELIVERY).voided(com.h2ok.prannsss.app.domain.model.VoidReason.WRONG_ITEM,
                null, HandlingFixtures.LATER);
        assertTrue(OrderTransitions.allowedNext(voided, Role.OWNER).isEmpty());
    }

    @Test
    public void buyerMayOnlyCancelAPendingOrder() {
        assertEquals(List.of(OrderStatus.CANCELLED),
                OrderTransitions.allowedNext(at(Fulfilment.DELIVERY, OrderStatus.PENDING), Role.BUYER));
        for (OrderStatus status : new OrderStatus[] {OrderStatus.ACCEPTED, OrderStatus.PREPARING,
                OrderStatus.OUT_FOR_DELIVERY}) {
            assertTrue(status + " must be closed to the buyer",
                    OrderTransitions.allowedNext(at(Fulfilment.DELIVERY, status), Role.BUYER).isEmpty());
        }
        assertTrue(OrderTransitions.allowedNext(completed(Fulfilment.DELIVERY), Role.BUYER).isEmpty());
        assertFalse(OrderTransitions.canMove(at(Fulfilment.DELIVERY, OrderStatus.PENDING), Role.BUYER,
                OrderStatus.ACCEPTED));
    }

    @Test
    public void everyStatusIsCoveredForBothActors() {
        for (Fulfilment fulfilment : Fulfilment.values()) {
            for (OrderStatus status : new OrderStatus[] {OrderStatus.PENDING, OrderStatus.ACCEPTED,
                    OrderStatus.PREPARING, OrderStatus.OUT_FOR_DELIVERY, OrderStatus.READY_FOR_PICKUP}) {
                Order order = at(fulfilment, status);
                for (Role role : Role.values()) {
                    for (OrderStatus next : OrderTransitions.allowedNext(order, role)) {
                        assertTrue(OrderTransitions.canMove(order, role, next));
                    }
                }
            }
        }
    }

    @Test
    public void walkInSaleCanOnlyBeVoidedByTheOwner() {
        Order walkIn = new Order.Builder().number(com.h2ok.prannsss.app.domain.model.OrderNumber.assigned(1))
                .channel(Channel.WALK_IN).fulfilment(Fulfilment.PICKUP).status(OrderStatus.COMPLETED)
                .paymentMethod(PaymentMethod.CASH).paymentStatus(PaymentStatus.PAID)
                .lines(List.of(com.h2ok.prannsss.app.domain.model.OrderLine.of(
                        com.h2ok.prannsss.app.domain.LineKind.ADDON, "cap", "Cap", 1, 500L)))
                .subtotalCentavos(500L).totalCentavos(500L).createdAt(HandlingFixtures.LATER)
                .statusHistory(List.of(new com.h2ok.prannsss.app.domain.model.StatusChange(OrderStatus.COMPLETED,
                        HandlingFixtures.LATER)))
                .build();
        assertEquals(List.of(OrderStatus.VOIDED), OrderTransitions.allowedNext(walkIn, Role.OWNER));
        assertTrue(OrderTransitions.allowedNext(walkIn, Role.BUYER).isEmpty());
        assertNull(OrderTransitions.primaryAction(walkIn));
        assertEquals(List.of(OrderAction.VOID), OrderTransitions.secondaryActions(walkIn));
    }

    @Test
    public void primaryActionPerStatus() {
        assertEquals(OrderAction.ACCEPT,
                OrderTransitions.primaryAction(at(Fulfilment.DELIVERY, OrderStatus.PENDING)));
        assertEquals(OrderAction.START_PREPARING,
                OrderTransitions.primaryAction(at(Fulfilment.DELIVERY, OrderStatus.ACCEPTED)));
        assertEquals(OrderAction.OUT_FOR_DELIVERY,
                OrderTransitions.primaryAction(at(Fulfilment.DELIVERY, OrderStatus.PREPARING)));
        assertEquals(OrderAction.OUT_FOR_DELIVERY,
                OrderTransitions.primaryAction(at(Fulfilment.FETCH_REFILL, OrderStatus.PREPARING)));
        assertEquals(OrderAction.READY_FOR_PICKUP,
                OrderTransitions.primaryAction(at(Fulfilment.PICKUP, OrderStatus.PREPARING)));
        assertEquals(OrderAction.COMPLETE,
                OrderTransitions.primaryAction(at(Fulfilment.DELIVERY, OrderStatus.OUT_FOR_DELIVERY)));
        assertEquals(OrderAction.COMPLETE,
                OrderTransitions.primaryAction(at(Fulfilment.PICKUP, OrderStatus.READY_FOR_PICKUP)));
        assertNull(OrderTransitions.primaryAction(completed(Fulfilment.DELIVERY)));
        assertNull(OrderTransitions.primaryAction(
                HandlingFixtures.pending(Fulfilment.DELIVERY).cancelled(HandlingFixtures.LATER)));
    }

    @Test
    public void secondaryActionsAreDeclineThenVoid() {
        assertEquals(List.of(OrderAction.DECLINE),
                OrderTransitions.secondaryActions(at(Fulfilment.DELIVERY, OrderStatus.PENDING)));
        assertTrue(OrderTransitions.secondaryActions(at(Fulfilment.DELIVERY, OrderStatus.PREPARING)).isEmpty());
        assertEquals(List.of(OrderAction.VOID), OrderTransitions.secondaryActions(completed(Fulfilment.PICKUP)));
        assertEquals(List.of(OrderAction.ACCEPT, OrderAction.DECLINE),
                OrderTransitions.ownerActions(at(Fulfilment.DELIVERY, OrderStatus.PENDING)));
        assertEquals(List.of(OrderAction.VOID), OrderTransitions.ownerActions(completed(Fulfilment.PICKUP)));
    }

    @Test
    public void actionsDeclareTargetsInputsAndConfirmation() {
        assertEquals(OrderStatus.ACCEPTED, OrderAction.ACCEPT.getTarget());
        assertEquals(RequiredInput.NONE, OrderAction.ACCEPT.getRequiredInput());
        assertEquals(RequiredInput.NONE, OrderAction.START_PREPARING.getRequiredInput());
        assertEquals(RequiredInput.NONE, OrderAction.OUT_FOR_DELIVERY.getRequiredInput());
        assertEquals(RequiredInput.NONE, OrderAction.READY_FOR_PICKUP.getRequiredInput());
        assertEquals(RequiredInput.DECLINE_REASON, OrderAction.DECLINE.getRequiredInput());
        assertEquals(RequiredInput.SETTLEMENT, OrderAction.COMPLETE.getRequiredInput());
        assertEquals(RequiredInput.VOID_REASON, OrderAction.VOID.getRequiredInput());
        assertEquals(OrderStatus.COMPLETED, OrderAction.COMPLETE.getTarget());
        assertTrue(OrderAction.DECLINE.needsConfirmation() && OrderAction.DECLINE.isDestructive());
        assertTrue(OrderAction.VOID.needsConfirmation() && OrderAction.VOID.isDestructive());
        assertTrue(OrderAction.COMPLETE.needsConfirmation());
        assertFalse(OrderAction.COMPLETE.isDestructive());
        assertFalse(OrderAction.ACCEPT.needsConfirmation());
    }

    @Test
    public void riderNoteOnlyForDeliveredOrdersInProgress() {
        assertFalse(OrderTransitions.canEditRiderNote(at(Fulfilment.DELIVERY, OrderStatus.PENDING)));
        assertTrue(OrderTransitions.canEditRiderNote(at(Fulfilment.DELIVERY, OrderStatus.ACCEPTED)));
        assertTrue(OrderTransitions.canEditRiderNote(at(Fulfilment.DELIVERY, OrderStatus.PREPARING)));
        assertTrue(OrderTransitions.canEditRiderNote(at(Fulfilment.FETCH_REFILL, OrderStatus.OUT_FOR_DELIVERY)));
        assertFalse(OrderTransitions.canEditRiderNote(at(Fulfilment.PICKUP, OrderStatus.PREPARING)));
        assertFalse(OrderTransitions.canEditRiderNote(completed(Fulfilment.DELIVERY)));
    }

    @Test
    public void handoverStatusFollowsFulfilment() {
        assertEquals(OrderStatus.READY_FOR_PICKUP, OrderTransitions.handoverStatus(Fulfilment.PICKUP));
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, OrderTransitions.handoverStatus(Fulfilment.DELIVERY));
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, OrderTransitions.handoverStatus(Fulfilment.FETCH_REFILL));
    }
}
