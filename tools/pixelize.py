#!/usr/bin/env python3
"""Turn a generated "pixel art" picture into a true-grid sprite in the shared palette.

usage: pixelize.py IN OUT.png --size WxH [--fit WxH] [--anchor bottom|top|center]
                   [--no-key] [--colors name,name,...] [--symmetric]
                   [--crop X0,Y0,X1,Y1] [--stretch] [--detail]

1. remove the key colour (#FF00FF, tolerant of JPEG noise) and crop
2. downscale to the exact canvas: each target pixel takes the dominant palette
   colour of the source area it covers, so edges never blend
3. map to the palette with the nearest colour in Oklab, no dithering
4. alpha is fully on or off; stray pixels are removed
5. save an indexed-colour-exact PNG, plus 1x/8x review images in art/review
"""
import argparse
import json
import pathlib

import numpy as np
from PIL import Image
from scipy import ndimage

ROOT = pathlib.Path(__file__).resolve().parent.parent


def load_palette(names=None):
    data = json.loads((ROOT / "art/app/palette.json").read_text())
    entries = [(n, h) for n, h in data["colors"] if not names or n in names]
    missing = set(names or []) - {n for n, _ in entries}
    if missing:
        raise SystemExit(f"not in the palette: {sorted(missing)}")
    rgb = np.array([[int(h[i:i + 2], 16) for i in (1, 3, 5)] for _, h in entries], np.uint8)
    return [n for n, _ in entries], rgb


def oklab(rgb):
    c = np.asarray(rgb, np.float64) / 255
    c = np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)
    lms = c @ np.array([[0.4122214708, 0.2119034982, 0.0883024619],
                        [0.5363325363, 0.6806995451, 0.2817188376],
                        [0.0514459929, 0.1073969566, 0.6299787005]])
    return np.cbrt(lms) @ np.array([[0.2104542553, 1.9779984951, 0.0259040371],
                                    [0.7936177850, -2.4285922050, 0.7827717662],
                                    [-0.0040720468, 0.4505937099, -0.8086757660]])


def key_mask(rgb):
    """True where the pixel is background: strongly magenta, whatever its brightness."""
    r, g, b = (rgb[..., i].astype(int) for i in range(3))
    return (np.minimum(r, b) - g > 70) & (abs(r - b) < 90)


def nearest(rgb, pal):
    lab, plab = oklab(rgb.reshape(-1, 3)), oklab(pal)
    out = np.empty(len(lab), np.int16)
    for i in range(0, len(lab), 65536):
        out[i:i + 65536] = ((lab[i:i + 65536, None] - plab[None]) ** 2).sum(-1).argmin(1)
    return out.reshape(rgb.shape[:-1])


def downscale(idx, n, w, h):
    """Dominant index per target cell; idx == n means transparent."""
    H, W = idx.shape
    ys, xs = (np.arange(H) * h // H), (np.arange(W) * w // W)
    cell = ys[:, None] * w + xs[None]
    votes = np.bincount((cell * (n + 1) + idx).ravel(), minlength=w * h * (n + 1)).reshape(h, w, n + 1)
    solid = votes[..., :n].sum(-1) >= votes[..., n]
    out = votes[..., :n].argmax(-1)
    out[~solid] = n
    return out


def remove_strays(idx, n):
    """Drop islands under 3 px and recolour single pixels unlike all 8 neighbours."""
    lab, count = ndimage.label(idx != n, np.ones((3, 3)))
    if count:
        sizes = ndimage.sum_labels(np.ones_like(idx), lab, range(1, count + 1))
        for i, s in enumerate(sizes, 1):
            if s < 3:
                idx[lab == i] = n
    src = np.pad(idx, 1, mode="edge")
    for y in range(idx.shape[0]):
        for x in range(idx.shape[1]):
            around = np.delete(src[y:y + 3, x:x + 3].ravel(), 4)
            if idx[y, x] != n and not (around == idx[y, x]).any():
                idx[y, x] = np.bincount(around).argmax()
    return idx


def main():
    p = argparse.ArgumentParser()
    p.add_argument("src"), p.add_argument("out")
    p.add_argument("--size", required=True)
    p.add_argument("--fit")
    p.add_argument("--anchor", default="bottom", choices=["bottom", "top", "center"])
    p.add_argument("--no-key", action="store_true")
    p.add_argument("--colors")
    p.add_argument("--symmetric", action="store_true", help="mirror the left half's outline onto the right")
    p.add_argument("--crop", help="use only this part of the source, in source pixels")
    p.add_argument("--stretch", action="store_true", help="fill --fit exactly; for ground planes, where it only changes the viewing angle")
    p.add_argument("--detail", action="store_true", help="keep single pixels, for a source that is already on a clean grid")
    a = p.parse_args()

    W, H = map(int, a.size.split("x"))
    names, pal = load_palette(a.colors.split(",") if a.colors else None)
    n = len(pal)
    rgb = np.array(Image.open(a.src).convert("RGB"))
    if a.crop:
        x0, y0, x1, y1 = map(int, a.crop.split(","))
        rgb = rgb[y0:y1, x0:x1]
    key = np.zeros(rgb.shape[:2], bool) if a.no_key else key_mask(rgb)
    if not a.no_key:
        # JPEG smears the key into the sprite's edge; let the clean interior vote instead.
        key = ndimage.binary_dilation(ndimage.binary_opening(key, iterations=2), iterations=2)
        ys, xs = np.where(ndimage.binary_opening(~key, iterations=2))
        box = slice(ys.min(), ys.max() + 1), slice(xs.min(), xs.max() + 1)
        rgb, key = rgb[box], key[box]
    idx = nearest(rgb, pal)
    idx[key] = n

    fw, fh = map(int, (a.fit or a.size).split("x"))
    if not a.no_key and not a.stretch:
        s = min(fw / idx.shape[1], fh / idx.shape[0])
        fw, fh = max(1, round(idx.shape[1] * s)), max(1, round(idx.shape[0] * s))
    small = downscale(idx, n, fw, fh)
    if a.symmetric:
        half = small[:, :(fw + 1) // 2]
        solid = np.concatenate([half, half[:, ::-1][:, fw % 2:]], 1) != n
        mirrored = np.concatenate([half, half[:, ::-1][:, fw % 2:]], 1)
        small = np.where(solid, np.where(small == n, mirrored, small), n)
    if not a.detail:
        small = remove_strays(small, n)

    if fw > W or fh > H:  # --fit larger than --size: keep the anchored part
        x, y = max(0, (fw - W) // 2), {"bottom": max(0, fh - H), "top": 0, "center": max(0, (fh - H) // 2)}[a.anchor]
        small = small[y:y + H, x:x + W]
        fh, fw = small.shape
    canvas = np.full((H, W), n)
    x0 = (W - fw) // 2
    y0 = {"bottom": H - fh, "top": 0, "center": (H - fh) // 2}[a.anchor]
    canvas[y0:y0 + fh, x0:x0 + fw] = small
    rgba = np.zeros((H, W, 4), np.uint8)
    on = canvas != n
    rgba[on, :3], rgba[on, 3] = pal[canvas[on]], 255
    im = Image.fromarray(rgba)
    out = pathlib.Path(a.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    im.save(out)
    review = ROOT / "art/review"
    review.mkdir(parents=True, exist_ok=True)
    im.resize((W * 8, H * 8), Image.NEAREST).save(review / f"{out.stem}@8x.png")
    used = [names[i] for i in np.unique(canvas[on])]
    print(f"{out}: {W}x{H}, art {fw}x{fh}, {len(used)} colours: {', '.join(used)}")


if __name__ == "__main__":
    main()
