"""Builds the four onboarding scenes as SVG files."""
import sys

sys.path.insert(0, '.')
from mascot import (Svg, Arm, Leg, ground_shadow, stroke, character, jug, phone, sparkle, plus, blob, droplet, outlined,
                    default_arms, NAVY, WHITE, TINT, GROUND, TEAL, SKY, OCEAN, PALE, BLOB, f, halftone)


TINT2 = '#E6EDF5'

# Colour of free-standing strokes (plus signs, motion marks, speed lines, route). Night variants
# use a light colour so these stay visible on dark surfaces.
FREE = NAVY


class Placer:
    """Maps character-local sheet units to world units."""

    def __init__(self, x, y, s):
        self.x, self.y, self.s = x, y, s

    def __call__(self, lx, ly):
        return self.x + (lx - 320) * self.s, self.y + (ly - 905) * self.s


def motion_marks(cx, cy, r, a0, a1, n=3, lw=6):
    color = FREE
    import math
    out = []
    for i in range(n):
        a = math.radians(a0 + (a1 - a0) * i / max(1, n - 1))
        x1, y1 = cx + r * math.cos(a), cy + r * math.sin(a)
        x2, y2 = cx + (r + 26) * math.cos(a), cy + (r + 26) * math.sin(a)
        out.append(f'<line x1="{f(x1)}" y1="{f(y1)}" x2="{f(x2)}" y2="{f(y2)}" stroke="{color}" '
                   f'stroke-width="{lw}" stroke-linecap="round"/>')
    return ''.join(out)


def scene_order():
    s = Svg()
    P = Placer(400, 862, 0.6)
    s.add(blob('M 250,330 C 300,200 470,170 590,230 C 720,290 790,250 800,380 '
               'C 810,520 760,640 640,700 C 520,760 330,770 250,690 C 170,610 200,450 250,330 Z'))
    s.add(ground_shadow(s, 560, 866, 330, 20))
    js = 0.68
    s.add(jug(s, 712, 862, js))
    s.add(jug(s, 834, 862, js))
    s.add(jug(s, 773, 862 - 265 * js - 2, js))
    lean = -8
    wx, wy = P(-6, 330)
    s.add(phone(wx - 6, wy - 94, 104, 186, -12))
    arms = [Arm((112, 540), (-20, 470), (-6, 330), -6, hand='grip', hand_scale=1.4),
            Arm((536, 520), (660, 560), (560, 612), -118, mirror=True, hand='fist', hand_scale=1.4)]
    legs = [Leg((262, 600), (196, 760), (164, 868), -1),
            Leg((384, 600), (446, 760), (474, 868), 1)]
    s.add(character(s, P.x, P.y, P.s, arms=arms, legs=legs, lean=lean, ground=False))
    s.add(sparkle(175, 250, 30))
    s.add(plus(222, 205, 11, color=FREE))
    s.add(sparkle(860, 300, 26, TEAL))
    s.add(sparkle(160, 660, 22))
    return s


