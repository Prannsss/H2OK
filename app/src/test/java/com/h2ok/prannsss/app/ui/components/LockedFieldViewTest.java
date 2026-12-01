package com.h2ok.prannsss.app.ui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.ContextThemeWrapper;

import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.textfield.TextInputLayout;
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

    private LockedFieldView createWith(String inputKind) {
        android.util.AttributeSet attrs = org.robolectric.Robolectric.buildAttributeSet()
                .addAttribute(R.attr.fieldInputType, inputKind).build();
        LockedFieldView v = new LockedFieldView(context(), attrs);
        v.setLabel("Field");
        return v;
    }

    private static android.widget.EditText editorOf(LockedFieldView v, int id) {
        return ((TextInputLayout) v.findViewById(id)).getEditText();
    }

    @Test
    public void moneyModeFormatsAsYouTypeAndSavesAPesoText() {
        LockedFieldView v = createWith("money");
        v.setValue("\u20b11,250.00");
        v.setEditing(true);
        AmountField amount = v.findViewById(R.id.lockedAmountInput);
        assertTrue(amount.getVisibility() == android.view.View.VISIBLE);
        assertEquals("1,250.00", editorOf(v, R.id.lockedAmountInput).getText().toString());

        editorOf(v, R.id.lockedAmountInput).setText("1234567.5");
        assertEquals("1,234,567.5", editorOf(v, R.id.lockedAmountInput).getText().toString());
        assertTrue(v.isDirty());
        String[] received = new String[1];
        v.setOnSaveListener((view, value) -> {
            received[0] = value;
            return true;
        });
        v.findViewById(R.id.lockedSaveButton).performClick();

        assertEquals("\u20b11,234,567.5", received[0]);
        assertEquals("\u20b11,234,567.50", v.getValue());
        assertFalse(v.isEditing());
    }

    @Test
    public void moneyModeIsNotDirtyWhenTheAmountIsTheSame() {
        LockedFieldView v = createWith("money");
        v.setValue("\u20b130.00");
        v.setEditing(true);

        assertFalse(v.isDirty());
    }

    @Test
    public void mobileModeShowsSpacedDigitsAndSavesTheSpacedNumber() {
        LockedFieldView v = createWith("mobile");
        v.setValue("+63 917 123 4567");
        v.setEditing(true);
        assertEquals("917 123 4567", editorOf(v, R.id.lockedMobileInput).getText().toString());
        assertFalse(v.isDirty());

        editorOf(v, R.id.lockedMobileInput).setText("09181112222");
        assertEquals("918 111 2222", editorOf(v, R.id.lockedMobileInput).getText().toString());
        assertTrue(v.isDirty());
        String[] received = new String[1];
        v.setOnSaveListener((view, value) -> {
            received[0] = value;
            return true;
        });
        v.findViewById(R.id.lockedSaveButton).performClick();

        assertEquals("+63 918 111 2222", received[0]);
        assertEquals("+63 918 111 2222", v.getValue());
    }

    @Test
    public void mobileModePassesAnIncompleteNumberSoTheViewModelCanRejectIt() {
        LockedFieldView v = createWith("mobile");
        v.setEditing(true);
        editorOf(v, R.id.lockedMobileInput).setText("917123");
        String[] received = new String[1];
        v.setOnSaveListener((view, value) -> {
            received[0] = value;
            return false;
        });
        v.findViewById(R.id.lockedSaveButton).performClick();

        assertEquals("+63917123", received[0]);
        assertTrue(v.isEditing());
    }
}
