# TehraWidg (تهراویج): Phase 1 plan

Checked 2026-12-24. App name: **TehraWidg**. The Persian name is for the project page; the app itself stays English. Package: `app.tehrawidg`. It can't change after the first release. The app is published on GitHub only, as signed APKs. The Azadi day scene is approved as the style reference.

## 1. Decisions

| Topic | Decision | Why |
|---|---|---|
| Widget UI | Glance 1.2.0 for structure, actions and state. Art and clocks go through `AndroidRemoteViews`. | Glance scales bitmaps to fit, which can blur or stretch pixels by a pixel or two. An `ImageView` with `scaleType="center"` never scales. |
| Size mode | `SizeMode.Exact` | Recommended by the current Glance docs. One bitmap per real size, not one per bucket. |
| Scene bitmaps | Composed in code at 1x, then enlarged by a whole number to the widget's pixel size | Launchers smooth small bitmaps when they enlarge them. |
| Pixel size | One art scale per widget, chosen from the width of the 160 px scene. Small shows an 80x80 layout with its own smaller landmark, medium the full scene, large the full scene with more sky. | Pixels stay the same size across widgets placed side by side, and large gets a calm sky for text. |
| Storage | Room for designs, placements and cached weather. DataStore for app settings. | One source of truth per placed widget. Glance's own state store is not used for settings. |
| DI | Hilt 2.61 | Workers, receivers and view models share repositories. |
| Location | `LocationManager` only | Works without Google Play Services. |
| Jalali | Own integer algorithm, tested against ICU | No dependency, works on API 26. |
| Modules | One `:app` module with strict packages | One developer, one product. Split later only if builds get slow. |

### Versions (latest stable on 2026-12-24)

AGP 9.5.3, Gradle 9.9.4, Kotlin 2.5.0, KSP 2.3.16, Compose BOM 2026.12.00, Glance 1.2.0, Room 2.8.5, DataStore 1.3.0,
WorkManager 2.12.0, Navigation 3 1.2.2, Lifecycle 2.11.1, Activity 1.13.1, Hilt 2.61, OkHttp 5.5.1,
kotlinx.serialization 1.13.0, Coroutines 1.11.0, Roborazzi 1.83.0, Robolectric 4.18.1.
They build together, checked in Phases 2 and 3 (androidx.exifinterface 1.4.2 joined in Phase 4, to turn photos the right way up). Room 3.0.3 is also stable; 2.8.5 is the lower-risk choice.

## 2. Architecture

```
ui/        gallery, editor, mywidgets, locations, settings   Compose + ViewModel
widget/    receivers, Glance widgets, RemoteViews parts, update scheduler
render/    SceneComposer, PixelScaler, PixelText, Contrast    pure Kotlin + Bitmap
domain/    models, use cases, JalaliDate, SunMoon, SceneSelector
data/      weather (WeatherProvider -> OpenMeteo), location, Room, DataStore, JSON
platform/  samsung/ (battery link), battery, tz check
```

- `ui` and `widget` depend on `domain`; `data` implements interfaces declared in `domain`. `render` never touches the network or database.
- The editor preview calls the same `buildRemoteViews(design, snapshot, size)` as the launcher, then inflates the result with `RemoteViews.apply()`. The preview matches because it is the same view tree, system fonts included.
- `WidgetSnapshot` holds everything a widget needs: weather, place, time, time zone. Screenshot tests feed it fixed values.

### Update flow

```
WorkManager (60 min, network needed) --+
App opens / widget tapped / resized ---+-> RefreshWeather -> Room cache -> UpdateWidgets(ids)
Boot, app update, time or zone change -+                                        |
Midnight, dawn, sunrise, sunset (inexact alarm) ------------------------------->+-> full updateAppWidget
TextClock / AnalogClock -> run by the launcher, no app process needed
```

A failed refresh keeps the last forecast and marks its age. An update never clears a widget that has cached data.

## 3. Data models