def scooter(s):
    """Vespa-style scooter facing left; returns nothing, draws into s."""
    TEAL_D = '#4FC9BE'
    g = []
    # wheels
    for wx in (322, 652):
        g.append(f'<circle cx="{wx}" cy="770" r="48" fill="{NAVY}"/>')
        g.append(f'<circle cx="{wx}" cy="770" r="22" fill="#C9D6E3" stroke="{NAVY}" stroke-width="6"/>')
        g.append(f'<circle cx="{wx}" cy="770" r="6" fill="{NAVY}"/>')
    # floorboard
    g.append(outlined('M 392,724 L 548,724 L 548,752 L 392,752 Z', TEAL_D, 8))
    # rear body over the back wheel
    cowl = ('M 520,752 L 520,700 C 536,650 600,636 680,642 C 756,648 796,690 796,732 '
            'C 796,752 782,756 766,756 C 760,722 730,700 692,700 C 654,700 624,724 618,756 L 520,756 Z')
    g.append(f'<path d="{cowl}" fill="{TEAL}"/>')
    g.append(halftone(s, cowl, [(-18, -16, 5, 1.4, 0.9)]))
    g.append(f'<path d="M 560,682 C 600,662 660,658 720,668" fill="none" stroke="{WHITE}" '
             f'stroke-width="8" stroke-linecap="round" opacity="0.85"/>')
    g.append(outlined(cowl, 'none', 8))
    # seat
    g.append(outlined('M 520,650 C 520,622 560,612 620,612 L 690,616 C 716,618 722,646 700,652 Z',
                      '#1F4B73', 7))
    # rack and crate with a jug
    g.append(outlined('M 690,640 L 800,640 L 800,652 L 690,652 Z', NAVY, 4))
    s.add(''.join(g))
    s.add(jug(s, 746, 640, 0.42))
    crate = 'M 688,598 L 804,598 L 798,642 L 694,642 Z'
    s.add(outlined(crate, '#E3EEF7', 7))
    s.add(f'<path d="M 693,620 L 799,620" stroke="{NAVY}" stroke-width="4"/>')
    g = []
    # front shield and fender
    shield = 'M 392,752 L 368,600 C 362,566 378,544 402,544 L 420,544 C 442,544 450,566 444,592 L 430,752 Z'
    g.append(f'<path d="{shield}" fill="{TEAL}"/>')
    g.append(halftone(s, shield, [(-14, -10, 5, 1.4, 0.9)]))
    g.append(outlined(shield, 'none', 8))
    g.append(outlined('M 266,772 C 268,716 372,708 380,770 L 362,770 C 354,734 290,736 286,772 Z', TEAL, 7))
    # steering column, headlight, handlebar
    g.append(stroke('M 404,548 L 398,520', NAVY, 30))
    g.append(stroke('M 404,548 L 398,520', TEAL, 16))
    g.append(f'<circle cx="382" cy="560" r="15" fill="{WHITE}" stroke="{NAVY}" stroke-width="6"/>')
    g.append(stroke('M 340,524 L 446,514', NAVY, 22))
    g.append(stroke('M 340,524 L 446,514', '#C9D6E3', 9))
    s.add(''.join(g))


def scene_track():
    s = Svg()
    s.add(blob('M 230,300 C 300,190 480,180 600,220 C 740,265 830,330 810,470 '
               'C 795,590 720,660 560,672 C 410,684 250,660 205,560 C 165,470 180,370 230,300 Z'))
    s.add(ground_shadow(s, 490, 820, 270, 16))
    scooter(s)
    P = Placer(584, 752, 0.5)
    lean = -10

    def L(wx, wy):
        return (320 + (wx - P.x) / P.s, 905 + (wy - P.y) / P.s)

    g1, g2 = L(356, 522), L(432, 516)
    arms = [Arm((104, 540), (-10, 520), g1, -96, hand='grip', hand_scale=1.4),
            Arm((150, 606), (90, 560), g2, -92, hand='grip', hand_scale=1.4)]
    f1, f2 = L(450, 702), L(512, 702)
    legs = [Leg((250, 610), (130, 700), f1, -1, 30),
            Leg((330, 628), (230, 720), f2, -1, 30)]
    s.add(character(s, P.x, P.y, P.s, arms=arms, legs=legs, lean=lean, face_dx=-34, look=(-8, -4),
                    ground=False))
    for x, y, l in [(830, 690, 70), (850, 730, 50), (820, 770, 60)]:
        s.add(f'<line x1="{x}" y1="{y}" x2="{x + l}" y2="{y}" stroke="{FREE}" stroke-width="7" '
              f'stroke-linecap="round"/>')
    s.add(f'<path d="M 150,900 C 300,860 440,930 600,880 C 720,842 800,820 870,800" fill="none" '
          f'stroke="{FREE}" stroke-width="7" stroke-dasharray="18 16" stroke-linecap="round"/>')
    for i, (x, y) in enumerate([(260, 884), (540, 896), (830, 814)]):
        if i < 2:
            s.add(f'<circle cx="{x}" cy="{y}" r="28" fill="{OCEAN}" stroke="{NAVY}" stroke-width="7"/>')
            s.add(f'<path d="M {x - 12},{y} L {x - 3},{y + 10} L {x + 13},{y - 10}" fill="none" '
                  f'stroke="{WHITE}" stroke-width="7" stroke-linecap="round" stroke-linejoin="round"/>')
        else:
            s.add(f'<circle cx="{x}" cy="{y}" r="28" fill="{WHITE}" stroke="{NAVY}" stroke-width="7"/>')
            s.add(f'<circle cx="{x}" cy="{y}" r="11" fill="{OCEAN}"/>')
    s.add(sparkle(170, 230, 28))
    s.add(plus(220, 190, 10, color=FREE))
    s.add(sparkle(860, 240, 24, TEAL))
    return s


