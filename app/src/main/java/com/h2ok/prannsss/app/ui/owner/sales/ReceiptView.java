package com.h2ok.prannsss.app.ui.owner.sales;

import android.content.Context;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ViewReceiptBinding;
import com.h2ok.prannsss.app.databinding.ViewReceiptLineBinding;
import com.h2ok.prannsss.app.databinding.ViewReceiptRowBinding;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.VoidReason;

import java.time.ZoneId;
import java.util.Objects;

/**
 * A sale laid out like a paper receipt: station, number, date, lines, totals, how it was paid and,
 * for a voided sale, a VOIDED stamp. It draws on {@code colorSurfaceContainerLowest}, so it is the
 * "paper" of the current theme; the share image renders it in the light theme.
 */
public class ReceiptView extends LinearLayout {

    private final ViewReceiptBinding binding;
    private ZoneId zone = SalesFormats.ZONE;

    /**
     * Creates an empty receipt in code.
     *
     * @param context the view context
     */
    public ReceiptView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates an empty receipt from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public ReceiptView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        int padding = getResources().getDimensionPixelSize(R.dimen.space_xl);
        setPadding(padding, padding, padding, padding);
        setBackgroundColor(MaterialColors.getColor(this,
                com.google.android.material.R.attr.colorSurfaceContainerLowest));
        binding = ViewReceiptBinding.inflate(LayoutInflater.from(context), this);
    }

    /**
     * Sets the time zone the date and time are shown in. Philippine time by default.
     *
     * @param zone the zone
     */
    public void setZone(@NonNull ZoneId zone) {
        this.zone = Objects.requireNonNull(zone, "zone");
    }

    /**
     * Shows a receipt.
     *
     * @param model what to show
     */
    public void bind(@NonNull ReceiptModel model) {
        Objects.requireNonNull(model, "model");
        Context context = getContext();
        bindHeader(model, context);
        bindVoid(model, context);
        bindLines(model, context);
        bindTotals(model, context);
        bindPayment(model, context);
    }

    private void bindHeader(ReceiptModel model, Context context) {
        binding.receiptStationName.setText(model.getStationName());
        binding.receiptStationName.setVisibility(
                model.getStationName().isEmpty() ? View.GONE : View.VISIBLE);
        binding.receiptStationPhone.setText(model.getStationPhone());
        binding.receiptStationPhone.setVisibility(
                model.getStationPhone().isEmpty() ? View.GONE : View.VISIBLE);
        binding.receiptNumber.setText(model.isNumberPending()
                ? context.getString(R.string.sales_receipt_number_pending)
                : model.getNumberText());
        binding.receiptPendingChip.setVisibility(model.isNumberPending() ? VISIBLE : GONE);
        binding.receiptDateTime.setText(SalesFormats.dateTime(model.getCreatedAt(), zone));
    }

    private void bindVoid(ReceiptModel model, Context context) {
        binding.receiptVoidBlock.setVisibility(model.isVoided() ? VISIBLE : GONE);
        if (!model.isVoided()) {
            return;
        }
        VoidReason reason = model.getVoidReason();
        binding.receiptVoidReason.setVisibility(reason == null ? GONE : VISIBLE);
        if (reason != null) {
            binding.receiptVoidReason.setText(context.getString(
                    R.string.sales_receipt_void_reason,
                    context.getString(SalesTexts.voidReason(reason))));
        }
        String note = model.getVoidNote();
        boolean hasNote = note != null && !note.isBlank();
        binding.receiptVoidNote.setVisibility(hasNote ? VISIBLE : GONE);
        binding.receiptVoidNote.setText(hasNote ? note : "");
    }

    private void bindLines(ReceiptModel model, Context context) {
        binding.receiptLines.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(context);
        for (ReceiptLineModel line : model.getLines()) {
            ViewReceiptLineBinding row = ViewReceiptLineBinding.inflate(inflater,
                    binding.receiptLines, false);
            row.receiptLineName.setText(context.getString(R.string.sales_receipt_line_name,
                    line.getQty(), line.getName()));
            row.receiptLineUnit.setText(context.getString(R.string.sales_receipt_unit_price,
                    PesoFormatter.format(line.getUnitPriceCentavos())));
            row.receiptLineTotal.setText(PesoFormatter.format(line.getLineTotalCentavos()));
            binding.receiptLines.addView(row.getRoot());
        }
    }

    private void bindTotals(ReceiptModel model, Context context) {
        binding.receiptTotals.removeAllViews();
        addRow(binding.receiptTotals, context.getString(R.string.sales_receipt_subtotal),
                PesoFormatter.format(model.getSubtotalCentavos()), false, false);
        if (model.getBorrowedGallons() > 0) {
            addRow(binding.receiptTotals, context.getString(R.string.receipt_deposit_line,
                    model.getBorrowedGallons()), PesoFormatter.format(model.getDepositCentavos()),
                    false, false);
        }
        ViewReceiptRowBinding total = addRow(binding.receiptTotals,
                context.getString(R.string.sales_receipt_total),
                PesoFormatter.format(model.getTotalCentavos()), false, true);
        if (model.isVoided()) {
            total.receiptRowValue.setPaintFlags(total.receiptRowValue.getPaintFlags()
                    | Paint.STRIKE_THRU_TEXT_FLAG);
        }
    }

    private void bindPayment(ReceiptModel model, Context context) {
        binding.receiptPayment.removeAllViews();
        PaymentMethod method = model.getPaymentMethod();
        addRow(binding.receiptPayment, context.getString(R.string.sales_receipt_payment),
                context.getString(SalesTexts.method(method)), model.isDemoPayment(), false);
        if (method == PaymentMethod.CASH) {
            if (model.getCashReceivedCentavos() != null) {
                addRow(binding.receiptPayment,
                        context.getString(R.string.sales_receipt_cash_received),
                        PesoFormatter.format(model.getCashReceivedCentavos()), false, false);
            }
            if (model.getChangeCentavos() != null) {
                addRow(binding.receiptPayment, context.getString(R.string.sales_receipt_change),
                        PesoFormatter.format(model.getChangeCentavos()), false, false);
            }
        }
        String reference = model.getPaymentRef();
        if (reference != null && !reference.isEmpty()) {
            addRow(binding.receiptPayment, context.getString(R.string.sales_receipt_reference),
                    reference, false, false);
        }
        if (model.getBorrowedGallons() > 0) {
            addRow(binding.receiptPayment, context.getString(R.string.receipt_borrowed_label),
                    context.getResources().getQuantityString(R.plurals.receipt_borrowed_gallons,
                            model.getBorrowedGallons(), model.getBorrowedGallons()), false, false);
        }
        String customer = model.getCustomerName();
        if (customer != null && !customer.isEmpty()) {
            addRow(binding.receiptPayment, context.getString(R.string.sales_receipt_customer),
                    customer, false, false);
        }
    }

    private ViewReceiptRowBinding addRow(LinearLayout parent, String label, String value,
            boolean showDemoChip, boolean emphasized) {
        ViewReceiptRowBinding row = ViewReceiptRowBinding.inflate(
                LayoutInflater.from(getContext()), parent, false);
        row.receiptRowLabel.setText(label);
        row.receiptRowValue.setText(value);
        row.receiptRowChip.setVisibility(showDemoChip ? VISIBLE : GONE);
        if (emphasized) {
            row.receiptRowLabel.setTextAppearance(R.style.TextAppearance_H2OK_TitleMedium_Emphasized);
            row.receiptRowValue.setTextAppearance(R.style.TextAppearance_H2OK_TitleLarge_Emphasized);
            row.receiptRowLabel.setTextColor(MaterialColors.getColor(this,
                    com.google.android.material.R.attr.colorOnSurface));
            row.receiptRowValue.setTextColor(MaterialColors.getColor(this,
                    com.google.android.material.R.attr.colorOnSurface));
        }
        parent.addView(row.getRoot());
        return row;
    }
}
