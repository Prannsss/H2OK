package com.h2ok.prannsss.app.ui.gallery;

import android.content.Context;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.components.StatusTimelineView.State;
import com.h2ok.prannsss.app.ui.components.StatusTimelineView.Step;

import java.util.List;
import java.util.Objects;

/** Fixed sample data for the component gallery. Holds no state. */
final class GallerySampleData {

    /** Unit price of a round container, in centavos. */
    static final long PRICE_ROUND = 3000L;
    /** Unit price of a slim container, in centavos. */
    static final long PRICE_SLIM = 3000L;
    /** Unit price of a jug, in centavos. */
    static final long PRICE_JUG = 1000L;

    private static final long[] MONEY_SAMPLES = {234000L, 5050L, 1250000L, 0L, 234000L};

    private GallerySampleData() {
    }

    /**
     * Returns how many money samples exist.
     *
     * @return the sample count
     */
    static int moneySampleCount() {
        return MONEY_SAMPLES.length;
    }

    /**
     * Returns one money sample.
     *
     * @param index position, wrapped into range
     * @return the amount in centavos
     */
    static long moneySample(int index) {
        return MONEY_SAMPLES[Math.floorMod(index, MONEY_SAMPLES.length)];
    }

    /**
     * Builds the sample order timeline.
     *
     * @param context used to read localized strings
     * @return an immutable list of steps
     */
    @NonNull
    static List<Step> timelineSteps(@NonNull Context context) {
        Objects.requireNonNull(context, "context");
        return List.of(
                new Step(context.getString(R.string.gallery_step_pending),
                        context.getString(R.string.gallery_time_pending), State.DONE),
                new Step(context.getString(R.string.gallery_step_accepted),
                        context.getString(R.string.gallery_time_accepted), State.DONE),
                new Step(context.getString(R.string.gallery_step_preparing),
                        context.getString(R.string.gallery_time_preparing), State.DONE),
                new Step(context.getString(R.string.gallery_step_on_the_way),
                        context.getString(R.string.gallery_time_on_the_way), State.CURRENT),
                new Step(context.getString(R.string.gallery_step_completed), null,
                        State.UPCOMING));
    }
}
