# Stage 1 — Accounts and profiles (plan for review)

**Branch:** `feat/accounts`  ·  **Spec:** §1.2, §4.1, §6.10, §9 of `docs/SPEC.md`
**Goal:** a person installs H2OK, signs in with Google, and lands in the right part of the app. Buyers finish a short onboarding and manage their profile and addresses. The owner lands in the station side and can edit the station's details and hours.

---

## 1. What you will be able to do at the end

| Who | Flow |
|---|---|
| New buyer | Splash → **Continue with Google** → onboarding (mobile number, address, privacy consent) → Buyer Home |
| Returning buyer | Splash → straight to Buyer Home (stays signed in) |
| Owner (`vfrancelaurence@gmail.com`) | Splash → **Continue with Google** → Owner Dashboard (no buyer onboarding) |
| Buyer | Profile tab: see/edit name and mobile (locked until **Edit**), add/edit/delete/set-default addresses, sign out, delete account |
| Owner | More → **Station details**: name, phone, opening hours per weekday with lunch break, "Closed today" override, sign out |

Home, Orders, Schedules, Counter, Customers and Dashboard tabs exist but show a friendly "Coming soon" card. They are built in Stages 2–8.

---

## 2. Screens

1. **Splash** (Stage 0 splash) → **AuthGate** decides where to go: signed out → Sign-in; signed in but onboarding not done → Onboarding; buyer → Buyer shell; owner → Owner shell.
2. **Sign-in**: mascot, "Water, ordered from your phone", one big **Continue with Google** button. Handles: cancelled, no internet, no Google account on the phone, sign-in failed (with a retry).
3. **Onboarding (buyers, first time only)**, 2 steps with the Stage 0 stepper header:
   - *About you*: name (pre-filled from Google, editable), mobile number (PH format, e.g. `0917 123 4567`, saved as `+639171234567`).
   - *Your address*: address line, barangay, city, landmark (e.g. "blue gate by the sari-sari store").
   - Privacy notice + consent checkbox (Philippine Data Privacy Act; see §8, D3).
4. **Buyer shell**: bottom navigation Home · Orders · Schedules · Profile.
5. **Profile (buyer)**: avatar initial ("M"), name and mobile as Locked-until-Edit fields, email (read-only, from Google), address list (default marked) with add / edit / delete / set default in a bottom sheet, Sign out, Delete account.
6. **Owner shell**: bottom navigation Dashboard · Counter · Orders · Customers · More.
7. **Station details (owner)**: station name, phone (Locked-until-Edit), weekly hours editor (each weekday: open/closed toggle, opening and closing time, optional break), "Closed today" switch, Sign out.

---

## 3. Data (Cloud Firestore)

| Path | Contents | Who writes |
|---|---|---|
| `owners/{email}` | `{ name }` — the owner allowlist | **You, once, in the Firebase console** |
| `users/{uid}` | role (`buyer`/`owner`), fullName, mobile, email, onboardingComplete, privacyConsentAt, createdAt, updatedAt | The user (role can only be set once; `owner` only if listed in `owners`) |
| `users/{uid}/addresses/{id}` | line, barangay, city, landmark, isDefault | The user |
| `customers/{uid}` | name, mobile, address, landmark, creditEnabled=false, creditLimit, balance=0, gallonsHeld=0 (used from Stage 7) | Created at buyer onboarding |
| `station/settings` | name, phone, hours, openOverride, slots, fees, deposit, credit limit, reminder time | Seeded with defaults on the owner's first sign-in; owner edits |

**Seed values for `station/settings`:** name *H2OK*, phone *+63 995 395 2134*, Mon–Fri 08:00–17:00 with a 12:00–13:00 break, Sat–Sun closed, delivery slots 08–10 / 10–12 / 13–15 / 15–17, delivery fee ₱10, Fetch & Refill fee ₱10, deposit ₱150, default credit limit ₱500, reminder 19:00. All editable by the owner (slots, fees and credit in later stages).

---

## 4. Security rules v1 (`firebase/firestore.rules`)

- A user can read and write only their own `users/{uid}` document and addresses.
- `role` can be set only on create and never changed; `owner` is allowed only when `owners/{their verified email}` exists.
- A user can read only their own `owners/{email}` entry (to learn if they are the owner); nobody can write `owners` from the app.
- Everyone signed in can read `station/settings`; only the owner can write it.
- A buyer can create and read only their own `customers/{uid}`; balance and credit fields can't be set by buyers.
- Everything else is denied until later stages open it.

---

## 5. How it's built (Java, OOP, MVVM)

