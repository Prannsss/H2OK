package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;

import java.util.Objects;

/** Immutable per-container fees and the gallon deposit, in centavos. */
public final class Fees {

    private final long deliveryPerContainerCentavos;
    private final long fetchPerContainerCentavos;
    private final long depositPerGallonCentavos;

    private Fees(long delivery, long fetch, long deposit) {
        this.deliveryPerContainerCentavos = delivery;
        this.fetchPerContainerCentavos = fetch;
        this.depositPerGallonCentavos = deposit;
    }

    /**
     * Creates fees.
     *
     * @param deliveryPerContainerCentavos delivery fee per container, zero or more
     * @param fetchPerContainerCentavos Fetch and Refill fee per container, zero or more
     * @param depositPerGallonCentavos deposit per borrowed gallon, zero or more
     * @return the fees
     * @throws IllegalArgumentException if an amount is negative
     */
    @NonNull
    public static Fees of(long deliveryPerContainerCentavos, long fetchPerContainerCentavos,
            long depositPerGallonCentavos) {
        requireNotNegative(deliveryPerContainerCentavos, "deliveryPerContainerCentavos");
        requireNotNegative(fetchPerContainerCentavos, "fetchPerContainerCentavos");
        requireNotNegative(depositPerGallonCentavos, "depositPerGallonCentavos");
        return new Fees(deliveryPerContainerCentavos, fetchPerContainerCentavos, depositPerGallonCentavos);
    }

    /**
     * Reads the fees from the station settings.
     *
     * @param settings the settings, required
     * @return the fees
     */
    @NonNull
    public static Fees from(@NonNull StationSettings settings) {
        Objects.requireNonNull(settings, "settings");
        return of(settings.getDeliveryFeeCentavos(), settings.getFetchFeeCentavos(),
                settings.getDepositCentavos());
    }

    private static void requireNotNegative(long value, String name) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must be >= 0: " + value);
        }
    }

    /**
     * Returns the delivery fee per container.
     *
     * @return centavos
     */
    public long getDeliveryPerContainerCentavos() {
        return deliveryPerContainerCentavos;
    }

    /**
     * Returns the Fetch and Refill fee per container.
     *
     * @return centavos
     */
    public long getFetchPerContainerCentavos() {
        return fetchPerContainerCentavos;
    }

    /**
     * Returns the deposit per borrowed gallon.
     *
     * @return centavos
     */
    public long getDepositPerGallonCentavos() {
        return depositPerGallonCentavos;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Fees)) {
            return false;
        }
        Fees other = (Fees) o;
        return deliveryPerContainerCentavos == other.deliveryPerContainerCentavos
                && fetchPerContainerCentavos == other.fetchPerContainerCentavos
                && depositPerGallonCentavos == other.depositPerGallonCentavos;
    }

    @Override
    public int hashCode() {
        return Objects.hash(deliveryPerContainerCentavos, fetchPerContainerCentavos, depositPerGallonCentavos);
    }

    @Override
    public String toString() {
        return "Fees{delivery=" + deliveryPerContainerCentavos + ", fetch=" + fetchPerContainerCentavos
                + ", deposit=" + depositPerGallonCentavos + '}';
    }
}