```kotlin
@Entity data class Design(          // saved in "My widgets", or attached to a placement
    @PrimaryKey val id: String, val name: String, val kind: WidgetKind,
    val config: WidgetConfig,       // JSON column, versioned
    val saved: Boolean, val updatedAt: Long)

@Entity data class Placement(       // one row per placed widget
    @PrimaryKey val appWidgetId: Int, val kind: WidgetKind,
    val designId: String,           // always its own copy, so two widgets never share settings
    val placeId: String?, val lastUpdate: Long)

@Entity data class Place(@PrimaryKey val id: String, val name: String, val country: String,
    val lat: Double, val lon: Double, val zone: String, val isCurrentLocation: Boolean, val order: Int)

@Entity data class WeatherCache(@PrimaryKey val placeId: String, val fetchedAt: Long,
    val forecast: Forecast, val airFetchedAt: Long?, val air: AirQuality?)

@Serializable data class WidgetConfig(
    val schema: Int = 1,
    val scene: SceneChoice,         // Fixed(landmark) | Rotate(hours) | MatchWeather
    val background: Background,     // Scene | Solid | Gradient | Transparent | Photo(file, pixelSize)
    val colors: ColorChoice,        // Preset(id) | Custom(text, accent, surface) | MaterialYou
    val type: TypeChoice,           // face, size, weight; live clocks accept system faces only
    val layout: List<ElementSlot>,  // element, visible; list order is display order
    val align: Align, val paddingDp: Int,
    val shape: Shape,               // radius (System | Dp), border, shadow, opacity
    val icons: IconStyle,           // Pixel | Outline | Filled
    val units: UnitChoice,          // FollowApp | Custom(temp, wind)
    val clock: ClockConfig?, val cities: List<String>, val tap: TapAction)
```

- Import rejects unknown schema versions, clamps numbers and ignores app package names that are not installed. A photo is never put in the JSON; the import says so.
- Restore: `onRestored` maps old widget IDs to new ones in one Room transaction.

## 4. Art system

- **Every scene is a real view from a real spot.** `art/sites/README.md` sets the rule: a site brief with map data, a computed mountain skyline, photos, light and traffic direction comes before any image.

- `art/app/palette.json` holds the 32 colours. Time of day, season and theme are lookup tables from palette index to palette index, applied per layer, so every variant stays inside the palette.
- The design frame is 160x80. Background layers are at least 256 px wide and continue past the frame, so a wide or unfolded widget shows more scene and never a stretched one.
- Scale = the largest whole number where the frame fits. Leftover height becomes sky first, then ground. Leftover width shows the bleed.
- Memory: one composed bitmap per orientation, RGB_565 when opaque. A 1080x1080 px scene is 2.3 MB. The Android 17 ceiling on a 1080x2340 screen is 15.2 MB; our own limit is 40% of it.
- Rounded corners come from the system radius on Android 12+. Below that, corners are cut into the bitmap. Text and landmarks stay inside the corner's safe inset.
- Contrast: `Contrast` samples the pixels behind each text block. Below 4.5:1 it tries light or dark text, then a 1 px outline, then a scrim.

### Azadi results so far

`tools/check_art.py` passes: every sprite uses only palette colours with alpha fully on or off, and the 8x image has uniform pixels.

| Time | Best text colour | Worst contrast in the text area | Needs help |
|---|---|---|---|
| Day | ink | 6.8 | no |
| Dawn | ink | 6.1 (wide), 10.3 (square) | no |
| Sunset | snow | 6.8 | no |
| Night | snow | 14.1 | no |

The view is from the ring road about 300 m east of the tower, looking west, because the big arch faces east and west. The Alborz is to the north, so no mountains appear in this scene. Behind the tower are the white-domed mosque, low roofs, trees and apartments; in front are the lawns, stone walk, pools and ring road. Sources and bearings are in `art/sites/azadi.md`.

Dawn, sunset and night are palette swaps with their own sky, lights and sun or moon. The text area stays free of cloud streaks, stars and the moon, so no outline or scrim is needed. The moon shows the right phase, and only when it is up.

- Landmarks need two drawings, one for 160x80 and one for 80x80. Cropping the wide scene left only 13 rows of sky for text on a small widget; the smaller landmark leaves 24.
- The taxi was generated, but at 28 px its windows and wheels collapsed. I redrew them by hand over the generated outline (`art/touchup/taxi.py`). Expect the same for cats, pigeons and tea glasses.
- `agy` saves JPEG, so `tools/pixelize.py` removes the key colour with a tolerance. Prompts that ask for "very large pixels" and named flat colours worked far better than detailed ones.

### Learned in Phase 3

