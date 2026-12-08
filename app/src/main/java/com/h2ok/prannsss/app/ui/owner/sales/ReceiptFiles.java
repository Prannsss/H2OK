package com.h2ok.prannsss.app.ui.owner.sales;

import androidx.annotation.NonNull;

import java.io.File;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Objects;

/**
 * Where shared receipt images live: one PNG per order in a cache folder, and only the newest few
 * are kept. Plain Java, so it can be tested without Android.
 */
public final class ReceiptFiles {

    /** How many receipt images are kept by default. */
    public static final int DEFAULT_KEEP = 5;

    private static final String PREFIX = "receipt-";
    private static final String EXTENSION = ".png";

    private final File directory;
    private final int keep;

    /**
     * Creates the store.
     *
     * @param directory the folder for the images; created when needed
     * @param keep how many images to keep when pruning, at least 1
     */
    public ReceiptFiles(@NonNull File directory, int keep) {
        this.directory = Objects.requireNonNull(directory, "directory");
        if (keep < 1) {
            throw new IllegalArgumentException("keep must be at least 1, was " + keep);
        }
        this.keep = keep;
    }

    /**
     * Returns the file name for an order number: letters, digits and dashes only.
     *
     * @param orderNumber the order number such as {@code WR-0042}
     * @return the file name such as {@code receipt-WR-0042.png}
     */
    @NonNull
    public static String fileName(@NonNull String orderNumber) {
        Objects.requireNonNull(orderNumber, "orderNumber");
        StringBuilder safe = new StringBuilder(orderNumber.length());
        for (int i = 0; i < orderNumber.length(); i++) {
            char c = orderNumber.charAt(i);
            boolean allowed = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-';
            safe.append(allowed ? c : '_');
        }
        return PREFIX + safe + EXTENSION;
    }

    /**
     * Returns the file for an order's receipt image, creating the folder if it is missing. The file
     * itself is not created.
     *
     * @param orderNumber the order number
     * @return the file
     * @throws java.io.IOException if the folder cannot be created
     */
    @NonNull
    public File fileFor(@NonNull String orderNumber) throws java.io.IOException {
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new java.io.IOException("Cannot create the receipts folder " + directory);
        }
        return new File(directory, fileName(orderNumber));
    }

    /**
     * Deletes the oldest receipt images so that at most {@code keep} remain.
     *
     * @return how many files were deleted
     */
    public int prune() {
        File[] found = directory.listFiles((dir, name) ->
                name.startsWith(PREFIX) && name.endsWith(EXTENSION));
        if (found == null || found.length <= keep) {
            return 0;
        }
        Arrays.sort(found, Comparator.comparingLong(File::lastModified).reversed()
                .thenComparing(File::getName));
        int deleted = 0;
        for (int i = keep; i < found.length; i++) {
            if (found[i].delete()) {
                deleted++;
            }
        }
        return deleted;
    }
}
