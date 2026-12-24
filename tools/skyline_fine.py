#!/usr/bin/env python3
"""A finer real skyline for one direction, split into a near and a far ridge.

usage: skyline_fine.py LAT LON EYE_M FROM_DEG TO_DEG STEP_DEG SPLIT_KM OUT.json
"near" is the highest terrain closer than SPLIT_KM, "far" the highest beyond it. Development only.
"""
import concurrent.futures as cf, json, math, sys, time, urllib.request

la, lo, up, a0, a1, step, split = map(float, sys.argv[1:8])
D = [1.5 * 1.1 ** i for i in range(42)]
D += [d + .5 for d in D if d > 20]

def fetch(c):
    url = ("https://api.open-meteo.com/v1/elevation?latitude=" + ",".join(f"{p[0]:.5f}" for p in c)
           + "&longitude=" + ",".join(f"{p[1]:.5f}" for p in c))
    for wait in (1, 3, 8, 0):
        try:
            return json.load(urllib.request.urlopen(url, timeout=25))["elevation"]
        except OSError:
            if not wait:
                raise
            time.sleep(wait)

az = [a0 + i * step for i in range(round((a1 - a0) / step) + 1)]
def at(z, d):
    y = la + d * math.cos(math.radians(z)) / 110.95
    return y, lo + d * math.sin(math.radians(z)) / (111.32 * math.cos(math.radians((la + y) / 2)))
pts = [(la, lo)] + [at(z, d) for z in az for d in D]
with cf.ThreadPoolExecutor(4) as ex:
    e = [x for r in ex.map(fetch, [pts[i:i + 100] for i in range(0, len(pts), 100)]) for x in r]
eye, out = e[0] + up, []
for i, z in enumerate(az):
    row = [(math.degrees(math.atan2(h - eye - d * d / 12742 * 870, d * 1000)), d) for d, h in zip(D, e[1 + i * len(D):])]
    out.append({"az": round(z, 2), "near": round(max(r[0] for r in row if r[1] < split), 2),
                "far": round(max([r[0] for r in row if r[1] >= split] or [-9]), 2)})
json.dump({"lat": la, "lon": lo, "ground_m": e[0], "eye_m": eye, "split_km": split, "skyline": out}, open(sys.argv[8], "w"), indent=0)
print(sys.argv[8], e[0], " ".join(f"{o['az']:.0f}:{o['near']}/{o['far']}" for o in out[::3]))
