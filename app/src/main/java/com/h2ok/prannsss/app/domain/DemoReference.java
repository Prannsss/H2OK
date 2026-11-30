package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.util.Objects;
import java.util.Random;

/** Makes mock payment references for the demo GCash and Maya payments, such as {@code GC-DEMO-4F7K2Q}. */
public final class DemoReference {

    private static final String GCASH_PREFIX = "GC-DEMO-";
    private static final String MAYA_PREFIX = "MY-DEMO-";
    private static final int SUFFIX_LENGTH = 6;
    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    private DemoReference() {
    }

    /**
     * Generates a reference.
     *
     * @param method GCASH or MAYA, required
     * @param random the source of randomness, required (use a seeded one in tests)
     * @return {@code GC-DEMO-} or {@code MY-DEMO-} plus six uppercase letters or digits
     * @throws IllegalArgumentException if the method is not a demo e-wallet
     */
    @NonNull
    public static String generate(@NonNull PaymentMethod method, @NonNull Random random) {
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(random, "random");
        String prefix;
        switch (method) {
            case GCASH:
                prefix = GCASH_PREFIX;
                break;
            case MAYA:
                prefix = MAYA_PREFIX;
                break;
            default:
                throw new IllegalArgumentException("Only GCash and Maya have demo references: " + method);
        }
        StringBuilder out = new StringBuilder(prefix);
        for (int i = 0; i < SUFFIX_LENGTH; i++) {
            out.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return out.toString();
    }
}
