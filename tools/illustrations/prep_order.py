"""Edits the scene-1 reference before tracing: removes the ear and hearts and clears the face.

The ear is replaced by a smooth body outline with the same dot shading; the face area is left
white so the icon-style face can be drawn on top in JavaScript.
usage: python3 prep_order.py ref.jpg out.png
"""
import sys

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage as ndi

K = 4  # work at 4x, then downsample for anti-aliasing
OCEAN = (1, 104, 149)
NAVY = (14, 33, 47)


def bez(p0, p1, p2, p3, n=60):
    t = np.linspace(0, 1, n)[:, None]
    return ((1 - t) ** 3) * p0 + 3 * ((1 - t) ** 2) * t * p1 + 3 * (1 - t) * t * t * p2 + t ** 3 * p3


def main():
    src, out = sys.argv[1], sys.argv[2]
    im = Image.open(src).convert('RGB')
    w, h = im.size
    arr = np.asarray(im).astype(np.int16)

    # hearts -> whatever surrounds them (blob or white)
    blob = np.sqrt(((arr - np.array(OCEAN)) ** 2).sum(axis=2)) < 50
    blob_closed = ndi.binary_closing(blob, iterations=25)
    yy, xx = np.mgrid[0:h, 0:w]
    out_arr = np.asarray(im).copy()
    from scipy.spatial import Delaunay
    for cx, cy, r in [(775, 298, 48), (228, 744, 42)]:
        circ = (xx - cx) ** 2 + (yy - cy) ** 2 < r * r
        # the blob edge is convex here: rebuild it from the convex hull of nearby blob pixels
        ring = ((xx - cx) ** 2 + (yy - cy) ** 2 < (r * 2.4) ** 2) & ~circ & blob
        pts = np.column_stack([xx[ring], yy[ring]])
        inside = Delaunay(pts).find_simplex(np.column_stack([xx[circ], yy[circ]])) >= 0
        sub = out_arr[circ]
        sub[inside] = OCEAN
        sub[~inside] = (255, 255, 255)
        out_arr[circ] = sub
        # soften the hull's facets
        near_c = (xx - cx) ** 2 + (yy - cy) ** 2 < (r * 1.7) ** 2
        bm = np.sqrt(((out_arr.astype(np.int16) - np.array(OCEAN)) ** 2).sum(axis=2)) < 60
        smooth = ndi.gaussian_filter(bm.astype(float), 14) > 0.5
        upd = near_c & ~((out_arr.astype(np.int16).mean(axis=2) < 95) & ~bm)
        out_arr[upd & smooth] = OCEAN
        out_arr[upd & ~smooth & bm] = (255, 255, 255)
    big = Image.fromarray(out_arr).resize((w * K, h * K), Image.LANCZOS)
    d = ImageDraw.Draw(big)
    S = lambda pts: [(float(x) * K, float(y) * K) for x, y in pts]

    # ear -> smooth outline. Outside the new outline: blob. Inside: white body with dots.
    p0, p1, p2, p3 = (np.array(v, float) for v in [(657, 347), (666, 380), (688, 414), (695, 447)])
    curve = bez(p0, p1, p2, p3)
    outside = list(map(tuple, curve)) + [(745, 452), (745, 340)]
    inside = list(map(tuple, curve)) + [(690, 452), (645, 452), (645, 352)]
    d.polygon(S(outside), fill=OCEAN)
    d.polygon(S(inside), fill=(255, 255, 255))
    # dot shading along the new outline, same pitch and size as the reference's halftone
    rng = np.random.default_rng(3)
    pitch = 5.0
    for gy in np.arange(350, 450, pitch * 0.866):
        row = int(round(gy / (pitch * 0.866)))
        for gx in np.arange(646 + (row % 2) * pitch / 2, 700, pitch):
            dists = np.hypot(curve[:, 0] - gx, curve[:, 1] - gy)
            k = int(np.argmin(dists))
            # inside test: point is left of the curve
            tx, ty = curve[min(k + 1, len(curve) - 1)] - curve[max(k - 1, 0)]
            side = tx * (gy - curve[k, 1]) - ty * (gx - curve[k, 0])
            dist = dists[k]
            if side <= 0 or dist < 3.5 or dist > 26:
                continue
            if rng.random() < (1 - (dist - 3.5) / 22.5) ** 0.45:
                r = 1.05
                d.ellipse([(gx - r) * K, (gy - r) * K, (gx + r) * K, (gy + r) * K], fill=NAVY)
    d.line(S(curve), fill=NAVY, width=int(4.2 * K), joint='curve')
    for x, y in (curve[0], curve[-1]):
        r = 2.1
        d.ellipse([(x - r) * K, (y - r) * K, (x + r) * K, (y + r) * K], fill=NAVY)

    # face -> plain white (the icon face is drawn in JS)
    for cx, cy, r in [(455, 466, 46), (580, 478, 46)]:
        d.ellipse([(cx - r) * K, (cy - r) * K, (cx + r) * K, (cy + r) * K], fill=(255, 255, 255))
    for box in [(460, 492, 562, 553), (398, 502, 432, 524), (594, 518, 628, 542)]:
        d.rectangle([v * K for v in box], fill=(255, 255, 255))
    if '--clear-screen' in sys.argv:
        # erase the water drop on the phone screen (screen centre 263.7,433.7, tilted -10.7 deg);
        # stop short of the right hand's fingers that overlap the screen edge
        import math
        a = math.radians(-10.7)
        ca, sa = math.cos(a), math.sin(a)
        loc = [(-44, -86), (39, -86), (39, 86), (-44, 86)]
        poly = [(263.7 + x * ca - y * sa, 433.7 + x * sa + y * ca) for x, y in loc]
        d.polygon(S(poly), fill=(255, 255, 255))
    big.resize((w, h), Image.LANCZOS).save(out)


if __name__ == '__main__':
    main()
