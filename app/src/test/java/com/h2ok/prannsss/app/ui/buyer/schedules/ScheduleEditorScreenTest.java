package com.h2ok.prannsss.app.ui.buyer.schedules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

import com.google.android.material.chip.Chip;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.data.fake.FakeAddressRepository;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeScheduleRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.databinding.FragmentScheduleEditorBinding;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.OrderDraftPricer;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** The schedule editor as the buyer sees it: messages, the price line, the payment cards. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class ScheduleEditorScreenTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private Clock clock;
    private FakeScheduleRepository schedules;
    private FakeCustomerRepository customers;
    private ScheduleEditorViewModel viewModel;
    private FragmentScheduleEditorBinding binding;
    private final List<String> events = new ArrayList<>();

    @Before
    public void setUp() {
        clock = Clock.fixed(ScheduleFixtures.NOW, ZoneOffset.UTC);
        schedules = new FakeScheduleRepository(clock);
        customers = new FakeCustomerRepository();
        customers.putCustomer(AppOrderFixtures.customer(false, 0L, 0L));
    }

    private void open(String scheduleId) {
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn(AppOrderFixtures.BUYER_UID, "maria@example.com");
        FakeUserRepository users = new FakeUserRepository();
        users.setProfile(AppOrderFixtures.buyer());
        FakeAddressRepository addresses = new FakeAddressRepository();
        addresses.save(AppOrderFixtures.BUYER_UID, AppOrderFixtures.address(), result -> { });
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        FakeStationRepository station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults());
        viewModel = new ScheduleEditorViewModel(schedules, catalog, station, auth, users, addresses, customers,
                new FakeNetworkStatus(), new OrderDraftPricer(new PriceCalculator()), clock);
        viewModel.start(scheduleId);
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        binding = FragmentScheduleEditorBinding.inflate(LayoutInflater.from(activity));
        ScheduleEditorScreen.bind(binding, viewModel, startedOwner(), new ScheduleEditorScreen.Host() {
            @Override
            public void showMessage(@StringRes int messageRes) {
                events.add("message:" + activity.getString(messageRes));
            }

            @Override
            public void openAddAddress() {
                events.add("addAddress");
            }

            @Override
            public void pickDate(@Nullable LocalDate initial, @Nullable LocalDate earliest,
                    @NonNull ScheduleEditorScreen.OnDatePickedListener listener) {
                events.add("pickDate:" + initial + ":" + earliest);
                listener.onDatePicked(LocalDate.of(2026, 12, 14));
            }

            @Override
            public void onSaved(@NonNull Schedule schedule) {
                events.add("saved:" + schedule.getId());
            }
        });
        activity.setContentView(binding.getRoot());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
    }

    private static String text(TextView view) {
        return view.getText().toString();
    }

    private List<String> payTitles() {
        List<String> titles = new ArrayList<>();
        for (int i = 0; i < binding.schedulePayList.getChildCount(); i++) {
            titles.add(text(binding.schedulePayList.getChildAt(i).findViewById(R.id.choiceTitle)));
        }
        return titles;
    }

    @Test
    public void theNewScheduleScreenStartsWithoutErrorsOrTheEditNote() {
        open(null);

        assertEquals(View.VISIBLE, binding.scheduleScroll.getVisibility());
        assertEquals(View.GONE, binding.scheduleEditNote.getVisibility());
        assertEquals(View.GONE, binding.scheduleErrorBanner.getVisibility());
        assertEquals(View.GONE, binding.scheduleDayError.getVisibility());
        assertEquals("New schedule", binding.scheduleToolbar.getTitle().toString());
    }

    @Test
    public void editingExplainsWhenChangesApply() {
        schedules.seed(ScheduleFixtures.weekly("s1", DayOfWeek.MONDAY));

        open("s1");

        assertEquals(View.VISIBLE, binding.scheduleEditNote.getVisibility());
        assertEquals("Changes apply from the next delivery that isn't booked yet.",
                ((TextView) ((android.view.ViewGroup) binding.scheduleEditNote).getChildAt(0)).getText().toString());
        assertEquals("Edit schedule", binding.scheduleToolbar.getTitle().toString());
    }

    @Test
    public void thePriceLineSaysAboutHowMuchPerDelivery() {
        open(null);
        assertEquals("Choose your items to see the price.", text(binding.schedulePreview));

        viewModel.setSizeQuantity(CatalogSeedData.ROUND5, 3);

        assertEquals("About " + PesoFormatter.format(12_000L) + " per delivery at today's prices",
                text(binding.schedulePreview));
        assertEquals("About ₱120.00 per delivery at today's prices", text(binding.schedulePreview));
    }

    @Test
    public void utangIsOnlyListedWhenCreditIsOn() {
        open(null);
        assertEquals(List.of("Cash on delivery", "GCash (demo)", "Maya (demo)"), payTitles());

        customers.putCustomer(AppOrderFixtures.customer(true, 50_000L, 0L));
        open(null);

        assertEquals(List.of("Cash on delivery", "GCash (demo)", "Maya (demo)", "Utang"), payTitles());
    }

    @Test
    public void demoWalletsSayTheMoneyIsHeldAndRefunded() {
        open(null);

        String gcash = text(binding.schedulePayList.getChildAt(1).findViewById(R.id.choiceSubtitle));

        assertEquals("Held until delivered, refunded if cancelled. No real money is charged.", gcash);
    }

    @Test
    public void savingAnEmptyFormShowsEachProblemUnderItsPart() {
        open(null);

        binding.scheduleSave.performClick();

        assertEquals(View.VISIBLE, binding.scheduleErrorBanner.getVisibility());
        assertEquals("Choose a time window.", text(binding.scheduleSlotError));
        assertEquals("Choose at least one day.", text(binding.scheduleDayError));
        assertEquals(View.GONE, binding.scheduleAddressError.getVisibility());
        assertEquals(View.GONE, binding.scheduleStartError.getVisibility());
        assertTrue(events.contains("message:Please check the parts marked below."));
    }

    @Test
    public void aMissingAddressAndStartDateAreExplained() {
        open(null);
        viewModel.setStartDate(null);
        viewModel.save();

        assertEquals("Choose a start date.", text(binding.scheduleStartError));

        viewModel.setStartDate(ScheduleFixtures.TODAY.minusDays(2));

        assertEquals("The start date can't be in the past.", text(binding.scheduleStartError));
    }

    @Test
    public void dayChipsAreMondayToSundayAndToggle() {
        open(null);
        assertEquals(7, binding.scheduleDayChips.getChildCount());
        assertEquals("Mon", ((Chip) binding.scheduleDayChips.getChildAt(0)).getText().toString());
        assertEquals("Sun", ((Chip) binding.scheduleDayChips.getChildAt(6)).getText().toString());

        binding.scheduleDayChips.getChildAt(3).performClick();

        assertTrue(viewModel.getState().getValue().getDraft().getDaysOfWeek().contains(DayOfWeek.THURSDAY));
        assertTrue(((Chip) binding.scheduleDayChips.getChildAt(3)).isChecked());
    }

    @Test
    public void theStartDateButtonOpensThePickerFromTodayForANewSchedule() {
        open(null);

        binding.scheduleStartButton.performClick();

        assertTrue(events.contains("pickDate:2026-11-30:2026-11-30"));
        assertEquals(LocalDate.of(2026, 12, 14), viewModel.getState().getValue().getDraft().getStartDate());
        assertEquals("Mon, Dec 14", text(binding.scheduleStartButton));
    }

    @Test
    public void addAnAddressAsksTheHostToOpenTheForm() {
        open(null);

        binding.scheduleAddAddress.performClick();

        assertTrue(events.contains("addAddress"));
    }

    @Test
    public void aValidScheduleSavesAndTellsTheHost() {
        open(null);
        viewModel.setSizeQuantity(CatalogSeedData.ROUND5, 3);
        binding.scheduleSlotChips.getChildAt(1).performClick();
        binding.scheduleDayChips.getChildAt(0).performClick();

        binding.scheduleSave.performClick();

        assertEquals(1, schedules.getAll().size());
        assertTrue(events.contains("saved:" + schedules.getAll().get(0).getId()));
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
