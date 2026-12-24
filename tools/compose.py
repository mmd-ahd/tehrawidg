#!/usr/bin/env python3
"""Compose a scene from sprites. The app does the same in render/SceneArt.kt and a test compares the two.

usage: compose.py SCENE TIME OUT.png [--weather W] [--season S] [--holiday H] [--width COLS] [--extra-top ROWS]
                  [--moon AGE] [--scale N]

Everything is placed in a 160x80 frame, centred across the output. A wider output shows more of the sprites. Extra rows
on top stretch the sky and leave the ground alone. In scenes.json:

- times: a sky and the colour changes that go with it, for each kind of light. "from" copies another one first.
- scenes: layers are [sprite, centre x, top y, role, tags...]. "light" swaps the kind of light for one time of day, for
  views to the east or north. A time without a "body" has no sun or moon in the picture.
- tags: "flip", "only:winter", "not:winter", "dry" (gone in rain and snow), "bare" (snow doesn't settle on it); any other
  tag names a colour change in "seasons".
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
BAYER = [0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5]
PARTS, WEATHERS = ["dawn", "day", "sunset", "night"], ["clear", *DATA["weather"]]
SPRITES = {}


def named(group, key):
    """An entry with everything it takes over from another one."""
    entry = DATA[group][key]
    return {**named(group, entry["from"]), **entry} if "from" in entry else entry


def sprite(name):
    if name not in SPRITES:
        SPRITES[name] = np.array(Image.open(ROOT / f"art/app/sprites/{name}.png").convert("RGBA"))
    return SPRITES[name]


def dice(seed):
    """Whole numbers that look random and are the same every time."""
    def roll(n):
        nonlocal seed
        seed = (seed * 1103515245 + 12345) & 0x7FFFFFFF
        return (seed >> 8) % n
    return roll


def compose(scene, part, width=160, top=0, moon=MOON, weather="clear", season="summer", holiday=None):
    fw, fh = DATA["frame"]
    s = named("scenes", scene)
    w = DATA["weather"].get(weather, {})
    horizon, height = s.get("horizon", DATA["horizon"]), fh + top
    # Extra width goes to both sides, unless high mountains at the left would get behind the text.
    left = min((width - fw) // 2, s.get("most_left", width))
    light = s.get("light", {}).get(part, part)
    if "lights" in w:
        light = w["lights"][0 if part == "day" else 2 if part == "night" else 1]
    t = named("times", light)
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
        """Text area, in output pixels. Tall pictures also keep a wide strip above the sun free."""
        return (x - left < calm_right + margin // 2 and y < stretch(calm_bottom) + margin) or \
            (head_bottom > 0 and x - left < head_right and y < head_bottom + margin)

    # Sky
    y, bands = 0, t["sky"]
    for color, end in bands:
        img[y:stretch(end)] = PAL[color]
        y = stretch(end)
    if t.get("soft"):
        for (above, end), (below, _) in zip(bands, bands[1:]):
            e = stretch(end)
            img[e - 4] = img[e - 2] = PAL[below]
            img[e + 1] = PAL[above]
    body = t.get("body") if part in s["body"] and (part != "night" or moon is not None) else None
    cx, cy = s["body"][part] if body else (-99, 0)
    cx, cy = cx + left, stretch(cy)
    if t.get("stars"):
        roll = dice(1405)
        for i in range((26 + top // 2) * width // fw):
            sx, sy = roll(width), 1 + roll(30 + top)
            if not in_text(sx, sy, 4) and max(abs(sx - cx), abs(sy - cy)) > 9:
                dot(sx, sy, "mist" if i % 3 else "lamp")
    for x, y, length, color in t.get("streaks", []):
        if not in_text(x + left, stretch(y), 4):
            for i in range(length):
                dot(x + left + i, stretch(y), color)
    if body == "low_sun":
        disc(cx, cy, 8, "taxi"), disc(cx, cy, 6, "lamp")
    elif body == "sun":
        disc(cx, cy, 6, "lamp"), disc(cx, cy, 4, "snow")
    elif body == "moon":
        r, edge = 6, math.cos(2 * math.pi * moon)
        for y in range(-r, r + 1):
            half = math.sqrt(r * r + 0.6 * r - y * y)
            for x in range(-r, r + 1):
                if abs(x) <= half and (x > edge * half if moon < 0.5 else x < -edge * half):
                    dot(cx + x, cy + y, "lamp")

    def swap(role, tags):
        """The colours that change: first with the season, then the weather, then the light."""
        steps = [DATA["seasons"].get(season, {}).get(tag, {}) for tag in tags]
        steps += [w.get("swap", {}).get(role, {}), {**t["swap"], **t.get(role, {})}]
        out = {}
        for name in PAL:
            new = name
            for step in steps:
                new = step.get(new, new)
            out[PAL[name]] = PAL[new]
        return out

    def draw(name, x, y0, role, tags, cover=False):
        """[x] is the centre in the frame, [y0] the first row in the output."""
        colors, art = swap(role, tags), sprite(name)
        if "flip" in tags:
            art = art[:, ::-1]
        rows, sw = art.shape[:2]
        x0 = left + x - sw // 2
        snow = PAL[t["swap"].get("snow", "snow")]
        # Wide strips repeat as a mirror image where a very wide widget runs past them.
        for ox in range(width) if sw > fw else range(max(0, x0), min(width, x0 + sw)):
            sx = (ox - x0) % (2 * sw)
            sx = sx if sx < sw else 2 * sw - 1 - sx
            for sy in range(rows):
                if art[sy, sx, 3] and 0 <= sy + y0 < height:
                    fallen = cover and (sy == 0 or not art[sy - 1, sx, 3])
                    img[sy + y0, ox] = snow if fallen else colors[tuple(int(v) for v in art[sy, sx, :3])]

    # Clouds never touch the text. In wide pictures the same ones come again.
    for name, x, y, *tags in w.get("clouds", []):
        ch, cw = sprite(name).shape[:2]
        for again in range(-2, 3):
            px, py = x + again * fw, stretch(y) - ch // 2
            if not in_text(left + px - cw // 2, py, 4):
                draw(name, px, py, "cloud", tags)

    # Things on the ground
    veil = w.get("veil")
    for name, x, y, role, *tags in s["layers"]:
        only = [g[5:] for g in tags if g.startswith("only:")]
        if only and season not in only or f"not:{season}" in tags or "dry" in tags and w.get("wet"):
            continue
        if veil and role not in ("background", "city", "mountain"):
            first, last, most = veil
            for oy in range(max(0, first + top), last + top):
                for ox in range(width):
                    if BAYER[oy % 4 * 4 + ox % 4] * (last - first) < most * (oy - top - first) and not in_text(ox, oy, 4):
                        dot(ox, oy, t["bank"])
            veil = None
        draw(name, x, y + top, role, tags, cover=w.get("cover", False) and "bare" not in tags)
    for x, y, length, color in s.get("lights", {}).get(part, []):
        for i in range(length):
            dot(x + left + i, y + top, color)
    for name, x, y, *tags in DATA["holidays"].get(holiday, []):
        draw(name, x, y + top, "holiday", tags)

    # Things in the air
    roll = dice(57)
    for i in range(w.get("rain", 0) * width * height // (fw * fh)):
        x, y = roll(width + 2), roll(height)
        for k in range(4):
            if not in_text(x - k // 2, y + k, 4):
                dot(x - k // 2, y + k, t["drop"])
    for i in range(w.get("specks", 0) * width * height // (fw * fh)):
        x, y = roll(width), roll(height)
        for k in range(2 if i % w["double"] == 0 else 1):
            if not in_text(x + k, y, 4):
                dot(x + k, y, t["drop"])
    for i in range(w.get("banks", 0) * width // fw):
        x, y, length = roll(width + 20) - 20, horizon + top - 8 + roll(fh - horizon + 4), 10 + roll(24)
        for k in range(length):
            if not in_text(x + k, y - 1, 4):
                dot(x + k, y, t["bank"])
                if 3 < k < length - 5:
                    dot(x + k, y - 1, t["bank"])
    return img


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("scene"), p.add_argument("time"), p.add_argument("out")
    p.add_argument("--weather", default="clear", choices=WEATHERS)
    p.add_argument("--season", default="summer", choices=["spring", "summer", "autumn", "winter"])
    p.add_argument("--holiday", choices=list(DATA["holidays"]))
    p.add_argument("--extra-top", type=int, default=0)
    p.add_argument("--width", type=int)
    p.add_argument("--moon", type=float, default=MOON)
    p.add_argument("--scale", type=int, default=1)
    a = p.parse_args()
    width = a.width or named("scenes", a.scene).get("width", DATA["frame"][0])
    im = Image.fromarray(compose(a.scene, a.time, width, a.extra_top, a.moon, a.weather, a.season, a.holiday))
    im.resize((im.width * a.scale, im.height * a.scale), Image.NEAREST).save(a.out)
