"""Small things of Tehran, drawn by hand: cats, pigeons, tea, rooftop coolers, and what stands on the table at Nowruz and
on Yalda night. usage: things.py BRT_BUS (generated)"""
import sys
import numpy as np
from common import P, load, rect, rows, save

KEY = dict(o="amber", O="ember", w="snow", W="marble_lit", b="brick", e="earth", i="ink", k="asphalt", s="slate", h="haze", m="mist", d="dusk", t="tile", T="tile_pale", D="tile_deep",
           r="anar", R="rose", E="ember", g="plane", G="plane_dim", l="plane_lit", y="taxi", L="lamp", u="dust", c="clay", M="marble", n="marble_mid", N="marble_dim", p="plum")


def draw(name, *lines):
    a = np.zeros((len(lines), len(lines[0]), 4), np.uint8)
    assert len({len(l) for l in lines}) == 1, (name, [len(l) for l in lines])
    rows(a, 0, 0, *lines, **KEY)
    save(a, name)


draw("cat",                                                  # sits and looks at the viewer's left
     "o..o......",
     "oooo......",
     "ioio......",
     "owwoo.....",
     ".wwooO....",
     ".wwooOo...",
     ".wwoooOo..",
     ".woooOoo.o",
     ".wowoooo.O",
     ".wowoooOo.")
draw("cat_walk",
     "...........s.",
     "............s",
     "h.h........s.",
     "hhhssshsshs..",
     "ihihshshshh..",
     "hwhhhhhhhhh..",
     "..hhwwwhhhs..",
     "..h.h...h.h..",
     "..h..h..h..h.")
draw("pigeon", ".ss......", "ois......", ".tt......", ".pthhh...", ".hhhssss.", "..hhhhsss", "...E.E...")
draw("pigeon_peck", "....hhss.", "..phhsssh", ".tphhhh..", "sst..E...", "oi...E...")
draw("pigeon_fly", "....d.....", "...ds..dd.", ".s.ssdss..", "oisthhhss.", "...hhhh.ss")
draw("tea", "wL.L", "wrrw", ".rr.", "wrrw", "mwwm")
draw("cooler", "uWWWWM", "WnMnMM", "WnMnMM", ".N..N.")

# A table with a cloth, in front of the scene on the feast days.
def table(name, cloth, edge, fringe):
    a = np.zeros((24, 46, 4), np.uint8)
    rect(a, 0, 13, 46, 11, cloth), rect(a, 0, 13, 46, 1, edge)
    for x in range(0, 46, 6):                                # a termeh pattern
        rows(a, x + 1, 16, ".q.", "qxq", ".q.", q=fringe, x=edge)
        rows(a, x + 4, 20, ".q.", "qxq", ".q.", q=fringe, x=edge)
    return a


a = table("haft", "tile_deep", "taxi", "tile")
rows(a, 1, 3, ".l.l.l.l.l.", "lglglglglgl", "glglglglglg", "lglglglglgl", "grrrrrrrrrg", "WWWWrrWWWWW", ".WWWrRWWWW.", "..WWWWWWW..", "...MMMMM...", **KEY)   # wheat sprouts in a dish
rect(a, 4, 12, 5, 1, "marble")
rows(a, 14, 4, "..mmmm..", ".m....m.", "mTTTTTTm", "mToooyTm", "mTTooTTm", "mTTTTTTm", ".mTTTTm.", "..mmmm..", "...mm...", **KEY)               # the goldfish
rows(a, 24, 0, "..p..", ".pRp.", "pRpRp", ".pRp.", "pRpRp", ".pRp.", "g.g.g", "ggggg", ".ttt.", ".tTt.", ".ttt.", ".ttt.", ".DDD.", **KEY)         # a hyacinth
rows(a, 31, 6, ".EE..rR.", "EREErrRr", "EEEErrrr", ".EE..rr.", "MWWWWWWM", ".WWWWWW.", "..MMMM..", **KEY)                                              # apples in a bowl
rows(a, 41, 4, ".L.", ".y.", ".w.", ".w.", ".w.", ".w.", ".w.", "yyy", ".y.", **KEY)                                                                    # a candle
save(a, "nowruz")
a = table("yalda", "anar", "taxi", "ember")
rows(a, 1, 3, "............r", "...........rr", ".........rrri", ".......rrirrl", ".....rrrrrrlg", "..rrrirrrrlwg", ".rirrrrrrlwg.", "rrrrrirrlwgg.", "lllllllllwg..", ".ggggggggg...", **KEY)   # watermelon
rows(a, 16, 3, "..r.r..", "..rrr..", ".rrERr.", "rrErrrr", "rErrrrr", "rrrrrrr", "rrrrrrr", ".rrrrr.", "..rrr..", "..ppp..", **KEY)                      # a pomegranate
rows(a, 24, 6, ".uuuuu.", "uRrRrRu", "urRrRru", "uRrurRu", "urRrRru", ".rRrRr.", "..ppp..", **KEY)                                                       # half of one
rows(a, 33, 8, "ouccuo.", "cuocuoc", "WWWWWWW", ".WWWWW.", "..MMM..", **KEY)                                                                             # nuts
rows(a, 41, 1, ".L.", "LyL", ".y.", ".w.", ".w.", ".w.", ".w.", ".w.", ".w.", ".w.", "yyy", ".y.", **KEY)                                               # a candle
save(a, "yalda")

# A cat asleep on a rooftop cooler, for the empty screens of the app. 48 x 40.
a = np.zeros((40, 48, 4), np.uint8)
rect(a, 6, 16, 32, 18, "marble_lit"), rect(a, 6, 16, 32, 1, "marble"), rect(a, 36, 18, 2, 16, "marble"), rect(a, 6, 33, 32, 1, "marble_mid")
for y in range(20, 32, 3):
    rect(a, 9, y, 25, 1, "marble_mid"), rect(a, 9, y + 1, 25, 1, "marble")
rect(a, 8, 34, 3, 5, "marble_dim"), rect(a, 33, 34, 3, 5, "marble_dim"), rect(a, 38, 24, 5, 2, "haze"), rect(a, 41, 26, 2, 13, "haze"), rect(a, 42, 26, 1, 13, "slate"), rect(a, 0, 39, 48, 1, "marble_mid")
rows(a, 9, 4,                                                 # the head on the paws, the tail around the body
     ".o....o................",
     ".oo..oo.....ooOooo.....",
     ".oEooEo...oooOooOooo...",
     ".oooooo.oooOoooOooOoo..",
     "oooOOooooooOooOoooOooo.",
     "oooooooooooooOoooOooOoo",
     "oiiooiiooooooooooooooOo",
     "oooMMoooooooooooooooooo",
     "ooMRRMooooooooOoooOoooo",
     ".oMMMMooooOoooOoooOoooO",
     "..ooooooooOoooOoooOooO.",
     ".MMMooMMMoooooooooooo..", **KEY)
rows(a, 33, 7, "h....h", "hrrrrh", "hrRrrh", ".hrrh.", ".hrrh.", "hrrRrh", "hrrrrh", ".hhhh.", "MMMMMM", **KEY)   # tea in a waisted glass
save(a, "empty_cat")

bus = load(sys.argv[1])                                      # lit windows need a colour that changes at night
bus[(bus == P["asphalt"]).all(-1)] = P["marble_dim"]
save(bus, "brt_bus")
