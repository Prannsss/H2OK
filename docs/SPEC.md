# H2OK — Product & Technical Specification

**Version:** 0.3 (Firebase Spark plan, in-app notifications)
**Source:** Canva deck "Water Refilling Station Proposal" (17 slides)
**Platform:** Android, **Java only** (no Kotlin, no Jetpack Compose)
**Application ID:** `com.h2ok.prannsss.app`
**Backend:** Firebase **Spark (no-cost) plan** only: Firebase Authentication (Google sign-in), Cloud Firestore and Firebase Cloud Messaging (free). No Cloud Functions, no Cloud Storage, no paid services. Since Stage 8d a free Cloudflare Worker (`cloud/pushWorker`, at `h2ok.prannsss.dev`) sends push notifications and Brevo emails (§7).
**Design target:** Material 3 Expressive look and feel, built with Android Views + Material Components for Android (MDC) 1.14
**Language:** English only

---

## 1. Product summary

H2OK is a mobile app for **one neighborhood water refilling station** and the households and small offices that buy from it. It replaces text-message ordering, the handwritten notebook, remembered *utang* (credit), and untracked containers and stock.

### 1.1 Problems solved (deck slide 2)
| Today | H2OK |
|---|---|
| Orders arrive by text/call/Messenger and get buried | Every order lands in one queue with a status |
| The notebook is the system | Sales, payments and expenses are recorded and reportable |
| Nobody knows who owes what or who holds the station's gallons | Utang ledger with limits; container deposit ledger |
| Stock runs out quietly | Low-stock alerts against reorder levels |

### 1.2 Roles
| Role | Who | Access |
|---|---|---|
| **Buyer** (client) | Households, small offices | Order, track, reorder, schedules, profile |
| **Owner** | Runs the counter, deliveries and books | Everything: queue, POS, customers, utang, inventory, catalog & prices, reports, settings |

- **No staff accounts in v1.** The owner does all station actions. Orders may carry an optional free-text "rider" note (e.g. "Jojo") for the owner's own reference.
- One APK. After Google sign-in the app routes to the **Buyer** shell or the **Owner** shell based on `profiles.role`.
- The owner role is granted only to Google accounts listed in the Firestore `owners` collection, which is created by hand in the Firebase console and cannot be written by the app. Everyone else becomes a Buyer.

---

## 2. Scope

### 2.1 In scope (v1, stages 0–9)
Ordering, Fetch & Refill (*sundo-hatid*), recurring schedules, order tracking with **in-app notifications**, counter POS, order queue, customers, utang, container deposits, inventory, editable catalog (container sizes, water types, prices), dashboard, reports with CSV export, expenses and maintenance log, light/dark mode, large-text support.

### 2.2 Out of scope (v1)
- **Real online payments.** GCash and Maya are **simulated** (see §4.3, §6.2). No payment gateway, no real money movement.
- **Email.** No transactional email (no Brevo).
- ~~Push notifications while the app is closed.~~ Added in Stage 8d without Cloud Functions, through a free Cloudflare Worker (§7).
- Staff accounts, multiple stations, live rider GPS, iOS/web, non-English UI.

---

## 3. Catalog & pricing (deck slide 10)

The catalog is **fully data-driven and owner-editable**. Nothing below is hard-coded except as seed data.

### 3.1 Model
- **Container sizes** — owner can add, rename, reorder and disable. Each has: name ("Round 5-gallon"), short name ("Round 5-gal"), volume in liters, shape note, icon, active flag.
- **Water types** — Purified, Mineral, Alkaline (owner can add/disable).
- **Refill prices** — a price per *(container size × water type)* pair. A missing pair means "not offered".
- **Add-on products** — caps, seals, new containers, etc. (name + price).
- **Fees & deposits** — delivery fee per container, Fetch & Refill fee per container, gallon deposit. Stored in station settings.

### 3.2 Seed data
| Item | Default price |
|---|---|
| Round 5-gallon, purified | ₱30 |
| Slim 5-gallon, purified | ₱30 |
| 5-gallon, mineral | ₱35 (placeholder) |
| 5-gallon, alkaline | ₱40 (placeholder) |
| 4 L jug, purified | ₱10 |
| 10 L jug, purified | ₱18 |
| Delivery fee | ₱10 per container |
| Fetch & Refill fee | ₱10 per container (placeholder) |
| Gallon deposit | ₱150 |
| New 5-gallon container | ₱200 |
| Cap | ₱5 |

