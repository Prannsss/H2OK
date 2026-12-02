package com.h2ok.prannsss.app.ui.owner.catalog;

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

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.databinding.FragmentCatalogRecipeEditorBinding;
import com.h2ok.prannsss.app.ui.components.ScreenDiscardGuard;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/** "What one sale uses": edits the stock recipe of a price pair or an add-on. */
@AndroidEntryPoint
public class RecipeEditorFragment extends Fragment implements RecipeEditorScreen.Host {

    /** Fragment result key sent to the catalog screen after a successful save. */
    public static final String RESULT_SAVED = "catalogRecipeSaved";

    private FragmentCatalogRecipeEditorBinding binding;

    /**
     * Builds the navigation arguments of the editor.
     *
     * @param kind what the recipe belongs to
     * @param primaryId the size id for a price pair, or the add-on id
     * @param secondaryId the water type id for a price pair, otherwise null
     * @return the arguments
     */
    @NonNull
    public static Bundle args(@NonNull RecipeTargetKind kind, @NonNull String primaryId,
            @Nullable String secondaryId) {
        Bundle args = new Bundle();
        args.putString(RecipeEditorViewModel.ARG_KIND, kind.name());
        args.putString(RecipeEditorViewModel.ARG_PRIMARY_ID, primaryId);
        if (secondaryId != null) {
            args.putString(RecipeEditorViewModel.ARG_SECONDARY_ID, secondaryId);
        }
        return args;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentCatalogRecipeEditorBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        RecipeEditorViewModel viewModel =
                new ViewModelProvider(this).get(RecipeEditorViewModel.class);
        ScreenDiscardGuard guard = ScreenDiscardGuard.attach(this, () -> {
            RecipeFormState form = viewModel.getForm().getValue();
            return form != null && form.isDirty();
        });
        binding.catalogRecipeToolbar.setNavigationOnClickListener(v -> guard.requestLeave());
        RecipeEditorScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void showMessage(@StringRes int messageRes) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), messageRes, Snackbar.LENGTH_SHORT).show();
        }
    }

    @Override
    public void closeSaved() {
        getParentFragmentManager().setFragmentResult(RESULT_SAVED, new Bundle());
        NavHostFragment.findNavController(this).navigateUp();
    }
}
