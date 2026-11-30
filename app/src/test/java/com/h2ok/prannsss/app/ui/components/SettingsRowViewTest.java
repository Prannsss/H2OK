package com.h2ok.prannsss.app.ui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import android.app.Activity;
import android.util.TypedValue;
import android.widget.TextView;

import com.h2ok.prannsss.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SettingsRowViewTest {

    @Test
    public void destructiveRowTitleUsesTheErrorColor() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        SettingsRowView row = new SettingsRowView(activity);
        TextView title = row.findViewById(R.id.settingsRowTitle);
        int normal = title.getCurrentTextColor();

        row.setDestructive(true);

        TypedValue error = new TypedValue();
        activity.getTheme().resolveAttribute(androidx.appcompat.R.attr.colorError, error, true);
        assertEquals(error.data, title.getCurrentTextColor());
        assertNotEquals(normal, title.getCurrentTextColor());

        row.setDestructive(false);
        assertEquals(normal, title.getCurrentTextColor());
    }
}
