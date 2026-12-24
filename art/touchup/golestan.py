"""Golestan Palace, Shams-ol-Emareh from the west end of the pool. No arguments.

Drawn here from the site notes and photos, because the image service stopped before its turn. The view is to the east,
so the sun is on the right: right edges are light and left edges dark. Strips are 320 wide, their middle column 160 is
the axis of the pool."""
import numpy as np
from common import NONE, P, rect, rows, save

KEY = dict(d="dust", c="clay", b="brick", e="earth", t="tile", T="tile_pale", D="tile_deep", m="marble_lit", M="marble", r="rose", i="ink",
           w="snow", l="lamp", s="slate", a="asphalt", o="amber", R="anar", g="plane", G="plane_dim", L="plane_lit")


def arch(a, x, y, w, h, inside, edge=None):
    """A round-shouldered pointed arch."""
    cut = {3: (1,), 5: (1, 0), 7: (2, 1), 9: (3, 1, 1), 11: (4, 2, 1)}.get(w, (1,))
    for j in range(h):
        c = cut[j] if j < len(cut) else 0
        rect(a, x + c, y + j, w - 2 * c, 1, inside)
        if edge:
            rect(a, x + c, y + j, 1, 1, edge)


def mirrored(left, axis):
    """Copies columns left of the axis to its right side."""
    right = left[:, :axis][:, ::-1]
    left[:, axis + 1:axis + 1 + right.shape[1]] = right[:, :left.shape[1] - axis - 1]


# The Edifice of the Sun: 77 x 60, axis in column 38.
W, H, AX = 77, 60, 38
a = np.zeros((H, W, 4), np.uint8)
BASE = 34
# Base: two storeys of patterned tiles.
rect(a, 0, BASE, W, H - BASE, "dust")
rect(a, 0, BASE, W, 1, "marble_lit"), rect(a, 0, BASE + 1, W, 1, "clay")
for x in range(1, AX, 2):
    rect(a, x, BASE + 2, 1, 1, "tile")
# One wing of the base: panels of tiles around a big window, a small door below.
rect(a, 1, BASE + 4, 1, 15, "tile"), rect(a, 19, BASE + 4, 1, 15, "tile"), rect(a, 4, BASE + 4, 1, 15, "clay"), rect(a, 16, BASE + 4, 1, 15, "clay")
for y in range(BASE + 4, BASE + 19, 3):
    for x in (2, 17):
        rows(a, x, y, "rt", "tm", **KEY)
rows(a, 5, BASE + 4, ".oo.ttt.oo.", "ooottTttooo", **KEY)
arch(a, 6, BASE + 7, 9, 12, "earth", "clay")
rows(a, 7, BASE + 11, "obobobo", "bbbbbbb", "obobobo", "bbbbbbb", "obobobo", "bbbbbbb", "obobobo", "bbbbbbb", **KEY)
rect(a, 0, BASE + 19, 21, 1, "clay")
rect(a, 0, H - 6, 21, 6, "marble_lit"), rect(a, 0, H - 1, 21, 1, "marble")
arch(a, 8, H - 6, 5, 6, "earth"), rect(a, 10, H - 5, 1, 5, "brick")
# The open porch: mirror hall inside, two marble columns.
rect(a, 21, BASE + 3, 18, 18, "earth"), rect(a, 21, BASE + 3, 18, 1, "marble"), rect(a, 21, BASE + 4, 1, 17, "marble")
for x, w in ((24, 5), (35, 7)):
    arch(a, x, BASE + 10, w, 11, "brick"), rect(a, x + 1, BASE + 13, w - 2, 8, "slate")
