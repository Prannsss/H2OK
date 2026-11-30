package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

/** Thrown when a cart line refers to something the station does not currently offer. */
public final class NotOfferedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String refId;

    /**
     * Creates the exception.
     *
     * @param refId the offending price id ({@code sizeId_typeId}) or add-on id
     * @param message the reason
     */
    public NotOfferedException(@NonNull String refId, @NonNull String message) {
        super(message + ": " + refId);
        this.refId = refId;
    }

    /**
     * Returns the offending id.
     *
     * @return a price id or add-on id
     */
    @NonNull
    public String getRefId() {
        return refId;
    }
}
