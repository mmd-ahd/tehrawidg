"""Horizon touch-ups: round mosque dome, regular apartment windows, cool grey slab, street-light masts.
The strip is 320 px wide and centred on the tower's axis (x = 160)."""
import json, pathlib, sys
import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
P = {n: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,) for n, h in json.loads((ROOT / "art/app/palette.json").read_text())["colors"]}
a = np.array(Image.open(sys.argv[1]).convert("RGBA"))
H = a.shape[0]
green = lambda y, x: a[y, x, 3] > 0 and tuple(a[y, x]) in (P["plane"], P["plane_dim"])
tree = [next(y for y in range(H) if green(y, x)) for x in range(320)]      # top of the trees in each column

def clear(x0, x1):
    for x in range(x0, x1):
        a[:tree[x], x] = 0
def put(y, x, c):
    if 0 <= y < tree[x]:
        a[y, x] = P[c]

# Mosque: one round white dome on a drum, just right of the axis, as in the photos.
clear(150, 170)
base = min(tree[157:166])
for i, half in enumerate((0, 1, 2, 2)):
    for x in range(161 - half, 162 + half):
        put(base - 6 + i, x, "snow" if x < 162 else "mist")
for x in range(157, 166):
    for y in range(base - 2, H):
        put(y, x, "marble_lit" if x < 162 else "marble")

# Grey slab tower.
slab = [x for x in range(192, 210) if a[:tree[x], x, 3].any()]
x0, x1 = min(slab), max(slab)
top = min(y for y in range(H) if a[y, (x0 + x1) // 2, 3])
for x in range(x0, x1 + 1):
    for y in range(top, H):
        put(y, x, "slate" if x > x1 - 3 else "mist" if (y - top) % 2 else "haze")

# Apartment slabs with even rows of windows.
clear(209, 320)
for n, x in enumerate(range(210, 312, 13)):
    t = 1 + n % 2
    for xx in range(x, x + 12):
        for y in range(t, H):
            shade = xx >= x + 9
            win = not shade and (xx - x) % 3 == 1 and (y - t) % 2 == 1
            put(y, xx, "marble_dim" if win else "clay" if shade else "dust")

# Tall light masts around the ring.
for x in (18, 62, 104, 134, 188, 262):
    for y in range(3, H):
        put(y, x, "asphalt")
    for xx in (x - 1, x + 1):
        put(3, xx, "marble_mid")
Image.fromarray(a).save(sys.argv[2])
