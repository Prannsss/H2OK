"""H2OK mascot and onboarding scenes as SVG, drawn to match the character sheet.

Character coordinates are in "sheet units": the front view of the character sheet scaled 3x
(body bottom at y=656, feet bottom at y~905, body centre x~322).
"""
import math

# Palette sampled from the character sheet
NAVY = '#0B2D52'
WHITE = '#FFFFFF'
IRIS = '#2F8FD3'
IRIS_DARK = '#1A76BE'
PUPIL = '#0E5C9C'
BLOB = '#3791BE'
GROUND = '#A9D6EE'
DOTS = '#8FA6BF'
TINT = '#DFE8F1'
SKY = '#5BA8E3'
SKY_DARK = '#3F8FCF'
OCEAN = '#0B5E92'
PALE = '#D3E9F8'
TEAL = '#7FE3DA'
TONGUE = '#F08A8F'

LW = 11          # body outline width
LW_LIMB = 8      # arm / hand outline width


def f(v):
    return f'{v:.1f}'.rstrip('0').rstrip('.')


class Svg:
    def __init__(self):
        self.defs = []
        self.parts = []
        self._id = 0

    def uid(self, p):
        self._id += 1
        return f'{p}{self._id}'

    def add(self, s):
        self.parts.append(s)

    def doc(self, size=1000):
        return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size} {size}">'
                f'<defs>{"".join(self.defs)}</defs>{"".join(self.parts)}</svg>')


def dot_pattern(svg, pid, spacing=6.0, r=1.5, color=DOTS):
    svg.defs.append(
        f'<pattern id="{pid}" width="{spacing}" height="{spacing}" patternUnits="userSpaceOnUse">'
        f'<circle cx="{spacing/4}" cy="{spacing/4}" r="{r}" fill="{color}"/>'
        f'<circle cx="{spacing*3/4}" cy="{spacing*3/4}" r="{r}" fill="{color}"/></pattern>')


def halftone(svg, shape_d, shifts, transform=''):
    """Stipple bands inside a shape on its lower-right side.

    shifts: list of (dx, dy, spacing, r, opacity) - each band is shape minus shape shifted up-left.
    """
    out = []
    for dx, dy, sp, r, op in shifts:
        cid = svg.uid('clip')
        mid = svg.uid('mask')
        pid = svg.uid('dots')
        dot_pattern(svg, pid, sp, r)
        svg.defs.append(f'<clipPath id="{cid}"><path d="{shape_d}"/></clipPath>')
        svg.defs.append(
            f'<mask id="{mid}" maskUnits="userSpaceOnUse" x="-5000" y="-5000" width="10000" height="10000">'
            f'<rect x="-5000" y="-5000" width="10000" height="10000" fill="white"/>'
            f'<path d="{shape_d}" transform="translate({dx},{dy})" fill="black"/></mask>')
        out.append(f'<g clip-path="url(#{cid})"><path d="{shape_d}" fill="url(#{pid})" '
                   f'mask="url(#{mid})" opacity="{op}"/></g>')
    return ''.join(out)


def tint_band(svg, shape_d, dx, dy, color=TINT):
    mid = svg.uid('tmask')
    svg.defs.append(
        f'<mask id="{mid}" maskUnits="userSpaceOnUse" x="-5000" y="-5000" width="10000" height="10000">'
        f'<path d="{shape_d}" fill="white"/>'
        f'<path d="{shape_d}" transform="translate({dx},{dy})" fill="black"/></mask>')
    return f'<path d="{shape_d}" fill="{color}" mask="url(#{mid})"/>'


# ----------------------------------------------------------------------------------------------
# Character
# ----------------------------------------------------------------------------------------------
BODY_D = ('M 296,124 C 236,196 94,300 86,452 C 80,590 190,656 322,656 '
          'C 455,656 566,590 562,452 C 558,336 506,226 448,128 '
          'C 414,62 372,18 334,20 C 304,22 286,52 288,86 Z')
BALL = (283, 86, 44)
EYES = [(196, 420), (390, 416)]


