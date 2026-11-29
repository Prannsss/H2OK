package com.h2ok.prannsss.app.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/** An immutable, UI-safe description of why an operation failed. Carries no Firebase types. */
public final class AppError {

    /** The broad category of a failure; ViewModels map it to a user message. */
    public enum Kind {
        /** No internet or the server could not be reached. */
        NETWORK,
        /** The action needs a signed-in user. */
        NOT_SIGNED_IN,
        /** The server rules refused the action. */
        PERMISSION_DENIED,
        /** The requested data does not exist. */
        NOT_FOUND,
        /** The user or the system cancelled the action. */
        CANCELLED,
        /** The input was rejected as invalid. */
        INVALID_INPUT,
        /** Firebase needs a fresh sign-in before this sensitive action. */
        REQUIRES_RECENT_LOGIN,
        /** Anything else. */
        UNKNOWN
    }

    private final Kind kind;
    private final String message;
    private final Throwable cause;

    /**
     * Creates an error.
     *
     * @param kind the category, not null
     * @param message a short developer-readable message, not null
     * @param cause the underlying exception, or null
     */
    public AppError(@NonNull Kind kind, @NonNull String message, @Nullable Throwable cause) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.message = Objects.requireNonNull(message, "message");
        this.cause = cause;
    }

    /**
     * Creates an error without a cause.
     *
     * @param kind the category, not null
     * @param message a short message, not null
     * @return the error
     */
    @NonNull
    public static AppError of(@NonNull Kind kind, @NonNull String message) {
        return new AppError(kind, message, null);
    }

    /**
     * Returns the category.
     *
     * @return the kind
     */
    @NonNull
    public Kind getKind() {
        return kind;
    }

    /**
     * Returns the short message.
     *
     * @return the message
     */
    @NonNull
    public String getMessage() {
        return message;
    }

    /**
     * Returns the underlying exception.
     *
     * @return the cause, or null
     */
    @Nullable
    public Throwable getCause() {
        return cause;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AppError)) {
            return false;
        }
        AppError other = (AppError) o;
        return kind == other.kind && message.equals(other.message)
                && Objects.equals(cause, other.cause);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, message, cause);
    }

    @NonNull
    @Override
    public String toString() {
        return "AppError{" + kind + ", " + message + "}";
    }
}
