# TehraWidg (تهراویج)

Android home-screen widgets for weather, clock and date, with original pixel art of Tehran that follows the real time and weather. Free, no ads, no account, no tracking. English only.

Version 1.0.0. It has been tested on an Android 17 emulator and with automatic tests, but not yet on a real phone or on Samsung's One UI. What changed is in [CHANGELOG.md](CHANGELOG.md).

![The eight places](docs/screenshots/phase5-places.png)

![The widgets](docs/screenshots/phase5-widgets.png)

| Widget | Shows |
|---|---|
| Weather | temperature, city, high and low, conditions |
| Next hours | up to 12 hours with weather and chance of rain |
| Next days | up to 7 days |
| Clock, Analog clock | a clock Android runs by itself, with the Jalali and Gregorian date |
| World clock | two to four cities |
| Date | Jalali, Gregorian or both |
| Air quality | US AQI, advice in plain words, fine particles |
| Sun and moon | sunrise, sunset, daylight and moon phase, calculated on the phone |
| Tehran scene | the art itself |

Places: Azadi Tower, Milad Tower, Tabiat Bridge, Mount Damavand, Valiasr Street, the Grand Bazaar, Golestan Palace and Darband. Each has dawn, day, sunset and night, four seasons, nine kinds of weather, and something on the table for Nowruz and Yalda.

## Install

Needs Android 8 or newer. Google services are not needed.

