package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.Nullable;

import java.util.Objects;

/** A delivery address saved by a buyer. Immutable; create with {@link #builder()}. */
public final class Address {

    private final String id;
    private final String line;
    private final String barangay;
    private final String city;
    private final String landmark;
    private final boolean isDefault;

    private Address(Builder b) {
        this.id = b.id;
        this.line = b.line.trim();
        this.barangay = b.barangay.trim();
        this.city = b.city.trim();
        this.landmark = b.landmark.trim();
        this.isDefault = b.isDefault;
    }

    /**
     * Starts a new builder.
     *
     * @return an empty builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns a builder pre-filled with this address.
     *
     * @return a builder copy
     */
    public Builder toBuilder() {
        return new Builder()
                .id(id)
                .line(line)
                .barangay(barangay)
                .city(city)
                .landmark(landmark)
                .isDefault(isDefault);
    }

    /**
     * Returns a copy with the default flag changed.
     *
     * @param value true to make this the default address
     * @return a new address
     */
    public Address withDefault(boolean value) {
        return toBuilder().isDefault(value).build();
    }

    /**
     * Returns the Firestore document id, or null for an address not saved yet.
     *
     * @return the id, nullable
     */
    @Nullable
    public String getId() {
        return id;
    }

    /**
     * Returns the house, block or street line.
     *
     * @return e.g. {@code Blk 4 Lot 12}
     */
    public String getLine() {
        return line;
    }

    /**
     * Returns the barangay.
     *
     * @return the barangay name
     */
    public String getBarangay() {
        return barangay;
    }

    /**
     * Returns the city or municipality.
     *
     * @return the city name
     */
    public String getCity() {
        return city;
    }

    /**
     * Returns the landmark, which may be empty.
     *
     * @return e.g. {@code blue gate by the sari-sari store}, never null
     */
    public String getLandmark() {
        return landmark;
    }

    /**
     * Tells whether this is the buyer's default address.
     *
     * @return true for the default address
     */
    public boolean isDefault() {
        return isDefault;
    }

    /**
     * Joins the parts into one line for display.
     *
     * @return e.g. {@code Blk 4 Lot 12, Mabolo, Cebu City}
     */
    public String singleLine() {
        return line + ", " + barangay + ", " + city;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Address)) {
            return false;
        }
        Address other = (Address) o;
        return isDefault == other.isDefault
                && Objects.equals(id, other.id)
                && line.equals(other.line)
                && barangay.equals(other.barangay)
                && city.equals(other.city)
                && landmark.equals(other.landmark);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, line, barangay, city, landmark, isDefault);
    }

    @Override
    public String toString() {
        return "Address{" + singleLine() + (landmark.isEmpty() ? "" : ", " + landmark)
                + (isDefault ? ", default" : "") + "}";
    }

    /** Builder for {@link Address}. Required fields are checked in {@link #build()}. */
    public static final class Builder {

        private String id;
        private String line = "";
        private String barangay = "";
        private String city = "";
        private String landmark = "";
        private boolean isDefault;

        private Builder() {
        }

        /**
         * Sets the document id.
         *
         * @param value the id, or null for a new address
         * @return this builder
         */
        public Builder id(@Nullable String value) {
            this.id = value;
            return this;
        }

        /**
         * Sets the house, block or street line.
         *
         * @param value the line, required
         * @return this builder
         */
        public Builder line(String value) {
            this.line = Objects.requireNonNull(value, "line");
            return this;
        }

        /**
         * Sets the barangay.
         *
         * @param value the barangay, required
         * @return this builder
         */
        public Builder barangay(String value) {
            this.barangay = Objects.requireNonNull(value, "barangay");
            return this;
        }

        /**
         * Sets the city.
         *
         * @param value the city, required
         * @return this builder
         */
        public Builder city(String value) {
            this.city = Objects.requireNonNull(value, "city");
            return this;
        }

        /**
         * Sets the landmark.
         *
         * @param value the landmark, may be empty
         * @return this builder
         */
        public Builder landmark(String value) {
            this.landmark = Objects.requireNonNull(value, "landmark");
            return this;
        }

        /**
         * Sets the default flag.
         *
         * @param value true for the default address
         * @return this builder
         */
        public Builder isDefault(boolean value) {
            this.isDefault = value;
            return this;
        }

        /**
         * Builds the address.
         *
         * @return the immutable address
         * @throws IllegalArgumentException if line, barangay or city is blank
         */
        public Address build() {
            requireText(line, "line");
            requireText(barangay, "barangay");
            requireText(city, "city");
            return new Address(this);
        }

        private static void requireText(String value, String field) {
            if (value.trim().isEmpty()) {
                throw new IllegalArgumentException(field + " must not be blank");
            }
        }
    }
}