def glove(x, y, angle, scale=1.0, mirror=False, pose='open'):
    """Cartoon glove, wrist at (x, y), fingers pointing at `angle` degrees (0 = up, clockwise)."""
    shapes = []  # (kind, data)
    if pose == 'open':      # flat mitten: rounded palm with a thumb, no cuff
        shapes.append(('cap', (0, -8, 0, -34, 30)))
        shapes.append(('cap', (-12, -16, -26, -30, 12)))   # thumb
        seps = [(-3, -44, -3, -36), (7, -44, 7, -36)]
    elif pose == 'grip':    # mitten wrapped around something: palm plus finger bumps
        shapes.append(('cap', (0, -8, 0, -30, 30)))
        for fy in (-38, -28, -18):
            shapes.append(('cap', (8, fy, 16, fy, 11)))
        shapes.append(('cap', (-12, -16, -20, -36, 12)))
        seps = []
    else:                   # rounded fist on the hip
        shapes.append(('cap', (0, -10, 0, -26, 28)))
        shapes.append(('cap', (-10, -14, -20, -28, 11)))
        seps = []
    cuff = None
    sx = -scale if mirror else scale
    tr = f'translate({f(x)},{f(y)}) rotate({f(angle)}) scale({f(sx)},{f(scale)})'

    def shape_svg(kind, d, fill, stroke, sw):
        if kind == 'ellipse':
            cx, cy, rx, ry = d
            return (f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="{fill}" '
                    f'stroke="{stroke}" stroke-width="{sw}"/>')
        x1, y1, x2, y2, w = d
        return (f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{fill}" '
                f'stroke-width="{w + (sw if stroke != "none" else 0)}" stroke-linecap="round"/>')

    lw = LW_LIMB / scale * 0.9
    back = ''.join(shape_svg(k, d, NAVY, NAVY, 2 * lw) for k, d in shapes)
    front = ''.join(shape_svg(k, d, WHITE, 'none', 0) for k, d in shapes)
    lines = ''.join(f'<line x1="{a}" y1="{b}" x2="{c}" y2="{d}" stroke="{NAVY}" '
                    f'stroke-width="{lw * 0.55}" stroke-linecap="round"/>' for a, b, c, d in seps)
    return f'<g transform="{tr}">{back}{front}{lines}</g>'


PIVOT = (322, 640)   # the body leans around this point (just above the hips)


def through(p0, mid, p1):
    """Quadratic control point so the curve from p0 to p1 passes through `mid` at t = 0.5."""
    return (2 * mid[0] - (p0[0] + p1[0]) / 2, 2 * mid[1] - (p0[1] + p1[1]) / 2)


def rotate_pt(pt, deg, pivot=PIVOT):
    a = math.radians(deg)
    x, y = pt[0] - pivot[0], pt[1] - pivot[1]
    return (pivot[0] + x * math.cos(a) - y * math.sin(a), pivot[1] + x * math.sin(a) + y * math.cos(a))


def tube_d(p0, mid, p1):
    c = through(p0, mid, p1)
    return f'M {f(p0[0])},{f(p0[1])} Q {f(c[0])},{f(c[1])} {f(p1[0])},{f(p1[1])}'


def stroke(d, color, width, extra=''):
    return (f'<path d="{d}" fill="none" stroke="{color}" stroke-width="{f(width)}" '
            f'stroke-linecap="round" stroke-linejoin="round" {extra}/>')


class Arm:
    """A noodle arm. `shoulder` is in body space (it leans with the body); `elbow` and `wrist`
    are in figure space. `over` arms cross in front of the body."""

    def __init__(self, shoulder, elbow, wrist, hand_angle, mirror=False, hand='open',
                 hand_scale=1.35, over=False, width=27):
        self.shoulder, self.elbow, self.wrist = shoulder, elbow, wrist
        self.hand_angle, self.mirror, self.hand = hand_angle, mirror, hand
        self.hand_scale, self.over, self.width = hand_scale, over, width

    def path(self, lean):
        return tube_d(rotate_pt(self.shoulder, lean), self.elbow, self.wrist)

    def hand_svg(self):
        if not self.hand:
            return ''
        return glove(self.wrist[0], self.wrist[1], self.hand_angle, self.hand_scale,
                     self.mirror, self.hand)


class Leg:
    """A noodle leg from `hip` (body space) through `knee` to the ankle; `toe` is -1 or 1."""

    def __init__(self, hip, knee, ankle, toe=1, width=32, shoe_angle=0):
        self.hip, self.knee, self.ankle, self.toe = hip, knee, ankle, toe
        self.width, self.shoe_angle = width, shoe_angle

    def path(self, lean):
        return tube_d(rotate_pt(self.hip, lean), self.knee, self.ankle)

    def shoe(self, fill, stroke_color=None, sw=0):
        d = 'M -22,-18 C 8,-24 40,-20 60,-5 C 74,6 66,24 46,24 L -16,24 C -32,24 -36,-12 -22,-18 Z'
        x, y = self.ankle
        extra = (f'stroke="{stroke_color}" stroke-width="{sw}" stroke-linejoin="round"'
                 if stroke_color else '')
        return (f'<path d="{d}" transform="translate({f(x)},{f(y)}) rotate({f(self.shoe_angle)}) '
                f'scale({self.toe},1)" fill="{fill}" {extra}/>')


