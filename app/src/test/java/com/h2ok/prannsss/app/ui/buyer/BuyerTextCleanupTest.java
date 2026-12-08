package com.h2ok.prannsss.app.ui.buyer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeAddressRepository;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeGoogleIdTokenProvider;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.List;

/** The buyer Profile and address sheet clean up what was typed before it is saved. */
public class BuyerTextCleanupTest {

    private static final String UID = "uid1";

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeUserRepository users;
    private FakeAddressRepository addresses;
    private ProfileViewModel profile;
    private AddressFormViewModel addressForm;
    private UserProfile current;

    @Before
    public void setUp() {
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn(UID, "maria@example.com");
        users = new FakeUserRepository();
        users.setProfile(UserProfile.builder().uid(UID).role(Role.BUYER).fullName("Maria Santos")
                .email("maria@example.com").mobile(PhoneNumber.parse("0917 123 4567"))
                .onboardingComplete(true).build());
        addresses = new FakeAddressRepository();
        FakeNetworkStatus network = new FakeNetworkStatus();
        profile = new ProfileViewModel(auth, users, addresses, new FakeGoogleIdTokenProvider(), network, Runnable::run);
        profile.getProfileState().observeForever(state -> current = state.getData());
        addressForm = new AddressFormViewModel(auth, addresses, network);
    }

    private Address savedAddress() {
        List<Address> all = addresses.observeAddresses(UID).getValue().getValue();
        return all.get(0);
    }

    @Test
    public void nameIsSavedInTitleCaseWithCleanSpacing() {
        assertNull(profile.saveFullName("  maria   dela  cruz "));

        assertEquals("Maria Dela Cruz", current.getFullName());
    }

    @Test
    public void shoutedHyphenatedNameIsFixed() {
        assertNull(profile.saveFullName("DELA CRUZ-santos"));

        assertEquals("Dela Cruz-Santos", current.getFullName());
    }

    @Test
    public void mobileFromTheFieldIsSavedWithPlus63() {
        assertNull(profile.saveMobile("+639181234567"));

        assertEquals("+639181234567", current.getMobile().e164());
        assertEquals("+63 918 123 4567", current.getMobile().display());
    }

    @Test
    public void pastedZeroNineMobileIsSavedWithPlus63() {
        assertNull(profile.saveMobile("0918 123 4567"));

        assertEquals("+639181234567", current.getMobile().e164());
    }

    @Test
    public void addressFieldsGetSingleSpacesAndNoLineBreaks() {
        addressForm.save(null, "  12   Rizal\nStreet ", " Brgy.   San  Jose", "  quezon   city ",
                "  near   the\nbig  gate ", false);

        Address saved = savedAddress();
        assertEquals("12 Rizal Street", saved.getLine());
        assertEquals("Brgy. San Jose", saved.getBarangay());
        assertEquals("quezon city", saved.getCity());
        assertEquals("near the big gate", saved.getLandmark());
    }

    @Test
    public void aLandmarkOfOnlySpacesIsSavedEmpty() {
        addressForm.save(null, "1 Rizal St", "Brgy 1", "Manila", "     ", false);

        assertEquals("", savedAddress().getLandmark());
    }

    @Test
    public void requiredFieldsMadeOfOnlySpacesAreStillRefused() {
        addressForm.save(null, "   ", "Brgy 1", "Manila", "", false);

        assertEquals(true, addressForm.getErrors().getValue().isLineMissing());
    }
}
