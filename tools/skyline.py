#!/usr/bin/env python3
"""Real mountain skyline seen from a point: the highest terrain angle for each compass direction.

usage: skyline.py LAT LON OUT.json [--step DEG]
Uses the Open-Meteo elevation API (Copernicus DEM, 90 m). Development only.
"""
import argparse, concurrent.futures as cf, json, math, time, urllib.request

p = argparse.ArgumentParser()
p.add_argument("lat", type=float), p.add_argument("lon", type=float), p.add_argument("out")
p.add_argument("--step", type=float, default=3)
a = p.parse_args()
DIST = [1.5 * 1.155 ** i for i in range(29)]          # km, 1.5 to about 85
AZ = [i * a.step for i in range(round(360 / a.step))]

def at(az, d):
    la = a.lat + d * math.cos(math.radians(az)) / 110.95
    return round(la, 5), round(a.lon + d * math.sin(math.radians(az)) / (111.32 * math.cos(math.radians(a.lat))), 5)

pts = [(a.lat, a.lon)] + [at(z, d) for z in AZ for d in DIST]

def fetch(chunk):
    url = ("https://api.open-meteo.com/v1/elevation?latitude=" + ",".join(str(c[0]) for c in chunk)
           + "&longitude=" + ",".join(str(c[1]) for c in chunk))
    for wait in (1, 3, 8, 0):
        try:
            return json.load(urllib.request.urlopen(url, timeout=30))["elevation"]
        except OSError:
            if not wait:
                raise
            time.sleep(wait)

with cf.ThreadPoolExecutor(5) as ex:
    elev = [e for part in ex.map(fetch, [pts[i:i + 100] for i in range(0, len(pts), 100)]) for e in part]
eye, elev = elev[0] + 2, elev[1:]
sky = []
for i, z in enumerate(AZ):
    row = [(math.degrees(math.atan2(h - eye - (d * d / (2 * 6371)) * 870, d * 1000)), d, h)
           for d, h in zip(DIST, elev[i * len(DIST):(i + 1) * len(DIST)])]
    ang, d, h = max(row)
    sky.append({"az": z, "deg": round(ang, 2), "km": round(d, 1), "m": round(h)})
json.dump({"lat": a.lat, "lon": a.lon, "ground_m": eye - 2, "skyline": sky}, open(a.out, "w"), indent=0)
for s in sky[::max(1, round(9 / a.step))]:
    print(f"{s['az']:5.0f}  {s['deg']:5.2f} deg  {s['km']:5.1f} km  {s['m']} m  " + "#" * max(0, round(s["deg"] * 5)))
