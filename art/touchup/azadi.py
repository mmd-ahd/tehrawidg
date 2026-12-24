"""Pixel touch-ups for azadi.png: light from the upper left, unbroken flutes, even windows, regular lattice.
Input is the pixelized 80x64 sprite; symmetric about x = 39.5."""
import json, pathlib, sys
import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
P = {n: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,) for n, h in json.loads((ROOT / "art/app/palette.json").read_text())["colors"]}
a = np.array(Image.open(sys.argv[1]).convert("RGBA"))
solid = lambda y, x: a[y, x, 3] > 0
is_ = lambda y, x, *n: any(tuple(a[y, x]) == P[k] for k in n)
LEG_TOP, BASE = 41, 63

# Legs: clear speckles, light the left one, shade the right one, keep the dark inner reveal.
for y in range(LEG_TOP, BASE + 1):
    for side in (0, 1):
        m = (lambda x: x) if side == 0 else (lambda x: 79 - x)
        xs = [x for x in range(40) if solid(y, m(x))]
        if not xs:
            continue
        inner = max(xs)
        while inner > min(xs) and is_(y, m(inner), "marble_mid", "marble_dim", "earth", "ink", "tile", "tile_deep"):
            inner -= 1
        inner = max(inner, 27)
        for x in xs:
            if x <= inner and x < 32:
                a[y, m(x)] = P["marble_lit" if side == 0 else "marble"]
        a[y, m(min(xs))] = P["snow" if side == 0 else "marble_mid"]

# Flutes: one-pixel lines that follow the leg's curve.
for foot, head, top in ((7, 26, 42), (12, 27.4, 45), (17, 28.6, 48), (22, 29.6, 52)):
    for y in range(top, BASE + 1):
        t = (BASE - y) / (BASE - LEG_TOP)
        x = round(foot + (head - foot) * t ** 0.88)
        for side, c in ((0, "marble"), (1, "marble_mid")):
            xx = x if side == 0 else 79 - x
            if is_(y, xx, "marble_lit" if side == 0 else "marble"):
                a[y, xx] = P[c]

# Lattice: turquoise field with regular cream diamonds.
for y in range(28, 50):
    for x in range(30, 50):
        if is_(y, x, "tile", "tile_deep") or (solid(y, x) and 32 <= y <= 45 and abs(x - 39.5) < (y - 29) * 0.62 and abs(x - 39.5) < 6.6
                                                and not is_(y, x, "earth", "marble_dim")):
            d = abs(x - 39.5) - 0.5
            on_line = (d + y) % 6 == 0 or (d - y) % 6 == 0
            a[y, x] = P["marble_lit" if on_line and x < 40 else "marble" if on_line else "tile" if x < 42 else "tile_deep"]

# Windows: one even row in the centre, two slots on each side wing.
for y in range(15, 21):
    for x in (*range(26, 30), *range(34, 46), *range(50, 54)):
        if solid(y, x):
            a[y, x] = P["marble_lit" if x < 47 else "marble"]
for x in range(36, 45, 2):
    a[17:19, x] = P["marble_dim"]
for x in (27, 29, 50, 52):
    a[18:20, x] = P["marble_dim"]
# Arch jambs: the same one-pixel dark edge on both sides.
for y in range(44, BASE + 1):
    row = [x for x in range(30, 50) if not solid(y, x)]
    if row:
        for x in range(30, 50):
            if is_(y, x, "earth"):
                a[y, x] = P["marble_mid"]
        a[y, min(row) - 1] = a[y, max(row) + 1] = P["earth"]
Image.fromarray(a).save(sys.argv[2])
