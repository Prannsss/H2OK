# Firestore schema (Stages 1 to 3)

Names live in `data/firebase/FirestorePaths.java`. Money is integer centavos (Java `long`). Times are `"HH:mm"` strings. `Timestamp` fields are written with `FieldValue.serverTimestamp()` (except where noted).

## owners/{lowercased email}
Created by hand in the console. App reads only its own entry (to decide role).

| Field | Type |
|---|---|
| name | string |

## users/{uid}
Created at first sign-in by `FirebaseAuthRepository`.

| Field | Type | Notes |
|---|---|---|
| role | string | `"buyer"` or `"owner"`, set once on create |
| fullName | string | from Google displayName, may be `""` |
| mobile | string | e164 `+639XXXXXXXXX`; absent until onboarding |
| email | string | lowercased, equals the verified token email |
| onboardingComplete | bool | `true` for owner on create; buyer sets true at onboarding |
| privacyConsentAt | timestamp | absent until onboarding (serverTimestamp) |
| createdAt, updatedAt | timestamp | server timestamps |

## users/{uid}/addresses/{id}
| Field | Type |
|---|---|
| line, barangay, city | string, non-empty |
| landmark | string, may be `""` |
| isDefault | bool, exactly one true when any exist |
| createdAt | timestamp (set on create only; used to pick the oldest on delete) |

## customers/{uid}
Created in the same batch as buyer onboarding. Exactly these keys:

| Field | Type | Value at create |
|---|---|---|
| uid | string | uid |
| name | string | full name |
| mobile | string | e164 |
| address | string | `Address.singleLine()` |
| landmark | string | |
| creditEnabled | bool | false |
| creditLimit | long | `station/settings.defaultCreditLimit`, or 50000 if the doc is missing |
| balance, gallonsHeld, totalSpent, orderCount | long | 0 |
| createdAt | timestamp | |

`updateFullName` / `updateMobile` mirror to `name` / `mobile`.

## station/settings
| Field | Type | Notes |
|---|---|---|
| name | string | |
| phone | string | e164 |
| hours | map | keys `MONDAY`..`SUNDAY`, each `{open: bool, start, end, breakStart, breakEnd}`; the last four are absent when closed / no break |
| openOverride | string | `"NONE"` or `"CLOSED_TODAY"` |
| overrideDate | string or null | `"yyyy-MM-dd"` |
| slots | list | `[{start, end}]` |
| deliveryFee, fetchFee, deposit, defaultCreditLimit | long | centavos |
| reminderTime | string | `"HH:mm"` |

Seed (`StationSettings.defaults()`): H2OK, +639953952134, Mon-Fri 08:00-17:00 break 12:00-13:00, Sat/Sun closed, slots 08-10/10-12/13-15/15-17, fees 1000, deposit 15000, credit limit 50000, reminder 19:00.

---

# Stage 2: catalog, prices and stock

Quantities are integer milli-units (`litersMilli`, `onHandMilli`, `reorderLevelMilli`, `qtyMilli`): 18.9 L is `18900`, 1 piece is `1000`. Money is integer centavos. Enums are lowercase strings. Timestamps are Firestore `Timestamp`. A `recipe` is a map `{itemId: milli}`; a missing recipe means "uses nothing". Items are disabled (`active: false`), never deleted.

Read access: catalog collections and `station/catalogSeed` by any signed-in user; `inventory` and `stockMovements` by the owner only. Writes are owner only everywhere here.

## containerSizes/{id}
| Field | Type | Notes |
|---|---|---|
| name | string | 1 to 40 chars |
| shortName | string | 1 to 40 chars (defaults to name when missing) |
| litersMilli | int | above 0 |
| icon | string | icon key, may be `""` |
| sortOrder | int | lower first |
| active | bool | |

## waterTypes/{id}
| Field | Type |
|---|---|
| name | string, 1 to 40 chars |
| sortOrder | int |
| active | bool |

## refillPrices/{sizeId_waterTypeId}
Document id must equal `sizeId + '_' + waterTypeId` (enforced by the rules). "Not offered" is `active: false`, or no document.

| Field | Type | Notes |
|---|---|---|
| sizeId, waterTypeId | string | |
| price | int | centavos, 0 or more |
| active | bool | |
| recipe | map | optional; stock one refill uses |

## addonProducts/{id}
| Field | Type |
|---|---|
| name | string, 1 to 40 chars |
| price | int, centavos, 0 or more |
| active | bool |
| sortOrder | int |
| recipe | map, optional |

## inventory/{id}
| Field | Type | Notes |
|---|---|---|
| name | string | 1 to 40 chars |
| unit | string | `liters` or `pieces` |
| onHandMilli | int | only changed by `FieldValue.increment` in the same batch as a movement; absent counts as 0 |
| reorderLevelMilli | int | 0 or more; Low when on hand is below it |
| lastStockInAt | timestamp | set by a stock-in movement |

## stockMovements/{id}
Created only (never updated or deleted). Written in one batch with the item's `onHandMilli` increment.

| Field | Type | Notes |
|---|---|---|
| itemId | string | |
| type | string | `in`, `adjust`, `sale` or `void_reversal` |
| qtyMilli | int | signed, never 0; `in` and `void_reversal` are above 0, `sale` is below 0 |
| cost | int | centavos, optional, `in` only |
| reason | string | required for `adjust`: `damaged`, `lost`, `count_correction`, `other`; absent for every other type |
| note | string | optional, at most 200 chars |
| at | timestamp | when it happened |

