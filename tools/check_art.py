#!/usr/bin/env python3
"""Check every sprite and composed scene: palette only, alpha on/off, no key colour, and text contrast over the calm area."""
import pathlib, sys
from multiprocessing import Pool
import numpy as np
from PIL import Image
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from compose import DATA, PAL, ROOT, compose, named

ok, allowed = True, set(PAL.values())
def say(good, text):
    global ok
    ok &= good; print("ok  " if good else "FAIL", text)
say(len(allowed) == 32 and (255, 0, 255) not in allowed, "palette has 32 unique colours and no key colour")
for f in sorted((ROOT / "art/app/sprites").glob("*.png")):
    a = np.array(Image.open(f).convert("RGBA"))
    used = {tuple(map(int, c)) for c in a[a[..., 3] > 0][:, :3]}
    say(set(np.unique(a[..., 3])) <= {0, 255} and used <= allowed, f"{f.name}: {a.shape[1]}x{a.shape[0]}, {len(used)} colours")
def lum(c):
    c = np.asarray(c) / 255; c = np.where(c <= .04045, c / 12.92, ((c + .055) / 1.055) ** 2.4); return c @ [.2126, .7152, .0722]

def check(job):
    """One scene in one weather and light, as wide as its frame and as wide as widgets get. Everything left of the text counts too."""
    name, part, weather, width = job
    img = compose(name, part, width or DATA["scenes"][name].get("width", 160), weather=weather, season="winter")
    fine = {tuple(map(int, c)) for c in np.unique(img.reshape(-1, 3), axis=0)} <= allowed
    _, y0, x1, y1 = named("scenes", name)["calm"]
    left = min((img.shape[1] - DATA["frame"][0]) // 2, named("scenes", name).get("most_left", img.shape[1]))
    bg = lum(img[y0:y1, 0:x1 + left])
    worst = {n: float(((np.maximum(bg, lum(PAL[n])) + .05) / (np.minimum(bg, lum(PAL[n])) + .05)).min()) for n in ("ink", "snow")}
    best = max(worst, key=worst.get)
    return fine and worst[best] >= 4.5, f"{name} {part} {weather} {width or ''}: {best} text, worst contrast {worst[best]:.1f}" + ("" if fine else ", colours outside the palette")

jobs = [(n, p, w, x) for n in DATA["scenes"] for p in ("dawn", "day", "sunset", "night") for w in ("clear", *DATA["weather"]) for x in ((None,) if n.endswith("_small") else (None, 420))]
with Pool(8) as pool:
    results = pool.map(check, jobs, chunksize=8)
for good, text in results:
    if not good:
        say(False, text)
say(all(g for g, _ in results), f"{len(results)} scenes in the palette and readable")
im = np.array(Image.open(ROOT / "art/azadi-day@8x.png")); one = np.array(Image.open(ROOT / "art/azadi-day.png"))
say((im == one.repeat(8, 0).repeat(8, 1)).all() and one.shape[:2] == (80, 160), "azadi-day is 160x80 and the 8x copy has uniform pixels")
sys.exit(not ok)
