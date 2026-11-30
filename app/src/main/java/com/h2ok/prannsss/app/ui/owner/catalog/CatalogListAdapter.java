package com.h2ok.prannsss.app.ui.owner.catalog;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ItemCatalogRowBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * Rows of the Containers, Water and Add-ons tabs: name, detail, an on/off switch and a drag
 * handle. New rows are applied with DiffUtil. The adapter keeps its own order while a row is
 * dragged and reports the final order once the row is dropped.
 */
public class CatalogListAdapter extends RecyclerView.Adapter<CatalogListAdapter.RowHolder> {

    /** Receives a tap on a row. */
    @FunctionalInterface
    public interface OnRowClickListener {
        /**
         * Called when the row was tapped.
         *
         * @param row the row
         */
        void onRowClick(@NonNull CatalogRow row);
    }

    /** Receives a flip of a row's switch. */
    @FunctionalInterface
    public interface OnActiveChangedListener {
        /**
         * Called when the owner flipped the switch.
         *
         * @param row the row as it was shown
         * @param active the new state
         */
        void onActiveChanged(@NonNull CatalogRow row, boolean active);
    }

    /** Receives the ids in their new order once a row is dropped. */
    @FunctionalInterface
    public interface OnOrderChangedListener {
        /**
         * Called after a drag finished with a different order.
         *
         * @param idsInOrder the item ids, first is shown first
         */
        void onOrderChanged(@NonNull List<String> idsInOrder);
    }

    /** Asks the owner of the touch helper to start dragging a row. */
    @FunctionalInterface
    public interface OnDragStartListener {
        /**
         * Called when the owner pressed a drag handle.
         *
         * @param holder the row to drag
         */
        void onDragStart(@NonNull RecyclerView.ViewHolder holder);
    }

    private static final float INACTIVE_ALPHA = 0.72f;
    private static final AccessibilityActionCompat MOVE_UP_ACTION = new AccessibilityActionCompat(
            R.id.catalog_action_move_up, null);
    private static final AccessibilityActionCompat MOVE_DOWN_ACTION = new AccessibilityActionCompat(
            R.id.catalog_action_move_down, null);

    @Nullable
    private OnRowClickListener clickListener;
    @Nullable
    private OnActiveChangedListener activeListener;
    @Nullable
    private OnOrderChangedListener orderListener;
    @Nullable
    private OnDragStartListener dragListener;
    private List<CatalogRow> rows = new ArrayList<>();
    @Nullable
    private List<String> orderBeforeDrag;

    /** Sets the row tap listener. */
    public void setOnRowClickListener(@Nullable OnRowClickListener listener) {
        this.clickListener = listener;
    }

    /** Sets the switch listener. */
    public void setOnActiveChangedListener(@Nullable OnActiveChangedListener listener) {
        this.activeListener = listener;
    }

    /** Sets the listener told about a new order. */
    public void setOnOrderChangedListener(@Nullable OnOrderChangedListener listener) {
        this.orderListener = listener;
    }

    /** Sets the listener that starts a drag. */
    public void setOnDragStartListener(@Nullable OnDragStartListener listener) {
        this.dragListener = listener;
    }

    /**
     * Shows new rows, animating only what changed. Ignored while a row is being dragged, so the
     * list does not jump under the finger.
     *
     * @param newRows the rows in display order
     */
    public void submitRows(@NonNull List<CatalogRow> newRows) {
        if (orderBeforeDrag != null) {
            return;
        }
        List<CatalogRow> old = rows;
        List<CatalogRow> next = List.copyOf(newRows);
        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return old.size();
            }

            @Override
            public int getNewListSize() {
                return next.size();
            }

            @Override
            public boolean areItemsTheSame(int oldPosition, int newPosition) {
                return old.get(oldPosition).getId().equals(next.get(newPosition).getId());
            }

