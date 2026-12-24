"""Milad Tower scene. The mast was one pixel wide and fell between two columns, so it is drawn here.
usage: milad.py TOWER CITY ROAD"""
import sys
import numpy as np
from common import P, load, rect, rows, save, swap, wide

t = load(sys.argv[1])
key = dict(e="ember", s="snow", l="marble_lit", m="marble", d="marble_dim", h="haze", i="mist")
rect(t, 0, 0, 20, 14, None)
for y in range(8):
    t[y, 9] = P["ember" if y % 2 == 0 else "snow"]
rows(t, 8, 8, ".l", ".l", ".l", "lm", "lm", "lm", "lm", "lm", "lm", **key)
save(t, "milad")

c = load(sys.argv[2])
# Windows get a colour of their own, so that they can be lit at night. Every third one stays dark.
c = swap(c, marble_mid="haze", marble_dim="slate", asphalt="marble_dim")
for y, x in np.argwhere((c == P["marble_dim"]).all(-1)):
    if (x * 7 + y * 5) % 3 == 0:
        c[y, x] = P["slate"]
save(wide(c), "milad_city")

r = load(sys.argv[3])
g = np.concatenate([r[6:9], r[14:21], r[27:34]])
save(wide(g), "milad_road")
