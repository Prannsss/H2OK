package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class CartTest {

    private static final CartLine ROUND_PURIFIED = CartLine.refill(SeedCatalog.ROUND5, SeedCatalog.PURIFIED, 1);
    private static final CartLine SLIM_MINERAL = CartLine.refill(SeedCatalog.SLIM5, SeedCatalog.MINERAL, 1);
    private static final CartLine CAP = CartLine.addon(SeedCatalog.CAP, 1);

    @Test
    public void emptyCartHasNoLines() {
        Cart cart = Cart.empty();
        assertTrue(cart.isEmpty());
        assertTrue(cart.lines().isEmpty());
        assertEquals(0, cart.totalCount());
        assertEquals(0, cart.countOf(CAP));
    }

    @Test
    public void addingTheSameProductIncrementsAndKeepsFirstAddOrder() {
        Cart cart = Cart.empty().add(ROUND_PURIFIED).add(CAP).add(ROUND_PURIFIED).add(SLIM_MINERAL);
        assertEquals(2, cart.countOf(ROUND_PURIFIED));
        assertEquals(1, cart.countOf(CAP));
        assertEquals(4, cart.totalCount());
        assertEquals(List.of(CartLine.refill(SeedCatalog.ROUND5, SeedCatalog.PURIFIED, 2), CAP, SLIM_MINERAL),
                cart.lines());
    }

    @Test
    public void addingALineWithCountAddsThatMany() {
        Cart cart = Cart.empty().add(CartLine.refill(SeedCatalog.ROUND5, SeedCatalog.PURIFIED, 3)).add(ROUND_PURIFIED);
        assertEquals(4, cart.countOf(ROUND_PURIFIED));
    }

    @Test
    public void decrementLowersAndRemovesAtZero() {
        Cart cart = Cart.empty().add(ROUND_PURIFIED).add(ROUND_PURIFIED).add(CAP);
        Cart one = cart.decrement(ROUND_PURIFIED);
        assertEquals(1, one.countOf(ROUND_PURIFIED));
        Cart none = one.decrement(ROUND_PURIFIED);
        assertEquals(0, none.countOf(ROUND_PURIFIED));
        assertEquals(List.of(CAP), none.lines());
    }

    @Test
    public void decrementOrRemoveOfMissingProductChangesNothing() {
        Cart cart = Cart.empty().add(CAP);
        assertSame(cart, cart.decrement(ROUND_PURIFIED));
        assertSame(cart, cart.remove(ROUND_PURIFIED));
    }

    @Test
    public void removeDropsTheWholeLineAndReAddGoesToTheEnd() {
        Cart cart = Cart.empty().add(ROUND_PURIFIED).add(ROUND_PURIFIED).add(CAP).remove(ROUND_PURIFIED);
        assertEquals(List.of(CAP), cart.lines());
        assertEquals(List.of(CAP, ROUND_PURIFIED), cart.add(ROUND_PURIFIED).lines());
    }

    @Test
    public void clearEmptiesTheCart() {
        assertTrue(Cart.empty().add(CAP).clear().isEmpty());
    }

    @Test
    public void cartIsImmutable() {
        Cart original = Cart.empty().add(CAP);
        Cart changed = original.add(ROUND_PURIFIED);
        assertEquals(1, original.lines().size());
        assertEquals(2, changed.lines().size());
        assertFalse(original.equals(changed));
    }

    @Test(expected = UnsupportedOperationException.class)
    public void linesAreNotModifiable() {
        Cart.empty().add(CAP).lines().clear();
    }

    @Test
    public void equalCartsAreEqual() {
        assertEquals(Cart.empty().add(CAP).add(ROUND_PURIFIED), Cart.empty().add(CAP).add(ROUND_PURIFIED));
    }

    @Test
    public void holdsAtMostSixDifferentProducts() {
        Cart cart = Cart.empty();
        for (int i = 0; i < Cart.MAX_LINES; i++) {
            CartLine line = CartLine.addon("addon" + i, 1);
            assertTrue(cart.canAdd(line));
            cart = cart.add(line);
        }
        assertFalse(cart.canAdd(CartLine.addon("addon6", 1)));
        assertTrue(cart.canAdd(CartLine.addon("addon0", 1)));
    }
}
