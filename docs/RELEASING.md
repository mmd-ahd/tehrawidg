# Making a release

## The key

Android installs an update only if it is signed with the same key as the version on the phone. If the key is lost, everyone has to remove the app and loses their widgets. Keep a copy of the key file and its password somewhere else than on the computer that builds the app. Neither belongs in the repository.

`keystore.properties` in the project folder tells the build where the key is. Git ignores it. Without it the release APK is built unsigned.

```
storeFile=/path/to/release.p12
storePassword=…
keyAlias=tehrawidg
```

Certificate SHA-256 of the official releases:

```
6e743b88692376fa02636272b354ff6fb9a43269e4d8febe225f6cf025a798c9
```

`apksigner verify --print-certs TehraWidg-1.0.0.apk` shows it.

## Steps

1. Look for newer stable libraries and compare [Open-Meteo's terms](https://open-meteo.com/en/terms) with how the app uses the service. If a library is added or removed, update the lists on the Licenses screen.
2. Raise `versionCode` by one and set `versionName` in `app/build.gradle.kts`. Add the changes to `CHANGELOG.md`.
3. After larger changes, record a new baseline profile with `tools/baseline_profile.sh`.
4. `./gradlew testDebugUnitTest verifyRoborazziDebug lintDebug assembleRelease`
5. Install the APK over the last release on a phone with widgets. All of them have to keep their looks, also after a restart. R8 changes the code of the release, so a debug build doesn't replace this step.
6. Go through [ONE_UI_CHECKLIST.md](ONE_UI_CHECKLIST.md) on a Galaxy phone.
7. Tag the commit `v1.0.0`, and attach `app/build/outputs/apk/release/app-release.apk` to the GitHub release as `TehraWidg-1.0.0.apk`, with its SHA-256 checksum.
