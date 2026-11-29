"""Renders the scene SVGs to transparent PNG masters and density WebPs for Android."""
import os, subprocess, sys
from PIL import Image

repo = sys.argv[1]
names = ['order', 'track', 'schedule', 'welcome']
densities = {'mdpi': 300, 'hdpi': 450, 'xhdpi': 600, 'xxhdpi': 900, 'xxxhdpi': 1200}
os.makedirs(f'{repo}/docs/assets/onboarding', exist_ok=True)
for n, night in [(n, night) for night in (False, True) for n in names]:
    suffix = '_night' if night else ''
    master = f'{repo}/docs/assets/onboarding/onboarding_{n}{suffix}.png'
    subprocess.run(['node', 'render.js', f'onboarding_{n}{suffix}.svg', master, '2048'], check=True)
    im = Image.open(master).convert('RGBA')
    for d, px in densities.items():
        out_dir = f'{repo}/app/src/main/res/drawable-{"night-" if night else ""}{d}'
        os.makedirs(out_dir, exist_ok=True)
        out = f'{out_dir}/onboarding_{n}.webp'
        im.resize((px, px), Image.LANCZOS).save(out, 'WEBP', quality=90, method=6)
    print(n, suffix, os.path.getsize(out) // 1024, 'KB')