### 3.3 Rules
- **Money is stored as integer centavos** (`long` in Java, integer fields in Firestore). Never `float`/`double`. Display as `₱2,340`.
- **Order lines snapshot** name and unit price at the time of sale, so changing a price never alters past receipts.
- Changing a price takes effect for new orders only. Pending orders keep the price shown to the buyer when they placed them.

### 3.4 Worked examples (must pass as unit tests)
- 3 × 5-gal purified delivery = 3×₱30 + 3×₱10 = **₱120**
- New order: 2 round + 1 × 4 L = **₱70** (before delivery fee)
- Walk-in: 2 round (₱60) + 1 cap (₱5) = ₱65; cash ₱100 → change **₱35**

---

## 4. Buyer features

### 4.1 Sign-in & profile (Stage 1)
- **Continue with Google** is the only sign-in/sign-up method. Android Credential Manager gets a Google ID token, which is exchanged for a Firebase Auth credential (`GoogleAuthProvider.getCredential`). First sign-in creates the account.
- After first sign-in, a short onboarding collects: mobile number, delivery address (address line, barangay, city, **landmark**). Name and email come from Google.
- Profile: name, mobile, email (read-only, from Google), addresses (multiple, one default).
- **Locked-until-Edit pattern** (slide 12): each saved field is read-only with an `Edit` button; tapping it unlocks only that field with `Cancel` / `Save`. On save, show a snackbar ("Mobile number saved").
- Sign out.

### 4.2 Home (slide 13)
- Greeting by time of day + first name ("Good morning, Maria").
- Station **Open/Closed** chip (from station hours + manual override).
- **Active order card** (hero, primary container): status, items summary, arrival window, wavy progress. Tap → Order tracking.
- **Reorder last**: one tap pre-fills the last order at **today's** prices, shown for confirmation.
- **Today's prices** card.
- Primary action **Order water** (full-width, thumb zone).
- Bottom nav: Home, Orders, Schedules, Profile.

### 4.3 New order — 3 steps (slides 4, 12)
Stepper header: `1 What · 2 How · 3 Pay`.
1. **What** — quantity stepper for each active container size; single-select **water type** (connected button group). Only offered size × type pairs are selectable. Footer: `Next · ₱70`.
2. **How** — Pickup at station / Delivery / Fetch & Refill. Delivery and Fetch & Refill need an address and a **time slot** (owner-configured). Options: borrow station gallons (adds deposit) or buy new containers.
3. **Pay** — Cash on delivery/pickup, **GCash (demo)**, **Maya (demo)**, or **Utang** (only if credit is enabled for this buyer and the total fits the remaining limit). Review & confirm.

**Simulated e-wallet payment:** choosing GCash or Maya opens a demo pay sheet styled neutrally (no GCash/Maya logos or trademarks), clearly labelled **DEMO — no real money is charged**. Tapping *Pay* waits ~1.5 s with a loading indicator, then generates a mock reference (`GC-DEMO-8F3K21` / `MY-DEMO-…`) and marks the payment PAID. A "Simulate failure" option exists in debug builds for testing.

Validation: ≥ 1 item; slot in the future and within hours; same-day slots only when the station is open.

### 4.4 Order tracking (slides 6, 13)
- Order number `WR-0042`, fulfilment type, items.
- Vertical status timeline with a time for each reached status; current step highlighted.
- Total + payment method + payment status.
- `Call the station` (ACTION_DIAL).
- **Cancel** only while `PENDING`. After acceptance, only Call.
- Live updates through a Firestore snapshot listener; each status change also shows an in-app notification (§7).

### 4.5 Fetch & Refill and Schedules (slides 5, 13)
- A schedule = items + fulfilment (Delivery or Fetch & Refill) + address + slot + recurrence (chosen weekdays; weekly or every other week).
- List shows active/paused counts; each row has an on/off switch.
- Each occurrence creates a real order **one day before** the delivery date. With no server, this runs on the devices (§9.4): whichever of the owner's or buyer's app runs first creates it, using a deterministic document ID so it is never created twice.
- Buyer gets a **local** reminder notification the **evening before** each delivery (default 19:00), scheduled on the buyer's phone with WorkManager. Works with the app closed because the schedule is known on the device.
- Add / edit / pause / delete.

