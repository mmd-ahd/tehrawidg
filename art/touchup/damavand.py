"""Damavand scene. usage: damavand.py CONE CITY RIDGE"""
import sys
import numpy as np
from scipy import ndimage
from common import P, NONE, ROOT, load, save, swap, wide

# Only the cone is used. The ridge in front has its measured outline (tools/mountains.py).
c = load(sys.argv[1])
cold = np.isin(c.view(np.uint32)[..., 0], [np.array(P[k], np.uint8).view(np.uint32)[0] for k in ("snow", "mist", "haze")])
c[~cold] = NONE
c = c[:18, 8:56]
for x in range(48):                              # solid down to the ridge
    on = np.where(c[:, x, 3])[0]
    if len(on):
        for y in range(on[0], 18):
            if not c[y, x, 3]:
                c[y, x] = P["haze" if x < 26 else "mist"]
c[:13][:, :3], c[:13][:, 45:] = NONE, NONE       # snow of the ridge's own peaks
full = np.zeros((18, 64, 4), np.uint8)
full[:, 8:56] = c
for x in (*range(0, 10), *range(52, 64)):        # the foot of the cone, out to where the ridge hides it
    top = round(abs(x - 32) * .6 - .5)
    full[:, x] = NONE
    full[top:, x] = P["haze" if x < 32 else "snow"]
save(full, "damavand")

# Seventy kilometres of air make the ridge paler than the picture.
save(swap(load(sys.argv[3]), brick="clay", earth="brick"), "damavand_ridge")

# Some of the small dark windows get a colour of their own, so that they can be lit at night.
t = load(sys.argv[2])
seen = 0
for old in ("asphalt", "marble_dim", "marble_mid"):
    spots, n = ndimage.label((t == P[old]).all(-1))
    for i in range(1, n + 1):
        spot = spots == i
        if spot.sum() <= 6:
            seen += 1
            t[spot] = P["marble_dim" if seen % 3 == 0 else "slate" if old != "marble_mid" else "marble_mid"]
        elif old != "marble_mid":
            t[spot] = P["slate"]
save(wide(t), "damavand_city")
