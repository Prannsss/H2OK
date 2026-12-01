# Stage 6: Schedules (plan for review)

**Branch:** `feat/schedules`. **Spec:** §4.5, §7 and §9.4 of `docs/SPEC.md`.
**Goal:** a buyer sets up a recurring delivery or Fetch & Refill once ("every Mon and Thu, 3 round gallons, 8–10 AM"), and the app turns each occurrence into a real order the day before, with a reminder on the buyer's phone the evening before. There is no server, so the phones do this themselves, and the order can never be created twice.

---

## 1. What you will be able to do at the end

| Who | Flow |
|---|---|
| Buyer | **Schedules tab** (replaces "coming soon"): active and paused counts, each schedule with its items, days, time window and an on/off switch |
| Buyer | **Add / edit a schedule:** items (same picker as New order), Delivery or Fetch & Refill, address, time window, weekdays (Mon–Sun chips), weekly or every other week, start date, payment (cash on delivery, utang, or GCash / Maya demo, auto-paid on each order) |
| Buyer | **Skip next** delivery, **pause**, **delete** (each confirms first) |
| Buyer | The day before each delivery, the order appears in Orders as "Order sent" with a `WR-` number and a note in the inbox ("Your Thursday delivery is booked") |
| Buyer | A **reminder notification at 7 PM** the evening before (the station's reminder time), even with the app closed |
| Owner | Orders created from schedules arrive in **New** like any app order, tagged **Scheduled**; the owner accepts them as usual |
| Owner | **Settings › Reminder time** to change the 7 PM default |

---

## 2. How orders get created without a server (§9.4)

- **Who creates them:** a daily background job (WorkManager) on **both** the buyer's phone and the owner's phone, plus a check every time either app opens.
- **What it creates:** for each active schedule, the order for **tomorrow's** occurrence (and today's, if it was missed and the time window hasn't started yet).
- **Never twice:** the order's document ID is fixed, `sched_{scheduleId}_{yyyyMMdd}`. Creating it again fails, so whichever phone runs first wins and the other does nothing.
- **Today's prices:** each occurrence is priced when it is created, with the catalog at that moment (same calculator as New order).
- **What gets skipped (with an inbox note to the buyer):** the station is closed that day, an item is no longer offered, or the time window is outside that day's hours.
- **Utang:** checked when the order is created; if it no longer fits the limit, the order is created as **cash on delivery** and the note says so.

---

## 3. Data (Cloud Firestore, §9.3)

| Path | Contents |
|---|---|
| `schedules/{id}` | buyerUid, customerId, lines (size × water type and add-on quantities), fulfilment (`delivery` / `fetch_refill`), address snapshot, slot (start–end), daysOfWeek[], intervalWeeks (1 or 2), startDate, paymentMethod (`CASH` / `UTANG` / `GCASH` / `MAYA`), active, skipDate?, createdAt, updatedAt |
| `orders/sched_{scheduleId}_{yyyyMMdd}` | a normal app order with channel `schedule` and scheduleId, created with its `WR-` number in the same transaction |
| `users/{buyerUid}/notifications` | "booked" or "skipped" notes, written in the same commit |
| `station/settings.reminderTime` | already there (default 19:00); the owner can now edit it |

---

## 4. Security Rules v6

- `schedules`: a buyer creates, edits and deletes only their own; the owner can read all (for the job) but not edit them.
- **Schedule orders:** the buyer **or the owner** may create `sched_{scheduleId}_{date}` only if that schedule exists, is active, belongs to that buyer, and the order's items, fulfilment, address and slot match it, with the same totals and counter checks as Stage 4. The date in the ID must be today or tomorrow.
- Tests: a duplicate create is refused; an order for a paused or someone else's schedule is refused; items that don't match the schedule are refused; the owner can create one, another buyer can't.

---

## 5. How it's built

```
domain/schedule/  Schedule (model), ScheduleDraft, Recurrence (which dates a schedule delivers on:
                  weekdays, every other week from the start date, skip date), OccurrencePlanner
                  (schedules + now + station hours + catalog → orders to create and skip reasons),
                  ScheduleOrderBuilder (occurrence → Order via the Stage 4 builder), ReminderPlanner
                  (the next reminder time for the buyer's upcoming deliveries)
data/repo/        ScheduleRepository; OrderRepository += createScheduledOrder (create-if-absent)
data/firebase/    FirestoreScheduleRepository, the scheduled-order transaction, rules v6 + tests
work/             ScheduleOrderWorker (daily + on app open), ReminderWorker (one-off at reminder time,
                  rescheduled after each run and on any schedule or order change)
ui/buyer/schedules/  SchedulesFragment, ScheduleEditorFragment (reuses the New order pickers)
ui/owner/         Reminder time row in Station details; "Scheduled" tag on order cards
```

---

## 6. Work split (subagents)

| # | Task | Model | Depends on |
|---|---|---|---|
| 1 | Domain: Schedule, Recurrence, OccurrencePlanner, ScheduleOrderBuilder, ReminderPlanner; repository interfaces + fakes; tests | Sonnet | — |
| 2 | Firestore: schedules, create-if-absent scheduled orders with notifications; rules v6 + emulator tests | Sonnet | 1 |
| 3 | Buyer Schedules tab and editor; owner reminder-time row and Scheduled tag | Sonnet | 1 |
| 4 | WorkManager jobs (order creation, reminders), run on open, boot-safe scheduling | Sonnet | 1 |
| 5 | Strings, previews, polish | Haiku | 2, 3, 4 |
| — | Review, integrate, build, tests, lint, previews, APK, pull request | Me | all |

---

## 7. How it's checked

- **Unit tests:**
  - recurrence: Mon/Thu weekly, every other week from the start date, skip date, start date in the future;
  - planner: creates tomorrow's order once, skips a closed day / item not offered / window outside hours, catches up a missed today before its window, never plans the past;
  - prices taken at creation; utang falls back to cash over the limit;
  - reminder time: evening before at the station's reminder time, none when paused or skipped;
  - every ViewModel with fakes.
- **Rules tests:** listed in §4.
- **Worker tests:** with WorkManager's test helpers.
- **Previews (light + dark):** Schedules tab (active and paused), editor, the reminder notification text, a Scheduled order card.

**Acceptance criteria (spec §13 criterion 11)**
1. A Mon/Thu schedule creates its order the day before, **once**, even if both phones run the job.
2. The buyer gets a local reminder the evening before, with the app closed.
3. Pausing a schedule stops new orders and reminders; Skip next skips exactly one.
4. A changed price is used for the next created order, not for orders already created.

---

## 8. Decisions for you

| # | Question | My recommendation |
|---|---|---|
| D1 | Payment on scheduled orders: | **Your choice: cash on delivery, utang, or GCash / Maya (demo).** For a demo e-wallet schedule, each created order's payment is **held as "Processing"** with its own `GC-DEMO-…` / `MY-DEMO-…` reference. It **goes through only when the owner completes the order**. If the order is cancelled or declined, the held payment is **refunded (demo)** without ever reaching the station. |
| D2 | Utang that no longer fits the limit when the order is created: | **Create it as cash on delivery** and tell the buyer in the inbox. |
| D3 | Borrowing station gallons on a schedule: | **Not on schedules.** Recurring buyers exchange their own gallons; they can still borrow on a one-off order. |
| D4 | Pickup schedules: | **No** — the spec has Delivery and Fetch & Refill only. |
| D5 | If neither phone ran the job yesterday: | **Create today's order on the next run**, as long as its time window hasn't started yet; otherwise skip it with a note. |
| D6 | Editing a schedule after tomorrow's order exists: | **Changes apply from the next occurrence.** The buyer can still cancel tomorrow's order while it's "Order sent". |
| D7 | **Skip next** delivery: | **Yes**, one tap, without pausing the schedule. |
| D8 | Owner's view of schedules: | **Orders tagged "Scheduled" in the queue now**; a full list per customer comes with Customers in Stage 7. |

---

## 9. What I need from you
- **Approved 2026-12-01** with D1 changed to include GCash / Maya (demo); D2–D8 as recommended.
- **Also in this stage:** one-off GCash / Maya (demo) orders from Stage 4 switch to the same rule: held as Processing when placed, paid on completion, refunded (demo) on cancel or decline.
- **Rules:** deploy automatically when Stage 6 is merged.
