package com.h2ok.prannsss.app.ui.common;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentComingSoonBinding;

/** Placeholder tab for features built in later stages. Pass the tab title as a string resource. */
public class ComingSoonFragment extends Fragment {

    /** Argument key for the title string resource id. */
    public static final String ARG_TITLE_RES = "titleRes";

    private FragmentComingSoonBinding binding;

    /** Creates the placeholder with a title. */
    @NonNull
    public static ComingSoonFragment newInstance(@StringRes int titleRes) {
        ComingSoonFragment fragment = new ComingSoonFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_TITLE_RES, titleRes);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentComingSoonBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        int titleRes = getArguments() == null ? 0 : getArguments().getInt(ARG_TITLE_RES, 0);
        binding.comingSoonTitle.setText(titleRes == 0 ? R.string.coming_soon_title : titleRes);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
