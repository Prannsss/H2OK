package com.h2ok.prannsss.app.ui.owner.catalog;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.R;

/** Creates the five tab pages of the Catalog &amp; prices screen. */
public final class CatalogPagerAdapter extends RecyclerView.Adapter<CatalogPagerAdapter.PageHolder> {

    /** Receives each page when it is created, so the screen can connect its content. */
    @FunctionalInterface
    public interface OnPageCreatedListener {
        /**
         * Called once per created page.
         *
         * @param tab which tab the page belongs to
         * @param page the inflated page view
         */
        void onPageCreated(@NonNull CatalogTab tab, @NonNull View page);
    }

    private static final CatalogTab[] TABS = CatalogTab.values();

    @Nullable
    private final OnPageCreatedListener listener;

    /**
     * Creates the adapter.
     *
     * @param listener told about every created page
     */
    public CatalogPagerAdapter(@Nullable OnPageCreatedListener listener) {
        this.listener = listener;
    }

    @Override
    public int getItemCount() {
        return TABS.length;
    }

    @Override
    public int getItemViewType(int position) {
        return position;
    }

    @NonNull
    @Override
    public PageHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        CatalogTab tab = TABS[viewType];
        View page = LayoutInflater.from(parent.getContext()).inflate(layoutOf(tab), parent, false);
        page.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (listener != null) {
            listener.onPageCreated(tab, page);
        }
        return new PageHolder(page);
    }

    @Override
    public void onBindViewHolder(@NonNull PageHolder holder, int position) {
        // Pages are bound once, when created.
    }

    @LayoutRes
    private static int layoutOf(CatalogTab tab) {
        switch (tab) {
            case PRICES:
                return R.layout.view_catalog_prices_page;
            case FEES:
                return R.layout.view_catalog_fees_page;
            case CONTAINERS:
            case WATER:
            case ADDONS:
            default:
                return R.layout.view_catalog_list_page;
        }
    }

    /** Holds one page view. */
    public static final class PageHolder extends RecyclerView.ViewHolder {
        PageHolder(@NonNull View itemView) {
            super(itemView);
        }
    }
}