```
domain/       Role (enum), UserProfile, Address, StationSettings, WeeklyHours, DayHours,
              PhoneNumber (PH validation + formatting), StationStatus (open/closed at a time)
              → immutable value classes, pure Java, unit tested
data/repo/    AuthRepository, UserRepository, AddressRepository, StationRepository   (interfaces)
data/firebase FirebaseAuthRepository, FirestoreUserRepository, …  (implementations + mappers)
              FirebaseModule (Hilt): FirebaseAuth, FirebaseFirestore (offline cache on)
ui/auth/      AuthGateActivity, SignInFragment + SignInViewModel, OnboardingFragment + ViewModel
ui/buyer/     BuyerActivity (nav graph), ProfileFragment + ProfileViewModel, AddressSheet
ui/owner/     OwnerActivity (nav graph), StationSettingsFragment + ViewModel, HoursEditorView
ui/common/    ComingSoonFragment, UiState<T> (Loading / Success / Error)
```

- **Google sign-in:** AndroidX Credential Manager + Google ID library → Google ID token → Firebase Auth. The Web client ID comes from `google-services.json` (already in place, git-ignored).
- **Screens only render state;** ViewModels hold logic and talk to repository *interfaces* injected by Hilt. Tests swap in fakes.
- New dependencies: Firebase BoM (Auth, Firestore), `androidx.credentials`, `googleid`, AndroidX Navigation, `core-testing`.

---

## 6. Work split (subagents)

| # | Task | Model | Depends on |
|---|---|---|---|
| 1 | Domain models + `PhoneNumber`, `WeeklyHours`, `StationStatus` + unit tests | Haiku | — |
| 2 | Firebase wiring: Gradle, Hilt module, repository interfaces + Firestore implementations, mappers, `firestore.rules` | Sonnet | 1 |
| 3 | Sign-in, AuthGate routing, onboarding (screens + ViewModels + tests) | Sonnet | 2 |
| 4 | Buyer shell + Profile + address sheet | Sonnet | 2 |
| 5 | Owner shell + Station details + hours editor | Sonnet | 2 |
| 6 | Strings, layouts polish, "Coming soon" screens | Haiku | 3–5 |
| — | Review every diff, integrate, build, tests, lint, previews, APK, merge | Me | all |

Tasks 3, 4 and 5 run in parallel on separate files.

---

## 7. How it's checked

- **Unit tests:** phone number rules (`0917…`, `+63917…`, `917…` accepted; landlines and short numbers rejected), opening hours (open at 09:00 Tue, closed 12:30 lunch, closed Sunday, "Closed today" override), every ViewModel with fake repositories (sign-in success / cancel / offline, onboarding validation, address default switching, role routing).
- **Security rules tests** against the Firebase Emulator (see D1).
- **Previews** (light + dark, phone size, rendered by Android): Sign-in, Onboarding steps 1–2, Profile, Address sheet, Station details, Owner and Buyer shells. Sent to you before merge.
- **Debug APK** sent to you to install on your phone. Real Google sign-in can only be tested on a real device; this container has no emulator.
- Build, all tests and lint (0 errors) must pass before merging to `main`.

**Acceptance criteria**
1. A new Google account completes onboarding and lands on Buyer Home; closing and reopening the app skips sign-in.
2. Your owner account lands on the Owner shell and never sees buyer onboarding.
3. A buyer cannot make themselves owner, even by editing requests (rules test).
4. Mobile numbers are validated and stored as `+63…`; shown as `0917 123 4567`.
5. Address add/edit/delete works; exactly one default at all times.
6. Owner changes hours (e.g. Saturday 08:00–12:00) and the Open/Closed state updates.
7. Sign out returns to Sign-in. Delete account removes the user's data and Google sign-in link.
8. Works offline for reading profile/settings already loaded; shows a clear message when an action needs internet.

---

## 8. Decisions for you

| # | Question | My recommendation |
|---|---|---|
| D1 | Security-rules tests run on the Firebase Emulator and are written in **JavaScript** (Google's official rules-testing library has no Java version). App code stays 100% Java. | **Yes** — rules are the only server-side protection on the Spark plan, so they need real tests. Alternative: no automated rules tests. |
| D2 | **Delete account** in Profile. | **Yes** — Google Play requires in-app account deletion for any app that lets users create accounts. |
| D3 | Privacy notice + consent checkbox at onboarding (we store name, mobile and address). | **Yes** — expected under the Philippine Data Privacy Act; I'll write a short plain-language notice for you to review. |
| D4 | Show the buyer's Google profile photo, or the initial avatar ("M") from the deck? | **Initial avatar** — matches the deck, no image library needed yet. |
| D5 | Saturday/Sunday hours default. | **Closed** (you said Mon–Fri). Owner can open them later. |

---

## 9. What I need from you

**Before I start:** approve this plan (and D1–D5).

**When the code is ready (I'll walk you through it):**
1. Firebase console → **Databases & Storage › Firestore** → **Start collection** `owners` → document ID `vfrancelaurence@gmail.com` → field `name` = your name → Save.
2. Firestore › **Rules** → paste the contents of `firebase/firestore.rules` → **Publish**. (Until then the database stays locked in production mode, so the app can't read or write.)
3. Install the debug APK on your phone (allow "Install unknown apps" for your file manager or browser) and test sign-in with your owner account and with a second Google account as a buyer.
