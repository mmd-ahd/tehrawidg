# TehraWidg (تهراویج)

Android home-screen widgets for weather, clock and date, with original pixel art of Tehran that follows the real time and weather. Free, no ads, no account, no tracking. English only.

Status: Phase 3 of 7. Two widgets work: current weather and a digital clock, both over Azadi Tower at dawn, day, sunset or night. The Places screen is backed by live weather. It has run on an Android 17 emulator, not on a real phone or on One UI. The plan is in [docs/PLAN.md](docs/PLAN.md).

![Both widgets at dawn, noon, sunset and night on an emulator](docs/screenshots/phase3.png)

## Build

Needs JDK 21 and the Android SDK with platform 37.2 and build tools 37.0.0. Put `sdk.dir=/path/to/Sdk` in `local.properties`.

```
./gradlew assembleDebug            # build
./gradlew testDebugUnitTest        # unit and UI tests, no device needed
./gradlew verifyRoborazziDebug     # compare screenshots with app/src/test/screenshots
./gradlew recordRoborazziDebug     # accept new screenshots
./gradlew lintDebug                # warnings are errors
```

## How it is put together

```
domain/    models and rules, no Android code apart from serialization
data/      Open-Meteo, Room (places, cached weather), DataStore (settings), location
render/    draws a scene for an exact size in screen pixels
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
- To change the weather service, write another `WeatherProvider`. Nothing else knows about Open-Meteo.

## Art

The scenes are original pixel art. `art/app/` is what the app and the tools both read: palette, scene layout and sprites. `art/PROMPTS.md` logs how each image was made, `art/sites/` holds the research that keeps every scene true to its real location, and `tools/` turns raw images into palette-exact sprites. Run the tools with a Python that has Pillow, numpy and scipy.

```
tools/compose.py azadi day out.png --scale 8   # draw a scene
tools/check_art.py                             # palette, alpha and contrast checks
tools/export_app.py                            # picker previews, and the pictures the app's own drawing is tested against
tools/export_icon.py                           # launcher icon from the tower sprite
```

## Privacy

The app sends the coordinates of your places to Open-Meteo, and city searches to its geocoder. Your own position is only read when you tap "Use my location", is approximate, and is rounded to about 1 km. The phone's own geocoder, if it has one, is asked for the name of that rounded position.

## Credits

- Weather, air quality and city search: [Open-Meteo](https://open-meteo.com/), CC BY 4.0, free for non-commercial use. Air quality comes from the Copernicus Atmosphere Monitoring Service. City names come from GeoNames.
- Font: [Pixelify Sans](https://fonts.google.com/specimen/Pixelify+Sans), SIL Open Font License 1.1.
