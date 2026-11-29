# H2OK Firestore rules

- `firestore.rules` is the only server-side protection (Spark plan, no Cloud Functions).
- Run the tests (needs Java and Node): `cd firebase && npm install && npm test`.
  They run on the local Firestore emulator with project `demo-h2ok`; no real project is touched.
- Publish in the console: Firestore > Rules > paste `firestore.rules` > Publish.
- Or from the CLI: `npx firebase login`, then
  `npx firebase deploy --only firestore:rules --project h2ok-eb53e`.
- The owner allowlist (`owners/{lowercase email}` with `{ name }`) is created by hand in the console.