- Glance's own layouts follow the launcher's language, so a Persian phone mirrored the widgets and moved the text onto the tower. Widget text now uses plain left-to-right RemoteViews. Glance keeps the frame, updates and taps.
- Launchers reuse the views of the last update, so a group that adds views must clear itself first. The screenshot test applies every widget twice for this reason.
- The picker doesn't say how large it draws a preview, so previews may resize the scene. Placed widgets never do.
- Android's alarm window means the light can change up to 10 minutes late, or later while the phone sleeps.

### Learned in Phase 4

- Glance adds its own data address to a start-activity intent, so an implicit intent such as "show alarms" matches nothing. Every tap opens a named app component.
- R8 removes the constructor of Glance `ActionCallback` classes. The debug build hides this, so tap actions must be checked in the release build. `proguard-rules.pro` keeps them.
- Opaque bitmaps are RGB_565, and its rounding costs a little contrast. Contrast is judged on the rounded colours.
- A widget can't read the wallpaper behind it, so see-through text gets an outline and its contrast can't be promised.

Choices made in Phase 4:

- The age of the weather and the time of a clock can be moved but not hidden. The brief asks for both "always show data age" and "show or hide"; reliability wins.
- Over a scene, text stays in the open sky at the top. Alignment and position apply to the other backgrounds.
- The live clock can't use the pixel font. Everything else on the widget can.
- Wallpaper colours need Android 12. Before Android 12 the launcher opens the editor when a widget is added.

### Learned in Phase 5

- Headings and tables need several plans for narrow widgets: a smaller value, lines below instead of beside, fewer columns. `WidgetRoomTest` tries every design, size and font size and lists all lines that are cut or too small.
- Persian and Arabic digits come from another font with much taller lines. `fallbackLineSpacing="false"` keeps a live clock from pushing the next line out of the widget.
- The launcher's "add widget" dialog gives a preview more room than it was drawn for, which moved text off its plate.
- Date lines on a clock face sit outside the hour hand's reach. The minute hand still crosses each for a few minutes an hour.
- Glance remembers which home screen widgets belong to which class by the class name. R8 renamed the widget classes in every build and merged two of them, so after an app update World clocks turned into analog clocks. `proguard-rules.pro` keeps the names. Test every release as an update over the last one, not only as a fresh install.
- A drawing script must not read its own output. `damavand.py` did, and changed the colours on each run.

Choices made in Phase 5:

- The image service stopped working from this location on 24 December 2026. The rest of the art was drawn by hand in code from the site briefs (`art/touchup/README.md` lists it). It can be replaced when the service is back.
- Milad, Tabiat and Darband look north, where the sun and moon never stand, so those scenes have neither.
- Damavand's heights are drawn 1.5 times as tall as they are wide, as a long lens seems to show them.
- The bazaar and Golestan Palace are drawn as they stood before the damage of March 2026.
- Very wide widgets continue the scenery as a mirror image.

### Learned in Phase 6

- Google's accessibility checker skips Compose content under Robolectric and passes everything. The checks are our own now (`AccessibilityProblems.kt`), and a test plants faults to prove they are found. See `docs/ACCESSIBILITY.md`.
- Compose already enlarges small touch targets to 48 dp. The real fault to look for is two targets that reach into each other.
- An app with active widgets is only spared Android's *restricted* bucket. In the *rare* bucket jobs get 10 minutes a day and no network, so late updates have to be expected and explained.
- Under the Android 17 picture limit the largest widget uses 47 to 61% on every grid in `HomeGridTest`. The grids are calculated, not measured on Galaxy phones.
- With a large font, tables show fewer hours or days in larger text.
- A picture drawn for light mode stays light when the phone turns dark, unless both versions are sent. Text drawn as a picture now brings a day and a night version, and the launcher switches between them.
- Every test activity that stays open keeps its pictures. The widget tests grew to 5 GB per process that way and took the whole desktop session down with them. They close old activities now, and builds run in a memory-limited group.
- When the screen of the emulator was switched to tablet size, the Pixel launcher changed its grid and deleted the widgets that no longer fitted. The app can't prevent that, and a deleted widget's design is gone unless it was saved.
- Measured on the Android 17 emulator, which draws in software, so only good for comparison: cold start 0.3 s, with or without the baseline profile (302 and 295 ms, 12 starts each); 63 MB in use; the moving scene takes about 10% of one processor core and stops in the background.

Choices made in Phase 6:

