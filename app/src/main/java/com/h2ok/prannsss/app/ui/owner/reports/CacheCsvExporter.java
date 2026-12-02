package com.h2ok.prannsss.app.ui.owner.reports;

import android.content.Context;

import androidx.annotation.NonNull;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Objects;

import javax.inject.Inject;

/** Writes report files to {@code cacheDir/reports/}, the folder the file provider shares. */
public final class CacheCsvExporter implements CsvExporter {

    /** Name of the folder inside the cache directory; keep in step with {@code file_paths.xml}. */
    public static final String FOLDER = "reports";

    private final Context context;

    /**
     * Creates the exporter.
     *
     * @param context the application context, required
     */
    @Inject
    public CacheCsvExporter(@NonNull @ApplicationContext Context context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @NonNull
    @Override
    public File export(@NonNull String fileName, @NonNull String text) throws IOException {
        Objects.requireNonNull(fileName, "fileName");
        Objects.requireNonNull(text, "text");
        if (fileName.contains("/") || fileName.contains("\\")) {
            throw new IllegalArgumentException("The file name must not hold a folder: " + fileName);
        }
        File folder = new File(context.getCacheDir(), FOLDER);
        if (!folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("Could not create " + folder);
        }
        File file = new File(folder, fileName);
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
        return file;
    }
}
