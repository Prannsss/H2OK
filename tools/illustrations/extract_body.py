"""Extracts the mascot's body (without limbs) and its halftone dots from the scene-1 trace.

usage: python3 extract_body.py prep_plain.png scenes/order.json body.json
"""
import json
import sys

import numpy as np
import potrace
from PIL import Image
from scipy import ndimage as ndi

UP = 2


def trace(mask):
    plist = potrace.Bitmap(~mask).trace(turdsize=40, alphamax=1.0, opticurve=True, opttolerance=0.3)
    s = 1.0 / UP
    out = []
    for curve in plist:
        p = lambda q: f'{q.x * s:.1f},{q.y * s:.1f}'
        d = [f'M{p(curve.start_point)}']
        for seg in curve.segments:
            d.append(f'L{p(seg.c)}L{p(seg.end_point)}' if seg.is_corner
                     else f'C{p(seg.c1)} {p(seg.c2)} {p(seg.end_point)}')
        out.append(''.join(d) + 'Z')
    return ''.join(out)


def main():
    src, scene, out = sys.argv[1:4]
    im = Image.open(src).convert('L')
    im = im.resize((im.width * UP, im.height * UP), Image.LANCZOS)
    lum = np.asarray(im).astype(float)
    ink = lum < 110
    lab, n = ndi.label(ink)
    sz = ndi.sum(np.ones_like(lab), lab, index=np.arange(1, n + 1))
    big = np.zeros(n + 1, bool)
    big[1:] = sz > 60 * UP * UP
    lines = big[lab]
    free = ~ndi.binary_dilation(lines, iterations=1)
    flab, _ = ndi.label(free)
    comp = flab == flab[560 * UP, 540 * UP]
    yy = np.mgrid[0:comp.shape[0], 0:comp.shape[1]][0]
    disk = np.hypot(*np.mgrid[-8 * UP:8 * UP + 1, -8 * UP:8 * UP + 1]) <= 8 * UP
    body = ndi.binary_opening(comp, structure=disk) | (comp & (yy < 320 * UP))
    body = ndi.binary_fill_holes(body)
    blab, bn = ndi.label(body)
    bsz = ndi.sum(np.ones_like(blab), blab, index=np.arange(1, bn + 1))
    body = blab == (int(np.argmax(bsz)) + 1)
    before = body.copy()
    # the hip arm crossed the lower-right edge; the drop is convex there, so rebuild it from the hull
    from scipy.spatial import Delaunay
    ys, xs = np.nonzero(body & (yy > 420 * UP))
    pts = np.column_stack([xs, ys])[::7]
    hull = Delaunay(pts)
    hy, hx = np.mgrid[420 * UP:body.shape[0], 0:body.shape[1]]
    inside = hull.find_simplex(np.column_stack([hx.ravel(), hy.ravel()])) >= 0
    body[420 * UP:, :] |= inside.reshape(hx.shape)
    body = ndi.gaussian_filter(body.astype(float), 2) > 0.5
    body = ndi.gaussian_filter(body.astype(float), 1.5) > 0.5
    data = json.load(open(scene))
    inner = ndi.binary_erosion(body, iterations=2 * UP)
    patch = ndi.binary_dilation(body & ~before, iterations=8 * UP)
    dots = [d for d in data['dots'] if inner[int(d[1] * UP), int(d[0] * UP)]
            and not patch[int(d[1] * UP), int(d[0] * UP)]]
    # shading rule fitted on the traced dots: dot radius as a function of how close the point is
    # to the lower-right edge (the side away from the light)
    def shade(x, y):
        k = wsum = 0.0
        for t in range(6, 55, 6):
            wt = 1 - t / 60
            wsum += wt
            px, py = int((x + 0.75 * t) * UP), int((y + 0.66 * t) * UP)
            if not (0 <= py < body.shape[0] and 0 <= px < body.shape[1]) or not body[py, px]:
                k += wt
        return k / wsum
    sh = np.array([shade(d[0], d[1]) for d in dots])
    rr = np.array([d[2] for d in dots])
    bins = np.linspace(0, 1, 11)
    table = [float(np.median(rr[(sh >= a) & (sh < b)])) if ((sh >= a) & (sh < b)).sum() > 3 else None
             for a, b in zip(bins[:-1], bins[1:])]
    pitch = 5.0
    row, y = 0, 0.0
    while y < 1024:
        x = pitch / 2 if row % 2 else 0.0
        while x < 1024:
            iy, ix = int(y * UP), int(x * UP)
            if patch[iy, ix] and inner[iy, ix]:
                v = shade(x, y)
                r = table[min(int(v * 10), 9)]
                if r is not None and v > 0.05:
                    dots.append([round(x, 2), round(y, 2), round(r, 2)])
            x += pitch
        y += pitch * np.sqrt(3) / 2
        row += 1
    Image.fromarray((body * 255).astype(np.uint8)).save(out.replace('.json', '_mask.png'))
    json.dump({'d': trace(body), 'dots': dots, 'ball': [545, 247, 28]}, open(out, 'w'))
    print('body dots', len(dots))


if __name__ == '__main__':
    main()