### 4.6 Order history
Past orders with status, total, date. Tap → tracking/receipt. Reorder action on each.

---

## 5. Order lifecycle (slides 6, 9)

```
PENDING ──accept──▶ ACCEPTED ──▶ PREPARING ──┬─(delivery / fetch)─▶ OUT_FOR_DELIVERY ──▶ COMPLETED
   │                                         └─(pickup)───────────▶ READY_FOR_PICKUP ──▶ COMPLETED
   ├──buyer cancels (PENDING only)──▶ CANCELLED
   └──owner declines (reason)──────▶ DECLINED
COMPLETED ──owner voids (reason)──▶ VOIDED
```

| Status | Buyer label | Who moves it |
|---|---|---|
| PENDING | Order sent | Buyer, or schedule job |
| ACCEPTED | Station said yes | Owner |
| PREPARING | Gallons being filled | Owner |
| OUT_FOR_DELIVERY | On the way | Owner |
| READY_FOR_PICKUP | Ready at the station | Owner (pickup orders) |
| COMPLETED | Delivered and paid | Owner, once payment is settled |
| CANCELLED | Cancelled | Buyer, only from PENDING |
| DECLINED | Station couldn't take it | Owner, reason required |
| VOIDED | — (owner-side) | Owner, reason required |

> `DECLINED` and `READY_FOR_PICKUP` are additions to the deck — **pending your confirmation** (§11).

- Payment status is separate: `UNPAID`, `PAID`, `ON_CREDIT`. COMPLETED requires PAID or ON_CREDIT.
- Allowed transitions are enforced by **Firestore Security Rules** (who may move which status to which) — illegal moves are rejected even if the client is modified.
- Every transition appends to `order_status_history` with a timestamp.
- Every buyer-visible transition writes an in-app notification for the buyer (§7).
- **Walk-in sales are created directly as COMPLETED.**
- Order numbers: `WR-` + zero-padded number from a Firestore counter document, allocated in a transaction (`WR-0042`).

---

## 6. Owner features

### 6.1 Dashboard (slide 14)
- Greeting + date.
- **Today's sales** hero: total ₱, refill count, delivery count, mini bar chart.
- Tiles: **New** orders, **Out now**, **Unpaid** ₱.
- Low-stock banner (warning color) when any item is under its reorder level.
- **Next deliveries** (time, customer, items, area).
- Bottom nav: Dashboard, Counter, Orders, Customers, More (Inventory, Utang, Reports, Expenses & Maintenance, Catalog & Prices, Settings).

### 6.2 Counter / POS (slides 7, 14)
- Grid of product tiles from the live catalog (tap to add, tap again to increment, selected tiles show a check). **Tap, don't type.**
- Cart with live total.
- Payment: **Cash / GCash (demo) / Maya (demo) / Utang** (connected button group).
  - Cash: enter cash received → **change auto-computed**; quick chips (₱50, ₱100, ₱200, ₱500, Exact).
  - GCash/Maya demo: tapping *Charge* generates a mock reference number, saved with the sale.
  - Utang: pick a customer; blocked when credit is off or the sale exceeds the limit.
- `Charge ₱65` → sale saved as a COMPLETED order, channel `WALK_IN`.
- **Receipt as image**: render the receipt view to a bitmap, share via Android share sheet (FileProvider).
- **Void**: reason required; original kept and marked VOIDED; stock and ledgers reversed in the same batched write.
- **Works offline:** Firestore offline persistence queues the sale and syncs when back online (see §9.5).

### 6.3 Order queue (slides 8, 14)
- Segmented tabs: **New (n)**, **Active (n)**, **Done**.
- Sorted by status then time; **NEW stays on top until accepted**.
- Card: order no., status chip, customer, items, fulfilment + slot/landmark, payment. One primary action per status (Accept → Start preparing → Out for delivery / Ready → Done).
- Decline with reason. Optional rider note.
- Detail: name, mobile, address, landmark, **Call** and **Text** (ACTION_DIAL / `sms:`).
- New orders arrive live through a Firestore listener, with an in-app notification and sound while the app is open.

