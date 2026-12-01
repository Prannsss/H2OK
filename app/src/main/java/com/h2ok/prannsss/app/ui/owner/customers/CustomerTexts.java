package com.h2ok.prannsss.app.ui.owner.customers;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.domain.customer.CreditStatus;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditAdjustReason;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.order.SlotRules;
import com.h2ok.prannsss.app.ui.components.StatusChip;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrderTexts;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Objects;

/** Maps customer enums and values to the text the customer screens show. Pure lookups. */
public final class CustomerTexts {

    private static final DateTimeFormatter DAY =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_AND_TIME =
            DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.ENGLISH);

    private CustomerTexts() {
    }

    /**
     * Picks the text of a message.
     *
     * @param message the message, required
     * @return a string resource id
     */
    @StringRes
    public static int message(@NonNull CustomerMessage message) {
        switch (Objects.requireNonNull(message, "message")) {
            case NEEDS_INTERNET:
                return R.string.error_needs_internet;
            case NOT_FOUND:
                return R.string.customers_error_not_found;
            case CUSTOMER_ADDED:
                return R.string.customers_message_added;
            case DETAILS_SAVED:
                return R.string.customers_message_details_saved;
            case PAYMENT_SAVED:
                return R.string.customers_message_payment_saved;
            case ADJUSTMENT_SAVED:
                return R.string.customers_message_adjustment_saved;
            case GALLONS_LENT:
                return R.string.customers_message_lent;
            case GALLONS_RETURNED:
                return R.string.customers_message_returned;
            case UTANG_CLOSED:
                return R.string.customers_message_closed;
            case LINKED:
                return R.string.customers_message_linked;
            case DEFAULT_LIMIT_SAVED:
                return R.string.customers_message_limit_saved;
            case AMOUNT_NOT_POSITIVE:
                return R.string.customers_error_amount_required;
            case AMOUNT_ZERO:
                return R.string.customers_error_adjust_zero;
            case NOTHING_OWED:
                return R.string.customers_error_nothing_owed;
            case OVER_BALANCE:
                return R.string.customers_error_over_balance;
            case BELOW_ZERO:
                return R.string.customers_error_below_zero;
            case REASON_REQUIRED:
                return R.string.customers_error_reason_required;
            case NOTE_REQUIRED:
                return R.string.customers_error_note_required;
            case NOTE_TOO_LONG:
                return R.string.customers_error_note_too_long;
            case QTY_NOT_POSITIVE:
                return R.string.customers_error_qty;
            case MORE_THAN_HELD:
                return R.string.customers_error_more_than_held;
            case BALANCE_NOT_ZERO:
                return R.string.customers_error_balance_not_zero;
            case ALREADY_CLOSED:
                return R.string.customers_error_already_closed;
            case NOT_A_MATCH:
                return R.string.customers_error_not_a_match;
            case ALREADY_LINKED:
                return R.string.customers_error_already_linked;
            case STATION_UNAVAILABLE:
                return R.string.customers_error_station;
            case CUSTOMER_REQUIRED:
                return R.string.customers_error_not_found;
            case SAVE_FAILED:
            default:
                return R.string.error_generic;
        }
    }

    /**
     * Picks the text under a field of the customer form.
     *
     * @param error the problem, required
     * @return a string resource id
     */
    @StringRes
    public static int formError(@NonNull CustomerFormError error) {
        switch (Objects.requireNonNull(error, "error")) {
            case NAME_REQUIRED:
                return R.string.customers_form_name_required;
            case NAME_TOO_LONG:
                return R.string.customers_form_name_too_long;
            case MOBILE_INVALID:
                return R.string.ph_mobile_invalid;
            case ADDRESS_TOO_LONG:
            case LANDMARK_TOO_LONG:
                return R.string.customers_form_text_too_long;
            case LIMIT_REQUIRED:
            default:
                return R.string.customers_form_limit_required;
        }
    }

    /**
     * Picks the label of the utang chip.
     *
     * @param status the status, required
     * @return a string resource id, or 0 when no chip shows (utang is fine)
     */
    @StringRes
    public static int statusLabel(@NonNull CreditStatus status) {
        switch (Objects.requireNonNull(status, "status")) {
            case NEAR:
                return R.string.customers_chip_near;
            case LIMIT:
                return R.string.customers_chip_limit;
            case CLOSED:
                return R.string.customers_chip_closed;
            case OFF:
                return R.string.customers_chip_off;
            case OK:
            default:
                return 0;
        }
    }

    /**
     * Picks the color of the utang chip.
     *
     * @param status the status, required
     * @return the tone
     */
    @NonNull
    public static StatusChip.Tone statusTone(@NonNull CreditStatus status) {
        switch (Objects.requireNonNull(status, "status")) {
            case NEAR:
                return StatusChip.Tone.WARNING;
            case LIMIT:
                return StatusChip.Tone.ERROR;
            case CLOSED:
            case OFF:
            case OK:
            default:
                return StatusChip.Tone.NEUTRAL;
        }
    }

    /**
     * Picks the label of an adjustment reason.
     *
     * @param reason the reason, required
     * @return a string resource id
     */
    @StringRes
    public static int reasonLabel(@NonNull CreditAdjustReason reason) {
        switch (Objects.requireNonNull(reason, "reason")) {
            case CORRECTION:
                return R.string.customers_reason_correction;
            case FORGIVEN:
                return R.string.customers_reason_forgiven;
            case RETURNED_ITEM:
                return R.string.customers_reason_returned_item;
            case OTHER:
            default:
                return R.string.customers_reason_other;
        }
    }

    /**
     * Writes a number of gallons, for example "1 gallon" or "3 gallons".
     *
     * @param context supplies the strings
     * @param count the number of gallons
     * @return the text
     */
    @NonNull
    public static String gallons(@NonNull Context context, int count) {
        return context.getResources().getQuantityString(R.plurals.customers_gallons, count, count);
    }

    /**
     * Returns the mobile number as shown everywhere, or a note when there is none.
     *
     * @param context supplies the strings
     * @param customer the customer, required
     * @return the text
     */
    @NonNull
    public static String mobile(@NonNull Context context, @NonNull Customer customer) {
        return customer.getMobile() == null ? context.getString(R.string.customers_no_mobile)
                : customer.getMobile().display();
    }

    /**
     * Writes a day, for example "Nov 3, 2026".
     *
     * @param at the moment, required
     * @return the date in the station's time zone
     */
    @NonNull
    public static String day(@NonNull Instant at) {
        return DAY.format(at.atZone(SlotRules.STATION_ZONE));
    }

    /**
     * Writes a day and time, for example "Nov 3, 2026 · 2:15 PM".
     *
     * @param at the moment, required
     * @return the date and time in the station's time zone
     */
    @NonNull
    public static String dayAndTime(@NonNull Instant at) {
        return DAY_AND_TIME.format(at.atZone(SlotRules.STATION_ZONE));
    }

    /**
     * Writes how long a customer has owed, for example "Since Nov 3, 2026 · 12 days".
     *
     * @param context supplies the strings
     * @param since when the balance went above zero
     * @param now the current moment
     * @return the text
     */
    @NonNull
    public static String owingSince(@NonNull Context context, @NonNull Instant since,
            @NonNull Instant now) {
        long days = Math.max(0L, ChronoUnit.DAYS.between(
                since.atZone(SlotRules.STATION_ZONE).toLocalDate(),
                now.atZone(SlotRules.STATION_ZONE).toLocalDate()));
        String age = days == 0L ? context.getString(R.string.customers_owing_today)
                : context.getResources().getQuantityString(R.plurals.customers_owing_days,
                        (int) days, (int) days);
        return context.getString(R.string.customers_owing_since, day(since), age);
    }

    /**
     * Describes a utang entry for the history list.
     *
     * @param context supplies the strings
     * @param entry the entry, required
     * @return the title, the detail line and the signed amount
     */
    @NonNull
    public static LedgerLine creditLine(@NonNull Context context, @NonNull CreditEntry entry) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(entry, "entry");
        String title;
        switch (entry.getType()) {
            case CHARGE:
                title = context.getString(R.string.customers_entry_charge);
                break;
            case PAYMENT:
                title = entry.getPaymentMethod() == null
                        ? context.getString(R.string.customers_entry_payment)
                        : context.getString(R.string.customers_entry_payment_method,
                                context.getString(OwnerOrderTexts.paymentMethodLabel(
                                        entry.getPaymentMethod())));
                break;
            case ADJUST:
            default:
                title = entry.getAdjustReason() == null
                        ? context.getString(R.string.customers_entry_adjustment)
                        : context.getString(R.string.customers_entry_adjustment_reason,
                                context.getString(reasonLabel(entry.getAdjustReason())));
                break;
        }
        StringBuilder detail = new StringBuilder(dayAndTime(entry.getAt()));
        appendDetail(detail, entry.getPaymentRef() == null ? null
                : context.getString(R.string.customers_entry_reference, entry.getPaymentRef()));
        appendDetail(detail, entry.getNote());
        long amount = entry.getAmountCentavos();
        return new LedgerLine(title, detail.toString(), PesoFormatter.formatWithSign(amount),
                amount < 0L ? LedgerLine.Tone.GOOD : LedgerLine.Tone.PLAIN);
    }

    /**
     * Describes a gallon entry for the history list.
     *
     * @param context supplies the strings
     * @param entry the entry, required
     * @return the title, the detail line and the signed number of gallons
     */
    @NonNull
    public static LedgerLine containerLine(@NonNull Context context, @NonNull ContainerEntry entry) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(entry, "entry");
        int delta = entry.getGallonsDelta();
        String title = context.getString(delta >= 0 ? R.string.customers_entry_lent
                : R.string.customers_entry_returned, gallons(context, Math.abs(delta)));
        StringBuilder detail = new StringBuilder(dayAndTime(entry.getAt()));
        appendDetail(detail, context.getString(delta >= 0 ? R.string.customers_entry_deposit_taken
                : R.string.customers_entry_deposit_refunded,
                PesoFormatter.format(entry.getDepositCentavos())));
        String sign = delta > 0 ? "+" : delta < 0 ? "−" : "";
        return new LedgerLine(title, detail.toString(), sign + Math.abs(delta),
                delta < 0 ? LedgerLine.Tone.GOOD : LedgerLine.Tone.PLAIN);
    }

    private static void appendDetail(StringBuilder detail, @Nullable String part) {
        if (part != null && !part.isEmpty()) {
            detail.append(" · ").append(part);
        }
    }

    /** One row of a history list. Immutable. */
    public static final class LedgerLine {

        /** How the amount is colored. */
        public enum Tone {
            /** Normal text. */
            PLAIN,
            /** Something that lowers what is owed or comes back. */
            GOOD
        }

        private final String title;
        private final String detail;
        private final String amount;
        private final Tone tone;

        LedgerLine(String title, String detail, String amount, Tone tone) {
            this.title = title;
            this.detail = detail;
            this.amount = amount;
            this.tone = tone;
        }

        /** Returns the first line. */
        @NonNull
        public String getTitle() {
            return title;
        }

        /** Returns the second line. */
        @NonNull
        public String getDetail() {
            return detail;
        }

        /** Returns the signed amount. */
        @NonNull
        public String getAmount() {
            return amount;
        }

        /** Returns how the amount is colored. */
        @NonNull
        public Tone getTone() {
            return tone;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof LedgerLine)) {
                return false;
            }
            LedgerLine other = (LedgerLine) o;
            return title.equals(other.title) && detail.equals(other.detail)
                    && amount.equals(other.amount) && tone == other.tone;
        }

        @Override
        public int hashCode() {
            return Objects.hash(title, detail, amount, tone);
        }

        @NonNull
        @Override
        public String toString() {
            return "LedgerLine{" + title + ", " + amount + '}';
        }
    }
}