rows(a, 23, BASE + 5, "s.s.s.s.s.s.s.s.", ".s.s.s.s.s.s.s.s", "s...s...s...s...", **KEY)
rect(a, 31, BASE + 5, 2, 16, "marble_lit"), rect(a, 31, BASE + 5, 1, 16, "marble"), rect(a, 30, BASE + 4, 4, 2, "marble_lit"), rect(a, 30, BASE + 19, 4, 2, "marble_lit")
rect(a, 21, BASE + 21, 18, 5, "marble_lit")
rows(a, 25, BASE + 22, "tTttgTttTtgtTt", "gLggLgggLggLgg", **KEY)       # the tile panel under the porch
rect(a, 21, H - 1, 18, 1, "marble")
# A tower: a set-back shaft with three floors, a wide dark roof and an open pavilion.
X = 8
rect(a, X, 10, 21, BASE - 10, "dust"), rect(a, X, 10, 1, BASE - 10, "clay")
for n, y in enumerate((11, 18, 25)):
    rect(a, X + 3, y, 15, 5, "earth" if n < 2 else "dust")           # open floors, the lowest one is closed
    if n < 2:
        arch(a, X + 7, y, 7, 5, "brick"), rect(a, X + 9, y + 2, 3, 3, "slate")
        for x in (5, 15):
            rect(a, X + x, y, 1, 5, "ember")                         # thin red posts
        rect(a, X + 2, y + 5, 17, 1, "marble_lit"), rect(a, X + 2, y + 6, 17, 1, "clay")
        for x in range(X + 3, X + 18, 2):
            rect(a, x, y + 4, 1, 1, "marble")
    else:
        for x in (1, 7, 13):
            arch(a, X + 1 + x, y + 2, 5, 5, "tile" if x != 7 else "slate", "tile_deep")
        rect(a, X, y + 8, 21, 1, "clay")
    rows(a, X + 1, y + 1, "t", "r", "t", **KEY), rows(a, X + 19, y + 1, "t", "r", "t", **KEY)
rect(a, X - 2, 8, 25, 1, "brick"), rect(a, X - 1, 9, 23, 1, "earth")
rows(a, X + 5, 1, ".....e.....", "....eee....", "..eebbbee..", ".eebbbbbee.", "..d.c.c.d..", "..d.c.c.d..", "..mmmmmmm..", **KEY)
# Between the towers: turquoise windows and the clock.
rect(a, 29, 24, 10, BASE - 24, "dust"), rect(a, 29, 23, 10, 1, "marble_lit")
for x in range(29, 39, 2):
    rect(a, x, 22, 1, 1, "marble")
arch(a, 30, 26, 5, 7, "tile", "tile_deep"), arch(a, 36, 26, 5, 7, "tile", "tile_deep")
mirrored(a, AX)
rect(a, 36, 26, 5, 7, "dust"), arch(a, 36, 26, 5, 7, "tile", "tile_deep")
rows(a, 34, 11, "....e....", "...eee...", "..eeeee..", "..dwwwc..", "..wwiww..", "..wwiiw..", "..dwwwc..", "..ddddc..", "..dtrtc..", "..ddddc..", "..dtrtc..", ".mmmmmmm.", **KEY)
for y in range(H):                                                   # light from the right
    on = np.where(a[y, :, 3])[0]
    if y >= 10 and len(on) > 50:
        a[y, on[0]] = P["clay"]
        if tuple(a[y, on[-1]]) == P["clay"] or tuple(a[y, on[-1]]) == P["dust"]:
            a[y, on[-1]] = P["marble_lit"]
rect(a, 50 + 18, 10, 1, 24, "marble_lit")
save(a, "golestan_shams")

# A small one for square widgets: two thirds as large, 51 x 40.
W, H, AX, BASE = 51, 40, 25, 22
s = np.zeros((H, W, 4), np.uint8)
rect(s, 0, BASE, W, H - BASE, "dust"), rect(s, 0, BASE, W, 1, "marble_lit")
for x in range(1, AX, 2):
    rect(s, x, BASE + 1, 1, 1, "tile")
