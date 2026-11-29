// Drawing kit for the H2OK onboarding illustrations. Runs in a browser canvas.
// All coordinates are in a 1024 x 1024 design space; the kit scales to the canvas size.
/* exported makeKit */

/** Builds the drawing helpers for one canvas. */
function makeKit(canvas, opts) {
  const S = canvas.width / 1024;
  const ctx = canvas.getContext('2d');
  const C = {
    navy: '#0E212F', white: '#FFFFFF', ocean: '#016895', ring: '#449BC8', jug: '#5EAFDC',
    jugDark: '#4A9CCB', pale: '#D3E9F8', paleDark: '#B9D9EF', teal: '#8EEDE9', scooter: '#4FB7AE',
    scooterDark: '#3C9E96', drop: '#57AAD2', tongue: '#F08A8F', tire: '#5E6E7E', hub: '#C9D3DD',
    seat: '#1F3B57', ground: '#CFE6F2',
    free: opts.night ? '#D3E9F8' : '#0E212F',
  };

  let seed = opts.seed || 7;
  const rnd = () => { seed = (seed * 16807) % 2147483647; return (seed - 1) / 2147483646; };

  const svgNS = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(svgNS, 'svg');
  document.body.appendChild(svg);
  function measure(d) {
    const p = document.createElementNS(svgNS, 'path');
    p.setAttribute('d', d);
    svg.appendChild(p);
    return p;
  }
  function samples(d, step) {
    const p = measure(d);
    const len = p.getTotalLength();
    const pts = [];
    for (let s = 0; s <= len; s += step) { const q = p.getPointAtLength(s); pts.push([q.x, q.y]); }
    const q = p.getPointAtLength(len); pts.push([q.x, q.y]);
    svg.removeChild(p);
    return pts;
  }
  function bbox(d) { const p = measure(d); const b = p.getBBox(); svg.removeChild(p); return b; }

  /** Hand-drawn polyline: a slow wobble along the normal. */
  function wobbly(d, amp = 0.9) {
    const pts = samples(d, 2);
    const ph1 = rnd() * 6.28, ph2 = rnd() * 6.28;
    return pts.map(([x, y], i) => {
      const a = i > 0 ? pts[i - 1] : pts[Math.min(1, pts.length - 1)];
      let nx = -(y - a[1]), ny = x - a[0];
      const l = Math.hypot(nx, ny) || 1; nx /= l; ny /= l;
      const w = amp * (Math.sin(i * 0.09 + ph1) * 0.6 + Math.sin(i * 0.23 + ph2) * 0.4);
      return [x + nx * w, y + ny * w];
    });
  }
  function polyPath(pts, close) {
    const p = new Path2D();
    pts.forEach(([x, y], i) => (i ? p.lineTo(x, y) : p.moveTo(x, y)));
    if (close) p.closePath();
    return p;
  }
  function ink(d, w = 3.2, color = C.navy, close = false) {
    ctx.save();
    ctx.strokeStyle = color; ctx.lineWidth = w; ctx.lineCap = 'round'; ctx.lineJoin = 'round';
    ctx.stroke(polyPath(wobbly(d), close));
    ctx.restore();
  }
  function fill(d, color) { ctx.fillStyle = color; ctx.fill(new Path2D(d)); }
  function shape(d, color, w = 3.2) { fill(d, color); ink(d, w, C.navy, true); }
  function circle(cx, cy, r) {
    return `M ${cx + r},${cy} A ${r},${r} 0 1 1 ${cx - r},${cy} A ${r},${r} 0 1 1 ${cx + r},${cy} Z`;
  }

  /** Stipple dots inside `d`, densest near the edge that faces away from the light. */
  function stipple(d, o = {}) {
    const dir = o.dir || [0.75, 0.66], reach = o.reach || 54, spacing = o.spacing || 4.2;
    const r = o.r || 1.05, gain = o.gain || 1.9, curve = o.curve || 2.0;
    const path = new Path2D(d);
    const bb = bbox(d);
    const m = ctx.getTransform();
    const inside = (x, y) => { const p = m.transformPoint({ x, y }); return ctx.isPointInPath(path, p.x, p.y); };
    ctx.save();
    ctx.fillStyle = o.color || C.navy;
    for (let y = bb.y; y < bb.y + bb.height; y += spacing) {
      for (let x = bb.x + ((Math.round(y / spacing) % 2) * spacing) / 2; x < bb.x + bb.width; x += spacing) {
        const px = x + (rnd() - 0.5) * 0.8, py = y + (rnd() - 0.5) * 0.8;
        if (!inside(px, py)) continue;
        let k = 0, wsum = 0;
        for (let t = 6; t <= reach; t += 6) {
          const wt = 1 - t / (reach + 6);
          wsum += wt;
          if (!inside(px + dir[0] * t, py + dir[1] * t)) k += wt;
        }
        const prob = Math.pow(Math.min(1, (k / wsum) * gain), curve);
        if (rnd() < prob) { ctx.beginPath(); ctx.arc(px, py, r, 0, 6.2832); ctx.fill(); }
      }
    }
    ctx.restore();
  }

  function sparkle(cx, cy, r, fillColor = null, w = 3) {
    const k = r * 0.18;
    const d = `M ${cx},${cy - r} Q ${cx + k},${cy - k} ${cx + r * 0.62},${cy} Q ${cx + k},${cy + k} ${cx},${cy + r} ` +
      `Q ${cx - k},${cy + k} ${cx - r * 0.62},${cy} Q ${cx - k},${cy - k} ${cx},${cy - r} Z`;
    if (fillColor) fill(d, fillColor);
    ink(d, w, fillColor ? C.navy : C.free, true);
  }
  function plus(cx, cy, r) {
    ink(`M ${cx - r},${cy} L ${cx + r},${cy}`, 2.8, C.free);
    ink(`M ${cx},${cy - r} L ${cx},${cy + r}`, 2.8, C.free);
  }
  function groundShadow(cx, cy, rx, ry) {
    const d = `M ${cx + rx},${cy} A ${rx},${ry} 0 1 1 ${cx - rx},${cy} A ${rx},${ry} 0 1 1 ${cx + rx},${cy} Z`;
    fill(d, C.ground);
    stipple(d, { reach: 14, spacing: 4.4, r: 0.9, gain: 1.4, dir: [0, 1], curve: 1.4, color: '#7FA3C2' });
  }

  /** 5-gallon jug, bottom centre (cx, by), width w, height h, rotated `deg`, raised ribs. */
  function jug(cx, by, w, h, deg = 0, ribs = [0.32, 0.78], empty = false) {
    ctx.save();
    ctx.translate(cx, by); ctx.rotate(deg * Math.PI / 180); ctx.translate(-cx, -by);
    const body0 = empty ? C.pale : C.jug, rib0 = empty ? C.paleDark : C.jugDark;
    const x0 = cx - w / 2, x1 = cx + w / 2, top = by - h;
    const capH = h * 0.075, neckW = w * 0.3, capW = w * 0.36;
    const shoulder = top + h * 0.3, neckBase = top + capH + h * 0.05;
    const body = `M ${x0 + 14},${by} Q ${x0},${by} ${x0},${by - 14} L ${x0},${shoulder} ` +
      `C ${x0},${neckBase + h * 0.05} ${cx - neckW / 2 - w * 0.12},${neckBase + 4} ${cx - neckW / 2},${neckBase} ` +
      `L ${cx - neckW / 2},${top + capH} L ${cx + neckW / 2},${top + capH} L ${cx + neckW / 2},${neckBase} ` +
      `C ${cx + neckW / 2 + w * 0.12},${neckBase + 4} ${x1},${neckBase + h * 0.05} ${x1},${shoulder} ` +
      `L ${x1},${by - 14} Q ${x1},${by} ${x1 - 14},${by} Z`;
    fill(body, body0);
    stipple(body, { reach: 36, spacing: 4.0, r: 0.95, gain: 2.0, dir: [1, 0.2], curve: 1.6 });
    stipple(body, { reach: 20, spacing: 4.2, r: 0.95, gain: 1.6, dir: [0, 1], curve: 1.8 });
    ink(body, 3.2, C.navy, true);
    ribs.forEach((f) => {
      const y = top + h * f;
      const rib = `M ${x0 - 4},${y - 7} Q ${x0 - 6},${y} ${x0 - 4},${y + 7} L ${x1 + 4},${y + 7} Q ${x1 + 6},${y} ${x1 + 4},${y - 7} Z`;
      fill(rib, rib0);
      stipple(rib, { reach: 10, spacing: 3.4, r: 0.9, gain: 1.2, dir: [0, 1], curve: 1 });
      ink(rib, 3, C.navy, true);
    });
    ink(`M ${x0 + 12},${shoulder + 8} L ${x0 + 12},${shoulder + 24}`, 3.4, C.white);
    ink(`M ${x0 + 12},${top + h * 0.5} L ${x0 + 12},${top + h * 0.6}`, 3.4, C.white);
    ink(`M ${cx - neckW / 2 - 6},${neckBase + 10} C ${cx - neckW / 2 - 14},${neckBase + 14} ${x0 + 14},${neckBase + 24} ${x0 + 10},${neckBase + 30}`, 3, C.white);
    shape(`M ${cx - capW / 2},${top + capH} L ${cx - capW / 2},${top + 4} Q ${cx - capW / 2},${top} ${cx - capW / 2 + 4},${top} ` +
      `L ${cx + capW / 2 - 4},${top} Q ${cx + capW / 2},${top} ${cx + capW / 2},${top + 4} L ${cx + capW / 2},${top + capH} Z`, body0, 3);
    ink(`M ${cx - neckW / 2 - 4},${top + capH + 5} L ${cx + neckW / 2 + 4},${top + capH + 5}`, 3);
    ctx.restore();
  }

  /** A soft rounded hand with finger creases; fingers point along `ang` (radians, 0 = right). */
  function mitten(x, y, ang, s = 1, flip = 1) {
    ctx.save();
    ctx.translate(x, y); ctx.rotate(ang); ctx.scale(s, s * flip);
    const hand = 'M -8,-9 C 0,-15 16,-15 22,-8 C 27,-2 27,8 21,12 C 14,17 -2,16 -8,10 C -12,5 -12,-4 -8,-9 Z';
    ctx.fillStyle = C.white; ctx.strokeStyle = C.navy; ctx.lineJoin = 'round'; ctx.lineCap = 'round';
    ctx.fill(new Path2D(hand));
    ctx.lineWidth = 3.2; ctx.stroke(new Path2D(hand));
    ctx.lineWidth = 2.6; ctx.stroke(new Path2D('M 2,-12 C 4,-21 14,-22 16,-15'));
    ctx.lineWidth = 2.2; ctx.stroke(new Path2D('M 12,-1 C 16,-1 19,1 20,4 M 10,6 C 13,6 16,8 16,10'));
    ctx.restore();
  }

  // ---------------------------------------------------------------------------------------------
  // Mascot. Its body is drawn in the "character frame" of scene 1 (body bottom centre 527,670)
  // and placed with {x, y, s, rot}. Limbs are given in the character frame too and mapped with T.
  // ---------------------------------------------------------------------------------------------
  const BODY = 'M 538,272 C 500,300 455,330 425,380 C 395,425 382,470 383,520 ' +
    'C 384,580 410,630 455,655 C 490,672 560,675 600,655 C 650,632 690,590 700,540 ' +
    'C 708,500 700,470 688,440 C 705,440 720,420 716,395 C 712,370 685,360 664,372 ' +
    'C 660,340 652,300 640,270 C 625,232 605,200 572,190 C 545,183 520,196 513,222 ' +
    'C 508,245 518,262 530,268 Z';
  const ANCHOR = [527, 670];

  function placer(pl) {
    const a = (pl.rot || 0) * Math.PI / 180, cs = Math.cos(a), sn = Math.sin(a);
    return (x, y) => {
      const dx = (x - ANCHOR[0]) * pl.s, dy = (y - ANCHOR[1]) * pl.s;
      return [pl.x + dx * cs - dy * sn, pl.y + dx * sn + dy * cs];
    };
  }
  /** Maps every coordinate pair of an absolute M/L/C/Q path through T. */
  function mapPath(d, T) {
    return d.replace(/(-?\d+(?:\.\d+)?),\s*(-?\d+(?:\.\d+)?)/g, (m, x, y) => {
      const [X, Y] = T(parseFloat(x), parseFloat(y));
      return `${X.toFixed(1)},${Y.toFixed(1)}`;
    });
  }

  /**
   * Draws the mascot.
   * pl: {x, y, s, rot} placement of the body anchor.
   * limbs: [{d, w?, world?}] arm/leg centre lines (character frame unless world=true).
   * shoes: [{d, world?}] shoe outlines. hands: [{x, y, ang, s?, flip?, world?}].
   * face: {mouth: 'smile'|'open', look: [dx, dy]}. under(): drawn after the silhouette (e.g. a phone).
   */
  function mascot(pl, limbs, shoes, hands, face = {}, after = null) {
    const T = placer(pl);
    const LW = 3.4;
    const limbPaths = limbs.map((l) => ({ d: l.world ? l.d : mapPath(l.d, T), w: (l.w || 13) * (l.world ? 1 : pl.s) }));
    const shoePaths = shoes.map((sh) => (sh.world ? sh.d : mapPath(sh.d, T)));
    const body = (fn) => {
      ctx.save();
      ctx.translate(pl.x, pl.y); ctx.rotate((pl.rot || 0) * Math.PI / 180); ctx.scale(pl.s, pl.s);
      ctx.translate(-ANCHOR[0], -ANCHOR[1]);
      fn();
      ctx.restore();
    };
    const lw = LW / pl.s;
    // navy pass
    ctx.save();
    ctx.lineCap = 'round'; ctx.lineJoin = 'round'; ctx.strokeStyle = C.navy; ctx.fillStyle = C.navy;
    limbPaths.forEach((l) => { ctx.lineWidth = l.w + 2 * LW; ctx.stroke(polyPath(wobbly(l.d, 0.5))); });
    shoePaths.forEach((d) => { ctx.lineWidth = 2 * LW; const p = polyPath(wobbly(d, 0.4), true); ctx.fill(p); ctx.stroke(p); });
    ctx.restore();
    body(() => {
      ctx.save();
      ctx.lineCap = 'round'; ctx.lineJoin = 'round'; ctx.strokeStyle = C.navy; ctx.fillStyle = C.navy;
      ctx.lineWidth = 2 * lw;
      const p = polyPath(wobbly(BODY, 0.8), true); ctx.fill(p); ctx.stroke(p);
      ctx.restore();
    });
    // white pass
    ctx.save();
    ctx.lineCap = 'round'; ctx.lineJoin = 'round'; ctx.strokeStyle = C.white; ctx.fillStyle = C.white;
    limbPaths.forEach((l) => { ctx.lineWidth = l.w; ctx.stroke(new Path2D(l.d)); });
    shoePaths.forEach((d) => ctx.fill(new Path2D(d)));
    ctx.restore();
    body(() => {
      fill(BODY, C.white);
      stipple(BODY, { reach: 54, spacing: 4.2 / pl.s, r: 1.1 / pl.s, gain: 1.9, curve: 2.2 });
      stipple(BODY, { reach: 24, spacing: 4.2 / pl.s, r: 1.0 / pl.s, gain: 1.5, dir: [-0.3, 1], curve: 2.4 });
      ink('M 668,392 C 676,383 692,386 694,398 C 695,406 690,412 684,414', 3 / pl.s);
      const ball = circle(545, 247, 28);
      fill(ball, C.white);
      stipple(ball, { reach: 22, spacing: 3.6 / pl.s, r: 0.9 / pl.s, gain: 1.6, dir: [0.4, -0.9] });
      ink(ball, LW / pl.s, C.navy, true);
      const look = face.look || [0, 0];
      const eye = (cx, cy, px, py) => {
        shape(circle(cx, cy, 42), C.ring, 3.2 / pl.s);
        shape(circle(cx, cy, 31), C.white, 2.6 / pl.s);
        fill(circle(px + look[0], py + look[1], 25), C.navy);
        fill(circle(px + look[0] + 10, py + look[1] - 8, 11), C.white);
        ink(`M ${cx - 22},${cy - 12} C ${cx - 26},${cy + 2} ${cx - 20},${cy + 16} ${cx - 8},${cy + 22}`, 2.2 / pl.s, C.white);
      };
      eye(455, 466, 463, 472);
      eye(580, 478, 579, 480);
      ink('M 498,500 C 499,508 511,510 513,500', 3 / pl.s);
      if (face.mouth === 'open') {
        const m = 'M 474,520 C 490,526 530,526 546,518 C 544,546 528,560 510,560 C 492,560 476,546 474,520 Z';
        fill(m, C.navy);
        ctx.save(); ctx.clip(new Path2D(m)); fill(circle(511, 562, 18), C.tongue); ctx.restore();
        ink(m, 3 / pl.s, C.navy, true);
      } else {
        ink('M 466,512 C 466,520 472,523 478,522 C 488,536 498,544 512,544 C 526,544 538,536 545,524 C 551,526 556,520 554,512', 3.2 / pl.s);
      }
      ink('M 407,512 L 410,518', 2.4 / pl.s); ink('M 415,510 L 418,516', 2.4 / pl.s); ink('M 423,511 L 425,516', 2.2 / pl.s);
      ink('M 602,528 L 605,534', 2.4 / pl.s); ink('M 610,526 L 613,532', 2.4 / pl.s); ink('M 618,527 L 620,532', 2.2 / pl.s);
    });
    if (after) after(T);
    hands.forEach((h) => {
      const [x, y] = h.world ? [h.x, h.y] : T(h.x, h.y);
      const ang = h.world ? h.ang : h.ang + (pl.rot || 0) * Math.PI / 180;
      mitten(x, y, ang, (h.s || 1.05) * (h.world ? 1 : pl.s / 1), h.flip || 1);
    });
    return T;
  }

  function begin() {
    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    if (opts.bg) { ctx.fillStyle = opts.bg; ctx.fillRect(0, 0, canvas.width, canvas.height); }
    ctx.setTransform(S, 0, 0, S, 0, 0);
  }

  return { ctx, C, rnd, ink, fill, shape, circle, stipple, sparkle, plus, groundShadow, jug, mitten,
    mascot, mapPath, placer, begin };
}