- Wind units, the light or dark theme, "Place again" after a phone change and the moving scene in the app were in the brief and still missing. They are in now.
- The guide about late updates shows once, after two updates in two weeks came more than 13 hours late while the phone was in use. Closing it closes it for good.
- Only places shown on a widget are refreshed in the background, and a widget is only redrawn when it would look different.
- `tools/baseline_profile.sh` records what the app needs at start, so Android compiles it at installation. The project has no benchmark module, because that would add a second app to build.
- One UI itself is not tested. `docs/ONE_UI_CHECKLIST.md` has the steps and an empty results table.

### Learned in Phase 7

- `PlacedWidgetTest` runs the app as it is on a phone: the launcher's request, the database, the real widget. The editor and the placed widget are the same, pixel for pixel, for all ten widgets at four sizes. For the analog clock only the text is compared, because its hands move.
- On the Android 17 emulator the signed release kept its widgets after a restart in flight mode, after a change of time zone, and when it was installed over itself. The clock went on while the app's process was dead. The same build also kept every widget when it was installed over the Phase 6 version.
- R8 keeps 1 to 2% of the code from being shrunk or optimized, all of it asked for by libraries and the build tools.
- Libraries under the Apache License have to come with its text. The Licenses screen has it, together with those of Protocol Buffers, the Public Suffix List and the font.
- Read on 2026-12-25: Open-Meteo still names apps without ads or subscriptions as non-commercial, and limits calls "by IP addresses and application". Its licence page lists GeoNames and Copernicus as sources, and the app names both.
- All libraries are the newest stable versions on 2026-12-25, except the screenshot tool Roborazzi (1.83.0, newest 1.84.0), which is only used in tests.

Still not tested: any real phone, One UI, Android 8 to 16 as a running system (the tests draw every widget as on Android 8), and moving to a new phone.

## 5. Design tokens

Named after the palette. Light theme is a clear Tehran morning, dark theme the city at night.

| Token | Light | Dark | Contrast light / dark |
|---|---|---|---|
| background | snow `#F4F7F5` | ink `#12141F` | |
| surface | marble_lit `#E6DFD0` | night `#1E2440` | |
| text | ink `#12141F` | snow `#F4F7F5` | 17.0 / 17.0 on background |
| text, quiet | marble_dim `#625B5C` | mist `#B4C4D6` | 6.1 / 10.3 on background; 5.0 / 8.6 on surface |
| primary | tile_deep `#0E5468` | tile_pale `#6CCBC0` | 7.8 / 9.6 on background |
| selected | taxi `#F7BE2B` with ink text | same | 10.8 |
| destructive | anar `#A3223B` with snow text | same | 6.8 |

- Type: Jersey 10 (SIL OFL; it replaced Pixelify Sans in Phase 4, whose 5 looks like an S and whose 7 looks like a 1) for screen titles and large numbers only; the system font for everything else. Titles 40 sp, section 20 sp, body 16 sp, label 14 sp.
- Space: 4, 8, 12, 16, 24, 32 dp. Touch targets 48 dp or more.
- Shape: stepped pixel corners (2 dp steps) on scene cards and the primary button; everything else is square or a plain 12 dp radius.
- Motion: scene layers drift in the app only and stop when animations are turned off.

## 6. Conflicts in the brief, with a recommendation

1. **160x80 canvas and "extend to fill".** A strict 160 px layer has nothing to show on wider widgets. *Recommend:* keep 160x80 as the design frame and draw background layers 256 px wide.
2. **30-60 minute refresh and Open-Meteo's 10,000 calls a day.** The terms apply limits "by IP addresses and application". If that means the whole app, hourly forecasts (24 calls a day) plus air quality every 3 hours (8) allow about 310 active devices; 30-minute forecasts allow about 180. *Recommend:* 60 minutes by default, air quality every 3 hours, one call per place however many widgets use it, and ask Open-Meteo before release. `WeatherProvider` keeps a switch possible.
3. **"Restore after Smart Switch".** The app can restore its data and remap IDs, but only the launcher can put widgets back. *Recommend:* promise that designs survive, and show a "Place again" action when a widget did not come back.
4. **"Preview matches at every size" and Samsung's launcher.** One UI may scale or inset widgets in ways an app can't read. *Recommend:* match the size the launcher reports, and verify on real devices.
5. **"Follow dark mode" and scene bitmaps.** A bitmap doesn't change when the theme does unless the app runs. *Recommend:* scenes follow the time of day, not the theme. Text, scrims and solid backgrounds use the day/night `RemoteViews` calls on Android 12+ and night resources below.
6. **Live world clocks below Android 12.** `AnalogClock` can't take a time zone there. *Recommend:* world clocks are digital below Android 12.

