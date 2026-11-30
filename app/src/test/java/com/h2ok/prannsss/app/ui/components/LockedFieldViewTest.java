package com.h2ok.prannsss.app.ui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.ContextThemeWrapper;

import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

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
    public void cancelWithTypedTextAsksBeforeDiscarding() {
        LockedFieldView v = create();
        v.setEditing(true);
        type(v, "0999");
        assertTrue(v.isDirty());
        v.findViewById(R.id.lockedCancelButton).performClick();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertTrue("still editing until the person agrees", v.isEditing());
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(dialog.isShowing());
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertFalse(v.isEditing());
        assertEquals("0917 000 0001", v.getValue());
    }

    @Test
    public void keepEditingKeepsTheTypedText() {
        LockedFieldView v = create();
        v.setEditing(true);
        type(v, "0999");
        v.findViewById(R.id.lockedCancelButton).performClick();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_NEGATIVE)
                .performClick();
        assertTrue(v.isEditing());
        assertTrue(v.isDirty());
    }

    @Test
    public void emptyValueShowsNotSetInReadMode() {
        LockedFieldView v = create();
        v.setValue("");

        assertEquals("Not set",
                ((android.widget.TextView) v.findViewById(R.id.lockedValue)).getText().toString());
        assertEquals("", v.getValue());
    }

    @Test
    public void cancelWithoutChangesClosesAtOnce() {
        LockedFieldView v = create();
        v.setEditing(true);
        assertFalse(v.isDirty());
        v.findViewById(R.id.lockedCancelButton).performClick();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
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
