package com.h2ok.prannsss.app.ui.auth;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.databinding.FragmentAuthOnboardingBinding;
import com.h2ok.prannsss.app.ui.LauncherActivity;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.BounceTouchHelper;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/** Three-step buyer onboarding: about you, your address and privacy consent, then staying in the loop. */
@AndroidEntryPoint
public class OnboardingFragment extends Fragment {

    private FragmentAuthOnboardingBinding binding;
    private OnboardingViewModel viewModel;
    private boolean nameTouched;
    @Nullable
    private Snackbar errorSnackbar;
    private ActivityResultLauncher<String> notificationPermission;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Registered before the fragment starts, as the result API requires.
        notificationPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(),
                granted -> renderNotificationsButton());
        ScreenTransitions.forDetail(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentAuthOnboardingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(OnboardingViewModel.class);
        BounceTouchHelper.attach(binding.onboardingPrimary);
        BounceTouchHelper.attach(binding.onboardingBack);
        binding.onboardingPrimary.setOnClickListener(v -> onPrimary());
        binding.onboardingBack.setOnClickListener(v -> viewModel.back());
        binding.onboardingSwitchAccount.setOnClickListener(v -> viewModel.useDifferentAccount());
        binding.onboardingEmailRow.setOnSwitchChangeListener(
                (row, checked) -> viewModel.setEmailNotifications(checked));
        binding.onboardingNotificationsButton.setOnClickListener(
                v -> notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS));
        BounceTouchHelper.attach(binding.onboardingNotificationsButton);
        binding.onboardingName.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (binding.onboardingName.hasFocus()) {
                    nameTouched = true;
                }
            }
        });
        OnBackPressedCallback backCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                viewModel.back();
            }
        };
        requireActivity().getOnBackPressedDispatcher()
                .addCallback(getViewLifecycleOwner(), backCallback);

        viewModel.getStep().observe(getViewLifecycleOwner(), step -> {
            renderStep(step);
            backCallback.setEnabled(step != OnboardingViewModel.STEP_ABOUT);
        });
        viewModel.getEmailNotifications().observe(getViewLifecycleOwner(),
                enabled -> binding.onboardingEmailRow.setSwitchChecked(Boolean.TRUE.equals(enabled)));
        viewModel.getErrors().observe(getViewLifecycleOwner(), this::renderErrors);
        viewModel.getSubmitState().observe(getViewLifecycleOwner(), this::renderSubmit);
        viewModel.getSubmitErrors().observe(getViewLifecycleOwner(), this::showSubmitError);
        viewModel.getSignedOut().observe(getViewLifecycleOwner(), event -> {
            if (event.consume() != null) {
                startActivity(LauncherActivity.restartIntent(requireContext()));
            }
        });
        viewModel.getSuggestedName().observe(getViewLifecycleOwner(), name -> {
            if (!nameTouched && textOf(binding.onboardingName).trim().isEmpty()) {
                binding.onboardingName.setText(name);
            }
        });
    }

    private void onPrimary() {
        Integer step = viewModel.getStep().getValue();
        if (Integer.valueOf(OnboardingViewModel.STEP_ABOUT).equals(step)) {
            viewModel.continueFromAbout(textOf(binding.onboardingName),
                    mobileText());
        } else if (Integer.valueOf(OnboardingViewModel.STEP_ADDRESS).equals(step)) {
            viewModel.continueFromAddress(textOf(binding.onboardingLine), textOf(binding.onboardingBarangay),
                    textOf(binding.onboardingCity), binding.onboardingConsent.isChecked());
        } else {
            viewModel.submit(textOf(binding.onboardingName), mobileText(),
                    textOf(binding.onboardingLine), textOf(binding.onboardingBarangay),
                    textOf(binding.onboardingCity), textOf(binding.onboardingLandmark),
                    binding.onboardingConsent.isChecked());
        }
    }

    /** The typed mobile as +63 and the digits typed so far, or empty when nothing was typed. */
    @NonNull
    private String mobileText() {
        return binding.onboardingMobileLayout.getTypedText();
    }

    private void renderStep(int step) {
        boolean about = step == OnboardingViewModel.STEP_ABOUT;
        boolean address = step == OnboardingViewModel.STEP_ADDRESS;
        boolean stay = step == OnboardingViewModel.STEP_STAY;
        binding.onboardingAboutGroup.setVisibility(about ? View.VISIBLE : View.GONE);
        binding.onboardingAddressGroup.setVisibility(address ? View.VISIBLE : View.GONE);
        binding.onboardingStayGroup.setVisibility(stay ? View.VISIBLE : View.GONE);
        binding.onboardingBack.setVisibility(about ? View.GONE : View.VISIBLE);
        binding.onboardingPrimary.setText(stay ? R.string.auth_finish : R.string.auth_continue);
        binding.onboardingHeader.setStep(step, OnboardingViewModel.STEP_COUNT, getString(titleFor(step)));
        renderNotificationsButton();
        binding.onboardingScroll.scrollTo(0, 0);
    }

    @StringRes
    private static int titleFor(int step) {
        if (step == OnboardingViewModel.STEP_ABOUT) {
            return R.string.auth_onboarding_about_title;
        }
        return step == OnboardingViewModel.STEP_ADDRESS ? R.string.auth_onboarding_address_title
                : R.string.auth_onboarding_stay_title;
    }

    /** The permission button exists only where the permission does (Android 13+) and until it is granted. */
    private void renderNotificationsButton() {
        if (binding == null) {
            return;
        }
        boolean ask = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED;
        binding.onboardingNotificationsButton.setVisibility(ask ? View.VISIBLE : View.GONE);
    }

    private void renderErrors(@NonNull OnboardingErrors errors) {
        showError(binding.onboardingNameLayout, errors.get(OnboardingErrors.Field.NAME));
        showError(binding.onboardingMobileLayout, errors.get(OnboardingErrors.Field.MOBILE));
        showError(binding.onboardingLineLayout, errors.get(OnboardingErrors.Field.LINE));
        showError(binding.onboardingBarangayLayout, errors.get(OnboardingErrors.Field.BARANGAY));
        showError(binding.onboardingCityLayout, errors.get(OnboardingErrors.Field.CITY));
        boolean consentMissing = errors.get(OnboardingErrors.Field.CONSENT) != null;
        binding.onboardingConsentError.setVisibility(consentMissing ? View.VISIBLE : View.GONE);
    }

    private void showError(TextInputLayout layout, @Nullable OnboardingErrors.Problem problem) {
        layout.setError(problem == null ? null : getString(messageFor(layout.getId(), problem)));
    }

    @StringRes
    private static int messageFor(int layoutId, OnboardingErrors.Problem problem) {
        if (layoutId == R.id.onboardingNameLayout) {
            return problem == OnboardingErrors.Problem.TOO_LONG
                    ? R.string.auth_error_name_too_long : R.string.auth_error_name_required;
        }
        if (layoutId == R.id.onboardingMobileLayout) {
            return problem == OnboardingErrors.Problem.INVALID
                    ? R.string.auth_error_mobile_invalid : R.string.auth_error_mobile_required;
        }
        if (layoutId == R.id.onboardingLineLayout) {
            return R.string.auth_error_line_required;
        }
        if (layoutId == R.id.onboardingBarangayLayout) {
            return R.string.auth_error_barangay_required;
        }
        return R.string.auth_error_city_required;
    }

    private void renderSubmit(@Nullable UiState<AuthDestination> state) {
        boolean loading = state != null && state.isLoading();
        binding.onboardingProgress.setVisibility(loading ? View.VISIBLE : View.INVISIBLE);
        binding.onboardingPrimary.setEnabled(!loading);
        binding.onboardingBack.setEnabled(!loading);
        binding.onboardingSwitchAccount.setEnabled(!loading);
        binding.onboardingEmailRow.setEnabled(!loading);
        binding.onboardingNotificationsButton.setEnabled(!loading);
        if (loading) {
            dismissErrorSnackbar();
            return;
        }
        if (state != null && state.getStatus() == UiState.Status.SUCCESS
                && state.getData() != null) {
            AuthRouter.launch(requireContext(), state.getData());
            requireActivity().finish();
        }
    }

    private void showSubmitError(@NonNull ConsumableEvent<AppError> event) {
        AppError error = event.consume();
        if (error == null) {
            return;
        }
        dismissErrorSnackbar();
        errorSnackbar = Snackbar.make(binding.getRoot(), ErrorMessages.messageFor(error),
                        Snackbar.LENGTH_INDEFINITE)
                .setAction(R.string.action_retry, v -> onPrimary());
        errorSnackbar.show();
    }

    private void dismissErrorSnackbar() {
        if (errorSnackbar != null) {
            errorSnackbar.dismiss();
            errorSnackbar = null;
        }
    }

    @NonNull
    private static String textOf(@NonNull TextInputEditText field) {
        Editable text = field.getText();
        return text == null ? "" : text.toString();
    }

    @Override
    public void onDestroyView() {
        dismissErrorSnackbar();
        super.onDestroyView();
        binding = null;
    }
}
