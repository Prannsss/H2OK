# Stage 3: Counter sales (plan for review)

**Branch:** `feat/counterSales`. **Spec:** §3.3, §5, §6.2, §9.3 and §9.5 of `docs/SPEC.md`.
**Goal:** the owner sells to walk-in customers from the Counter tab in a few taps, takes cash, demo e-wallet or utang, shares a receipt image, and can void a sale. Every sale deducts stock in the same write, and it works offline.

---

## 1. What you will be able to do at the end

| Who | Flow |
|---|---|
| Owner | **Counter tab:** tap product tiles to build a cart (tap again to add one more, long-press or − to remove) |
| Owner | See the live total, pick **Cash / GCash (demo) / Maya (demo) / Utang**, and tap **Charge ₱65** |
| Owner | Cash: type or tap the cash received (₱50, ₱100, ₱200, ₱500, ₱1,000, Exact), and the change shows at once |
| Owner | GCash/Maya demo: the sale gets a mock reference like `GC-DEMO-4F7K2Q`, marked DEMO on the receipt |
| Owner | Utang: pick or quickly add a customer; blocked when their credit is off or the sale goes over their limit |
| Owner | Confirm the charge ("Charge ₱65 in cash?"), then see the receipt and **Share** it as an image |
| Owner | **Today's sales** list on the Counter: each sale with number, time, items, total and payment |
| Owner | **Void** a sale with a required reason (and a confirmation). The sale stays on record as VOIDED; its stock and utang are reversed |
| Owner | Sell with no internet. The sale shows "Waiting to sync" and gets its real `WR-` number once online |

Buyers see nothing new in this stage.

---

## 2. Screens

1. **Counter tab** (replaces the "coming soon" screen):
   - Product grid from the live catalog: one tile per offered size × water type, then add-ons. Each tile shows the name, price and a count badge; selected tiles show a check.
   - Cart panel at the bottom: lines with − / + steppers, subtotal, and a big **Charge ₱…** button (disabled when empty). "Clear cart" asks first.
   - A **Today** button in the top bar opens Today's sales.
2. **Payment sheet** (opens from Charge):
   - Connected button group: Cash · GCash · Maya · Utang.
   - Cash: amount field plus quick chips; change in large text; Charge is disabled until the cash covers the total.
   - GCash/Maya: a DEMO label and a note that no real money moves.
   - Utang: customer picker (search by name or mobile), **+ New customer** (name, mobile, credit on, limit defaulting to ₱500), and the customer's balance, limit and what this sale would make it. Over the limit or credit off: a warning, and Charge is disabled.
   - **Confirm dialog** before saving (your rule for payments).
3. **Receipt screen:** station name and phone, number, date and time, lines, total, payment, cash and change or reference, and DEMO if applicable. **Share** renders it to an image (PNG through the Android share sheet); **New sale** returns to an empty Counter.
4. **Today's sales:** list with a total for the day; tapping a sale opens its receipt with **Void**.
5. **Void sheet:** reason chips (Wrong item / Wrong amount / Customer returned / Other plus a note), then a red confirmation.

---

## 3. Data (Cloud Firestore, §9.3)

| Path | What this stage writes |
|---|---|
| `orders/{id}` | number, channel `walk_in`, fulfilment `pickup`, status `COMPLETED`, paymentStatus `PAID` or `ON_CREDIT`, paymentMethod, paymentRef, isDemoPayment, cashReceived, change, lines[{kind, refId, name, qty, unitPrice}], subtotal, total, customerId?, statusHistory, createdAt; on void: status `VOIDED`, voidReason, voidedAt |
| `station/counters` | nextOrderNumber (transaction) |
| `stockMovements/{id}` | one `sale` per item used; on void, one `void_reversal` per item |
| `inventory/{id}` | onHand via `FieldValue.increment` |
| `customers/{id}` | **new, minimal:** name, mobile, creditEnabled, creditLimit, balance, totalSpent, orderCount, createdAt |
| `creditLedger/{id}` | `charge` for an utang sale; `adjust` with a reason on its void |

- **One batched write per sale:** the order, its stock movements, the inventory increments and, for utang, the ledger entry plus the customer's balance. A void is one batched write too.
- **Order numbers:** online, a transaction on `station/counters` gives `WR-0042`. Offline, the sale is saved at once with `OFF-` plus a short random id and `numberPending: true`. When the owner's app is online, it assigns real numbers to pending sales in time order. The receipt shows "Number pending" until then.
- **Prices are snapshots:** each line stores the name and unit price used, so later price changes never alter a receipt (§3.3).

---

## 4. Security Rules v3

- `orders`: the owner can create walk-in orders only as `COMPLETED` with channel `walk_in`, a valid lines/total shape and a total equal to the sum of its lines. The owner can change a completed order only to `VOIDED`, with a reason; nothing else on a completed order changes.
- `stockMovements`: types `sale` and `void_reversal` are now allowed (owner only).
- `customers` and `creditLedger`: owner only in this stage (buyers read their own record from Stage 4).
- **Credit limit:** an utang sale is accepted only if, after the write, `balance ≤ creditLimit` and `creditEnabled == true` (`getAfter`). This is acceptance criterion 7, so it holds even against a modified app.
- `station/counters`: owner only, increments by exactly 1.
- Rules tests on the emulator: walk-in create, bad totals refused, void without a reason refused, the over-limit credit sale refused, a buyer can't create walk-ins or read customers.

