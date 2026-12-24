"""Tabiat Bridge scene. usage: tabiat.py BRIDGE

The bridge is generated. The generated hillsides were too coarse and hid the columns, so the woods and the expressway
are drawn here from the site notes: two wooded banks, the right one higher, and Modares Expressway between them.
"""
import random
import sys
import numpy as np
from common import NONE, P, load, save, wide

bridge = wide(load(sys.argv[1]))
save(bridge, "tabiat_bridge")

W, H, TOP, MID = 320, 46, 34, 160      # the strip starts at row 34 of the scene; the road's middle is column 160
VANISH = 66                            # the row where the road disappears between the banks


def smooth(points, x):
    xs, ys = zip(*points)
    return float(np.interp(x, xs, ys))


LEFT = [(-160, 44), (-110, 47), (-80, 51), (-58, 57), (-40, 63), (-22, 68), (-14, 69)]
RIGHT = [(14, 69), (22, 67), (34, 62), (46, 56), (62, 51), (80, 47), (110, 44), (160, 42)]


def road_half(y):
    return 2.5 + (y - VANISH) * 2.9


image = np.zeros((H, W, 4), np.uint8)
owner = np.zeros((H, W), np.uint8)     # 1 trees that turn in autumn, 2 pines, 0 the rest


def dot(x, y, color, kind=0):
    if 0 <= x < W and TOP <= y < TOP + H:
        image[y - TOP, x] = P[color]
        owner[y - TOP, x] = kind


rnd = random.Random(1395)
# The far end of the road: a low line of trees with a few pale towers of north Tehran behind it.
for x, w, h in ((144, 4, 9), (149, 3, 6), (154, 4, 11), (161, 3, 8), (166, 5, 10), (173, 3, 6)):
    for y in range(70 - h, 72):
        for i in range(w):
            dot(x + i, y, "mist" if i < w - 1 else "haze")
        if (y + x) % 2:
            dot(x + 1, y, "slate")
for x in range(128, 193):
    for y in range(67 + (x * 7 % 5 in (0, 2)), 72):
        dot(x, y, "plane_dim", 2)

# Woods, from the back to the front.
def outline(x):
    return smooth(LEFT if x < 0 else RIGHT, x)


for x in range(-160, 160):             # dark undergrowth, so that nothing shines through
    if abs(x) >= 14:
        for y in range(int(outline(x)) + 2, 80):
            if abs(x) > road_half(y) - 2:
                dot(x + MID, y, "plane_dim", 2)
trees = []
y = 42.0
while y < 86:
    near = (y - 42) / 38
    step = 5 + 3 * near
    x = -160 + rnd.random() * step
    while x < 160:
        top = outline(x)
        if abs(x) >= 14 and y >= top - 1:
            trees.append((y + rnd.random() * 1.6, x + MID, rnd.random()))
        x += step * (.8 + .5 * rnd.random())
    y += 2.7 + 1.5 * near
for y, x, dice in sorted(trees):
    near = (y - 42) / 38
    r = 2.4 + 1.6 * near + dice * .8
    if y + r > VANISH and abs(x - MID) - r < road_half(min(79, y + r)) + 1:
        continue
    pine = dice < .24
    for py in range(int(y - 2 * r), int(y + r + 2)):
        for px in range(int(x - r - 1), int(x + r + 2)):
            dx, dy = px + .5 - x, py + .5 - y
            if pine:                   # a narrow cone
                inside = -1.7 * r <= dy <= r and abs(dx) <= (dy + 1.7 * r) / (2.7 * r) * r * .85 + .3
            else:
                inside = dx * dx + dy * dy <= r * r
            if not inside:
                continue
            spot = (dx + .3 * r) ** 2 + (dy + .35 * r) ** 2 < (.5 * r) ** 2
            rim = dx * dx + dy * dy > (.72 * r) ** 2 and dx + dy > -.3 * r
            if pine:
                dot(px, py, "plane_dim" if dx < 0 else "night", 2)
            else:
                dot(px, py, "plane_lit" if spot else "plane_dim" if rim else "plane", 1)

# The expressway, two sides with a clipped hedge between them.
for y in range(VANISH, TOP + H):
    half = road_half(y)
    for x in range(int(MID - half - 1), int(MID + half + 2)):
        d = abs(x + .5 - MID)
        if d <= half:
            hedge = .8 + (y - VANISH) * .28
            if d < hedge:
                dot(x, y, "plane_lit" if x + .5 < MID and (y + x) % 3 else "plane", 2)
            elif d < hedge + 1:
                dot(x, y, "marble_mid")
            elif half - d < 1.2:
                dot(x, y, "marble")
            elif abs(d - (hedge + half) / 2) < .5 + (y - VANISH) * .02 and (y * y // 14) % 2 == 0:
                dot(x, y, "snow")
            else:
                dot(x, y, "asphalt")


def car(x, y, size, body, away):
    """Seen from behind (away) or from the front. [y] is the row of its wheels."""
    w = {0: 3, 1: 5, 2: 8}[size]
    lamp = "ember" if away else "lamp"
    if size == 0:
        for i in range(3):
            dot(x + i, y - 1, body)
        dot(x, y, lamp), dot(x + 1, y, "ink"), dot(x + 2, y, lamp)
        return
    glass = 1 if size == 1 else 2
    for i in range(1, w - 1):
        dot(x + i, y - glass - size - 2, body)
        for g in range(glass):
            dot(x + i, y - size - 1 - g - (1 if size == 2 else 0), "dusk" if away else "slate")
    for i in range(w):
        for j in range(1, size + 2):
            dot(x + i, y - j, body)
    dot(x, y - size, lamp), dot(x + w - 1, y - size, lamp)
    if size == 2:
        dot(x + 1, y - size, lamp), dot(x + w - 2, y - size, lamp)
        for i in range(3, 5):
            dot(x + i, y - 1, "snow" if away else "ink")
    dot(x, y, "ink"), dot(x + w - 1, y, "ink")


car(163, 69, 0, "marble_lit", True)
car(152, 70, 0, "snow", False)
car(147, 73, 1, "ember", False)
car(171, 74, 1, "marble_lit", True)
car(178, 79, 2, "taxi", True)
car(134, 79, 2, "marble_lit", False)

road = image.copy()
road[owner != 0] = NONE
save(road, "tabiat_road")
for kind, name in ((1, "tabiat_woods"), (2, "tabiat_pines")):
    part = image.copy()
    part[owner != kind] = NONE
    save(part, name)

# The columns go down to the ground, behind the first trees.
tall = np.zeros((40, W, 4), np.uint8)
tall[:38] = bridge
tall[38:] = bridge[37]
save(tall, "tabiat_bridge")
