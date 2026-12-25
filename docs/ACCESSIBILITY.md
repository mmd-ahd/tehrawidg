# Accessibility

The goal is WCAG 2.1 AA. This page says what is checked, how, and what is not tested yet.

## Checked by tests on every change

| What | Rule | Where |
|---|---|---|
| Every control has a name for TalkBack | 4.1.2 | `AccessibilityTest`, all screens and editor tabs |
| Touch targets are 48 dp, and none reaches into its neighbour | stricter than 2.5.5 | same |
| Text contrast 4.5:1, large text and icons 3:1, measured from the drawn pixels | 1.4.3, 1.4.11 | same |
| All of that in light and dark, at 100% and 200% font size | 1.4.4 | same |
| Widget text contrast 4.5:1 over every scene, light and weather | 1.4.3 | `BackdropTest`, `tools/check_art.py` |
| Widget text is never cut, up to 200% font size, in every size and preset | 1.4.4 | `WidgetRoomTest`, `HomeGridTest` |

`AccessibilityTest` also plants a fault of each kind and expects to find it. Google's Accessibility Test Framework is not used: under Robolectric it skips Compose content and passes whatever it is given.

## How widgets behave

- A widget is one stop for TalkBack and is read as one sentence, such as "Tehran. 9°. Clear, feels 6°. High 11°, low 3°. Updated 11:48 AM". The forecast widgets read every hour or day they know, also those there is no room to show.
- Clock widgets have no sentence of their own, so TalkBack reads the running clock. World clock says "3 h 30 min behind" for "−3:30".
- With a large font, tables show fewer hours or days in larger text. The large value gives way before the lines beside it do.
- Text shrinks before it is cut, but never below 7 dp. That happens only in the smallest places.
- No meaning depends on colour alone. The air quality bar has a mark, a number and words.
- Pictures move only in the app. They stop with the pause button and when animations are turned off on the phone.

## Not tested

- TalkBack by ear. The texts it gets were read from an emulator's accessibility tree.
- Switch Access, Voice Access and a hardware keyboard.
- Any Samsung phone, including Samsung's own large-font and high-contrast settings.
