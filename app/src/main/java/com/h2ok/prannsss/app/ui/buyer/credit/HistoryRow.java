package com.h2ok.prannsss.app.ui.buyer.credit;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.ContainerEntryType;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.time.Instant;
import java.util.Objects;

/** One line of the buyer's utang or gallons history. Immutable. */
public final class HistoryRow {

    /** What happened. */
    public enum Kind {
        /** Utang taken on a sale. */
        CHARGE,
        /** Utang paid back. */
        PAYMENT,
        /** The owner corrected the balance. */
        ADJUST,
        /** Station gallons lent. */
        BORROWED,
        /** Station gallons returned. */
        RETURNED
    }

    private final String id;
    private final Kind kind;
    private final long amountCentavos;
    private final int gallons;
    private final Instant at;
    private final String note;
    private final PaymentMethod method;

    private HistoryRow(String id, Kind kind, long amountCentavos, int gallons, Instant at,
            String note, PaymentMethod method) {
        this.id = id;
        this.kind = kind;
        this.amountCentavos = amountCentavos;
        this.gallons = gallons;
        this.at = at;
        this.note = note;
        this.method = method;
    }

    /**
     * Makes a row of the utang ledger.
     *
     * @param entry the ledger entry
     * @return the row
     */
    @NonNull
    public static HistoryRow of(@NonNull CreditEntry entry) {
        Objects.requireNonNull(entry, "entry");
        Kind kind;
        switch (entry.getType()) {
            case CHARGE:
                kind = Kind.CHARGE;
                break;
            case PAYMENT:
                kind = Kind.PAYMENT;
                break;
            default:
                kind = Kind.ADJUST;
                break;
        }
        String note = entry.getNote();
        return new HistoryRow(entry.getId(), kind, entry.getAmountCentavos(), 0, entry.getAt(),
                note == null || note.isBlank() ? null : note, entry.getPaymentMethod());
    }

    /**
     * Makes a row of the gallons ledger.
     *
     * @param entry the container entry
     * @return the row
     */
    @NonNull
    public static HistoryRow of(@NonNull ContainerEntry entry) {
        Objects.requireNonNull(entry, "entry");
        boolean lend = entry.getType() == ContainerEntryType.LEND;
        return new HistoryRow(entry.getId(), lend ? Kind.BORROWED : Kind.RETURNED,
                entry.getDepositCentavos(), entry.getQty(), entry.getAt(), null, null);
    }

    /** Returns the entry id, used to keep list rows stable. */
    @NonNull
    public String getId() {
        return id;
    }

    /** Returns what happened. */
    @NonNull
    public Kind getKind() {
        return kind;
    }

    /**
     * Returns the amount: for utang rows the signed ledger amount (charges up, payments down), for
     * gallon rows the deposit paid or refunded.
     */
    public long getAmountCentavos() {
        return amountCentavos;
    }

    /** Returns the number of gallons of a gallons row, zero for utang rows. */
    public int getGallons() {
        return gallons;
    }

    /** Returns when it happened. */
    @NonNull
    public Instant getAt() {
        return at;
    }

    /** Returns the note, or null. */
    @Nullable
    public String getNote() {
        return note;
    }

    /** Returns how a payment was made, or null. */
    @Nullable
    public PaymentMethod getMethod() {
        return method;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof HistoryRow)) {
            return false;
        }
        HistoryRow other = (HistoryRow) o;
        return amountCentavos == other.amountCentavos && gallons == other.gallons
                && id.equals(other.id) && kind == other.kind && at.equals(other.at)
                && Objects.equals(note, other.note) && method == other.method;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, kind, amountCentavos, gallons, at, note, method);
    }

    @NonNull
    @Override
    public String toString() {
        return "HistoryRow{" + kind + ", " + amountCentavos + ", gallons=" + gallons + ", " + at + '}';
    }
}