### 6.4 Customers (slide 15)
- List with search.
- Owner can create customers **without an app account** (walk-ins on utang). A customer may link to a buyer account; buyer accounts get a customer record automatically.
- Profile: name, customer since, mobile, address, landmark, Edit / Call / Text, stats (**orders, utang ₱, gallons held**), total spent, recent orders.

### 6.5 Utang / credit (slides 10, 15)
- Credit **off by default** per customer; owner turns it on.
- Default limit **₱500** (editable globally and per customer).
- Any sale that would exceed the limit is **blocked by Security Rules** (the rule checks the customer's balance after the write against their limit).
- Ledger: total owed + number of customers; per-customer balance, since-date, chip (`Near` ≥ 80%, `Limit` at 100%), progress bar.
- **Record payment** (partial/full; cash or demo e-wallet).
- Append-only ledger (CHARGE, PAYMENT, ADJUST with reason).

### 6.6 Container deposits (slide 10)
- Tracks station gallons each customer holds. Lending charges the ₱150 deposit; returning refunds it. Both are ledger entries. Shown as "Gallons held".

### 6.7 Inventory (slides 10, 15)
- Items: purified water (liters in tank), containers per size, caps, seals, filters, plus owner-added items.
- Each: on-hand, unit, reorder level, OK/Low chip, progress bar.
- **Stock in** (qty, date, optional cost) and **adjustments** (reason required).
- Sales deduct stock automatically through a per-product **recipe** (e.g. one 5-gal refill = 1 cap + 1 seal + 18.9 L), editable by the owner.
- Low stock → dashboard banner + local notification.
- "Last stock-in" summary.

### 6.8 Reports, expenses, maintenance (slides 10, 16)
- Day / Week / Month / custom range.
- Sales by product and by payment method; expenses; **net = sales − expenses**. Demo e-wallet sales are shown as their method (GCash/Maya) but flagged demo.
- **CSV export** via share sheet (opens in Excel / Google Sheets).
- Expenses: date, category, amount, note.
- Maintenance log: task (filter change, sanitation…), date done, next due → local reminder.

### 6.9 Catalog & prices
Manage container sizes, water types, the size × type price grid, add-on products, fees, deposit. Changes affect new orders only (§3.3).

### 6.10 Settings
Station name, contact number, hours, open/closed override, delivery time slots, reminder time, default credit limit, theme (system/light/dark), dynamic color toggle, sign out.

---

## 7. Notifications (Spark plan plus a free Worker)

Everything below is free. Stage 8d added push notifications, the owner's live notification and buyer emails; see `docs/plans/stage8dPushNotifications.md` and `cloud/pushWorker/README.md`.

| Event | Recipient | How |
|---|---|---|
| Order status changes | Buyer | In-app notification (inbox + banner), plus a system notification while the app process is alive |
| New order (app or schedule) | Owner | Same as above, with sound |
| Delivery reminder, evening before | Buyer | **Local** notification scheduled by WorkManager on the buyer's phone (works with the app closed) |
| Low stock | Owner | Banner + local notification |
| Maintenance due | Owner | Local notification (WorkManager) |

- **In-app inbox:** `users/{uid}/notifications/{id}` (title, body, orderId, read, createdAt). The writer of a status change also writes the notification in the same batch. A bell icon with an unread badge sits in the top app bar.
- **While the app is open or recently backgrounded:** a Firestore snapshot listener on the inbox posts a system notification for each new unread item.
- **App closed (Stage 8d):** a Cloudflare Worker checks Firestore every minute (`orders.eventAt` after its cursor in `system/pushCursor`) and sends data-only FCM messages to the phones in `users/{uid}/devices/{deviceId}`: owner new order and buyer-cancelled order; buyer status updates. The buyer's phone shows them as one dismissible order-tracker notification per order with a progress bar. Delay: up to about a minute.
- **Owner "Station is live":** while the station is open and the owner opened the app that day, a foreground service (`specialUse`) keeps an ongoing notification ("2 new orders · 1 out for delivery") and alerts new orders instantly. It has Stop for today and a Settings switch, Keep station live while open.
- **Emails (Brevo):** "Your water is on the way" when an order goes out for delivery, and a receipt when a delivery or fetch order is completed. Sent from `noreply@h2ok.prannsss.dev`; each has a switch in Settings › Notifications › Email and in onboarding step 3. Email switches are independent of the push master switch.
- The in-app switches are mirrored to `users/{uid}.notificationPrefs` so the Worker respects them.
- Android 13+ `POST_NOTIFICATIONS` permission with a rationale screen. Channels: Orders, Reminders, Stock & maintenance.
- Channels add Station live (low importance, ongoing).

---

## 8. Look and feel — Material 3 Expressive in Java Views (slide 12)

Deck principles: **Pleasant** (water blue + teal, rounded cards, small bounce on tap) · **Easy to hit** (big buttons in thumb reach, one main action per screen) · **Easy to read** (light/dark, large text) · **Hard to mess up** (locked-until-Edit).

### 8.1 Theme
- Base theme: **`Theme.Material3Expressive.DayNight.NoActionBar`** from MDC **1.14.0** (stable).
- Seed color: brand blue from the logo, approx. **`#14679A`**; teal accent approx. **`#0F7C7C`**. Full light + dark tonal palettes for all M3 color roles generated with material-color-utilities in Stage 0 and committed as resources.
- Extra roles: **success** (green) and **warning** (amber), each with container/on-container colors for light and dark.
- Status chip colors: New = primary container; Accepted/Preparing = secondary container; On the way/Ready = tertiary container; Low/Near = warning; Limit/Declined = error container; OK/Completed/Paid = success.
- Dynamic color **off by default** (brand first); optional toggle.

### 8.2 Type
- **Poppins** (OFL, bundled in `res/font`), mapped to the M3 type scale; M3 Expressive **emphasized** styles for hero numbers (₱2,340) and titles.
- All text in `sp`; every screen must work at 200% font scale (no fixed heights on text containers).

### 8.3 Shape
- Expressive corners: cards 24dp, hero cards 32dp, pill buttons, chips 12dp.
- **Shape morph on press** for primary buttons and button groups (MDC 1.14 state-based shape).

### 8.4 Motion
- Spring physics via `androidx.dynamicanimation` `SpringAnimation`; reusable `BounceTouchHelper` (scale 0.96 → 1.0 on tap, damping ~0.5, stiffness ~1500).
- MDC motion: shared-axis between steps, container transform list → detail.
- Respect "Remove animations" (animator duration scale 0).

### 8.5 Components
| Need | Component |
|---|---|
| Water type, payment method, queue tabs | MDC connected **button group** / `MaterialButtonToggleGroup` |
| Active order progress, inventory levels | `LinearProgressIndicator` — **wavy** style for active order |
| Loading | MDC expressive **`LoadingIndicator`** |
| Actions with variants (Accept ▾ Decline) | MDC **split button** |
| Quantity `– 2 +` | Custom `QuantityStepperView` (48dp targets) |
| Order tracking timeline | Custom `StatusTimelineView` |
| Locked-until-Edit field | Custom `LockedFieldView` |
| Status tags | `Chip` (non-clickable) with role colors |
| Primary screen action | Full-width bottom `MaterialButton` (56dp+) or Extended FAB |
| Navigation | M3 `BottomNavigationView` |
| Dialogs/feedback | `MaterialAlertDialogBuilder`, `Snackbar`, modal bottom sheets |

### 8.6 Accessibility
48×48dp minimum targets (56dp for primary actions); text contrast ≥ 4.5:1; `contentDescription` on icon-only buttons; TalkBack order checked per screen; status never shown by color alone.

### 8.7 Brand assets
Logo: `docs/assets/h2ok_logo.jpg`. Stage 0 makes an adaptive launcher icon (mascot foreground on blue) and a splash screen (`androidx.core:core-splashscreen`).

---

## 9. Technical architecture

### 9.1 Stack (versions checked 2026-11-28)
| Concern | Choice |
|---|---|
| Language | Java 17, no Kotlin sources |
| Build | Gradle **9.9.x** wrapper, Android Gradle Plugin **9.5.x**, version catalog (`libs.versions.toml`) |
| SDK | `minSdk 26`, `compileSdk 37`, `targetSdk 37`, build-tools 37.0.0 |
| UI | Views + XML + **ViewBinding**; one Activity per shell (Buyer, Owner) + Fragments |
| Material | `com.google.android.material:material:1.14.0` |
| Navigation | AndroidX Navigation **2.10.x** (Fragment) + Safe Args (Java) |
| Architecture | MVVM: Fragment → ViewModel (`LiveData`) → Repository → Firestore |
| DI | **Hilt 2.60.x** (annotation processing) |
| Backend SDK | Firebase BoM **35.x**: `firebase-auth`, `firebase-firestore` (official Java APIs); `google-services` plugin 4.6.x |
| Google sign-in | `androidx.credentials` **1.6.x** + `googleid` **1.2.x** → Google ID token → Firebase Auth |
| Offline | Firestore offline persistence (built in) |
| Background work | WorkManager **2.12.x** (reminders, schedule order generation, maintenance, low-stock checks) |
| Images | Glide |
| Charts | MPAndroidChart (Apache 2.0, via JitPack) |
| CSV | Small in-house writer |
| Testing | JUnit 4, Mockito, AndroidX Test, Espresso; **Firebase Local Emulator Suite** for Security Rules tests |
| Static checks | Android Lint, Checkstyle (Google Java Style) |

### 9.2 Package layout
```
com.h2ok.prannsss.app
├── H2OkApp.java                 Hilt application
├── core/          Money, PesoFormatter, Clock, Result, validation
├── domain/        pure Java, no Android deps, fully unit tested:
│                  PriceCalculator, ChangeCalculator, CreditPolicy,
│                  OrderStateMachine, ScheduleExpander, MockPaymentGateway
├── data/
│   ├── firebase/   AuthRepository, FirestorePaths, mappers
│   ├── repo/       OrderRepository, CatalogRepository, CustomerRepository, …
│   └── work/       WorkManager workers
├── notifications/ InboxListener, NotificationChannels, ReminderScheduler
└── ui/
    ├── components/ QuantityStepperView, StatusTimelineView, LockedFieldView,
    │               StatusChip, BounceTouchHelper, MoneyTextView
    ├── auth/       sign-in, onboarding
    ├── buyer/      home, order, tracking, schedules, history, profile
    └── owner/      dashboard, pos, queue, customers, credit, inventory,
                    reports, catalog, settings
```

### 9.3 Data model (Cloud Firestore)
Money fields are integer centavos. Timestamps are Firestore `Timestamp`; the station's zone is `Asia/Manila`.

```
owners/{email}                   (created by hand in the console; app can only read its own entry)
users/{uid}                      role ('buyer'|'owner'), fullName, mobile, email, customerId, createdAt
users/{uid}/addresses/{id}       line, barangay, city, landmark, isDefault
users/{uid}/notifications/{id}   title, body, orderId, read, createdAt
station/settings                 name, phone, hours, openOverride, slots[], deliveryFee, fetchFee,
                                 depositAmount, defaultCreditLimit, reminderTime
station/counters                 nextOrderNumber
containerSizes/{id}              name, shortName, liters, icon, sortOrder, active
waterTypes/{id}                  name, sortOrder, active
refillPrices/{sizeId_typeId}     sizeId, waterTypeId, price, active
addonProducts/{id}               name, price, active, sortOrder, recipe {inventoryItemId: qty}
customers/{id}                   uid?, name, mobile, address, landmark, creditEnabled, creditLimit,
                                 balance, gallonsHeld, totalSpent, orderCount, createdAt
orders/{id}                      number, customerId, buyerUid?, channel ('app'|'walk_in'|'schedule'),
                                 fulfilment ('pickup'|'delivery'|'fetch_refill'), status, paymentStatus,
                                 paymentMethod, paymentRef, isDemoPayment, lines[{kind, refId, name, qty, unitPrice}],
                                 subtotal, deliveryFee, deposit, total, slotStart, slotEnd, address{…},
                                 riderNote, declineReason, voidReason, scheduleId, statusHistory[{status, at}],
                                 createdAt, updatedAt
schedules/{id}                   buyerUid, customerId, lines[], fulfilment, addressId, slot,
                                 daysOfWeek[], intervalWeeks, active
creditLedger/{id}                customerId, type ('charge'|'payment'|'adjust'), amount, orderId, method, ref, note, at
containerLedger/{id}             customerId, type ('lend'|'return'), qty, deposit, orderId, at
inventory/{id}                   name, unit, onHand, reorderLevel
stockMovements/{id}              itemId, type ('in'|'sale'|'adjust'|'void_reversal'), qty, cost, reason, at
expenses/{id}                    date, category, amount, note
maintenance/{id}                 task, doneAt, nextDueAt, note
```

**Consistency without a server:** every business action (place order, change status, walk-in sale, void, credit payment, lend/return gallons, stock in) is **one batched write** that updates the main document, its ledger entry, and the running totals together, using `FieldValue.increment` for balances and stock so it also works offline.

**Security Rules (the only server-side protection on Spark):**
- `isOwner()` = `exists(/databases/$(database)/documents/owners/$(request.auth.token.email))` and the email is verified.
- Buyers: read/write their own `users/{uid}` subtree and schedules; create orders only as `PENDING` for themselves with server-checked totals shape; cancel their own `PENDING` orders; read catalog and settings; read their own customer record and orders.
- Credit: an order or sale using utang is allowed only if, after the write, `customers.balance ≤ creditLimit` and `creditEnabled == true` (checked with `getAfter`).
- Status changes: the rules allow only the transitions in §5 and only by the right role.
- Owner: full read; writes catalog, settings, inventory, ledgers, expenses.
- Rules are kept in `firebase/firestore.rules` in the repo and tested with the Emulator Suite. They are pasted into **Firestore › Rules** in the console (or deployed with the Firebase CLI).

### 9.4 Jobs that would normally run on a server
With no Cloud Functions, these run on the phones with WorkManager:

| Job | Runs on | How it stays correct |
|---|---|---|
| Create tomorrow's order from each active schedule | Owner's app (daily + on open) **and** buyer's app (daily) | Order doc ID is `sched_{scheduleId}_{yyyyMMdd}`; a create of an existing ID fails, so it is never duplicated |
| Evening-before delivery reminder | Buyer's app | Local notification scheduled from the buyer's own schedules and upcoming orders |
| Low-stock check | Owner's app | Runs after each sale/stock change and daily |
| Maintenance due reminder | Owner's app | Local notification at `nextDueAt` |

### 9.5 Offline
- Firestore offline persistence on; screens read from cache instantly.
- **POS works offline**: the batched write is queued and syncs automatically. Offline sales get a temporary `OFF-…` number; the owner's app assigns the real `WR-` number (counter transaction) once online.
- Buyer ordering requires a connection (prices and slot availability must be current).

### 9.6 Configuration & secrets
- `app/google-services.json` — project config, not a secret; git-ignored to keep the repo portable.
- Firebase Android API keys are designed to ship in apps; data is protected by Security Rules and Auth. Restrict the key to the Android app in Google Cloud console before release.
- `keystore/debug.keystore` is committed so every machine signs debug builds with the same SHA-1 (needed for Google sign-in). Release keystore is never committed; its SHA-1 is added to Firebase before release.
- Spark-plan quotas (more than enough for one station): Firestore 50K reads, 20K writes, 20K deletes per day and 1 GiB stored; Authentication free up to 50K monthly active users.

---

## 10. Rollout stages (deck slide 16) → branches

Branch rule: `feat/`, `fix/`, `chore/`, `docs/` + camelCase, **no dashes**, never `claude/`. Commits are authored by the repo owner; no AI co-author trailers.

| Stage | Name | Deliverables | Branch |
|---|---|---|---|
| 0 | Look and feel | Gradle project, theme (colors/type/shape, light+dark), Poppins, launcher icon, splash, `ui/components`, debug component gallery | `feat/designSystem` |
| 1 | Accounts and profiles | Firebase wiring, Google sign-in, role routing, onboarding, profile + addresses, locked-until-Edit, first Security Rules | `feat/accounts` |
| 2 | Catalog, prices, stock | Container sizes, water types, price grid, add-ons, `PriceCalculator`, inventory, stock in/adjust, recipes | `feat/catalog` |
| 3 | Counter sales | POS, change, demo e-wallet, utang check, receipt image, void, offline sales | `feat/counterSales` |
| 4 | Buyer ordering | Home, 3-step order, demo pay sheet, reorder, history, tracking | `feat/buyerOrdering` |
| 5 | Order handling | Queue, status rules, live listeners, in-app notification inbox — **first end-to-end milestone** | `feat/orderHandling` |
| 6 | Schedules | Recurring schedules, Fetch & Refill, on-device order generation, local reminders | `feat/schedules` |
| 7 | Customers and credit | Customers, utang ledger + limits, container deposits | `feat/customersCredit` |
| 8 | Dashboard and reports | Dashboard, reports, CSV export, expenses, maintenance | `feat/dashboardReports` |
| 9 | Testing and release | Accessibility pass, data export, release signing, Play listing assets | `chore/release` |

A stage is done when it builds, unit tests pass, lint is clean, and it is usable on its own.

### 10.1 Orchestration
- **Orchestrator (main session):** owns this spec, splits each stage into tasks, reviews every diff, integrates, runs build + tests, commits, pushes, opens PRs.
- **Sonnet subagents:** logic-heavy work — repositories, ViewModels, Security Rules + tests, custom views, POS, WorkManager jobs.
- **Haiku subagents:** bounded mechanical work — XML layouts from a described wireframe, string/color/dimen resources, model classes and mappers, unit-test cases from given tables.
- Each task prompt includes: the spec section, files it may touch, and an acceptance check. Parallel tasks get disjoint files.

---

## 11. Decisions

### 11.1 Resolved
| # | Decision |
|---|---|
| D1 | Backend: **Firebase Spark plan** — Authentication + Cloud Firestore (asia-southeast1, Singapore) |
| D2 | Sign-in: Google only |
| D3 | Roles: Owner + Buyer only |
| D4/D5 | All prices and fees editable; container sizes can be added. Seed values in §3.2 |
| D6 | English only |
| D7 | Application ID `com.h2ok.prannsss.app` |
| D10 | Notifications: in-app only for v1 (no push). Superseded in Stage 8d: push through a free Cloudflare Worker, plus Brevo emails |
| D11 | Payments: simulated GCash/Maya pay sheet, labelled DEMO |
| D12 | No email (no Brevo) |

### 11.2 Still open
| # | Question | Default if no answer |
|---|---|---|
| D8 | Keep `DECLINED` status (owner rejects with a reason)? | Keep |
| D9 | Keep `READY_FOR_PICKUP` for pickup orders? | Keep |

---

## 12. Setup prerequisites
| Item | Who | Status |
|---|---|---|
| Cloud environment "H2OK" with Google Maven + Gradle hosts | Done | ✅ |
| Android SDK installed in the environment | Done | ✅ (setup script saved after Stage 0 builds) |
| Firebase project "H2OK" on Spark | You | Pending |
| Android app `com.h2ok.prannsss.app` registered, debug SHA-1 added, `google-services.json` downloaded **after** enabling Google sign-in | You | Pending |
| Google sign-in provider enabled | You | Pending |
| Firestore database (Standard edition, asia-southeast1, production mode) | You | Pending |
| Owner's Google email added to `owners` collection | You (Stage 1, I'll guide) | Pending |
| Station details (name, phone, hours, slots) or placeholders | You | Pending |

