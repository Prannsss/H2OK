You are building part of Stage 8b (motion) of H2OK, an Android app (Java 17 only, no Kotlin/Compose; Views + XML + ViewBinding; Material 3 Expressive MDC 1.14.0; Hilt; MVVM; Firebase Spark: Auth + Firestore only) for one water refilling station. Your worktree must be on commit 118fb24 of branch feat/motion: run `git log --oneline -1`; if HEAD is older, run `git merge --ff-only 118fb24` (only that — no other branch operations).

READ FIRST: /home/user/H2OK/CLAUDE.md (hard rules; it is not in your worktree), `docs/plans/stage8bMotion.md` (approved plan, D1–D6 approved as written; the user wants motion "smooth and not over the top"), `docs/SPEC.md` sections named in the plan.

To build, copy the gitignored files: `cp /home/user/H2OK/app/google-services.json app/ && cp /home/user/H2OK/local.properties .` (never stage or commit them).

RULES (non-negotiable):
- Do NOT commit, push, switch or create branches. Leave changes uncommitted; the orchestrator integrates them.
- NEVER delete, skip or weaken a test to make it pass (no removed @Test/it(), no @Ignore, assume*, .skip/.only, no loosened assertions). If an existing test must change because behaviour changed on purpose, update it and name the test and reason in your report. If you can't make a test pass, leave it failing and report it. Your diff is audited for this.
- UI rules: theme attributes only (no hex colors in layouts), TextAppearance.H2OK.* text styles, sp text, no fixed heights on text (200% font must work), touch targets ≥ 48dp, contentDescription on icon-only buttons, strings in res/values (English). Dangerous or easy-to-mistap actions (delete, mark done, discard edits…) confirm first with the shared ConfirmDialog ("Are you sure you want to…?"), destructive actions in the error color. Amounts via PesoFormatter (₱1,250.00); amount input via ui/components AmountField; typed text normalized with TextNormalizer (singleLine / multiLine). Page loading uses the LoadingIndicator styles Widget.H2OK.LoadingIndicator.Page / .Inline (no LinearProgressIndicator for loading). Reuse existing components (SettingsRowView, LockedFieldView, ConfirmDialog, UiState, EdgeToEdgeInsets) — look at ui/owner/customers and ui/owner/inventory as the reference screens.
- No regex features Android rejects ((?U), UNICODE_CHARACTER_CLASS). Inject Clock; Asia/Manila for dates.
- Put your new strings in your own new file named in your task, so parallel agents don't conflict.

VERIFY: `export ANDROID_HOME=/opt/android-sdk && ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` must pass (≈2267 tests + yours, 0 failed).

FINAL REPORT (compact): files added/changed; public API other agents will use; existing tests changed and why (or "none"); preview PNG names; gate result with the test count.

MOTION RULES (from the user): smooth and not over the top. Use the theme's MDC Expressive spring tokens (?attr/motionSpringFastSpatial, motionSpringDefaultSpatial, motionSpringFastEffects… resolved via com.google.android.material.motion.MotionUtils) and motion duration/easing attrs (?attr/motionDurationMedium2, ?attr/motionEasingEmphasizedInterpolator) rather than magic numbers; high damping; never block input; when the system animator duration scale is 0 ("Remove animations"), jump to the end state. End states must equal today's non-animated rendering, so existing previews keep rendering at rest.
DEVICE-ONLY CRASHES: Robolectric passing is not proof. The repo has guard tests (core/AndroidRegexGuardTest, core/NavigationGraphTest); think about what only fails on a phone (API-level calls — minSdk 26, view not attached, animator leaks on destroyed views/fragments, RecyclerView recycling with running animators) and handle it (cancel animators in onDetachedFromWindow / onDestroyView / onViewRecycled).

MOTION API (ui/motion, committed at 118fb24 — read the classes):
- MeterAnimator.animateTo(bar, percent) (first call fills from flat 0, later glides; MDC spring via setProgressCompat(v,true));
  animateFromZero(bar, p) for a recycled row showing a different item; setInstant(bar, p) for refreshes. Styles:
  Widget.H2OK.LinearProgress.Wavy (travelling wave, flat near 0 and ≥99%), Widget.H2OK.LinearProgress.Wavy.Still for list rows (D1).
  UtangMeterView already uses it.
- CountUpAnimator.animateMoney(TextView, centavos, boolean animate) / animateCount(TextView, long, animate) (MoneyTextView supported;
  content description = final value). animate=false for list rows/refreshes (D3).
- ListEntrance: field `new ListEntrance()`; after first submitList: entrance.play(recycler); onDestroyView: entrance.cancel();
  ListEntrance.applyItemAnimator(recycler) in onViewCreated.
- ScreenTransitions.forDetail(this) / forTab(this) in Fragment.onCreate (on both the list and the detail fragment).
- Haptics (@Inject @Singleton): confirm(view), tick(view); no-op when HapticsPrefs off. HapticsPrefs (isEnabled/setEnabled/observe), default ON.
- Motion.animationsEnabled(ctx), Motion.spring(ctx, attr), Motion.duration(ctx, attr, fallback), Motion.interpolator(ctx, attr).
- Tokens in res/values/motion.xml. PREVIEWS: Robolectric previews that don't idle the looper may capture a bar at 0 — make the preview
  harness run with animations off (test helper AnimatorScale.set(context, 0f), reset in @After) or idle the looper, so previews show the
  end state. Tests touching animations must reset with AnimatorScale.reset() in @After.
