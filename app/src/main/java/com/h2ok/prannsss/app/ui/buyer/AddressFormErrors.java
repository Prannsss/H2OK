package com.h2ok.prannsss.app.ui.buyer;

import androidx.annotation.NonNull;

import java.util.Objects;

/** Which address fields are missing. Immutable. */
public final class AddressFormErrors {

    private static final AddressFormErrors NONE = new AddressFormErrors(false, false, false);

    private final boolean lineMissing;
    private final boolean barangayMissing;
    private final boolean cityMissing;

    /**
     * Creates the error summary.
     *
     * @param lineMissing true when the street line is blank
     * @param barangayMissing true when the barangay is blank
     * @param cityMissing true when the city is blank
     */
    public AddressFormErrors(boolean lineMissing, boolean barangayMissing, boolean cityMissing) {
        this.lineMissing = lineMissing;
        this.barangayMissing = barangayMissing;
        this.cityMissing = cityMissing;
    }

    /** Returns the summary with no errors. */
    @NonNull
    public static AddressFormErrors none() {
        return NONE;
    }

    /** Returns true when the street line is blank. */
    public boolean isLineMissing() {
        return lineMissing;
    }

    /** Returns true when the barangay is blank. */
    public boolean isBarangayMissing() {
        return barangayMissing;
    }

    /** Returns true when the city is blank. */
    public boolean isCityMissing() {
        return cityMissing;
    }

    /** Returns true when any field is missing. */
    public boolean hasErrors() {
        return lineMissing || barangayMissing || cityMissing;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AddressFormErrors)) {
            return false;
        }
        AddressFormErrors other = (AddressFormErrors) o;
        return lineMissing == other.lineMissing && barangayMissing == other.barangayMissing
                && cityMissing == other.cityMissing;
    }

    @Override
    public int hashCode() {
        return Objects.hash(lineMissing, barangayMissing, cityMissing);
    }

    @NonNull
    @Override
    public String toString() {
        return "AddressFormErrors{line=" + lineMissing + ", barangay=" + barangayMissing
                + ", city=" + cityMissing + '}';
    }
}
