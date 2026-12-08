# H2OK push Worker

A small free Cloudflare Worker. Every minute it looks for new or changed orders in Firestore, then:

- sends **push notifications** through Firebase Cloud Messaging (FCM) to the owner's and buyers' phones;
- sends **emails** through Brevo ("Your water is on the way" and a delivered receipt).

It also serves the email picture at `/email/track.png` and a status page at `/health`.

## What it sends

| Order change | Who gets it | What |
|---|---|---|
| New app or scheduled order (`PENDING`) | Owner | Push `NEW_ORDER`: "New order WR-0142", "Maria Santos · 3 items · ₱150.00" |
| Buyer cancels (`CANCELLED`) | Owner | Push `ORDER_CANCELLED`: "Order WR-0142 cancelled" |
| `ACCEPTED`, `PREPARING`, `OUT_FOR_DELIVERY`, `READY_FOR_PICKUP`, `COMPLETED`, `DECLINED`, `VOIDED` | Buyer | Push `ORDER_STATUS`, for example "Your water is on the way" |
| `OUT_FOR_DELIVERY` | Buyer | Email "Your water is on the way" with the delivery picture |
| `COMPLETED` (delivery or fetch) | Buyer | Email with a short receipt |
| Anything on a walk-in sale | nobody | no push, no email |

Switches in `users/{uid}.notificationPrefs` are respected: `master` and the type switches (`NEW_ORDERS` for the owner, `ORDER_UPDATES` for buyers) control pushes, `email.ON_THE_WAY` and `email.DELIVERED` control emails. No prefs saved means everything is on.

---

## One-time setup (about 15 minutes)

You already added `CLOUDFLARE_API_TOKEN` and `CLOUDFLARE_ACCOUNT_ID` to GitHub secrets. What is left is the Firebase key and the Brevo account. Secrets are pasted only into GitHub (Settings, Secrets and variables, Actions). Never paste them into a chat or commit them.

### A. Firebase service account (lets the Worker read orders and send push)

