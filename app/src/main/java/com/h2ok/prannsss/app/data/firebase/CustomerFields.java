package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.firestore.FieldValue;
import com.h2ok.prannsss.app.domain.customer.CustomerChange;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.ContainerEntryType;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Builds the customer-document fields that go with a ledger entry. The Security Rules accept a
 * change of {@code balance} only when {@code lastLedgerId} names a new {@code creditLedger} entry of
 * the same commit whose amount equals the change, and a change of {@code gallonsHeld} or
 * {@code depositHeld} only with a new {@code containerLedger} entry named by {@code lastContainerId}.
 * Every writer therefore builds those fields here, so the rule and the app stay in step. Stateless.
 */
final class CustomerFields {

    private CustomerFields() {
    }

    /**
     * Adds the balance increment, the pointer to its ledger entry and the owing-since bookkeeping.
     * A charge always deletes {@code utangClosedAt} (a closed utang reopens). When the customer
     * before the change is known, {@code owingSince} is set when the balance goes from 0 to above 0
     * and cleared when it reaches 0 ({@link Customer#withBalanceChange} semantics); when it is not
     * known it is left alone.
     *
     * @param fields the map to add to
     * @param deltaCentavos the signed balance change, 0 adds nothing
     * @param before the customer before the change, or null when not known
     * @param now the time of the change
     * @param ledgerId the id of the credit ledger entry written in the same commit
     */
    static void balanceChange(@NonNull Map<String, Object> fields, long deltaCentavos,
            @Nullable Customer before, @NonNull Instant now, @NonNull String ledgerId) {
        Objects.requireNonNull(fields, "fields");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(ledgerId, "ledgerId");
        if (deltaCentavos == 0L) {
            return;
        }
        fields.put(FirestorePaths.BALANCE, FieldValue.increment(deltaCentavos));
        fields.put(FirestorePaths.LAST_LEDGER_ID, ledgerId);
        if (deltaCentavos > 0L) {
            fields.put(FirestorePaths.UTANG_CLOSED_AT, FieldValue.delete());
        }
        if (before == null) {
            return;
        }
        Instant since = before.withBalanceChange(deltaCentavos, now).getOwingSince();
        if (since == null && before.getOwingSince() != null) {
            fields.put(FirestorePaths.OWING_SINCE, FieldValue.delete());
        } else if (since != null && !since.equals(before.getOwingSince())) {
            fields.put(FirestorePaths.OWING_SINCE, FieldCodec.timestamp(since));
        }
    }

    /**
     * Adds the gallons and deposit increments and the pointer to their ledger entry.
     *
     * @param fields the map to add to
     * @param gallonsDelta the signed change of gallons held
     * @param depositDeltaCentavos the signed change of deposit held
     * @param containerId the id of the container ledger entry written in the same commit
     */
    static void containerChange(@NonNull Map<String, Object> fields, int gallonsDelta,
            long depositDeltaCentavos, @NonNull String containerId) {
        Objects.requireNonNull(fields, "fields");
        Objects.requireNonNull(containerId, "containerId");
        if (gallonsDelta == 0 && depositDeltaCentavos == 0L) {
            return;
        }
        if (gallonsDelta != 0) {
            fields.put(FirestorePaths.GALLONS_HELD, FieldValue.increment((long) gallonsDelta));
        }
        if (depositDeltaCentavos != 0L) {
            fields.put(FirestorePaths.DEPOSIT_HELD, FieldValue.increment(depositDeltaCentavos));
        }
        fields.put(FirestorePaths.LAST_CONTAINER_ID, containerId);
    }

