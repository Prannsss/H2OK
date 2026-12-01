# Stage 7: Customers and credit (plan for review)

**Branch:** `feat/customersCredit`. **Spec:** §6.4, §6.5, §6.6, §9.3 and §13 (criteria 7 and 8) of `docs/SPEC.md`.
**Goal:** the owner keeps one list of customers (app buyers and walk-ins), sees what each one owes and how many station gallons they hold, records utang payments and adjustments, and lends or takes back gallons with their deposit. Every balance change has a ledger entry, so the numbers can always be explained.

---

## 1. What you will be able to do at the end

| Who | Flow |
|---|---|
| Owner | **Customers tab** (replaces "coming soon"): search by name or mobile; each row shows utang owed with a `Near` / `Limit` chip, gallons held, and an "App" tag for buyers with an account |
| Owner | **Add a customer** without an app account (name, mobile, address, landmark), e.g. a walk-in who buys on utang |
| Owner | **Customer profile:** customer since, mobile with Call / Text, address and landmark, stats (orders, utang ₱, gallons held, total spent), recent orders, Edit |
| Owner | **Credit settings per customer:** utang on/off and their limit; a **default limit** for new customers in Settings (₱500) |
| Owner | **Utang ledger:** total owed and how many customers owe; per customer: balance, owing since, a progress bar against the limit, chips at 80 % (`Near`) and 100 % (`Limit`) |
| Owner | **Record payment** (partial or full, cash or GCash / Maya demo) and **Adjust** (with a reason), each with a confirmation; a per-customer ledger history |
| Owner | **Gallons:** **Lend** (charges the ₱150 deposit per gallon) and **Return** (refunds it) from the profile, and a **Borrow gallons** option on Counter sales for a chosen customer |
| Buyer | **Profile** shows their utang (₱ of limit) and gallons held, with their own payment history (read-only) |

---

## 2. Screens

1. **Customers tab:** search field, filter chips (All · Owes utang · Holds gallons · App buyers), list, **+ Add customer**. Top card: **Total utang ₱… from n customers** → Utang ledger.
2. **Customer profile:** header, stats row, actions (Call, Text, Edit), sections: **Utang** (balance, limit, progress, Record payment, Adjust, history), **Gallons** (held, deposit paid, Lend, Return, history), **Recent orders** (walk-in and app; tap → receipt or order detail).
3. **Add / Edit customer** sheet (locked-until-Edit fields for existing ones).
4. **Utang ledger:** sorted by largest balance; chips; tap → profile.
5. **Record payment**, **Adjust**, **Lend gallons**, **Return gallons** sheets, each ending in a confirmation.
6. **Settings › Credit:** default limit for new customers.
7. **Buyer Profile:** "Utang ₱120 of ₱500" and "Gallons held 2", tap → their history.
8. **Same person?** card on a matching walk-in and app buyer, with **Link** (confirmed).
9. **Close utang** on a customer whose utang is ₱0.

---

## 3. Data (Cloud Firestore, §9.3)

| Path | What this stage writes |
|---|---|
| `customers/{id}` | name (Title Case), mobile (`+639…`), address, landmark, creditEnabled, creditLimit, balance, owingSince, utangClosedAt, gallonsHeld, depositHeld, totalSpent, orderCount, uid? (for app buyers), linkedInto? (walk-in linked to a buyer), createdAt |
| `creditLedger/{id}` | `payment` (method, ref for demo), `adjust` (reason, note); charges already come from sales and completed orders |
| `containerLedger/{id}` | `lend` / `return` with qty and deposit, outside orders too |
| `station/settings.defaultCreditLimit` | editable |
| `orders` (walk-in) | Counter sales may carry borrowed gallons + deposit for a chosen customer |

- **One batched write per action:** the ledger entry and the customer's running totals (`FieldValue.increment`) together.
- **Owing since:** the date the balance last went from ₱0 to above ₱0, kept on the customer so the ledger doesn't need to be re-read.

---

## 4. Security Rules v7

- **Customers:** the owner creates walk-in customers and edits name, mobile, address, landmark and credit settings. A buyer still can't change their own credit, balance or gallons.
- **Balance changes:** `balance` may change only in the same commit as a matching `creditLedger` entry (`getAfter`), whose amount equals the change. A payment can't take the balance below ₱0.
- **Gallons:** `gallonsHeld` and `depositHeld` change only with a matching `containerLedger` entry; `gallonsHeld` never goes below 0.
- **Credit limit** (criterion 7, unchanged): an utang charge is refused when credit is off or the balance after it would pass the limit.
- **Buyer reads:** a buyer can read their own customer record, their own `creditLedger` and `containerLedger` entries, and nothing of anyone else's.
- **Close utang:** allowed only when `balance == 0`. **Link:** owner only; the walk-in's balance, deposit and gallons move with matching ledger entries on both records in one commit.
- **Mobile numbers:** stored values must look like `+639` followed by 9 digits.
- Tests for each rule, including "payment larger than the balance refused", "balance changed without a ledger entry refused", "return more gallons than held refused", "buyer reading another customer's ledger refused".

---

## 5. How it's built

