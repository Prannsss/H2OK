package com.h2ok.prannsss.app.ui.owner.reports;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.core.content.FileProvider;

import java.io.File;
import java.util.Objects;

/** Builds the share sheet intent for an exported report file. Utility class. */
public final class ReportShare {

    /** Mime type of the shared file. */
    public static final String MIME_TYPE = "text/csv";

    private static final String AUTHORITY_SUFFIX = ".fileprovider";

    private ReportShare() {
    }

    /**
     * Returns the FileProvider authority declared in the manifest.
     *
     * @param context any context of the app
     * @return the authority
     */
    @NonNull
    public static String authority(@NonNull Context context) {
        return Objects.requireNonNull(context, "context").getPackageName() + AUTHORITY_SUFFIX;
    }

    /**
     * Makes the chooser that shares a report file with another app.
     *
     * @param context any context of the app
     * @param file the CSV in the {@code reports} cache folder
     * @param subject the subject some apps show
     * @param chooserTitle the title of the share sheet
     * @return the intent to start
     * @throws IllegalArgumentException if the file is not in a folder the FileProvider shares
     */
    @NonNull
    public static Intent chooser(@NonNull Context context, @NonNull File file, @NonNull String subject,
            @NonNull String chooserTitle) {
        Uri uri = FileProvider.getUriForFile(Objects.requireNonNull(context, "context"), authority(context),
                Objects.requireNonNull(file, "file"));
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType(MIME_TYPE);
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.putExtra(Intent.EXTRA_SUBJECT, Objects.requireNonNull(subject, "subject"));
        send.setClipData(ClipData.newRawUri(file.getName(), uri));
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Intent chooser = Intent.createChooser(send, chooserTitle);
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return chooser;
    }
}
