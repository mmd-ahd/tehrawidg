"""Darband teahouses, looking up the valley to the north. No arguments.

Drawn here from the site notes and photos, because the image service stopped before its turn. Strips are 320 wide, column
80 is the left edge of the 160-wide frame. The left slope stays low, so that the text has only sky behind it."""
import random
import numpy as np
from scipy import ndimage
from common import NONE, P, rect, rows, save

W = 320
rnd = random.Random(1950)


def ridge(points, rough, seed):
    """The height of a mountain at every column, with small steps like broken rock."""
    dice = random.Random(seed)
    xs, ys = zip(*points)
    line = np.interp(range(W), xs, ys)
    offset, out = 0.0, []
    for x in range(W):
        if x % 3 == 0:
            offset = offset * .6 + dice.uniform(-rough, rough)
        out.append(int(round(line[x] + offset)))
    return out


def slope(a, top, bottom, lit, shade, dark, seed, lean):
    """Rock faces, lit from the left. A smooth random surface, stretched down the slope, decides which face looks where.
    [lean] is how far the faces drift sideways per row."""
    noise = np.random.default_rng(seed)
    def surface(sx, sy):
        field = ndimage.gaussian_filter(noise.standard_normal((160, W + 240)), (sy, sx))
        return field / field.std()
    rough = surface(4.2, 5.5) * 1.0 + surface(1.7, 2.6) * .42
    light = np.zeros((bottom, W))
    for x in range(W):
        for y in range(max(0, top[x]), bottom):
            depth = y - top[x]
            px = int(x + 120 - lean * depth)
            light[y, x] = (rough[depth + 20, px] - rough[depth + 20, px + 2]) * 2.2 + .35 - depth * .012
    steps = np.where(light > .45, 2, np.where(light > -.75, 1, 0))
    steps = ndimage.median_filter(steps, 3)
    for x in range(W):
        for y in range(max(0, top[x]), bottom):
            a[y, x] = P[(dark, shade, lit)[steps[y, x]]]


