package com.h2ok.prannsss.app.ui.components;

import androidx.annotation.NonNull;

import java.util.Locale;
import java.util.Objects;

/**
 * Immutable description of a confirm dialog: the texts to show and whether the confirm action is
 * destructive (shown in the error color).
 */
public final class ConfirmSpec {

    private final String title;
    private final String message;
    private final String confirmLabel;
    private final String cancelLabel;
    private final boolean destructive;

    private ConfirmSpec(@NonNull Builder builder) {
        this.title = requireText(builder.title, "title");
        this.message = requireText(builder.message, "message");
        this.confirmLabel = requireText(builder.confirmLabel, "confirmLabel");
        this.cancelLabel = requireText(builder.cancelLabel, "cancelLabel");
        this.destructive = builder.destructive;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.trim().isEmpty()) {
            throw new IllegalArgumentException("A confirm dialog needs a non-empty " + name);
        }
        return value;
    }

    /** Returns a new builder. */
    @NonNull
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Formats the title "Are you sure you want to ...?" from a pattern and an action phrase.
     *
     * @param pattern the title pattern with one {@code %1$s}
     * @param action the action phrase, for example "sign out"
     * @return the title
     */
    @NonNull
    public static String titleFor(@NonNull String pattern, @NonNull String action) {
        Objects.requireNonNull(pattern, "pattern");
        Objects.requireNonNull(action, "action");
        return String.format(Locale.ENGLISH, pattern, action);
    }

    /** Returns the dialog title. */
    @NonNull
    public String getTitle() {
        return title;
    }

    /** Returns the explanation under the title. */
    @NonNull
    public String getMessage() {
        return message;
    }

    /** Returns the label of the confirming button. */
    @NonNull
    public String getConfirmLabel() {
        return confirmLabel;
    }

    /** Returns the label of the cancelling button. */
    @NonNull
    public String getCancelLabel() {
        return cancelLabel;
    }

    /** Returns true when the confirm button should use the error color. */
    public boolean isDestructive() {
        return destructive;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ConfirmSpec)) {
            return false;
        }
        ConfirmSpec other = (ConfirmSpec) o;
        return destructive == other.destructive && title.equals(other.title)
                && message.equals(other.message) && confirmLabel.equals(other.confirmLabel)
                && cancelLabel.equals(other.cancelLabel);
    }

    @Override
    public int hashCode() {
        return Objects.hash(title, message, confirmLabel, cancelLabel, destructive);
    }

    @NonNull
    @Override
    public String toString() {
        return "ConfirmSpec{" + title + " | " + message + " | " + confirmLabel + "/"
                + cancelLabel + ", destructive=" + destructive + '}';
    }

    /** Builds a {@link ConfirmSpec}. */
    public static final class Builder {
        private String title;
        private String message;
        private String confirmLabel;
        private String cancelLabel;
        private boolean destructive;

        private Builder() {
        }

        /** Sets the title. */
        @NonNull
        public Builder title(@NonNull String title) {
            this.title = title;
            return this;
        }

        /** Sets the message. */
        @NonNull
        public Builder message(@NonNull String message) {
            this.message = message;
            return this;
        }

        /** Sets the confirm button label. */
        @NonNull
        public Builder confirmLabel(@NonNull String confirmLabel) {
            this.confirmLabel = confirmLabel;
            return this;
        }

        /** Sets the cancel button label. */
        @NonNull
        public Builder cancelLabel(@NonNull String cancelLabel) {
            this.cancelLabel = cancelLabel;
            return this;
        }

        /** Sets whether the confirm action is destructive. */
        @NonNull
        public Builder destructive(boolean destructive) {
            this.destructive = destructive;
            return this;
        }

        /**
         * Builds the spec.
         *
         * @return the spec
         * @throws NullPointerException when a text is missing
         * @throws IllegalArgumentException when a text is blank
         */
        @NonNull
        public ConfirmSpec build() {
            return new ConfirmSpec(this);
        }
    }
}
