package com.h2ok.prannsss.app.ui.buyer.inbox;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.databinding.ItemInboxNotificationBinding;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;

import java.time.Instant;
import java.util.Objects;

/** The inbox rows: unread ones have a dot, a bolder title and a stronger card colour. */
public class InboxAdapter extends ListAdapter<BuyerNotification, InboxAdapter.Holder> {

    /** Called when a row is tapped. */
    @FunctionalInterface
    public interface OnItemClickListener {
        /**
         * Handles the tap.
         *
         * @param notification the tapped notification
         */
        void onItemClick(@NonNull BuyerNotification notification);
    }

    private static final DiffUtil.ItemCallback<BuyerNotification> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull BuyerNotification oldItem, @NonNull BuyerNotification newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull BuyerNotification oldItem, @NonNull BuyerNotification newItem) {
            return oldItem.equals(newItem);
        }
    };

    private final OnItemClickListener listener;
    private Instant now = Instant.EPOCH;

    /**
     * Creates an empty adapter.
     *
     * @param listener called when a row is tapped, required
     */
    public InboxAdapter(@NonNull OnItemClickListener listener) {
        super(DIFF);
        this.listener = Objects.requireNonNull(listener, "listener");
    }

    /**
     * Shows the notifications.
     *
     * @param list the inbox, required
     */
    public void submit(@NonNull InboxList list) {
        Objects.requireNonNull(list, "list");
        this.now = list.getNow();
        submitList(list.getItems());
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemInboxNotificationBinding.inflate(LayoutInflater.from(parent.getContext()),
                parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.bind(getItem(position), now, listener);
    }

    /** One inbox row. */
    public static final class Holder extends RecyclerView.ViewHolder {

        private final ItemInboxNotificationBinding binding;

        Holder(ItemInboxNotificationBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(BuyerNotification item, Instant now, OnItemClickListener listener) {
            boolean unread = !item.isRead();
            binding.inboxItemTitle.setText(item.getTitle());
            binding.inboxItemTitle.setTextAppearance(unread
                    ? com.h2ok.prannsss.app.R.style.TextAppearance_H2OK_TitleMedium_Emphasized
                    : com.h2ok.prannsss.app.R.style.TextAppearance_H2OK_TitleMedium);
            binding.inboxItemBody.setText(item.getBody());
            binding.inboxItemBody.setVisibility(item.getBody().isEmpty() ? View.GONE : View.VISIBLE);
            binding.inboxItemTime.setText(InboxTexts.age(binding.getRoot().getContext(),
                    item.getCreatedAt(), now));
            binding.inboxItemDot.setVisibility(unread ? View.VISIBLE : View.INVISIBLE);
            binding.inboxItemDot.setImportantForAccessibility(unread
                    ? View.IMPORTANT_FOR_ACCESSIBILITY_YES : View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            binding.inboxItemCard.setCardBackgroundColor(MaterialColors.getColor(binding.getRoot(), unread
                    ? com.google.android.material.R.attr.colorSurfaceContainerHigh
                    : com.google.android.material.R.attr.colorSurfaceContainerLow));
            binding.inboxItemCard.setOnClickListener(v -> listener.onItemClick(item));
        }
    }
}
