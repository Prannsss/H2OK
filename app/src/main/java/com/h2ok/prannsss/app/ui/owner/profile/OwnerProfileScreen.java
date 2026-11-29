package com.h2ok.prannsss.app.ui.owner.profile;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.databinding.FragmentOwnerProfileBinding;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.LockedFieldView;

import java.util.Objects;

/**
 * Draws the owner Profile layout from its view model and forwards the owner's actions to it. The
 * fragment (or a preview) supplies a {@link Host} for messages.
 */
public final class OwnerProfileScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Shows a short message.
         *
         * @param messageRes the message string resource
         */
        void showMessage(@StringRes int messageRes);
    }

    private final FragmentOwnerProfileBinding binding;
    private final OwnerProfileViewModel viewModel;
    private final Host host;

    private OwnerProfileScreen(FragmentOwnerProfileBinding binding,
            OwnerProfileViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
    }

    /**
     * Connects the layout to the view model.
     *
     * @param binding the owner Profile layout
     * @param viewModel the screen's view model
     * @param owner the lifecycle that limits the observers
     * @param host where messages are shown
     */
    public static void bind(@NonNull FragmentOwnerProfileBinding binding,
            @NonNull OwnerProfileViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull Host host) {
        OwnerProfileScreen screen = new OwnerProfileScreen(
                Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"),
                Objects.requireNonNull(host, "host"));
        Objects.requireNonNull(owner, "owner");
        screen.setUpFields();
        binding.ownerProfileRetry.setOnClickListener(v -> viewModel.retry());
        viewModel.getProfile().observe(owner, screen::render);
        viewModel.getEvents().observe(owner, event -> {
            OwnerProfileEvent content = event.consume();
            if (content != null) {
                screen.handle(content);
            }
        });
    }

    private void setUpFields() {
        binding.ownerProfileNameField.setOnSaveListener((field, value) -> {
            OwnerProfileFieldError problem = viewModel.saveFullName(value);
            return report(field, problem);
        });
        binding.ownerProfileMobileField.setOnSaveListener((field, value) -> {
            OwnerProfileFieldError problem = viewModel.saveMobile(value);
            return report(field, problem);
        });
    }

    private boolean report(LockedFieldView field,
            OwnerProfileFieldError problem) {
        if (problem == null) {
            field.setError(null);
            return true;
        }
        if (problem == OwnerProfileFieldError.OFFLINE) {
            field.setError(null);
            host.showMessage(ErrorMessages.messageFor(AppError.Kind.NETWORK));
        } else {
            field.setError(binding.getRoot().getContext().getString(messageFor(problem)));
        }
        return false;
    }

    private void render(@NonNull UiState<UserProfile> state) {
        UserProfile profile = state.getData();
        binding.ownerProfileLoading.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
        binding.ownerProfileScroll.setVisibility(profile == null ? View.INVISIBLE : View.VISIBLE);
        AppError error = state.getError();
        boolean showError = error != null && profile == null;
        binding.ownerProfileErrorGroup.setVisibility(showError ? View.VISIBLE : View.GONE);
        if (showError) {
            binding.ownerProfileErrorText.setText(ErrorMessages.messageFor(error));
        }
        if (profile != null) {
            renderProfile(profile);
        }
    }

    private void renderProfile(UserProfile profile) {
        binding.ownerProfileAvatar.setText(profile.initial());
        binding.ownerProfileAvatar.setContentDescription(binding.getRoot().getContext().getString(
                R.string.profile_card_avatar_description, profile.initial()));
        binding.ownerProfileName.setText(profile.getFullName());
        binding.ownerProfileEmail.setText(profile.getEmail());
        binding.ownerProfileEmailField.setText(profile.getEmail());
        if (!binding.ownerProfileNameField.isEditing()) {
            binding.ownerProfileNameField.setValue(profile.getFullName());
        }
        if (!binding.ownerProfileMobileField.isEditing()) {
            PhoneNumber mobile = profile.getMobile();
            binding.ownerProfileMobileField.setValue(mobile == null ? "" : mobile.display());
        }
    }

    private void handle(OwnerProfileEvent event) {
        switch (event) {
            case SAVED:
                host.showMessage(R.string.owner_profile_saved);
                break;
            case OFFLINE:
                host.showMessage(ErrorMessages.messageFor(AppError.Kind.NETWORK));
                break;
            case GENERIC_ERROR:
                host.showMessage(ErrorMessages.messageFor(AppError.Kind.UNKNOWN));
                break;
            default:
                throw new IllegalStateException("Unhandled event: " + event);
        }
        if (event != OwnerProfileEvent.SAVED) {
            // A failed save leaves the typed text in the field; show the stored values again.
            binding.getRoot().post(this::showStoredValues);
        }
    }

    private void showStoredValues() {
        UiState<UserProfile> state = viewModel.getProfile().getValue();
        if (state != null && state.getData() != null) {
            renderProfile(state.getData());
        }
    }

    @StringRes
    private static int messageFor(OwnerProfileFieldError error) {
        switch (error) {
            case NAME_EMPTY:
                return R.string.buyer_profile_error_name_empty;
            case NAME_TOO_LONG:
                return R.string.buyer_profile_error_name_long;
            case MOBILE_INVALID:
                return R.string.buyer_profile_error_mobile_invalid;
            default:
                throw new IllegalStateException("No message for error: " + error);
        }
    }
}
