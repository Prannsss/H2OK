package com.h2ok.prannsss.app.ui.buyer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentBuyerProfileBinding;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.ui.buyer.credit.BuyerCreditSummary;
import com.h2ok.prannsss.app.ui.motion.AnimatorScale;
import com.h2ok.prannsss.app.ui.motion.MeterProbe;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class ProfileRendererMotionTest {

    private static final int HUNDRED_PERCENT = 10000;
    private static final long LIMIT = 50_000L;
    private static final long OWED = 20_000L;
    private static final int OWED_SHOWN = 4000;

    private FragmentBuyerProfileBinding binding;

    @After
    public void restoreScale() {
        AnimatorScale.reset();
    }

    private static BuyerCreditSummary summary(long owed) {
        return BuyerCreditSummary.from(Customer.builder().id("b1").uid("b1").name("Maria Santos")
                .createdAt(Instant.parse("2026-12-01T00:00:00Z")).creditEnabled(true)
                .creditLimitCentavos(LIMIT).balanceCentavos(owed).build());
    }

    private List<String> open(float scale) {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        AnimatorScale.set(activity, scale);
        binding = FragmentBuyerProfileBinding.inflate(LayoutInflater.from(activity));
        activity.setContentView(binding.getRoot());
        Robolectric.flushForegroundThreadScheduler();
        List<String> seen = new ArrayList<>();
        binding.profileUtangSummary.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                seen.add(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        return seen;
    }

    @Test
    public void theUtangBarFillsAndTheOwedAmountCountsUpInsideTheSentence() {
        List<String> seen = open(1f);

        ProfileRenderer.renderCredit(binding, summary(OWED));

        assertEquals("the bar starts flat", 0, MeterProbe.shown(binding.profileUtangProgress));
        MeterProbe.settle();
        assertEquals(OWED_SHOWN, MeterProbe.shown(binding.profileUtangProgress));
        assertEquals("₱200.00 owed of ₱500.00 limit", binding.profileUtangSummary.getText().toString());
        assertTrue("the sentence counts, the limit stays", seen.get(0).startsWith("₱0.00 owed of ₱500.00"));
        for (String frame : seen) {
            assertTrue(frame, frame.endsWith(" owed of ₱500.00 limit"));
        }
        assertEquals("TalkBack reads the final sentence", "₱200.00 owed of ₱500.00 limit",
                binding.profileUtangSummary.getContentDescription().toString());
    }

    @Test
    public void aNewBalanceGlidesTheBarFromWhereItIs() {
        open(1f);
        ProfileRenderer.renderCredit(binding, summary(OWED));
        MeterProbe.settle();

        ProfileRenderer.renderCredit(binding, summary(LIMIT));

        assertEquals("no restart from flat", OWED_SHOWN, MeterProbe.shown(binding.profileUtangProgress));
        MeterProbe.settle();
        assertEquals(HUNDRED_PERCENT, MeterProbe.shown(binding.profileUtangProgress));
    }

    @Test
    public void animationsOffShowTheEndStateAtOnce() {
        open(0f);

        ProfileRenderer.renderCredit(binding, summary(OWED));

        assertEquals(OWED_SHOWN, MeterProbe.shown(binding.profileUtangProgress));
        assertEquals("₱200.00 owed of ₱500.00 limit", binding.profileUtangSummary.getText().toString());
    }
}
