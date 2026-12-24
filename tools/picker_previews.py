"""Makes the pictures that the widget picker shows before Android 15 from the screenshot tests, so they are always what
the widgets really look like. Run it after recording new screenshots. usage: python tools/picker_previews.py"""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent / "app/src"
PICTURES = {"weather": "medium_day", "clock": "medium_sunset", "analog": "small"}
KINDS = ("weather", "clock", "hourly", "daily", "analog", "world", "date", "air", "sun", "scene")

for kind in KINDS:
    im = Image.open(ROOT / f"test/screenshots/widget_{kind}_{PICTURES.get(kind, 'medium')}.png").convert("RGB")
    colors = im.quantize(255, dither=Image.Dither.NONE)
    # The corners outside the widget are see-through.
    mask = Image.new("L", (im.width * 4, im.height * 4))
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, mask.width - 1, mask.height - 1), 4 * 75, fill=255)
    mask = mask.resize(im.size).point(lambda v: 255 if v > 127 else 0)
    out = Image.new("P", im.size, 255)
    out.putpalette(colors.getpalette()[:765] + [0, 0, 0])
    out.paste(colors, mask=mask)
    file = ROOT / f"main/res/drawable-nodpi/preview_{kind}.png"
    out.save(file, transparency=255, optimize=True)
    print(file.name, im.size, file.stat().st_size)