rows(s, 1, BASE + 3, "t.........t", "r.........r", "t.........t", "r.........r", "t.........t", "r.........r", "t.........t", "r.........r", "t.........t", **KEY)
arch(s, 3, BASE + 4, 7, 8, "earth"), rows(s, 4, BASE + 7, "obobo", "bbbbb", "obobo", "bbbbb", "obobo", **KEY)
rect(s, 0, H - 5, 14, 5, "marble_lit"), rect(s, 0, H - 1, 14, 1, "marble"), arch(s, 5, H - 5, 3, 5, "earth")
rect(s, 14, BASE + 3, 12, 11, "earth"), rect(s, 14, BASE + 3, 12, 1, "marble"), rect(s, 14, BASE + 3, 1, 11, "marble")
arch(s, 16, BASE + 7, 3, 7, "brick"), arch(s, 23, BASE + 7, 5, 7, "brick"), rect(s, 24, BASE + 9, 3, 5, "slate")
rect(s, 20, BASE + 4, 1, 10, "marble_lit"), rect(s, 19, BASE + 4, 3, 1, "marble_lit"), rect(s, 19, BASE + 13, 3, 1, "marble_lit")
rect(s, 14, BASE + 14, 12, 4, "marble_lit"), rows(s, 16, BASE + 15, "tTgtTtgTtt", "gLgLggLggL", **KEY), rect(s, 14, H - 1, 12, 1, "marble")
X = 5
rect(s, X, 7, 14, BASE - 7, "dust"), rect(s, X, 7, 1, BASE - 7, "clay")
for y in (7, 12):
    rect(s, X + 2, y, 10, 3, "earth"), rect(s, X + 5, y, 4, 3, "brick"), rect(s, X + 6, y + 1, 2, 2, "slate")
    rect(s, X + 3, y, 1, 3, "ember"), rect(s, X + 10, y, 1, 3, "ember"), rect(s, X + 1, y + 3, 12, 1, "marble_lit")
for x in (2, 6, 10):
    rect(s, X + x, 18, 3, 3, "tile"), rect(s, X + x, 17, 3, 1, "tile_deep")
rect(s, X - 1, 5, 16, 1, "brick"), rect(s, X, 6, 14, 1, "earth")
rows(s, X + 3, 0, "...ee...", "..ebbe..", ".ebbbbe.", "..d..d..", "..mmmm..", **KEY)
rect(s, 19, 16, 7, BASE - 16, "dust"), rect(s, 19, 15, 7, 1, "marble_lit"), rect(s, 20, 17, 3, 4, "tile"), rect(s, 24, 17, 2, 4, "tile")
mirrored(s, AX)
rows(s, 22, 7, "..eee..", ".eeeee.", "..www..", "..wiw..", "..www..", "..drd..", "..dtd..", "..ddd..", **KEY)
rect(s, 0, BASE + 2, 1, H - BASE - 2, "clay"), rect(s, W - 1, BASE + 2, 1, H - BASE - 2, "marble_lit"), rect(s, 45, 7, 1, BASE - 7, "marble_lit")
save(s, "golestan_shams_s")

