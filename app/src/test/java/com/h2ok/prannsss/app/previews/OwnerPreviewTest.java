package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.os.Looper;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

import javax.inject.Inject;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.databinding.FragmentOwnerProfileBinding;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.ui.owner.SettingsViewModel;
import com.h2ok.prannsss.app.ui.owner.inventory.LowStockCounter;
import com.h2ok.prannsss.app.ui.owner.profile.OwnerProfileScreen;
import com.h2ok.prannsss.app.ui.owner.profile.OwnerProfileViewModel;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.databinding.FragmentOwnerSettingsBinding;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.databinding.FragmentOwnerStationDetailsBinding;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.ui.owner.HoursField;
import com.h2ok.prannsss.app.ui.owner.OwnerActivity;
import com.h2ok.prannsss.app.ui.owner.StationDetailsScreen;
import com.h2ok.prannsss.app.ui.owner.StationDetailsViewModel;

import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import dagger.hilt.android.testing.HiltTestApplication;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;

/** Stage 1 previews of the owner shell, the Settings tab and the station details screen. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi", application = HiltTestApplication.class)
public class OwnerPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    @Rule
    public HiltAndroidRule hiltRule = new HiltAndroidRule(this);

    @Inject
    InventoryRepository inventoryRepository;

    @Inject
    AuthRepository authRepository;

    @Inject
    UserRepository userRepository;

    @Before
    public void injectHilt() {
        hiltRule.inject();
    }


    /** A Wednesday at 10:00, so the default hours show "Open now". */
    private static final Instant WEDNESDAY_MORNING = Instant.parse("2026-12-02T10:00:00Z");

    @Test
    public void shellLight() throws Exception {
        renderShell("", "owner_shell_dashboard_light");
    }

    @Test
    public void shellDark() throws Exception {
        renderShell("+night", "owner_shell_dashboard_dark");
    }

    @Test
    public void settingsLight() throws Exception {
        renderSettings("", "owner_settings_light");
    }

    @Test
    public void settingsDark() throws Exception {
        renderSettings("+night", "owner_settings_dark");
    }

    @Test
    public void shellLowBadgeLight() throws Exception {
        renderShell("", "owner_shell_low_badge_light", true);
    }

    @Test
    public void shellLowBadgeDark() throws Exception {
        renderShell("+night", "owner_shell_low_badge_dark", true);
    }

    @Test
    public void settingsLowLight() throws Exception {
        renderSettingsWithLowStock("", "owner_settings_low_light");
    }

    @Test
    public void settingsLowDark() throws Exception {
        renderSettingsWithLowStock("+night", "owner_settings_low_dark");
    }

    @Test
    public void stationDetailsLight() throws Exception {
        renderDetails("", "owner_station_details_light", false);
    }

    @Test
    public void stationDetailsDark() throws Exception {
        renderDetails("+night", "owner_station_details_dark", false);
    }

    @Test
    public void stationDetailsEditedWithErrorLight() throws Exception {
        renderDetails("", "owner_station_details_edited_light", true);
    }

    @Test
    public void settingsProfileLight() throws Exception {
        renderSettingsWithProfile("", "owner_settings_profile_light");
    }

    @Test
    public void settingsProfileDark() throws Exception {
        renderSettingsWithProfile("+night", "owner_settings_profile_dark");
    }

    @Test
    public void ownerProfileLight() throws Exception {
        renderProfile("", "owner_profile_light", false);
    }

    @Test
    public void ownerProfileDark() throws Exception {
        renderProfile("+night", "owner_profile_dark", false);
    }

    @Test
    public void ownerProfileEditErrorLight() throws Exception {
        renderProfile("", "owner_profile_edit_error_light", true);
    }

    @Test
    public void ownerProfileEditErrorDark() throws Exception {
        renderProfile("+night", "owner_profile_edit_error_dark", true);
    }

    private void signInOwner() {
        ((FakeAuthRepository) authRepository).setSignedIn("owner1", "ana.reyes@example.com");
        ((FakeUserRepository) userRepository).setProfile(UserProfile.builder().uid("owner1")
                .role(Role.OWNER).fullName("Ana Reyes").email("ana.reyes@example.com")
                .onboardingComplete(true).build());
    }

    /** Settings with the profile card on top, attached to a window. */
    private void renderSettingsWithProfile(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        signInOwner();
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        FragmentOwnerSettingsBinding binding = FragmentOwnerSettingsBinding.inflate(
                LayoutInflater.from(activity));
        SettingsViewModel viewModel = new SettingsViewModel(authRepository, userRepository,
                new LowStockCounter(inventoryRepository), Runnable::run);
        viewModel.getProfile().observe(startedOwner(), binding.ownerSettingsProfileCard::setSummary);
        activity.setContentView(binding.getRoot());
        shadowOf(Looper.getMainLooper()).idle();
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(activity),
                surface(activity), name);
        assertTrue(out.exists());
    }

    /** The owner Profile screen; with {@code editing} the mobile field holds a bad number. */
    private void renderProfile(String qualifiers, String name, boolean editing) throws Exception {
        applyQualifiers(qualifiers);
        signInOwner();
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        FragmentOwnerProfileBinding binding = FragmentOwnerProfileBinding.inflate(
                LayoutInflater.from(activity));
        OwnerProfileViewModel viewModel = new OwnerProfileViewModel(authRepository,
                userRepository, new FakeNetworkStatus());
        OwnerProfileScreen.bind(binding, viewModel, startedOwner(), messageRes -> { });
        activity.setContentView(binding.getRoot());
        shadowOf(Looper.getMainLooper()).idle();
        if (editing) {
            binding.ownerProfileMobileField.setEditing(true);
            android.widget.TextView input = binding.ownerProfileMobileField
                    .findViewById(R.id.lockedInput);
            input.setText("0123 45");
            binding.ownerProfileMobileField.findViewById(R.id.lockedSaveButton).performClick();
            binding.ownerProfileNameField.setEditing(true);
            shadowOf(Looper.getMainLooper()).idle();
        }
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(activity),
                surface(activity), name);
        assertTrue(out.exists());
    }

    private void renderShell(String qualifiers, String name) throws Exception {
        renderShell(qualifiers, name, false);
    }

    /** Renders the owner shell; with {@code lowStock} one item is low, so the badge shows. */
    private void renderShell(String qualifiers, String name, boolean lowStock) throws Exception {
        applyQualifiers(qualifiers);
        if (lowStock) {
            ((FakeInventoryRepository) inventoryRepository).putItem(InventoryItem.of("seals", "Seals", QuantityUnit.PIECES,
                    Quantity.parse("12"), Quantity.parse("50"), null));
        }
        Activity activity = Robolectric.buildActivity(OwnerActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        View root = activity.findViewById(R.id.ownerRoot);
        File out = PreviewRenderer.render(root, root.getWidth(), root.getHeight(),
                surface(activity), name);
        assertTrue(out.exists());
    }

    private void renderSettings(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Context context = themed();
        FragmentOwnerSettingsBinding binding = FragmentOwnerSettingsBinding.inflate(
                LayoutInflater.from(context));
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(context),
                surface(context), name);
        assertTrue(out.exists());
    }

    /** Settings with the Inventory row showing its "1 low" tag, attached to a window. */
    private void renderSettingsWithLowStock(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        FragmentOwnerSettingsBinding binding = FragmentOwnerSettingsBinding.inflate(
                LayoutInflater.from(activity));
        binding.ownerSettingsInventoryRow.setStatus(activity.getResources().getQuantityString(
                R.plurals.owner_settings_low_stock, 1, 1));
        activity.setContentView(binding.getRoot());
        shadowOf(Looper.getMainLooper()).idle();
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(activity),
                surface(activity), name);
        assertTrue(out.exists());
    }

    private void renderDetails(String qualifiers, String name, boolean edited) throws Exception {
        applyQualifiers(qualifiers);
        Context context = themed();
        FakeStationRepository repository = new FakeStationRepository();
        repository.setSettings(StationSettings.defaults());
        StationDetailsViewModel viewModel = new StationDetailsViewModel(repository,
                Clock.fixed(WEDNESDAY_MORNING, ZoneOffset.UTC), new FakeNetworkStatus());
        if (edited) {
            viewModel.setDayOpen(DayOfWeek.SATURDAY, true);
            viewModel.setBreakEnabled(DayOfWeek.SATURDAY, true);
            viewModel.setTime(DayOfWeek.SATURDAY, HoursField.CLOSE, LocalTime.of(12, 0));
            viewModel.setTime(DayOfWeek.MONDAY, HoursField.CLOSE, LocalTime.of(7, 0));
        }
        FragmentOwnerStationDetailsBinding binding = FragmentOwnerStationDetailsBinding.inflate(
                LayoutInflater.from(context));
        StationDetailsScreen.bind(binding, viewModel, startedOwner(), new IdleHost());
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(context),
                surface(context), name);
        assertTrue(out.exists());
    }

    private static void applyQualifiers(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
    }

    private static Context themed() {
        return new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.Theme_H2OK);
    }

    private static int width(Context context) {
        return context.getResources().getDisplayMetrics().widthPixels;
    }

    private static int surface(Context context) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(
                com.google.android.material.R.attr.colorSurface, value, true);
        return value.data;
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

    /** A host for screens that are only rendered, never interacted with. */
    private static final class IdleHost implements StationDetailsScreen.Host {
        @Override
        public void showMessage(@StringRes int messageRes) {
        }

        @Override
        public void pickTime(@StringRes int titleRes, @NonNull LocalTime initial,
                @NonNull StationDetailsScreen.OnTimePickedListener listener) {
        }

        @Override
        public void confirmDeleteSlot(@NonNull DeliverySlot slot, @NonNull Runnable onConfirm) {
        }
    }
}
