package com.h2ok.prannsss.app.domain.model;

/** The two kinds of signed-in users. The wire value is what Firestore stores. */
public enum Role {

    /** A customer who orders water. */
    BUYER("buyer"),

    /** The station owner, who runs the counter and the dashboard. */
    OWNER("owner");

    private final String wireValue;

    Role(String wireValue) {
        this.wireValue = wireValue;
    }

    /**
     * Returns the value stored in Firestore.
     *
     * @return {@code "buyer"} or {@code "owner"}
     */
    public String wireValue() {
        return wireValue;
    }

    /**
     * Converts a stored value back to a role.
     *
     * @param value the stored value, not null
     * @return the matching role
     * @throws NullPointerException if {@code value} is null
     * @throws IllegalArgumentException if the value is not a known role
     */
    public static Role fromWire(String value) {
        java.util.Objects.requireNonNull(value, "value");
        for (Role role : values()) {
            if (role.wireValue.equals(value)) {
                return role;
            }
        }
        throw new IllegalArgumentException("Unknown role: " + value);
    }
}