## 7. Risks

| Risk | Effect | Response |
|---|---|---|
| Open-Meteo limit is per app | Weather stops for everyone on a busy day | Conflict 2; back off on HTTP 429; keep showing cache with its age |
| Old time zone data | Iran ended daylight saving in 2022. Phones that never got that update show Tehran one hour wrong in summer | Compare the system rule for a summer date with +03:30 and explain it in Settings. Never correct it silently |
| Deep sleep on Galaxy | Weather, scene and Jalali date go stale; clocks stay right | Show data age; one dismissible guide; Samsung's documented "never sleeping apps" link |
| AQI is a model estimate | It can differ from Tehran's own stations | Label it "Model estimate" and name the source |
| Generated art too detailed | Muddy sprites at 1x | Chunky prompts, limited colours per sprite, pixel touch-ups |
| Disk: 26 GB free, 98% full | SDK, Gradle cache and emulator images can fill it | Measure before each install; one emulator image |
| Emulator is not One UI | Launcher quirks missed | Device checklist; results marked "not tested" until you run it |

## 8. Samsung surfaces (report only)

- **Flip cover screen.** Samsung documents third-party widgets for the Flip5: `widgetCategory="keyguard"` plus a `com.samsung.android.appwidget.provider` metadata file with `display="sub_screen"`. I found no developer page that extends this to the Flip6, 7 or 8, and press reports on the Flip7 disagree. *Recommend:* leave out of version 1; it is a small, separate receiver if you can test on a device.
- **Lock screen and Always On Display.** I found no Samsung developer document that opens either to third-party widgets on any One UI version. Claims about One UI 8 and 8.5 come from forums and rumour. *Recommend:* build nothing.
- **Battery link.** Documented: action `com.samsung.android.sm.ACTION_OPEN_CHECKABLE_LISTACTIVITY`, package `com.samsung.android.lool`, `activity_type` 2. Samsung states 3 days for sleep and 16 for deep sleep, "subject to change".

## 9. Development tools

Installed for this user only, on 2026-12-24, without system packages. `source ~/envs/android/env.sh` sets the paths.

| Tool | Where |
|---|---|
| Amazon Corretto JDK 21.0.13 | `~/opt/jdk-21` |
| SDK: command-line tools 24.0, platform-tools 37.0.3, platforms 37.0 and 37.2, build tools 37.0.0, emulator 37.3.10 | `~/Android/Sdk` |
| Android 17 image (Google APIs, x86_64) and the `tehra37` virtual phone | `~/Android/Sdk`, `~/.android/avd` |

One UI stays "not tested" until a Galaxy device or Remote Test Lab run.

## 10. Open questions

1. Which Galaxy devices can you test on?
2. May I write a draft email to Open-Meteo asking how the limit applies to an app?

Decided on 2026-12-25: Apache License 2.0 for the code, CC BY 4.0 for the art.

## 11. Sources

- [Android 17 changes, widget memory limit](https://developer.android.com/about/versions/17/behavior-changes-17)
- [Glance releases](https://developer.android.com/jetpack/androidx/releases/glance), [generated previews](https://developer.android.com/develop/ui/compose/glance/generated-previews), [widget sizing](https://developer.android.com/design/ui/mobile/guides/widgets/sizing)
- `TextClock` and `AnalogClock` source, AOSP main: `setTimeZone` and the format setters work remotely on `TextClock`; dial, hands and time zone on `AnalogClock`
- [Play target API rules](https://developer.android.com/google/play/requirements/target-sdk): API 36 or higher since 31 August 2026, so 37 passes
- [Open-Meteo terms](https://open-meteo.com/en/terms) and [pricing](https://open-meteo.com/en/pricing): more than 10 variables or 2 weeks counts as more than one call
- [Samsung app management](https://developer.samsung.com/mobile/app-management.html), [Flex Window](https://developer.samsung.com/galaxy-z/flex_window.html), [Flex Window code lab](https://developer.samsung.com/codelab/galaxy-z/widget-flex-window.html)
