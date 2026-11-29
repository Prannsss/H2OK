package com.h2ok.prannsss.app.ui.auth;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.databinding.AuthItemIntroSlideBinding;

import java.util.List;

/** Shows {@link IntroSlide}s in the intro ViewPager2. */
public final class IntroSlideAdapter extends RecyclerView.Adapter<IntroSlideAdapter.Holder> {

    private final List<IntroSlide> slides;

    /**
     * Creates the adapter.
     *
     * @param slides the slides to show
     */
    public IntroSlideAdapter(@NonNull List<IntroSlide> slides) {
        this.slides = List.copyOf(slides);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(AuthItemIntroSlideBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        IntroSlide slide = slides.get(position);
        holder.binding.slideImage.setImageResource(slide.getImageRes());
        holder.binding.slideTitle.setText(slide.getTitleRes());
        holder.binding.slideBody.setText(slide.getBodyRes());
    }

    @Override
    public int getItemCount() {
        return slides.size();
    }

    /** Holds one slide's views. */
    static final class Holder extends RecyclerView.ViewHolder {
        private final AuthItemIntroSlideBinding binding;

        Holder(AuthItemIntroSlideBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
