# Firestore schema (Stages 1 to 8d)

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
| notificationPrefs | map | Stage 8d, see below; optional, absent means every switch is on |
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
| slots | list | Stage 4 delivery windows, daily, station local time: `[{start, end}]`, both `"HH:mm"` strings (same format as `hours`), `start < end`, at most 12. A document without `slots` (written before Stage 4) reads as `DeliverySlot.defaults()`; an explicit `[]` means no slots. The owner app sorts them and refuses overlaps before saving (`SlotRules.normalize`); the rules check the shape only |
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
`nextOrderNumber` (int) is the number the next sale takes. A transaction reads it, uses it, and writes it plus one. If the document is missing, the first transaction creates it already at 2 (it took number 1). Rules: create at 1 or 2; update only to exactly old + 1; never deleted. From Stage 4 a buyer's order transaction also writes `lastOrderId` (string, the id of the order it just created) and any signed-in user may read the document; see "Buyer orders" below.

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

---
# Stage 4: buyer ordering

Rules v4. Same conventions as Stage 3 (enums upper-case for `status`, `paymentStatus`, `paymentMethod`; lower-case for `channel`, `fulfilment`, line `kind`; money in integer centavos).

## Buyer orders: orders/{id} with `channel == "app"`
Auto id. A buyer creates it **online** in one transaction (`FirestoreOrderRepository.placeOrder`): read `station/counters` (missing counts as 1), write the order with `number == WR-nnnn` of that value and `numberPending: false`, write `station/counters` with `nextOrderNumber = n + 1` and `lastOrderId = <this order's id>`. The callback fires after the server commits. No stock, customer balance or ledger is touched at order time (utang is charged when the owner completes the order, Stage 5).

Fields beyond Stage 3's (walk-in documents never get them; absent fields read as 0 / null):

| Field | Type | Notes |
|---|---|---|
| buyerUid, customerId | string | both equal the buyer's uid (`customers/{uid}`) |
| customerName | string | snapshot, optional |
| fulfilment | string | `pickup`, `delivery` or `fetch_refill` |
| deliveryFee, fetchFee | int | `containers * station deliveryFee` only for `delivery`, `containers * station fetchFee` only for `fetch_refill`, else 0; containers = sum of `qty` of `refill` lines |
| deposit, borrowedGallons | int | `deposit == borrowedGallons * station deposit`, `borrowedGallons <= containers` |
| total | int | `subtotal + deliveryFee + fetchFee + deposit`, above 0 |
| address | map | `{line, barangay, city, landmark}`; required for delivery and fetch_refill, absent for pickup |
| slotStart, slotEnd | timestamp | required for delivery and fetch_refill (optional for pickup, both or neither); `slotStart < slotEnd`, `slotStart` after the server time at create |
| status | string | `PENDING` at create; `CANCELLED` after the buyer cancels |
| statusHistory | list | one `{status: PENDING, at}` at create; a `{CANCELLED, at}` entry is appended on cancel |
| paymentMethod / paymentStatus | string | `CASH` or `UTANG` with `UNPAID`; `GCASH` or `MAYA` with `PROCESSING` and `isDemoPayment: true` (Stage 6: held until the owner completes the order; before Stage 6 these were created `PAID`, and such documents stay valid) |
| paymentRef | string | `GC-DEMO-XXXX` for GCash, `MY-DEMO-XXXX` for Maya (4 to 12 upper-case letters or digits); absent otherwise |
| stockUsed | map | `{}` (or absent) at create |
| cancelledAt | timestamp | only after a cancel |

