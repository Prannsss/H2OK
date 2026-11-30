package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.content.DialogInterface;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.h2ok.prannsss.app.R;

import java.util.Objects;

/**
 * The one confirm dialog of the app. Dangerous or easy-to-mistap actions ask "Are you sure you
 * want to ...?" through it first; destructive ones show the confirm button in the error color.
 */
public final class ConfirmDialog {

    /** Called when the person confirms. */
    @FunctionalInterface
    public interface OnConfirmListener {
        /** Runs the confirmed action. */
        void onConfirm();
    }

    /** Called when the person cancels, by the button, the back key or a tap outside. */
    @FunctionalInterface
    public interface OnCancelListener {
        /** Reacts to the cancellation, for example by putting a switch back. */
        void onCancel();
    }

    private ConfirmDialog() {
    }

    /**
     * Starts building a dialog.
     *
     * @param context the context to show it in, normally an activity
     * @return the builder
     */
    @NonNull
    public static Builder with(@NonNull Context context) {
        return new Builder(Objects.requireNonNull(context, "context"));
    }

    /**
     * Asks "Discard your changes?" and runs the callback when the person agrees.
     *
     * @param context the context to show it in
     * @param onDiscard what to do when the changes are discarded
     * @return the dialog that is showing
     */
    @NonNull
    public static AlertDialog confirmDiscard(@NonNull Context context,
            @NonNull OnConfirmListener onDiscard) {
        return with(context)
                .title(R.string.confirm_discard_title)
                .message(R.string.confirm_discard_message)
                .confirmLabel(R.string.confirm_discard_action)
                .cancelLabel(R.string.confirm_keep_editing)
                .destructive(true)
                .onConfirm(onDiscard)
                .show();
    }

    /**
     * Shows a dialog for a ready spec.
     *
     * @param context the context to show it in
     * @param spec the texts and style
     * @param onConfirm called on confirm
     * @param onCancel called on cancel, may be null
     * @return the dialog that is showing
     */
    @NonNull
    public static AlertDialog show(@NonNull Context context, @NonNull ConfirmSpec spec,
            @NonNull OnConfirmListener onConfirm, @Nullable OnCancelListener onCancel) {
        Objects.requireNonNull(spec, "spec");
        Objects.requireNonNull(onConfirm, "onConfirm");
        AlertDialog dialog = new MaterialAlertDialogBuilder(
                Objects.requireNonNull(context, "context"))
                .setTitle(spec.getTitle())
                .setMessage(spec.getMessage())
                .setNegativeButton(spec.getCancelLabel(), (d, which) -> notifyCancel(onCancel))
                .setPositiveButton(spec.getConfirmLabel(), (d, which) -> onConfirm.onConfirm())
                .setOnCancelListener((DialogInterface d) -> notifyCancel(onCancel))
                .create();
        if (spec.isDestructive()) {
            dialog.setOnShowListener(d -> {
                Button button = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
                button.setTextColor(MaterialColors.getColor(button,
                        androidx.appcompat.R.attr.colorError));
            });
        }
        dialog.show();
        return dialog;
    }

    private static void notifyCancel(@Nullable OnCancelListener onCancel) {
        if (onCancel != null) {
            onCancel.onCancel();
        }
    }

    /** Collects the texts of a dialog from string resources and shows it. */
    public static final class Builder {
        private final Context context;
        private final ConfirmSpec.Builder spec = ConfirmSpec.builder();
        private OnConfirmListener onConfirm;
        private OnCancelListener onCancel;

        private Builder(Context context) {
            this.context = context;
            spec.cancelLabel(context.getString(R.string.action_cancel));
        }

        /**
         * Sets the title to "Are you sure you want to {action}?".
         *
         * @param actionPhrase a phrase such as "sign out", may take format arguments
         * @param args the format arguments of the phrase
         * @return this builder
         */
        @NonNull
        public Builder action(@StringRes int actionPhrase, @NonNull Object... args) {
            String phrase = context.getString(actionPhrase, args);
            spec.title(ConfirmSpec.titleFor(context.getString(R.string.confirm_title_pattern),
                    phrase));
            return this;
        }

        /** Sets the title from a string resource. */
        @NonNull
        public Builder title(@StringRes int title) {
            spec.title(context.getString(title));
            return this;
        }

        /** Sets the message from a string resource with optional format arguments. */
        @NonNull
        public Builder message(@StringRes int message, @NonNull Object... args) {
            spec.message(context.getString(message, args));
            return this;
        }

        /** Sets the message text. */
        @NonNull
        public Builder message(@NonNull String message) {
            spec.message(message);
            return this;
        }

        /** Sets the confirm button label. */
        @NonNull
        public Builder confirmLabel(@StringRes int label) {
            spec.confirmLabel(context.getString(label));
            return this;
        }

        /** Sets the cancel button label; "Cancel" by default. */
        @NonNull
        public Builder cancelLabel(@StringRes int label) {
            spec.cancelLabel(context.getString(label));
            return this;
        }

        /** Marks the action destructive: the confirm button turns the error color. */
        @NonNull
        public Builder destructive(boolean destructive) {
            spec.destructive(destructive);
            return this;
        }

        /** Sets what runs on confirm. */
        @NonNull
        public Builder onConfirm(@NonNull OnConfirmListener listener) {
            this.onConfirm = listener;
            return this;
        }

        /** Sets what runs on cancel. */
        @NonNull
        public Builder onCancel(@Nullable OnCancelListener listener) {
            this.onCancel = listener;
            return this;
        }

        /**
         * Shows the dialog.
         *
         * @return the dialog that is showing
         */
        @NonNull
        public AlertDialog show() {
            return ConfirmDialog.show(context, spec.build(), onConfirm, onCancel);
        }
    }
}