def default_arms():
    return [Arm((112, 560), (74, 630), (84, 700), 186),
            Arm((532, 560), (572, 630), (562, 700), 174, mirror=True)]


def default_legs():
    return [Leg((262, 600), (254, 760), (250, 868), -1),
            Leg((384, 600), (392, 760), (396, 868), 1)]


def eye_svg(cx, cy, look=(5, -5), squash=1.0):
    ix, iy = cx + look[0], cy + look[1]
    t = f'translate({f(cx)},{f(cy)}) scale({f(squash)},1) translate({f(-cx)},{f(-cy)})'
    return (f'<g transform="{t}">'
            f'<circle cx="{cx}" cy="{cy}" r="57" fill="{WHITE}"/>'
            f'<circle cx="{f(ix)}" cy="{f(iy)}" r="47" fill="{IRIS}"/>'
            f'<circle cx="{f(ix)}" cy="{f(iy - 5)}" r="39" fill="{IRIS_DARK}"/>'
            f'<circle cx="{f(ix + 1)}" cy="{f(iy - 4)}" r="22" fill="{PUPIL}"/>'
            f'<circle cx="{f(ix + 17)}" cy="{f(iy - 20)}" r="14" fill="{WHITE}"/>'
            f'<circle cx="{f(ix - 18)}" cy="{f(iy + 17)}" r="5.5" fill="{WHITE}"/>'
            f'<circle cx="{cx}" cy="{cy}" r="57" fill="none" stroke="{NAVY}" stroke-width="12"/>'
            f'</g>')


def happy_eye_svg(cx, cy):
    return (f'<path d="M {cx - 40},{cy + 10} Q {cx},{cy - 42} {cx + 40},{cy + 10}" fill="none" '
            f'stroke="{NAVY}" stroke-width="12" stroke-linecap="round"/>')


def mouth_svg(kind, cx=284, cy=486):
    if kind == 'smile':
        return (f'<path d="M {cx - 30},{cy} Q {cx},{cy + 28} {cx + 30},{cy}" fill="none" '
                f'stroke="{NAVY}" stroke-width="9" stroke-linecap="round"/>')
    d = (f'M {cx - 36},{cy - 4} Q {cx},{cy + 6} {cx + 36},{cy - 4} '
         f'Q {cx + 30},{cy + 46} {cx},{cy + 46} Q {cx - 30},{cy + 46} {cx - 36},{cy - 4} Z')
    cid = 'mouthclip%d%d' % (cx, cy)
    return (f'<clipPath id="{cid}"><path d="{d}"/></clipPath>'
            f'<path d="{d}" fill="{NAVY}"/>'
            f'<ellipse cx="{cx + 2}" cy="{cy + 46}" rx="22" ry="17" fill="{TONGUE}" clip-path="url(#{cid})"/>'
            f'<path d="{d}" fill="none" stroke="{NAVY}" stroke-width="8" stroke-linejoin="round"/>')


def ground_shadow(svg, cx, cy, rx, ry):
    """Pale oval with a stippled core, for depth under anything standing."""
    pid = svg.uid('gdots')
    dot_pattern(svg, pid, 6, 1.5, '#6F93B5')
    return (f'<ellipse cx="{f(cx)}" cy="{f(cy)}" rx="{f(rx)}" ry="{f(ry)}" fill="{GROUND}"/>'
            f'<ellipse cx="{f(cx + rx * 0.06)}" cy="{f(cy + ry * 0.05)}" rx="{f(rx * 0.62)}" '
            f'ry="{f(ry * 0.6)}" fill="url(#{pid})" opacity="0.55"/>')


