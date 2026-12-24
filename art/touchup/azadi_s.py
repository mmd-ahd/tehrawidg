"""Square-format Azadi (56x40 canvas): same rules as azadi.py with fewer details."""
import json, pathlib, sys
import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
P = {n: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,) for n, h in json.loads((ROOT / "art/app/palette.json").read_text())["colors"]}
a = np.array(Image.open(sys.argv[1]).convert("RGBA"))
H, W = a.shape[:2]
xs = np.where(a[..., 3].any(0))[0]
mid2 = xs.min() + xs.max()                       # twice the symmetry axis
top = np.where(a[..., 3].any(1))[0].min()
solid = lambda y, x: a[y, x, 3] > 0
is_ = lambda y, x, *n: any(tuple(a[y, x]) == P[k] for k in n)
leg = top + round(29 / 52 * (H - top))           # row where the legs begin
half = (mid2 + 1) // 2
for y in range(leg, H):
    gap = [x for x in range(half - 9, half + 9) if not solid(y, x)]
    row = [x for x in range(half) if solid(y, x)]
    if not row:
        continue
    inner = (min(gap) - 1) if gap else half - 6
    for x in row:
        if x <= inner:
            d = inner - x
            left, right = ("earth", "earth") if d == 0 and gap else ("marble_mid", "marble_mid") if d in (1, 2) and gap else ("marble_lit", "marble")
            a[y, x], a[y, mid2 - x] = P[left], P[right]
    a[y, row[0]], a[y, mid2 - row[0]] = P["snow"], P["marble_mid"]
for foot, head in ((6, 18), (11, 19.5)):
    for y in range(leg + 3, H):
        t = (H - 1 - y) / (H - 1 - leg)
        x = xs.min() + round(foot + (head - foot) * t ** .88)
        if is_(y, x, "marble_lit"):
            a[y, x], a[y, mid2 - x] = P["marble"], P["marble_mid"]
for y in range(top + 2, top + 8):
    for x in range(half - 5, half + 5):
        if solid(y, x):
            a[y, x] = P["marble_lit"]
for x in range(half - 4, half + 4, 2):
    a[top + 4, x] = P["marble_dim"]
for y in range(top + 10, H):
    for x in range(half - 8, half + 8):
        if is_(y, x, "tile"):
            d = abs(2 * x - mid2) // 2
            a[y, x] = P["marble" if (d + y) % 5 == 0 else "tile" if 2 * x <= mid2 + 2 else "tile_deep"]
Image.fromarray(a).save(sys.argv[2])
