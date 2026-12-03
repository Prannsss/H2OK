package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;

import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentBuyerProfileBinding;
import com.h2ok.prannsss.app.databinding.SheetBuyerAddressBinding;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.ui.buyer.AddressAdapter;
import com.h2ok.prannsss.app.ui.buyer.BuyerActivity;
import com.h2ok.prannsss.app.ui.buyer.ProfileRenderer;
import com.google.android.material.navigation.NavigationBarView;
import com.h2ok.prannsss.app.ui.components.PillNavigationBar;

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

import java.util.List;

/** Stage 1 buyer previews: shell with Profile, address sheet and a Coming soon tab, light and dark. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h780dp-xxhdpi", application = HiltTestApplication.class)
public class BuyerPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    @Rule
    public HiltAndroidRule hiltRule = new HiltAndroidRule(this);

    @Before
    public void injectHilt() {
        hiltRule.inject();
    }


    @Test
    public void shellProfileLight() throws Exception {
        renderShellProfile("", "buyer_shell_profile_light");
    }

    @Test
    public void shellProfileDark() throws Exception {
        renderShellProfile("+night", "buyer_shell_profile_dark");
    }

    @Test
    public void profileFullLight() throws Exception {
        renderProfileFull("", "buyer_profile_full_light");
    }

    @Test
    public void profileFullDark() throws Exception {
        renderProfileFull("+night", "buyer_profile_full_dark");
    }

    @Test
    public void addressSheetLight() throws Exception {
        renderAddressSheet("", "buyer_address_sheet_light");
    }

    @Test
    public void addressSheetDark() throws Exception {
        renderAddressSheet("+night", "buyer_address_sheet_dark");
    }

    @Test
    public void homeComingSoonLight() throws Exception {
        renderHome("", "buyer_home_coming_soon_light");
    }

    @Test
    public void homeComingSoonDark() throws Exception {
        renderHome("+night", "buyer_home_coming_soon_dark");
    }

    private static BuyerActivity openShell(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
        return Robolectric.buildActivity(BuyerActivity.class).setup().get();
    }

    private void renderHome(String qualifiers, String name) throws Exception {
        BuyerActivity activity = openShell(qualifiers);
        View root = activity.findViewById(R.id.buyerRoot);
        layOut(root);
        assertTrue(PreviewRenderer.render(root, root.getWidth(), root.getHeight(),
                surface(activity), name).exists());
    }

    private void renderShellProfile(String qualifiers, String name) throws Exception {
        BuyerActivity activity = openShell(qualifiers);
        LinearLayout root = activity.findViewById(R.id.buyerRoot);
        FragmentBuyerProfileBinding profile = inflateProfile(activity);
        // Swap the Home placeholder for the Profile screen and mark the Profile tab selected.
        activity.findViewById(R.id.buyerNavHost).setVisibility(View.GONE);
        root.addView(profile.getRoot(), 0, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        NavigationBarView nav = ((PillNavigationBar) activity.findViewById(R.id.buyerBottomNav))
                .getNavigationView();
        nav.setOnItemSelectedListener(null);
        nav.setSelectedItemId(R.id.buyerProfileGraph);
        layOut(root);
        assertTrue(PreviewRenderer.render(root, root.getWidth(), root.getHeight(),
                surface(activity), name).exists());
    }

    private void renderProfileFull(String qualifiers, String name) throws Exception {
        BuyerActivity activity = openShell(qualifiers);
        FragmentBuyerProfileBinding profile = inflateProfile(activity);
        // Attach to the activity window so the icon buttons of the address cards draw.
        activity.setContentView(profile.getRoot());
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2));
        int width = activity.getResources().getDisplayMetrics().widthPixels;
        assertTrue(PreviewRenderer.renderFullHeight(profile.profileContent, width, surface(activity),
                name).exists());
    }

    private void renderAddressSheet(String qualifiers, String name) throws Exception {
        BuyerActivity activity = openShell(qualifiers);
        SheetBuyerAddressBinding sheet = SheetBuyerAddressBinding.inflate(activity.getLayoutInflater());
        sheet.addressSheetTitle.setText(R.string.buyer_address_sheet_title_add);
        int width = activity.getResources().getDisplayMetrics().widthPixels;
        int background = themeColor(activity, com.google.android.material.R.attr.colorSurfaceContainerLow);
        assertTrue(PreviewRenderer.renderFullHeight(sheet.getRoot(), width, background, name).exists());
    }

    private static FragmentBuyerProfileBinding inflateProfile(BuyerActivity activity) {
        FragmentBuyerProfileBinding binding =
                FragmentBuyerProfileBinding.inflate(activity.getLayoutInflater());
        UserProfile maria = UserProfile.builder().uid("sample").role(Role.BUYER)
                .fullName("Maria Santos").email("maria@example.com")
                .mobile(PhoneNumber.parse("0917 123 4567")).onboardingComplete(true).build();
        ProfileRenderer.renderProfile(binding, maria);
        AddressAdapter adapter = new AddressAdapter(null);
        binding.profileAddressList.setLayoutManager(
                new androidx.recyclerview.widget.LinearLayoutManager(activity));
        binding.profileAddressList.setAdapter(adapter);
        ProfileRenderer.renderAddresses(binding, adapter, List.of(
                Address.builder().id("a1").line("12 Mabini Street").barangay("Brgy. San Roque")
                        .city("Quezon City").landmark("Blue gate by the sari-sari store")
                        .isDefault(true).build(),
                Address.builder().id("a2").line("Unit 4B, Rizal Residences").barangay("Brgy. Poblacion")
                        .city("Makati City").build()));
        return binding;
    }

    private static void layOut(View root) {
        Context context = root.getContext();
        int width = context.getResources().getDisplayMetrics().widthPixels;
        int height = context.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
    }

    private static int surface(Context context) {
        return themeColor(context, com.google.android.material.R.attr.colorSurface);
    }

    private static int themeColor(Context context, int attr) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attr, value, true);
        return value.data;
    }
}
