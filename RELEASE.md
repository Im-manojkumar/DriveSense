# Building a release

## 1. Create a signing key (once)
```
keytool -genkeypair -v -keystore drivesense-release.jks -alias drivesense -keyalg RSA -keysize 2048 -validity 10000
```
Keep the `.jks` file and its passwords somewhere safe and **out of the project folder's version control**. If you lose
the key you cannot update an installed release.

## 2. Tell Gradle about it
Create `keystore.properties` next to `settings.gradle.kts` (it is git-ignored):
```
storeFile=drivesense-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=drivesense
keyPassword=YOUR_KEY_PASSWORD
```

## 3. Build
In Android Studio: **Build -> Generate Signed App Bundle or APK**, or from a terminal in the project folder:
```
gradlew assembleRelease
```
The APK is at `app/build/outputs/apk/release/`. Without `keystore.properties` the release build is signed with the debug
key: fine for testing on your own phone, not for publishing.

## 4. Test the release build on a phone before trusting it
Release builds are minified (R8), which can remove code that is only reached by reflection. Repeat this check on the
release APK:
1. Start monitoring: the face dots appear and calibration finishes (MediaPipe).
2. Close your eyes for 2 s: a warning and a spoken alert.
3. Stop: the trip appears in history with its charts (Room).
4. Export CSV from history (file provider).
5. Settings values persist after closing the app (DataStore).
6. Press Home during a session: the floating window appears (picture-in-picture).

If something works in debug but not in release, send me the Logcat lines. Missing-class warnings from R8 during the build
usually mean an extra `-dontwarn` line in `app/proguard-rules.pro`.

## Notes
- Version: `versionName` and `versionCode` are in `app/build.gradle.kts`. Raise `versionCode` for every release you ship.
- The app is a driver-assistance prototype, not a certified safety system. Say so wherever you publish it.
- The typeface (Barlow) is under the SIL Open Font License; the licence text is in `docs/FONT_LICENSE_BARLOW.txt`.
