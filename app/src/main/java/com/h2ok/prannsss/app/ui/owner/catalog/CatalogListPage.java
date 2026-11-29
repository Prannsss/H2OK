package com.h2ok.prannsss.app.ui.owner.catalog;

import android.annotation.SuppressLint;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.h2ok.prannsss.app.databinding.ViewCatalogListPageBinding;

import java.util.List;
import java.util.Objects;

/**
 * One list tab (Containers, Water or Add-ons): owns the adapter and attaches it, with drag
 * reordering, to the page view when the pager creates it.
 */
public final class CatalogListPage {

    private final CatalogListAdapter adapter = new CatalogListAdapter();
    private final int emptyTextRes;
    private List<CatalogRow> rows = List.of();
    private ViewCatalogListPageBinding binding;

    /**
     * Creates the page controller.
     *
     * @param emptyTextRes the text shown when the list is empty
     */
    public CatalogListPage(@StringRes int emptyTextRes) {
        this.emptyTextRes = emptyTextRes;
    }

    /** Returns the adapter, to set its listeners. */
    @NonNull
    public CatalogListAdapter getAdapter() {
        return adapter;
    }

    /**
     * Connects the adapter to an inflated page.
     *
     * @param page the inflated page view
     */
    public void attach(@NonNull View page) {
        binding = ViewCatalogListPageBinding.bind(Objects.requireNonNull(page, "page"));
        binding.catalogListRecycler.setLayoutManager(
                new LinearLayoutManager(page.getContext()));
        binding.catalogListRecycler.setAdapter(adapter);
        binding.catalogListRecycler.setItemAnimator(null);
        ItemTouchHelper helper = new ItemTouchHelper(new ReorderCallback(adapter));
        helper.attachToRecyclerView(binding.catalogListRecycler);
        adapter.setOnDragStartListener(helper::startDrag);
        binding.catalogListEmpty.setText(emptyTextRes);
        render();
    }

    /**
     * Shows rows.
     *
     * @param newRows the rows in display order
     */
    public void submit(@NonNull List<CatalogRow> newRows) {
        rows = List.copyOf(newRows);
        adapter.submitRows(rows);
        render();
    }

    /** Draws every row again from its data, for example to put a switch back after a failed save. */
    @SuppressLint("NotifyDataSetChanged")
    public void refresh() {
        adapter.notifyDataSetChanged();
    }

    private void render() {
        if (binding != null) {
            binding.catalogListEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }
}
