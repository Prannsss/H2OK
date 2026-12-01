package com.h2ok.prannsss.app.ui.buyer.schedules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.DialogInterface;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

import com.google.android.material.materialswitch.MaterialSwitch;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeScheduleRepository;
import com.h2ok.prannsss.app.databinding.FragmentBuyerSchedulesBinding;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The Schedules tab as the buyer sees it: the card texts, the empty state and the questions asked. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class SchedulesScreenTest {

    private static final int HEIGHT_DP = 1500;

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private Clock clock;
    private FakeScheduleRepository schedules;
    private FakeNetworkStatus network;
    private SchedulesViewModel viewModel;
    private Activity activity;
    private FragmentBuyerSchedulesBinding binding;
    private final List<String> opened = new ArrayList<>();
    private final List<Integer> messages = new ArrayList<>();

    @Before
    public void setUp() {
        clock = Clock.fixed(ScheduleFixtures.NOW, ZoneOffset.UTC);
        schedules = new FakeScheduleRepository(clock);
        network = new FakeNetworkStatus();
    }

    private void open() {
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn(AppOrderFixtures.BUYER_UID, "maria@example.com");
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        viewModel = new SchedulesViewModel(auth, schedules, new FakeOrderRepository(clock), catalog, network, clock);
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        binding = FragmentBuyerSchedulesBinding.inflate(LayoutInflater.from(activity));
        SchedulesScreen.bind(binding, viewModel, startedOwner(), new SchedulesScreen.Host() {
            @Override
            public void openEditor(@Nullable String scheduleId) {
                opened.add(String.valueOf(scheduleId));
            }

            @Override
            public void showMessage(@StringRes int messageRes) {
                messages.add(messageRes);
            }
        }, clock);
        activity.setContentView(binding.getRoot());
        settle();
    }

    private void settle() {
        // The list diffs on a background thread; give it time to post its result.
        for (int i = 0; i < 3; i++) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        int width = activity.getResources().getDisplayMetrics().widthPixels;
        int height = Math.round(HEIGHT_DP * activity.getResources().getDisplayMetrics().density);
        View root = binding.getRoot();
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
    }

    private View card(int position) {
        View card = binding.buyerSchedulesList.getChildAt(position);
        assertTrue("card " + position + " is on screen", card != null);
        return card;
    }

    private static String text(View card, int id) {
        return ((TextView) card.findViewById(id)).getText().toString();
    }

    private AlertDialog dialog() {
        return (AlertDialog) ShadowDialog.getLatestDialog();
    }

    private static String dialogTitle(AlertDialog dialog) {
        return ((TextView) dialog.findViewById(androidx.appcompat.R.id.alertTitle)).getText().toString();
    }

    private static String dialogMessage(AlertDialog dialog) {
        return ((TextView) dialog.findViewById(android.R.id.message)).getText().toString();
    }

    private Schedule monThu(String id) {
        return ScheduleFixtures.weekly(id, DayOfWeek.MONDAY, DayOfWeek.THURSDAY);
    }

    @Test
    public void theHeaderCountsActiveAndPausedSchedules() {
        schedules.seed(monThu("a"));
        schedules.seed(monThu("b").withActive(false, ScheduleFixtures.NOW));
        schedules.seed(monThu("c"));
        open();

        assertEquals("2 active · 1 paused", binding.buyerSchedulesSummary.getText().toString());
        assertEquals(View.VISIBLE, binding.buyerSchedulesList.getVisibility());
        assertEquals(View.GONE, binding.buyerSchedulesEmpty.getVisibility());
    }

    @Test
    public void aCardShowsItemsDaysWindowPaymentAndTheNextDelivery() {
        schedules.seed(monThu("a"));
        open();

        View card = card(0);

        assertEquals("3 × Round 5-gallon · Purified", text(card, R.id.scheduleItems));
        assertEquals("Delivery · Mon, Thu · every week", text(card, R.id.scheduleWhen));
        assertEquals("10:00 AM – 12:00 PM", text(card, R.id.scheduleWindow));
        assertEquals("Cash on delivery", text(card, R.id.schedulePayment));
        assertEquals("Next: Today", text(card, R.id.scheduleNext));
        assertEquals(View.GONE, card.findViewById(R.id.scheduleSkipping).getVisibility());
        assertTrue(((MaterialSwitch) card.findViewById(R.id.scheduleSwitch)).isChecked());
    }

    @Test
    public void aLaterDeliveryIsNamedByItsDate() {
        schedules.seed(ScheduleFixtures.weekly("a", DayOfWeek.THURSDAY));
        open();

        assertEquals("Next: Thu, Dec 3", text(card(0), R.id.scheduleNext));
    }

    @Test
    public void anEwalletEveryOtherWeekFetchScheduleSaysTheMoneyIsHeld() {
        schedules.seed(ScheduleFixtures.builder("a", Set.of(DayOfWeek.WEDNESDAY))
                .fulfilment(Fulfilment.FETCH_REFILL).intervalWeeks(2).paymentMethod(PaymentMethod.GCASH).build());
        open();

        View card = card(0);

        assertEquals("Fetch & Refill · Wed · every other week", text(card, R.id.scheduleWhen));
        assertEquals("GCash (demo) · held until delivered", text(card, R.id.schedulePayment));
    }

    @Test
    public void aSkippedDeliveryIsNamedOnTheCard() {
        schedules.seed(monThu("a").withSkipDate(ScheduleFixtures.TODAY, ScheduleFixtures.NOW));
        open();

        View card = card(0);

        assertEquals("Skipping Mon, Nov 30", text(card, R.id.scheduleSkipping));
        assertEquals(View.VISIBLE, card.findViewById(R.id.scheduleSkipping).getVisibility());
        assertEquals("Next: Thu, Dec 3", text(card, R.id.scheduleNext));
    }

    @Test
    public void aPausedCardSaysPausedAndItsSwitchIsOff() {
        schedules.seed(monThu("a").withActive(false, ScheduleFixtures.NOW));
        open();

        View card = card(0);

        assertEquals("Paused", text(card, R.id.scheduleNext));
        assertFalse(((MaterialSwitch) card.findViewById(R.id.scheduleSwitch)).isChecked());
    }

    @Test
    public void noSchedulesShowsTheEmptyStateWithASetUpButton() {
        open();

        assertEquals(View.VISIBLE, binding.buyerSchedulesEmpty.getVisibility());
        assertEquals(View.GONE, binding.buyerSchedulesList.getVisibility());
        assertEquals(View.GONE, binding.buyerSchedulesAdd.getVisibility());
        assertEquals("Set up a schedule", binding.buyerSchedulesEmptyAction.getText().toString());

        binding.buyerSchedulesEmptyAction.performClick();

        assertEquals(List.of("null"), opened);
    }

    @Test
    public void theAddButtonOpensAnEmptyEditor() {
        schedules.seed(monThu("a"));
        open();

        binding.buyerSchedulesAdd.performClick();

        assertEquals(List.of("null"), opened);
    }

    @Test
    public void turningASwitchOffAsksBeforePausing() {
        schedules.seed(monThu("a"));
        open();

        card(0).findViewById(R.id.scheduleSwitch).performClick();
        settle();

        AlertDialog dialog = dialog();
        assertTrue(dialog.isShowing());
        assertEquals("Are you sure you want to pause this schedule?", dialogTitle(dialog));
        assertEquals("No orders or reminders until you turn it back on.", dialogMessage(dialog));
        assertTrue(schedules.getAll().get(0).isActive());
        assertTrue(((MaterialSwitch) card(0).findViewById(R.id.scheduleSwitch)).isChecked());

        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        settle();

        assertFalse(schedules.getAll().get(0).isActive());
        assertFalse(((MaterialSwitch) card(0).findViewById(R.id.scheduleSwitch)).isChecked());
        assertEquals(List.of(R.string.schedules_message_paused), messages);
    }

    @Test
    public void cancellingThePauseQuestionKeepsTheScheduleOn() {
        schedules.seed(monThu("a"));
        open();

        card(0).findViewById(R.id.scheduleSwitch).performClick();
        settle();
        dialog().getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        settle();

        assertTrue(schedules.getAll().get(0).isActive());
        assertTrue(((MaterialSwitch) card(0).findViewById(R.id.scheduleSwitch)).isChecked());
    }

    @Test
    public void turningAPausedScheduleOnDoesNotAsk() {
        schedules.seed(monThu("a").withActive(false, ScheduleFixtures.NOW));
        open();
        ShadowDialog.reset();

        card(0).findViewById(R.id.scheduleSwitch).performClick();
        settle();

        assertNull(ShadowDialog.getLatestDialog());
        assertTrue(schedules.getAll().get(0).isActive());
        assertEquals("Next: Today", text(card(0), R.id.scheduleNext));
    }

    @Test
    public void skipNextNamesTheDeliveryAndAsksFirst() {
        schedules.seed(monThu("a"));
        open();

        viewModel.requestSkip("a");
        settle();

        AlertDialog dialog = dialog();
        assertEquals("Are you sure you want to skip the delivery on Mon, Nov 30?", dialogTitle(dialog));
        assertNull(schedules.getAll().get(0).getSkipDate());

        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        settle();

        assertEquals(ScheduleFixtures.TODAY, schedules.getAll().get(0).getSkipDate());
        assertEquals("Skipping Mon, Nov 30", text(card(0), R.id.scheduleSkipping));
    }

    @Test
    public void deleteAsksFirstAndTheConfirmButtonIsDestructive() {
        schedules.seed(monThu("a"));
        open();

        viewModel.requestDelete("a");
        settle();

        AlertDialog dialog = dialog();
        assertEquals("Are you sure you want to delete this schedule?", dialogTitle(dialog));
        assertEquals(1, schedules.getAll().size());

        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        settle();

        assertTrue(schedules.getAll().isEmpty());
        assertEquals(View.VISIBLE, binding.buyerSchedulesEmpty.getVisibility());
    }

    private static LifecycleOwner startedOwner() {
        return new LifecycleOwner() {
            private final LifecycleRegistry registry = new LifecycleRegistry(this);

            {
                registry.setCurrentState(Lifecycle.State.RESUMED);
            }

            @NonNull
            @Override
            public Lifecycle getLifecycle() {
                return registry;
            }
        };
    }
}
