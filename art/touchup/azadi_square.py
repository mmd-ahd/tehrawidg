"""Azadi Square ground, 320 px wide and centred on the tower's axis: stone apron, lawn with paths and pools
(pixelized from 007), flowering hedge, green and white kerb, ring road."""
import json, pathlib, sys
import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
P = {n: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,) for n, h in json.loads((ROOT / "art/app/palette.json").read_text())["colors"]}
lawn = np.array(Image.open(sys.argv[1]).convert("RGBA"))
W, pad = 320, (320 - lawn.shape[1]) // 2
lawn = np.concatenate([lawn[:, :pad][:, ::-1], lawn, lawn[:, -pad:][:, ::-1]], 1)
x = np.arange(W)
# Paths break up at this height, so redraw them as clean lines outside the promenade: one across, one slanting.
grass = lambda xx: abs(xx - 159.5) > 46
for xx in x:
    if grass(xx):
        lawn[:, xx] = P["plane"]
        lawn[2, xx] = P["marble"]
        slant = 3 + (abs(xx - 159.5) - 60) / 14
        if 3 <= slant < 10 and abs(xx - 159.5) > 60:
            lawn[int(slant), xx] = P["marble_lit"]
lawn[0, abs(x - 159.5) < 46] = P["marble_lit"]          # stone apron the tower stands on
lawn[1, abs(x - 159.5) < 43] = P["marble"]
hedge, kerb, road = (np.zeros((h, W, 4), np.uint8) for h in (3, 2, 6))
hedge[0], hedge[1:] = P["plane"], P["plane_dim"]
hedge[0, x % 7 == 3] = P["plane_lit"]
hedge[1, (x * 5) % 13 == 2] = P["snow"]                 # small white flowers
kerb[0] = np.where((x // 6 % 2 == 0)[:, None], P["snow"], P["plane"])
kerb[1] = np.where((x // 6 % 2 == 0)[:, None], P["mist"], P["plane_dim"])
road[:] = P["asphalt"]
road[4, x % 16 < 8] = P["marble"]
Image.fromarray(np.concatenate([lawn, hedge, kerb, road])).save(sys.argv[2])
