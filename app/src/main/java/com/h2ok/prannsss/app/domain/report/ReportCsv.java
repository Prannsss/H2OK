package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.time.Instant;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Builds the CSV file of a report (plan decision D4): one file with the sections Summary, Sales by
 * product, Sales by payment method, Expenses and Orders, in that order. Each section starts with a
 * title row and a header row, and a blank row separates sections. Money is a plain decimal with two
 * places ({@code 1250.00}); dates are ISO ({@code 2026-12-01}), times are Manila time. Utility class.
 *
 * <p>The sales figures exclude container deposits (see {@link SalesReport}); the Orders section shows
 * each order's full total, deposit included, as on its receipt.
 */
public final class ReportCsv {

    private static final String PREFIX = "H2OK-report-";
    private static final String EXTENSION = ".csv";
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", java.util.Locale.ROOT)
            .withZone(ReportRange.ZONE);
    private static final String YES = "Yes";
    private static final String NO = "No";

    private ReportCsv() {
    }

    /**
     * Builds the file name for a range: {@code H2OK-report-2026-12.csv} for a month,
     * {@code H2OK-report-2026-12-01.csv} for a day, {@code H2OK-report-2026-11-24_2026-11-30.csv} for a
     * week or a custom range.
     *
     * @param range the range, required
     * @return the file name
     */
    @NonNull
    public static String fileName(@NonNull ReportRange range) {
        Objects.requireNonNull(range, "range");
        switch (range.getKind()) {
            case MONTH:
                return PREFIX + YearMonth.from(range.getStartDate()) + EXTENSION;
            case DAY:
                return PREFIX + range.getStartDate() + EXTENSION;
            default:
                return PREFIX + range.getStartDate() + "_" + range.getEndDate() + EXTENSION;
        }
    }

    /**
     * Builds the CSV text.
     *
     * @param range the period, required
     * @param sales the sales of the period, required
     * @param utang the utang collected in the period, required
     * @param expenses the expenses of the period, required
     * @param net the net result, required
     * @param ordersInRange the orders to list in the Orders section (sales and voids of the period),
     *        required
     * @param labels the words for enums, required
     * @return the text, starting with the UTF-8 byte order mark and with CRLF line ends
     */
    @NonNull
    public static String build(@NonNull ReportRange range, @NonNull SalesReport sales,
            @NonNull UtangCollected utang, @NonNull ExpenseSummary expenses, @NonNull NetResult net,
            @NonNull List<Order> ordersInRange, @NonNull ReportLabels labels) {
        Objects.requireNonNull(range, "range");
        Objects.requireNonNull(sales, "sales");
        Objects.requireNonNull(utang, "utang");
        Objects.requireNonNull(expenses, "expenses");
        Objects.requireNonNull(net, "net");
        Objects.requireNonNull(ordersInRange, "ordersInRange");
        Objects.requireNonNull(labels, "labels");
        CsvWriter csv = new CsvWriter();
        summary(csv, range, sales, utang, expenses, net);
        csv.blankRow();
        byProduct(csv, sales);
        csv.blankRow();
        byMethod(csv, sales, labels);
        csv.blankRow();
        expenses(csv, expenses, labels);
        csv.blankRow();
        orders(csv, ordersInRange, labels);
        return csv.toString();
    }

    private static void summary(CsvWriter csv, ReportRange range, SalesReport sales, UtangCollected utang,
            ExpenseSummary expenses, NetResult net) {
        csv.row("Summary");
        csv.row("Item", "Value");
        String period = range.getStartDate().equals(range.getEndDate()) ? range.getStartDate().toString()
                : range.getStartDate() + " to " + range.getEndDate();
        csv.row("Period", period);
        csv.row("Sales", CsvWriter.amount(sales.getTotalCentavos()));
        csv.row("Orders", String.valueOf(sales.getOrderCount()));
        csv.row("Utang collected", CsvWriter.amount(utang.getTotalCentavos()));
        csv.row("Expenses", CsvWriter.amount(expenses.getTotalCentavos()));
        csv.row("Net", CsvWriter.amount(net.getNetCentavos()));
    }

    private static void byProduct(CsvWriter csv, SalesReport sales) {
        csv.row("Sales by product");
        csv.row("Product", "Quantity", "Total");
        for (SalesReport.ProductSales p : sales.getProducts()) {
            csv.row(p.getName(), String.valueOf(p.getQuantity()), CsvWriter.amount(p.getTotalCentavos()));
        }
    }

    private static void byMethod(CsvWriter csv, SalesReport sales, ReportLabels labels) {
        csv.row("Sales by payment method");
        csv.row("Payment method", "Demo", "Orders", "Total");
        for (SalesReport.MethodSales m : sales.getMethods()) {
            csv.row(labels.paymentMethod(m.getMethod()), m.isDemo() ? YES : NO, String.valueOf(m.getCount()),
                    CsvWriter.amount(m.getTotalCentavos()));
        }
    }

    private static void expenses(CsvWriter csv, ExpenseSummary expenses, ReportLabels labels) {
        csv.row("Expenses");
        csv.row("Date", "Category", "Amount", "Note");
        for (ExpenseSummary.Line line : expenses.getLines()) {
            csv.row(line.getDate().toString(), labels.category(line.getCategory()),
                    CsvWriter.amount(line.getAmountCentavos()), line.getNote());
        }
    }

    private static void orders(CsvWriter csv, List<Order> orders, ReportLabels labels) {
        csv.row("Orders");
        csv.row("Order number", "Date and time", "Channel", "Fulfilment", "Payment method", "Status", "Total");
        List<Order> sorted = new ArrayList<>(orders);
        sorted.sort(Comparator.comparing(ReportCsv::listedAt).thenComparing(Order::getId));
        for (Order o : sorted) {
            PaymentMethod method = o.getPaymentMethod();
            csv.row(o.getNumber().getValue(), DATE_TIME.format(listedAt(o)), labels.channel(o.getChannel()),
                    labels.fulfilment(o.getFulfilment()), labels.paymentMethod(method),
                    labels.status(o.getStatus()), CsvWriter.amount(o.getTotalCentavos()));
        }
    }

    private static Instant listedAt(Order order) {
        Instant at = CompletedAtBackfill.effectiveCompletedAt(order);
        return at != null ? at : order.getCreatedAt();
    }
}
