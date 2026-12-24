#!/usr/bin/env python3
"""Compose a scene from sprites. The app does the same in render/SceneComposer.kt and a test compares the two.

usage: compose.py SCENE TIME OUT.png [--width COLS] [--extra-top ROWS] [--moon AGE] [--scale N]

Everything is placed in a 160x80 frame, centred across the output. Layers are [sprite, centre x, top y, role, "flip"?].
A wider output shows more of the sprites. Extra rows on top stretch the sky bands and leave the ground alone.
"""
import argparse, json, math, pathlib
import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
PAL = {n: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))
       for n, h in json.loads((ROOT / "art/app/palette.json").read_text())["colors"]}
DATA = json.loads((ROOT / "art/app/scenes.json").read_text())
TALL = 50  # extra rows from which a picture counts as tall
MOON = 0.12  # age as a share of the lunar month: 0 new, 0.25 first quarter, 0.5 full


def compose(scene, time, width=160, top=0, moon=MOON):
    fw, fh = DATA["frame"]
    horizon, height, left = DATA["horizon"], fh + top, (width - fw) // 2
    t, s = DATA["times"][time], DATA["scenes"][scene]
    img = np.zeros((height, width, 3), np.uint8)

    def stretch(y):
        """Frame row to output row. The sky takes all the extra height."""
        return y * (horizon + top) // horizon if y <= horizon else y + top

    def dot(x, y, color):
        if 0 <= x < width and 0 <= y < height:
            img[y, x] = PAL[color]

    def disc(cx, cy, r, color):
        for y in range(-r, r + 1):
            for x in range(-r, r + 1):
                if 5 * (x * x + y * y) <= 5 * r * r + 3 * r:
                    dot(cx + x, cy + y, color)

    _, _, calm_right, calm_bottom = s["calm"]
    head_right, head_row = s["headline"]
    head_bottom = stretch(head_row) - 11 if top >= TALL else 0

    def in_text(x, y, margin):
        """Text area, in frame columns and output rows. Tall pictures also keep a wide strip above the sun free."""
        return (x < calm_right + 2 and y < stretch(calm_bottom) + margin) or (top >= TALL and x < head_right and y < head_bottom + margin)

    y, bands = 0, t["sky"]
    for color, end in bands:
        img[y:stretch(end)] = PAL[color]
        y = stretch(end)
    if t.get("soft"):
        for (above, end), (below, _) in zip(bands, bands[1:]):
            e = stretch(end)
            img[e - 4] = img[e - 2] = PAL[below]
            img[e + 1] = PAL[above]

    cx, cy = s["body"].get(time, (0, 0))
    cx, cy = cx + left, stretch(cy)
    if t.get("stars"):
        seed = 1405
        for i in range((26 + top // 2) * width // fw):
            seed = (seed * 1103515245 + 12345) & 0x7FFFFFFF
            sx = (seed >> 8) % width
            seed = (seed * 1103515245 + 12345) & 0x7FFFFFFF
            sy = 1 + (seed >> 8) % (30 + top)
            if not in_text(sx - left, sy, 4) and max(abs(sx - cx), abs(sy - cy)) > 9:
                dot(sx, sy, "mist" if i % 3 else "lamp")
    for x, y, length, color in t.get("streaks", []):
        if in_text(x, stretch(y), 4):
            continue  # it would run behind the text
        for i in range(length):
            dot(x + left + i, stretch(y), color)
    if t["body"] == "low_sun":
        disc(cx, cy, 8, "taxi"), disc(cx, cy, 6, "lamp")
    elif t["body"] == "sun":
        disc(cx, cy, 6, "lamp"), disc(cx, cy, 4, "snow")
    elif t["body"] == "moon":
        r, edge = 6, math.cos(2 * math.pi * moon)
        for y in range(-r, r + 1):
            half = math.sqrt(r * r + 0.6 * r - y * y)
            for x in range(-r, r + 1):
                if abs(x) <= half and (x > edge * half if moon < 0.5 else x < -edge * half):
                    dot(cx + x, cy + y, "lamp")

    for name, x, y, role, *flags in s["layers"]:
        swap = {PAL[a]: PAL[b] for a, b in {**t["swap"], **t.get(role, {})}.items()}
        sprite = np.array(Image.open(ROOT / f"art/app/sprites/{name}.png").convert("RGBA"))
        if "flip" in flags:
            sprite = sprite[:, ::-1]
        w, x0, y0 = sprite.shape[1], left + x - sprite.shape[1] // 2, y + top
        # Wide strips repeat as a mirror image where a very wide widget runs past them.
        columns = range(width) if w > fw else range(max(0, x0), min(width, x0 + w))
        for ox in columns:
            sx = (ox - x0) % (2 * w)
            sx = sx if sx < w else 2 * w - 1 - sx
            for sy in range(sprite.shape[0]):
                if sprite[sy, sx, 3] and 0 <= sy + y0 < height:
                    c = tuple(int(v) for v in sprite[sy, sx, :3])
                    img[sy + y0, ox] = swap.get(c, c)
    for x, y, length, color in s.get("lights", {}).get(time, []):
        for i in range(length):
            dot(x + left + i, y + top, color)
    return img


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("scene"), p.add_argument("time"), p.add_argument("out")
    p.add_argument("--extra-top", type=int, default=0)
    p.add_argument("--width", type=int)
    p.add_argument("--moon", type=float, default=MOON)
    p.add_argument("--scale", type=int, default=1)
    a = p.parse_args()
    width = a.width or DATA["scenes"][a.scene].get("width", DATA["frame"][0])
    im = Image.fromarray(compose(a.scene, a.time, width, a.extra_top, a.moon))
    im.resize((im.width * a.scale, im.height * a.scale), Image.NEAREST).save(a.out)
