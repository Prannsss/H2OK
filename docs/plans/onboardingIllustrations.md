# Onboarding illustrations — image prompts (v2, from the character sheet)

Four images: three intro slides shown before sign-in, plus one for the sign-in screen.

**The character sheet is now the single source of truth for the mascot.**
It replaces the app icon as the face reference, so these changes apply:
- No ear.
- No 15° face tilt; the eyes are level.
- Navy smile instead of ocean blue.
- Glove hands with cuffs.
- L-shaped boot feet.

## How to use

1. **Set the system instruction once:**
   - Gemini app: make a Gem and paste it into *Instructions*.
   - AI Studio: paste it into *System instructions*.
   - If neither is available, paste it at the top of the first message.
2. **Attach the references to every request:**
   1. `docs/assets/onboarding/character_sheet.webp`: the mascot (required).
   2. `docs/assets/onboarding/reference_body_style.jpg`: the scene style (blob, sparkles, hearts, stipple).
3. **For each image, send:** Character block + Style block + one Scene. Send one image per message and start a new chat if the character starts to drift.
4. **If a result is close but wrong,** use the fix-up prompts at the bottom instead of regenerating from scratch.

---

## System instruction

```
You are an illustrator producing onboarding artwork for "H2OK", a mobile app for a neighborhood water refilling station. You draw one recurring mascot in one consistent house style.

SOURCE OF TRUTH
- The attached character sheet defines the mascot exactly: body shape, top curl, eyes, smile, arms, glove hands, legs, boot feet, line weight and shading. Copy it; do not reinterpret it.
- The second reference image defines only the scene style: the solid ocean-blue blob behind the character, sparkles, hearts, stipple shading. Never copy the face or body proportions from it.
- If the text prompt and the character sheet disagree about the mascot, the character sheet wins.

ALWAYS
- Produce exactly one finished illustration per request, square 1:1, at least 1536 x 1536 px.
- Pure flat white background (#FFFFFF) outside the blob, so the background can be removed cleanly.
- Keep the whole composition inside the central 80% of the canvas; nothing touches or crosses the edge.
- Use only this palette: white #FFFFFF, ocean blue #016493, sky blue #5BA8E3, pale blue #CFE6F7 (ground shadows, empty jugs), dark navy #14232E (all outlines, smile), mint teal #7FE3DA (small accents only).
- Clean, closed dark-navy outlines of medium even weight with slightly rounded ends, like the character sheet.
- Flat fills plus fine dot-stipple (halftone) shading only on the shadow side (right and bottom); light comes from the upper left.
- A soft pale-blue oval ground shadow under anything that stands on the ground.
- Every object has clear space around it. The only allowed contact is a hand gripping the thing it holds, a foot on the ground or a scooter deck, or an object resting on another object it is stacked on.
- Mascot faces the viewer (front or 3/4 view) unless the scene says otherwise, so both eyes are visible.

NEVER
- No text, letters, numbers, labels, captions, UI chrome, logos, brand names or watermarks anywhere — including on the phone screen, jugs, calendar and clock.
- No extra characters, people, animals or second mascots.
- Do not change the mascot: no ear, no nose, no eyebrows, no blush, no teeth, no tongue, no clothing, no hats, no accessories, no outline drawn on the face other than the eyes and smile, no extra fingers, no visible knees or elbows, no hair.
- No photorealism, no 3D render, no clay or plastic look, no glossy specular highlights except the eye shines, no gradients, no drop shadows, no glow, no blur, no textured paper, no painterly brushwork.
- No dark or colored background, no scenery that fills the frame (no rooms, streets, skies, horizons).
- No colors outside the palette; no purple, green, yellow, red or gray fills.
- No overlapping decorations: sparkles and hearts never touch the mascot, the props or each other.
- Do not crop the mascot or props.

OUTPUT
- Return only the image. If something in the request is impossible without breaking a NEVER rule, follow the NEVER rule.
```

---

## Character block (paste first, every time)