def character(svg, x, y, scale, arms=None, legs=None, lean=0, eyes='open', mouth='smile',
              face_dx=0, look=(5, -5), ground=True, flip=False):
    """Draw the mascot; (x, y) is where the ground centre (sheet 320, 905) lands.

    Body, arms and legs are one silhouette: their outlines are drawn first and their white
    fills on top, so limbs grow out of the body with no seam.
    """
    arms = default_arms() if arms is None else arms
    legs = default_legs() if legs is None else legs
    sx = -scale if flip else scale
    tr = f'translate({f(x)},{f(y)}) scale({f(sx)},{f(scale)}) translate(-320,-905)'
    lean_t = f'rotate({f(lean)} {PIVOT[0]} {PIVOT[1]})'
    under = [a for a in arms if not a.over]
    over = [a for a in arms if a.over]
    p = [f'<g transform="{tr}">']
    if ground:
        p.append(ground_shadow(svg, 320, 902, 200, 24))
    # 1) outlines of the whole silhouette
    for leg in legs:
        p.append(stroke(leg.path(lean), NAVY, leg.width + 2 * LW))
        p.append(leg.shoe(NAVY, NAVY, 2 * LW))
    for a in under:
        p.append(stroke(a.path(lean), NAVY, a.width + 2 * LW_LIMB))
    p.append(f'<path d="{BODY_D}" transform="{lean_t}" fill="{NAVY}" stroke="{NAVY}" '
             f'stroke-width="{2 * LW}" stroke-linejoin="round"/>')
    # 2) white fills on top
    for leg in legs:
        p.append(stroke(leg.path(lean), WHITE, leg.width))
        p.append(leg.shoe(WHITE))
        # shade on the outer-right side of each leg
        p.append(stroke(leg.path(lean), '#E9EFF6', leg.width * 0.24,
                        f'transform="translate({f(leg.width * 0.24)},0)"'))
    for a in under:
        p.append(stroke(a.path(lean), WHITE, a.width))
    p.append(f'<g transform="{lean_t}">')
    p.append(f'<path d="{BODY_D}" fill="{WHITE}"/>')
    p.append(tint_band(svg, BODY_D, -34, -24))
    p.append(halftone(svg, BODY_D, [(-26, -18, 5, 1.55, 1.0), (-54, -38, 6, 1.3, 0.7),
                                     (-84, -58, 7, 1.1, 0.35)]))
    bx, by, br = BALL
    ball_d = f'M {bx - br},{by} a {br},{br} 0 1,0 {2 * br},0 a {br},{br} 0 1,0 {-2 * br},0 Z'
    p.append(f'<circle cx="{bx}" cy="{by}" r="{br}" fill="{WHITE}"/>')
    p.append(halftone(svg, ball_d, [(-12, -10, 5, 1.3, 0.9)]))
    p.append(f'<circle cx="{bx}" cy="{by}" r="{br}" fill="none" stroke="{NAVY}" stroke-width="{LW}"/>')
    for i, (ex, ey) in enumerate(EYES):
        ex += face_dx
        squash = 1.0
        if face_dx:
            squash = 0.86 if (i == 0) == (face_dx > 0) else 1.0
        p.append(eye_svg(ex, ey, look, squash) if eyes == 'open' else happy_eye_svg(ex, ey))
    p.append(mouth_svg(mouth, 290 + face_dx * 1.1, 488))
    p.append('</g>')
    # 3) arms in front of the body: outlined, root blended into the body
    for a in over:
        d = a.path(lean)
        p.append(stroke(d, NAVY, a.width + 2 * LW_LIMB))
        p.append(stroke(d, WHITE, a.width))
        r = rotate_pt(a.shoulder, lean)
        p.append(f'<circle cx="{f(r[0])}" cy="{f(r[1])}" r="{f(a.width / 2 + LW_LIMB + 1)}" fill="{WHITE}"/>')
    # 4) hands on top of everything
    for a in arms:
        p.append(a.hand_svg())
    p.append('</g>')
    return ''.join(p)


# ----------------------------------------------------------------------------------------------
# Props
# ----------------------------------------------------------------------------------------------
def outlined(d, fill, lw=7, extra=''):
    return (f'<path d="{d}" fill="{fill}" stroke="{NAVY}" stroke-width="{lw}" '
            f'stroke-linejoin="round" stroke-linecap="round" {extra}/>')


