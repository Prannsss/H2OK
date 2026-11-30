# Stage 4: Buyer ordering (plan for review)

**Branch:** `feat/buyerOrdering`. **Spec:** §4.2, §4.3, §4.4, §4.6, §5 and §9.3 of `docs/SPEC.md`.
**Goal:** a buyer orders water from the app in three steps, pays cash on delivery, demo GCash/Maya or utang, and follows the order on a live tracking screen. The owner's side of handling these orders (accept, prepare, deliver) is Stage 5.

---

## 1. What you will be able to do at the end

| Who | Flow |
|---|---|
| Buyer | **Home:** "Good morning, Maria", the station's Open/Closed chip, an active-order card, **Reorder last**, **Today's prices**, and a big **Order water** button |
| Buyer | **New order, step 1 – What:** − / + per container size, one water type (only offered pairs), add-ons such as a new container or a cap. Footer `Next · ₱70` |
| Buyer | **Step 2 – How:** Pickup at the station, Delivery, or Fetch & Refill. Delivery and Fetch & Refill need an address (default pre-selected) and a time slot. Option to **borrow station gallons** (adds the ₱150 deposit each) |
| Buyer | **Step 3 – Pay:** Cash on delivery/pickup, **GCash (demo)**, **Maya (demo)**, or **Utang** (only if the station turned credit on for you and the order fits your remaining limit). Review, then **Place order** (with confirmation) |
| Buyer | **Demo pay sheet** for GCash/Maya: labelled "DEMO — no real money is charged", ~1.5 s wait, then a `GC-DEMO-…` reference. Debug builds get "Simulate failure" |
| Buyer | **Tracking:** order number, items, total, payment, a vertical status timeline with times, **Call the station**, and **Cancel** while it is still "Order sent". Updates live |
| Buyer | **Orders tab:** current and past orders with status, total and date; tap to track; **Reorder** on each |
| Owner | **Station details › Delivery slots:** edit the daily time windows buyers can choose (e.g. 8–10 AM, 10–12, 1–3 PM, 3–5 PM) |

Owners see the new orders in Stage 5 (the order queue). Until then you can check them in the Firebase console.

---

## 2. Screens

