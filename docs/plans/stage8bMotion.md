# Stage 8b: Motion (plan for review)

**Branch:** `feat/motion`. **Spec:** §8 (design system) and §8.6 (accessibility) of `docs/SPEC.md`.
**Goal:** the app feels alive in the Material 3 Expressive way, with smooth, short, spring-based motion that never gets in the way. **Rule for every item: smooth and not over the top.** Nothing bounces more than a hint, nothing loops except the wave, nothing delays a tap.

---

## 1. What you will see

| Where | Motion |
|---|---|
| **Wavy meters** (utang meter, stock bars, active order progress, buyer utang, sign-up steps) | They start as a **flat line** and **fill to their value**; the **wave grows in** as the bar fills (near empty it stays a line), then the wave **slowly travels**. When the value changes (a payment, a stock-in, an order moves on) the bar **glides** to the new value instead of jumping. |
| **Screens** | Opening a detail screen **slides in slightly and fades** (shared axis); going back reverses it. Switching bottom tabs **fades through** (no sliding between tabs). |
| **Buttons** | Expressive press feel: the corners **morph rounder/squarer on press** and spring back (already in the Expressive buttons; checked everywhere and added where a plain style slipped in). |
| **Segmented choices** (Day/Week/Month, Theme, Delivery/Pickup…) | **Connected button group**: the selected one **morphs to a pill**, with a short spring. |
| **Money and counts** (Dashboard sales, tiles, Reports totals, utang balance) | Numbers **count up** from the old value to the new one (about 0.4 s), only when the value changes. |
| **Dashboard chart** | Bars **grow from the baseline** once, when the screen opens. |
| **Lists and cards** | First load: cards **fade and rise a few dp**, staggered a little (capped so a long list doesn't wait). Adding or removing a row animates its space. |
| **Status changes** | Chips and status pills **cross-fade** colour (New → Accepted, Overdue → OK). **Mark done** shows a short check. |
| **Navigation bar** | Switching Compact ↔ Float and selecting a tab use spring motion (the active pill **stretches** to the new tab). |

---

## 2. Physics and timing

- **Springs from the theme**, not hand-picked numbers: `motionSpringFastSpatial` / `DefaultSpatial` for movement and `…Effects` for fades and colours (MDC 1.14 Expressive spring tokens). High damping: at most a small overshoot on press and the nav pill, none elsewhere.
- **Durations** (where a duration is used): 150–300 ms for most things, about 400 ms for count-ups and the chart; the wave travels slowly (one wavelength every ~2 s).
- **Never blocks input:** taps during an animation go through; no animation runs before a screen's content is usable.
- **Respects "Remove animations"** in Android settings: everything jumps straight to its end state, and the wave stands still.
- **Performance:** only on-screen views animate; the travelling wave pauses off-screen and in long lists only the visible rows animate. No animation on the 200 % font previews is required to render.

---

## 3. How it's built

```
ui/motion/      Motion (theme spring + duration lookups, "animations off" check), MeterAnimator (flat → value,
                amplitude ramp, glide to new value), CountUpAnimator (TextView money/count), ListEntrance
                (staggered fade-rise ItemAnimator / first-load helper), ScreenTransitions (shared axis for
                detail screens, fade through for tabs, set once per fragment)
res/values/     motion tokens (durations, stagger, wave speed) in one file; Widget.H2OK.LinearProgress.Wavy
                gets waveSpeed + waveAmplitudeRampProgressMin/Max
ui/components/  HourlyBarsView grows bars; PillNavigationBar springs; SegmentedGroup uses
                Widget.Material3Expressive.MaterialButtonGroup.Connected
```

---

## 4. Work split (subagents)

| # | Task | Model | Depends on |
|---|---|---|---|
| 1 | `ui/motion` foundation (Motion, MeterAnimator, CountUpAnimator, ListEntrance, ScreenTransitions), tokens, "animations off" handling, tests | Sonnet | — |
| 2 | Wavy meters everywhere + HourlyBarsView + count-ups on Dashboard, Reports, utang | Sonnet | 1 |
| 3 | Screen transitions on every fragment, tab fade-through, nav bar springs | Sonnet | 1 |
| 4 | Connected segmented groups, button press audit, list entrances, chip cross-fades, Mark done check | Sonnet | 1 |
| 5 | Vibration and Notifications switches in Settings (D7, D8) | Sonnet | 1 |
| — | Review, test audit, integrate, build, tests, lint, previews, APK, pull request | Me | all |

---

## 5. How it's checked

- **Unit tests:** meter targets and amplitude ramp; count-up end values and formatting (₱ with two decimals at every step); "animations off" ends instantly; stagger cap; transitions assigned to every fragment (a test walks the nav graphs like NavigationGraphTest).
- **Robolectric:** end state after animations equals the non-animated state (so no screen can be left half-drawn).
- **Previews:** unchanged screens still render the same at rest (light, dark, 200 % font).
- **On your phone** (only a device shows motion): a short checklist in the pull request.

**Acceptance**
1. Every wavy meter goes flat → value with the wave growing in, and the wave travels slowly.
2. Values glide on change; money counts up with correct ₱ formatting at every frame.
3. With "Remove animations" on, nothing moves and every screen still looks right.
4. No animation delays a tap or makes a screen wait.

---

## 6. Decisions for you

| # | Question | My recommendation |
|---|---|---|
| D1 | Travelling wave on **every** meter, including every row of the Inventory list? | **Yes on single meters** (utang, order progress, stock detail, sign-up steps); **in the Inventory list the wave grows in but stands still**, so a long list doesn't shimmer. |
| D2 | When the order is **completed or a bar is full**: | The wave **settles into a flat full line** (it's done). |
| D3 | Count-up on money: | **Only when a value changes while you're looking**, and on first open of the Dashboard and Reports. Not on every list row. |
| D4 | Screen transitions: | **Shared axis (slide a few dp + fade) for going deeper**, **fade through for tabs**. No full-width slides. |
| D5 | Haptics (a light tick on Mark done, payment confirmed, segmented change): | **Yes, light and few**, following the phone's touch-feedback setting. |
| D6 | Order of work: | **This before Stage 9**, as you asked. |

---

## 6b. Added by you (2026-12-02)

| # | What | How |
|---|---|---|
| D7 | **Vibration switch** | Settings (owner) and Profile settings (buyer): **Vibration** on/off, **on by default**. Off means the app never vibrates, whatever the phone's touch-feedback setting. |
| D8 | **Notifications switches** | Settings: **Notifications** on/off for the whole app, and one switch per type for the role — owner: **New orders**, **Low stock**, **Maintenance**; buyer: **Order updates**, **Delivery reminders**. Off stops posting and stops scheduling the background checks for that type. A row opens Android's own notification settings for the app. |

Work: Task 5 (Sonnet) — Settings rows, preferences, and the checks in the notification and work code; tests for each switch.

## 7. What I need from you
- **Approved 2026-12-02:** D1–D6 as recommended.
- No Firestore rules change in this stage.
