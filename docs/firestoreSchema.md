# Firestore schema (Stages 1 and 2)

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
| type | string | `in` or `adjust` now; `sale`, `void_reversal` open in Stage 3 |
| qtyMilli | int | signed, never 0; `in` is above 0 |
| cost | int | centavos, optional, `in` only |
| reason | string | required for `adjust`: `damaged`, `lost`, `count_correction`, `other`; absent otherwise |
| note | string | optional, at most 200 chars |
| at | timestamp | when it happened |

History query: `itemId ==` + `orderBy at desc` needs the composite index in `firebase/firestore.indexes.json`.

## station/catalogSeed
Marker created once with the seed batch. `seededAt` is a server timestamp. The seed is a transaction (check marker, then write), so it is idempotent. Create only, never updated or deleted.

Seed ids: sizes `round5`, `slim5`, `jug4`, `jug10`; types `purified`, `mineral`, `alkaline`; prices `round5_purified` ... `jug10_purified` (8); add-ons `newContainer5`, `cap`; items `water_purified`, `water_mineral`, `water_alkaline`, `caps`, `seals`, `containers5`, `filters`.
