# Stage 5: Order handling (plan for review)

**Branch:** `feat/orderHandling`. **Spec:** §5, §6.3, §7 and §9.3 of `docs/SPEC.md`.
**Goal:** the owner sees buyers' orders arrive live, moves each one through its statuses with one tap, declines with a reason, and completes it with the payment settled. The buyer sees every change on their tracking screen and in an in-app notification inbox. This is the **first end-to-end milestone**: a buyer orders, the owner delivers, both phones agree.

---

## 1. What you will be able to do at the end

| Who | Flow |
|---|---|
| Owner | **Orders tab** with segments **New (n) · Active (n) · Done**. New orders appear at the top within seconds, with a sound and a notification while the app is open |
| Owner | Each card: number, status chip, customer, items, fulfilment with slot and landmark, payment, and **one primary action**: Accept → Start preparing → Out for delivery (or Ready for pickup) → Complete |
| Owner | **Decline** with a reason (Out of stock / No rider / Outside our area / Closed / Other + note) |
| Owner | **Order detail:** name, mobile, address, landmark, **Call** and **Text**, items, totals, timeline, an optional **rider note** ("Kuya Jun, blue motorbike") that the buyer sees |
| Owner | **Complete:** settle the payment. Cash: confirm "Collected ₱120" (with an optional change helper). Demo e-wallet: already paid. Utang: charged to the customer's balance (blocked if it would go over the limit) |
| Owner | **Void** a completed app order with a reason, as for walk-ins (stock, utang and borrowed gallons reversed) |
| Buyer | Tracking updates live; each change also lands in a **notification inbox** (bell with an unread badge on Home) and as a phone notification while the app is open or recently used |
| Buyer | A declined order shows the station's reason; a declined demo payment shows "Refunded (demo)" |

---

## 2. Screens

