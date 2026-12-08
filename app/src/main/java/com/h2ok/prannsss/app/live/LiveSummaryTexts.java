package com.h2ok.prannsss.app.live;

import android.content.res.Resources;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.live.LiveSummary;

import java.util.Objects;

/** Words of the "Station is live" notification, with plurals ("2 new orders · 1 out for delivery"). */
public final class LiveSummaryTexts {

    private LiveSummaryTexts() {
    }

    /**
     * Writes the one-line summary.
     *
     * @param resources the app resources, required
     * @param summary the counts, required
     * @return for example "2 new orders · 1 out for delivery", or a calm line when nothing is open
     */
    @NonNull
    public static String format(@NonNull Resources resources, @NonNull LiveSummary summary) {
        Objects.requireNonNull(resources, "resources");
        Objects.requireNonNull(summary, "summary");
        int fresh = summary.getNewOrders();
        int delivering = summary.getOutForDelivery();
        if (fresh == 0 && delivering == 0) {
            return resources.getString(R.string.live_nothing_open);
        }
        String freshText = resources.getQuantityString(R.plurals.live_new_orders, fresh, fresh);
        String deliveringText = resources.getQuantityString(R.plurals.live_out_for_delivery, delivering,
                delivering);
        if (fresh > 0 && delivering > 0) {
            return resources.getString(R.string.live_summary_both, freshText, deliveringText);
        }
        return fresh > 0 ? freshText : deliveringText;
    }
}
