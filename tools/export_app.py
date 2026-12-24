#!/usr/bin/env python3
"""Export what the app needs besides art/app itself.

- app/src/test/resources/scenes/: scenes drawn by compose.py. SceneArtTest checks that the app draws the same pixels.
- res/drawable-nodpi/preview_*.png: pictures for the widget picker on phones without generated previews.
"""
from PIL import Image
from compose import DATA, ROOT, compose

golden = ROOT / "app/src/test/resources/scenes"
golden.mkdir(parents=True, exist_ok=True)
for old in golden.glob("*.png"):
    old.unlink()
for name in DATA["scenes"]:
    for time in DATA["times"]:
        for w, top, moon in ((160, 0, .12), (88, 17, .5), (213, 91, .8), (420, 4, .3)):
            Image.fromarray(compose(name, time, w, top, moon)).save(golden / f"{name}-{time}-{w}-{top}-{moon}.png")
res = ROOT / "app/src/main/res/drawable-nodpi"
res.mkdir(parents=True, exist_ok=True)
for name, time in (("weather", "day"), ("clock", "sunset")):
    im = Image.fromarray(compose("azadi", time)).quantize(32)
    im.resize((im.width * 4, im.height * 4), Image.NEAREST).save(res / f"preview_{name}.png", optimize=True)
