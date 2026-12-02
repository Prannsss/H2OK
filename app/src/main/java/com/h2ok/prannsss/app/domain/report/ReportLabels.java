package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

/** The words {@link ReportCsv} uses for enums; the UI supplies English strings from resources. */
public interface ReportLabels {

    /**
     * Returns the label of an expense category.
     *
     * @param category the category
     * @return the text
     */
    @NonNull
    String category(@NonNull ExpenseCategory category);

    /**
     * Returns the label of an order channel.
     *
     * @param channel the channel
     * @return the text
     */
    @NonNull
    String channel(@NonNull Channel channel);

    /**
     * Returns the label of a fulfilment.
     *
     * @param fulfilment the fulfilment
     * @return the text
     */
    @NonNull
    String fulfilment(@NonNull Fulfilment fulfilment);

    /**
     * Returns the label of a payment method, without any demo mark (the report adds its own column).
     *
     * @param method the method
     * @return the text
     */
    @NonNull
    String paymentMethod(@NonNull PaymentMethod method);

    /**
     * Returns the label of an order status.
     *
     * @param status the status
     * @return the text
     */
    @NonNull
    String status(@NonNull OrderStatus status);
}
