package com.h2ok.prannsss.app.ui.owner.maintenance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.DialogInterface;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeMaintenanceRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.databinding.FragmentOwnerMaintenanceBinding;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.ui.motion.Haptics;
import com.h2ok.prannsss.app.ui.motion.HapticsPrefs;
import com.h2ok.prannsss.app.ui.owner.dashboard.MutableClock;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Mark done on the Maintenance screen: the haptic fires only after the owner confirms. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class MaintenanceScreenTest {

    private static final Instant NOW = Instant.parse("2026-12-02T01:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private static final class FakePrefs implements HapticsPrefs {
        private final MutableLiveData<Boolean> live = new MutableLiveData<>(true);

        @Override
        public boolean isEnabled() {
            return Boolean.TRUE.equals(live.getValue());
        }

        @Override
        public void setEnabled(boolean enabled) {
            live.setValue(enabled);
        }

        @NonNull
        @Override
        public LiveData<Boolean> observe() {
            return live;
        }
    }

    private static final class RecordingView extends View {
        private final List<Integer> constants = new ArrayList<>();

        RecordingView(Activity activity) {
            super(activity);
        }

        @Override
        public boolean performHapticFeedback(int feedbackConstant) {
            constants.add(feedbackConstant);
            return true;
        }
    }

    private static final class StartedOwner implements LifecycleOwner {
        private final LifecycleRegistry registry = LifecycleRegistry.createUnsafe(this);

        StartedOwner() {
            registry.setCurrentState(Lifecycle.State.STARTED);
        }

        @NonNull
        @Override
        public Lifecycle getLifecycle() {
            return registry;
        }
    }

    private final FakePrefs prefs = new FakePrefs();
    private int markedDone;
    private Activity activity;
    private FragmentOwnerMaintenanceBinding binding;
    private RecordingView anchor;

    @Before
    public void setUp() {
        markedDone = 0;
    }

    private void open() {
        MutableClock clock = new MutableClock(NOW);
        FakeMaintenanceRepository repository = new FakeMaintenanceRepository(clock);
        repository.putTask(new MaintenanceTask.Builder().id("t1").name("Change filters")
                .intervalDays(30).lastDone(null).nextDue(TODAY.minusDays(1)).createdAt(NOW)
                .updatedAt(NOW).build());
        MaintenanceViewModel viewModel = new MaintenanceViewModel(repository,
                new FakeNetworkStatus(), clock);
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        anchor = new RecordingView(activity);
        Haptics haptics = new Haptics(prefs);
        binding = FragmentOwnerMaintenanceBinding.inflate(LayoutInflater.from(activity));
        LifecycleOwner owner = new StartedOwner();
        MaintenanceScreen.bind(binding, viewModel, owner, new MaintenanceScreen.Host() {
            @Override
            public void openAddTask() { }

            @Override
            public void openEditTask(@NonNull String taskId) { }

            @Override
            public void showMessage(@NonNull String text) { }

            @Override
            public void onMarkedDone() {
                markedDone++;
                haptics.confirm(anchor);
            }
        });
        activity.setContentView(binding.getRoot());
        settle();
    }

    private void settle() {
        for (int i = 0; i < 3; i++) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        int width = activity.getResources().getDisplayMetrics().widthPixels;
        int height = activity.getResources().getDisplayMetrics().heightPixels;
        View root = binding.getRoot();
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
    }

    private AlertDialog tapMarkDone() {
        View card = binding.maintenanceList.getChildAt(0);
        assertNotNull("a task row is on screen", card);
        card.findViewById(R.id.maintenanceRowDone).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        return (AlertDialog) ShadowDialog.getLatestDialog();
    }

    @Test
    public void confirmedMarkDoneGivesTheConfirmHaptic() {
        open();
        AlertDialog dialog = tapMarkDone();
        assertEquals("nothing before the owner confirms", 0, anchor.constants.size());

        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        settle();

        assertEquals(1, markedDone);
        assertEquals(1, anchor.constants.size());
    }

    @Test
    public void cancelledMarkDoneGivesNoHaptic() {
        open();
        AlertDialog dialog = tapMarkDone();

        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        settle();

        assertEquals(0, markedDone);
        assertTrue(anchor.constants.isEmpty());
    }

    @Test
    public void vibrationOffGivesNoHapticButStillMarksDone() {
        prefs.setEnabled(false);
        open();
        AlertDialog dialog = tapMarkDone();

        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        settle();

        assertEquals(1, markedDone);
        assertTrue(anchor.constants.isEmpty());
    }
}
