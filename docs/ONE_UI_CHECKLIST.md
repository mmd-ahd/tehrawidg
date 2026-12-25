# One UI checklist

An emulator is not One UI. Until someone runs this list on a real Galaxy device, or on
[Samsung Remote Test Lab](https://developer.samsung.com/remote-test-lab), One UI counts as **not tested**.

Install the release APK, open the app once, then go through the steps for each phone. Write `ok`, `fails: …` or
`not tested` in the results. Remote Test Lab sessions are too short for the 24-hour step; that one needs a phone you own.

## Steps

**A. Every kind of widget** (weather, hourly, daily, clock, analog clock, world clock, date, air, sun and moon, scene)

1. Add it from Samsung's widget list. Name, description and preview are right.
2. The placed widget looks like its preview: same lines, same picture, nothing cut off.
3. Resize it to the smallest and the largest place. Pixels stay sharp, the landmark and the text stay whole.
4. Open its settings from Samsung's menu, change the design, save. Only this widget changes.
5. Add a second one with another design. Both keep their own look.
6. Stack it with another widget and swipe through the stack.
7. Remove one. The other stays as it is.
8. Tap it. It does what the design says.

**B. The phone**

1. Switch between light and dark. Colours, icons and the outline of the text follow.
2. Home screen grids 4x5, 4x6, 5x5 and 5x6, with widget labels on and off.
3. Screen zoom and font size at the smallest and the largest step.
4. Turn the phone (with home screen rotation on). On a foldable, fold and unfold, and check the cover screen.
5. Change the wallpaper colours. Material You designs follow.
6. Themed icons on: the icon has one colour.
7. Restart. All widgets come back by themselves, and the clocks are right.
8. Install the same version over itself. All widgets keep their designs.
9. Change the phone's time zone. Tehran's time stays right, the phone's own clock changes.
10. Flight mode: the widgets keep the last weather and say how old it is.

**C. Battery**

1. Leave the phone for 24 hours without opening the app. Note the oldest age a weather widget shows, and that clocks are right.
2. Put the app in "Deep sleeping apps". The clocks stay right, the weather says how old it is.
3. Settings in the app: the battery button opens "Never sleeping apps". Add the app, repeat step 1.
4. TalkBack: swipe over each widget. It is read as whole sentences.

## Results

| Device | One UI | Android | A1 | A2 | A3 | A4 | A5 | A6 | A7 | A8 | B1 | B2 | B3 | B4 | B5 | B6 | B7 | B8 | B9 | B10 | C1 | C2 | C3 | C4 | Notes |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Galaxy S | 5 | 13 | not tested | | | | | | | | | | | | | | | | | | | | | | |
| Galaxy A | 6 | 14 | not tested | | | | | | | | | | | | | | | | | | | | | | |
| Galaxy S | 7 | 15 | not tested | | | | | | | | | | | | | | | | | | | | | | |
| Galaxy S | latest | | not tested | | | | | | | | | | | | | | | | | | | | | | |
| Galaxy Z Fold | latest | | not tested | | | | | | | | | | | | | | | | | | | | | | |
| Galaxy Tab | latest | | not tested | | | | | | | | | | | | | | | | | | | | | | |