1. Download `TehraWidg-1.0.0.apk` from the [latest release](https://github.com/mmd-ahd/tehrawidg/releases/latest) and open it. Android asks once whether your browser or file app may install apps.
2. Open TehraWidg, pick a widget in the gallery and tap "Add to home screen". Your launcher's own widget list works too.
3. To change a widget later, long-press it and choose its settings, or open "My widgets" in the app.

If dates or weather are often late, see "Widgets and battery" in the app's Settings.

## Build

Needs JDK 21 and the Android SDK with platform 37.2 and build tools 37.0.0. Put `sdk.dir=/path/to/Sdk` in `local.properties`.

```
./gradlew assembleDebug            # build
./gradlew testDebugUnitTest        # unit and UI tests, no device needed
./gradlew verifyRoborazziDebug     # compare screenshots with app/src/test/screenshots
./gradlew recordRoborazziDebug     # accept new screenshots
./gradlew lintDebug                # warnings are errors
./gradlew assembleRelease          # smaller and faster; signed if there is a key
```

The tests draw many large pictures. With three test processes the build needs about 7.5 GB of memory; lower `maxParallelForks` in `app/build.gradle.kts` on a smaller computer.

How to sign and publish a version is in [docs/RELEASING.md](docs/RELEASING.md).

After larger changes, `tools/baseline_profile.sh` records which code the app needs at start, so that Android compiles it at installation. It needs an emulator or phone; the steps are at the top of the script.

## How it is put together

```
domain/    models and rules, no Android code apart from serialization
  design/  how a widget looks: options, presets, contrast, undo, the file format
data/      Open-Meteo, Room (places, cached weather, designs), DataStore (settings), location, photos
render/    draws a scene, colour or photo for an exact size in screen pixels
widget/    Glance widgets, their receivers, and what makes them redraw
work/      background refresh, only while a widget is placed
ui/        Compose screens
di/        Hilt
```

- Screens and widgets read the Room cache, never the network. A refresh only replaces a cached answer with a newer one, so a failure leaves the last forecast on screen with its age.
- The forecast refreshes every 60 minutes and air quality every 3 hours. One request asks for ten variables, because more would count as several calls. After a rate-limit answer nothing is sent until the limit opens again, even after a restart.
- When the last measurement is over 90 minutes old, the cached hourly forecast fills in for the present hour and is marked as a forecast.
- A scene is composed at one pixel per art pixel, then enlarged by a whole number to the widget's exact size. The launcher never resizes it.
- Widget text uses plain RemoteViews layouts, because Glance's own ones turn around on a Persian or Arabic phone.
- Widgets redraw when their data changes and at the next change of light or date. One inexact alarm does that. It doesn't wake the phone, so a sleeping phone catches up when it wakes. The clock itself is a system `TextClock` and needs no updates.
- The editor preview is the real widget: it builds the same RemoteViews as the home screen and shows them in the app. `PlacedWidgetTest` compares the two pixel by pixel.
- Every placed widget owns a copy of its design, so changing one never changes another. A design is JSON in Room, and each value is brought back into range when it is read.
- Rows of text on a scene stand on a plate: over the street in low widgets, in the sky in tall ones. The sun or moon is left out where it would shine through.
- Launchers don't tell how large they show a preview, so previews have extra art around them and their text keeps the size it was drawn for.
- Text colour is checked against the pixels behind it. Below 4.5:1 the text gets lighter or darker, or gets an outline, or the photo is calmed down.
- With a large font, tables show fewer hours or days in larger text.
- The app notes when Android last let it run. After two late updates in two weeks it shows one guide about battery settings, which can be closed for good. Everything that is only for Samsung phones is in `platform/Samsung.kt`.
- After a move to a new phone, widgets that didn't come back are listed in My widgets under "From your old phone", with their designs.
- To change the weather service, write another `WeatherProvider`. Nothing else knows about Open-Meteo.

## Design files

"Export to a file" in My widgets writes a design as a small JSON file, and "Import" reads one.

```json
{ "tehrawidg": 3, "name": "Sunny", "design": { "kind": "weather", "background": { "type": "solid", "color": -2131 } } }
```

`tehrawidg` is the format version; a file from a newer version is refused with a message. Anything left out gets its default. A photo and the chosen city stay on the phone and are not in the file.

## Art

The scenes are original pixel art made for this app. Many sprites started as pictures from an image generator, which were then reduced to the palette and reworked; others are drawn by hand or by script. `art/app/` is what the app and the tools both read: palette, scene layout and sprites. `art/PROMPTS.md` logs how each image was made, `art/sites/` holds the research that keeps every scene true to its real location, `tools/` turns raw images into palette-exact sprites, and `art/touchup/` holds the scripts that finish or draw them. [Its README](art/touchup/README.md) says how to rebuild every sprite and which ones are drawn by hand. Run the tools with a Python that has Pillow, numpy and scipy.

```
tools/compose.py azadi day out.png --scale 8   # draw a scene
tools/check_art.py                             # palette, alpha and contrast checks
tools/export_app.py                            # the pictures the app's own drawing is tested against
tools/picker_previews.py                       # widget picker pictures, from the recorded screenshots
tools/export_icon.py                           # launcher icon from the tower sprite
```

## Accessibility and Samsung phones

[docs/ACCESSIBILITY.md](docs/ACCESSIBILITY.md) says what is checked and what isn't. [docs/ONE_UI_CHECKLIST.md](docs/ONE_UI_CHECKLIST.md) has the steps for testing on a Galaxy phone; nobody has done that yet.

## Privacy

The app sends the coordinates of your places to Open-Meteo, and city searches to its geocoder. Your own position is only read when you tap "Use my location", is approximate, and is rounded to about 1 km. The phone's own geocoder, if it has one, is asked for the name of that rounded position.

The app keeps its own copy of a background photo, shrunk to at most 640 pixels. It is not in exported designs or in cloud backups.

## Credits

- Weather, air quality and city search: [Open-Meteo](https://open-meteo.com/), CC BY 4.0, free for non-commercial use, with data from [national weather services](https://open-meteo.com/en/licence).
- Air quality contains modified Copernicus Atmosphere Monitoring Service information. City names come from [GeoNames](https://www.geonames.org/), CC BY 4.0.
- Mountain outlines are measured from elevation data: produced using Copernicus WorldDEM-90 © DLR e.V. 2010-2014 and © Airbus Defence and Space GmbH 2014-2018 provided under COPERNICUS by the European Union and ESA; all rights reserved. Building and road positions were checked on [OpenStreetMap](https://www.openstreetmap.org/copyright).
- Font: [Jersey 10](https://fonts.google.com/specimen/Jersey+10), SIL Open Font License 1.1.
- Libraries: AndroidX, Compose, Glance, Room, WorkManager, Hilt, Kotlin, OkHttp and others. The app lists them with their licenses under Settings, Licenses.

## License

- Code: [Apache License 2.0](LICENSE).
- Art, which means everything in `art/`, the pictures made from it in `app/src/main/res/`, and the screenshots: [Creative Commons Attribution 4.0](art/LICENSE). Credit it as "TehraWidg" with a link to this repository. This applies as far as there are rights in pictures that began in an image generator.
- The font has its own license, in `app/src/main/assets/licenses/`.
