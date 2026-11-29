package com.h2ok.prannsss.app.ui.auth;

import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.ui.buyer.BuyerActivity;
import com.h2ok.prannsss.app.ui.owner.OwnerActivity;

import java.util.Objects;

/** Builds and starts the screen for an {@link AuthDestination}, always as a fresh task. */
public final class AuthRouter {

    private AuthRouter() {
    }

    /**
     * Builds the intent for a destination, with new-task and clear-task flags.
     *
     * @param context any context
     * @param destination where to go
     * @return the intent
     */
    @NonNull
    public static Intent intentFor(@NonNull Context context, @NonNull AuthDestination destination) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(destination, "destination");
        Intent intent;
        switch (destination) {
            case BUYER_HOME:
                intent = new Intent(context, BuyerActivity.class);
                break;
            case OWNER_HOME:
                intent = new Intent(context, OwnerActivity.class);
                break;
            default:
                intent = new Intent(context, AuthActivity.class)
                        .putExtra(AuthActivity.EXTRA_START, destination.name());
                break;
        }
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    /**
     * Starts the screen for a destination, replacing the current task.
     *
     * @param context the launching context
     * @param destination where to go
     */
    public static void launch(@NonNull Context context, @NonNull AuthDestination destination) {
        context.startActivity(intentFor(context, destination));
    }
}
