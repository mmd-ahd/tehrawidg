"""Valiasr Street. usage: valiasr.py SUMMER_TREE WINTER_TREE SHOPS
The strips are 320 wide, with column 80 at the left edge of the 160-wide frame."""
import sys
import numpy as np
from common import P, NONE, load, rect, rows, save, swap

# Houses, cut from the generated row and put in a new order: low ones and a side street on the left, for the text.
s = load(sys.argv[3])
s = swap(s, marble_dim="slate", asphalt="marble_dim")       # windows can be lit
low, brick, rest = s[:, 131:148], s[:, 46:67], s[:, 67:160]
low = low.copy(); low[:19] = NONE
brick = brick.copy(); brick[:19] = NONE
street = np.zeros((44, 9, 4), np.uint8)
street[42:] = s[42:, 131:140]
left = np.concatenate([low, brick, street, low, brick[:, ::-1], low, street, brick, low, street[:, :3]], 1)
row = np.concatenate([left, rest, s[:, 5:]], 1)[:, :320]
out = np.zeros((44, 320, 4), np.uint8)
out[:, :row.shape[1]] = row
if row.shape[1] < 320:
    out[:, row.shape[1]:] = row[:, :320 - row.shape[1]]
save(out, "valiasr_shops")
print("the tall houses start at frame column", left.shape[1] - 80)

w = load(sys.argv[2])
w = np.concatenate([w[:48], w[60:]], 0)                      # a shorter trunk, as tall as the summer tree
save(w, "plane_tree_bare")
t = load(sys.argv[1])
save(t, "plane_tree")
for name, tree, step in (("trees", t, 25), ("trees_bare", w, 38)):
    strip = np.zeros((62, 320, 4), np.uint8)
    for i, x in enumerate(range(172, 345, step)):
        art = tree[:, ::-1] if i % 2 else tree
        x0 = x - art.shape[1] // 2
        part = art[:, :max(0, 320 - x0)]
        on = part[..., 3] > 0
        strip[:, x0:x0 + part.shape[1]][on] = part[on]
    save(strip, f"valiasr_{name}")

# Pavement, the water channel (joob), the green and white kerb and the road.
g = np.zeros((16, 320, 4), np.uint8)
rect(g, 0, 0, 320, 3, "marble"), rect(g, 0, 0, 320, 1, "marble_lit")
for x in range(0, 320, 10):
    g[1:3, x] = P["marble_mid"]
rect(g, 0, 3, 320, 2, "slate")
for x in range(0, 320, 14):
    rect(g, x + (x // 14 % 3), 3, 6, 1, "tile_pale")
for x in range(0, 320, 5):
    rect(g, x, 5, 5, 2, "plane" if x // 5 % 2 else "snow")
rect(g, 0, 7, 320, 9, "asphalt"), rect(g, 0, 7, 320, 1, "ink")
save(g, "valiasr_road")
