package com.h2ok.prannsss.app.ui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import android.content.Context;
import android.os.Parcelable;
import android.text.Editable;
import android.text.Selection;
import android.util.SparseArray;
import android.view.ContextThemeWrapper;
import android.widget.EditText;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class AmountFieldTest {

    private Context context() {
        return new ContextThemeWrapper(ApplicationProvider.getApplicationContext(), R.style.Theme_H2OK);
    }

    private AmountField create() {
        return new AmountField(context());
    }

    private static EditText input(AmountField field) {
        return field.getEditText();
    }

    private static String text(AmountField field) {
        return input(field).getText().toString();
    }

    private static void type(AmountField field, String chars) {
        EditText et = input(field);
        for (char c : chars.toCharArray()) {
            Editable e = et.getText();
            e.insert(Math.max(0, et.getSelectionStart()), String.valueOf(c));
        }
    }

    private static void paste(AmountField field, String pasted) {
        EditText et = input(field);
        Editable e = et.getText();
        e.replace(0, e.length(), pasted);
        Selection.setSelection(e, e.length());
    }

    private static void backspaceAt(AmountField field, int cursor) {
        EditText et = input(field);
        et.setSelection(cursor);
        et.getText().delete(cursor - 1, cursor);
    }

    @Test
    public void showsAPesoPrefixThatIsNotPartOfTheText() {
        AmountField field = create();
        assertEquals("₱", field.getPrefixText().toString());
        type(field, "5");
        assertEquals("5", text(field));
    }

    @Test
    public void addsCommasWhileTyping() {
        AmountField field = create();
        String[] steps = {"1", "12", "123", "1,234", "12,345", "123,456", "1,234,567"};
        String typed = "1234567";
        for (int i = 0; i < typed.length(); i++) {
            type(field, typed.substring(i, i + 1));
            assertEquals(steps[i], text(field));
            assertEquals(steps[i].length(), input(field).getSelectionStart());
        }
        assertEquals(Long.valueOf(123_456_700L), field.getCentavosOrNull());
    }

    @Test
    public void keepsAtMostTwoDecimals() {
        AmountField field = create();
        type(field, "1250.5");
        assertEquals("1,250.5", text(field));
        assertEquals(Long.valueOf(125_050L), field.getCentavosOrNull());
        type(field, "0");
        assertEquals("1,250.50", text(field));
        type(field, "9");
        assertEquals("1,250.50", text(field));
        assertEquals(8, input(field).getSelectionStart());
    }

    @Test
    public void stopsAtNineWholeDigitsAndTheMaximumIs999999999Point99() {
        AmountField field = create();
        type(field, "999999999");
        assertEquals("999,999,999", text(field));
        type(field, "9");
        assertEquals("999,999,999", text(field));
        type(field, ".99");
        assertEquals("999,999,999.99", text(field));
        assertEquals(Long.valueOf(AmountField.MAX_CENTAVOS), field.getCentavosOrNull());
        assertEquals(99_999_999_999L, AmountField.MAX_CENTAVOS);
    }

    @Test
    public void ignoresLettersMinusAndASecondDot() {
        AmountField field = create();
        type(field, "1a-2.");
        type(field, ".");
        type(field, "5");
        assertEquals("12.5", text(field));
    }

    @Test
    public void leadingZerosAreRemovedAndADotFirstGetsAZero() {
        AmountField zeros = create();
        type(zeros, "007");
        assertEquals("7", text(zeros));
        AmountField dot = create();
        type(dot, ".5");
        assertEquals("0.5", text(dot));
        AmountField point = create();
        type(point, "0.05");
        assertEquals("0.05", text(point));
        assertEquals(Long.valueOf(5L), point.getCentavosOrNull());
    }

    @Test
    public void cleansPastedAmounts() {
        AmountField field = create();
        paste(field, "₱1,250.5");
        assertEquals("1,250.5", text(field));
        assertEquals(Long.valueOf(125_050L), field.getCentavosOrNull());
        paste(field, "1250");
        assertEquals("1,250", text(field));
        paste(field, "-5");
        assertEquals("5", text(field));
        paste(field, " 12 345,67 ");
        assertEquals("1,234,567", text(field));
    }

    @Test
    public void aPasteBeyondTheLimitIsIgnored() {
        AmountField field = create();
        paste(field, "1234567890123");
        assertEquals("", text(field));
        assertNull(field.getCentavosOrNull());
    }

    @Test
    public void typingInTheMiddleKeepsTheCursorNextToTheTypedDigit() {
        AmountField field = create();
        type(field, "1234");
        input(field).setSelection(1);
        type(field, "9");
        assertEquals("19,234", text(field));
        assertEquals(2, input(field).getSelectionStart());
        input(field).setSelection(0);
        type(field, "7");
        assertEquals("719,234", text(field));
        assertEquals(1, input(field).getSelectionStart());
    }

    @Test
    public void typingAtTheStartAddsTheComma() {
        AmountField field = create();
        type(field, "234");
        input(field).setSelection(0);
        type(field, "1");
        assertEquals("1,234", text(field));
        assertEquals(1, input(field).getSelectionStart());
    }

    @Test
    public void backspaceOverACommaRemovesTheDigitBeforeIt() {
        AmountField field = create();
        type(field, "1234");
        backspaceAt(field, 2);
        assertEquals("234", text(field));
        assertEquals(0, input(field).getSelectionStart());
    }

    @Test
    public void backspaceAtTheEndKeepsTheFormat() {
        AmountField field = create();
        type(field, "1234");
        backspaceAt(field, 5);
        assertEquals("123", text(field));
        assertEquals(3, input(field).getSelectionStart());
        type(field, "45.6");
        assertEquals("12,345.6", text(field));
        backspaceAt(field, 8);
        backspaceAt(field, 7);
        assertEquals("12,345", text(field));
    }

    @Test
    public void emptyAndTrailingDotAmounts() {
        AmountField field = create();
        assertNull(field.getCentavosOrNull());
        type(field, "12.");
        assertEquals("12.", text(field));
        assertEquals(Long.valueOf(1_200L), field.getCentavosOrNull());
        field.clear();
        type(field, "0");
        assertEquals(Long.valueOf(0L), field.getCentavosOrNull());
        field.clear();
        assertEquals("", text(field));
        assertNull(field.getCentavosOrNull());
    }

    @Test
    public void setCentavosShowsCommasAndTwoDecimals() {
        AmountField field = create();
        field.setCentavos(125_000L);
        assertEquals("1,250.00", text(field));
        assertEquals(Long.valueOf(125_000L), field.getCentavosOrNull());
        assertEquals(8, input(field).getSelectionStart());
        field.setCentavos(0L);
        assertEquals("0.00", text(field));
        field.setCentavos(5L);
        assertEquals("0.05", text(field));
        field.setCentavos(AmountField.MAX_CENTAVOS);
        assertEquals("999,999,999.99", text(field));
    }

    @Test
    public void setCentavosRefusesNegativeAndTooLarge() {
        AmountField field = create();
        assertThrows(IllegalArgumentException.class, () -> field.setCentavos(-1L));
        assertThrows(IllegalArgumentException.class, () -> field.setCentavos(AmountField.MAX_CENTAVOS + 1));
    }

    @Test
    public void tellsTheListenerTheAmountAfterEveryChange() {
        AmountField field = create();
        List<Long> calls = new ArrayList<>();
        field.setOnAmountChangedListener(calls::add);
        type(field, "12");
        field.clear();
        assertEquals(3, calls.size());
        assertEquals(Long.valueOf(100L), calls.get(0));
        assertEquals(Long.valueOf(1_200L), calls.get(1));
        assertNull(calls.get(2));
    }

    @Test
    public void survivesSavingAndRestoringState() {
        AmountField field = create();
        field.setId(4322);
        type(field, "1234.5");
        SparseArray<Parcelable> saved = new SparseArray<>();
        field.saveHierarchyState(saved);

        AmountField restored = create();
        restored.setId(4322);
        restored.restoreHierarchyState(saved);
        assertEquals("1,234.5", text(restored));
    }
}