> The main character is the H2OK water-drop mascot, drawn exactly as on the attached character sheet.
>
> **Body:** one smooth white teardrop, about 1.4 times taller than wide. The bottom is wide and round; the sides narrow evenly to a pointed top. The point curls over to the LEFT like a soft hook and ends in a small round ball, about one-sixth of the body width, drawn as a separate outlined circle at the end of the curl. There is no ear and nothing else on the head.
>
> **Shading:** fine navy dot-stipple along the right edge and bottom of the body and the curl. The rest of the body is pure white.
>
> **Eyes:** two large round eyes, side by side and level, slightly below the middle of the body. Each eye is about one-quarter of the body width, and the gap between them is about one-third of an eye width.
> - Each eye has a thick dark-navy outer ring and a white eyeball.
> - A big ocean-blue (#016493) iris fills most of the eyeball. It is shifted up and to the right, so it touches the ring at the top and leaves a thin white crescent along the bottom inside of the ring.
> - The iris has a slightly darker blue pupil in the center, one large round white shine at the upper right, and one tiny white dot at the lower left.
>
> **Mouth:** a small, thin dark-navy U-shaped smile centered just below and between the eyes, about as wide as the gap between the eyes. There is no nose, no eyebrows and no blush.
>
> **Arms:**
> - Two thin white tube arms with navy outlines, attached to the left and right sides of the body at eye height.
> - They bend smoothly with no elbows.
> - Each ends in a white cartoon glove hand with four rounded fingers and a small cuff at the wrist.
>
> **Legs:**
> - Two short, straight white tube legs come out of the bottom of the body, spaced about one eye-width apart.
> - Each ends in a rounded L-shaped boot foot with the toes pointing slightly outward.
> - A soft pale-blue oval shadow sits under the feet.
>
> **Size:** in every scene the mascot is about 50–60% of the canvas height unless the scene says otherwise.

## Style block (paste second, every time)

> Clean hand-drawn vector-style cartoon illustration matching the attached character sheet. Use even dark-navy (#14232E) outlines of medium weight with rounded line ends, flat color fills, and fine dot-stipple shading only on the right and bottom of each object, with light from the upper left.
>
> **Palette (use only these):** white, ocean blue #016493, sky blue #5BA8E3, pale blue #CFE6F7, dark navy #14232E, and a few small mint-teal #7FE3DA accents.
>
> **Background:**
> - Behind the main group, draw one large, soft, organic blob in solid ocean blue (#016493) with a smooth wavy edge. It is about 65% of the canvas width and does not touch the canvas edges.
> - Everything outside the blob is plain flat white.
>
> **Decorations, each with clear space around it:**
> - Two or three outlined navy four-point sparkles.
> - One small mint-teal four-point sparkle.
> - One tiny navy plus sign.
> - Two small solid navy hearts, each with a tiny white shine.
> - Place them in the empty corners, never touching the mascot, the props, the blob edge or each other.
>
> **Composition:** square 1:1, at least 1536 × 1536 px, everything inside the central 80% of the canvas.
>
> **Never:** no text, letters, numbers or logos, no gradients, no 3D look, no extra characters.

---

## Scene 1 — "Water, ordered from your phone"

> **Pose and expression:** the mascot stands in front view, slightly left of center, with a happy open-eye smile like the "front" pose on the character sheet. Its left hand (viewer's right) holds a white smartphone up at shoulder height, screen facing the viewer.
>
> **Phone:** a rounded-rectangle phone, about as tall as one-third of the mascot's body. It has a navy outline and a thin navy bezel. The screen is pale blue with one simple sky-blue water-drop shape in the middle, which has a small white shine. There are no letters, buttons or icons other than the drop. A small navy "ping" mark of three short lines radiates from the phone's top corner.
>
> **Jugs:**
> - The mascot's other hand rests on its side. To the viewer's left of the mascot, with a clear gap, stands a neat stack of three sky-blue 5-gallon water jugs.
> - Two jugs stand on the ground side by side with a small gap between them, and the third stands upright on top of them, centered.
> - Each jug has a rounded body, two horizontal ribbed bands, a short neck and an ocean-blue cap, with stipple on the right side. The jugs are blank, with no labels.
> - Together the stack is about as tall as the mascot.
>
> **Ground and background:** one shared pale-blue ground shadow sits under the mascot and the jugs. The ocean-blue blob sits behind the mascot's upper body and the top jug.
>
> **Decorations:** sparkles at the top left and right, one heart at the top right and one at the bottom left.

## Scene 2 — "Always know where your water is"

> **Pose and expression:** the mascot is in 3/4 view facing right, both eyes visible, with a cheerful determined smile. It stands with both boot feet on the deck of a small mint-teal kick scooter that is moving to the right. Both glove hands hold the handlebar grips, and the scooter's stem has a navy outline.
>
> **Cargo:** at the back of the deck, a small square sky-blue crate holds one upright sky-blue 5-gallon jug with an ocean-blue cap. The jug's bottom sits inside the crate and its top sticks out.
>
> **Motion:** three short horizontal navy speed lines float behind the crate with a clear gap.
>
> **Path:** below the scooter, with clear space, a dashed navy path curves gently from the lower left to the lower right. It has three round checkpoints, evenly spaced:
> - The first two are filled ocean blue, each with a white check mark.
> - The last one is an empty navy ring with a small ocean-blue dot in the center.
>
> **Size:** the mascot plus the scooter is about 55% of the canvas height.
>
> **Background and decorations:** the ocean-blue blob sits behind the mascot and scooter. Sparkles and hearts go in the empty top corners.

## Scene 3 — "No more carrying empties"

> **Pose and expression:** the mascot stands on the left third in front view, with the happy closed-eye expression from the character sheet (eyes as upward arcs) and an open smile. One arm is raised high and waving, with two short navy motion marks beside the hand. The other arm rests at its side.
>
> **Fence and jugs:**
> - On the right side, with a clear gap from the mascot, is a short white picket fence of four pickets with a mint-teal garden gate in the middle. The fence is about as tall as the mascot's eyes.
> - In front of the gate, on the ground, stand two empty 5-gallon jugs side by side with a small gap. They are pale blue (#CFE6F7), with navy outlines and ocean-blue caps, so they read as empty.
>
> **Floating items:** above the fence, in clear space, float a small calendar page and a small round clock, side by side with a gap.
> - Calendar: an ocean-blue header strip and a white grid of small empty squares, with no numbers. Two of the squares are circled in mint teal.
> - Clock: white face, navy outline, navy hands, with no numbers.
>
> **Background and decorations:** one pale-blue ground shadow runs under everything standing. The ocean-blue blob sits behind the mascot. Sparkles and hearts go in the empty corners.

## Sign-in image — "Welcome"

> **Pose and expression:** the mascot stands in front view, center-left, with the open-mouth happy expression from the character sheet. One arm is raised and waving at the viewer, with two short navy motion marks. The other glove hand rests flat on the side of a jug.
>
> **Jug:** one large sky-blue 5-gallon water jug stands to the viewer's right of the mascot. It is about 1.1 times the mascot's height, including the curl. It has two ribbed bands, a short neck and an ocean-blue cap, with stipple on its right side and no label.
>
> **Droplets:** three small sky-blue water droplets with white shines float above the jug's cap in an arc, spaced apart.
>
> **Background and decorations:** one shared pale-blue ground shadow. The ocean-blue blob sits behind both the mascot and the jug. Sparkles and hearts go in the empty corners.

---

## Fix-up prompts (send as a follow-up on the same image)

| Problem | Send this |
|---|---|
| Face or body drifted | "Keep the scene exactly the same, but redraw the mascot to match the attached character sheet exactly: same curl, eyes, smile, gloves and boots." |
| An ear or extra features appear | "Same image, but remove the ear and anything else on the head. The head is only the smooth teardrop and the curl with the ball." |
| Eyes are wrong | "Same image, but redraw both eyes like the eye in the DETAILS panel of the character sheet: thick navy ring, blue iris shifted up and right, white crescent at the bottom, big white shine at the upper right." |
| Text or numbers appear | "Same image with all text, letters and numbers removed. Keep the shapes blank." |
| Things overlap | "Same image, but move the [object] so it has clear white space around it and touches nothing." |
| Background is not white or fills the frame | "Same image on a pure flat white background. Keep only the ocean-blue blob behind the mascot." |
| It looks 3D or glossy | "Same image redrawn as a flat 2D line illustration with navy outlines, flat fills and dot-stipple shading only." |

---

## Rules for every image
- Same mascot in all four images, matching the character sheet.
- **Nothing overlaps** except the contacts the system instruction allows.
- Square 1:1, at least 1536 × 1536 px, white background (Claude removes it afterwards).

## After generation (Claude)
1. Remove the white background to transparent, trim the image, and check the edges at 100% zoom.
2. Export WebP with alpha into `app/src/main/res/drawable-*dpi/onboarding_*.webp` at these sizes, keeping the xxxhdpi file at or under 150 KB:

   | Density | Size |
   |---|---|
   | mdpi | 300 px |
   | hdpi | 450 px |
   | xhdpi | 600 px |
   | xxhdpi | 900 px |
   | xxxhdpi | 1200 px |

3. Keep the PNG originals in `docs/assets/onboarding/`.
4. Render light and dark previews for review before wiring the images in.
