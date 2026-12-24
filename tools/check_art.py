#!/usr/bin/env python3
"""Check every sprite and composed scene: palette only, alpha on/off, no key colour, and text contrast over the calm area."""
import pathlib, sys
import numpy as np
from PIL import Image
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from compose import DATA, PAL, ROOT, compose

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
for name, s in DATA["scenes"].items():
    for t in DATA["times"]:
        img = compose(name, t)
        say({tuple(map(int, c)) for c in np.unique(img.reshape(-1, 3), axis=0)} <= allowed, f"{name} {t}: palette only")
        x0, y0, x1, y1 = s["calm"]; bg = lum(img[y0:y1, x0:x1])
        worst = {n: float(((np.maximum(bg, lum(PAL[n])) + .05) / (np.minimum(bg, lum(PAL[n])) + .05)).min()) for n in ("ink", "snow")}
        best = max(worst, key=worst.get)
        print(f"     text area: {best} text, worst contrast {worst[best]:.1f}" + ("" if worst[best] >= 4.5 else "  -> needs outline or scrim"))
im = np.array(Image.open(ROOT / "art/azadi-day@8x.png")); one = np.array(Image.open(ROOT / "art/azadi-day.png"))
say((im == one.repeat(8, 0).repeat(8, 1)).all() and one.shape[:2] == (80, 160), "azadi-day is 160x80 and the 8x copy has uniform pixels")
sys.exit(not ok)
