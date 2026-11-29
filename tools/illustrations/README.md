# Onboarding illustrations

The mascot and the four onboarding scenes are drawn in code, matching
`docs/assets/onboarding/character_sheet.webp`.

| File | What it does |
|---|---|
| `mascot.py` | Mascot (body, curl and ball, eyes, mouths, mitten hands, legs) and props (jug, phone, sparkles) as SVG |
| `scenes.py` | Builds the four scenes and writes `onboarding_*.svg` |
| `render.js` | Renders an SVG to PNG with the preinstalled Playwright Chromium |
| `export.py` | Renders 2048 px transparent masters to `docs/assets/onboarding/` and WebP files for every density to `app/src/main/res/drawable-*dpi/` |

Run it from this folder (the `night` pass makes the dark-theme variants):

```bash
python3 scenes.py && python3 scenes.py night && python3 export.py ../..
```