# The valley: Tochal far behind, then the right slope, then the left one. 62 rows, the first is row 6 of the scene.
H = 62
far = np.zeros((H, W, 4), np.uint8)
top = ridge([(0, 42), (60, 40), (96, 36), (118, 33), (140, 30), (152, 31), (172, 35), (200, 38), (320, 40)], .8, 3)
slope(far, top, H, "mist", "haze", "slate", 5, .5)
for x in range(W):                                           # snow lies on top, in tongues
    for y in range(top[x], top[x] + 3 + (x * 5 % 7) // 2):
        if 0 <= y < H:
            far[y, x] = P["snow" if (x + y) % 5 else "mist"]
save(far, "darband_tochal")
a = np.zeros((H, W, 4), np.uint8)
top = ridge([(0, 62), (138, 62), (150, 50), (170, 38), (186, 26), (204, 14), (222, 5), (238, 2), (256, 8), (274, 6), (296, 14), (320, 11)], 1.4, 11)
slope(a, top, H, "dust", "clay", "brick", 7, -.8)
top = ridge([(0, 33), (60, 34), (84, 36), (100, 39), (120, 44), (138, 50), (156, 58), (170, 63), (320, 63)], 1.2, 23)
slope(a, top, H, "dust", "clay", "brick", 9, .9)
save(a, "darband_slopes")

# Trees on both banks: walnuts and planes that turn in autumn. 40 rows, the first is row 24.
H = 40
t = np.zeros((H, W, 4), np.uint8)


def crown(x, y, r, wide=1.0):
    for py in range(int(y - r) - 1, int(y + r) + 2):
        for px in range(int(x - r * wide) - 1, int(x + r * wide) + 2):
            dx, dy = (px + .5 - x) / wide, py + .5 - y
            edge = r + .9 * np.sin(np.arctan2(dy, dx) * 6 + x * 1.7)
            if dx * dx + dy * dy < edge * edge and 0 <= py < H and 0 <= px < W:
                lump = np.sin(px * 1.15 + x) + np.cos(py * 1.45 + px * .5) - (dx + dy * 1.4) / r * 1.7
                t[py, px] = P["plane_lit" if lump > 1.35 else "plane" if lump > -1.1 else "plane_dim"]


for x, y, r in ((4, 30, 8), (20, 32, 7), (38, 29, 8), (54, 32, 7), (68, 30, 7), (84, 28, 8), (99, 31, 7), (113, 28, 8), (127, 31, 7), (140, 33, 6), (153, 34, 5),
                (163, 33, 5), (232, 19, 11), (222, 28, 9), (246, 24, 11), (262, 18, 12), (276, 27, 10), (292, 21, 11), (308, 26, 11)):
    rect(t, x - 1, int(y), 2, H - int(y), "brick")
    crown(x, y, r)
save(t, "darband_trees")

# The orange teahouse on its rock: 60 x 40.
W0, H0 = 60, 40
h = np.zeros((H0, W0, 4), np.uint8)
KEY = dict(o="amber", O="ember", c="clay", b="brick", e="earth", l="lamp", d="dust", r="anar", R="ember", i="ink", s="slate", S="haze", w="snow", m="marble_dim", M="marble_mid", g="plane", G="plane_dim", t="tile")
edge = [int(round(v)) for v in np.interp(range(W0), (0, 6, 12, 52, 60), (34, 27, 25, 25, 28))]
for x in range(W0):                                          # the rock wall
    for y in range(edge[x], H0):
        lump = np.sin(x * .9 + y * .35) + np.sin(y * 1.1 - x * .3)
        h[y, x] = P["marble_mid" if lump > .7 else "marble_dim" if lump > -.9 else "asphalt"]
rect(h, 10, 10, 46, 16, "amber"), rect(h, 10, 10, 1, 16, "taxi"), rect(h, 53, 10, 3, 16, "clay"), rect(h, 10, 24, 46, 2, "clay")
for x in range(10, 56, 4):                                   # battlements
    rect(h, x, 8, 2, 2, "amber"), rect(h, x, 8, 2, 1, "taxi")
rect(h, 10, 12, 46, 1, "clay")
for x in (14, 24, 34, 44):                                   # arched windows with light
    rows(h, x, 14, "..eee..", ".ellle.", "elleele", "ellelle", "eeeeeee", "ellelle", "ellelle", "ellelle", "eeeeeee", **KEY)
for x, w in ((13, 18), (34, 20)):                            # red awnings over the roof terrace
    rect(h, x + 1, 3, 1, 6, "earth"), rect(h, x + w - 2, 3, 1, 6, "earth")
    for i in range(w):
        stripe = "anar" if i // 3 % 2 else "ember"
        rect(h, x + i, 1, 1, 2, stripe)
        if i % 3 != 2:
            rect(h, x + i, 3, 1, 1, stripe)
    rect(h, x + 1, 0, w - 2, 1, "ember")
for i in range(12):                                          # steps with a railing down to the platforms
    y = 26 + i
    rect(h, 10 - i if i < 10 else 0, min(y, H0 - 1), 5, 1, "marble"), rect(h, max(0, 10 - i), min(y, H0 - 1), 1, 1, "snow")
for i in range(10):
    rect(h, 9 - i, 21 + i, 1, 1, "ink")
    if i % 3 == 0:
        rect(h, 9 - i, 21 + i, 1, 5, "ink")
for x, n in ((48, 9), (51, 12), (54, 10), (57, 8), (30, 5), (33, 4)):   # ivy
    for j in range(n):
        rect(h, x + j % 2, 26 + j, 2, 1, "plane" if j % 3 else "plane_dim")
h[H0 - 1:] = h[H0 - 2:H0 - 1]
save(h, "darband_teahouse")

# The bank with the platforms, 20 rows: row 50 of the scene to row 69.
H = 20
k = np.zeros((H, W, 4), np.uint8)
rect(k, 0, 13, W, 7, "marble_dim")
for x in range(0, W):                                        # a wall of river stones
    for y in range(13, H):
        cell = (x + (y // 3) * 4) % 8
        k[y, x] = P["asphalt" if y % 3 == 0 or cell == 0 else "marble_mid" if cell < 5 and y % 3 == 1 else "marble_dim"]
rect(k, 0, 12, W, 1, "marble_mid")


def takht(x, w):
    """A raised wooden platform with a red carpet, cushions at the back rail and a tray of tea."""
    rect(k, x, 5, w, 1, "brick")
    for i in range(0, w, 4):
        rect(k, x + i, 5, 1, 4, "brick")
    for i in range(2, w - 5, 7):
        rect(k, x + i, 6, 5, 3, "anar"), rect(k, x + i + 1, 7, 3, 1, "taxi")
    rect(k, x, 9, w, 2, "ember")
    for i in range(1, w, 3):
        rect(k, x + i, 9, 1, 1, "dust")
    rect(k, x, 10, w, 1, "anar"), rect(k, x, 11, w, 1, "clay"), rect(k, x, 12, w, 1, "earth")
    for i in (1, w - 2):
        rect(k, x + i, 12, 1, 3, "earth")


def awning(x, w, one, two):
    rect(k, x + 1, 2, 1, 10, "earth"), rect(k, x + w - 2, 2, 1, 10, "earth")
    for i in range(w):
        rect(k, x + i, 0, 1, 2, one if i // 4 % 2 else two)
        if i % 4 in (1, 2):
            rect(k, x + i, 2, 1, 1, one if i // 4 % 2 else two)


def pot(x):
    rows(k, x, 7, ".gG.", "gGgG", "GgGg", ".oo.", ".cc.", **KEY)


for x, w, roof in ((2, 24, None), (34, 26, ("anar", "ember")), (68, 22, None), (96, 26, ("sky_deep", "sky")), (130, 23, None), (212, 24, ("anar", "ember")), (244, 26, None), (278, 28, ("sky_deep", "sky"))):
    takht(x + 1, w - 2)
    if roof:
        awning(x, w, *roof)
for x in (28, 62, 91, 124, 206, 238, 272, 308):
    pot(x)
save(k, "darband_bank")

# The stream in three steps between boulders: 16 rows, row 64 to 79.
H = 16
b = np.zeros((H, W, 4), np.uint8)
for x in range(W):
    fall = [int(3 + 1.2 * np.sin(x * .11)), int(8 + 1.2 * np.sin(x * .09 + 2)), 13]
    for y in range(2 + (x // 5 % 2), H):
        near = [y - f for f in fall]
        if any(0 <= n < 2 for n in near):
            color = "snow" if near.count(0) or (x // 3 + y) % 3 else "tile_pale"    # foam
        elif any(n == 2 for n in near):
            color = "tile_deep"
        else:
            color = "tile_pale" if (x // 4 + y * 3) % 5 < 2 else "tile"
        b[y, x] = P[color]
save(b, "darband_stream")
o = np.zeros((H, W, 4), np.uint8)


def boulder(x, y, rx, ry):
    for py in range(max(0, y - ry), min(H, y + ry + 1)):
        for px in range(max(0, x - rx), min(W, x + rx + 1)):
            dx, dy = (px - x) / (rx + .4), (py - y) / (ry + .4)
            if dx * dx + dy * dy < 1:
                v = dx + dy * 1.3
                o[py, px] = P["mist" if v < -.75 else "haze" if v < -.05 else "slate" if v < .8 else "dusk"]


for x, y, rx, ry in ((8, 12, 9, 5), (30, 7, 5, 3), (47, 14, 7, 4), (66, 6, 6, 3), (90, 13, 10, 5), (109, 7, 5, 3), (126, 14, 6, 4), (150, 11, 11, 6), (172, 6, 6, 3), (188, 14, 8, 4),
                     (208, 8, 7, 4), (232, 13, 10, 5), (252, 6, 5, 3), (270, 14, 7, 4), (292, 10, 9, 5), (312, 14, 7, 4)):
    boulder(x, y, rx, ry)
save(o, "darband_boulders")

# Strings of bulbs between the trees and the teahouse. The bulbs shine at night.
H = 14
v = np.zeros((H, W, 4), np.uint8)
for x0, x1, y0, y1, sag in ((20, 62, 2, 2, 5), (62, 114, 2, 3, 6), (114, 158, 3, 0, 5), (236, 284, 1, 3, 5), (284, 318, 3, 1, 4)):
    for x in range(x0, x1):
        s = (x - x0) / (x1 - x0)
        y = int(round(y0 + (y1 - y0) * s + sag * 4 * s * (1 - s)))
        v[y, x] = P["earth"]
        if (x - x0) % 5 == 2:
            v[y + 1, x] = P["lamp"]
for x in (62, 114, 284):
    rect(v, x, 2, 1, 12, "earth")
save(v, "darband_lights")
