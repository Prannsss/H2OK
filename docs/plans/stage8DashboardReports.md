# Stage 8: Dashboard and reports (plan for review)

**Branch:** `feat/dashboardReports`. **Spec:** §6.1, §6.8, §6.10, §7 (low stock, maintenance), §9.4 and §13 (criteria 10 and 12) of `docs/SPEC.md`.
**Goal:** the owner opens the app to one screen that says how today is going and what needs doing, sees sales and profit for any period, records expenses and maintenance, exports a month to a spreadsheet, and gets reminded about low stock and maintenance on their phone.

---

## 1. What you will be able to do at the end

| Who | Flow |
|---|---|
| Owner | **Dashboard tab** (replaces "coming soon"): greeting and date; **Today's sales** (total, refills, deliveries, a small bar chart by hour); tiles **New** orders, **Out now**, **Unpaid ₱**; the **low-stock banner**; **Next deliveries** (time, customer, items, landmark); quick links to Reports, Expenses and Maintenance |
| Owner | **Reports:** Day / Week / Month / custom range; sales by product and by payment method (GCash and Maya flagged demo); orders count; voids listed separately; expenses by category; **net = sales − expenses**; utang collected in the period |
| Owner | **Export CSV** for the chosen range through the share sheet; it opens in Google Sheets or Excel |
| Owner | **Expenses:** add, edit and delete (with confirmation) with date, category, amount and note; stock-in costs appear automatically as "Stock purchases" |
| Owner | **Maintenance log:** tasks such as filter change and sanitation with the date done and the next due date; **Mark done** moves the next due date; a **phone reminder** on the due date |
| Owner | **Low-stock phone notification** when an item drops under its reorder level (criterion 10) |
| Both | **Settings › Appearance › Theme:** System / Light / Dark, and **Dynamic color** on or off (spec §6.10) |

---

## 2. Screens

1. **Dashboard** (owner start screen), pull-free and live.
2. **Reports** with a range picker (segmented Day · Week · Month · Custom), summary cards, two breakdown lists, an expenses list, the net line, and **Export CSV**.
3. **Expenses** list grouped by month with a total, **+ Add expense** sheet (AmountField, category chips, date picker, note).
4. **Maintenance** list with due status (Overdue in red, Due soon, OK), **+ Add task**, **Mark done** (confirmation), edit interval.
5. **Appearance** gets a Theme section (System / Light / Dark) and a Dynamic color switch (Android 12+ only).
6. Settings gets rows for **Reports**, **Expenses** and **Maintenance** too.

---

## 3. Data (Cloud Firestore, §9.3)

| Path | What this stage writes |
|---|---|
| `orders/{id}.completedAt` | set when an order is completed (walk-ins: their sale time), so reports can query by the day the sale happened; older completed orders get it once from their status history |
| `expenses/{id}` | date, category, amount, note, createdAt, updatedAt |
| `maintenance/{id}` | task, intervalDays, lastDoneAt, nextDueAt, note |
| — | Reports are **computed on the phone** from the period's orders, expenses and stock-ins (well within the free plan for one station) |

---

## 4. Security Rules v8

- `expenses` and `maintenance`: owner only; shape and amount checks (amount > 0, category from the list, note ≤ 200).
- `orders.completedAt`: may be set only together with the move to COMPLETED (and once by the owner's backfill for older completed orders).
- Tests for each, plus "a buyer can't read expenses".

---

## 5. How it's built

```
domain/report/    ReportRange (day/week/month/custom in Manila), SalesReport (by product, by method,
                  demo flags, voids, utang collected), ExpenseSummary, NetResult, CsvWriter (RFC 4180,
                  UTF-8 with BOM so Excel shows ₱), DashboardSummary (today, tiles, next deliveries)
domain/maintenance/ MaintenanceTask, DueStatus, NextDue
data/repo/        ExpenseRepository, MaintenanceRepository; OrderRepository += observeCompletedBetween
work/             LowStockCheck (after stock changes and daily), MaintenanceReminder (due date, 8 AM)
ui/owner/dashboard/, ui/owner/reports/, ui/owner/expenses/, ui/owner/maintenance/
ui/common/appearance/  theme mode + dynamic color
```

---

## 6. Work split (subagents)

| # | Task | Model | Depends on |
|---|---|---|---|
| 1 | Domain (ranges, sales report, expenses, net, CSV, dashboard summary, maintenance due), repository interfaces + fakes, tests | Sonnet | — |
| 2 | Firestore (expenses, maintenance, completedAt + backfill, range queries), rules v8 + emulator tests | Sonnet | 1 |
| 3 | Dashboard tab | Sonnet | 1 |
| 4 | Reports + CSV export, Expenses, Maintenance screens | Sonnet | 1 |
| 5 | Low-stock and maintenance notifications (WorkManager), Theme and Dynamic color | Sonnet | 1 |
| 6 | Strings, previews, polish | Haiku | 2–5 |
| — | Review, test audit, integrate, build, tests, lint, previews, APK, pull request | Me | all |

---

## 7. How it's checked

- **Unit tests:** range boundaries in Manila time (day, Monday-start week, month, custom); sales by product and method from walk-in and app orders; voids excluded and listed; demo flagged; utang collected; expenses incl. stock purchases; net; CSV escaping (commas, quotes, ₱, line breaks) and columns; dashboard tiles and next deliveries; maintenance due status and next due; low-stock crossing detection (notify once per crossing); every ViewModel with fakes.
- **Rules tests:** listed in §4.
- **Previews (light + dark, 200 % font):** Dashboard (busy day and quiet day), Reports month, Expenses, Add expense, Maintenance with an overdue task, Appearance theme section.

**Acceptance criteria (spec §13)**
1. Monthly CSV export opens in Google Sheets with sales by product, by payment method, expenses and net (criterion 12).
2. Caps dropping below the reorder level show the banner **and** a phone notification (criterion 10).
3. Today's sales on the Dashboard match the sum of today's completed sales; voids are not counted.
4. Marking a maintenance task done moves its next due date and schedules the next reminder.

---

## 8. Decisions for you

| # | Question | My recommendation |
|---|---|---|
| D1 | When does a sale count? | **When it's completed** (walk-ins at the sale). Utang sales count as sales; the report also shows **utang collected** in the period. Voids are excluded and listed separately. |
| D2 | Stock-in costs: | **Counted automatically as "Stock purchases"** in expenses, so you don't enter them twice. |
| D3 | Expense categories: | Stock purchases (automatic) · Electricity · Water source · Rent · Salaries · Fuel & delivery · Repairs & maintenance · Supplies · Other (note required). |
| D4 | CSV layout: | **One file per export** with sections: Summary, Sales by product, Sales by payment method, Expenses, Orders. UTF-8 so ₱ shows correctly. |
| D5 | Maintenance starting tasks: | Filter change (every 30 days), Sanitation (every 7 days), UV lamp check (every 90 days); all editable. Reminder at **8 AM** on the due date. |
| D6 | Low-stock phone notification: | **Once each time an item drops under its level** (not every day), on the owner's phone. |
| D7 | Theme and Dynamic color (spec §6.10): | **Add them now** to Appearance; Dynamic color only shows on Android 12+. |
| D8 | Where Reports, Expenses and Maintenance live: | **Quick links on the Dashboard and rows in Settings.** The bottom bar stays Dashboard · Counter · Orders · Customers · Settings. |

---

## 9. What I need from you
- **Now:** approve this plan (and D1–D8), or tell me what to change.
- **Rules:** deploy automatically when Stage 8 is merged.
