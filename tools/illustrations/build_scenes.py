"""Builds onboarding scenes 1-3 from the scene-1 reference.

Scene 1 keeps the phone with a water drop; scene 2 shows a delivery route on the phone; scene 3
shows a calendar and empty (pale) jugs. All share the traced mascot, line work and smooth halftone.
usage: python3 build_scenes.py ref.jpg workdir
"""
import json
import math
import os
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
FREE = ['--free', '340,267,36', '--free', '371,300,13', '--free', '166,663,22']
SCREEN = {'cx': 263.7, 'cy': 433.7, 'rot': -10.7}


def face():
    tilt = math.atan2(572 - 527, 670 - 190)  # follow the body axis: base (527,670) -> tip (572,190)
    d, left = 128, (452, 468)
    right = (left[0] + d * math.cos(tilt), left[1] + d * math.sin(tilt))
    return {'left': list(left), 'right': [round(right[0], 1), round(right[1], 1)], 'color': '#0F6896'}


def lighten(hexc, k):
    r, g, b = (int(hexc[i:i + 2], 16) for i in (1, 3, 5))
    r, g, b = (round(v + (255 - v) * k) for v in (r, g, b))
    return '#%02x%02x%02x' % (r, g, b)


def run(*cmd):
    subprocess.run(cmd, check=True)


def main():
    ref, work = sys.argv[1], sys.argv[2]
    os.makedirs(work, exist_ok=True)
    plain, clear = os.path.join(work, 'prep_plain.png'), os.path.join(work, 'prep_clear.png')
    run('python3', os.path.join(HERE, 'prep_order.py'), ref, plain)
    run('python3', os.path.join(HERE, 'prep_order.py'), ref, clear, '--clear-screen')
    for name, src, screen, empty in [('order', plain, None, False), ('track', clear, 'route', False),
                                     ('schedule', clear, 'calendar', True)]:
        out = os.path.join(HERE, 'scenes', f'{name}.json')
        run('python3', os.path.join(HERE, 'trace_reference.py'), src, out, '--smooth-dots', *FREE)
        data = json.load(open(out))
        data['face'] = face()
        if screen:
            data['screen'] = dict(SCREEN, kind=screen)
        if empty:
            # jugs sit at x > 620, y > 440: make them pale like empty jugs
            import re
            for f in data['fills']:
                xs = [float(v) for v in re.findall(r'(-?\d+\.?\d*),', f['d'])]
                if xs and min(xs) > 615:
                    f['color'] = lighten(f['color'], 0.62)
        json.dump(data, open(out, 'w'))


if __name__ == '__main__':
    main()
