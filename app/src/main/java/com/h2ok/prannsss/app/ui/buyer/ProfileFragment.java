package com.h2ok.prannsss.app.ui.buyer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.databinding.FragmentBuyerProfileBinding;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.ui.LauncherActivity;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.AndroidEntryPoint;

/** Buyer Profile tab: details, addresses, sign out and delete account. Only renders state. */
@AndroidEntryPoint
public class ProfileFragment extends Fragment {

    private FragmentBuyerProfileBinding binding;
    private ProfileViewModel viewModel;
    private AddressAdapter addressAdapter;
    private boolean busy;
    private boolean profileLoading;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentBuyerProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(ProfileViewModel.class);
        setUpAddressList();
        setUpFields();
        setUpButtons();
        observeViewModel();
    }

    private void setUpAddressList() {
        addressAdapter = new AddressAdapter(this::onAddressAction);
        binding.profileAddressList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.profileAddressList.setAdapter(addressAdapter);
        binding.profileAddressList.setItemAnimator(null);
    }

    private void setUpFields() {
        binding.profileNameField.setOnSaveListener((field, value) -> {
            ProfileFieldError problem = viewModel.saveFullName(value);
            field.setError(problem == null ? null : getString(messageFor(problem)));
            return problem == null;
        });
        binding.profileMobileField.setOnSaveListener((field, value) -> {
            ProfileFieldError problem = viewModel.saveMobile(value);
            field.setError(problem == null ? null : getString(messageFor(problem)));
            return problem == null;
        });
    }

    private void setUpButtons() {
        binding.profileAddAddress.setOnClickListener(v -> showAddressSheet(null));
        binding.profileAppearanceRow.getRoot().setOnClickListener(v ->
                NavHostFragment.findNavController(this)
                        .navigate(R.id.actionBuyerProfileToAppearance));
        binding.profileSignOut.setOnClickListener(v -> confirmSignOut());
        binding.profileDeleteAccount.setOnClickListener(v -> confirmDeleteAccount());
        binding.profileRetry.setOnClickListener(v -> viewModel.retry());
    }

    private void observeViewModel() {
        viewModel.getProfileState().observe(getViewLifecycleOwner(), this::renderProfileState);
        viewModel.getAddressesState().observe(getViewLifecycleOwner(), state -> {
            if (state.getData() != null) {
                ProfileRenderer.renderAddresses(binding, addressAdapter, state.getData());
            }
        });
        viewModel.getBusy().observe(getViewLifecycleOwner(), isBusy -> {
            busy = isBusy;
            binding.profileSignOut.setEnabled(!busy);
            binding.profileDeleteAccount.setEnabled(!busy);
            renderLoading();
        });
        viewModel.getEvents().observe(getViewLifecycleOwner(), event -> {
            ProfileEvent content = event.consume();
            if (content != null) {
                handleEvent(content);
            }
        });
    }

    private void renderProfileState(@NonNull UiState<UserProfile> state) {
        boolean hasData = state.getData() != null;
        profileLoading = state.isLoading();
        renderLoading();
        binding.profileScroll.setVisibility(hasData ? View.VISIBLE : View.INVISIBLE);
        AppError error = state.getError();
        boolean showError = error != null && !hasData;
        binding.profileErrorGroup.setVisibility(showError ? View.VISIBLE : View.GONE);
        if (showError) {
            binding.profileErrorText.setText(ErrorMessages.messageFor(error));
        }
        if (hasData) {
            ProfileRenderer.renderProfile(binding, state.getData());
        }
    }

    /** Shows the progress indicator while either the profile loads or an account action runs. */
    private void renderLoading() {
        binding.profileLoading.setVisibility(busy || profileLoading ? View.VISIBLE : View.GONE);
    }

    private void handleEvent(@NonNull ProfileEvent event) {
        switch (event) {
            case OFFLINE:
                showMessage(ErrorMessages.messageFor(AppError.Kind.NETWORK));
                break;
            case GENERIC_ERROR:
                showMessage(ErrorMessages.messageFor(AppError.Kind.UNKNOWN));
                break;
            case SIGNED_OUT:
            case ACCOUNT_DELETED:
                restartRouting();
                break;
            default:
                throw new IllegalStateException("Unhandled event: " + event);
        }
    }

    private void showMessage(@StringRes int message) {
        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
    }

    private void restartRouting() {
        startActivity(LauncherActivity.restartIntent(requireContext()));
    }

    @StringRes
    private static int messageFor(@NonNull ProfileFieldError error) {
        switch (error) {
            case NAME_EMPTY:
                return R.string.buyer_profile_error_name_empty;
            case NAME_TOO_LONG:
                return R.string.buyer_profile_error_name_long;
            case MOBILE_REQUIRED:
                return R.string.buyer_profile_error_mobile_required;
            case MOBILE_INVALID:
                return R.string.buyer_profile_error_mobile_invalid;
            default:
                throw new IllegalStateException("Unhandled error: " + error);
        }
    }

    private void onAddressAction(@NonNull Address address,
            @NonNull AddressAdapter.AddressAction action) {
        switch (action) {
            case EDIT:
                showAddressSheet(address);
                break;
            case DELETE:
                confirmDeleteAddress(address);
                break;
            case SET_DEFAULT:
                viewModel.setDefaultAddress(address.getId());
                break;
            default:
                throw new IllegalStateException("Unhandled action: " + action);
        }
    }

    private void showAddressSheet(@Nullable Address address) {
        AddressSheet.newInstance(address).show(getChildFragmentManager(), AddressSheet.TAG);
    }

    private void confirmDeleteAddress(@NonNull Address address) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.buyer_address_delete_title)
                .setMessage(getString(R.string.buyer_address_delete_message, address.getLine()))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete,
                        (dialog, which) -> viewModel.deleteAddress(address.getId()))
                .show();
    }

    private void confirmSignOut() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.buyer_profile_sign_out_title)
                .setMessage(R.string.buyer_profile_sign_out_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_sign_out,
                        (dialog, which) -> viewModel.signOut())
                .show();
    }

    private void confirmDeleteAccount() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.buyer_profile_delete_title)
                .setMessage(R.string.buyer_profile_delete_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.buyer_profile_delete_account,
                        (dialog, which) -> viewModel.deleteAccount(requireActivity()))
                .show();
    }

    @Override
    public void onDestroyView() {
        binding.profileAddressList.setAdapter(null);
        binding = null;
        super.onDestroyView();
    }
}
