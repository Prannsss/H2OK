package com.h2ok.prannsss.app.ui.owner.sales;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.ContextThemeWrapper;
import android.view.View;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.R;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Objects;

import javax.inject.Inject;

/**
 * Turns a {@link ReceiptModel} into a PNG to share. The receipt is laid out off-screen at a fixed
 * width in the light theme, at a fixed density and font size, so it always looks like the same
 * white paper whatever the phone's theme or text size. Call it on the main thread.
 */
public class ReceiptRenderer {

    /** Width of the image in dp. */
    public static final int WIDTH_DP = 384;
    /** Density the image is drawn at (3x). */
    public static final int DENSITY_DPI = 480;

    private static final int PNG_QUALITY = 100;
    private static final float REFERENCE_DENSITY = DENSITY_DPI / 160f;

    private final Context appContext;
    private final ReceiptFiles files;

    /**
     * Creates the renderer that keeps its images in the app's cache folder.
     *
     * @param context the application context
     */
    @Inject
    public ReceiptRenderer(@ApplicationContext @NonNull Context context) {
        this(context, new ReceiptFiles(new File(context.getCacheDir(), "receipts"),
                ReceiptFiles.DEFAULT_KEEP));
    }

    /**
     * Creates the renderer with its own file store, for tests.
     *
     * @param context the application context
     * @param files where the images go
     */
    public ReceiptRenderer(@NonNull Context context, @NonNull ReceiptFiles files) {
        this.appContext = Objects.requireNonNull(context, "context").getApplicationContext();
        this.files = Objects.requireNonNull(files, "files");
    }

    /**
     * Draws the receipt.
     *
     * @param model the receipt to draw
     * @return a bitmap {@link #WIDTH_DP} wide in light-theme colors
     */
    @NonNull
    public Bitmap render(@NonNull ReceiptModel model) {
        Objects.requireNonNull(model, "model");
        ReceiptView view = new ReceiptView(lightContext());
        view.bind(model);
        int width = Math.round(WIDTH_DP * REFERENCE_DENSITY);
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(view.getMeasuredWidth(), view.getMeasuredHeight(),
                Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        return bitmap;
    }

    /**
     * Draws the receipt and writes it as a PNG into the cache folder, then removes the oldest
     * images.
     *
     * @param model the receipt to draw
     * @return the PNG file
     * @throws IOException if the file cannot be written
     */
    // The receipt is a small bitmap, so encoding it on the main thread right after drawing it is quick.
    @SuppressLint("ThreadConstraint")
    @NonNull
    public File renderToFile(@NonNull ReceiptModel model) throws IOException {
        Bitmap bitmap = render(model);
        try {
            File file = files.fileFor(model.getNumberText());
            try (FileOutputStream out = new FileOutputStream(file)) {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)) {
                    throw new IOException("Could not encode the receipt image");
                }
            }
            files.prune();
            return file;
        } finally {
            bitmap.recycle();
        }
    }

    private Context lightContext() {
        Configuration config = new Configuration(appContext.getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | Configuration.UI_MODE_NIGHT_NO;
        config.fontScale = 1f;
        config.densityDpi = DENSITY_DPI;
        return new ContextThemeWrapper(appContext.createConfigurationContext(config),
                R.style.Theme_H2OK);
    }
}
