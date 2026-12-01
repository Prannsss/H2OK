package com.h2ok.prannsss.app.ui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;

import com.h2ok.prannsss.app.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class HourlyBarsViewTest {

    private HourlyBarsView view;

    @Before
    public void setUp() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        view = new HourlyBarsView(activity);
    }

    private static List<Long> totals(long... atHours) {
        List<Long> list = new ArrayList<>();
        for (int i = 0; i < HourlyBarsView.HOURS_PER_DAY; i++) {
            list.add(0L);
        }
        for (int i = 0; i + 1 < atHours.length; i += 2) {
            list.set((int) atHours[i], atHours[i + 1]);
        }
        return list;
    }

    @Test
    public void describesTheBusiestHourWithItsTotal() {
        view.setData(totals(8, 50_000L, 9, 125_000L, 14, 30_000L), 6, 21, 10);

        assertEquals("Sales by hour, busiest 9 AM, ₱1,250.00", view.getContentDescription().toString());
        assertEquals(9, view.busiestHour());
    }

    @Test
    public void tiesGoToTheEarliestHour() {
        view.setData(totals(9, 10_000L, 15, 10_000L), 6, 21, -1);

        assertEquals(9, view.busiestHour());
    }

    @Test
    public void saysNoSalesYetWhenTheShownHoursAreEmpty() {
        view.setData(totals(), 6, 21, 10);

        assertEquals(-1, view.busiestHour());
        assertEquals("Sales by hour, no sales yet", view.getContentDescription().toString());
    }

    @Test
    public void hoursOutsideTheShownRangeAreNotDescribed() {
        view.setData(totals(2, 99_000L, 9, 1_000L), 6, 21, 10);

        assertEquals(9, view.busiestHour());
    }

    @Test
    public void measuresTallerWhenTheFontIsLarger() {
        int spec = View.MeasureSpec.makeMeasureSpec(1_080, View.MeasureSpec.EXACTLY);
        int unbounded = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        view.setData(totals(9, 1_000L), 6, 21, 9);
        view.measure(spec, unbounded);

        assertTrue(view.getMeasuredHeight() > 0);
        assertEquals(1_080, view.getMeasuredWidth());
    }

    @Test
    public void rejectsWrongDataSizesAndRanges() {
        assertThrows(IllegalArgumentException.class, () -> view.setData(List.of(1L, 2L), 6, 21, 9));
        assertThrows(IllegalArgumentException.class, () -> view.setData(totals(), 21, 6, 9));
        assertThrows(IllegalArgumentException.class, () -> view.setData(totals(), 6, 24, 9));
    }
}