```
domain/customer/  CustomerProfile (stats), CreditStatus (OK / Near ≥ 80 % / Limit 100 %),
                  PaymentBuilder, AdjustmentBuilder (reason), ContainerBuilder (lend / return,
                  deposit math), CustomerSearch (exists), OwingSince
data/repo/        CustomerRepository += update, recordPayment, adjust, lend, returnGallons,
                  observeLedger(customerId), observeContainerLedger(customerId),
                  observeCustomerOrders(customerId); SettingsRepository default limit
data/firebase/    batched writes, rules v7 + emulator tests
ui/owner/customers/  CustomersFragment, CustomerProfileFragment, UtangLedgerFragment, sheets
ui/owner/counter/    "Borrow gallons" option in the payment sheet (with a customer)
ui/buyer/            utang and gallons on Profile, their history screen
```

---

## 6. Work split (subagents)

| # | Task | Model | Depends on |
|---|---|---|---|
| 1 | Domain (credit status, payment / adjust / lend / return builders, owing-since, close utang, link match, deposit math, counter borrow), text normalization, Title Case, PH mobile parsing, amount format; shared input components (mobile field, amount field); repository interfaces + fakes, tests | Sonnet | — |
| 2 | Firestore writes and reads, rules v7 + emulator tests | Sonnet | 1 |
| 3 | Owner Customers tab, profile, utang ledger, sheets, default limit | Sonnet | 1 |
| 4 | Counter borrow-gallons option; buyer Profile utang and gallons with history | Sonnet | 1 |
| 5 | Apply the mobile field, amount field and text normalization to every existing screen | Sonnet | 1 |
| 6 | Strings, previews, polish | Haiku | 2, 3, 4, 5 |
| — | Review, integrate, test audit, build, tests, lint, previews, APK, pull request | Me | all |

---

## 7. How it's checked

- **Unit tests:** credit chips at 79 / 80 / 100 %; payment partial / full / over the balance refused; adjust needs a reason; lend adds ₱150 per gallon and +gallons; return refunds and −gallons, more than held refused; owing-since set and cleared; counter sale with borrowed gallons; every ViewModel with fakes.
- **Rules tests:** listed in §4.
- **Previews (light + dark):** Customers tab, profile (owes and holds gallons), utang ledger with Near and Limit, record payment, adjust, lend, return, buyer Profile with utang.

**Acceptance criteria (spec §13)**
1. A credit sale over the customer's limit is blocked, even when written directly to Firestore (criterion 7, re-tested).
2. Lending a gallon adds the ₱150 deposit and +1 gallons held; returning reverses both (criterion 8).
3. Recording a ₱100 payment on a ₱300 balance leaves ₱200, with both entries in the ledger.
4. The owner can add a walk-in customer, turn utang on with a limit, and sell to them on utang at the Counter.

---

## 8. Decisions for you

| # | Question | My recommendation |
|---|---|---|
| D1 | A payment larger than what's owed: | **Blocked.** The sheet offers "Pay ₱300 (full)" as the most. |
| D2 | Refund when gallons are returned: | **Your choice at return:** cash back (default) or take it off their utang. |
| D3 | Where can gallons be lent? | **From the customer profile and as a "Borrow gallons" option on Counter sales** (app and scheduled orders already handle it). |
| D4 | A walk-in customer who later installs the app: | **You link them.** When an app buyer's mobile number **and** name (compared in Title Case, e.g. "Maria Dela Cruz") match a walk-in customer, both profiles show **"Same person?"** with a **Link** button. Linking moves the walk-in's utang, deposit and gallons to the buyer's record through ledger entries ("Moved from walk-in record"), shows the walk-in's past orders in the buyer's history, and hides the walk-in record. Nothing links without your tap. |
| D5 | Turning utang off for someone who still owes: | **Allowed.** Their balance stays and can be paid; new utang is blocked. |
| D6 | Buyers see their own utang and gallons: | **Yes, read-only** on Profile, with their payment history. |
| D7 | Adjust reasons: | Correction · Forgiven · Returned item · Other (note required); always confirmed, in red when it lowers what's owed. |
| D8 | Deleting: | **Customers are never deleted** (orders and ledgers point to them). An utang can be **closed only when it is fully paid** (₱0): closing removes the customer from the Utang ledger list and keeps their history; a new utang charge reopens it. Enforced by the rules too. |
| D9 | Names and text clean-up: | **Spacing is normalized in every text field people type** (names, addresses, barangay, city, landmarks, notes, reasons): spaces at the start and end are removed, runs of spaces become one, and line breaks in single-line fields become a space. **Names are also saved in Title Case** ("  maria   dela  cruz " → "Maria Dela Cruz"). Applies to onboarding, profiles, addresses, walk-in customers, the Counter's quick add, and every note or reason field. |
| D10 | Philippine mobile numbers: | **One shared field everywhere a mobile is typed**, with a fixed **+63** prefix you can't erase and room for exactly 10 digits starting with 9. **Spaces are added as you type**, so it reads `+63 912 345 6789`; pasting `0912…`, `63912…` or `+63912…` is cleaned up; saved as `+639123456789` and shown with the same spacing everywhere. |
| D11 | Amounts: | **Every peso amount is shown as `₱000,000,000.00`**: comma groups and always two decimals (`₱30.00`, `₱1,250.00`). **Amount fields format as you type** (commas added, at most two decimals, up to ₱999,999,999.99). |

---

## 9. What I need from you
- **Approved 2026-12-01:** D1–D3 and D5–D7 as recommended; D4, D8, D9, D10 and D11 as you asked.
- **Rules:** deploy automatically when Stage 7 is merged.