Debug signing SHA-1 (from `keystore/debug.keystore`): `A7:BF:D3:2D:51:AA:9F:52:89:7B:47:ED:22:1B:86:22:8D:02:12:3A`

---

## 13. Acceptance criteria (v1)
1. A new user taps *Continue with Google*, completes onboarding, and lands on Buyer Home. The owner's Google account lands on the Owner Dashboard.
2. A buyer orders 3 × 5-gal delivery in ≤ 3 steps and sees ₱120.
3. With the owner's app open, the order appears at the top of New without refreshing; the owner accepts it, and the buyer's open app updates and shows an in-app notification within seconds.
4. Each status change appears on the buyer's timeline with a time, and in their notification inbox.
5. Walk-in: 2 refills + 1 cap, cash ₱100 → change ₱35; receipt shared as an image. Works in airplane mode and syncs later.
6. Demo GCash payment produces a `GC-DEMO-…` reference and marks the order paid; reports flag it as demo.
7. A credit sale over the customer's limit is blocked, even if attempted directly against Firestore (Security Rules test).
8. Lending a gallon adds ₱150 deposit and +1 gallons held; returning reverses both.
9. Owner adds a new "8 L jug" size with a price; it appears in the buyer's order screen and POS. Old receipts keep old prices.
10. Caps dropping below the reorder level show the banner and a notification.
11. A Mon/Thu schedule creates its order the day before (once, even if both phones run the job) and the buyer gets a local reminder the evening before, with the app closed.
12. Monthly CSV export opens in Google Sheets with sales by product, by payment method, expenses and net.
13. Every screen works in light and dark, at 200% font scale, and with TalkBack.
