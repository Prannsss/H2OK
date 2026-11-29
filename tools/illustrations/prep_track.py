"""Prepares the scooter reference (scene 2) for tracing.

Removes what scene 2 redraws in code (the original drop character, the hearts, the blob, the route
checkpoints and the ground dots) so only the scooter, crate, jug, speed lines, route dashes and
sparkles are traced. Also writes the blob outline, measured from the reference, as an SVG path.

usage: python3 prep_track.py scooter_ref.webp out.png blob.json
"""
import json
import sys

import numpy as np
import potrace
from PIL import Image
from scipy import ndimage as ndi

HEARTS = [(1090, 90, 42), (1126, 145, 22), (104, 795, 42), (148, 822, 20)]
CHECKS = [(330, 715, 56), (615, 758, 56), (921, 683, 56)]
SEE_THROUGH = np.array([1, 104, 149])  # the tracer treats this colour as blob: left transparent
SEEDS = [(600, 250), (440, 385), (465, 400), (575, 425), (600, 520), (575, 575), (625, 570),
         (560, 470), (615, 545)]
BLOB = (90, 183, 211)
SCALE, OFFSET_Y = 1024 / 1200, 152  # pad 1200x896 to 1200x1200, then scale to 1024


def main():
    src, out, blob_out = sys.argv[1:4]
    a = np.asarray(Image.open(src).convert('RGB')).astype(np.int16)
    h, w, _ = a.shape
    lum = a.mean(axis=2)
    sat = a.max(axis=2) - a.min(axis=2)
    yy, xx = np.mgrid[0:h, 0:w]
    white = np.array([255, 255, 255])

    # the original character (white parts reached from seeds, plus their outlines)
    light = (lum > 200) & (sat < 40)
    lab, _ = ndi.label(light)
    ids = set()
    for x, y in SEEDS:
        win = lab[y - 12:y + 13, x - 12:x + 13]
        vals, counts = np.unique(win[win > 0], return_counts=True)
        if len(vals):
            ids.add(vals[np.argmax(counts)])
    char = ndi.binary_fill_holes(ndi.binary_closing(np.isin(lab, list(ids)), iterations=3))
    char = ndi.binary_dilation(char, iterations=9)
    char[360:428, 418:492] = True  # left hand on the grip (covered by the new mascot's hand)

    # blob: the big light-blue region, completed behind the character, smoothed
    near_blob = np.sqrt(((a - np.array(BLOB)) ** 2).sum(axis=2)) < 22
    blab, bn = ndi.label(near_blob)
    sizes = ndi.sum(np.ones_like(blab), blab, index=np.arange(1, bn + 1))
    blob = np.isin(blab, np.nonzero(sizes > 1500)[0] + 1)
    blob_full = ndi.binary_fill_holes(ndi.binary_closing(blob | char, iterations=6))
    blob_full = ndi.gaussian_filter(blob_full.astype(float), 3) > 0.5

    # erase everything that is redrawn in code; the character and blob become see-through
    see = ndi.binary_dilation(char | blob, iterations=2)
    erase = np.zeros_like(see)
    for cx, cy, r in HEARTS + CHECKS:
        erase |= (xx - cx) ** 2 + (yy - cy) ** 2 < r * r
    erase |= (yy > 640) & (yy < 690) & (xx > 450) & (xx < 840) & (lum > 120)  # ground dots
    a[erase] = white
    # anti-aliased blue fringe left around the blob on the white background
    fringe = ndi.binary_dilation(blob, iterations=4) & ~see & (sat > 25) & (lum > 120)
    a[fringe] = white
    a[see] = SEE_THROUGH

    side = max(w, h)
    canvas = np.full((side, side, 3), 255, np.uint8)
    canvas[OFFSET_Y:OFFSET_Y + h, 0:w] = np.clip(a, 0, 255).astype(np.uint8)
    Image.fromarray(canvas).resize((1024, 1024), Image.LANCZOS).save(out)

    # blob path in the 1024 design space
    bm = np.zeros((side, side), bool)
    bm[OFFSET_Y:OFFSET_Y + h, 0:w] = blob_full
    plist = potrace.Bitmap(~bm).trace(turdsize=200, alphamax=1.2, opticurve=True, opttolerance=0.4)
    k = SCALE
    p = lambda q: f'{q.x * k:.1f},{q.y * k:.1f}'
    parts = []
    for c in plist:
        d = [f'M{p(c.start_point)}']
        for seg in c.segments:
            d.append(f'L{p(seg.c)}L{p(seg.end_point)}' if seg.is_corner else f'C{p(seg.c1)} {p(seg.c2)} {p(seg.end_point)}')
        parts.append(''.join(d) + 'Z')
    checks = [[round(x * k, 1), round((y + OFFSET_Y) * k, 1)] for x, y, _ in CHECKS]
    json.dump({'blob': ''.join(parts), 'checks': checks, 'scale': k}, open(blob_out, 'w'))


if __name__ == '__main__':
    main()
