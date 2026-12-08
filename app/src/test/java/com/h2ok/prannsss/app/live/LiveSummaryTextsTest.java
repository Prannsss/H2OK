package com.h2ok.prannsss.app.live;

import static org.junit.Assert.assertEquals;

import android.content.res.Resources;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.domain.live.LiveSummary;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The words of the "Station is live" notification, with their plurals. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class LiveSummaryTextsTest {

    private final Resources resources = ApplicationProvider.getApplicationContext().getResources();

    @Test
    public void bothCountsAreJoinedWithADot() {
        assertEquals("2 new orders · 1 out for delivery",
                LiveSummaryTexts.format(resources, LiveSummary.of(2, 1)));
    }

    @Test
    public void oneNewOrderIsSingular() {
        assertEquals("1 new order", LiveSummaryTexts.format(resources, LiveSummary.of(1, 0)));
    }

    @Test
    public void onlyDeliveriesShowOnlyDeliveries() {
        assertEquals("3 out for delivery", LiveSummaryTexts.format(resources, LiveSummary.of(0, 3)));
    }

    @Test
    public void nothingOpenSaysSo() {
        assertEquals("No open orders", LiveSummaryTexts.format(resources, LiveSummary.empty()));
    }
}
