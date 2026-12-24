"""Grand Bazaar. usage: bazaar.py GATE

The gate is generated. The wings, the square and the people are drawn here from the site notes, because the image
service stopped before their turn. Strips are 320 wide, column 80 is the left edge of the 160-wide frame."""
import sys
import numpy as np
from common import NONE, P, load, rect, rows, save

W = 320
gate = load(sys.argv[1])
gate[(gate == P["taxi"]).all(-1)] = P["lamp"]               # the glow of the lane
gate[8:12, 5:12][(gate[8:12, 5:12] == P["earth"]).all(-1)] = P["clay"]    # a stray pixel
save(gate, "bazaar_gate")


def arch(a, x, y, w, h, inside, edge=None):
    """A pointed Persian arch: [w] wide, [h] high, its top at row [y]."""
    rise = max(2, w // 3)
    for j in range(h):
        half = w / 2 if j >= rise else max(1, w / 2 * ((j + .6) / rise) ** .62)
        for i in range(w):
            if abs(i + .5 - w / 2) <= half:
                a[y + j, x + i] = P[inside]
    if edge:
        shape = (a[y:y + h, x:x + w] == P[inside]).all(-1)
        for i in range(w):
            on = np.where(shape[:, i])[0]
            if len(on) and y + on[0] > 0:
                a[y + on[0] - 1, x + i] = P[edge]


# The wings, 30 rows high.
H = 30
a = np.zeros((H, W, 4), np.uint8)
# Plain blocks of the old centre behind them.
for x, w, h in ((6, 22, 25), (30, 16, 21), (62, 26, 26), (96, 18, 23), (128, 24, 27), (204, 20, 28), (232, 26, 25), (270, 18, 28), (292, 24, 23)):
    rect(a, x, H - h, w, h, "mist"), rect(a, x, H - h, w, 1, "snow"), rect(a, x + w - 3, H - h + 1, 3, h - 1, "haze")
    for y in range(H - h + 3, H - 12, 4):
        for i in range(x + 2, x + w - 5, 4):
            rect(a, i, y, 2, 2, "marble_dim" if (i * 7 + y * 3) % 5 < 2 else "slate")


def dome(x, y, r):
    """A low brick dome with a little skylight."""
    for j in range(r):
        half = round(r * 1.7 * (1 - ((r - j) / (r + .3)) ** 2) ** .5)
        rect(a, x - half, y - r + j, 2 * half + 1, 1, "clay")
        rect(a, x - half, y - r + j, max(1, half), 1, "dust")
        rect(a, x + half - half // 3, y - r + j, half // 3 + 1, 1, "brick")
    rect(a, x - 1, y - r - 2, 3, 2, "mist"), rect(a, x - 1, y - r - 2, 1, 2, "snow")


GOODS = (("anar", "lamp", "anar", "tile"), ("tile", "marble_lit", "tile", "taxi"), ("ember", "taxi", "plum", "taxi"), ("plum", "rose", "anar", "lamp"))


def shop(x, y, w, h, kind):
    """A lit shop in an arch, with cloth and carpets hanging at its sides."""
    arch(a, x, y, w, h, "amber", "earth")
    rect(a, x + 2, y + h - 5, w - 4, 1, "lamp")             # lamps over the counter
    g = GOODS[kind % 4]
    side = 3 if w > 11 else 2
    top = y + max(2, w // 3)
    for i in range(side):
        for j in range(top, y + h - 1 - i % 2):
            a[j, x + i] = P[g[(j // 2 + i) % 2]]
            a[j, x + w - 1 - i] = P[g[2 + (j // 2 + i) % 2]]
    rect(a, x + side, y + h - 3, w - 2 * side, 3, "brick")
    for i in range(x + side, x + w - side):
        a[y + h - 3, i] = P[g[i % 3]]


def wall(x, w, h):
    y = H - h
    rect(a, x, y, w, h, "clay"), rect(a, x, y, w, 1, "dust"), rect(a, x, y, 1, h, "dust"), rect(a, x + w - 1, y, 1, h, "brick")
    rect(a, x, H - 1, w, 1, "marble_mid")
    return y


def low(x, k):
    """One storey with a wide arch."""
    y = wall(x, 21, 18)
    rect(a, x + 1, y + 2, 19, 1, "brick")
    shop(x + 3, y + 5, 15, 13, k)


def high(x, k):
    """Two storeys: small windows above, a shop with an awning below."""
    y = wall(x, 25, 24)
    for i in range(1, 24):                                   # a band of tiles under the roof
        a[y + 2, x + i] = P["tile" if i % 3 else "marble_lit"]
    for i in (3, 10, 17):
        arch(a, x + i, y + 5, 5, 6, "slate", "earth")
        rect(a, x + i + 2, y + 6, 1, 5, "earth")
    rect(a, x + 1, y + 12, 23, 1, "brick")
    for i in (2, 13):
        rect(a, x + i, y + 16, 10, 8, "amber"), rect(a, x + i + 1, y + 18, 8, 1, "lamp")
        rect(a, x + i, y + 21, 10, 3, "brick")
        g = GOODS[(k + i) % 4]
        for c in range(10):
            a[y + 20, x + i + c] = P[g[c % 4]]
            for r in range(2):
                a[y + 14 + r, x + i + c] = P[("anar", "marble_lit")[c // 2 % 2] if k % 2 else ("tile", "marble_lit")[c // 2 % 2]]


for x, y, r in ((20, 12, 5), (74, 12, 5), (104, 12, 4), (118, 12, 5), (150, 12, 5), (226, 12, 5), (246, 12, 4), (300, 12, 5)):
    dome(x, y, r)
x, k = 0, 0
for kind in (low, high, low, low, high, low, low, high, high, low, low, high, low, high):
    if x >= W - 25:
        break
    kind(x, k)
    x += 21 if kind is low else 25
    k += 1
if x < W:
    wall(x, W - x, 18)
save(a, "bazaar_wings")

# The paved walking street in front, with everyone and everything on it. 20 rows, the first 7 stand before the wings.
G = 21
g = np.zeros((G, W, 4), np.uint8)
rect(g, 0, 8, W, 13, "mist"), rect(g, 0, 8, W, 1, "snow"), rect(g, 0, 20, W, 1, "haze")
for j, (y, long, step) in enumerate(((10, 5, 13), (13, 8, 19), (17, 12, 29))):   # rows of stones, larger towards the front
    for x in range(j * 7, W, step):
        rect(g, x, y, long, 1, "haze"), rect(g, x + long, y + 1, 1, j + 1, "haze")
KEY = dict(h="earth", s="dust", i="ink", d="slate", D="dusk", t="tile", r="anar", w="snow", m="marble_lit", b="brick", o="amber", k="asphalt", g="plane", p="plum", e="ember")
MAN = lambda c: (".hh.", ".ss.", f"{c}{c}{c}{c}", f"{c}{c}{c}{c}", f"s{c}{c}s", ".ii.", ".ii.", ".i.i")
WOMAN = lambda c, s: (f".{s}{s}.", f".s{s}.", f"{c}{s}{s}{c}", f"{c}{c}{c}{c}", f"{c}{c}{c}{c}", f"{c}{c}{c}{c}", ".ii.", ".i.i")
for x, y, who in ((4, 1, MAN("d")), (24, 2, WOMAN("i", "i")), (47, 1, MAN("w")), (52, 1, WOMAN("t", "p")), (70, 2, MAN("D")), (89, 1, WOMAN("i", "i")),
                  (109, 2, MAN("t")), (131, 1, WOMAN("r", "D")), (136, 1, MAN("k")), (168, 1, MAN("w")), (187, 1, WOMAN("i", "i")), (192, 0, MAN("d")),
                  (201, 1, WOMAN("p", "m")), (222, 2, MAN("r")), (244, 1, WOMAN("t", "m")), (249, 1, MAN("D")), (268, 2, MAN("w")), (287, 1, WOMAN("i", "i")), (304, 1, MAN("t"))):
    rows(g, x, y + 2, *who, **KEY)
# A porter with a two-wheeled hand cart full of parcels.
for x in (114, 274):
    rows(g, x, 6, "....mmm.......", "...bbmmooo....", "...bbttooo.hh.", "..rrrttbbb.ss.", "..rrrttbbbdddd", "kkkkkkkkkksddd", "...k.....k.dd.", "..kwk....k.ii.", "...k......i.i.", **KEY)
save(g, "bazaar_street")

# Lamp posts and chinaberry trees. In winter only the yellow berries stay.
T = 34
leafy, bare, posts = (np.zeros((T, W, 4), np.uint8) for _ in range(3))
for x in (18, 98, 236, 306):
    rect(posts, x, 8, 1, 26, "ink"), rect(posts, x - 1, 31, 3, 3, "ink")
    rows(posts, x - 2, 4, ".iii.", "ilmmi", "ilmmi", ".imi.", i="ink", l="snow", m="marble_lit")
crown = ("......ll...LL.....", "....llLLl.LLLLg...", "..lLLLLLLlLLLgLg..", ".lLLgLLLLLLgLLLLg.", ".LLLLLgL.LLLLgLgg.", "lLgLLLLLgLLLLLLLgg", "LLLLgLL..LLgLLgLgg", ".LgLLLgLLLLL.LLgg.", "..gLgg.LgLLgLLgg..", "...gg...gg.ggg....")
twigs = ("....Y.....Y...Y...", "..b.b..Y..b..bY...", "Y.bb..Yb.Yb.bb..Y.", ".b.b...b.b.bb..bY.", "..bb.Y.bbb.b..bb..", "Y..bb.b.bb.b.bb.Y.", ".bb.bb..bb.bbb.bb.", "...b.bb.bbbb.bb...", ".....bbbbbbbb.....", ".......bbbb.......")
for n, x in enumerate((44, 152, 262)):
    for art, part, key in ((leafy, crown, dict(l="plane_lit", L="plane", g="plane_dim")), (bare, twigs, dict(b="brick", Y="taxi"))):
        rows(art, x - 9, 6 + n % 2, *(line[::-1] if n % 2 else line for line in part), **key)
        rect(art, x - 1, 16, 2, 18, "brick"), rect(art, x, 16, 1, 18, "earth"), rect(art, x - 2, 33, 4, 1, "earth")
save(posts, "bazaar_lamps"), save(leafy, "bazaar_trees"), save(bare, "bazaar_trees_bare")
