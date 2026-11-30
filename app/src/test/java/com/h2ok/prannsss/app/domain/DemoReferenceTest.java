package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public class DemoReferenceTest {

    @Test
    public void gcashReferenceHasPrefixAndSixUppercaseAlphanumerics() {
        String ref = DemoReference.generate(PaymentMethod.GCASH, new Random(1));
        assertTrue(ref, ref.matches("GC-DEMO-[A-Z0-9]{6}"));
    }

    @Test
    public void mayaReferenceHasItsOwnPrefix() {
        String ref = DemoReference.generate(PaymentMethod.MAYA, new Random(1));
        assertTrue(ref, ref.matches("MY-DEMO-[A-Z0-9]{6}"));
    }

    @Test
    public void sameSeedGivesSameReference() {
        assertEquals(DemoReference.generate(PaymentMethod.GCASH, new Random(7)),
                DemoReference.generate(PaymentMethod.GCASH, new Random(7)));
    }

    @Test
    public void manyReferencesAreUnique() {
        Random random = new Random(2026);
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 2_000; i++) {
            assertTrue(seen.add(DemoReference.generate(PaymentMethod.GCASH, random)));
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void cashHasNoDemoReference() {
        DemoReference.generate(PaymentMethod.CASH, new Random(1));
    }

    @Test(expected = IllegalArgumentException.class)
    public void utangHasNoDemoReference() {
        DemoReference.generate(PaymentMethod.UTANG, new Random(1));
    }
}