def jug(svg, x, y, s=1.0, fill=SKY, empty=False):
    """5-gallon jug, bottom centre at (x, y), about 265*s tall and 170*s wide."""
    body = ('M -84,-22 Q -84,0 -62,0 L 62,0 Q 84,0 84,-22 L 84,-168 Q 84,-200 52,-212 '
            'L 24,-222 L 24,-238 L -24,-238 L -24,-222 L -52,-212 Q -84,-200 -84,-168 Z')
    fill = PALE if empty else fill
    band = SKY_DARK if not empty else '#B9DAF1'
    g = [f'<g transform="translate({f(x)},{f(y)}) scale({f(s)})">']
    g.append(f'<path d="{body}" fill="{fill}"/>')
    for yb in (-58, -150):
        g.append(f'<rect x="-84" y="{yb - 9}" width="168" height="18" fill="{band}"/>')
        g.append(f'<line x1="-84" y1="{yb - 9}" x2="84" y2="{yb - 9}" stroke="{NAVY}" stroke-width="4"/>')
        g.append(f'<line x1="-84" y1="{yb + 9}" x2="84" y2="{yb + 9}" stroke="{NAVY}" stroke-width="4"/>')
    g.append(halftone(svg, body, [(-26, -10, 3.4 / s, 0.85 / s, 0.7)]))
    # shine
    g.append(f'<path d="M -62,-170 Q -66,-120 -62,-75" fill="none" stroke="{WHITE}" stroke-width="9" '
             f'stroke-linecap="round" opacity="0.9"/>')
    g.append(f'<path d="M -62,-40 L -62,-30" fill="none" stroke="{WHITE}" stroke-width="9" '
             f'stroke-linecap="round" opacity="0.9"/>')
    g.append(f'<path d="{body}" fill="none" stroke="{NAVY}" stroke-width="7" stroke-linejoin="round"/>')
    g.append(f'<line x1="-24" y1="-222" x2="24" y2="-222" stroke="{NAVY}" stroke-width="5"/>')
    g.append(f'<rect x="-30" y="-262" width="60" height="28" rx="8" fill="{OCEAN}" stroke="{NAVY}" stroke-width="7"/>')
    g.append(f'<line x1="-14" y1="-256" x2="-14" y2="-240" stroke="{WHITE}" stroke-width="4" '
             f'stroke-linecap="round" opacity="0.6"/>')
    g.append('</g>')
    return ''.join(g)


def drop_d(cx, cy, h):
    w = h * 0.68
    top = cy - h / 2
    return (f'M {f(cx)},{f(top)} C {f(cx + w * 0.15)},{f(top + h * 0.25)} {f(cx + w / 2)},{f(top + h * 0.45)} '
            f'{f(cx + w / 2)},{f(top + h * 0.68)} A {f(w / 2)},{f(w / 2)} 0 0 1 {f(cx - w / 2)},{f(top + h * 0.68)} '
            f'C {f(cx - w / 2)},{f(top + h * 0.45)} {f(cx - w * 0.15)},{f(top + h * 0.25)} {f(cx)},{f(top)} Z')


def droplet(cx, cy, h, fill=SKY, lw=6):
    w = h * 0.68
    return (outlined(drop_d(cx, cy, h), fill, lw) +
            f'<path d="M {f(cx - w * 0.22)},{f(cy + h * 0.05)} Q {f(cx - w * 0.26)},{f(cy + h * 0.22)} '
            f'{f(cx - w * 0.1)},{f(cy + h * 0.3)}" fill="none" stroke="{WHITE}" stroke-width="{f(lw * 0.9)}" '
            f'stroke-linecap="round"/>')


def phone(x, y, w=118, h=210, angle=-8):
    g = [f'<g transform="translate({f(x)},{f(y)}) rotate({angle})">']
    g.append(f'<rect x="{-w / 2}" y="{-h / 2}" width="{w}" height="{h}" rx="20" fill="{WHITE}" '
             f'stroke="{NAVY}" stroke-width="8"/>')
    g.append(f'<rect x="{-w / 2 + 11}" y="{-h / 2 + 26}" width="{w - 22}" height="{h - 52}" rx="8" '
             f'fill="{PALE}" stroke="{NAVY}" stroke-width="4"/>')
    g.append(f'<line x1="-14" y1="{-h / 2 + 13}" x2="14" y2="{-h / 2 + 13}" stroke="{NAVY}" '
             f'stroke-width="5" stroke-linecap="round"/>')
    g.append(f'<circle cx="0" cy="{h / 2 - 13}" r="5.5" fill="none" stroke="{NAVY}" stroke-width="4"/>')
    g.append(droplet(0, 0, 72, SKY, 5))
    g.append('</g>')
    return ''.join(g)


def sparkle(cx, cy, r, fill=WHITE, lw=5):
    k = r * 0.22
    d = (f'M {cx},{cy - r} Q {cx + k},{cy - k} {cx + r},{cy} Q {cx + k},{cy + k} {cx},{cy + r} '
         f'Q {cx - k},{cy + k} {cx - r},{cy} Q {cx - k},{cy - k} {cx},{cy - r} Z')
    return outlined(d, fill, lw)


def plus(cx, cy, r, lw=5, color=NAVY):
    return (f'<path d="M {cx - r},{cy} L {cx + r},{cy} M {cx},{cy - r} L {cx},{cy + r}" '
            f'stroke="{color}" stroke-width="{lw}" stroke-linecap="round"/>')


def blob(d):
    return f'<path d="{d}" fill="{BLOB}"/>'