Utang at create needs `customers/{uid}.creditEnabled == true` and `balance + total <= creditLimit` (a `get` of the buyer's own customer record).

Buyer cancel (`cancelOrder`): the buyer's own order, `PENDING -> CANCELLED`; only `status`, `cancelledAt`, `statusHistory` and (Stage 6) `paymentStatus` change and the history gains exactly one `CANCELLED` entry (earlier entries unchanged). Online it runs as a transaction that reads the server copy first, so an order the owner already handled returns a clear `INVALID_INPUT` error; offline it is queued as a local write (the rules still refuse it on upload if the order was accepted meanwhile).

Reads: an owner reads everything; a buyer reads only orders whose `buyerUid` is theirs, so list queries must filter `buyerUid == uid`. Query used by `observeMyOrders`: `buyerUid == uid`, `orderBy createdAt desc`; composite index `orders(buyerUid ASC, createdAt DESC)` is in `firebase/firestore.indexes.json` (deploy it with the rules).

## station/counters (Stage 4 additions)
`lastOrderId` (string, optional) names the app order created in the same commit as the last buyer-made counter bump. Any signed-in user may `get` the document (a buyer's transaction must read it). A non-owner may create or update it only together with creating their own app order in the same commit: `nextOrderNumber` goes up by exactly 1, the order named by `lastOrderId` does not exist before and exists after, belongs to the buyer (`channel == app`, `buyerUid == auth.uid`), carries `number == WR-` + the old value (zero-padded to 4 digits), and passes the fee / deposit / total check above. Conversely an app order can be created only if the same commit moves the counter so that `lastOrderId` names it. The owner may still bump the counter by 1 for walk-ins but may not change `lastOrderId`.

## What the rules cannot enforce
- **Line prices and names against the catalog**: rules check shape, `qty >= 1`, `unitPrice >= 0` and the sums, not that `unitPrice` is today's catalog price (that would need a `get` per line and exceed the 1000-expression budget). The app prices from the catalog; the owner sees the lines before accepting (Stage 5).
- **Line `kind`**: a buyer could label a refill line `addon` to lower the container count (and so the delivery fee); the line's `refId` and name still show it to the owner.
- **`createdAt` / `statusHistory[].at`** are client times (only their type is checked).
- **Slot against station hours / slot list / lead time / 6-day range**: only "in the future and `start < end`" is checked; `SlotRules` enforces the rest in the app.
- **Address ownership**: the address in the order is a copy; it is not compared with `users/{uid}/addresses`.
- **Duplicate orders**: nothing limits how many orders a buyer places.
- Line objects may carry extra keys (the app writes five).

---
# Stage 5: order handling

Rules v5. The owner moves buyers' app orders along spec section 5; the buyer sees every change in an in-app inbox. Names live in `FirestorePaths`; mappers are `OrderMapper`, `ContainerEntryMapper` and `BuyerNotificationMapper`.

## orders/{id}: owner changes on app orders
New optional fields: `declineReason` (`OUT_OF_STOCK`, `NO_RIDER`, `OUTSIDE_AREA`, `STATION_CLOSED`, `OTHER`), `declineNote` (string, at most 200, written only when not empty) and `riderNote` (string, 1 to 120 chars, removed when cleared). Each owner update may change only the fields of its action (the rules compare with `diff().affectedKeys()`):

| Action | From -> to | Fields that may change | Extra checks |
|---|---|---|---|
| Accept, prepare, out / ready | `PENDING -> ACCEPTED -> PREPARING -> OUT_FOR_DELIVERY` (delivery, fetch_refill) or `READY_FOR_PICKUP` (pickup) | `status`, `statusHistory`, and `riderNote` only when going `OUT_FOR_DELIVERY` | PREPARING is never skipped; pickup never goes out for delivery |
| Decline | `PENDING -> DECLINED` | `status`, `statusHistory`, `declineReason`, `declineNote` | reason in the list; `OTHER` needs a note |
| Rider note | no status change | `riderNote` only (no history entry) | delivery / fetch_refill in `ACCEPTED`, `PREPARING` or `OUT_FOR_DELIVERY` |
| Complete | `OUT_FOR_DELIVERY` (or `READY_FOR_PICKUP` for pickup) `-> COMPLETED` | `status`, `statusHistory`, `paymentStatus`, `paymentMethod`, `cashReceived`, `change`, `stockUsed` | never UNPAID: a demo e-wallet order stays `PAID`; cash gives `PAID` + method `CASH` (`cashReceived - change == total` when given); utang gives `ON_CREDIT` + `UTANG`, the customer's balance after the commit equals the balance before + `total`, credit on and within the limit |
| Void | `COMPLETED -> VOIDED` | `status`, `statusHistory`, `voidReason`, `voidNote`, `voidedAt` | as for walk-ins (utang takes its total off the balance in the same commit); now also for app orders |

Every status change appends **exactly one** `{status, at}` entry equal to the new status and leaves earlier entries untouched. Buyer cancel is unchanged.

## What one action writes (one transaction, same commit)
`FirestoreOrderRepository` delegates to `OwnerOrderActions`. Each of advance, decline, complete and void is a Firestore **transaction** that re-reads the order and refuses a stale status with `INVALID_INPUT`, so it needs the network (offline gives a `NETWORK` error and writes nothing; see "Offline behaviour" below). The commit holds:

- **Advance / decline:** the order fields above and `users/{buyerUid}/notifications/{auto id}`.
- **Complete:** the order fields; one `stockMovements` `sale` per item and `inventory.onHandMilli` decrements; for utang a `creditLedger` `charge` and `customers.balance += total`; for borrowed gallons a `containerLedger` `lend` and `customers.gallonsHeld += borrowedGallons`; `customers.totalSpent += total`, `orderCount += 1`; the notification. The deposit is already inside `total`.
- **Void:** the order fields; `void_reversal` movements and inventory increments; utang `adjust` and `balance -= total`; `containerLedger` `return` and `gallonsHeld -= borrowedGallons`; `totalSpent -= total`, `orderCount -= 1`; the notification.
- **Rider note:** the `riderNote` field only, no notification. Online a transaction; offline a plain queued write.

Owner queue query (`observeQueue`): `channel == "app"`, `createdAt >= now - 8 days`, `orderBy createdAt desc`. It uses the existing composite index `orders(channel ASC, createdAt DESC)`; no new index.

## users/{uid}/notifications/{id}
Auto id. The buyer's in-app inbox (spec section 7).

| Field | Type | Notes |
|---|---|---|
| title | string | 1 to 100 chars |
| body | string | at most 500 chars |
| orderId | string | the order this is about |
| read | bool | `false` at create |
| createdAt | timestamp | |

Rules: the **owner** may create one only in the same commit that changes the **status** of the order named by `orderId`, and only if that order's `buyerUid` is this `uid` (`existsAfter` / `getAfter` / `get` of the order). The **buyer** reads their own (`isSelf(uid)`) and may update only `read` from `false` to `true`. Nobody deletes. Queries: `orderBy createdAt desc limit 100`, and `read == false` (single-field indexes, automatic).

## containerLedger/{id}
Owner only, create only (read by the owner).

| Field | Type | Notes |
|---|---|---|
| customerId | string | |
| type | string | `lend` or `return` |
| qty | int | above 0 |
| deposit | int | centavos, 0 or more (optional) |
| orderId | string | the order that lent / took back the gallons (optional) |
| at | timestamp | |

`customers.gallonsHeld` (written with `FieldValue.increment`) may never be negative: the owner's customer-update rule requires `gallonsHeld is int && >= 0` when it is present.

## Offline behaviour (Stage 5)
Advance, decline, complete and void are **online only**: they are transactions that must read the server copy, because a queued write could be applied later on an order the buyer cancelled or another phone already completed (a double stock deduction or a second utang charge). Offline they fail at once with a `NETWORK` error ("You need an internet connection to ..."). The rider note and the buyer's mark-as-read are harmless single-field writes and are queued offline through `LocalWriteAck`. Counter sales and their voids keep their Stage 3 offline batches.

## What the rules cannot enforce (Stage 5)
- **Notification content and count**: the rules check that the same commit changes that buyer's order status, not that the title or body match the new status, nor that there is only one notification per change.
- **A complete or void writing its side effects**: the order update is checked (payment, utang balance and limit), but the rules do not prove that the stock movements, inventory decrements, `containerLedger` entries or `totalSpent` / `orderCount` were written alongside. The app writes them in the same transaction.
- **`stockUsed`** is only checked to be a map.
- **Void of an app order** does not require the container `return` entry (it does require the utang balance reversal), and the void history entry is not checked for the earlier entries being unchanged (as for walk-in voids).
- A void that would take `gallonsHeld` below 0 (the customer already gave gallons back in a later stage) is refused by the `gallonsHeld >= 0` rule, so the owner must record the return first.

---
# Stage 6: schedules

Rules v6. A buyer sets up a repeating delivery or Fetch & Refill once; the phones turn each occurrence into a real order the day before (spec 4.5, 9.3, 9.4). Mappers: `ScheduleMapper`, `OrderMapper`, `BuyerNotificationMapper`; writers: `FirestoreScheduleRepository`, `ScheduledOrderWriter`.

## schedules/{id}
Auto id. A buyer creates, edits and deletes only their own (`buyerUid == customerId == auth.uid`); the owner reads all (the job also runs on the owner's phone) and never writes. A schedule stores no money: every order is priced from the catalog when it is created.

| Field | Type | Notes |
|---|---|---|
| buyerUid, customerId | string | both the buyer's uid |
| customerName | string | snapshot, optional, at most 100 |
| items | list | 1 to 6 of `{kind: 'refill'\|'addon', refId, qty (int >= 1)}`, **in the order of the order lines** (refills first, then add-ons). `refId` is the price id `sizeId_waterTypeId` for a refill (same as `refillPrices/{id}`), the add-on id otherwise. The rules compare it with a created order line by line |
| waterTypeId | string | water type of every refill item; absent when there are only add-ons. The mapper reads the size id back as `refId` without the `_waterTypeId` ending |
| fulfilment | string | `delivery` or `fetch_refill` (never pickup) |
| address | map | `{line, barangay, city, landmark}`, the same four keys as an order's address (`landmark` always present, may be `""`) so the rules can compare the two maps |
| slot | map | `{start, end}`, both `"HH:mm"` (station local), `start < end` |
| daysOfWeek | list of int | **ISO weekday numbers**, 1 = Monday .. 7 = Sunday, 1 to 7 entries, stored ascending (numbers, not names, so the rules can test the weekday of an order) |
| intervalWeeks | int | 1 or 2 (every other week, counted from `startDate`) |
| startDate | string | `"yyyy-MM-dd"` |
| paymentMethod | string | `CASH`, `UTANG`, `GCASH`, `MAYA` |
| active | bool | the on/off switch (pause) |
| skipDate | string or null | `"yyyy-MM-dd"`, the one delivery to leave out ("Skip next"); always written, null when none |
| createdAt, updatedAt | timestamp | `createdAt` is set once; the rules refuse changing it on update |

Queries: `observeMySchedules` = `buyerUid == uid`, `orderBy createdAt desc`, uses the new composite index `schedules(buyerUid ASC, createdAt DESC)` (in `firebase/firestore.indexes.json`, deploy it with the rules). `observeAllActive` = `active == true` (owner), no index, unordered. A buyer list must filter on `buyerUid`.

Writes: `save` (a set; new id and `createdAt`/`updatedAt` set by the repository), `setActive` and `setSkipDate` (field updates plus `updatedAt`), `delete`. They move no money, so offline they are queued through `LocalWriteAck`; the rules judge them on upload.

## orders/sched_{scheduleId}_{yyyyMMdd}
A normal order with `channel == "schedule"` and `scheduleId`, created with its `WR-` number in one **transaction** (`ScheduledOrderWriter`, online only, `NETWORK` error offline): read the order id, if it exists (any status, even cancelled) stop and report "not created"; else read `station/counters`, write the order (`numberPending: false`), write the counter plus one with `lastOrderId`, and write the buyer's "booked" note in the same commit. Fields are those of an app order (Stage 4) plus `scheduleId`; `borrowedGallons` is 0 and `deposit` 0. A UTANG schedule makes a UTANG order, or a CASH order when the limit no longer fits (decision D2).

Create rule (buyer for their own, **or the owner**), all of: the schedule exists, `active == true`, same `buyerUid` and `customerId`; `fulfilment` and `address` equal the schedule's; `lines` equal `schedule.items` line by line (`kind`, `refId`, `qty`; whole non-negative `unitPrice`); `paymentMethod` equals the schedule's (or CASH for a UTANG schedule); the id is `sched_` + `scheduleId` + `_` + the **station-local date of `slotStart` as yyyyMMdd**; the window equals the schedule's `slot` on that date (`slotStart` at `slot.start`, `slotEnd = slotStart + (end - start)`, so the same day) and `slotStart > request.time`; that date is **today or tomorrow** in Philippine time, falls on one of `daysOfWeek`, is on or after `startDate` and is not `skipDate`; payment CASH/UTANG `UNPAID` (utang within the limit of `customers/{buyerUid}`), or GCASH/MAYA `PROCESSING` with a `GC-DEMO-` / `MY-DEMO-` reference; status `PENDING`, one history entry; and the same commit moves `station/counters` (+1, `lastOrderId` = this id, number = the old value) with fees and total checked by the counters rule as for app orders.

How "today or tomorrow" is computed: Philippine time is UTC+8 all year (no daylight saving), so the station's day number is `floor((request.time.toMillis() + 8h) / 1 day)`, compared with the same number for `slotStart`; the difference must be 0 or 1. No tolerance is needed because the check uses the server clock and exact day arithmetic, but a window that has already started is refused (`slotStart > request.time`), as the planner never creates one (decision D5). The weekday is `((dayNumber + 3) % 7) + 1` (the epoch day was a Thursday).

A one-off buyer order (`channel == "app"`) can no longer use an id starting with `sched_`, so nobody can squat a schedule's order id. Creating an id that exists is an update to Firestore, and no update rule accepts it, so a duplicate is refused by the rules as well as by the transaction.

## Held demo e-wallet payments (decision D1, one-off and scheduled orders)
`GCASH`/`MAYA` orders are created `paymentStatus: PROCESSING` (never `PAID`) with `isDemoPayment: true` and a demo reference; `PROCESSING` and `REFUNDED` exist only for these. The held payment ends in one of two ways, each by an update the rules allow and nothing else:

| Event | Order change | Payment change |
|---|---|---|
| Buyer cancels (PENDING) | as Stage 4 | `PROCESSING -> REFUNDED` (required for a held order; any other order keeps its `paymentStatus`) |
| Owner declines (PENDING) | as Stage 5 | `PROCESSING -> REFUNDED` (same rule) |
| Owner completes | as Stage 5 | `PROCESSING -> PAID` (an older order that is already `PAID` stays `PAID`) |

`OrderMapper.cancelFields` / `declineFields` write `paymentStatus` only when it became `REFUNDED`; `completeFields` always writes it. Scheduled orders follow all Stage 5 owner actions (steps, decline, rider note, complete, void) and the buyer cancel, exactly like app orders (the rules now accept `channel in ['app', 'schedule']`). The owner queue query `whereIn(channel, [app, schedule])` uses the existing index `orders(channel ASC, createdAt DESC)`.

## users/{uid}/notifications (Stage 6 additions)
- **Booked note** (id auto, `orderId` = the scheduled order's id): the buyer or the owner may create it only in the commit that creates that order (`!exists` before, `existsAfter`, `buyerUid == uid`, `channel == schedule`). Same shape as before (title 1 to 100, body at most 500).
- **Skipped note** (id `skip_{scheduleId}_{yyyyMMdd}`, `orderId` absent or null): the buyer or the owner may create it with no order change. Keys `title`, `body`, `read`, `createdAt` (`orderId` optional); `title` 1 to 200, `body` at most 200, `read == false`. `recordSkip` is a transaction that reads the note and writes it only if absent, so the job running on two phones, or every hour, leaves one note; a second create is an update the rules refuse (only `read` false to true by the buyer is allowed). Online only (`NETWORK` offline; the next run retries).

## What the rules cannot enforce (Stage 6)
- **Skip notes**: any buyer may write a `skip_*` note into **their own** inbox, and the owner into anyone's, with any text (at most 200) and without a matching schedule or a really skipped date: there is no order change to tie it to. The worst case is a self-inflicted or an owner-made inbox line. The id is not checked against the schedule.
- **Recurrence parity**: `intervalWeeks == 2` (every other week from `startDate`) is not checked, only the weekday, the start date and `skipDate`. A phone could create an order on the off week; the planner never does.
- **Item lines**: a created order's lines must repeat the schedule's items one by one, but two lines could repeat the same `refId` as long as the count matches (rules cannot search a list), and `unitPrice` is not compared with the catalog (as in Stage 4). A buyer can only do this to their own orders; the owner sees the lines before accepting.
- **Pricing and "the catalog now"**: the order's fees and total are checked against the station settings by the counters rule, not the line prices.
- **Owner as creator**: the owner may create a scheduled order for any buyer whose active schedule matches; it carries that buyer's uid, so it cannot be redirected.
- **Order limits**: nothing limits how many schedules a buyer keeps, and `createdAt` / `statusHistory[].at` stay client times.
- **Phone clock**: `slotStart > request.time` and the today-or-tomorrow test use the server clock, so a phone with a wrong clock may be refused once near midnight (the job retries on its next run).
- **Customer and utang**: utang is checked at creation against `customers/{buyerUid}` (as Stage 4); the balance itself is charged only when the owner completes the order.
- **Expression budget**: the order-create rule is close to Firestore's 1000-expression limit for a 6-line order created by the owner; a new check there needs another to be simplified or moved to the counters rule.

---

# Stage 7: customers and credit

Rules v7. Customers are app buyers (`customers/{uid}`) and walk-ins the owner adds (auto id, no `uid`). A customer with utang, gallons or deposit is never deleted.

## customers/{id} (Stage 7 fields)
| Field | Type | Notes |
|---|---|---|
| name | string | 1 to 60 chars when the owner creates or renames it (older buyer-made names up to 100 stay valid) |
| mobile | string | optional; `+639` and nine digits (`^\+639[0-9]{9}$`), checked on every create and every change of the value; older stored values that do not match stay untouched until edited |
| address, landmark | string | at most 500 / 200 chars (the app keeps them at most 120) |
| creditEnabled, creditLimit | bool, int | the owner edits both; turning credit off keeps the balance |
| balance | int | centavos owed. Changes **only** with a matching `creditLedger` entry (below) |
| gallonsHeld | int | station gallons the customer holds, 0 or more |
| depositHeld | int | deposit centavos held for those gallons, 0 or more; absent counts as 0 |
| totalSpent, orderCount | int | as Stage 3 |
| owingSince | timestamp | optional: when the balance last went from 0 to above 0; deleted when it reaches 0 |
| utangClosedAt | timestamp | optional: the owner closed the utang. Allowed only while `balance == 0`; a charge reopens it by deleting the field (the rules refuse a balance above 0 with the field still set) |
| uid | string | app buyers only; equals the document id and never changes. A missing `uid` means a walk-in |
| linkedInto | string | a walk-in linked into an app buyer: the buyer's id. Set once, never changed; only on a record without `uid`, with `balance`, `gallonsHeld` and `depositHeld` all 0 after the commit, and the buyer's record gains exactly what the walk-in gave up in the same commit |
| lastLedgerId | string | id of the `creditLedger` entry that explains the last balance change |
| lastContainerId | string | id of the `containerLedger` entry that explains the last gallons / deposit change |
| createdAt | timestamp | |

### How the rules tie a change to its ledger entry
Firestore rules cannot search, so the customer **names** its entry:
- **Balance:** if `balance` differs, `lastLedgerId` must change to the id of a `creditLedger` document that did **not** exist before (`!exists`) and exists after the commit (`getAfter`), for this customer, with `amount == newBalance - oldBalance`. The entry checks the other way (`getAfter(customer).lastLedgerId == its id` and the balance moved by its amount), so an entry never exists without its change. If `balance` is unchanged, `lastLedgerId` cannot change.
- **Gallons and deposit:** if `gallonsHeld` or `depositHeld` differ, `lastContainerId` must name a new `containerLedger` entry of this customer; a `lend` adds its `qty` and `deposit`, a `return` takes them off. `gallonsHeld >= 0` and `depositHeld >= 0` refuse returning more than held.
- **By type:** a `charge` needs `creditEnabled` and `balance <= creditLimit` after the commit (criterion 7, as before); a `payment` cannot take the balance below 0; an `adjust` cannot either unless it has an `orderId` (a void after payments).
- At most one credit entry and one container entry per customer per commit. The app writes every action that way (`CustomerFields`).

## creditLedger/{id} (Stage 7)
Create only, never edited or deleted. Read by the owner, and by a buyer only when `customerId == auth.uid`.

| Field | Type | Notes |
|---|---|---|
| customerId | string | |
| type | string | `charge` (amount above 0), `payment` (below 0), `adjust` (not 0) |
| amount | int | signed change to the balance |
| orderId | string | the sale or order (a charge, or the adjust of a void) |
| paymentMethod | string | payments only: `cash`, `gcash`, `maya`; absent for a gallon refund taken off the utang |
| paymentRef | string | demo reference (`GC-DEMO-...`, `MY-DEMO-...`), only with `gcash` / `maya`, at most 40 chars |
| adjustReason | string | owner adjusts: `correction`, `forgiven`, `returned_item`, `other` |
| note | string | at most 200 chars; required for `adjust`, and a real note for `other` |
| at | timestamp | |

An `adjust` needs a note and one of: an `adjustReason`; an `orderId` (a void); or the fixed note `Moved from walk-in record` (linking). (This field pair was `method` / `ref` in the Stage 3 rules; the app never wrote them.)

## containerLedger/{id} (Stage 7)
As Stage 5 (`customerId`, `type` `lend` / `return`, `qty`, `deposit`, `orderId`, `at`), plus: it is now also written outside orders (lend or return from a profile, linking), always together with the customer's gallons change (see above), and a buyer reads their own entries (`customerId == auth.uid`).

## orders/{id}: a counter sale that lends gallons
A walk-in order may carry `borrowedGallons` (int, at least 1) and `deposit` (int, 0 or more) together, with a `customerId`; `total == subtotal + deposit`. The customer's new `lastContainerId` must name a `lend` entry whose `orderId` is this order and whose `qty` / `deposit` equal the two fields, so the deposit is on the books.

## Writes: online or offline
| Action | Strategy |
|---|---|
| Add customer, edit details and credit settings | `LocalWriteAck`, works offline (no money moves) |
| Counter sale (with utang and/or borrowed gallons) and its void | one batch, works offline as in Stage 3; `owingSince` comes from the locally cached customer (left unset when it is not cached) |
| Complete / void an app or scheduled order | Stage 5 transaction, online only; it also reads the customer for `owingSince` / `utangClosedAt` and writes `depositHeld` |
| Record payment, adjust, lend, return gallons, close utang, link | **online only** transaction: reads the customer from the server, re-checks the change (a payment not above the balance, a return not above what is held, a close only at 0, a link only when neither record is linked and nothing changed), then writes the entries and increments together. Offline they fail at once with `NETWORK`: a queued payment could be refused later by the rules and silently vanish from the books |

## Indexes added
`creditLedger(customerId ASC, at DESC)`, `containerLedger(customerId ASC, at DESC)`, `orders(customerId ASC, createdAt DESC)`. The profile's orders are `customerId in [own id, linked walk-in ids]`, newest first, limit 50; the linked ids come from `customers where linkedInto == id`.

## What the rules cannot enforce (Stage 7)
- **Demo payment references** are shape-checked only; nothing proves one is unique.
- **Adjust reasons:** the owner could write an `adjust` with the fixed link note and no reason; it still needs a matching balance change. Every adjustment is in the ledger.
- **Who may be linked:** the rules tie the two halves of a link (the buyer gains exactly what the walk-in gave up) but do not check that name and mobile match (`LinkMatcher` does in the app).
- **Charges outside orders:** a `charge` entry is tied to the balance and the limit but not to an order document in the same commit.
- **Borrowed gallons per container** (`borrowedGallons <= containers`) is not checked for counter sales (the app does).
- **Voiding a sale after its gallons were returned** is refused (gallons would go below 0) and then needs a manual adjustment.

# Stage 8: dashboard and reports

Reports are computed on the phone from the period's orders, expenses, stock-ins and utang payments. Rules are **v8**.

## orders/{id}: `completedAt`
| Field | Type | Notes |
|---|---|---|
| completedAt | timestamp | when the sale was completed (a walk-in: the sale time). Optional in the rules so older app versions still work; reports use it to find the day a sale happened |

- **Written** by every path to COMPLETED: a counter sale (`OrderMapper.toMap`, set by `SaleBuilder`) and the owner completing an app or scheduled order (`OrderMapper.completeFields`, from `Order.completed`). It is only allowed in that same write (create as COMPLETED, or the update that moves the order to COMPLETED).
- **Voided** sales keep it (a void changes only its five void fields).
- **Backfill:** `OrderRepository.backfillCompletedAt` (owner only, once per app start from `OwnerShellViewModel`, after the pending order numbers). For COMPLETED and then VOIDED it compares two server counts (all orders of that status against those with `completedAt > epoch`); only when they differ are the orders of that status read once, and each one that `CompletedAtBackfill.needsBackfill` says needs it gets `completedAt = CompletedAtBackfill.backfillFor` (the COMPLETED history entry, else `createdAt` for a walk-in), in batches of at most 400. The rule lets the owner do this once per order (an order already COMPLETED or VOIDED without `completedAt`) and change nothing else. Online only.
- **Nobody changes it afterwards:** a void, a number assignment and every other rule leave it out of the keys they may change, and the backfill and completion rules need it to be absent beforehand.

## expenses/{id} (owner only)
Exactly these six keys (`note` is always written, `null` when empty).

| Field | Type | Notes |
|---|---|---|
| date | string | `yyyy-MM-dd` (Manila) |
| category | string | enum name: `ELECTRICITY`, `WATER_SOURCE`, `RENT`, `SALARIES`, `FUEL_DELIVERY`, `REPAIRS_MAINTENANCE`, `SUPPLIES`, `OTHER`. `STOCK_PURCHASES` is computed from stock-ins and is refused |
| amount | long | centavos, `1 .. 99999999999` |
| note | string or null | at most 200 characters |
| createdAt, updatedAt | timestamp | an edit leaves `createdAt` as it was (the rule checks it) |

`FirestoreExpenseRepository`: a range query on `date` (text compares like dates; no composite index), sorted newest date then newest saved on the phone. A create is a `set`; an edit is an `update` of every field except `createdAt` (fails with NOT_FOUND online when the expense was deleted). Writes are acknowledged by `LocalWriteAck` (queued when offline).

## maintenance/{id} (owner only)
Exactly these seven keys (`lastDone` and `note` are always written, `null` when empty).

| Field | Type | Notes |
|---|---|---|
| name | string | 1 to 60 characters |
| intervalDays | long | whole days, `1 .. 365` |
| lastDone | string or null | `yyyy-MM-dd` |
| nextDue | string | `yyyy-MM-dd` |
| note | string or null | at most 200 characters |
| createdAt, updatedAt | timestamp | an edit leaves `createdAt` as it was |

`FirestoreMaintenanceRepository`: listens ordered by `nextDue` (single field, no composite index; ties by name on the phone). `markDone` reads the stored task in a transaction when online and applies `NextDue.markDone`; offline it applies it to the task it was given and queues the update. `seedPresetsIfEmpty` (online only: it checks the server, not the cache) writes the three starting tasks in one batch with the **fixed ids** `preset_filter`, `preset_sanitation` and `preset_uv`, so two phones seeding together write the same documents.

## Report queries (all owner only)
| Query | Used by |
|---|---|
| `orders` where `status == "COMPLETED"` and `completedAt >= start` and `< end`, order by `completedAt desc` | `observeCompletedBetween` |
| `orders` where `voidedAt >= start` and `< end`, order by `voidedAt desc` (only voided orders have the field) | `observeVoidedBetween` |
| `stockMovements` where `type == "in"` and `at` in the range, order by `at desc` | `observeStockInsBetween` |
| `creditLedger` where `type == "payment"` and `at` in the range, order by `at desc` | `observeCreditPaymentsBetween` |
| `expenses` where `date >= startDate` and `<= endDate` (inclusive end day) | `observeExpenses` |
| `maintenance` order by `nextDue` | `observeTasks` |
| `orders` where `status == X` (count), same plus `completedAt > epoch` (count), then `status == X` (read) | `backfillCompletedAt` |

## Indexes added
`orders(status ASC, completedAt DESC)` (completed orders by day), `orders(status ASC, completedAt ASC)` (the backfill count, whose range filter sorts ascending), `stockMovements(type ASC, at DESC)`, `creditLedger(type ASC, at DESC)`. The other queries filter or order on one field and use the automatic single-field indexes.

## Rules v8 summary
- `expenses`, `maintenance`: read, create, update and delete for the owner only; shape checks as in the tables above.
- `orders`: `completedAt` is allowed (a timestamp) in a walk-in create and in the owner's completion of an app or scheduled order, and in the owner-only backfill (`validCompletedAtBackfill`: order already COMPLETED or VOIDED, no `completedAt` yet, only that key changes). Buyers and anonymous users can never write it.
- `utangApplied` now reads the customer after the write once (`let`) instead of four times, to leave room in the 1000-expression budget of a counter sale with six lines.
- Every earlier rule behaves as before.

## What the rules cannot enforce (Stage 8)
- `completedAt` is not tied to the status history entry; the owner could store a different time. The backfill and the app write the history time.
- `completedAt` is optional so apps from before Stage 8 keep working; an order completed by such an app is found by the next backfill.
- An expense `OTHER` without a note is refused by the app (`ExpenseDraftValidator`), not by the rules.
- Dates are checked by pattern (month 01 to 12, day 01 to 31), not for the real calendar.

# Stage 8d: push notifications and email

A free Cloudflare Worker (`cloud/pushWorker`) reads new order events and sends Firebase push messages and Brevo emails. It uses a service account, which bypasses the Security Rules; the app never reads what the worker writes. Rules are **v9**.

## orders/{id}: `eventAt`

| Field | Type | Notes |
|---|---|---|
| eventAt | timestamp | the server time of the order's latest event: creation, and every change of `status` or `paymentStatus` (accept, prepare, out for delivery, ready, decline, complete, buyer cancel, void). Always `FieldValue.serverTimestamp()` |

- The worker queries `orders where eventAt > cursor order by eventAt asc limit 100` (a single-field range, so the automatic index is enough). Orders from before Stage 8d have no `eventAt` and are never notified.
- Written by `OrderMapper.toMap` (counter sale, `placeOrder`, scheduled order) and by `advanceFields`, `declineFields`, `completeFields`, `cancelFields` and `voidFields` (owner actions, buyer cancel, void). **Not** written by a pending-number assignment (`numberFields`), a rider-note change (`riderNoteFields`) or the `completedAt` backfill: those are not events.
- Domain: `Order.getEventAt()` (nullable `Instant`). It is null on an order just built in the app and while a local write waits for the server time.

## users/{uid}/devices/{deviceId}

One document per app install. `deviceId` is a random UUID kept in SharedPreferences (`DeviceIdProvider`), not the push token.

| Field | Type | Notes |
|---|---|---|
| token | string | Firebase Cloud Messaging registration token, 1 to 4096 characters |
| platform | string | always `"android"` |
| role | string | `"owner"` or `"buyer"`; must equal the user's real role (`users/{uid}.role`, or the owners list while the profile does not exist yet) |
| appVersion | string | the app version name, at most 64 characters |
| updatedAt | timestamp | server time of the last write |

Exactly these five keys. Only the user can read, create, update and delete their own devices. Written by `DeviceRepository.register`, deleted by `unregister` (before sign-out).

## users/{uid}.notificationPrefs

A mirror of the in-app switches (`NotificationSettings`), written by `NotificationPrefsMirror` whenever a switch changes and after sign-in. Absent means everything is on.

| Field | Type | Notes |
|---|---|---|
| master | bool | the master switch |
| types | map of bool | exactly `NEW_ORDERS`, `LOW_STOCK`, `MAINTENANCE`, `ORDER_UPDATES`, `DELIVERY_REMINDERS` |
| email | map of bool | exactly `ON_THE_WAY`, `DELIVERED` |

The user may set or update this key on their own document (the rest of the `users` rules still apply: the role cannot change, the email must match the token).

## system/pushCursor

`{ eventAt: timestamp, orderId: string, updatedAt: timestamp }`, the worker's progress marker. The rules deny every client read and write on `system/*`.

## Rules v9 summary
- `orders`: `eventAt` must equal `request.time` on every create (counter sale, app order, scheduled order) and on every update that changes `status` or `paymentStatus`; on any other update it may not change. Implemented as `eventOk` on the whole `allow update`, and `coreKeys` (the changed keys without `eventAt`) in the per-action functions, so each of those keeps its exact key list. `validScheduledOrder` reads `statusHistory[0]` once (`let`) to stay inside the 1000-expression budget with the extra check.
- `users/{uid}/devices/{deviceId}`: own only, exact keys, `platform == "android"`, `role` equal to the real role, `updatedAt == request.time`, token 1 to 4096 characters.
- `users`: `notificationPrefs` is an optional key with the exact shape above (`validPrefs`).
- `system/{doc}`: read and write denied.
- Every earlier rule behaves as before.

## What the rules cannot enforce (Stage 8d)
- `eventAt` only proves the write time; it does not prove the status really changed in a way that deserves a push (the owner could stamp it without a meaningful step; the status rules still limit what a step can be).
- The `role` of a device is checked against the profile, but nothing stops one phone from holding a registration under an old account until it signs out (the app deletes it before sign-out; a failed delete leaves a stale token the push service drops when it stops working).
- `notificationPrefs` are preferences the worker trusts; a user can only change their own.
