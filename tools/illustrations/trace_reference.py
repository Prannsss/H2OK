"""Measures a reference illustration and writes its geometry as vector layers for the JS renderer.

Layers: blob fill, object fills (white and per-shape blue/teal colours), ink lines, stipple dots.
Hearts (or any regions given with --remove x,y,r) are erased and filled with what is behind them.

usage: python3 trace_reference.py ref.png out.json [--remove x,y,r ...]
"""
import json
import sys

import numpy as np
import potrace
from PIL import Image
from scipy import ndimage as ndi

UP = 2  # trace at 2x for smoother curves


def load(path):
    im = Image.open(path).convert('RGB')
    im = im.resize((im.width * UP, im.height * UP), Image.LANCZOS)
    return np.asarray(im).astype(np.int16)


def near(img, rgb, tol):
    d = np.sqrt(((img - np.array(rgb)) ** 2).sum(axis=2))
    return d < tol


def trace(mask, turd=8, alpha=1.0, tol=0.3):
    if not mask.any():
        return ''
    bm = potrace.Bitmap(~mask)  # potracer treats False as ink
    plist = bm.trace(turdsize=turd, alphamax=alpha, opticurve=True, opttolerance=tol)
    parts = []
    s = 1.0 / UP
    for curve in plist:
        p = lambda q: f'{q.x * s:.1f},{q.y * s:.1f}'
        d = [f'M{p(curve.start_point)}']
        for seg in curve.segments:
            if seg.is_corner:
                d.append(f'L{p(seg.c)}L{p(seg.end_point)}')
            else:
                d.append(f'C{p(seg.c1)} {p(seg.c2)} {p(seg.end_point)}')
        d.append('Z')
        parts.append(''.join(d))
    return ''.join(parts)


def halftone(coverage, region, pitch=5.0, sigma=5.0, rmin=0.45, rmax=1.9):
    """Regular hex-grid halftone whose dot size follows the blurred coverage of the traced dots."""
    reg = region.astype(float)
    num = ndi.gaussian_filter(coverage.astype(float), sigma * UP)
    den = ndi.gaussian_filter(reg, sigma * UP) + 1e-6
    c = num / den
    cell = pitch * pitch * np.sqrt(3) / 2
    h, w = coverage.shape
    out = []
    row = 0
    y = 0.0
    while y < h / UP:
        x = (pitch / 2) if row % 2 else 0.0
        while x < w / UP:
            iy, ix = int(y * UP), int(x * UP)
            if region[iy, ix]:
                r = float(np.sqrt(c[iy, ix] * cell / np.pi))
                if r >= rmin:
                    out.append([round(x, 2), round(y, 2), round(min(r, rmax), 2)])
            x += pitch
        y += pitch * np.sqrt(3) / 2
        row += 1
    return out


def hexcol(rgb):
    return '#%02x%02x%02x' % tuple(int(v) for v in rgb)


