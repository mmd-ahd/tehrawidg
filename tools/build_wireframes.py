#!/usr/bin/env python3
"""Build docs/wireframes.html from the palette and the composed scenes.
usage: build_wireframes.py [PixelifySans.ttf]   (the font is embedded when given)"""
import base64, io, json, pathlib, sys
from PIL import Image
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from compose import ROOT, compose

def uri(im):
    b = io.BytesIO(); im.save(b, "PNG"); return "data:image/png;base64," + base64.b64encode(b.getvalue()).decode()

def scene(time="day", w=160, top=0, crop=None):
    im = Image.fromarray(compose("azadi_square" if crop else "azadi", time, w, top))
    return uri(im.crop(crop) if crop else im)

font = ""
if len(sys.argv) > 1:
    font = "@font-face{font-family:Pixelify;src:url(data:font/ttf;base64,%s)}" % base64.b64encode(open(sys.argv[1], "rb").read()).decode()
colors = json.loads((ROOT / "art/palette.json").read_text())["colors"]
S = {k: scene(k) for k in ("dawn", "day", "sunset", "night")}
SMALL = {k: scene(k, crop=(40, 0, 120, 80)) for k in ("day", "night")}
LARGE = scene("day", top=80)
LARGE_N = scene("night", top=80)

def img(src, cls=""): return f'<img class="px {cls}" src="{src}" alt="">'
def bar(active):
    return "<nav>" + "".join(f'<b class="{"on" if t == active else ""}">{t}</b>' for t in ("Gallery", "Mine", "Places", "Settings")) + "</nav>"
def phone(title, body, note, nav=True, cls=""):
    return f'<figure><div class="ph {cls}"><h3>{title}</h3>{body}{bar(nav) if nav else ""}</div><figcaption>{note}</figcaption></figure>'
def rows(items):
    return "".join(f'<div class="row"><span>{a}<small>{b}</small></span><i>{c}</i></div>' for a, b, c in items)

gallery = phone("Gallery", f'''<div class="chips"><b class="on">All</b><b>Weather</b><b>Clocks</b><b>Dates</b></div>
<div class="card">{img(S["day"])}<p>Tehran Scene<small>12 presets</small></p></div>
<div class="two"><div class="card">{img(SMALL["night"])}<p>Clock</p></div><div class="card">{img(SMALL["day"])}<p>Weather</p></div></div>''',
"Categories filter one list. Tap a card to open the editor.", "Gallery")
editor = phone("Tehran Scene", f'''<div class="stage"><div class="w">{img(S["sunset"])}<div class="ov"><strong>18:42</strong><em>3 Dey 1405</em></div></div>
<div class="chips c"><b>Small</b><b class="on">Medium</b><b>Large</b></div></div>
<div class="tools"><b>Undo</b><b>Redo</b><b>Reset</b><b>Surprise me</b></div>
<div class="tabs"><b class="on">Scene</b><b>Color</b><b>Text</b><b>Layout</b><b>Shape</b><b>More</b></div>
<div class="thumbs">{img(SMALL["day"], "sel")}{img(SMALL["night"])}{img(SMALL["day"])}</div>
{rows([("Match the weather", "Rain, snow, dust and fog", "On"), ("Rotate landmarks", "Every 6 hours", "Off")])}
<div class="cta">Add to home screen</div>''', "The preview stays pinned. Tabs and the main button sit in thumb reach.", None)
mine = phone("My widgets", f'''<h4>On your home screen</h4><div class="card h">{img(SMALL["night"])}<p>Night clock<small>Tehran, updated 12 min ago</small></p></div>
<div class="card h">{img(SMALL["day"])}<p>Morning weather<small>Toronto, updated 3 h ago</small></p></div>
<h4>Saved designs</h4><div class="card h">{img(SMALL["day"])}<p>Azadi, plain<small>Edit, duplicate, export</small></p></div>''',
"Placed widgets show the age of their data.", "Mine")
places = phone("Places", f'''<div class="field">Search for a city</div>
{rows([("Use my location", "Asks for permission first", "")])}
<h4>Your cities</h4>{rows([("Tehran", "Iran", "7°"), ("Toronto", "Canada", "-4°"), ("Berlin", "Germany", "2°")])}''',
"Search works without any permission.", "Places")
settings = phone("Settings", rows([("Temperature", "Used unless a widget has its own", "°C"), ("Wind", "", "km/h"), ("Refresh weather", "", "60 min"),
("App theme", "", "System"), ("Battery help", "Why a widget can fall behind", ""), ("Data sources", "Weather data by Open-Meteo.com", "")]),
"Attribution is always one tap away.", "Settings", "dark")

sw = "".join(f'<li><u style="background:{h}"></u>{n}<small>{h}</small></li>' for n, h in colors)
times = "".join(f"<figure>{img(S[k])}<figcaption>{k.capitalize()}</figcaption></figure>" for k in S)
widgets = f'''<figure class="s"><div class="w">{img(SMALL["day"])}<div class="ov"><strong>7°</strong></div></div><figcaption>Small, 2x2</figcaption></figure>
<figure class="m"><div class="w">{img(S["day"])}<div class="ov"><strong>7° <q>H 7° L -3°</q></strong><em>Clear, feels 4°</em></div></div><figcaption>Medium, 4x2</figcaption></figure>
<figure class="l"><div class="w">{img(LARGE)}<div class="ov"><strong>7°</strong><em>Clear, feels 4°</em><em>H 7° L -3°, updated 12 min ago</em></div></div><figcaption>Large, 4x4: same pixel size, more sky</figcaption></figure>
<figure class="l"><div class="w n">{img(LARGE_N)}<div class="ov"><strong>21:07</strong><em>3 Dey 1405</em><em>Thu, Dec 24</em></div></div><figcaption>Large at night</figcaption></figure>'''

