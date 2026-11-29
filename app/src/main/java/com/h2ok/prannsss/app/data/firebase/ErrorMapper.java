package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.h2ok.prannsss.app.core.AppError;

/** Translates Firebase and JDK exceptions into {@link AppError}s. */
public final class ErrorMapper {

    private ErrorMapper() {
    }

    /**
     * Maps an exception to an app error. Never returns null.
     *
     * @param throwable the failure, may be null
     * @return the matching error
     */
    @NonNull
    public static AppError map(Throwable throwable) {
        if (throwable == null) {
            return AppError.of(AppError.Kind.UNKNOWN, "Unknown error");
        }
        String message = String.valueOf(throwable.getMessage());
        if (throwable instanceof FirebaseAuthRecentLoginRequiredException) {
            return new AppError(AppError.Kind.REQUIRES_RECENT_LOGIN, message, throwable);
        }
        if (throwable instanceof FirebaseNetworkException) {
            return new AppError(AppError.Kind.NETWORK, message, throwable);
        }
        if (throwable instanceof FirebaseAuthInvalidUserException) {
            return new AppError(AppError.Kind.NOT_SIGNED_IN, message, throwable);
        }
        if (throwable instanceof FirebaseAuthInvalidCredentialsException
                || throwable instanceof IllegalArgumentException) {
            return new AppError(AppError.Kind.INVALID_INPUT, message, throwable);
        }
        if (throwable instanceof FirebaseFirestoreException) {
            return new AppError(firestoreKind(((FirebaseFirestoreException) throwable).getCode()),
                    message, throwable);
        }
        return new AppError(AppError.Kind.UNKNOWN, message, throwable);
    }

    private static AppError.Kind firestoreKind(FirebaseFirestoreException.Code code) {
        switch (code) {
            case UNAVAILABLE:
            case DEADLINE_EXCEEDED:
                return AppError.Kind.NETWORK;
            case UNAUTHENTICATED:
                return AppError.Kind.NOT_SIGNED_IN;
            case PERMISSION_DENIED:
                return AppError.Kind.PERMISSION_DENIED;
            case NOT_FOUND:
                return AppError.Kind.NOT_FOUND;
            case CANCELLED:
                return AppError.Kind.CANCELLED;
            case INVALID_ARGUMENT:
            case OUT_OF_RANGE:
                return AppError.Kind.INVALID_INPUT;
            default:
                return AppError.Kind.UNKNOWN;
        }
    }
}
