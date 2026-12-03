package com.h2ok.prannsss.app.ui.owner.maintenance;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ItemMaintenanceTaskBinding;
import com.h2ok.prannsss.app.domain.maintenance.DueStatus;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.ui.components.StatusChip;
import com.h2ok.prannsss.app.ui.motion.CheckPulse;

import java.time.LocalDate;

/** Shows maintenance tasks as cards with the interval, last done, next due, a status chip and Mark done. */
public class MaintenanceRowAdapter extends ListAdapter<MaintenanceRow, MaintenanceRowAdapter.RowHolder> {

    /** Receives taps on a card or on its Mark done button. */
    @FunctionalInterface
    public interface OnRowClickListener {
        /**
         * Called when a card or button is tapped.
         *
         * @param row the row that was tapped
         */
        void onRowClick(@NonNull MaintenanceRow row);
    }

    private static final DiffUtil.ItemCallback<MaintenanceRow> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull MaintenanceRow oldItem, @NonNull MaintenanceRow newItem) {
            return oldItem.getTask().getId().equals(newItem.getTask().getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull MaintenanceRow oldItem, @NonNull MaintenanceRow newItem) {
            return oldItem.equals(newItem);
        }
    };

    @Nullable
    private final OnRowClickListener editListener;
    @Nullable
    private final OnRowClickListener markDoneListener;
    private LocalDate today = LocalDate.now();

    /**
     * Creates the adapter.
     *
     * @param editListener receives card taps, may be null
     * @param markDoneListener receives Mark done taps, may be null
     */
    public MaintenanceRowAdapter(@Nullable OnRowClickListener editListener,
            @Nullable OnRowClickListener markDoneListener) {
        super(DIFF);
        this.editListener = editListener;
        this.markDoneListener = markDoneListener;
    }

    /**
     * Sets the day the dates are written against (the year shows only when it is not this one).
     *
     * @param day today in Manila, required
     */
    public void setToday(@NonNull LocalDate day) {
        this.today = day;
    }

    @NonNull
    @Override
    public RowHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new RowHolder(ItemMaintenanceTaskBinding.inflate(LayoutInflater.from(parent.getContext()),
                parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RowHolder holder, int position) {
        holder.bind(getItem(position));
    }

    @Override
    public void onViewRecycled(@NonNull RowHolder holder) {
        holder.stopPulse();
        super.onViewRecycled(holder);
    }

    /** Holds one task card. */
    final class RowHolder extends RecyclerView.ViewHolder {
        private final ItemMaintenanceTaskBinding binding;
        @Nullable
        private String boundTaskId;
        @Nullable
        private LocalDate boundLastDone;

        RowHolder(ItemMaintenanceTaskBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void stopPulse() {
            CheckPulse.cancel(binding.maintenanceRowDone);
        }

        void bind(MaintenanceRow row) {
            Context context = binding.getRoot().getContext();
            MaintenanceTask task = row.getTask();
            boolean sameTaskDoneNow = task.getId().equals(boundTaskId)
                    && task.getLastDone() != null && !task.getLastDone().equals(boundLastDone)
                    && binding.getRoot().isAttachedToWindow();
            boundTaskId = task.getId();
            boundLastDone = task.getLastDone();
            binding.maintenanceRowName.setText(task.getName());
            binding.maintenanceRowInterval.setText(context.getResources().getQuantityString(
                    R.plurals.maintenance_every_days, task.getIntervalDays(), task.getIntervalDays()));
            binding.maintenanceRowLastDone.setText(task.getLastDone() == null
                    ? context.getString(R.string.maintenance_last_done_never)
                    : context.getString(R.string.maintenance_last_done,
                            MaintenanceTexts.date(task.getLastDone(), today)));
            binding.maintenanceRowNextDue.setText(context.getString(R.string.maintenance_next_due,
                    MaintenanceTexts.date(task.getNextDue(), today)));
            binding.maintenanceRowChip.setText(MaintenanceTexts.status(row.getStatus()));
            binding.maintenanceRowChip.setTone(tone(row.getStatus()));
            if (sameTaskDoneNow) {
                CheckPulse.play(binding.maintenanceRowDone);
            }
            binding.maintenanceRowDone.setContentDescription(
                    context.getString(R.string.maintenance_mark_done_description, task.getName()));
            binding.maintenanceRowCard.setOnClickListener(v -> {
                if (editListener != null) {
                    editListener.onRowClick(row);
                }
            });
            binding.maintenanceRowDone.setOnClickListener(v -> {
                if (markDoneListener != null) {
                    markDoneListener.onRowClick(row);
                }
            });
        }
    }

    @NonNull
    private static StatusChip.Tone tone(@NonNull DueStatus status) {
        switch (status) {
            case OVERDUE:
                return StatusChip.Tone.ERROR;
            case DUE_SOON:
                return StatusChip.Tone.WARNING;
            case OK:
            default:
                return StatusChip.Tone.SUCCESS;
        }
    }
}
