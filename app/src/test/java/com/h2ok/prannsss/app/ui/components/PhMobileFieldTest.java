package com.h2ok.prannsss.app.ui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.text.Editable;
import android.text.Selection;
import android.util.SparseArray;
import android.os.Parcelable;
import android.view.ContextThemeWrapper;
import android.widget.EditText;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class PhMobileFieldTest {

    private Context context() {
        return new ContextThemeWrapper(ApplicationProvider.getApplicationContext(), R.style.Theme_H2OK);
    }

    private PhMobileField create() {
        return new PhMobileField(context());
    }

    private static EditText input(PhMobileField field) {
        return field.getEditText();
    }

    private static String text(PhMobileField field) {
        return input(field).getText().toString();
    }

    /** Types one character at a time at the cursor, like a keyboard. */
    private static void type(PhMobileField field, String chars) {
        EditText et = input(field);
        for (char c : chars.toCharArray()) {
            Editable e = et.getText();
            int at = Math.max(0, et.getSelectionStart());
            e.insert(at, String.valueOf(c));
        }
    }

    /** Replaces everything with pasted text and puts the cursor after it, like a paste. */
    private static void paste(PhMobileField field, String pasted) {
        EditText et = input(field);
        Editable e = et.getText();
        e.replace(0, e.length(), pasted);
        Selection.setSelection(e, e.length());
    }

    private static void backspaceAt(PhMobileField field, int cursor) {
        EditText et = input(field);
        et.setSelection(cursor);
        et.getText().delete(cursor - 1, cursor);
    }

    @Test
    public void showsAFixedPlusSixtyThreePrefix() {
        PhMobileField field = create();
        assertEquals("+63", field.getPrefixText().toString());
        type(field, "9123456789");
        paste(field, "");
        assertEquals("+63", field.getPrefixText().toString());
        assertEquals("", text(field));
    }

    @Test
    public void thePrefixIsNeverPartOfTheTypedText() {
        PhMobileField field = create();
        type(field, "9123456789");
        assertFalse(text(field).contains("+"));
        assertFalse(text(field).startsWith("63"));
        backspaceAt(field, 1);
        assertFalse(text(field).contains("+"));
    }

    @Test
    public void addsSpacesWhileTypingAndKeepsTheCursorAtTheEnd() {
        PhMobileField field = create();
        String[] steps = {"9", "91", "912", "912 3", "912 34", "912 345", "912 345 6", "912 345 67",
                "912 345 678", "912 345 6789"};
        String digits = "9123456789";
        for (int i = 0; i < digits.length(); i++) {
            type(field, digits.substring(i, i + 1));
            assertEquals(steps[i], text(field));
            assertEquals(steps[i].length(), input(field).getSelectionStart());
        }
    }

    @Test
    public void stopsAtTenDigits() {
        PhMobileField field = create();
        type(field, "9123456789");
        type(field, "1");
        type(field, "5");
        assertEquals("912 345 6789", text(field));
        assertEquals(12, input(field).getSelectionStart());
        assertEquals(10, field.getDigits().length());
    }

    @Test
    public void onlyNumbersStartingWithNineAreKept() {
        PhMobileField field = create();
        type(field, "5");
        assertEquals("", text(field));
        type(field, "8");
        assertEquals("", text(field));
        type(field, "a");
        type(field, "-");
        assertEquals("", text(field));
        type(field, "9");
        assertEquals("9", text(field));
    }

    @Test
    public void aTypedLeadingZeroOrCountryCodeIsDropped() {
        PhMobileField zero = create();
        type(zero, "09123456789");
        assertEquals("912 345 6789", text(zero));
        PhMobileField country = create();
        type(country, "639123456789");
        assertEquals("912 345 6789", text(country));
        PhMobileField plus = create();
        type(plus, "+639123456789");
        assertEquals("912 345 6789", text(plus));
    }

    @Test
    public void cleansEveryPastedForm() {
        String[] pastes = {"09123456789", "9123456789", "639123456789", "+639123456789", "0912 345 6789",
                "+63 912 345 6789", "912-345-6789", "(0912) 345-6789", " 63 912 345 6789 "};
        for (String pasted : pastes) {
            PhMobileField field = create();
            paste(field, pasted);
            assertEquals("pasted " + pasted, "912 345 6789", text(field));
            assertEquals("+639123456789", field.getE164OrNull());
            assertEquals(12, input(field).getSelectionStart());
        }
    }

    @Test
    public void aLongPasteIsCutAtTenDigits() {
        PhMobileField field = create();
        paste(field, "+63 912 345 6789 000");
        assertEquals("912 345 6789", text(field));
    }

    @Test
    public void backspaceAtTheEndRemovesOneDigitAndTheSpaceBeforeIt() {
        PhMobileField field = create();
        type(field, "9123456789");
        String[] expected = {"912 345 678", "912 345 67", "912 345 6", "912 345", "912 34", "912 3", "912", "91",
                "9", ""};
        for (String e : expected) {
            backspaceAt(field, input(field).length());
            assertEquals(e, text(field));
            assertEquals(e.length(), input(field).getSelectionStart());
        }
    }

    @Test
    public void backspaceOverASpaceRemovesTheDigitBeforeItAndKeepsTheCursor() {
        PhMobileField field = create();
        type(field, "9123456789");
        backspaceAt(field, 4);
        assertEquals("913 456 789", text(field));
        assertEquals(2, input(field).getSelectionStart());
    }

    @Test
    public void backspaceInsideAGroupKeepsTheCursorNextToTheSameDigit() {
        PhMobileField field = create();
        type(field, "9123456789");
        backspaceAt(field, 6);
        assertEquals("912 356 789", text(field));
        assertEquals(5, input(field).getSelectionStart());
    }

    @Test
    public void typingInTheMiddleKeepsTheCursorNextToTheTypedDigit() {
        PhMobileField field = create();
        type(field, "912345678");
        input(field).setSelection(1);
        type(field, "1");
        assertEquals("911 234 5678", text(field));
        assertEquals(2, input(field).getSelectionStart());
        type(field, "7");
        assertEquals("911 234 5678", text(field));
    }

    @Test
    public void e164IsNullUntilTheNumberIsComplete() {
        PhMobileField field = create();
        assertNull(field.getE164OrNull());
        type(field, "912345678");
        assertNull(field.getE164OrNull());
        assertNull(field.getNumberOrNull());
        type(field, "9");
        assertEquals("+639123456789", field.getE164OrNull());
        assertEquals(PhoneNumber.parse("09123456789"), field.getNumberOrNull());
    }

    @Test
    public void setNumberShowsTheSpacedDigitsAndNullClears() {
        PhMobileField field = create();
        field.setNumber(PhoneNumber.parse("+63 917 123 4567"));
        assertEquals("917 123 4567", text(field));
        assertEquals("+639171234567", field.getE164OrNull());
        assertEquals(12, input(field).getSelectionStart());
        assertTrue(field.isValid());
        field.setNumber(null);
        assertEquals("", text(field));
        assertFalse(field.isValid());
    }

    @Test
    public void tellsTheListenerOnlyWhenValidityChanges() {
        PhMobileField field = create();
        List<Boolean> calls = new ArrayList<>();
        field.setOnValidityChangedListener(calls::add);
        type(field, "912345678");
        assertTrue(calls.isEmpty());
        type(field, "9");
        assertEquals(List.of(true), calls);
        type(field, "1");
        assertEquals(List.of(true), calls);
        backspaceAt(field, input(field).length());
        backspaceAt(field, input(field).length());
        assertEquals(List.of(true, false), calls);
        paste(field, "09123456789");
        assertEquals(List.of(true, false, true), calls);
    }

    @Test
    public void validateShowsTheRightError() {
        PhMobileField field = create();
        assertTrue(field.validate(false));
        assertNull(field.getError());
        assertFalse(field.validate(true));
        assertEquals(context().getString(R.string.ph_mobile_required), field.getError().toString());
        type(field, "9123");
        assertFalse(field.validate(false));
        assertEquals(context().getString(R.string.ph_mobile_invalid), field.getError().toString());
        type(field, "456789");
        assertTrue(field.validate(true));
        assertNull(field.getError());
    }

    @Test
    public void anErrorClearsWhenTheNumberBecomesValid() {
        PhMobileField field = create();
        field.setErrorText("Wrong");
        assertEquals("Wrong", field.getError().toString());
        type(field, "9123456789");
        assertNull(field.getError());
    }

    @Test
    public void survivesSavingAndRestoringState() {
        PhMobileField field = create();
        field.setId(4321);
        type(field, "91234");
        SparseArray<Parcelable> saved = new SparseArray<>();
        field.saveHierarchyState(saved);

        PhMobileField restored = create();
        restored.setId(4321);
        restored.restoreHierarchyState(saved);
        assertEquals("912 34", text(restored));
        assertEquals("+63", restored.getPrefixText().toString());
    }
}