def calendar(x, y, w=170, h=150):
    g = [outlined(f'M {x},{y + 16} Q {x},{y} {x + 16},{y} L {x + w - 16},{y} Q {x + w},{y} {x + w},{y + 16} '
                  f'L {x + w},{y + h - 16} Q {x + w},{y + h} {x + w - 16},{y + h} L {x + 16},{y + h} '
                  f'Q {x},{y + h} {x},{y + h - 16} Z', WHITE, 7)]
    g.append(f'<path d="M {x + 3.5},{y + 42} L {x + 3.5},{y + 16} Q {x + 3.5},{y + 3.5} {x + 16},{y + 3.5} '
             f'L {x + w - 16},{y + 3.5} Q {x + w - 3.5},{y + 3.5} {x + w - 3.5},{y + 16} L {x + w - 3.5},{y + 42} Z" '
             f'fill="{OCEAN}"/>')
    g.append(f'<line x1="{x}" y1="{y + 42}" x2="{x + w}" y2="{y + 42}" stroke="{NAVY}" stroke-width="6"/>')
    for rx in (x + 40, x + w - 40):
        g.append(f'<line x1="{rx}" y1="{y - 14}" x2="{rx}" y2="{y + 14}" stroke="{NAVY}" stroke-width="10" '
                 f'stroke-linecap="round"/>')
    cols, rows = 4, 3
    cw, ch = (w - 36) / cols, (h - 64) / rows
    for r in range(rows):
        for c in range(cols):
            cx = x + 18 + c * cw + cw / 2
            cy = y + 54 + r * ch + ch / 2
            if (r, c) in ((0, 2), (2, 1)):
                g.append(f'<circle cx="{f(cx)}" cy="{f(cy)}" r="14" fill="{TEAL}" stroke="{NAVY}" stroke-width="4"/>')
            else:
                g.append(f'<circle cx="{f(cx)}" cy="{f(cy)}" r="5" fill="#9DB4CB"/>')
    return ''.join(g)


def clock(cx, cy, r=52):
    return (f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{WHITE}" stroke="{NAVY}" stroke-width="7"/>'
            f'<circle cx="{cx}" cy="{cy}" r="{r - 13}" fill="none" stroke="{PALE}" stroke-width="5"/>'
            f'<path d="M {cx},{cy} L {cx},{cy - r + 20} M {cx},{cy} L {cx + r - 26},{cy + 8}" '
            f'stroke="{NAVY}" stroke-width="7" stroke-linecap="round"/>'
            f'<circle cx="{cx}" cy="{cy}" r="6" fill="{OCEAN}"/>')


def fence(x0, base, n=6, w=36, gap=12, h=150, gate=(2, 3)):
    g = []
    xs = [x0 + i * (w + gap) for i in range(n)]
    rail = lambda y: outlined(f'M {x0 - 10},{y} L {xs[-1] + w + 10},{y} L {xs[-1] + w + 10},{y + 18} '
                              f'L {x0 - 10},{y + 18} Z', WHITE, 6)
    g.append(rail(base - h * 0.72))
    g.append(rail(base - h * 0.30))
    for i, x in enumerate(xs):
        fill = TEAL if gate[0] <= i <= gate[1] else WHITE
        g.append(outlined(f'M {x},{base} L {x},{base - h + 18} L {x + w / 2},{base - h} '
                          f'L {x + w},{base - h + 18} L {x + w},{base} Z', fill, 6))
    return ''.join(g)


def gate(cx, base, w=150, h=250):
    """Arched teal garden gate with planks, hinges and a latch."""
    x0, x1 = cx - w / 2, cx + w / 2
    top = base - h
    d = (f'M {x0},{base} L {x0},{top + w / 2} A {w / 2},{w / 2} 0 0 1 {x1},{top + w / 2} '
         f'L {x1},{base} Z')
    g = [f'<path d="{d}" fill="{TEAL}"/>']
    for i in range(1, 4):
        x = x0 + i * w / 4
        g.append(f'<line x1="{x}" y1="{top + 12}" x2="{x}" y2="{base}" stroke="{NAVY}" stroke-width="4"/>')
    g.append(f'<clipPath id="gateclip"><path d="{d}"/></clipPath>')
    g.append(f'<g clip-path="url(#gateclip)"><path d="{d}" fill="none" stroke="#4FC9BE" '
             f'stroke-width="26" transform="translate(-10,-6)"/></g>')
    g.append(outlined(d, 'none', 7))
    for y in (top + 110, base - 60):
        g.append(stroke(f'M {x0 + 8},{y} L {x0 + 58},{y}', NAVY, 9))
    g.append(f'<circle cx="{x1 - 22}" cy="{base - 120}" r="9" fill="{OCEAN}" stroke="{NAVY}" stroke-width="5"/>')
    return ''.join(g)


