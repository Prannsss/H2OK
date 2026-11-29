# Onboarding illustrations — image prompts

Four images: three intro slides shown before sign-in, plus one for the sign-in screen.
Every prompt = **Style block** + **Character block** + **Scene**. Paste all three together.

**Attach both reference images to every prompt:**
1. `docs/assets/onboarding/reference_body_style.jpg` — the drop mascot holding a phone next to water jugs (body, pose language, line style, shading, colors, decorations).
2. The H2OK app icon — use it **only for the face**.

---

## Style block (paste first, every time)

> Hand-drawn digital illustration in clean line-art style. Thin dark-navy ink outlines (#14232E) with slight natural variation in line weight, flat color fills, and fine stipple / halftone dot shading only on the shadow side of each object (right side and bottom, light comes from the upper left). Strict color palette: white, ocean blue #016493, medium sky blue #5BA8E3, dark navy #14232E, and one small mint-teal accent #7FE3DA. Behind the main character there is one large soft organic blob shape in solid ocean blue #016493 that does not reach the edges of the image. Small decorations around the scene: outlined four-point sparkles with a tiny plus sign next to one of them, one mint-teal sparkle, and two small solid navy hearts with a tiny white shine. Plain white background, square 1:1 composition, everything centered with generous empty margin on all sides. No text, no letters, no numbers, no logos, no watermark, no gradients, no 3D render look.

## Character block (paste second, every time)

> The main character is the H2OK water-drop mascot. **Body (match reference image 1):** a white teardrop-shaped body with a wide round bottom that narrows to a soft tip at the top; the tip bends slightly to the left and ends in a small round ball. One small C-shaped ear on the right side of the head. Thin noodle-like arms and legs drawn as white tubes with navy outlines, round mitten hands, and small rounded feet pointing outward. Fine stipple shading on the right side and bottom of the body. **Face (match reference image 2, the app icon — do not use the face from image 1):** two large round eyes placed on the lower half of the body. Each eye is an ocean-blue (#016493) circle; the big blue pupil merges into the eye's ring at the top, a thin white crescent runs along the lower inside of the ring, and a round white highlight sits at the upper right of the pupil. A small curved smile in ocean blue between and below the eyes. The whole face is tilted about 15 degrees, so the right eye sits slightly higher than the left. No eyebrows, no nose, no blush marks, no outline around the eyes.

---

## Scene 1 — "Water, ordered from your phone"

> The mascot stands facing the viewer, holding up a white smartphone in its left hand; the phone screen shows a simple sky-blue water drop icon with a white shine. Its right hand rests on its hip, next to a neat stack of three sky-blue 5-gallon water jugs with ribbed bands and blue caps (two jugs on the ground side by side with a small gap, one jug standing on top of the right one). The ocean-blue blob sits behind the mascot's upper body. Sparkles top-left and right, hearts top-right and bottom-left.

## Scene 2 — "Always know where your water is"

> The mascot rides a small teal kick scooter toward the right, both hands on the handlebar, one sky-blue 5-gallon water jug standing in a small crate at the back of the scooter. Three short speed lines behind it. Below the scooter, a dashed navy path curves across the scene with three round checkpoints: the first two are filled ocean blue with white check marks, the last one is an empty ring with a blue dot. The ocean-blue blob sits behind the mascot. Sparkles and hearts in the empty corners.

## Scene 3 — "No more carrying empties"

> The mascot stands on the left and waves with one hand raised, next to a small white picket fence with a teal garden gate on the right. Two empty, very light-blue 5-gallon jugs wait on the ground in front of the gate, side by side with a small gap. Above, floating in empty space, a small calendar page with an ocean-blue header and two days circled in mint-teal, and a small round clock beside it. The ocean-blue blob sits behind the mascot. Sparkles and hearts in the empty corners.

## Sign-in image — "Welcome"

> The mascot stands next to one large sky-blue 5-gallon water jug (the jug is a little taller than the mascot), waving at the viewer with its free hand, the other hand resting on the side of the jug. A few small sky-blue water droplets float above. The ocean-blue blob sits behind both. Sparkles and hearts in the empty corners.

---

## Rules for every image
- Same character in all four images: same proportions, ear, tip ball, limb thickness, and the icon face.
- **Nothing overlaps** except a hand touching what it holds: objects, sparkles, and hearts each have clear space, and nothing touches or crosses the image edge.
- Square 1:1, at least 1536 × 1536 px. White background (Claude removes it afterwards).

## Tip for consistency
Generate a **character sheet** first ("the mascot standing, waving, and walking, front view, same style, white background"), pick the best one, and attach it as an extra reference for the four scenes.

## After generation (Claude)
Remove the white background to transparent, trim, check edges at 100% zoom, export WebP with alpha for mdpi 300 / hdpi 450 / xhdpi 600 / xxhdpi 900 / xxxhdpi 1200 px into `app/src/main/res/drawable-*dpi/onboarding_*.webp` (target ≤ 150 KB at xxxhdpi), keep the PNG originals in `docs/assets/onboarding/`, then render light and dark previews for review before wiring them in.
