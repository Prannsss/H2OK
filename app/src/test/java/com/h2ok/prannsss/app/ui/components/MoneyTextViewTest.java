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
public class MoneyTextViewTest {
    private Context context() {
        return new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                R.style.Theme_H2OK);
    }

    @Test
    public void rendersPesosAndSpokenDescription() {
        MoneyTextView v = new MoneyTextView(context());
        v.setAmount(234000);
        assertEquals("₱2,340.00", v.getText().toString());
        assertEquals("2,340 pesos", v.getContentDescription().toString());
    }

    @Test
    public void describesCentavosAndSingularPeso() {
        MoneyTextView v = new MoneyTextView(context());
        v.setAmount(50);
        assertEquals("₱0.50", v.getText().toString());
        assertEquals("50 centavos", v.getContentDescription().toString());
        v.setAmount(100);
        assertEquals("1 peso", v.getContentDescription().toString());
        v.setAmount(1250);
        assertEquals("12 pesos and 50 centavos", v.getContentDescription().toString());
    }
}
