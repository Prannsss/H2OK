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

Sign-in is keyless (Workload Identity Federation). In the `h2ok-eb53e` project, the service account
`github-firestore-deploy` has only the roles Firebase Rules Admin, Cloud Datastore Index Admin and
Service Usage Consumer. The workload identity pool `github` with provider `h2ok-repo` trusts only
GitHub Actions runs from `Prannsss/H2OK` on `refs/heads/main`. No key or repository secret is used.