            @Override
            public boolean areContentsTheSame(int oldPosition, int newPosition) {
                return old.get(oldPosition).equals(next.get(newPosition));
            }
        });
        rows = new ArrayList<>(next);
        diff.dispatchUpdatesTo(this);
    }

    /**
     * Moves a row while it is dragged.
     *
     * @param from the old position
     * @param to the new position
     */
    public void moveRow(int from, int to) {
        if (orderBeforeDrag == null) {
            orderBeforeDrag = ids();
        }
        CatalogRow moved = rows.remove(from);
        rows.add(to, moved);
        notifyItemMoved(from, to);
    }

    /**
     * Moves the row at a position by one place, for accessibility actions. Reports the new order
     * through the same listener a drag uses. Does nothing when the row cannot move that way.
     *
     * @param position the row's current position
     * @param delta -1 to move up, 1 to move down
     */
    public void moveRowBy(int position, int delta) {
        int to = position + delta;
        if (position < 0 || position >= rows.size() || to < 0 || to >= rows.size()) {
            return;
        }
        moveRow(position, to);
        finishDrag();
    }

    /** Ends a drag and reports the order when it changed. */
    public void finishDrag() {
        List<String> before = orderBeforeDrag;
        orderBeforeDrag = null;
        if (before == null) {
            return;
        }
        List<String> after = ids();
        if (!after.equals(before) && orderListener != null) {
            orderListener.onOrderChanged(after);
        }
    }

    /** Returns the ids of the rows in their current order. */
    @NonNull
    public List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (CatalogRow row : rows) {
            ids.add(row.getId());
        }
        return ids;
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    @NonNull
    @Override
    public RowHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new RowHolder(ItemCatalogRowBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RowHolder holder, int position) {
        holder.bind(rows.get(position), position);
    }

    /** Holds the views of one row. */
    public class RowHolder extends RecyclerView.ViewHolder {

        private final ItemCatalogRowBinding binding;
        private CatalogRow row;

        @SuppressLint("ClickableViewAccessibility")
        RowHolder(@NonNull ItemCatalogRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
            binding.getRoot().setOnClickListener(v -> {
                if (row != null && clickListener != null) {
                    clickListener.onRowClick(row);
                }
            });
            binding.catalogRowSwitch.setOnCheckedChangeListener((button, checked) -> {
                if (button.isPressed() && row != null && activeListener != null) {
                    activeListener.onActiveChanged(row, checked);
                }
            });
            binding.catalogRowHandle.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN && dragListener != null) {
                    dragListener.onDragStart(this);
                }
                return false;
            });
        }

        void bind(@NonNull CatalogRow item, int position) {
            row = item;
            updateMoveActions(position);
            binding.catalogRowTitle.setText(item.getTitle());
            binding.catalogRowDetail.setText(item.getDetail());
            binding.catalogRowDetail.setVisibility(
                    item.getDetail().isEmpty() ? View.GONE : View.VISIBLE);
            binding.catalogRowHidden.setVisibility(
                    item.isActive() ? View.GONE : View.VISIBLE);
            binding.catalogRowSwitch.setChecked(item.isActive());
            binding.getRoot().setAlpha(item.isActive() ? 1f : INACTIVE_ALPHA);
            binding.catalogRowHandle.setContentDescription(binding.getRoot().getContext()
                    .getString(R.string.catalog_row_drag_handle, item.getTitle()));
            binding.catalogRowSwitch.setContentDescription(binding.getRoot().getContext()
                    .getString(R.string.catalog_row_active_switch, item.getTitle()));
        }

        /** Offers only the move actions that apply at this position. */
        private void updateMoveActions(int position) {
            if (position > 0) {
                ViewCompat.replaceAccessibilityAction(binding.getRoot(), MOVE_UP_ACTION,
                        binding.getRoot().getContext().getString(R.string.catalog_row_move_up),
                        (view, arguments) -> {
                            moveRowBy(getBindingAdapterPosition(), -1);
                            return true;
                        });
            } else {
                ViewCompat.removeAccessibilityAction(binding.getRoot(),
                        R.id.catalog_action_move_up);
            }
            if (position < rows.size() - 1) {
                ViewCompat.replaceAccessibilityAction(binding.getRoot(), MOVE_DOWN_ACTION,
                        binding.getRoot().getContext().getString(R.string.catalog_row_move_down),
                        (view, arguments) -> {
                            moveRowBy(getBindingAdapterPosition(), 1);
                            return true;
                        });
            } else {
                ViewCompat.removeAccessibilityAction(binding.getRoot(),
                        R.id.catalog_action_move_down);
            }
        }
    }

}
