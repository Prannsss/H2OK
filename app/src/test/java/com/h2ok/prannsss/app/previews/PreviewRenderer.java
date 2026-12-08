package com.h2ok.prannsss.app.previews;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.recyclerview.widget.RecyclerView;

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
        RecyclerView list = scrollingList(view);
        if (list != null) {
            fitToList(view, list);
        }
        return render(view, view.getMeasuredWidth(), view.getMeasuredHeight(), backgroundColor, name);
    }

    /** Tall enough for any preview list; the picture is cut back to the list's real length. */
    private static final int TALL_PX = 20_000;

    /**
     * A list that scrolls with an app bar (a RecyclerView inside a CoordinatorLayout) fills the
     * height it is given instead of growing with its rows, so the preview is made as tall as the
     * rows need: lay everything out in a very tall frame, find where the last row ends, and lay
     * out again at that height.
     */
    private static void fitToList(View root, RecyclerView list) {
        int width = root.getMeasuredWidth();
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(TALL_PX, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, TALL_PX);
        int rowsEnd = list.getPaddingTop();
        int count = list.getChildCount();
        if (count > 0) {
            rowsEnd = list.getChildAt(count - 1).getBottom();
        }
        int contentHeight = rowsEnd + list.getPaddingBottom();
        int absTop = 0;
        for (View v = list; v != root; v = (View) v.getParent()) {
            absTop += v.getTop();
        }
        int below = Math.max(0, TALL_PX - absTop - list.getHeight());
        int height = absTop + contentHeight + below;
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
    }

    private static RecyclerView scrollingList(View view) {
        if (view instanceof RecyclerView && view.getParent() instanceof CoordinatorLayout) {
            return (RecyclerView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                RecyclerView found = scrollingList(group.getChildAt(i));
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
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
