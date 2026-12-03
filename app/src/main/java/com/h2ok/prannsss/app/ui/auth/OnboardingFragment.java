package com.h2ok.prannsss.app.ui.auth;

import android.os.Bundle;
import android.text.Editable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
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

/** Two-step buyer onboarding: about you, then your address and privacy consent. */
@AndroidEntryPoint
public class OnboardingFragment extends Fragment {

    private FragmentAuthOnboardingBinding binding;
    private OnboardingViewModel viewModel;
    private boolean nameTouched;
    @Nullable
    private Snackbar errorSnackbar;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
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
            backCallback.setEnabled(step == OnboardingViewModel.STEP_ADDRESS);
        });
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
        if (Integer.valueOf(OnboardingViewModel.STEP_ABOUT).equals(viewModel.getStep().getValue())) {
            viewModel.continueFromAbout(textOf(binding.onboardingName),
                    mobileText());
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
        binding.onboardingAboutGroup.setVisibility(about ? View.VISIBLE : View.GONE);
        binding.onboardingAddressGroup.setVisibility(about ? View.GONE : View.VISIBLE);
        binding.onboardingBack.setVisibility(about ? View.GONE : View.VISIBLE);
        binding.onboardingPrimary.setText(about ? R.string.auth_continue : R.string.auth_finish);
        binding.onboardingHeader.setStep(step, 2, getString(about
                ? R.string.auth_onboarding_about_title : R.string.auth_onboarding_address_title));
        binding.onboardingScroll.scrollTo(0, 0);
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
