# Drawing scripts

Each script writes the sprites of one place to `art/app/sprites/`. Raw images went through `tools/pixelize.py` first; the
pieces that came out are in `art/pieces/`. Everything else in these scripts is drawn by hand, pixel by pixel, from the
site briefs in `art/sites/`. Running them again gives the same files.

```
cd <project>; P=art/pieces
python art/touchup/milad.py $P/milad_tower.png $P/milad_city.png $P/milad_road.png
python art/touchup/tabiat.py $P/tabiat_bridge.png
python art/touchup/damavand.py $P/damavand_cone.png $P/damavand_city.png $P/damavand_ridge.png
python art/touchup/valiasr.py $P/plane_summer.png $P/plane_winter.png $P/valiasr_shops.png
python art/touchup/bazaar.py $P/bazaar_gate.png
python art/touchup/golestan.py
python art/touchup/darband.py
python art/touchup/sky.py
python art/touchup/things.py $P/brt_bus.png
```

Mountains have outlines measured from elevation data, with the surface of a generated picture (run in `tools/`):

```
R=../art/raw; S=../art/sites; O=../art/app/sprites
python mountains.py $R/011-alborz-front.jpg $S/milad-skyline.json $O/alborz_milad.png --deg 2.3 --center 0 --rows 20 --zoom 9
python mountains.py $R/011-alborz-front.jpg $S/tabiat-skyline.json $O/alborz_tabiat.png --deg 3 --center 0 --rows 27 --zoom 8
python mountains.py $R/014-damavand-ridge.jpg $S/damavand-skyline.json ../art/pieces/damavand_ridge.png --deg 16 --tall 24 --center 72 --rows 80 --ridges near --zoom 21 --width 352
```

Afterwards run `tools/check_art.py` and `tools/export_app.py`.

| Made from a generated image, then touched up | Drawn by hand |
|---|---|
| Azadi Tower and its square, taxi, Milad Tower, its city and road, Tabiat Bridge, Damavand's cone and the city below it, plane trees, Valiasr shops, bazaar gate, BRT bus | Weather symbols, clouds, lightning, Tabiat's woods and road, the bazaar around the gate, all of Golestan Palace and Darband, cats, pigeons, coolers, tea, the Nowruz and Yalda tables, the cat of the empty screens |

The right column was planned as generated images too. The image service stopped working from this location on 24 December
2026, so it was drawn by hand instead.