    /**
     * Checks that a change can be saved onto the customer as it is stored now.
     *
     * @param fresh the customer read from the server
     * @param change what a domain builder built
     * @return null when it can be saved, otherwise a short reason
     */
    @Nullable
    static String problem(@NonNull Customer fresh, @NonNull CustomerChange change) {
        Objects.requireNonNull(fresh, "fresh");
        Objects.requireNonNull(change, "change");
        if (change.getCreditEntries().size() > 1 || change.getContainerEntries().size() > 1) {
            return "A change can have at most one utang entry and one gallon entry";
        }
        long credit = 0L;
        for (CreditEntry e : change.getCreditEntries()) {
            credit = Math.addExact(credit, e.getAmountCentavos());
        }
        if (credit != change.getBalanceDeltaCentavos()) {
            return "The utang entries do not add up to the balance change";
        }
        int gallons = 0;
        long deposit = 0L;
        for (ContainerEntry e : change.getContainerEntries()) {
            boolean lend = e.getType() == ContainerEntryType.LEND;
            gallons += e.getGallonsDelta();
            deposit = Math.addExact(deposit, lend ? e.getDepositCentavos() : -e.getDepositCentavos());
        }
        if (gallons != change.getGallonsDelta() || deposit != change.getDepositDeltaCentavos()) {
            return "The gallon entries do not add up to the gallons and deposit change";
        }
        if (fresh.getBalanceCentavos() + change.getBalanceDeltaCentavos() < 0L) {
            return "This would take the balance below zero";
        }
        if (fresh.getGallonsHeld() + change.getGallonsDelta() < 0) {
            return "The customer holds fewer gallons than that";
        }
        if (fresh.getDepositHeldCentavos() + change.getDepositDeltaCentavos() < 0L) {
            return "The customer holds less deposit than that";
        }
        boolean takesBack = change.getGallonsDelta() < 0;
        if (takesBack && (fresh.getGallonsHeld() != change.getBefore().getGallonsHeld()
                || fresh.getDepositHeldCentavos() != change.getBefore().getDepositHeldCentavos())) {
            return "The gallons held changed since this was opened. Open the customer again";
        }
        if (fresh.isLinked() && !change.getAfter().isLinked()) {
            return "This record was already linked into another customer";
        }
        return null;
    }

    /**
     * Returns every customer field a change writes: increments, pointers, owing since, utang closed
     * and (for a link) {@code linkedInto}.
     *
     * @param fresh the customer read from the server
     * @param change a change that passed {@link #problem}
     * @param now the time of the change
     * @param ledgerId the id of the new credit entry, or null when the change has none
     * @param containerId the id of the new container entry, or null when the change has none
     * @return a mutable map for {@code update()}
     */
    @NonNull
    static Map<String, Object> changeFields(@NonNull Customer fresh, @NonNull CustomerChange change,
            @NonNull Instant now, @Nullable String ledgerId, @Nullable String containerId) {
        Map<String, Object> fields = new HashMap<>();
        if (ledgerId != null) {
            balanceChange(fields, change.getBalanceDeltaCentavos(), fresh, now, ledgerId);
        }
        if (containerId != null) {
            containerChange(fields, change.getGallonsDelta(), change.getDepositDeltaCentavos(), containerId);
        }
        String target = change.getAfter().getLinkedInto();
        if (target != null && !target.equals(fresh.getLinkedInto())) {
            fields.put(FirestorePaths.LINKED_INTO, target);
        }
        return fields;
    }

    /**
     * Returns the customer as it is stored after the change was applied to the fresh copy.
     *
     * @param fresh the customer read from the server
     * @param change the change that was saved
     * @param now the time of the change
     * @return the customer after the change
     */
    @NonNull
    static Customer resulting(@NonNull Customer fresh, @NonNull CustomerChange change, @NonNull Instant now) {
        Customer base = change.getBalanceDeltaCentavos() == 0L
                ? fresh : fresh.withBalanceChange(change.getBalanceDeltaCentavos(), now);
        String linked = change.getAfter().getLinkedInto();
        return base.toBuilder()
                .gallonsHeld(fresh.getGallonsHeld() + change.getGallonsDelta())
                .depositHeldCentavos(fresh.getDepositHeldCentavos() + change.getDepositDeltaCentavos())
                .linkedInto(linked != null ? linked : fresh.getLinkedInto())
                .build();
    }
}
