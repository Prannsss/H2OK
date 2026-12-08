package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Role;

/** The kinds of push message the worker sends. The names are the wire values of the {@code kind} key. */
public enum PushKind {

    /** The owner has a new order to accept. */
    NEW_ORDER(Role.OWNER),

    /** The buyer cancelled an order the owner may already have seen. */
    ORDER_CANCELLED(Role.OWNER),

    /** The status of the buyer's order changed. */
    ORDER_STATUS(Role.BUYER);

    private final Role audience;

    PushKind(Role audience) {
        this.audience = audience;
    }

    /**
     * Returns the role of the person this kind is meant for.
     *
     * @return the owner or the buyer role
     */
    @NonNull
    public Role getAudience() {
        return audience;
    }

    /**
     * Finds a kind by its wire value.
     *
     * @param value the text of the {@code kind} key, may be null
     * @return the kind, or null when the text is missing or unknown
     */
    @Nullable
    public static PushKind fromWire(@Nullable String value) {
        if (value == null) {
            return null;
        }
        for (PushKind kind : values()) {
            if (kind.name().equals(value.trim())) {
                return kind;
            }
        }
        return null;
    }
}
