"""Taxi touch-ups on the pixelized 28x12 sprite: clear glass with pillars, black trim line, round wheels with hubs."""
import json, pathlib, sys
import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
P = {n: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,) for n, h in json.loads((ROOT / "art/app/palette.json").read_text())["colors"]}
KEY = {".": None, "y": "taxi", "o": "amber", "g": "mist", "s": "haze", "k": "ink", "h": "marble_mid", "l": "lamp", "r": "anar", "b": "marble_dim"}
# Traced over the generated sprite's outline; a boxy four-door saloon facing left.
ART = """
............ll..............
.........yyyyyyyyyyy........
........ygggygggyggyy.......
.......yggsygssygsyyy.......
......yygssyssyyssyyyyyy....
.lyyyyyyyyyyyyyyyyyyyyyyyyr.
.lyyyyyyyyybyyyyybyyyyyyyyr.
.kkkkkkkkkkkkkkkkkkkkkkkkkk.
.yyykkkkyyyyyyyyyyyykkkkyyy.
.kookhhkooooooooooookhhkook.
....khhk............khhk....
.....kk..............kk.....
""".split()
out = np.zeros((12, 28, 4), np.uint8)
for y, row in enumerate(ART):
    for x, ch in enumerate(row.ljust(28, ".")):
        if KEY[ch]:
            out[y, x] = P[KEY[ch]]
Image.fromarray(out).save(sys.argv[2])
