# Firestore schema (Stage 1)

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
