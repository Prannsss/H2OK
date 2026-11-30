package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Customer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Filters customers by name or mobile number for the customer picker. Pure and stateless. */
public final class CustomerSearch {

    private CustomerSearch() {
    }

    /**
     * Keeps the customers that match the query, in their original order. A blank query keeps all.
     * A customer matches when the query is part of the name (any case) or, when the query holds
     * digits, part of the mobile number (any format: {@code 0917}, {@code 917 123}, {@code +63917}).
     *
     * @param customers the customers to filter, required
     * @param query what the user typed, may be null or blank
     * @return the matching customers, a new list
     */
    @NonNull
    public static List<Customer> filter(@NonNull List<Customer> customers, String query) {
        Objects.requireNonNull(customers, "customers");
        String text = query == null ? "" : query.trim();
        if (text.isEmpty()) {
            return new ArrayList<>(customers);
        }
        String lower = text.toLowerCase(Locale.ROOT);
        String digits = digitsOf(text);
        List<Customer> out = new ArrayList<>();
        for (Customer c : customers) {
            boolean byName = c.getName().toLowerCase(Locale.ROOT).contains(lower);
            boolean byMobile = !digits.isEmpty() && c.getMobile() != null && mobileMatches(c, digits);
            if (byName || byMobile) {
                out.add(c);
            }
        }
        return out;
    }

    private static boolean mobileMatches(Customer c, String digits) {
        String e164Digits = digitsOf(c.getMobile().e164());
        String local = "0" + e164Digits.substring(2);
        return e164Digits.contains(digits) || local.contains(digits);
    }

    private static String digitsOf(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') {
                out.append(ch);
            }
        }
        return out.toString();
    }
}
