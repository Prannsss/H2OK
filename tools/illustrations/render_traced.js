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
  if (!data.noBlob) fillPath(data.blob.d, data.blob.color);
  fillPath(data.objects, '#FFFFFF');
  data.fills.forEach((f) => fillPath(f.d, f.color));
  const inkColor = '#0E212F';
  if (data.screen) drawScreen(ctx, data.screen, inkColor);
  ctx.fillStyle = inkColor;
  data.dots.forEach(([x, y, r]) => { ctx.beginPath(); ctx.arc(x, y, Math.max(0.8, r), 0, 6.2832); ctx.fill(); });
  fillPath(data.ink, inkColor);
  if (data.free) fillPath(data.free, opts.night ? '#D3E9F8' : inkColor);
  if (data.face) drawFace(ctx, data.face);

  // Phone screen content for scenes 2 and 3, drawn in the screen's tilted frame.
  function drawScreen(c, sc, ink) {
    const ocean = '#0F6896', teal = '#8EEDE9', white = '#FFFFFF';
    c.save();
    c.translate(sc.cx, sc.cy); c.rotate((sc.rot * Math.PI) / 180);
    c.lineCap = 'round'; c.lineJoin = 'round';
    const dot = (x, y, r, col) => { c.fillStyle = col; c.beginPath(); c.arc(x, y, r, 0, 6.2832); c.fill(); };
    const ring = (x, y, r, col, w) => { c.strokeStyle = col; c.lineWidth = w; c.beginPath(); c.arc(x, y, r, 0, 6.2832); c.stroke(); };
    if (sc.kind === 'route') {
      // dashed route with two reached checkpoints and a destination pin
      c.strokeStyle = ink; c.lineWidth = 3; c.setLineDash([7, 6]);
      c.beginPath(); c.moveTo(-26, 66); c.bezierCurveTo(10, 50, -40, 20, -8, 6);
      c.bezierCurveTo(20, -6, -24, -30, 16, -44); c.stroke(); c.setLineDash([]);
      [[-26, 66], [-8, 6]].forEach(([x, y]) => {
        dot(x, y, 10, ocean); ring(x, y, 10, ink, 2.6);
        c.strokeStyle = white; c.lineWidth = 2.8;
        c.beginPath(); c.moveTo(x - 4.5, y); c.lineTo(x - 1, y + 3.8); c.lineTo(x + 5, y - 3.5); c.stroke();
      });
      const pin = new Path2D('M 16,-44 C 6,-56 4,-62 4,-67 A 12,12 0 1 1 28,-67 C 28,-62 26,-56 16,-44 Z');
      c.fillStyle = ocean; c.fill(pin); c.strokeStyle = ink; c.lineWidth = 2.6; c.stroke(pin);
      dot(16, -67, 4.5, white);
    } else if (sc.kind === 'calendar') {
      // calendar page with two days circled, and a small clock under it
      const card = new Path2D('M -34,-60 L 26,-60 Q 30,-60 30,-56 L 30,34 Q 30,38 26,38 L -34,38 Q -38,38 -38,34 L -38,-56 Q -38,-60 -34,-60 Z');
      c.fillStyle = white; c.fill(card);
      c.save(); c.clip(card); c.fillStyle = ocean; c.fillRect(-40, -62, 72, 22); c.restore();
      c.strokeStyle = ink; c.lineWidth = 2.6; c.stroke(card);
      c.beginPath(); c.moveTo(-38, -40); c.lineTo(30, -40); c.stroke();
      [[-20, -66, -20, -54], [12, -66, 12, -54]].forEach(([a, b, d, e]) => {
        c.lineWidth = 4; c.beginPath(); c.moveTo(a, b); c.lineTo(d, e); c.stroke();
      });
      for (let r = 0; r < 4; r++) {
        for (let k = 0; k < 4; k++) {
          const x = -26 + k * 16, y = -26 + r * 17;
          if ((r === 1 && k === 1) || (r === 3 && k === 2)) {
            dot(x, y, 6.5, teal); ring(x, y, 6.5, ink, 2.2);
          } else {
            dot(x, y, 2.6, '#9DB4CB');
          }
        }
      }
      dot(-4, 64, 15, white); ring(-4, 64, 15, ink, 2.6);
      c.strokeStyle = ink; c.lineWidth = 2.6;
      c.beginPath(); c.moveTo(-4, 64); c.lineTo(-4, 55); c.moveTo(-4, 64); c.lineTo(3, 68); c.stroke();
    }
    c.restore();
  }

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
