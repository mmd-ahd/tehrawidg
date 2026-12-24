"""Weather symbols (16x16), clouds and the lightning bolt, placed pixel by pixel. Light comes from the upper left."""
import numpy as np
from common import P, save


def blank(w, h):
    return np.zeros((h, w, 4), np.uint8)


def cloud(w, h, puffs, tones=("snow", "mist", "haze")):
    """Round puffs (x, y, radius) on a flat base. Lit above, in shade below."""
    im = blank(w, h)
    solid = np.zeros((h, w), bool)
    for cx, cy, r in puffs:
        for y in range(h):
            for x in range(w):
                if (x + .5 - cx) ** 2 + (y + .5 - cy) ** 2 <= r * r:
                    solid[y, x] = True
    base = np.where(solid.any(1))[0].max()
    # The base is flat and has no gaps.
    edge = np.where(solid[base - 1])[0]
    solid[base, edge.min() + 1:edge.max()] = True
    for y, x in zip(*np.where(solid)):
        below = base - y
        # The shaded side follows the lower right of each puff.
        shade = min((((x + .5 - cx) + 1.6 * (y + .5 - cy)) / r for cx, cy, r in puffs if (x + .5 - cx) ** 2 + (y + .5 - cy) ** 2 <= r * r), default=1)
        tone = tones[2] if below == 0 or (below == 1 and h > 10 and shade > .9) else tones[1] if shade > .75 or below == 1 else tones[0]
        im[y, x] = P[tone]
    return im


def paste(im, part, x, y):
    for j in range(part.shape[0]):
        for i in range(part.shape[1]):
            if 0 <= y + j < im.shape[0] and 0 <= x + i < im.shape[1] and part[j, i, 3]:
                im[y + j, x + i] = part[j, i]
    return im


def art(text, **keys):
    """A drawing in letters. A dot is empty."""
    rows = [r for r in text.strip().split("\n")]
    im = blank(max(map(len, rows)), len(rows))
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c != ".":
                im[y, x] = P[keys[c]]
    return im


SUN = art("""
.......t........
..t....t....t...
...t.......t....
.....yyyyy......
....yllllya.....
...yllllyyaa....
...ylllyyyaa....
ttt.yllyyyaa.ttt
...ylyyyyyaa....
...yyyyyyaaa....
....yyyaaaa.....
.....aaaaa......
...t.......t....
..t....t....t...
.......t........
................
""", t="taxi", y="taxi", l="lamp", a="amber")
SUN[7, 3] = P["taxi"]
MOON = art("""
................
.....lllll......
...lllll........
..lllll.........
..llll..........
.lllll..........
.lllm...........
.lllm...........
.llllm..........
.lllllm......l..
..lllllmm..mll..
..mllllllllllm..
...mlllllllmm...
....mmllllmm....
......mmmm......
................
""", l="lamp", m="dust")
SMALL_SUN = art("""
...t...
t.yyy.t
.yllya.
tylyyat
.yyyaa.
t.aaa.t
...t...
""", t="taxi", y="taxi", l="lamp", a="amber")
SMALL_MOON = art("""
..lll..
.lll...
llm....
llm....
lllm..l
.lllll.
..mmm..
""", l="lamp", m="dust")
BODY = cloud(14, 9, [(3.5, 6.2, 2.8), (7.4, 4.4, 4.2), (11, 6, 2.9)])
GREY = cloud(14, 9, [(3.5, 6.2, 2.8), (7.4, 4.4, 4.2), (11, 6, 2.9)], ("mist", "haze", "slate"))


def icon(*parts):
    im = blank(16, 16)
    for part, x, y in parts:
        paste(im, part, x, y)
    return im


drop = art(".b\nb.", b="sky")
flake = art("s.s\n.s.\ns.s", s="sky_pale")
bolt_small = art("..ll\n.ll.\nllll\n..l.\n.l..", l="lamp")
icons = {
    "sun": SUN, "moon": MOON,
    "sun_cloud": icon((SMALL_SUN, 8, 0), (BODY, 0, 5)),
    "moon_cloud": icon((SMALL_MOON, 9, 0), (BODY, 0, 5)),
    "clouds": icon((cloud(10, 6, [(3, 4, 2.2), (6, 3, 2.9)], ("mist", "haze", "slate")), 6, 2), (BODY, 0, 5)),
    "rain": icon((GREY, 1, 1), *((drop, x, y) for x, y in ((3, 11), (7, 11), (11, 11), (1, 14), (5, 14), (9, 14)))),
    "storm": icon((GREY, 1, 1), (bolt_small, 6, 10), (drop, 2, 11), (drop, 12, 11)),
    "snow": icon((GREY, 1, 1), (flake, 2, 10), (flake, 10, 10), (flake, 6, 13)),
    "fog": icon((GREY, 1, 1), (art("mmmmmmmm.mmm", m="mist"), 1, 11), (art("hhh.hhhhhhhh", h="haze"), 3, 13), (art("mmmmmm.mmmm", m="mist"), 1, 15)),
    "dust": icon(*((art(row, d="dust", c="clay"), x, y) for row, x, y in (
        ("dddddddd", 3, 2), ("........dd", 3, 3), ("dddddddddddd", 1, 5), ("............d", 1, 6), ("cccccccc..cc", 2, 8), ("dddddddddd", 1, 11), ("..........d", 1, 12), ("cccccc", 5, 14)))),
}
for name, im in icons.items():
    save(im, f"icon_{name}")
save(cloud(34, 9, [(5, 6, 3), (11, 5, 4), (18, 4.5, 4.4), (25, 5.5, 3.4), (30, 6.2, 2.7)]), "cloud_long")
save(cloud(26, 13, [(5, 9, 3.8), (11, 6.5, 6), (17, 7, 5.6), (21.5, 9.4, 3.4)]), "cloud_big")
save(cloud(15, 7, [(3.5, 4.8, 2.2), (7.5, 3.6, 3.4), (11.5, 4.8, 2.2)]), "cloud_small")
save(cloud(12, 6, [(3.4, 3.8, 2.2), (7, 3, 2.9), (9.6, 4, 1.9)]), "cloud_small_b")
save(art("""
....ll.
...ll..
...l...
..ll...
.llll..
...ll..
..ll...
..l....
.ll....
.l.....
l......
""", l="lamp"), "bolt")
