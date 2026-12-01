package com.h2ok.prannsss.app.ui.buyer.schedules;

import android.content.Context;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.ViewGroup;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ItemScheduleBinding;
import com.h2ok.prannsss.app.domain.schedule.Schedule;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The list of schedule cards on the Schedules tab. */
public class SchedulesAdapter extends ListAdapter<ScheduleCardModel, SchedulesAdapter.Holder> {

    /** What a card's overflow menu can do. */
    public enum MenuAction {
        /** Skip the next delivery. */
        SKIP,
        /** Put a skipped delivery back. */
        UNDO_SKIP,
        /** Open the editor. */
        EDIT,
        /** Delete the schedule. */
        DELETE
    }

    /** Hears what the buyer did on a card. */
    public interface Listener {
        /**
         * The on/off switch was flipped. The card keeps showing the saved state until it changes.
         *
         * @param scheduleId the schedule
         * @param active the state the buyer asked for
         */
        void onSwitch(@NonNull String scheduleId, boolean active);

        /**
         * A menu item was chosen.
         *
         * @param scheduleId the schedule
         * @param action what the buyer chose
         */
        void onMenu(@NonNull String scheduleId, @NonNull MenuAction action);
    }

    private static final DiffUtil.ItemCallback<ScheduleCardModel> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull ScheduleCardModel oldItem, @NonNull ScheduleCardModel newItem) {
            return oldItem.getSchedule().getId().equals(newItem.getSchedule().getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull ScheduleCardModel oldItem, @NonNull ScheduleCardModel newItem) {
            return oldItem.equals(newItem);
        }
    };

    private final Listener listener;
    private final LocalDate today;

    /**
     * Creates an empty adapter.
     *
     * @param listener hears the taps
     * @param today today in the station's time zone, for "Today" and "Tomorrow"
     */
    public SchedulesAdapter(@NonNull Listener listener, @NonNull LocalDate today) {
        super(DIFF);
        this.listener = Objects.requireNonNull(listener, "listener");
        this.today = Objects.requireNonNull(today, "today");
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemScheduleBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.bind(getItem(position));
    }

    /** One schedule card. */
    final class Holder extends RecyclerView.ViewHolder {
        private final ItemScheduleBinding binding;

        Holder(ItemScheduleBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(ScheduleCardModel model) {
            Context context = binding.getRoot().getContext();
            Schedule schedule = model.getSchedule();
            binding.scheduleItems.setText(model.getItemsSummary());
            binding.scheduleWhen.setText(context.getString(R.string.schedules_fulfilment_days,
                    context.getString(ScheduleTexts.fulfilment(schedule.getFulfilment())),
                    ScheduleTexts.days(schedule.getDaysOfWeek()),
                    context.getString(ScheduleTexts.interval(schedule.getIntervalWeeks()))));
            binding.scheduleWindow.setText(ScheduleTexts.window(schedule.getSlot()));
            binding.schedulePayment.setText(ScheduleTexts.payment(context, schedule.getPaymentMethod()));
            bindNext(context, model);
            binding.scheduleSwitch.setContentDescription(
                    context.getString(R.string.schedules_switch_description, model.getItemsSummary()));
            showSwitch(schedule);
            binding.scheduleMore.setContentDescription(
                    context.getString(R.string.schedules_more_description, model.getItemsSummary()));
            binding.scheduleMore.setOnClickListener(v -> showMenu(model));
        }

        private void showSwitch(Schedule schedule) {
            binding.scheduleSwitch.setOnCheckedChangeListener(null);
            binding.scheduleSwitch.setChecked(schedule.isActive());
            binding.scheduleSwitch.setOnCheckedChangeListener((button, checked) -> {
                if (checked != schedule.isActive()) {
                    // The card keeps the saved state; the list redraws once the change is saved.
                    showSwitch(schedule);
                    listener.onSwitch(schedule.getId(), checked);
                }
            });
        }

        private void bindNext(Context context, ScheduleCardModel model) {
            LocalDate next = model.getNextDelivery();
            if (!model.getSchedule().isActive()) {
                binding.scheduleNext.setText(R.string.schedules_paused);
                binding.scheduleNext.setTextColor(MaterialColors.getColor(binding.getRoot(),
                        com.google.android.material.R.attr.colorOnSurfaceVariant));
            } else {
                binding.scheduleNext.setText(next == null ? context.getString(R.string.schedules_no_next)
                        : context.getString(R.string.schedules_next, ScheduleTexts.date(context, next, today)));
                binding.scheduleNext.setTextColor(MaterialColors.getColor(binding.getRoot(),
                        androidx.appcompat.R.attr.colorPrimary));
            }
            LocalDate skipping = model.getSkippingDate();
            binding.scheduleSkipping.setText(skipping == null ? null : context.getString(
                    R.string.schedules_skipping, ScheduleTexts.fullDate(context, skipping)));
            binding.scheduleSkipping.setVisibility(skipping == null
                    ? android.view.View.GONE : android.view.View.VISIBLE);
        }

        private void showMenu(ScheduleCardModel model) {
            Context context = binding.getRoot().getContext();
            PopupMenu menu = new PopupMenu(context, binding.scheduleMore);
            List<MenuAction> actions = new ArrayList<>();
            if (model.getSkippingDate() != null) {
                actions.add(MenuAction.UNDO_SKIP);
            } else if (model.canSkip()) {
                actions.add(MenuAction.SKIP);
            }
            actions.add(MenuAction.EDIT);
            actions.add(MenuAction.DELETE);
            int error = MaterialColors.getColor(binding.getRoot(), androidx.appcompat.R.attr.colorError);
            for (int i = 0; i < actions.size(); i++) {
                MenuAction action = actions.get(i);
                SpannableString title = new SpannableString(context.getString(menuTitle(action)));
                if (action == MenuAction.DELETE) {
                    title.setSpan(new ForegroundColorSpan(error), 0, title.length(),
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                menu.getMenu().add(Menu.NONE, i, i, title);
            }
            menu.setOnMenuItemClickListener(item -> {
                listener.onMenu(model.getSchedule().getId(), actions.get(item.getItemId()));
                return true;
            });
            menu.show();
        }
    }

    private static int menuTitle(MenuAction action) {
        switch (action) {
            case SKIP:
                return R.string.schedules_menu_skip;
            case UNDO_SKIP:
                return R.string.schedules_menu_undo_skip;
            case EDIT:
                return R.string.schedules_menu_edit;
            default:
                return R.string.schedules_menu_delete;
        }
    }
}
