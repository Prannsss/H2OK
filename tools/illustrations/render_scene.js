// Renders a scene from scenes.js to PNG with headless Chromium.
// usage: node render_scene.js <track|schedule> out.png [size] [bg|-] [night]
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');

(async () => {
  const [name, out, sizeS, bg, night] = process.argv.slice(2);
  const size = parseInt(sizeS || '2048', 10);
  const dir = __dirname;
  const body = JSON.parse(fs.readFileSync(path.join(dir, 'scenes', 'body.json'), 'utf8'));
  const extra = {};
  for (const f of ['track_bg', 'track_layout']) {
    const p = path.join(dir, 'scenes', f + '.json');
    if (fs.existsSync(p)) extra[f] = JSON.parse(fs.readFileSync(p, 'utf8'));
  }
  const browser = await chromium.launch();
  const page = await browser.newPage();
  await page.setContent(`<canvas id="c" width="${size}" height="${size}"></canvas>`);
  await page.addScriptTag({ content: fs.readFileSync(path.join(dir, 'lib.js'), 'utf8') });
  await page.addScriptTag({ content: fs.readFileSync(path.join(dir, 'scenes.js'), 'utf8') });
  const url = await page.evaluate(([name, body, opts, extra]) => {
    const c = document.getElementById('c');
    const kit = makeKit(c, opts, body);
    SCENES[name](kit, extra);
    return c.toDataURL('image/png');
  }, [name, body, { bg: bg && bg !== '-' ? bg : null, night: night === 'night' }, extra]);
  fs.writeFileSync(out, Buffer.from(url.split(',')[1], 'base64'));
  await browser.close();
})();