1. **Buyer Home** (replaces the "coming soon" screen):
   - greeting by time of day and first name;
   - Open/Closed chip from station hours and the manual override (reuses Stage 1's `StationStatusCalculator`);
   - active-order hero card (status, items, slot, wavy progress), tap → tracking; hidden when there is none;
   - **Reorder last**: rebuilds the last order at **today's** prices and opens step 3 for review; items that are no longer offered are dropped with a note;
   - **Today's prices** card (the offered sizes × water types and add-ons);
   - full-width **Order water** button.
2. **New order** (one screen, a 3-step header `1 What · 2 How · 3 Pay`, Back/Next footer with the running total):
   - leaving with items in the cart asks "Discard this order?" (your confirmation rule).
3. **Demo pay sheet** (GCash/Maya), neutral styling, no logos.
4. **Order tracking.**
5. **Orders tab:** sections "In progress" and "Past".

The Schedules tab stays "coming soon" until Stage 6.

---

## 3. Data (Cloud Firestore, §9.3)

| Path | What this stage writes |
|---|---|
| `orders/{id}` | channel `app`, buyerUid, customerId (the buyer's `customers/{uid}`), customerName, fulfilment `pickup` / `delivery` / `fetch_refill`, status `PENDING`, paymentStatus `UNPAID` or `PAID` (demo), paymentMethod, paymentRef, lines[], subtotal, deliveryFee, fetchFee, deposit, borrowedGallons, total, slotStart, slotEnd, address{line, barangay, city, landmark}, statusHistory, createdAt; on cancel: status `CANCELLED`, cancelledAt |
| `station/counters` | nextOrderNumber (+1 in the same transaction as the order) |
| `station/settings` | `slots[]` (owner, new): daily windows as start/end minutes |

- **Prices come from the calculator:** step 1–3 totals come from Stage 2's `PriceCalculator` (fees, deposit). Lines snapshot name and unit price.
- **Order number at once:** a buyer's order gets its `WR-` number in the same transaction that creates it, so the buyer sees `WR-0043` immediately. Buyer ordering needs a connection (spec §9.5), so there is no offline numbering here.
- **Utang on app orders:** the order is created `UNPAID` with method `UTANG`. The credit is **charged when the owner completes it** in Stage 5. At order time, both the app and the rules check that the total fits the buyer's remaining limit.
- **Demo e-wallet:** the order is created `PAID` with its demo reference. If it is cancelled or declined, the receipt shows "Refunded (demo)". No real money ever moves.
- **Borrowed gallons:** the deposit is added to the total now; the container ledger ("gallons held") is written when the order completes (Stage 5 or 7).

---

## 4. Security Rules v4

- A buyer may create an order only:
  - for themselves (`buyerUid == auth.uid`, `customerId == auth.uid`), channel `app`, status `PENDING`;
  - with the same line-sum check as walk-ins, plus fees, deposit and total adding up;
  - with paymentStatus `UNPAID`, or `PAID` with a demo reference;
  - for Utang: credit on and `balance + total ≤ creditLimit` in their customer record;
  - in a transaction that moves `station/counters` by exactly +1 and uses that number.
- A buyer may change their own order only from `PENDING` to `CANCELLED`.
- Buyers read only their own orders; they never read other customers or inventory.
- The owner edits `station/settings.slots`.
- Emulator tests for each rule, including "a buyer can't create an order for someone else", "can't cancel after acceptance" and "utang over the limit is refused".

---

## 5. How it's built

```
domain/            OrderDraft (what + how + pay, immutable), OrderDraftPricer (via PriceCalculator),
                   SlotRules (future, within hours, same-day only when open), ReorderBuilder,
                   Greeting (time of day), DeliverySlot (exists) list parsing
data/repo/         OrderRepository += placeOrder(...), cancelOrder(...), observeMyOrders(uid)
data/firebase/     FirestoreOrderRepository additions, slots in station settings mapper
ui/buyer/home/     HomeFragment + ViewModel, ActiveOrderCardView, TodaysPricesView
ui/buyer/order/    NewOrderFragment + ViewModel (3 steps), WhatStepView, HowStepView, PayStepView,
                   DemoPaySheet, SlotPickerView
ui/buyer/orders/   OrdersFragment, OrderTrackingFragment, StatusTimelineView (exists in components)
ui/owner/          Station details: Delivery slots editor
```

---

## 6. Work split (subagents)

| # | Task | Model | Depends on |
|---|---|---|---|
| 1 | Domain: OrderDraft, pricer, SlotRules, ReorderBuilder, Greeting; repository interface additions + fakes; unit tests | Sonnet | — |
| 2 | Firestore: placeOrder transaction, cancel, observeMyOrders, slots in settings; rules v4 + emulator tests | Sonnet | 1 |
| 3 | New order flow (3 steps, slot picker, demo pay sheet, confirmation) | Sonnet | 1 |
| 4 | Buyer Home, Orders tab, Order tracking; owner Delivery slots editor | Sonnet | 1 |
| 5 | Strings, previews (light + dark, 200% font), polish | Haiku | 2, 3, 4 |
| — | Review, integrate, build, tests, lint, previews, APK, pull request | Me | all |

---

## 7. How it's checked

- **Unit tests:**
  - §3.4: 3 × 5-gal purified delivery = ₱120, and 2 round + 1 × 4 L = ₱70 before the delivery fee;
  - not-offered pairs can't be picked; at least 1 item;
  - slot in the past, outside hours, or same-day while closed is refused;
  - utang only with credit on and within the limit;
  - Reorder at today's prices, dropping items no longer offered;
  - greeting by time of day;
  - every ViewModel with fakes.
- **Rules tests:** listed in §4.
- **Previews (light + dark):** Home (with and without an active order), each of the 3 steps, the demo pay sheet, tracking, Orders tab, the owner slots editor.

**Acceptance criteria**
1. A buyer orders 3 × 5-gal delivery in 3 steps and sees ₱120 (spec criterion 2).
2. The order gets a `WR-` number at once and shows on tracking as "Order sent".
3. The buyer can cancel while it's "Order sent", and not after the owner changes it (rules test).
4. Demo GCash produces a `GC-DEMO-…` reference and the order is marked paid (spec criterion 6).
5. Utang is only offered when credit is on, and an over-limit utang order is refused by the rules.
6. Reorder last rebuilds the order at today's prices.

---

## 8. Decisions for you

| # | Question | My recommendation |
|---|---|---|
| D1 | Delivery slots: a fixed daily list the owner edits (e.g. 8–10, 10–12, 1–3, 3–5), or computed from opening hours? | **Owner-edited list**, seeded with those four, only offered within opening hours. |
| D2 | Limit orders per slot (capacity)? | **Not now.** Add it later if slots get crowded. |
| D3 | When is an app utang order charged to the buyer's balance? | **When the owner completes it** (Stage 5), so cancelled or declined orders never touch the balance. |
| D4 | A demo GCash/Maya order that gets cancelled or declined: | **Mark it "Refunded (demo)".** No real money moves. |
| D5 | How far ahead can a buyer pick a slot? | **Today and the next 6 days.** |
| D6 | Can a buyer place a new order while one is still in progress? | **Yes**, with a note on Home that one is already on the way. |
| D7 | Bottom nav for buyers: Home, Orders, Schedules, Profile, as in the spec. | **Yes.** Schedules stays "coming soon" until Stage 6. |

---

## 9. What I need from you
- **Now:** approve this plan (and D1–D7), or tell me what to change.
- **Before testing on your phone:** deploy the rules again, or set up automatic deploys (option A).