def pickets(xs, base, h=190, w=34):
    g = []
    for x in xs:
        g.append(outlined(f'M {x},{base} L {x},{base - h + 20} L {x + w / 2},{base - h} '
                          f'L {x + w},{base - h + 20} L {x + w},{base} Z', WHITE, 6))
        g.append(f'<path d="M {x + w - 9},{base - h + 26} L {x + w - 9},{base - 4}" stroke="{TINT2}" '
                 f'stroke-width="8"/>')
    return ''.join(g)


def scene_schedule():
    s = Svg()
    s.add(blob('M 150,380 C 190,250 360,230 450,290 C 540,350 600,320 700,330 C 820,345 860,450 830,560 '
               'C 800,680 650,760 470,760 C 300,760 140,720 120,600 C 108,520 120,450 150,380 Z'))
    s.add(ground_shadow(s, 540, 868, 360, 22))
    base = 862
    for y in (base - 140, base - 60):
        s.add(outlined(f'M 548,{y} L 890,{y} L 890,{y + 18} L 548,{y + 18} Z', WHITE, 6))
    s.add(pickets([560, 604], base))
    s.add(pickets([806, 850], base))
    s.add(gate(725, base, 150, 250))
    s.add(jug(s, 604, 868, 0.5, empty=True))
    s.add(jug(s, 848, 868, 0.5, empty=True))
    s.add(calendar(560, 300, 170, 150))
    s.add(clock(830, 370, 52))
    P = Placer(300, 864, 0.56)
    arms = [Arm((112, 540), (-10, 470), (10, 330), -18, hand='open', hand_scale=1.45),
            Arm((536, 520), (660, 560), (560, 612), -118, mirror=True, hand='fist', hand_scale=1.4)]
    legs = [Leg((262, 600), (222, 760), (204, 868), -1),
            Leg((384, 600), (414, 760), (430, 868), 1)]
    s.add(character(s, P.x, P.y, P.s, arms=arms, legs=legs, lean=6, eyes='happy', mouth='open',
                    ground=False))
    hx, hy = P(10, 280)
    s.add(motion_marks(hx, hy, 56, 195, 250, 3))
    s.add(sparkle(160, 210, 26))
    s.add(plus(205, 170, 10, color=FREE))
    s.add(sparkle(880, 230, 22, TEAL))
    return s


def scene_welcome():
    s = Svg()
    s.add(blob('M 210,320 C 270,190 450,170 570,210 C 700,250 800,300 800,440 '
               'C 800,590 720,700 560,730 C 400,760 230,720 190,600 C 160,500 170,400 210,320 Z'))
    s.add(ground_shadow(s, 500, 868, 340, 20))
    js = 1.95
    jx = 690
    s.add(jug(s, jx, 862, js))
    P = Placer(345, 862, 0.56)

    def L(wx, wy):
        return (320 + (wx - P.x) / P.s, 905 + (wy - P.y) / P.s)

    touch = L(jx - 84 * js + 6, 640)
    arms = [Arm((112, 540), (-10, 470), (10, 330), -18, hand='open', hand_scale=1.45),
            Arm((536, 560), (640, 600), touch, 96, mirror=True, hand='open', hand_scale=1.4)]
    legs = [Leg((262, 600), (240, 760), (226, 868), -1),
            Leg((384, 600), (380, 760), (410, 868), 1)]
    s.add(character(s, P.x, P.y, P.s, arms=arms, legs=legs, lean=7, mouth='open', ground=False))
    hx, hy = P(10, 280)
    s.add(motion_marks(hx, hy, 56, 195, 250, 3))
    for x, y, h in [(620, 250, 50), (700, 205, 62), (780, 250, 50)]:
        s.add(droplet(x, y, h, SKY, 6))
    s.add(sparkle(170, 210, 26))
    s.add(plus(215, 170, 10, color=FREE))
    s.add(sparkle(880, 430, 22, TEAL))
    return s


if __name__ == '__main__':
    night = len(sys.argv) > 1 and sys.argv[1] == 'night'
    if night:
        FREE = PALE
    suffix = '_night' if night else ''
    for name, fn in [('order', scene_order), ('track', scene_track), ('schedule', scene_schedule),
                     ('welcome', scene_welcome)]:
        open(f'onboarding_{name}{suffix}.svg', 'w').write(fn().doc())
    print('ok')