1. Open [console.cloud.google.com](https://console.cloud.google.com), pick the project **h2ok-eb53e** (top bar).
2. **Enable the push API.** Open *APIs and services, Library*, search **Firebase Cloud Messaging API** (the one that says V1), and press **Enable**. If it already says "API enabled", go on.
3. Go to **IAM and admin, Service accounts, Create service account**.
   - Name: `h2ok-push-worker`.
   - On "Grant this service account access", add two roles: **Cloud Datastore User** and **Firebase Cloud Messaging API Admin**.
   - Press Done.
4. Click the new `h2ok-push-worker` account, open the **Keys** tab, **Add key, Create new key, JSON, Create**. A `.json` file downloads.
5. Open the file in a text editor, select everything, copy it.
6. In GitHub: *repository Settings, Secrets and variables, Actions, New repository secret*. Name `FIREBASE_SERVICE_ACCOUNT`, value = the whole JSON you copied (including the `{` and `}`). Then delete the downloaded file.

**If step 4 says key creation is blocked** (policy `iam.disableServiceAccountKeyCreation`): the project owner can allow it for this project only.

1. In the Cloud console open **IAM and admin, Organization policies** (you need the *Organization Policy Administrator* role on the organization; if you cannot see the page, ask whoever runs the organization).
2. Search for **Disable service account key creation** and open it.
3. Press **Manage policy**, choose **Override parent's policy**, add a rule with enforcement **Off**, and save. This changes this project only.
4. Create the key (step 4 above). Afterwards you can turn the policy back on if you like; the key keeps working.

If you cannot change the policy, the Worker as written cannot call Google, because it signs in with a key. The alternative is to run the same code on Google's side, for example a Cloud Run job or Cloud Scheduler job with the service account attached (no key needed there). That needs a different setup, so ask before going that way.

### B. Brevo (sends the emails)

1. Make a free account at [brevo.com](https://www.brevo.com).
2. **Verify a sender.** In Brevo go to *Senders, Domains and dedicated IPs, Senders, Add a sender*. Use an address you can open (a Gmail works). Brevo emails a confirmation link; click it. Emails from a free Gmail address may land in spam until you own a domain.
3. **API key.** *SMTP and API, API Keys, Generate a new API key*, name it `h2ok-worker`, copy it right away (it is shown once). In GitHub add the repository secret `BREVO_API_KEY`.
4. **Sender settings.** In GitHub, *Secrets and variables, Actions*:
   - `BREVO_SENDER_EMAIL`: the verified sender address (add as a repository variable or secret, either works).
   - `BREVO_SENDER_NAME`: optional, defaults to `H2OK`.
5. If Brevo asks you to turn on transactional email, or to add the Worker's IP, do not add IP limits: Cloudflare's addresses change. In Brevo's *Security, Authorized IPs* keep the restriction off.

### C. Deploy

1. Merge to `main`, or open GitHub *Actions, Deploy push Worker, Run workflow* (use this again whenever you change a secret).
2. The workflow runs the tests, deploys the Worker (name `h2ok-push`), and copies the secrets to Cloudflare. A yellow warning means a secret is still empty.
3. The Worker's address is `https://h2ok-push.<your-subdomain>.workers.dev`. The workflow works the subdomain out by itself; if the log says it could not, add a repository variable `PUBLIC_BASE_URL` with that address (no trailing slash) and run it again.

### D. Check it works

1. Open `https://h2ok-push.<your-subdomain>.workers.dev/health`. You should see `{"ok":true,"cursor":null}` at first; after a minute the cursor shows a timestamp. If you see `"ok":false`, the message says what is wrong (usually the `FIREBASE_SERVICE_ACCOUNT` secret).
2. Open `.../email/track.png`: the delivery picture should show.
3. In the app, place a test order. The owner phone should get "New order ..." within about a minute.

The very first run only sets the starting point to "now", so old orders never produce notifications.

---

## Free-tier numbers

| Service | Free allowance | What we use |
|---|---|---|
| Cloudflare Workers | 100,000 requests a day, 10 ms CPU per run | 1,440 cron runs a day |
| Firestore | 50,000 reads and 20,000 writes a day | about 1,440 reads a day when quiet, plus a few reads and one write per announced order |
| FCM | no limit | one message per device per event |
| Brevo | 300 emails a day | at most 2 per delivered order |

On the Cloudflare free plan one run may make up to 50 outgoing requests. The Worker counts them and, when busy, carries the rest over to the next minute.

## How it stays correct

- `system/pushCursor` stores `{eventAt, orderId}` of the last order handled. Each run asks for orders after it (ordered by `eventAt`, then document name, 100 at a time).
- `system/pushState/sent/{orderId}` remembers the last status announced for an order, so a later change that is only a payment update does not repeat "New order".
- A temporary failure (FCM or Brevo down, HTTP 5xx or 429) leaves the cursor before that order, so the next minute retries. Permanent failures are logged and skipped.
- Events older than 15 minutes when the Worker sees them are skipped, so an outage never causes a flood of old notifications.
- Device documents whose token FCM reports as `UNREGISTERED` or invalid are deleted.
- Logs show order ids and counts only, never tokens, emails or keys.

## Limits

- Notifications arrive up to about a minute late (Cloudflare's smallest cron interval).
- If an order changes status twice inside one minute, only the latest status is announced.
- Rules must deny all client access to `system/*`; the Worker uses the service account, which bypasses rules.

## Developing

```
cd cloud/pushWorker
npm ci
npm test                  # vitest, no network
npx wrangler deploy --dry-run --outdir dist
```

Code map: `src/index.js` (cron and routes), `src/processor.js` (one run), `src/events.js` (what each order change sends, and the switches), `src/firestore.js`, `src/fcm.js`, `src/brevo.js`, `src/emailTemplates.js`, `src/auth.js` (service-account JWT), `src/values.js` (Firestore value decoder).
