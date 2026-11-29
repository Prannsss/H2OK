// Onboarding scenes 2 and 3, drawn with the kit in lib.js and the traced mascot body.
/* exported SCENES */

const SCENES = {
  /** Scene 2 from the scooter reference: traced scooter, our mascot riding it. */
  ride(k, extra) {
    const { C, fill, ink, shape, circle, curve } = k;
    const layout = extra.track_layout, bg = extra.track_bg;
    k.begin();
    fill(layout.blob, C.ocean);
    k.groundShadow(548, 694, 158, 12, true);
    k.drawTraced(bg);
    // handlebar (it sat under the original hands)
    ink('M 352,463 L 516,497', 12); ink('M 352,463 L 516,497', 5, C.hub);
    fill(circle(352, 463, 7), C.navy);

    // mascot seated on the scooter, leaning slightly forward
    const pl = { x: 540, y: 552, s: 0.66, rot: -6 };
    const T = k.placer(pl);
    // wrists on the +x side of each hand; the hands wrap the grips at (400,468) and (500,490)
    const wristL = [414, 470], wristR = [516, 492];
    const armL = curve(T(402, 548), [430, 500], wristL);
    const armR = curve(T(452, 612), [512, 548], wristR);
    const ankleA = [482, 620], ankleB = [534, 622];
    const legA = curve(T(470, 650), [470, 596], ankleA), legB = curve(T(560, 658), [542, 598], ankleB);
    k.mascot(pl, {
      back: [{ d: legA }, { d: legB }, { d: armL }],
      front: [{ d: armR }],
      shoes: [{ x: ankleA[0], y: ankleA[1], toe: -1, leg: legA }, { x: ankleB[0], y: ankleB[1], toe: -1, leg: legB }],
      hands: [
        { x: wristL[0], y: wristL[1], ang: 0, s: 1.05, pose: 'wrap', arm: armL },
        { x: wristR[0], y: wristR[1], ang: 0, s: 1.1, pose: 'wrap', arm: armR },
      ],
    });

    // route checkpoints (measured from the reference)
    const blue = '#0F82BF';
    layout.checks.slice(0, 2).forEach(([x, y]) => {
      shape(circle(x, y, 35), blue, 3.8);
      ink(`M ${x - 14},${y + 1} L ${x - 4},${y + 11} L ${x + 15},${y - 9}`, 6.5, C.white);
    });
    const [dx, dy] = layout.checks[2];
    shape(circle(dx, dy, 34), C.white, 3.8);
    fill(circle(dx, dy, 18), blue);
  },

  /** Scene 2, "Always know where your water is": riding a scooter with a jug, route below. */
  track(k) {
    const { C, fill, ink, shape, circle, curve, halftone } = k;
    k.begin();
    fill('M 214,520 C 196,398 296,292 430,282 C 546,272 622,222 724,258 C 830,296 852,416 812,520 ' +
      'C 780,604 706,650 584,656 C 448,662 232,642 214,520 Z', C.ocean);
    k.sparkle(176, 236, 30); k.plus(214, 272, 9);
    k.sparkle(884, 318, 20, C.teal);
    k.sparkle(122, 640, 16);
    k.groundShadow(505, 798, 300, 15);

    // scooter (facing left)
    const wheel = (cx) => {
      fill(circle(cx, 742, 50), C.tire); ink(circle(cx, 742, 50), 3.6);
      shape(circle(cx, 742, 21), C.hub, 3.2); fill(circle(cx, 742, 6), C.navy);
    };
    wheel(300); wheel(690);
    const cowl = 'M 520,700 C 520,640 560,610 640,606 L 722,606 C 782,608 816,650 816,700 L 816,712 ' +
      'C 816,722 806,726 796,726 L 752,726 C 748,694 722,676 690,676 C 658,676 632,694 628,726 L 540,726 C 528,726 520,716 520,700 Z';
    fill(cowl, C.scooter); halftone(cowl, { reach: 40, rmax: 1.5, gain: 1.6 }); ink(cowl);
    ink('M 560,640 C 600,624 660,622 720,630', 3.4, C.white);
    shape('M 540,612 C 540,592 570,584 610,584 L 724,586 C 752,588 756,610 738,616 L 556,618 C 546,618 540,616 540,612 Z', C.seat);
    shape('M 400,708 L 560,708 L 560,728 L 400,728 Z', C.scooter);
    const shield = 'M 396,728 C 380,680 372,620 380,560 C 384,532 400,518 422,518 C 444,518 456,534 452,560 C 446,612 452,670 472,708 L 472,728 Z';
    fill(shield, C.scooter); halftone(shield, { reach: 30, rmax: 1.5, gain: 1.6 }); ink(shield);
    ink('M 396,600 C 394,580 396,560 404,546', 3.4, C.white);
    const fender = 'M 234,742 C 236,690 288,666 336,670 C 374,674 398,700 400,742 L 380,742 C 376,712 356,692 318,692 C 280,692 256,712 254,742 Z';
    fill(fender, C.scooter); halftone(fender, { reach: 20, rmax: 1.3, gain: 1.5 }); ink(fender);
    // rack, crate and jug
    shape('M 730,606 L 836,606 L 836,616 L 730,616 Z', C.navy, 2.6);
    k.jug(782, 604, 80, 150, 6);
    const crate = 'M 726,566 L 840,566 L 836,606 L 730,606 Z';
    fill(crate, C.wood); halftone(crate, { reach: 20, rmax: 1.2, gain: 1.4 }); ink(crate);
    ink('M 728,586 L 838,586', 3);
    // steering column, headlight and handlebar
    ink('M 424,522 L 414,452', 14); ink('M 424,522 L 414,452', 7, C.scooter);
    shape(circle(404, 484, 12), C.white, 3.2);
    ink('M 366,452 L 470,444', 12); ink('M 366,452 L 470,444', 5, C.hub);

    // mascot sitting on the seat, hands on the grips, feet on the floorboard
    const pl = { x: 612, y: 604, s: 0.72, rot: -6 };
    const T = k.placer(pl);
    const gripA = [378, 448], gripB = [456, 442];
    const legA = [T(470, 640), [492, 596], [458, 694]], legB = [T(545, 652), [548, 606], [520, 698]];
    const legDA = curve(...legA), legDB = curve(...legB);
    const armB = curve(T(430, 520), [470, 470], gripB), armA = curve(T(440, 600), [430, 500], gripA);
    k.mascot(pl, {
      back: [{ d: legDA }, { d: legDB }, { d: armB }],
      front: [{ d: armA }],
      shoes: [{ x: legA[2][0], y: legA[2][1], toe: -1, leg: legDA }, { x: legB[2][0], y: legB[2][1], toe: -1, leg: legDB }],
      hands: [
        { x: gripB[0] - 2, y: gripB[1] + 2, ang: -Math.PI / 2 - 0.2, s: 1.0, pose: 'grip', arm: armB },
        { x: gripA[0] - 2, y: gripA[1] + 2, ang: -Math.PI / 2 - 0.3, s: 1.0, pose: 'grip', arm: armA },
      ],
    });

    // speed lines and the route with two reached checkpoints and the destination
    ink('M 846,640 L 902,640 M 856,668 L 926,668 M 842,696 L 890,696', 3.4, C.free);
    ctx_dash(k, 'M 176,862 C 300,912 470,916 600,868 C 700,832 792,806 862,778', [14, 12]);
    [[288, 892], [566, 878]].forEach(([x, y]) => {
      shape(circle(x, y, 22), C.ocean, 3.6);
      ink(`M ${x - 9},${y} L ${x - 2},${y + 7} L ${x + 10},${y - 6}`, 4.4, C.white);
    });
    shape(circle(866, 774, 22), C.white, 3.6); fill(circle(866, 774, 10), C.ocean);
  },

  /** Scene 3, "No more carrying empties": waving by the gate, empty jugs out, schedule above. */
  schedule(k) {
    const { C, fill, ink, shape, circle, curve, halftone } = k;
    k.begin();
    fill('M 152,560 C 132,420 232,330 362,340 C 472,350 522,420 642,410 C 762,400 872,440 872,560 ' +
      'C 872,680 762,722 602,722 C 432,722 282,742 202,702 C 162,682 156,620 152,560 Z', C.ocean);
    k.sparkle(150, 236, 30); k.plus(190, 272, 9);
    k.sparkle(888, 250, 20, C.teal);
    k.groundShadow(520, 846, 390, 20);

    // calendar (no text) and clock
    const cal = 'M 560,302 L 726,302 Q 738,302 738,314 L 738,446 Q 738,458 726,458 L 560,458 Q 548,458 548,446 L 548,314 Q 548,302 560,302 Z';
    fill(cal, C.white); halftone(cal, { reach: 24, rmax: 1.2, gain: 1.2 });
    k.ctx.save(); k.ctx.clip(new Path2D(cal)); fill('M 540,296 L 746,296 L 746,342 L 540,342 Z', C.face); k.ctx.restore();
    ink(cal); ink('M 548,342 L 738,342', 3.4);
    ink('M 594,288 L 594,316 M 692,288 L 692,316', 6);
    for (let r = 0; r < 3; r++) {
      for (let c = 0; c < 5; c++) {
        const x = 576 + c * 34, y = 364 + r * 32;
        if ((r === 0 && c === 3) || (r === 2 && c === 1)) {
          shape(circle(x, y, 11), C.teal, 3);
        } else {
          fill(circle(x, y, 4), '#9DB4CB');
        }
      }
    }
    const clockD = circle(818, 392, 46);
    fill(clockD, C.white); halftone(clockD, { reach: 24, rmax: 1.2, gain: 1.4 }); ink(clockD);
    ink(circle(818, 392, 36), 2.4, C.hub);
    ink('M 818,392 L 818,362 M 818,392 L 840,402', 4.2); fill(circle(818, 392, 5), C.face);

    // fence with an arched teal gate
    const base = 846;
    const picket = (x) => {
      const d = `M ${x},${base} L ${x},${base - 166} L ${x + 17},${base - 190} L ${x + 34},${base - 166} L ${x + 34},${base} Z`;
      fill(d, C.white); halftone(d, { dir: [1, 0.2], reach: 18, rmax: 1.3, gain: 1.6 }); ink(d);
    };
    const rail = (y) => { const d = `M 520,${y} L 900,${y} L 900,${y + 18} L 520,${y + 18} Z`; fill(d, C.white); halftone(d, { dir: [0, 1], reach: 12, rmax: 1.1 }); ink(d); };
    rail(base - 132); rail(base - 62);
    [528, 572, 808, 852].forEach(picket);
    const gx0 = 616, gx1 = 784, gTop = base - 262;
    const gate = `M ${gx0},${base} L ${gx0},${gTop + 84} A 84,84 0 0 1 ${gx1},${gTop + 84} L ${gx1},${base} Z`;
    fill(gate, C.scooter); halftone(gate, { reach: 40, rmax: 1.5, gain: 1.5 });
    for (let i = 1; i < 4; i++) ink(`M ${gx0 + i * 42},${gTop + 10} L ${gx0 + i * 42},${base}`, 3.2);
    ink(gate);
    ink(`M ${gx0 + 6},${gTop + 120} L ${gx0 + 62},${gTop + 120} M ${gx0 + 6},${base - 56} L ${gx0 + 62},${base - 56}`, 7);
    shape(circle(gx1 - 22, base - 126, 8), C.face, 3);
    // empty jugs set out by the gate
    k.jug(594, 852, 82, 132, 0, true);
    k.jug(812, 852, 82, 132, 0, true);

    // mascot waving with one hand on the hip
    const pl = { x: 330, y: 712, s: 0.8, rot: 2 };
    const T = k.placer(pl);
    const ankleA = [282, 826], ankleB = [384, 828];
    const hipLoop = (x, y) => T(x, y);
    const legDA = curve(T(480, 650), [286, 778], ankleA), legDB = curve(T(570, 655), [378, 778], ankleB);
    const wave = curve(T(400, 560), [170, 520], [168, 408]);
    const hip = `M ${hipLoop(668, 536).join(',')} C ${hipLoop(722, 552).join(',')} ${hipLoop(744, 594).join(',')} ${hipLoop(728, 622).join(',')} C ${hipLoop(716, 644).join(',')} ${hipLoop(692, 654).join(',')} ${hipLoop(670, 658).join(',')}`;
    k.mascot(pl, {
      back: [{ d: legDA }, { d: legDB }, { d: wave }],
      front: [{ d: hip }],
      shoes: [{ x: ankleA[0], y: ankleA[1], toe: -1, leg: legDA }, { x: ankleB[0], y: ankleB[1], toe: 1, leg: legDB }],
      hands: [
        { x: 168, y: 410, ang: -Math.PI / 2 - 0.15, s: 1.1, arm: wave },
        { x: hipLoop(670, 658)[0], y: hipLoop(670, 658)[1], ang: Math.PI - 0.6, s: 1.0, flip: -1, pose: 'grip', arm: hip },
      ],
      face: { mouth: 'open' },
    });
    ink('M 132,390 L 116,380 M 136,370 L 124,354 M 154,356 L 150,338', 3.4, C.free);
  },
};

/** Dashed line in the "free" colour (route paths). */
function ctx_dash(k, d, dash) {
  const c = k.ctx;
  c.save(); c.setLineDash(dash); c.strokeStyle = k.C.free; c.lineWidth = 4; c.lineCap = 'round';
  c.stroke(new Path2D(d)); c.restore();
}
