#!/usr/bin/env python3
"""Compose a scene from sprites, the same way the app will.

usage: compose.py SCENE TIME OUT.png [--extra-top ROWS] [--width COLS] [--scale N]

Layers are [sprite, centre x, top y, role, "flip"?] in the 160x80 frame. Wider output
reveals the sprites' bleed; extra rows on top continue the sky.
"""
import argparse, json, pathlib
import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
PAL = {n: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))
       for n, h in json.loads((ROOT / "art/palette.json").read_text())["colors"]}
DATA = json.loads((ROOT / "art/scenes.json").read_text())


def disc(img, cx, cy, r, color, cut=None):
    y, x = np.ogrid[:img.shape[0], :img.shape[1]]
    m = (x - cx) ** 2 + (y - cy) ** 2 <= r * r + r * .6
    if cut:
        m &= ~((x - cx - cut) ** 2 + (y - cy + 2) ** 2 <= r * r + r * .6)
    img[m] = PAL[color]


def compose(scene, time, width=160, top=0):
    fw, fh = DATA["frame"]
    t, left = DATA["times"][time], (width - fw) // 2
    img = np.zeros((fh + top, width, 3), np.uint8)
    y = 0
    for color, end in t["sky"]:
        img[y:end + top] = PAL[color]
        y = end + top
    if t.get("stars"):
        rng = np.random.default_rng(1405)
        for sx, sy in zip(rng.integers(0, width, 26 + top // 2), rng.integers(1, 30 + top, 26 + top // 2)):
            x0, y0, x1, y1 = DATA["scenes"][scene]["calm"]
            if x0 - 4 <= sx - left <= x1 and sy <= y1:
                continue  # keep the text area empty
            img[sy, sx] = PAL["mist" if sx % 3 else "lamp"]
    if t["body"]:
        kind, (cx, cy) = t["body"], DATA["scenes"][scene]["body"][time]
        cx, cy = cx + left, cy + (top if kind == "low_sun" else top // 2)
        if kind == "low_sun":
            disc(img, cx, cy, 8, "taxi"), disc(img, cx, cy, 6, "lamp")
        elif kind == "sun":
            disc(img, cx, cy, 6, "lamp"), disc(img, cx, cy, 4, "snow")
        else:
            disc(img, cx, cy, 6, "lamp", cut=-4)  # evening crescent in the west: lit on the right
    for name, cx, ty, role, *flags in DATA["scenes"][scene]["layers"]:
        swap = {PAL[a]: PAL[b] for a, b in {**t["swap"], **t.get(role, {})}.items()}
        path = ROOT / f"art/sprites/{name}.png"
        s = np.array(Image.open(path).convert("RGBA"))
        if "flip" in flags:
            s = s[:, ::-1]
        x0, y0 = left + cx - s.shape[1] // 2, ty + top
        for y, x in zip(*np.where(s[..., 3] > 0)):
            if 0 <= y + y0 < img.shape[0] and 0 <= x + x0 < width:
                c = tuple(int(v) for v in s[y, x, :3])
                img[y + y0, x + x0] = swap.get(c, c)
    return img


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("scene"), p.add_argument("time"), p.add_argument("out")
    p.add_argument("--extra-top", type=int, default=0)
    p.add_argument("--width", type=int, default=160)
    p.add_argument("--scale", type=int, default=1)
    a = p.parse_args()
    im = Image.fromarray(compose(a.scene, a.time, a.width, a.extra_top))
    if "crop" in DATA["scenes"][a.scene]:
        x0, _, x1, _ = DATA["scenes"][a.scene]["crop"]
        im = im.crop((x0, 0, x1, im.height))
    im.resize((im.width * a.scale, im.height * a.scale), Image.NEAREST).save(a.out)
