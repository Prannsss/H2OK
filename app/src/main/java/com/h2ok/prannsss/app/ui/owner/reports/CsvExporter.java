package com.h2ok.prannsss.app.ui.owner.reports;

import androidx.annotation.NonNull;

import java.io.File;
import java.io.IOException;

/** Writes the text of a report to a file that can be shared. */
@FunctionalInterface
public interface CsvExporter {

    /**
     * Writes the text as UTF-8 to a file with the given name, replacing an older file of that name.
     *
     * @param fileName the file name without a folder, required
     * @param text the whole file, required
     * @return the written file
     * @throws IOException if the file cannot be written
     */
    @NonNull
    File export(@NonNull String fileName, @NonNull String text) throws IOException;
}
