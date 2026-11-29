package com.h2ok.prannsss.app.ui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.ContextThemeWrapper;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class LockedFieldViewTest {
    private Context context() {
        return new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                R.style.Theme_H2OK);
    }

    private LockedFieldView create() {
        LockedFieldView v = new LockedFieldView(context());
        v.setLabel("Mobile");
        v.setValue("0917 000 0001");
        return v;
    }

    private void type(LockedFieldView v, String text) {
        ((android.widget.EditText) v.findViewById(R.id.lockedInput)).setText(text);
    }

    @Test
    public void cancelRestoresOldValue() {
        LockedFieldView v = create();
        v.setEditing(true);
        type(v, "0999");
        v.findViewById(R.id.lockedCancelButton).performClick();
        assertFalse(v.isEditing());
        assertEquals("0917 000 0001", v.getValue());
    }

    @Test
    public void saveAcceptedLeavesEditMode() {
        LockedFieldView v = create();
        v.setOnSaveListener((view, value) -> true);
        v.setEditing(true);
        type(v, "0999");
        v.findViewById(R.id.lockedSaveButton).performClick();
        assertFalse(v.isEditing());
        assertEquals("0999", v.getValue());
    }

    @Test
    public void saveRejectedStaysInEditMode() {
        LockedFieldView v = create();
        v.setOnSaveListener((view, value) -> false);
        v.setEditing(true);
        type(v, "bad");
        v.findViewById(R.id.lockedSaveButton).performClick();
        assertTrue(v.isEditing());
        assertEquals("0917 000 0001", v.getValue());
    }
}
