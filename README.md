# H2OK

H2OK is an Android app for **one neighborhood water refilling station** and the households and small offices that buy from it. It replaces text-message ordering, the handwritten notebook, remembered *utang* (credit), and untracked containers and stock.

One app serves both sides. After Google sign-in it opens the **Buyer** app or the **Owner** app, depending on the account.

## What it does

### For buyers
- **Order water:** choose container sizes and water types, then delivery, pickup or Fetch & Refill (*sundo-hatid*: the station picks up your containers and brings them back full).
- **Track orders:** follow each order from New to Accepted, Preparing, Out for delivery and Delivered, with a live progress bar.
- **Recurring schedules:** set up regular deliveries; the order is created automatically the day before.
- **Notifications:** push notifications, an order tracker in the notification panel, and emails when the water is on the way and when it's delivered.
- **Profile:** saved addresses, utang balance, and settings for theme, vibration and notifications.

### For the station owner
- **Order queue:** every app and scheduled order in one list. Accept, prepare, send out, complete, decline or void.
- **Counter sales (POS):** walk-in sales with cash, GCash or Maya (online payments are simulated), receipts, and today's sales.
- **Customers and utang:** a customer list with credit limits, payments and a ledger, plus a deposit ledger for the station's containers.
- **Inventory:** stock levels, stock-in and stock-out, reorder levels and low-stock alerts.
- **Catalog and prices:** container sizes, water types, refill prices, add-ons, delivery and Fetch & Refill fees, all editable.
- **Dashboard and reports:** today's sales, an hourly chart, daily, weekly and monthly reports, and CSV export.
- **Expenses and maintenance:** an expense log and maintenance tasks with due-date reminders.
- **Alerts:** a bell with new orders, cancellations, low stock and maintenance due. While the station is open, a **"Station is live"** notification shows open orders and alerts each new one instantly.

### Everywhere
- Material 3 Expressive design, with light and dark mode and smooth, spring-based motion.
- Works at 200% font size, with large touch targets.
- Works offline: changes sync when the phone is back online.
- English only. Amounts are shown in pesos (₱1,250.00).

## How it's built

| Part | What |
|---|---|
| Android app | Java 17, Android Views with XML and ViewBinding, Material Components 1.14 (Material 3 Expressive), Hilt, MVVM. Min SDK 26, target SDK 37. |
| Backend | Firebase on the free Spark plan: Authentication (Google sign-in), Cloud Firestore and Cloud Messaging. Security Rules guard every write. |
| Push and email | A free Cloudflare Worker (`cloud/pushWorker`, at `h2ok.prannsss.dev`) checks for order changes every minute. It sends push notifications through Firebase Cloud Messaging and emails through Brevo. |
| Background jobs | WorkManager on the phones: scheduled orders, delivery reminders, low-stock and maintenance checks. |

Everything runs on free tiers.

## Repository layout

| Path | Contents |
|---|---|
| `app/` | The Android app and its unit and screenshot tests |
| `firebase/` | Firestore Security Rules, indexes and their tests |
| `cloud/pushWorker/` | The Cloudflare Worker for push notifications and email, with its setup guide |
| `docs/SPEC.md` | The product and technical specification |
| `docs/firestoreSchema.md` | The Firestore data model |
| `docs/plans/` | The plan for each build stage |

## Building

Requirements: JDK 17 and the Android SDK.

1. Add your own `app/google-services.json` from the Firebase console, for an Android app with the ID `com.h2ok.prannsss.app`. It is not in the repository.
2. Point `local.properties` at your Android SDK (`sdk.dir=...`).
3. Build and test:

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Screen previews from the screenshot tests are written to `app/build/outputs/previews/`.

Firestore rules tests (Node.js and the Firebase emulator):

```bash
cd firebase && npm ci && npm test
```

Worker tests:

```bash
cd cloud/pushWorker && npm ci && npm test
```

## Deployment

On merge to `main`, GitHub Actions deploys:
- the Firestore rules and indexes;
- the push Worker. See `cloud/pushWorker/README.md` for its one-time setup.

## License

Apache License 2.0. See `LICENSE` and `docs/THIRD_PARTY_NOTICES.md`.
