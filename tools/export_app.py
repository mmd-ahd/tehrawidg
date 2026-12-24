#!/usr/bin/env python3
"""Write app/src/test/resources/scenes/: scenes drawn by compose.py. SceneArtTest checks that the app draws the same pixels.

The file names say what is drawn: scene-part-width-top-moon-weather-season-holiday. "none" is a moon below the horizon."""
from itertools import count
from multiprocessing import Pool
from PIL import Image
from compose import DATA, ROOT, compose

golden = ROOT / "app/src/test/resources/scenes"
SIZES = ((160, 0, .12), (88, 17, None), (213, 91, .8), (420, 4, .3))
WEATHER = ("clear", *DATA["weather"])
SEASONS = tuple(DATA["seasons"])

def jobs():
    """Every scene in every light and size, and every weather, season and holiday in turn."""
    n = count()
    for name in DATA["scenes"]:
        for part in ("dawn", "day", "sunset", "night"):
            for w, top, moon in SIZES:
                i = next(n)
                yield name, part, w, top, moon, WEATHER[i % len(WEATHER)], SEASONS[i // 3 % 4], (None, None, "nowruz", None, "yalda")[i % 5]

def write(job):
    im = Image.fromarray(compose(*job))
    im.quantize(256).save(golden / ("-".join("none" if v is None else str(v) for v in job) + ".png"), optimize=True)

if __name__ == "__main__":
    golden.mkdir(parents=True, exist_ok=True)
    for old in golden.glob("*.png"):
        old.unlink()
    with Pool(8) as pool:
        pool.map(write, jobs())
