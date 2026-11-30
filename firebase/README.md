# H2OK Firestore rules

- `firestore.rules` is the only server-side protection (Spark plan, no Cloud Functions).
- Run the tests (needs Java and Node): `cd firebase && npm install && npm test`.
  They run on the local Firestore emulator with project `demo-h2ok`; no real project is touched.
- Publish in the console: Firestore > Rules > paste `firestore.rules` > Publish.
- Or from the CLI: `npx firebase login`, then
  `npx firebase deploy --only firestore:rules --project h2ok-eb53e`.
- The owner allowlist (`owners/{lowercase email}` with `{ name }`) is created by hand in the console.

## Automatic deploys

`.github/workflows/firestoreDeploy.yml` tests the rules on the emulator and then deploys the rules
and indexes whenever a merge to `main` changes them. It can also be run by hand from the Actions tab
("Deploy Firestore rules and indexes" › Run workflow).

One-time setup: create a service account in the `h2ok-eb53e` Google Cloud project with only the
roles **Firebase Rules Admin** and **Cloud Datastore Index Admin**, create a JSON key for it, and save
the key's contents as the repository secret `FIREBASE_SERVICE_ACCOUNT`.