def main():
    src, out = sys.argv[1], sys.argv[2]
    removes, frees = [], []
    smooth_dots = '--smooth-dots' in sys.argv
    min_free = 150
    if '--min-free-ink' in sys.argv:
        min_free = float(sys.argv[sys.argv.index('--min-free-ink') + 1])
    auto_free = '--auto-free' in sys.argv
    args = sys.argv[3:]
    for i, a in enumerate(args):
        if a in ('--remove', '--free'):
            x, y, r = (float(v) for v in args[i + 1].split(','))
            (removes if a == '--remove' else frees).append((x * UP, y * UP, r * UP))
    img = load(src)
    h, w, _ = img.shape
    lum = img.mean(axis=2)
    yy, xx = np.mgrid[0:h, 0:w]

    OCEAN = (1, 104, 149)
    ink = (lum < 95) & ~near(img, OCEAN, 55)
    blob = near(img, OCEAN, 50)
    blab, bn = ndi.label(blob)
    bsz = ndi.sum(np.ones_like(blab), blab, index=np.arange(1, bn + 1))
    big = np.zeros(bn + 1, bool)
    big[1:] = bsz > 400 * UP * UP
    blob = big[blab]
    light = (lum > 205) & ((img.max(axis=2) - img.min(axis=2)) < 40)

    # background = light pixels connected to the border
    lab, _ = ndi.label(light)
    border = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    bg = np.isin(lab, list(border))

    # erase hearts: everything inside the given circles becomes blob (if the blob surrounds it) or bg
    blob_closed = ndi.binary_closing(blob, structure=np.ones((3, 3)), iterations=30)
    for cx, cy, r in removes:
        circ = (xx - cx) ** 2 + (yy - cy) ** 2 < r * r
        inside_blob = circ & blob_closed
        blob |= inside_blob
        bg |= circ & ~blob_closed
        ink &= ~circ
        light &= ~circ
    free_area = np.zeros_like(bg)
    for cx, cy, r in frees:
        free_area |= (xx - cx) ** 2 + (yy - cy) ** 2 < r * r
    objects = ~bg & ~blob & ~free_area
    # drop thin slivers of anti-aliased edge pixels between blob and background
    olab, on = ndi.label(ndi.binary_opening(objects, iterations=2))
    osz = ndi.sum(np.ones_like(olab), olab, index=np.arange(1, on + 1))
    okeep = np.zeros(on + 1, bool)
    okeep[1:] = osz > 300 * UP * UP
    objects = objects & ndi.binary_dilation(okeep[olab], iterations=3)
    blob = blob | (ndi.binary_dilation(blob, iterations=3) & ~objects & ~bg)

    # stipple dots vs line ink (dots are anti-aliased, so use a lighter threshold for them)
    local = ndi.median_filter(lum, size=9 * UP)
    blob_edge = ndi.binary_dilation(blob, iterations=3 * UP) & ndi.binary_dilation(~blob, iterations=3 * UP)
    ink = ink | ((lum < local - 35) & ~blob & ~blob_edge)
    for cx, cy, r in removes:
        ink &= ~((xx - cx) ** 2 + (yy - cy) ** 2 < r * r)
    ilab, n = ndi.label(ink)
    sizes = ndi.sum(np.ones_like(ilab), ilab, index=np.arange(1, n + 1))
    small = np.zeros(n + 1, bool)
    small[1:] = sizes < 40 * UP * UP / 4
    dots_mask = small[ilab] & ink
    line_ink = ink & ~dots_mask
    # drop specks of ink that sit on the blob or background (edge fringes), keep real lines
    llab, ln = ndi.label(line_ink)
    lsz = ndi.sum(np.ones_like(llab), llab, index=np.arange(1, ln + 1))
    on_obj = ndi.maximum(objects & ~ink, llab, index=np.arange(1, ln + 1)) if ln else []
    near_obj = ndi.maximum(ndi.binary_dilation(objects & ~ink, iterations=2), llab, index=np.arange(1, ln + 1)) if ln else []
    keep = np.zeros(ln + 1, bool)
    in_free = ndi.maximum(free_area, llab, index=np.arange(1, ln + 1)) if ln else []
    keep[1:] = (lsz >= min_free * UP * UP) | np.asarray(near_obj, bool) | np.asarray(in_free, bool)
    line_ink = keep[llab] & line_ink
    if auto_free and ln:
        # strokes standing on the background alone (route dashes, speed lines) become "free"
        lonely = np.zeros(ln + 1, bool)
        lonely[1:] = ~np.asarray(near_obj, bool)
        free_area = free_area | (lonely[llab] & line_ink)
    centers = ndi.center_of_mass(dots_mask, ilab, index=np.nonzero(small)[0])
    dsz = sizes[small[1:]]
    dots = [[round(c[1] / UP, 1), round(c[0] / UP, 1), round(float(np.sqrt(a / np.pi)) / UP, 2)]
            for c, a in zip(centers, dsz)
            if not np.isnan(c[0]) and objects[int(round(c[0])), int(round(c[1]))]]

    if smooth_dots:
        dots = halftone(dots_mask & objects, objects & ~line_ink)

    # coloured fills inside objects: classify non-ink, non-light object pixels by colour
    colour = objects & ~ink & ~light
    colour = ndi.binary_opening(colour, iterations=1)
    kmeans_k = int(sys.argv[sys.argv.index('--kmeans') + 1]) if '--kmeans' in sys.argv else 0
    if kmeans_k:
        # split touching colour regions (e.g. teal scooter against the blob) by palette cluster
        px = img[colour].astype(float)
        rng = np.random.default_rng(1)
        cent = px[rng.choice(len(px), kmeans_k, replace=False)]
        for _ in range(25):
            dd = ((px[:, None, :] - cent[None, :, :]) ** 2).sum(axis=2)
            lbl = dd.argmin(axis=1)
            cent = np.array([px[lbl == j].mean(axis=0) if (lbl == j).any() else cent[j] for j in range(kmeans_k)])
        cmap = np.zeros(colour.shape, np.int32)
        cmap[colour] = lbl + 1
        clab = np.zeros(colour.shape, np.int32)
        cn = 0
        for j in range(1, kmeans_k + 1):
            part = ndi.binary_opening(cmap == j, iterations=1)
            pl_, pn = ndi.label(part)
            clab[pl_ > 0] = pl_[pl_ > 0] + cn
            cn += pn
    else:
        clab, cn = ndi.label(colour)
    fills = []
    for i in range(1, cn + 1):
        m = clab == i
        area = m.sum()
        if area < 60 * UP * UP:
            continue
        mean = img[m].mean(axis=0)
        m = m | (ndi.binary_dilation(m, iterations=3) & dots_mask)
        holes = ndi.binary_fill_holes(m) & ~m
        hl0, hn0 = ndi.label(holes & light)
        if hn0:  # keep real highlights (bigger light holes), fill tiny light specks
            hs0 = ndi.sum(np.ones_like(hl0), hl0, index=np.arange(1, hn0 + 1))
            big_light = np.zeros(hn0 + 1, bool)
            big_light[1:] = hs0 >= 40 * UP * UP
            holes &= ~big_light[hl0]
        hl, hn = ndi.label(holes)
        if hn:
            hs = ndi.sum(np.ones_like(hl), hl, index=np.arange(1, hn + 1))
            keep = np.zeros(hn + 1, bool)
            keep[1:] = hs < 120 * UP * UP
            m = m | keep[hl]
        m = ndi.binary_dilation(m, iterations=2) & objects
        fills.append({'color': hexcol(mean), 'd': trace(m, turd=20)})

    obj_fill = ndi.binary_fill_holes(ndi.binary_dilation(objects, iterations=1))
    blob_fill = ndi.binary_dilation(blob, iterations=2) | (blob_closed & obj_fill)
    data = {
        'size': w // UP,
        'blob': {'color': hexcol(img[blob].mean(axis=0)) if blob.any() else '#016895',
                 'd': trace(ndi.gaussian_filter(blob_fill.astype(float), 2.5) > 0.5, turd=40)},
        'objects': trace(obj_fill & ~blob, turd=30),
        'fills': fills,
        'ink': trace(line_ink & ~free_area, turd=6, alpha=1.0, tol=0.2),
        'free': trace(line_ink & free_area, turd=6, alpha=1.0, tol=0.2),
        'inkColor': hexcol(img[line_ink].mean(axis=0)),
        'dots': dots,
    }
    with open(out, 'w') as f:
        json.dump(data, f)
    print('fills', len(fills), 'dots', len(dots), 'ink chars', len(data['ink']))


if __name__ == '__main__':
    main()
