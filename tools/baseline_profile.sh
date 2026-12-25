#!/bin/bash
# Records app/src/main/baseline-prof.txt: the code that starting the app, scrolling and drawing widgets need, so Android
# compiles it at installation instead of on first use. Run it with a device or emulator attached, Android 13 or later,
# after larger changes to the app. It replaces the installed app but keeps its data when the signing key is the same.
#   ./gradlew :app:assembleRelease -Pprofile, sign the APK, then: tools/baseline_profile.sh SIGNED_APK
set -euo pipefail
apk=$1
app=app.tehrawidg
out="$(dirname "$0")/../app/src/main/baseline-prof.txt"

wait_for() { sleep "$1"; }
swipe() { adb shell input swipe 500 1700 500 500 250; wait_for 1; }
to_top() { for _ in 1 2 3; do adb shell input swipe 500 700 500 1900 150; done; wait_for 1; }
# The middle of the first element whose text or description is $1.
tap() {
    adb shell uiautomator dump /data/local/tmp/ui.xml > /dev/null
    local at
    at=$(adb shell cat /data/local/tmp/ui.xml | python3 -c '
import re, sys
for node in re.findall(r"<node [^>]*>", sys.stdin.read()):
    if re.search(r"(text|content-desc)=\"" + re.escape(sys.argv[1]) + "\"", node):
        a, b, c, d = map(int, re.search(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node).groups())
        print((a + c) // 2, (b + d) // 2)
        break' "$1")
    [ -n "$at" ] || { echo "No \"$1\" on screen" >&2; return 1; }
    # shellcheck disable=SC2086
    adb shell input tap $at
    wait_for 2
}

adb install -r "$apk" > /dev/null
adb shell cmd package compile --reset "$app" > /dev/null
for _ in 1 2 3; do
    adb shell am force-stop "$app"
    adb shell am start -W -n "$app/.MainActivity" > /dev/null
    wait_for 3
done
swipe; swipe
for screen in Mine Places Settings Gallery; do tap "$screen"; swipe; done
to_top
tap Azadi
for tab in Color Text Layout; do tap "$tab"; swipe; done
adb shell input keyevent BACK
wait_for 1
adb shell input keyevent HOME
wait_for 2

# Asks the running app to write down what it used, then reads it as text.
adb shell am broadcast -a androidx.profileinstaller.action.SAVE_PROFILE "$app/androidx.profileinstaller.ProfileInstallReceiver" > /dev/null
wait_for 3
adb shell cmd package dump-profiles --dump-classes-and-methods "$app" > /dev/null
adb shell cat "/data/misc/profman/$app-primary.prof.txt" | tr -d '\r' |
    # Libraries bring their own profiles. Generated names of lambdas change with every build. What follows a plus sign
    # is which classes were seen at a call, which the build doesn't need.
    sed 's/+.*//' | grep 'Lapp/tehrawidg/' | grep -v 'ExternalSyntheticLambda' | sort -u > "$out"
wc -l "$out"