1. **Owner Orders tab** (replaces "coming soon"): segmented buttons with counts, live list, pull-to-refresh not needed (it's live). Empty states per segment.
2. **Owner order detail** with the action bar at the bottom (primary action + overflow: Decline, Add rider note, Void when completed).
3. **Decline sheet** and **Complete sheet** (payment settlement), each with a confirmation (your rule).
4. **Buyer notification inbox** (from a bell on Home): newest first, unread in bold, tap → tracking; "Mark all as read".
5. **Notification permission** rationale card, shown once per phone the first time the Orders tab (owner) or Home (buyer) opens on Android 13+.

---

## 3. Data (Cloud Firestore, §9.3)

| Path | What this stage writes |
|---|---|
| `orders/{id}` | status, statusHistory[], acceptedAt…, declineReason, declineNote, riderNote, paymentStatus `PAID` / `ON_CREDIT` at completion, cashReceived/change, stockUsed |
| `users/{buyerUid}/notifications/{id}` | title, body, orderId, read, createdAt — written in the **same batch** as each buyer-visible status change |
| `stockMovements`, `inventory` | `sale` movements at completion (same as walk-ins) |
| `creditLedger`, `customers` | utang charge at completion; totalSpent/orderCount on completion |
| `containerLedger/{id}` | `lend` for borrowed gallons at completion, plus the customer's `gallonsHeld` (the screens for this come in Stage 7) |

- **One batched write per action:** status + history + buyer notification (+ stock, credit and gallons on Complete).
- **Owner alerts don't need an inbox:** the owner's app already listens to PENDING orders, so a new one triggers the sound and notification directly.

---

## 4. Security Rules v5

- **Owner transitions only along §5:** PENDING → ACCEPTED or DECLINED (reason required); ACCEPTED → PREPARING; PREPARING → OUT_FOR_DELIVERY (delivery, Fetch & Refill) or READY_FOR_PICKUP (pickup); those → COMPLETED (payment PAID or ON_CREDIT); COMPLETED → VOIDED (reason). Each change appends exactly one history entry; nothing else on the order may change except the listed fields.
- **Utang at completion:** `getAfter(customer).balance == before + total` and within the limit (as at the counter).
- **Notifications:** the owner may create a buyer's notification only alongside a status change of that buyer's order; the buyer may only read their own and flip `read` to true.
- Emulator tests for every allowed and refused transition, including "buyer can't accept", "owner can't skip PREPARING", "pickup can't go out for delivery", "complete unpaid refused", "utang over the limit refused".

---

## 5. How it's built

```
domain/order/   OrderTransitions (allowed next statuses per role and fulfilment, required fields),
                OrderQueue (New / Active / Done grouping and sort: NEW stays on top), CompletionBuilder
                (settlement → stock movements, credit charge, gallon lend), StatusNotice (buyer title/body
                per status), DeclineReason
data/repo/      OrderRepository += observeQueue(), advance(order, next, extras), decline(...), complete(...),
                voidOrder for app orders; NotificationRepository (observeInbox, markRead, unreadCount)
data/firebase/  batched writes with the buyer notification, rules v5 + tests
ui/owner/orders/  OrdersFragment (segments), OrderCardView, OwnerOrderDetailFragment, DeclineSheet,
                  CompleteSheet, RiderNoteSheet
ui/buyer/inbox/   InboxFragment, bell + badge on Home
notifications/    channels (Orders, Reminders, Stock & maintenance), permission helper, app-scoped
                  listeners that post system notifications while the process is alive
```

---

## 6. Work split (subagents)

| # | Task | Model | Depends on |
|---|---|---|---|
| 1 | Domain (transitions, queue, completion, notices, decline reasons) + repository interfaces + fakes + tests | Sonnet | — |
| 2 | Firestore actions with notifications in the same batch, inbox repository, rules v5 + emulator tests | Sonnet | 1 |
| 3 | Owner Orders tab, detail, decline / complete / rider-note sheets, void for app orders | Sonnet | 1 |
| 4 | Notifications: channels, permission, listeners with sound, buyer inbox and bell | Sonnet | 1 |
| 5 | Strings, previews, polish | Haiku | 2, 3, 4 |
| — | Review, integrate, build, tests, lint, previews, APK, pull request | Me | all |

---

## 7. How it's checked

- **Unit tests:** every transition per role and fulfilment; queue grouping and sort; completion for cash / demo / utang (charge and limit), stock deduction, gallon lend; notice texts; every ViewModel with fakes.
- **Rules tests:** listed in §4.
- **Previews (light + dark):** Orders tab (New with two orders, Active, Done), detail, decline sheet, complete sheet (cash with change, utang), buyer inbox, Home with an unread badge.

**Acceptance criteria (spec §13)**
1. With the owner's app open, a buyer's order appears at the top of New without refreshing, with a sound (criterion 3).
2. The owner accepts it; the buyer's open app updates and shows an in-app notification within seconds (criterion 3).
3. Each status change appears on the buyer's timeline with a time and in their inbox (criterion 4).
4. A declined order shows the reason to the buyer; a cancelled-by-buyer order disappears from New.
5. Completing a cash order marks it paid and deducts stock; an utang completion over the limit is refused.

---

## 8. Decisions for you

| # | Question | My recommendation |
|---|---|---|
| D1 | When does an app order deduct stock? | **At completion**, like walk-ins, so declined and cancelled orders never touch stock. |
| D2 | Completing a cash order: | **"Collected ₱120"** confirmation, with an optional "cash received → change" helper. |
| D3 | Utang order that would go over the limit at completion: | **Blocked** with a message; the owner collects cash instead or raises the limit. |
| D4 | Borrowed gallons: | **Record the lend at completion now** (ledger + gallons held), build the screens in Stage 7, so no history is lost. |
| D5 | Decline reasons: | Out of stock · No rider available · Outside our delivery area · Station closed · Other (note required). |
| D6 | Rider note: | **Visible to the buyer** on tracking (who's coming, vehicle). |
| D7 | The Done segment shows: | **Today and the last 7 days**; older orders live in customer history (Stage 7) and reports (Stage 8). |
| D8 | Notification permission: | **Ask once** with a short rationale card the first time Orders (owner) or Home (buyer) opens. |

---

## 9. What I need from you
- **Now:** approve this plan (and D1–D8), or tell me what to change.
- **Rules:** deploy automatically when Stage 5 is merged.
