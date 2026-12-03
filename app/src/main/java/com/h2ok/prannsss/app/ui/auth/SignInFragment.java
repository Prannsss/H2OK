package com.h2ok.prannsss.app.ui.auth;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentAuthSignInBinding;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.BounceTouchHelper;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/** Welcome screen with the single "Continue with Google" button. */
@AndroidEntryPoint
public class SignInFragment extends Fragment {

    private FragmentAuthSignInBinding binding;
    private SignInViewModel viewModel;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentAuthSignInBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(SignInViewModel.class);
        BounceTouchHelper.attach(binding.signInButton);
        binding.signInButton.setOnClickListener(v -> viewModel.signIn(requireActivity()));
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getNavigation().observe(getViewLifecycleOwner(), this::navigate);
    }

    private void render(@Nullable UiState<AuthDestination> state) {
        boolean loading = state != null && state.isLoading();
        binding.signInProgress.setVisibility(loading ? View.VISIBLE : View.INVISIBLE);
        binding.signInButton.setEnabled(!loading);
        binding.signInError.setVisibility(View.GONE);
        binding.signInButton.setText(loading ? R.string.auth_signing_in
                : R.string.auth_continue_with_google);
        if (state == null || loading) {
            return;
        }
        if (state.getStatus() == UiState.Status.ERROR && state.getError() != null) {
            binding.signInError.setText(ErrorMessages.signInMessageFor(state.getError()));
            binding.signInError.setVisibility(View.VISIBLE);
            binding.signInButton.setText(R.string.action_retry);
        }
    }

    private void navigate(@NonNull ConsumableEvent<AuthDestination> event) {
        AuthDestination destination = event.consume();
        if (destination == null) {
            return;
        }
        if (destination == AuthDestination.ONBOARDING) {
            NavHostFragment.findNavController(this).navigate(R.id.action_signIn_to_onboarding);
        } else {
            AuthRouter.launch(requireContext(), destination);
            requireActivity().finish();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
