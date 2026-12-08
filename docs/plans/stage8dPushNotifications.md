# Stage 8d: Notifications when the app is closed, and email (plan for review)

**Branch:** `feat/pushNotifications` (after Stage 8c is merged).
**Spec:** §6.7 (inbox), §7 (alerts), §9.4 (jobs without a server). The spec currently says "no FCM, no server"; this stage changes that with a free outside service. §9.4 and §254 will be updated.

**Goal:**
- The owner hears about a new order within seconds while the shop is open, and within about a minute otherwise, even with the app closed.
- The buyer sees their delivery progress in the notification panel and gets an email when their water is on the way.
- All of it free.

---

## 1. What you will see

| Who | What |
|---|---|
| **Owner** | **"Station is live"** ongoing notification while the station is open (like a music player): "2 new orders · 1 out for delivery", with **Open** and **Stop for today**. New orders pop up instantly as heads-up notifications. It can be swiped away or stopped, and it ends at closing time. |
| **Owner** | **Push notifications** when the app is closed or "live" is off: new order, order cancelled by the buyer. They arrive within about 1 minute. |
| **Buyer** | **Order tracker notification** while an order is active: "Out for delivery · WR-0142", with a progress bar for Accepted, Preparing, Out for delivery and Delivered. It updates in place, can be dismissed, and goes away after delivery. |
| **Buyer** | **Push notifications** for accepted, out for delivery, delivered, declined, and a scheduled order booked or skipped. |
| **Buyer** | **Email (Brevo)**: "Your water is on the way" (with the delivery illustration) when the order goes out for delivery, and a short receipt email when it's delivered. |
| **Both** | **Settings › Notifications** gets an **Email** section with one switch per email type. The existing per-type switches also stop push notifications, not only local ones. |

---

## 2. How it works (free, no Firebase paid plan)

```
Phone (owner)  ── Firestore listener inside a foreground service ──► instant local alert (while "live")
Phone (any)    ── saves its push token to users/{uid}/devices/{token}
Cloudflare Worker (free)  every minute:
    reads new/changed orders from Firestore (REST, service account)
    sends Firebase push (FCM HTTP v1) to the right phones
    sends Brevo email for "out for delivery" / "delivered"
    remembers how far it got (cursor), so nothing is sent twice
```

- **Free limits:**
  - Cloudflare Workers: 100,000 requests a day; we use about 1,500.
  - Firebase push: free.
  - Firestore: one small read a minute when nothing changed, about 1,500 reads a day of the free 50,000.
  - Brevo free plan: 300 emails a day.
- **Secrets stay in Cloudflare** (encrypted Worker secrets). They are never in the app, the repository or this chat:
  - the Brevo API key;
  - a Firebase service-account key (allowed to read orders and send push).
- **The Worker's code lives in the repository** (`cloud/pushWorker/`) with tests. It deploys from GitHub Actions like the Firestore rules, using a Cloudflare deploy token stored in GitHub secrets.
- **The email image** is the `onboarding_track` illustration, served by the Worker as a PNG.

---

## 3. Data and rules

| Path | What |
|---|---|
| `users/{uid}/devices/{token}` | push token, platform, updatedAt. Each user can write only their own; the Worker reads them. |
| `users/{uid}.notificationPrefs` | a copy of the in-app switches (push and email), so the Worker respects them. |
| `system/pushCursor` | the Worker's progress marker. Written only by the service account; no app access. |
| `orders/{id}` | unchanged. The Worker reads it. |

Security Rules v9 cover devices and prefs: own only, exact keys. Tests are included.

---

## 4. Android pieces

- **Firebase Cloud Messaging client.** Free; a new dependency, which changes the "no FCM" rule.
- **Push token handling.** The app saves the token at sign-in and when it changes, and deletes it at sign-out.
- **Owner live service.** A foreground service with a Firestore listener on new and cancelled orders, auto-started at opening time and stopped at closing time. It has **Stop for today** and a Settings switch, **Keep station live while open**.
- **Buyer order tracker.** An updatable notification driven by push messages, and by the live listener while the app is open.
- **Notification permission and channels.** These reuse the existing setup.

---

## 5. What you need to do once (I'll give exact steps)

1. **Create a free Cloudflare account.** Then create a Cloudflare API token for deploys and add it to GitHub secrets yourself; it is not pasted here.
2. **Create a Firebase service-account key** in Google Cloud for the Worker, and paste it into Cloudflare as a secret. If your Google Cloud organization blocks key creation (as it may have when we chose keyless GitHub deploys), I'll show an alternative.
3. **In Brevo:**
   - verify a sender email address;
   - create an API key;
   - paste the key into Cloudflare as a secret, not into this chat.

---

## 6. Decisions for you

| # | Question | My recommendation |
|---|---|---|
| D1 | Owner "Station is live" | **On by default during opening hours**, with Stop for today and a Settings switch. |
| D2 | Buyer tracker | **Push-driven, dismissible, ends after delivery.** No background service on the buyer's phone, which saves battery. |
| D3 | Which push notifications | Owner: **new order, cancelled by buyer**. Buyer: **accepted, out for delivery, delivered, declined or cancelled by the station, scheduled order booked or skipped**. Low stock and maintenance stay on-device, as they are today. |
| D4 | Which emails | Buyer: **"On the way"** (with the illustration) and a **delivered receipt**. Owner: **none for now**, because push covers it. A daily summary email could come later. |
| D5 | Email switches | **On by default**, one per type, in Settings › Notifications › Email. **Also asked at the end of onboarding** (new buyer step 3, "Stay in the loop": an Email notifications switch, on, plus the phone notification permission prompt). |
| D6 | Google Play | The owner live service needs a foreground-service declaration ("special use") with a short justification when you publish. I'll write it in Stage 9. If Play rejects it, the owner still gets the 1-minute push. |

---

## 7. Honest limits

- **Push delay:** up to about 1 minute, because the Worker checks every minute (Cloudflare's free minimum). The owner's live notification is instant while it's on.
- **Phone makers' battery savers:** Xiaomi, Oppo, Vivo and others can delay or kill background work and notifications. The app will link to the phone's battery settings with a short hint.
- **Emails** go out from your Brevo sender address and may land in spam until the domain is set up. A free Gmail sender works, but is more likely to be filtered.

---

## 7b. Work split

| # | Task | Model |
|---|---|---|
| 1 | Domain and data: device tokens, notification prefs mirror, rules v9 and tests | Sonnet |
| 2 | Android: FCM client, token sync, push handling, buyer tracker notification | Sonnet |
| 3 | Android: owner live foreground service, Settings switches (live, email) | Sonnet |
| 4 | Cloudflare Worker: Firestore REST, FCM v1, Brevo emails, cursor, tests, GitHub deploy workflow, setup guide | Sonnet |
| — | Review, test audit, integrate, gates, previews, APK, PR | Me |

## 7c. Who sets up Cloudflare
- **You, once (about 10 minutes, with my guide):**
  - create the free Cloudflare account and a deploy API token, and add the token to GitHub secrets;
  - enter the Brevo key and the Firebase service-account key as Cloudflare secrets.
- **Me:** the Worker code, its tests, and a GitHub Actions workflow that deploys it automatically on merge, like the Firestore rules.

## 8. What I need from you
- **Approved 2026-12-08:** D1–D6 as recommended, D5 with the onboarding email step added.
- Then the one-time setup in §5 when the code is ready. I'll write a step-by-step guide.
