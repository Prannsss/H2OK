package com.h2ok.prannsss.app.ui.buyer;

import android.view.View;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.databinding.FragmentBuyerProfileBinding;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import java.util.List;
import java.util.Objects;

/** Draws profile data onto the Profile layout. Shared by the screen and the design previews. */
public final class ProfileRenderer {

    private ProfileRenderer() {
    }

    /**
     * Shows the header and the detail fields.
     *
     * @param binding the Profile layout
     * @param profile the profile to show
     */
    public static void renderProfile(@NonNull FragmentBuyerProfileBinding binding,
            @NonNull UserProfile profile) {
        Objects.requireNonNull(binding, "binding");
        Objects.requireNonNull(profile, "profile");
        binding.profileAvatar.setName(profile.getFullName());
        binding.profileName.setText(profile.getFullName());
        binding.profileEmail.setText(profile.getEmail());
        binding.profileEmailField.setText(profile.getEmail());
        if (!binding.profileNameField.isEditing()) {
            binding.profileNameField.setValue(profile.getFullName());
        }
        if (!binding.profileMobileField.isEditing()) {
            PhoneNumber mobile = profile.getMobile();
            binding.profileMobileField.setValue(mobile == null ? "" : mobile.display());
        }
    }

    /**
     * Shows the address cards, or the empty message when there are none.
     *
     * @param binding the Profile layout
     * @param adapter the adapter of the address list
     * @param addresses the addresses, default first
     */
    public static void renderAddresses(@NonNull FragmentBuyerProfileBinding binding,
            @NonNull AddressAdapter adapter, @NonNull List<Address> addresses) {
        Objects.requireNonNull(binding, "binding");
        Objects.requireNonNull(adapter, "adapter");
        Objects.requireNonNull(addresses, "addresses");
        adapter.submitList(List.copyOf(addresses));
        binding.profileAddressesEmpty.setVisibility(addresses.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
