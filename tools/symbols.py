#!/usr/bin/env python3
"""Write the outline and filled weather symbols as vector drawables. The pixel ones are sprites (icon_*.png)."""
import math, pathlib
OUT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/res/drawable"
WHITE = "#FFFFFFFF"

def circle(x, y, r):
    return f"M{x - r},{y}a{r},{r} 0 1,0 {2 * r},0a{r},{r} 0 1,0 {-2 * r},0z"
def rays(x, y, a, b, n=8, start=0, skip=()):
    out = ""
    for i in range(n):
        if i not in skip:
            c, s = math.cos(math.radians(start + i * 360 / n)), math.sin(math.radians(start + i * 360 / n))
            out += f"M{x + a * c:.2f},{y + a * s:.2f}L{x + b * c:.2f},{y + b * s:.2f}"
    return out
def cloud(dx=0, dy=0, k=1.0):
    p = lambda x, y: f"{dx + x * k:.2f},{dy + y * k:.2f}"
    r = lambda v: f"{v * k:.2f}"
    return (f"M{p(6.5, 18)}a{r(4)},{r(4)} 0 0,1 {r(-.4)},{r(-7.98)}a{r(6)},{r(6)} 0 0,1 {r(11.6)},{r(-.9)}"
            f"a{r(4.5)},{r(4.5)} 0 0,1 {r(.3)},{r(8.88)}z")
MOON = "M20,14.5A8.5,8.5 0 1,1 9.5,4a6.8,6.8 0 0,0 10.5,10.5z"
SMALL_MOON = "M21,8.6A5,5 0 1,1 15,2.6a4,4 0 0,0 6,6z"
UP = cloud(0, -3.5)
DROPS = "M8,17.5l-1.2,3M12.4,17.5l-1.2,3M16.8,17.5l-1.2,3"
FLAKES = "".join(rays(x, y, 0, 1.6, 6) for x, y in ((7.5, 19), (12.3, 20.6), (17, 19)))
BOLT = "M12.6,12.5l-3.2,4.6h3l-1.4,4.4"
# name: (areas, lines). Areas are filled in the filled style and drawn as lines in the outline style.
S = {
    "sun": ([circle(12, 12, 4.4)], [rays(12, 12, 7, 9.6)]),
    "moon": ([MOON], []),
    "sun_cloud": ([cloud(.6, 3, .92)], ["M9.2,7.6a3.8,3.8 0 0,1 6.6,.6" , rays(12.4, 9.6, 6.4, 8.4, 8, 180, skip=(4, 5, 6, 7, 0))]),
    "moon_cloud": ([cloud(-.4, 3, .88)], [SMALL_MOON]),
    "clouds": ([cloud(-.8, 2.6, .92)], ["M10,5.4a4.8,4.8 0 0,1 8.8,1.6a3.9,3.9 0 0,1 2.6,6"]),
    "rain": ([UP], [DROPS]),
    "storm": ([UP], [BOLT]),
    "snow": ([UP], [FLAKES]),
    "fog": ([cloud(0, -5)], ["M4,16.5h13M7,19.5h13"]),
    "dust": ([], ["M3,8.5h10.5a2.6,2.6 0 1,0 -2.5,-3.4M3,12.5h15a2.8,2.8 0 1,1 -2.7,3.6M3,16.5h7.5a2.3,2.3 0 1,1 -2.2,3"]),
}
for name, (areas, lines) in S.items():
    for style in ("outline", "filled"):
        body = ""
        for d in areas:
            fill = f'\n        android:fillColor="{WHITE}"' if style == "filled" else ""
            body += f'    <path{fill}\n        android:pathData="{d}"\n        android:strokeColor="{WHITE}"\n        android:strokeLineJoin="round"\n        android:strokeWidth="{1.6 if style == "outline" else .8}" />\n'
        for d in lines:
            # In the filled style, a line that crosses the cloud would vanish into it, so it is cut out by being thicker outside only.
            body += f'    <path\n        android:pathData="{d}"\n        android:strokeColor="{WHITE}"\n        android:strokeLineCap="round"\n        android:strokeLineJoin="round"\n        android:strokeWidth="{1.6 if style == "outline" else 2.2}" />\n'
        (OUT / f"symbol_{name}_{style}.xml").write_text(
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    android:width="24dp"\n    android:height="24dp"\n'
            f'    android:viewportWidth="24"\n    android:viewportHeight="24">\n{body}</vector>\n')
# The dial and hands of the analog clock, on a 240 unit square. Android scales all three together.
def vector(size, body):
    return ('<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{size}dp"\n    android:height="{size}dp"\n    android:viewportWidth="240"\n    android:viewportHeight="240">\n{body}</vector>\n')
def path(d, color):
    return f'    <path\n        android:fillColor="{color}"\n        android:pathData="{d}" />\n'
box = lambda x, y, w, h: f"M{x},{y}h{w}v{h}h{-w}z"
for tone, color in (("ink", "#FF12141F"), ("snow", "#FFF4F7F5")):
    ticks = ""
    for i in range(12):
        a = math.radians(i * 30)
        x, y = 120 + 104 * math.sin(a), 120 - 104 * math.cos(a)
        s = 12 if i % 3 == 0 else 6
        ticks += box(round(x / 4) * 4 - s // 2, round(y / 4) * 4 - s // 2, s, s)
    (OUT / f"dial_{tone}.xml").write_text(vector(240, path(ticks, color)))
    (OUT / f"hand_hour_{tone}.xml").write_text(vector(240, path(box(115, 64, 10, 70) + box(112, 72, 16, 34), color)))
    (OUT / f"hand_minute_{tone}.xml").write_text(vector(240, path(box(117, 28, 6, 104) + box(114, 114, 12, 12), color)))
