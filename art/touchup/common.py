"""What the touch-up scripts share: named colours and small drawing helpers on a sprite array."""
import json, pathlib
import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
P = {n: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,) for n, h in json.loads((ROOT / "art/app/palette.json").read_text())["colors"]}
NONE = (0, 0, 0, 0)

def load(path):
    return np.array(Image.open(path).convert("RGBA"))

def save(a, name):
    Image.fromarray(a).save(ROOT / f"art/app/sprites/{name}.png")

def rect(a, x, y, w, h, color):
    a[y:y + h, x:x + w] = P[color] if color else NONE

def rows(a, x, y, /, *lines, **key):
    """Letters to colours, "." leaves a pixel as it is, "-" clears it."""
    for j, line in enumerate(lines):
        for i, c in enumerate(line):
            if c != "." and 0 <= y + j < a.shape[0] and 0 <= x + i < a.shape[1]:
                a[y + j, x + i] = NONE if c == "-" else P[key[c]]

def swap(a, **pairs):
    out = a.copy()
    for old, new in pairs.items():
        out[(a == P[old]).all(-1)] = P[new] if new else NONE
    return out

def wide(a, width=320):
    """Repeats a strip as its own mirror image until it is [width] pixels wide, centred on the original."""
    pair = np.concatenate([a, a[:, ::-1]], 1)
    x0 = (width - a.shape[1]) // 2
    return pair[:, [(x - x0) % pair.shape[1] for x in range(width)]]

def scale3x(a):
    """Three times larger without blur: corners of colour areas are rounded off pixel by pixel (the Scale3x rule)."""
    h, w = a.shape[:2]
    e = np.pad(a, ((1, 1), (1, 1), (0, 0)), mode="edge")
    n = {(dy, dx): e[1 + dy:1 + dy + h, 1 + dx:1 + dx + w] for dy in (-1, 0, 1) for dx in (-1, 0, 1)}
    A, B, C, D, E, F, G, H, I = (n[y, x] for y in (-1, 0, 1) for x in (-1, 0, 1))
    eq = lambda p, q: (p == q).all(-1)
    out = np.repeat(np.repeat(a, 3, 0), 3, 1)
    def put(y, x, rule, c):
        part = out[y::3, x::3]
        part[rule] = c[rule]
    ok = ~eq(B, H) & ~eq(D, F)
    put(0, 0, ok & eq(D, B), D), put(0, 2, ok & eq(B, F), F), put(2, 0, ok & eq(D, H), D), put(2, 2, ok & eq(H, F), F)
    put(0, 1, ok & (eq(D, B) & ~eq(E, C) | eq(B, F) & ~eq(E, A)), B)
    put(1, 0, ok & (eq(D, B) & ~eq(E, G) | eq(D, H) & ~eq(E, A)), D)
    put(1, 2, ok & (eq(B, F) & ~eq(E, I) | eq(H, F) & ~eq(E, C)), F)
    put(2, 1, ok & (eq(D, H) & ~eq(E, I) | eq(H, F) & ~eq(E, G)), H)
    return out
