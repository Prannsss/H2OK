// Renders a traced scene (JSON from trace_reference.py) to a PNG with headless Chromium.
// usage: node render_traced.js scene.json out.png size [bg|-] [night]
const { chromium } = require('playwright');
const fs = require('fs');

function draw(canvas, data, opts) {
  const ctx = canvas.getContext('2d');
  const S = canvas.width / data.size;
  ctx.setTransform(1, 0, 0, 1, 0, 0);
  ctx.clearRect(0, 0, canvas.width, canvas.height);
  if (opts.bg) { ctx.fillStyle = opts.bg; ctx.fillRect(0, 0, canvas.width, canvas.height); }
  ctx.setTransform(S, 0, 0, S, 0, 0);
  const fillPath = (d, color) => { ctx.fillStyle = color; ctx.fill(new Path2D(d), 'evenodd'); };
  fillPath(data.blob.d, data.blob.color);
  fillPath(data.objects, '#FFFFFF');
  data.fills.forEach((f) => fillPath(f.d, f.color));
  const inkColor = '#0E212F';
  ctx.fillStyle = inkColor;
  data.dots.forEach(([x, y, r]) => { ctx.beginPath(); ctx.arc(x, y, Math.max(0.8, r), 0, 6.2832); ctx.fill(); });
  fillPath(data.ink, inkColor);
  if (data.free) fillPath(data.free, opts.night ? '#D3E9F8' : inkColor);
  if (data.face) drawFace(ctx, data.face);

  // The app icon's face: ocean eye rings, a big pupil merged into the ring at the top, a white
  // highlight at the upper right, and a small smile, all tilted so the right eye sits higher.
  function drawFace(c, f) {
    const ocean = f.color || '#0F6896';
    const circle = (x, y, r, col) => { c.fillStyle = col; c.beginPath(); c.arc(x, y, r, 0, 6.2832); c.fill(); };
    const eye = (x, y, R, pupil, hi) => {
      circle(x, y, R, ocean);
      circle(x, y, R * 0.85, '#FFFFFF');
      circle(x + pupil[0] * R, y + pupil[1] * R, pupil[2] * R, ocean);
      circle(x + hi[0] * R, y + hi[1] * R, hi[2] * R, '#FFFFFF');
    };
    const [lx, ly] = f.left, [rx, ry] = f.right;
    const D = Math.hypot(rx - lx, ry - ly);
    eye(lx, ly, 0.354 * D, [-0.003, -0.187, 0.695], [0.248, -0.538, 0.237]);
    eye(rx, ry, 0.332 * D, [-0.088, -0.157, 0.733], [0.136, -0.525, 0.252]);
    const ux = (rx - lx) / D, uy = (ry - ly) / D, vx = -uy, vy = ux;
    const mx = lx + ux * 0.514 * D + vx * 0.121 * D, my = ly + uy * 0.514 * D + vy * 0.121 * D;
    const tilt = Math.atan2(uy, ux);
    c.strokeStyle = ocean; c.lineWidth = 0.044 * D; c.lineCap = 'round';
    c.beginPath();
    c.arc(mx, my, 0.083 * D, tilt + (-13 * Math.PI) / 180, tilt + (158 * Math.PI) / 180);
    c.stroke();
  }
}

(async () => {
  const [inp, out, sizeS, bg, night] = process.argv.slice(2);
  const size = parseInt(sizeS || '2048', 10);
  const data = JSON.parse(fs.readFileSync(inp, 'utf8'));
  const browser = await chromium.launch();
  const page = await browser.newPage();
  await page.setContent(`<canvas id="c" width="${size}" height="${size}"></canvas>`);
  const url = await page.evaluate(([src, data, opts]) => {
    // eslint-disable-next-line no-eval
    const drawFn = eval(`(${src})`);
    const c = document.getElementById('c');
    drawFn(c, data, opts);
    return c.toDataURL('image/png');
  }, [draw.toString(), data, { bg: bg && bg !== '-' ? bg : null, night: night === 'night' }]);
  fs.writeFileSync(out, Buffer.from(url.split(',')[1], 'base64'));
  await browser.close();
})();
