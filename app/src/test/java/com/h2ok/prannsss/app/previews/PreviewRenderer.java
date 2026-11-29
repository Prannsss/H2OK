package com.h2ok.prannsss.app.previews;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.View;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Renders views and drawables to PNG files for design review. Needs Robolectric's NATIVE graphics
 * mode (set for all unit tests in app/build.gradle). Files go to app/build/outputs/previews/.
 */
public final class PreviewRenderer {

    private PreviewRenderer() {
    }

    /** Output directory, from the {@code previews.outputDir} system property set by Gradle. */
    public static File outputDir() {
        File dir = new File(System.getProperty("previews.outputDir", "build/outputs/previews"));
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return dir;
    }

    /** Measures {@code view} at {@code widthPx} with unbounded height and draws its full length. */
    public static File renderFullHeight(View view, int widthPx, int backgroundColor, String name)
            throws IOException {
        view.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
        return render(view, view.getMeasuredWidth(), view.getMeasuredHeight(), backgroundColor, name);
    }

    /** Draws {@code view} at its current size. */
    public static File render(View view, int widthPx, int heightPx, int backgroundColor, String name)
            throws IOException {
        Bitmap bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(backgroundColor);
        view.draw(canvas);
        return save(bitmap, name);
    }

    /** Draws {@code drawable} into a square of {@code sizePx}. */
    public static File render(Drawable drawable, int sizePx, int backgroundColor, String name)
            throws IOException {
        Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(backgroundColor);
        drawable.setBounds(0, 0, sizePx, sizePx);
        drawable.draw(canvas);
        return save(bitmap, name);
    }

    private static File save(Bitmap bitmap, String name) throws IOException {
        File out = new File(outputDir(), name + ".png");
        try (FileOutputStream stream = new FileOutputStream(out)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        }
        return out;
    }
}
