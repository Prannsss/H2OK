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
import androidx.viewpager2.widget.ViewPager2;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentAuthIntroBinding;
import com.h2ok.prannsss.app.ui.components.BounceTouchHelper;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/** First-run carousel: three slides, Skip and Next / Get started. */
@AndroidEntryPoint
public class IntroFragment extends Fragment {

    private FragmentAuthIntroBinding binding;
    private IntroViewModel viewModel;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentAuthIntroBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(IntroViewModel.class);
        int pageCount = viewModel.getSlides().size();
        binding.introPager.setAdapter(new IntroSlideAdapter(viewModel.getSlides()));
        binding.introDots.setPages(pageCount, binding.introPager.getCurrentItem());
        binding.introPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                showPage(position);
            }
        });
        BounceTouchHelper.attach(binding.introNext);
        BounceTouchHelper.attach(binding.introSkip);
        binding.introSkip.setOnClickListener(v -> finishIntro());
        binding.introNext.setOnClickListener(v -> {
            int page = binding.introPager.getCurrentItem();
            if (viewModel.isLastPage(page)) {
                finishIntro();
            } else {
                binding.introPager.setCurrentItem(page + 1, true);
            }
        });
        showPage(binding.introPager.getCurrentItem());
    }

    private void showPage(int position) {
        boolean last = viewModel.isLastPage(position);
        binding.introDots.setSelected(position);
        binding.introNext.setText(last ? R.string.auth_get_started : R.string.auth_next);
        binding.introSkip.setVisibility(last ? View.INVISIBLE : View.VISIBLE);
    }

    private void finishIntro() {
        viewModel.markSeen();
        NavHostFragment.findNavController(this).navigate(R.id.action_intro_to_signIn);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
