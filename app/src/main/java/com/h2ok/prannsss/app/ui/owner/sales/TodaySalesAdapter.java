package com.h2ok.prannsss.app.ui.owner.sales;

import android.content.Context;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ItemSaleRowBinding;
import com.h2ok.prannsss.app.databinding.ItemSalesEmptyBinding;
import com.h2ok.prannsss.app.databinding.ItemSalesHeaderBinding;
import com.h2ok.prannsss.app.domain.DaySalesSummary;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.ui.components.StatusChip;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The list of today's sales: a totals card on top, then one row per sale, or an empty note. */
public class TodaySalesAdapter extends ListAdapter<Object, RecyclerView.ViewHolder> {

    /** Called when a sale row is tapped. */
    @FunctionalInterface
    public interface OnSaleClickListener {
        /**
         * Opens a sale.
         *
         * @param row the tapped row
         */
        void onSaleClick(@NonNull SaleRowModel row);
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ROW = 1;
    private static final int TYPE_EMPTY = 2;

    private static final PaymentMethod[] SPLIT_ORDER = {PaymentMethod.CASH, PaymentMethod.GCASH,
        PaymentMethod.MAYA, PaymentMethod.UTANG};

    private static final DiffUtil.ItemCallback<Object> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull Object oldItem, @NonNull Object newItem) {
            if (oldItem instanceof SaleRowModel && newItem instanceof SaleRowModel) {
                return ((SaleRowModel) oldItem).getOrderId()
                        .equals(((SaleRowModel) newItem).getOrderId());
            }
            return oldItem.getClass() == newItem.getClass();
        }

        @Override
        public boolean areContentsTheSame(@NonNull Object oldItem, @NonNull Object newItem) {
            return Objects.equals(oldItem, newItem);
        }
    };

    /** Marks the empty-day note in the item list. */
    private enum EmptyMarker { INSTANCE }

    private final ZoneId zone;
    private final OnSaleClickListener listener;

    /**
     * Creates an empty adapter.
     *
     * @param zone the zone the times are shown in
     * @param listener called when a sale is tapped
     */
    public TodaySalesAdapter(@NonNull ZoneId zone, @NonNull OnSaleClickListener listener) {
        super(DIFF);
        this.zone = Objects.requireNonNull(zone, "zone");
        this.listener = Objects.requireNonNull(listener, "listener");
    }

    /**
     * Shows the day's sales.
     *
     * @param sales the totals and rows
     */
    public void submit(@NonNull TodaySales sales) {
        List<Object> items = new ArrayList<>();
        items.add(sales.getSummary());
        if (sales.getRows().isEmpty()) {
            items.add(EmptyMarker.INSTANCE);
        } else {
            items.addAll(sales.getRows());
        }
        submitList(items);
    }

    @Override
    public int getItemViewType(int position) {
        Object item = getItem(position);
        if (item instanceof DaySalesSummary) {
            return TYPE_HEADER;
        }
        return item instanceof SaleRowModel ? TYPE_ROW : TYPE_EMPTY;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            return new HeaderHolder(ItemSalesHeaderBinding.inflate(inflater, parent, false));
        }
        if (viewType == TYPE_ROW) {
            return new RowHolder(ItemSaleRowBinding.inflate(inflater, parent, false), zone,
                    listener);
        }
        return new EmptyHolder(ItemSalesEmptyBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Object item = getItem(position);
        if (holder instanceof HeaderHolder) {
            ((HeaderHolder) holder).bind((DaySalesSummary) item);
        } else if (holder instanceof RowHolder) {
            ((RowHolder) holder).bind((SaleRowModel) item);
        }
    }

    private static final class HeaderHolder extends RecyclerView.ViewHolder {
        private final ItemSalesHeaderBinding binding;

        HeaderHolder(ItemSalesHeaderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(DaySalesSummary summary) {
            Context context = itemView.getContext();
            binding.salesHeaderTotal.setText(PesoFormatter.format(summary.getTotalCentavos()));
            binding.salesHeaderCount.setText(context.getResources().getQuantityString(
                    R.plurals.sales_today_count, summary.getCount(), summary.getCount()));
            binding.salesHeaderSplit.removeAllViews();
            for (PaymentMethod method : SPLIT_ORDER) {
                if (summary.getCount(method) == 0) {
                    continue;
                }
                StatusChip chip = new StatusChip(binding.salesHeaderSplit.getContext());
                chip.setTone(StatusChip.Tone.NEUTRAL);
                chip.setText(context.getString(R.string.sales_today_split_item,
                        context.getString(SalesTexts.methodWithDemo(method)),
                        PesoFormatter.format(summary.getTotalCentavos(method))));
                binding.salesHeaderSplit.addView(chip);
            }
            binding.salesHeaderSplit.setVisibility(
                    binding.salesHeaderSplit.getChildCount() == 0 ? View.GONE : View.VISIBLE);
        }
    }

    private static final class RowHolder extends RecyclerView.ViewHolder {
        private final ItemSaleRowBinding binding;
        private final ZoneId zone;
        private final OnSaleClickListener listener;

        RowHolder(ItemSaleRowBinding binding, ZoneId zone, OnSaleClickListener listener) {
            super(binding.getRoot());
            this.binding = binding;
            this.zone = zone;
            this.listener = listener;
        }

        void bind(SaleRowModel row) {
            Context context = itemView.getContext();
            binding.saleRowNumber.setText(row.isNumberPending()
                    ? context.getString(R.string.sales_row_number_pending) : row.getNumberText());
            binding.saleRowTime.setText(SalesFormats.time(row.getCreatedAt(), zone));
            binding.saleRowTotal.setText(PesoFormatter.format(row.getTotalCentavos()));
            int flags = binding.saleRowTotal.getPaintFlags();
            binding.saleRowTotal.setPaintFlags(row.isVoided()
                    ? flags | Paint.STRIKE_THRU_TEXT_FLAG : flags & ~Paint.STRIKE_THRU_TEXT_FLAG);
            binding.saleRowItems.setText(row.getItemSummary());
            binding.saleRowPayment.setText(
                    context.getString(SalesTexts.methodWithDemo(row.getPaymentMethod())));
            binding.saleRowPayment.setTone(tone(row.getPaymentMethod()));
            binding.saleRowPending.setVisibility(row.isNumberPending() ? View.VISIBLE : View.GONE);
            binding.saleRowVoided.setVisibility(row.isVoided() ? View.VISIBLE : View.GONE);
            binding.saleRowCard.setOnClickListener(v -> listener.onSaleClick(row));
        }

        private static StatusChip.Tone tone(PaymentMethod method) {
            switch (method) {
                case UTANG:
                    return StatusChip.Tone.WARNING;
                case GCASH:
                case MAYA:
                    return StatusChip.Tone.TERTIARY;
                default:
                    return StatusChip.Tone.PRIMARY;
            }
        }
    }

    private static final class EmptyHolder extends RecyclerView.ViewHolder {
        EmptyHolder(ItemSalesEmptyBinding binding) {
            super(binding.getRoot());
        }
    }
}
