// Drawing kit for the H2OK onboarding scenes. Runs in a browser canvas (see render_scene.js).
// Coordinates are in a 1024 x 1024 design space. The mascot body, its ball and its halftone dots
// come from the traced scene-1 reference (scenes/body.json), so every scene uses the same sprite.
/* exported makeKit */

/** Builds the drawing helpers for one canvas. */
function makeKit(canvas, opts, BODY) {
  const S = canvas.width / 1024;
  const ctx = canvas.getContext('2d');
  const C = {
    navy: '#0E212F', white: '#FFFFFF', ocean: '#016895', face: '#0F6896', jug: '#5EAFDC',
    jugDark: '#4A9CCB', pale: '#D6EBF8', paleDark: '#BCDCF0', teal: '#8EEDE9', scooter: '#5BBFB5',
    seat: '#1F3B57', tire: '#33465A', hub: '#C9D3DD', ground: '#CFE6F2', wood: '#E7EEF4',
    free: opts.night ? '#D3E9F8' : '#0E212F',
  };
  const LW = 3.8;

  const svgNS = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(svgNS, 'svg');
  document.body.appendChild(svg);
  function measure(d) { const p = document.createElementNS(svgNS, 'path'); p.setAttribute('d', d); svg.appendChild(p); return p; }
  function samples(d, step = 1.5) {
    const p = measure(d); const len = p.getTotalLength(); const pts = [];
    for (let s = 0; s <= len; s += step) { const q = p.getPointAtLength(s); pts.push([q.x, q.y]); }
    const q = p.getPointAtLength(len); pts.push([q.x, q.y]); svg.removeChild(p); return pts;
  }
  function bbox(d) { const p = measure(d); const b = p.getBBox(); svg.removeChild(p); return b; }

  function fill(d, color) { ctx.fillStyle = color; ctx.fill(new Path2D(d)); }
  function ink(d, w = LW, color = C.navy) {
    ctx.save(); ctx.strokeStyle = color; ctx.lineWidth = w; ctx.lineCap = 'round'; ctx.lineJoin = 'round';
    ctx.stroke(new Path2D(d)); ctx.restore();
  }
  function shape(d, color, w = LW) { fill(d, color); ink(d, w); }
  const circle = (cx, cy, r) => `M ${cx + r},${cy} A ${r},${r} 0 1 1 ${cx - r},${cy} A ${r},${r} 0 1 1 ${cx + r},${cy} Z`;
  const through = (p0, m, p1) => [2 * m[0] - (p0[0] + p1[0]) / 2, 2 * m[1] - (p0[1] + p1[1]) / 2];
  const curve = (p0, m, p1) => { const c = through(p0, m, p1); return `M ${p0[0]},${p0[1]} Q ${c[0]},${c[1]} ${p1[0]},${p1[1]}`; };

  /**
   * Halftone inside `d`: a regular hex grid (pitch 5) whose dot size grows toward the edge that
   * faces away from the light (lower right), the same look as the traced mascot.
   */
  function halftone(d, o = {}) {
    const dir = o.dir || [0.75, 0.66], reach = o.reach || 54, rmax = o.rmax || 1.5, pitch = o.pitch || 5;
    const gain = o.gain || 1.6, curveK = o.curve || 1.3, rmin = 0.42;
    const path = new Path2D(d); const bb = bbox(d); const m = ctx.getTransform();
    const inside = (x, y) => { const p = m.transformPoint({ x, y }); return ctx.isPointInPath(path, p.x, p.y); };
    ctx.save(); ctx.fillStyle = o.color || C.navy;
    const dy = pitch * Math.sqrt(3) / 2;
    for (let row = Math.floor(bb.y / dy); row * dy < bb.y + bb.height; row++) {
      const y = row * dy;
      for (let x = Math.floor(bb.x / pitch) * pitch + ((row % 2) ? pitch / 2 : 0); x < bb.x + bb.width; x += pitch) {
        if (!inside(x, y)) continue;
        let k = 0, wsum = 0;
        for (let t = 6; t <= reach; t += 6) { const wt = 1 - t / (reach + 6); wsum += wt; if (!inside(x + dir[0] * t, y + dir[1] * t)) k += wt; }
        const v = Math.pow(Math.min(1, (k / wsum) * gain), curveK);
        const r = rmax * Math.sqrt(v);
        if (r >= rmin) { ctx.beginPath(); ctx.arc(x, y, r, 0, 6.2832); ctx.fill(); }
      }
    }
    ctx.restore();
  }

  function sparkle(cx, cy, r, fillColor = null) {
    const k = r * 0.18;
    const d = `M ${cx},${cy - r} Q ${cx + k},${cy - k} ${cx + r * 0.62},${cy} Q ${cx + k},${cy + k} ${cx},${cy + r} ` +
      `Q ${cx - k},${cy + k} ${cx - r * 0.62},${cy} Q ${cx - k},${cy - k} ${cx},${cy - r} Z`;
    if (fillColor) fill(d, fillColor);
    ink(d, 3.4, fillColor ? C.navy : C.free);
  }
  function plus(cx, cy, r) { ink(`M ${cx - r},${cy} L ${cx + r},${cy} M ${cx},${cy - r} L ${cx},${cy + r}`, 3, C.free); }
  function groundShadow(cx, cy, rx, ry, dotsOnly = false) {
    const d = `M ${cx + rx},${cy} A ${rx},${ry} 0 1 1 ${cx - rx},${cy} A ${rx},${ry} 0 1 1 ${cx + rx},${cy} Z`;
    if (dotsOnly) { halftone(d, { dir: [0, 1], reach: 30, rmax: 1.3, gain: 1.0, curve: 0.8 }); return; }
    fill(d, C.ground);
    halftone(d, { dir: [0, 1], reach: 18, rmax: 1.3, gain: 1.2, color: '#7FA3C2' });
  }

  /** 5-gallon jug, bottom centre (cx, by), size w x h, rotated `deg`, with raised ribs. */
  function jug(cx, by, w, h, deg = 0, empty = false, ribs = [0.3, 0.78]) {
    ctx.save(); ctx.translate(cx, by); ctx.rotate(deg * Math.PI / 180); ctx.translate(-cx, -by);
    const body0 = empty ? C.pale : C.jug, rib0 = empty ? C.paleDark : C.jugDark;
    const x0 = cx - w / 2, x1 = cx + w / 2, top = by - h;
    const capH = h * 0.075, neckW = w * 0.3, capW = w * 0.36;
    const shoulder = top + h * 0.3, neckBase = top + capH + h * 0.05;
    const body = `M ${x0 + 12},${by} Q ${x0},${by} ${x0},${by - 12} L ${x0},${shoulder} ` +
      `C ${x0},${neckBase + h * 0.05} ${cx - neckW / 2 - w * 0.12},${neckBase + 4} ${cx - neckW / 2},${neckBase} ` +
      `L ${cx - neckW / 2},${top + capH} L ${cx + neckW / 2},${top + capH} L ${cx + neckW / 2},${neckBase} ` +
      `C ${cx + neckW / 2 + w * 0.12},${neckBase + 4} ${x1},${neckBase + h * 0.05} ${x1},${shoulder} ` +
      `L ${x1},${by - 12} Q ${x1},${by} ${x1 - 12},${by} Z`;
    fill(body, body0);
    halftone(body, { dir: [1, 0.15], reach: 30, rmax: 1.35, gain: 1.6 });
    halftone(body, { dir: [0, 1], reach: 18, rmax: 1.2, gain: 1.4 });
    ink(body, 3.4);
    ribs.forEach((f) => {
      const y = top + h * f;
      const rib = `M ${x0 - 4},${y - 7} Q ${x0 - 6},${y} ${x0 - 4},${y + 7} L ${x1 + 4},${y + 7} Q ${x1 + 6},${y} ${x1 + 4},${y - 7} Z`;
      fill(rib, rib0); halftone(rib, { dir: [0, 1], reach: 12, rmax: 1.1, gain: 1.2 }); ink(rib, 3.2);
    });
    ink(`M ${x0 + 11},${shoulder + 8} L ${x0 + 11},${shoulder + 22}`, 3.4, C.white);
    ink(`M ${x0 + 11},${top + h * 0.5} L ${x0 + 11},${top + h * 0.6}`, 3.4, C.white);
    ink(`M ${cx - neckW / 2 - 6},${neckBase + 10} C ${cx - neckW / 2 - 14},${neckBase + 14} ${x0 + 14},${neckBase + 22} ${x0 + 10},${neckBase + 28}`, 3, C.white);
    shape(`M ${cx - capW / 2},${top + capH} L ${cx - capW / 2},${top + 4} Q ${cx - capW / 2},${top} ${cx - capW / 2 + 4},${top} ` +
      `L ${cx + capW / 2 - 4},${top} Q ${cx + capW / 2},${top} ${cx + capW / 2},${top + 4} L ${cx + capW / 2},${top + capH} Z`, body0, 3.2);
    ink(`M ${cx - neckW / 2 - 4},${top + capH + 5} L ${cx + neckW / 2 + 4},${top + capH + 5}`, 3.2);
    ctx.restore();
  }

  /** Soft rounded hand like the reference: a palm with a thumb bump and one finger crease. */
  function mitten(x, y, ang, s = 1, flip = 1, pose = 'open') {
    if (pose === 'wrap') { wrapHand(x, y, s, flip); return; }
    ctx.save(); ctx.translate(x, y); ctx.rotate(ang); ctx.scale(s, s * flip);
    const hand = pose === 'grip'
      ? 'M -8,-10 C 2,-15 15,-13 19,-6 C 23,1 22,9 16,12 C 9,16 -3,14 -8,9 C -12,4 -12,-5 -8,-10 Z'
      : 'M -8,-9 C 0,-15 16,-15 22,-8 C 27,-2 27,8 21,12 C 14,17 -2,16 -8,10 C -12,5 -12,-4 -8,-9 Z';
    ctx.fillStyle = C.white; ctx.strokeStyle = C.navy; ctx.lineJoin = 'round'; ctx.lineCap = 'round';
    ctx.fill(new Path2D(hand)); ctx.lineWidth = 3.4; ctx.stroke(new Path2D(hand));
    ctx.lineWidth = 2.8; ctx.stroke(new Path2D('M 2,-12 C 4,-21 14,-22 16,-15'));
    ctx.lineWidth = 2.4; ctx.stroke(new Path2D(pose === 'grip' ? 'M 8,-2 C 12,-2 15,0 16,3 M 6,5 C 9,5 12,7 12,9' : 'M 12,-1 C 16,-1 19,1 20,4'));
    ctx.restore();
  }

  /**
   * A hand wrapped over a handlebar, seen from the side: knuckles up, fingers curled down in front
   * of the bar (toward -x), thumb on top. (x, y) is the wrist on the +x side.
   */
  function wrapHand(x, y, s = 1, flip = 1) {
    ctx.save(); ctx.translate(x, y); ctx.scale(s * flip, s);
    const hand = 'M 0,-14 C -10,-20 -30,-20 -38,-10 C -44,-2 -42,10 -34,15 C -26,20 -10,20 -2,14 C 4,9 5,-8 0,-14 Z';
    fill(hand, C.white);
    halftone(hand, { dir: [0.3, 1], reach: 12, rmax: 1.1, gain: 1.3 });
    ink(hand, 3.4);
    ink('M -30,-2 C -26,2 -26,10 -29,15 M -21,0 C -17,4 -17,12 -20,18 M -12,1 C -8,5 -8,12 -11,17', 2.6);
    ink('M -14,-17 C -10,-24 0,-23 2,-15', 2.8);
    ctx.restore();
  }

  /** Small rounded shoe; ankle at (x, y), toe toward `toe` (-1 left, 1 right). */
  function shoe(x, y, toe, ang = 0) {
    ctx.save(); ctx.translate(x, y); ctx.rotate(ang); ctx.scale(toe, 1);
    const d = 'M -8,-6 C 4,-9 24,-8 32,0 C 37,6 33,12 24,12 L -4,12 C -12,12 -15,-2 -8,-6 Z';
    fill(d, C.white);
    halftone(d, { dir: [0, 1], reach: 10, rmax: 1.1, gain: 1.3 });
    ink(d, 3.4);
    ctx.restore();
  }

  /** A noodle limb drawn like the reference: white tube with two outline edges, open at the root. */
  function limb(d, w = 13) {
    const pts = samples(d, 1.2);
    const off = (sgn) => pts.map(([x, y], i) => {
      const a = pts[Math.max(0, i - 1)], b = pts[Math.min(pts.length - 1, i + 1)];
      let nx = -(b[1] - a[1]), ny = b[0] - a[0]; const l = Math.hypot(nx, ny) || 1; nx /= l; ny /= l;
      return [x + sgn * nx * (w / 2 + LW / 2 - 0.5), y + sgn * ny * (w / 2 + LW / 2 - 0.5)];
    });
    const line = (p) => p.map(([x, y], i) => `${i ? 'L' : 'M'} ${x.toFixed(1)},${y.toFixed(1)}`).join(' ');
    ctx.save();
    ctx.strokeStyle = C.white; ctx.lineWidth = w + 1; ctx.lineCap = 'butt'; ctx.lineJoin = 'round';
    ctx.stroke(new Path2D(d)); ctx.restore();
    // shading strip along the lower edge
    const lower = off(1), upper = off(-1);
    ctx.save(); ctx.clip(new Path2D(line(upper) + ' ' + line(lower.slice().reverse()).replace(/^M/, 'L') + ' Z'));
    halftone(line(lower) + ' ' + line(pts.slice().reverse()).replace(/^M/, 'L') + ' Z', { dir: [0.3, 1], reach: 7, rmax: 0.95, gain: 1.1, curve: 1.6 });
    ctx.restore();
    ink(line(upper), LW); ink(line(lower), LW);
  }

  /**
   * Removes the seam where a limb meets its hand or shoe: repaints the limb's white core across
   * the joint so the limb's two edge lines flow straight into the hand/shoe outline.
   */
  function seam(limbD, w, cx, cy, r) {
    ctx.save();
    ctx.beginPath(); ctx.arc(cx, cy, r, 0, 6.2832); ctx.clip();
    ctx.strokeStyle = C.white; ctx.lineWidth = w; ctx.lineCap = 'butt'; ctx.lineJoin = 'round';
    ctx.stroke(new Path2D(limbD));
    ctx.restore();
  }

  // ---------------------------------------------------------------------------------------------
  // Mascot: the traced body placed with {x, y, s, rot} (anchor = body bottom centre 527,670).
  // ---------------------------------------------------------------------------------------------
  const ANCHOR = [527, 670];
  function placer(pl) {
    const a = (pl.rot || 0) * Math.PI / 180, cs = Math.cos(a), sn = Math.sin(a);
    return (x, y) => { const dx = (x - ANCHOR[0]) * pl.s, dy = (y - ANCHOR[1]) * pl.s; return [pl.x + dx * cs - dy * sn, pl.y + dx * sn + dy * cs]; };
  }
  /**
   * pl: placement. back/front: limbs [{d, w?}] in scene coordinates (back = behind the body).
   * hands: [{x, y, ang, s?, flip?, pose?}] in scene coordinates. shoes: [{x, y, toe, ang?}].
   * face: {mouth?} (the icon face, tilted along the body axis).
   */
  function mascot(pl, { back = [], front = [], hands = [], shoes = [], face = {} } = {}) {
    back.forEach((l) => limb(l.d, l.w || 13));
    shoes.forEach((sh) => { shoe(sh.x, sh.y, sh.toe, sh.ang || 0); if (sh.leg) seam(sh.leg, 13, sh.x, sh.y - 2, 13); });
    ctx.save();
    ctx.translate(pl.x, pl.y); ctx.rotate((pl.rot || 0) * Math.PI / 180); ctx.scale(pl.s, pl.s); ctx.translate(-ANCHOR[0], -ANCHOR[1]);
    const lw = LW / pl.s;
    ctx.save(); ctx.strokeStyle = C.navy; ctx.lineWidth = 2 * lw; ctx.lineJoin = 'round';
    ctx.stroke(new Path2D(BODY.d)); ctx.restore();
    fill(BODY.d, C.white);
    ctx.fillStyle = C.navy;
    BODY.dots.forEach(([x, y, r]) => { ctx.beginPath(); ctx.arc(x, y, r, 0, 6.2832); ctx.fill(); });
    const [bx, by, br] = BODY.ball;
    fill(circle(bx, by, br), C.white);
    halftone(circle(bx, by, br), { dir: [0.4, -0.9], reach: 22, rmax: 1.4, gain: 1.5 });
    ink(circle(bx, by, br), lw * 0.95);
    // icon face, tilted along the body axis (base 527,670 -> tip 572,190)
    const tilt = Math.atan2(572 - 527, 670 - 190), D = 128, L = [452, 468];
    const R = [L[0] + D * Math.cos(tilt), L[1] + D * Math.sin(tilt)];
    const dot = (x, y, r, col) => { ctx.fillStyle = col; ctx.beginPath(); ctx.arc(x, y, r, 0, 6.2832); ctx.fill(); };
    const eye = ([x, y], Rr, pu, hi) => { dot(x, y, Rr, C.face); dot(x, y, Rr * 0.85, C.white); dot(x + pu[0] * Rr, y + pu[1] * Rr, pu[2] * Rr, C.face); dot(x + hi[0] * Rr, y + hi[1] * Rr, hi[2] * Rr, C.white); };
    eye(L, 0.354 * D, [-0.003, -0.187, 0.695], [0.248, -0.538, 0.237]);
    eye(R, 0.332 * D, [-0.088, -0.157, 0.733], [0.136, -0.525, 0.252]);
    const ux = Math.cos(tilt), uy = Math.sin(tilt);
    const mx = L[0] + ux * 0.514 * D - uy * 0.121 * D, my = L[1] + uy * 0.514 * D + ux * 0.121 * D;
    ctx.save(); ctx.strokeStyle = C.face; ctx.lineWidth = 0.044 * D; ctx.lineCap = 'round';
    ctx.beginPath();
    if (face.mouth === 'open') {
      ctx.restore();
      const m = `M ${mx - 18},${my - 4} Q ${mx},${my + 1} ${mx + 18},${my - 4} Q ${mx + 16},${my + 20} ${mx},${my + 21} Q ${mx - 16},${my + 20} ${mx - 18},${my - 4} Z`;
      fill(m, C.face);
    } else {
      ctx.arc(mx, my, 0.083 * D, tilt - 13 * Math.PI / 180, tilt + 158 * Math.PI / 180); ctx.stroke(); ctx.restore();
    }
    ctx.restore();
    front.forEach((l) => limb(l.d, l.w || 13));
    hands.forEach((h) => {
      mitten(h.x, h.y, h.ang, h.s || 1.05, h.flip || 1, h.pose || 'open');
      if (h.arm) seam(h.arm, 13, h.x, h.y, 17 * (h.s || 1.05));
    });
    return placer(pl);
  }

  /** Draws traced layers (from trace_reference.py) in the 1024 design space. */
  function drawTraced(data) {
    const fp = (d, color) => { if (d) { ctx.fillStyle = color; ctx.fill(new Path2D(d), 'evenodd'); } };
    if (!data.noBlob) fp(data.blob.d, data.blob.color);
    fp(data.objects, C.white);
    data.fills.forEach((f) => fp(f.d, f.color));
    ctx.fillStyle = C.navy;
    data.dots.forEach(([x, y, r]) => { ctx.beginPath(); ctx.arc(x, y, Math.max(0.8, r), 0, 6.2832); ctx.fill(); });
    fp(data.ink, C.navy);
    fp(data.free, C.free);
  }

  function begin() {
    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    if (opts.bg) { ctx.fillStyle = opts.bg; ctx.fillRect(0, 0, canvas.width, canvas.height); }
    ctx.setTransform(S, 0, 0, S, 0, 0);
  }

  return { ctx, C, LW, fill, ink, shape, circle, curve, through, halftone, sparkle, plus, groundShadow, jug,
    mitten, shoe, limb, mascot, placer, begin, drawTraced };
}
