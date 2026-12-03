> **Resolved 2026-12-02:** all four WIP branches were finished, audited and integrated into feat/motion; the WIP branches were deleted.

# Stage 8b handoff (paused 2026-12-02)

**State of `main`:** Stages 0–8 merged (last: #12 Stage 8, #11 nav crash fix). Rules v8 + indexes deployed OK.

**Branch `feat/motion`** (plan: `stage8bMotion.md`, approved D1–D8):
- Done and gated (2534 tests, 0 failed): Task 1 motion foundation `ui/motion` (MeterAnimator, CountUpAnimator,
  ListEntrance, ScreenTransitions, Haptics + HapticsPrefs default on), tokens `res/values/motion.xml`,
  wavy styles (`Wavy` travelling, `Wavy.Still` for list rows), UtangMeterView animated.
- Agent brief with the motion API: `stage8bAgentBrief.md` (paths to /tmp in it are from the old session).

**Unfinished, UNREVIEWED agent work** (stopped mid-task; not built, not audited — each based on feat/motion 118fb24):
| Branch | Task |
|---|---|
| `feat/motionWipMeters` | T2: MeterAnimator on every wavy meter, HourlyBarsView grow, count-ups, previews at rest |
| `feat/motionWipTransitions` | T3: forTab/forDetail on every fragment + guard test, PillNavigationBar springs |
| `feat/motionWipGroups` | T4: connected segmented style, button audit, list entrances, chip cross-fade, Mark done check, haptic calls |
| `feat/motionWipSwitches` | T5: Vibration switch, Notifications master + per-type switches, gating of alerts and reminder work |

**To resume:** for each WIP branch, review the diff, run the test audit (no deleted/skipped/weakened tests),
finish what's missing per the task text in the plan, then `git apply --3way` onto feat/motion and run
`./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. Expect conflicts between T3 and T4/T5 in
Fragments and Settings. Then previews, APK, PR with a phone checklist (motion only shows on a device).
Delete the WIP branches after integration.

**Rules that still apply:** no claude/ branches, no AI co-author trailers, never commit CLAUDE.md /
google-services.json / local.properties, merge only when the user says "merge" (squash via GitHub API),
guard device-only crashes (AndroidRegexGuardTest, NavigationGraphTest).

**After 8b:** Stage 9 (accessibility, data export, release signing, API key restriction, Play listing, Poppins OFL
notice). Open questions for the user: station phone landline vs mobile; one-time clean-up of old names/numbers;
onboarding illustrations (user supplies assets).