---

## 5. How it's built (Java, OOP, MVVM)

```
domain/model/   Order, OrderLine, OrderStatus, PaymentStatus, PaymentMethod, Channel, Customer,
                CreditEntry, OrderNumber, VoidReason
domain/         Cart (immutable, add/remove/increment), SaleBuilder (cart + catalog + payment -> Order
                via PriceCalculator), CashTender (cash -> change, via ChangeCalculator), CreditCheck,
                DemoReference (GC-DEMO-/MY-DEMO- ids), SaleReversal (order -> stock and ledger reversals)
data/repo/      OrderRepository, CustomerRepository
data/firebase/  FirestoreOrderRepository (sale and void batches, number transaction),
                FirestoreCustomerRepository, mappers, PendingNumberAssigner
ui/owner/counter/  CounterFragment, ProductTileAdapter, CartPanelView, PaymentSheet, ReceiptFragment,
                   ReceiptRenderer (view -> PNG -> FileProvider share), TodaySalesFragment, VoidSheet,
                   CustomerPickerSheet
```

- Pure-Java pieces with unit tests: Cart, SaleBuilder, CashTender, CreditCheck, DemoReference, SaleReversal.
- Every money value stays `long` centavos.

---

## 6. Work split (subagents)

| # | Task | Model | Depends on |
|---|---|---|---|
| 1 | Domain models + Cart, CashTender, CreditCheck, DemoReference + unit tests | Haiku | — |
| 2 | SaleBuilder, SaleReversal (stock and credit reversal) + §3.4 walk-in test | Sonnet | 1 |
| 3 | Order and Customer repositories, sale/void batches, order-number transaction and offline numbering, rules v3 + emulator tests | Sonnet | 1 |
| 4 | Counter screen, product grid, cart panel, payment sheet, customer picker | Sonnet | 2, 3 |
| 5 | Receipt screen + image share, Today's sales, Void sheet | Sonnet | 3 |
| 6 | Strings, previews (light + dark, 200% font), polish | Haiku | 4, 5 |
| — | Review, integrate, build, tests, lint, previews, APK, pull request | Me | all |

---

## 7. How it's checked

- **Unit tests:**
  - the §3.4 walk-in: 2 round + 1 cap = ₱65, cash ₱100 → change ₱35;
  - cash short of the total is refused; Exact gives ₱0 change;
  - utang over the limit or with credit off is refused;
  - a sale deducts its recipe stock; a void puts it back;
  - a void reverses the utang charge;
  - a price change after a sale doesn't change its receipt;
  - DEMO references have the right prefix and are unique;
  - every ViewModel, with fake repositories.
- **Rules tests:** listed in §4.
- **Previews (light + dark):** Counter with a cart, payment sheet (cash, GCash, utang over the limit), receipt, Today's sales, void sheet, a sale waiting to sync.
- **Gates:** build, all tests and lint (0 errors).

**Acceptance criteria**
1. 2 round refills + 1 cap, cash ₱100 → change ₱35; the receipt shares as an image (spec criterion 5).
2. In airplane mode the same sale saves, deducts stock, shows "Waiting to sync", and gets a `WR-` number after reconnecting.
3. A GCash demo sale has a `GC-DEMO-…` reference and is marked DEMO (spec criterion 6).
4. A credit sale over the limit is blocked in the app and by the rules (spec criterion 7).
5. Voiding a sale keeps it as VOIDED with its reason, and restores stock and the utang balance.
6. Charging, clearing the cart and voiding each ask for confirmation first.

---

## 8. Decisions for you

| # | Question | My recommendation |
|---|---|---|
| D1 | Utang needs customers, which the plan puts in Stage 7. Add a **minimal** customer record now (quick add with name, mobile, credit on/off, limit), and build the full Customers tab in Stage 7? | **Yes.** Otherwise Utang at the counter stays disabled until Stage 7. |
| D2 | Lending gallons (₱150 deposit) at the counter: now, or with container deposits in Stage 7? | **Stage 7.** Walk-ins usually bring their own gallons. |
| D3 | Add a ₱1,000 quick chip next to ₱50, ₱100, ₱200, ₱500 and Exact? | **Yes.** ₱1,000 bills are common. |
| D4 | How far back can a sale be voided? | **Any time**, owner only, reason required. Reports (Stage 8) show voids separately. |
| D5 | Receipts: share as an image only? Bluetooth receipt printers are out of scope for v1. | **Image only.** |
| D6 | Offline sales use a temporary `OFF-…` number until the app is online (spec §9.5). | **Yes**, as in the spec. |
| D7 | Keep `DECLINED` and `READY_FOR_PICKUP` statuses (spec D8, D9)? They matter from Stage 5. | **Keep both.** |

---

## 9. What I need from you
- **Now:** approve this plan (and D1–D7), or tell me what to change.
- **Before testing Stage 3 on your phone:** deploy the new rules again (same command as Stage 2). I'll remind you with the APK.