html = f'''<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Phase 1 wireframes</title><style>{font}
*{{box-sizing:border-box;min-width:0}}body{{margin:0;font:15px/1.45 var(--font-sans,system-ui);color:var(--foreground,#12141F)}}
h2{{font:600 26px/1.1 Pixelify,monospace;margin:36px 0 14px}}h2:first-child{{margin-top:0}}
figure{{margin:0}}figcaption{{margin-top:8px;font-size:13px;opacity:.75}}.px{{image-rendering:pixelated;display:block;width:100%}}
.times{{display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:16px}}
.phones{{display:grid;grid-template-columns:repeat(auto-fill,minmax(224px,1fr));gap:24px 16px}}
.ph{{--bg:#F4F7F5;--sf:#E6DFD0;--tx:#12141F;--q:#625B5C;--p:#0E5468;--op:#F4F7F5;background:var(--bg);color:var(--tx);height:504px;padding:18px 12px 0;border-radius:22px;overflow:hidden;position:relative;font-size:13px;border:1px solid #8296B4}}
.ph.dark{{--bg:#12141F;--sf:#1E2440;--tx:#F4F7F5;--q:#B4C4D6;--p:#6CCBC0;--op:#12141F}}
h3{{font:600 25px/1 Pixelify,monospace;margin:0 0 12px}}h4{{font-size:13px;margin:12px 0 6px;color:var(--q)}}
small{{display:block;font-size:11.5px;color:var(--q);font-weight:400}}
.chips{{display:flex;gap:6px;margin-bottom:10px}}.chips b,.tools b{{padding:5px 8px;background:var(--sf);font-weight:500;font-size:12px}}.chips .on,.thumbs .sel{{background:#F7BE2B;color:#12141F;outline:2px solid #F7BE2B}}.c{{justify-content:center;margin:8px 0 0}}
.card{{background:var(--sf);margin-bottom:8px}}.card p{{margin:0;padding:7px 8px;font-weight:600}}.two{{display:grid;grid-template-columns:1fr 1fr;gap:8px}}.two .px{{height:84px;object-fit:cover;object-position:50% 80%}}
.h{{display:flex;align-items:center}}.h .px{{width:58px}}
.tools{{display:flex;gap:5px;margin:8px 0}}.tools b{{padding:5px 6px;font-size:11.5px}}.tabs{{display:flex;justify-content:space-between;border-bottom:2px solid var(--sf);margin-bottom:8px;font-size:12px}}.tabs b{{font-weight:500;padding:4px 0}}.tabs .on{{font-weight:700;box-shadow:0 2px 0 var(--p)}}
.thumbs{{display:grid;grid-template-columns:repeat(3,1fr);gap:8px}}
.row{{display:flex;justify-content:space-between;align-items:center;min-height:44px;border-bottom:1px solid var(--sf)}}.row i{{font-style:normal;color:var(--p);font-weight:600}}
.cta{{position:absolute;left:12px;right:12px;bottom:12px;background:var(--p);color:var(--op);text-align:center;font-weight:700;padding:12px;clip-path:polygon(0 4px,4px 4px,4px 0,calc(100% - 4px) 0,calc(100% - 4px) 4px,100% 4px,100% calc(100% - 4px),calc(100% - 4px) calc(100% - 4px),calc(100% - 4px) 100%,4px 100%,4px calc(100% - 4px),0 calc(100% - 4px))}}
.field{{border:2px solid var(--q);padding:11px 10px;color:var(--q)}}
nav{{position:absolute;left:0;right:0;bottom:0;display:flex;justify-content:space-around;background:var(--sf);padding:12px 4px}}nav b{{font-weight:500;font-size:12px}}nav .on{{font-weight:700;color:var(--p)}}
.w{{position:relative;border-radius:18px;overflow:hidden;color:#12141F}}.ov{{position:absolute;left:12px;top:9px;display:flex;flex-direction:column}}.ov strong{{font:500 30px/1.05 Roboto,system-ui}}.ov q{{quotes:none;font-size:12.5px;font-weight:500;vertical-align:middle}}.ov em{{font-style:normal;font-size:12.5px;font-weight:500}}.n,.stage .w{{color:#F4F7F5}}
.stage .ov{{left:9px;top:6px}}.stage .ov strong{{font-size:24px}}.stage .ov q{{quotes:none;font-size:12.5px;font-weight:500;vertical-align:middle}}.ov em{{font-size:11px}}
.widgets{{display:flex;flex-wrap:wrap;gap:16px;align-items:flex-end}}.s{{width:160px}}.m,.l{{width:320px}}
ul{{list-style:none;margin:0;padding:0;display:grid;grid-template-columns:repeat(auto-fill,minmax(104px,1fr));gap:10px 8px;font-size:13px}}li small{{color:inherit;opacity:.7}}u{{display:block;height:34px;outline:1px solid #8296B466}}
</style></head><body>
<h2>One set of sprites, four times of day</h2><div class="times">{times}</div>
<h2>Widget sizes</h2><p>Text and numbers are samples.</p><div class="widgets">{widgets}</div>
<h2>App screens</h2><div class="phones">{gallery}{editor}{mine}{places}{settings}</div>
<h2>Palette, 32 colours</h2><ul>{sw}</ul></body></html>'''
(ROOT / "docs/wireframes.html").write_text(html)
print(len(html) // 1024, "KB")
