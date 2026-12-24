#!/usr/bin/env python3
"""Mountains with a measured outline: the shape comes from art/sites/*-skyline.json, the surface from a generated picture.

usage: mountains.py RAW SKYLINE.json OUT.png --deg PX_PER_DEG --center AZIMUTH --rows ROWS [--width 320] [--ridges far,near] [--tall PX_PER_DEG]
The output's bottom row is eye level. --tall makes heights differ from widths, as a long lens seems to. Beyond the measured part the outline
is mirrored.
"""
import argparse, json, pathlib
import numpy as np
from PIL import Image
from pixelize import key_mask, load_palette, nearest, remove_strays

p = argparse.ArgumentParser()
p.add_argument("raw"), p.add_argument("skyline"), p.add_argument("out")
p.add_argument("--deg", type=float, required=True)
p.add_argument("--center", type=float, required=True)
p.add_argument("--rows", type=int, required=True)
p.add_argument("--width", type=int, default=320)
p.add_argument("--ridges", default="far,near")
p.add_argument("--tall", type=float)
p.add_argument("--zoom", type=float, default=13, help="source pixels per output pixel")
a = p.parse_args()

COLD, WARM = ["snow", "mist", "haze", "slate"], ["dust", "clay", "brick", "earth"]
names, pal = load_palette()
rgb = np.array(Image.open(a.raw).convert("RGB"))
sky = key_mask(rgb)
warm = (rgb[..., 0].astype(int) - rgb[..., 2] > 25) & ~sky
def index(group):
    """The picture with only these colours, one byte per source pixel."""
    ids = np.array([names.index(n) for n in group])
    return ids[nearest(rgb, pal[ids])]
cold_art, warm_art = index(COLD), index(WARM)
S = json.loads(pathlib.Path(a.skyline).read_text())["skyline"]
az = np.array([s["az"] for s in S], float)
def height(key, x):
    z = a.center + (x - a.width / 2) / a.deg
    span = az[-1] - az[0]
    z = az[0] + abs((z - az[0] + span) % (2 * span) - span)
    return np.interp(z, az, [s[key] for s in S]) * (a.tall or a.deg)

H, W = rgb.shape[:2]
out = np.full((a.rows, a.width), len(pal))
def paint(key, art, inside, zoom_y):
    cols = [np.where(inside[:, c])[0] for c in range(W)]
    for x in range(a.width):
        sx = int((x * a.zoom) % (2 * W)); sx = sx if sx < W else 2 * W - 1 - sx
        if not len(cols[sx]):
            continue
        top, h = cols[sx][0], int(round(height(key, x)))
        for i in range(h):
            y = a.rows - h + i
            sy = int(top + (i + .5) * zoom_y)
            sy = min(sy, cols[sx][-1])
            if 0 <= y < a.rows:
                box = art[max(0, sy - 3):sy + 4, max(0, sx - 3):sx + 4]
                out[y, x] = np.bincount(box.ravel()).argmax()
if "far" in a.ridges:
    paint("far", cold_art, ~sky & ~warm, a.zoom * .85)
if "near" in a.ridges:
    paint("near", warm_art, warm, a.zoom)
out = remove_strays(out, len(pal))
rgba = np.zeros((*out.shape, 4), np.uint8)
on = out < len(pal)
rgba[on, :3], rgba[on, 3] = pal[out[on]], 255
Image.fromarray(rgba).save(a.out)
print(a.out, rgba.shape, [names[i] for i in np.unique(out[on])])