# The long wings: tiled arcades on the left, white stone on the right. 24 rows.
W, H = 320, 23
w = np.zeros((H, W, 4), np.uint8)
rect(w, 0, 0, 160, H, "dust"), rect(w, 0, 0, 160, 1, "marble_lit"), rect(w, 0, 1, 160, 1, "clay")
rect(w, 0, 10, 160, 1, "clay"), rect(w, 0, 19, 160, 4, "marble"), rect(w, 0, 19, 160, 1, "marble_lit")
for x in range(0, 160, 10):
    arch(w, x + 2, 3, 5, 7, "tile" if x // 10 % 3 else "slate", "tile_deep")
    rows(w, x + 8, 4, "t", "r", "t", "r", **KEY)
    arch(w, x + 1, 12, 7, 7, "brick", "clay"), rect(w, x + 3, 14, 3, 5, "earth")
    rows(w, x + 8, 13, "t", "m", "t", "m", **KEY)
rect(w, 160, 0, 160, H, "snow"), rect(w, 160, 0, 160, 1, "mist"), rect(w, 160, 2, 160, 1, "mist"), rect(w, 160, 19, 160, 4, "mist"), rect(w, 160, 19, 160, 1, "snow")
for x in range(162, 320, 14):
    arch(w, x + 3, 5, 7, 14, "slate", "haze"), rect(w, x + 6, 6, 1, 13, "mist"), rect(w, x + 3, 11, 7, 1, "mist")
    rect(w, x, 3, 1, 16, "mist")
save(w, "golestan_wings")

# The garden: terrace, lawns with flower beds, and the pool that comes towards the viewer. 18 rows.
H = 18
g = np.zeros((H, W, 4), np.uint8)
rect(g, 0, 0, W, 2, "marble_lit"), rect(g, 0, 1, W, 1, "marble")
rect(g, 0, 2, W, H - 2, "plane")
for x in range(0, W, 3):                                             # a clipped hedge with red flowers in front
    rect(g, x, 2, 3, 2, "plane_dim"), rect(g, x + x // 3 % 2, 2, 1, 1, "plane")
    if x // 3 % 4 != 3:
        rect(g, x + 1, 5, 1, 1, ("ember", "rose", "anar")[x // 3 % 3])
rect(g, 0, 4, W, 1, "plane_lit")
for y in range(8, H, 4):
    for x in range(y * 5 % 17, W, 17):
        rect(g, x, y, 6, 1, "plane_lit")
for y in range(1, H):
    pool, rim, path = 10 + y * 1.5, 1 + y * .12, 6 + y * .75
    for x in range(W):
        d = abs(x + .5 - 160)
        if d < pool:
            g[y, x] = P["tile_pale"]
        elif d < pool + rim:
            g[y, x] = P["snow"]
        elif d < pool + rim + path:
            g[y, x] = P["marble" if (x + y * 3) % 9 else "marble_mid"]
        elif d < pool + rim + path + 1:
            g[y, x] = P["plane_dim"]
rect(g, 148, 1, 25, 1, "snow")
for y in range(3, H):                                                # the towers and the porch in the water
    shift = (0, 1, 0, -1)[y % 4]
    if y % 3 != 2:
        for x0, half in ((160 - 19, 6), (160 + 20, 6), (160, 4)):
            for x in range(x0 - half + shift, x0 + half + shift):
                if (g[y, x] == P["tile_pale"]).all():
                    g[y, x] = P["tile"]
f = np.zeros((14, W, 4), np.uint8)
for x, y, k in ((160, 13, 1), (147, 11, 0), (173, 11, 0)):           # three jets
    rows(f, x - 2, y - 4 - k, *((".w.w.",) * k), "w...w" if k else ".w.w.", ".www.", "..w..", "..w..", "m.w.m", **KEY)
pool = g.copy()                                                      # the water has its own colours at night
water = (g == P["tile_pale"]).all(-1) | (g == P["tile"]).all(-1)
pool[~water] = NONE
save(g, "golestan_garden"), save(pool, "golestan_pool"), save(f, "golestan_fountains")

# Trees: plane trees that turn in autumn and slim dark pines. Low ones on the left, under the text.
H = 48
planes, pines = np.zeros((H, W, 4), np.uint8), np.zeros((H, W, 4), np.uint8)


def plane_tree(x, r, h):
    rect(planes, x - 1, H - h + r, 2, h - r, "clay"), rect(planes, x - 1, H - h + r, 1, h - r, "brick")
    cy = H - h + r
    for y in range(cy - r, cy + r):
        for px in range(x - r - 1, x + r + 2):
            dx, dy = px + .5 - x, y + .5 - cy
            wave = r + .8 * np.sin(np.arctan2(dy, dx) * 7 + x)
            if 0 <= px < W and dx * dx + dy * dy * 1.15 < wave * wave:
                lump = (np.sin(px * 1.25 + x) + np.cos(y * 1.5 + px * .4)) + (dx - dy * 1.3) / r * 1.7
                planes[y, px] = P["plane_lit" if lump > 1.5 else "plane" if lump > -1 else "plane_dim"]


def pine(x, h):
    for j in range(h - 3):
        half = 1 + int((j / (h - 3)) * 2.6 + (j % 4) * .35)
        rect(pines, max(0, x - half), H - h + j, half * 2 + 1, 1, "plane_dim")
        rect(pines, min(W - 1, x + half - 1), H - h + j, 1, 1, "plane")
    rect(pines, x, H - 3, 1, 3, "earth")


for x, h in ((12, 21), (34, 19), (52, 22), (100, 20), (113, 18), (205, 26), (232, 30), (300, 28)):
    pine(x, h)
for x, r, h in ((22, 7, 21), (66, 7, 20), (86, 8, 22), (217, 11, 34), (246, 10, 30), (268, 12, 36), (290, 9, 28), (312, 11, 34)):
    plane_tree(x, r, h)
save(planes, "golestan_planes"), save(pines, "golestan_pines")
