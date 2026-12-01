package com.h2ok.prannsss.app.domain.customer;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.text.NameCase;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Finds the "Same person?" pairs (plan decision D4): a walk-in customer and an app buyer whose
 * mobile numbers are equal and whose names are equal in Title Case (so spacing and capital letters
 * do not matter). Nothing links by itself; the owner confirms each link.
 */
public final class LinkMatcher {

    private LinkMatcher() {
    }

    /**
     * Tells whether a walk-in record and an app buyer look like the same person.
     *
     * @param walkIn the walk-in customer (no app account), required
     * @param buyer the app buyer (has a uid), required
     * @return true when neither is linked, the mobile numbers are present and equal and the names
     *         are equal in Title Case
     */
    public static boolean isMatch(@NonNull Customer walkIn, @NonNull Customer buyer) {
        Objects.requireNonNull(walkIn, "walkIn");
        Objects.requireNonNull(buyer, "buyer");
        return !walkIn.isAppBuyer() && buyer.isAppBuyer() && !walkIn.isLinked() && !buyer.isLinked()
                && !walkIn.getId().equals(buyer.getId())
                && walkIn.getMobile() != null && walkIn.getMobile().equals(buyer.getMobile())
                && NameCase.title(walkIn.getName()).equals(NameCase.title(buyer.getName()));
    }

    /**
     * Returns the people a customer could be merged with: for an app buyer the matching walk-ins,
     * for a walk-in the matching app buyers. Linked (hidden) records are never returned.
     *
     * @param subject the customer shown, required
     * @param all every customer, required
     * @return the candidates in the order of {@code all}, empty when none
     */
    @NonNull
    public static List<Customer> candidates(@NonNull Customer subject, @NonNull List<Customer> all) {
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(all, "all");
        List<Customer> out = new ArrayList<>();
        for (Customer other : all) {
            boolean match = subject.isAppBuyer() ? isMatch(other, subject) : isMatch(subject, other);
            if (match) {
                out.add(other);
            }
        }
        return out;
    }
}