History query: `itemId ==` + `orderBy at desc` needs the composite index in `firebase/firestore.indexes.json`.

## station/catalogSeed
Marker created once with the seed batch. `seededAt` is a server timestamp. The seed is a transaction (check marker, then write), so it is idempotent. Create only, never updated or deleted.

Seed ids: sizes `round5`, `slim5`, `jug4`, `jug10`; types `purified`, `mineral`, `alkaline`; prices `round5_purified` ... `jug10_purified` (8); add-ons `newContainer5`, `cap`; items `water_purified`, `water_mineral`, `water_alkaline`, `caps`, `seals`, `containers5`, `filters`.

---

# Stage 3: counter sales

Enums on orders: `status`, `paymentStatus`, `paymentMethod` and `voidReason` are stored as upper-case names (`COMPLETED`, `ON_CREDIT`, `GCASH`, `WRONG_ITEM`); `channel`, `fulfilment`, line `kind` and ledger `type` are lower-case. Money is integer centavos. A sale and a void are each **one batched write**. Rules v3 are in `firebase/firestore.rules`.

## orders/{id}
Auto id. Owner only in this stage (buyers read orders carrying their own `buyerUid` from Stage 4). Walk-in sales are created directly as `COMPLETED`.

| Field | Type | Notes |
|---|---|---|
| number | string | `WR-0042` (counter) or `OFF-4F7K2Q` (offline, pending) |
| numberPending | bool | true exactly while `number` starts with `OFF-` |
| channel / fulfilment | string | `walk_in` / `pickup` for counter sales |
| status | string | `COMPLETED`, later `VOIDED` |
| paymentStatus | string | `PAID` or `ON_CREDIT` |
| paymentMethod | string | `CASH`, `GCASH`, `MAYA`, `UTANG` (`UTANG` if and only if `ON_CREDIT`) |
| paymentRef | string | demo reference such as `GC-DEMO-4F7K2Q`; present exactly when `isDemoPayment` |
| isDemoPayment | bool | true for GCash and Maya |
| cashReceived, change | int | cash only, written together; `cashReceived - change == total` |
| lines | list | 1 to 6 of `{kind: 'refill'\|'addon', refId, name, qty (int >= 1), unitPrice (int >= 0)}`; name and price are snapshots |
| subtotal, total | int | `subtotal == sum(qty * unitPrice)`, `total == subtotal` (no fees at the counter) |
| customerId, customerName | string | optional; required for utang |
| stockUsed | map | `{itemId: milli}` exactly what the sale deducted; a void reverses this |
| statusHistory | list | `[{status, at}]`; one `COMPLETED` entry at create, a `VOIDED` entry added by a void |
| createdAt | timestamp | client time of the sale |
| voidReason, voidNote, voidedAt | string, string, timestamp | only after a void; `voidNote` is `""` unless given, required for `OTHER` |

Updates allowed (owner): COMPLETED to VOIDED (changes only `status`, `voidReason`, `voidNote`, `voidedAt`, `statusHistory`; an `ON_CREDIT` order must also lower the customer's balance by its total in the same batch), or replace a pending number (`number` to `WR-nnnn`, `numberPending` to false). Orders are never deleted.

Queries (indexes in `firebase/firestore.indexes.json`): today's sales = `channel == walk_in`, `createdAt` in `[start of day, start of next day)`, `orderBy createdAt desc`; pending numbers = `numberPending == true`, `orderBy createdAt asc`.

## station/counters
`nextOrderNumber` (int) is the number the next sale takes. A transaction reads it, uses it, and writes it plus one. If the document is missing, the first transaction creates it already at 2 (it took number 1). Rules: create at 1 or 2; update only to exactly old + 1; owner only; never deleted.

## customers/{id} (owner additions)
The owner adds customers at the counter with the same shape as buyer-made ones: `name`, `mobile` (e164, optional), `address` `""`, `landmark` `""`, `creditEnabled`, `creditLimit`, `balance` 0, `gallonsHeld` 0, `totalSpent` 0, `orderCount` 0, `createdAt`. A sale with a customer adds the total to `totalSpent` and 1 to `orderCount` (void takes them back); utang adds the total to `balance`. Rules: any owner write that **raises** `balance` needs `creditEnabled == true` and `balance <= creditLimit`; `totalSpent` and `orderCount` never go below 0.

## creditLedger/{id}
Owner only, create only. `balance += amount` for every entry.

| Field | Type | Notes |
|---|---|---|
| customerId | string | |
| type | string | `charge` (amount above 0), `payment` (below 0), `adjust` (not 0, `note` required) |
| amount | int | signed change to the customer's balance |
| orderId | string | the sale this belongs to (optional) |
| note | string | optional, at most 200 chars |
| at | timestamp | |

A `charge` is accepted only if, after the batch, the customer has `creditEnabled == true` and `balance <= creditLimit` (`getAfter`). An utang order must also raise the balance by exactly its total in the same batch, so the limit cannot be skipped by leaving the balance write out.

## Offline behaviour
Writes use the Firestore offline cache. A sale made offline is saved at once with an `OFF-` number and `numberPending: true`; `FirestoreOrderRepository.assignPendingNumbers` gives it a real `WR-` number (one transaction per order, oldest first) when the owner's app is online, started by `OwnerShellViewModel` on shell start and whenever connectivity returns. Counter transactions never skip or repeat a number; the only way to leave a gap is the app being killed while a slow number transaction finishes.
