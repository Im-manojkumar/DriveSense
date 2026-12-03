# DriveSense AI

On-device AI driver monitoring prototype (Kotlin, Jetpack Compose, CameraX, MediaPipe Face Landmarker).
**Driver-assistance prototype, not a certified automotive safety system.** It cannot guarantee accident prevention.
Camera position, lighting, sunglasses and device quality affect accuracy.

## Architecture

```
Front camera -> CameraX ImageAnalysis (KEEP_ONLY_LATEST, background executor)
  -> FaceLandmarkDetector (MediaPipe)        ai/
  -> EyeTrackingAnalyzer (EAR), YawningDetector (MAR), HeadPoseAnalyzer
  -> DrowsinessDetector / temporal windows
  -> DriverRiskAnalyzer (weighted rule-based score 0-100, prototype indicator)
  -> AlertController -> AudioAlertManager (TextToSpeech, cooldown)   alerts/
  -> Trip event logging -> Room                                      data/
UI (Compose, MVVM, StateFlow) only observes immutable state; it never runs AI code.
```

Package layout (`com.drivesense.ai`): `data/{database,repository,preferences}`, `domain/{model,usecase}`,
`camera/`, `ai/`, `alerts/`, `ui/{splash,onboarding,dashboard,monitoring,alerts,history,settings,theme,components}`,
`navigation/`, `utils/`. Folders are created in the phase that fills them.

## Phases

| Phase | Scope | Status |
|---|---|---|
| 1 | Gradle, theme, navigation, splash, onboarding, dashboard, camera permission | Done (not compiled yet, see below) |
| 2 | CameraX preview + live analysis, battery/thermal warnings | Done (not compiled/tested yet) |
| 3 | MediaPipe landmarks, EAR, MAR, head pose | Done (not compiled/tested yet) |
| 4 | Temporal analysis, state classification, risk score | Done (not compiled/tested yet) |
| 5 | TextToSpeech alerts, cooldown, event recording | Done (not compiled/tested yet) |
| 6 | Room, trip summary, history | Done (not compiled/tested yet) |
| 7 | Device testing and optimisation | In progress on a physical phone (see docs/PROJECT_REPORT.md test table) |
| 8 | Full Settings screen | Done (not compiled/tested yet) |

## Run (Phase 1)

1. Android Studio Ladybug (2024.2) or newer, JDK 17+. Open the `DriveSenseAI` folder and let Gradle sync.
2. Run on a physical phone (Android 8.0+). An emulator works for Phase 1 UI only.
3. If Studio asks, let it create the Gradle wrapper (`gradle/wrapper/gradle-wrapper.properties` pins Gradle 8.9).

## Phase 1 test checklist

- Fresh install: splash (ring animation, tagline) then 5 onboarding pages.
- Last page, "Allow camera and continue": system prompt appears; both Allow and Deny land on the dashboard.
- Dashboard status shows "Granted" or "Required" correctly; relaunch skips onboarding.
- Start monitoring: with permission goes to the stub; without, prompts; after a permanent denial, offers "Open settings".
- Return from system settings: status updates on resume.

## Known limitations (Phase 1)

- Not compiled in the authoring environment (no Android SDK / blocked Maven). Dependency versions in
  `gradle/libs.versions.toml` are a known-compatible set but unverified against Maven; fix any sync error there first.
- Dashboard stats are zero and "Recent trip" is empty because no trips exist yet (Room arrives in Phase 6).
- Monitoring screen is a labelled stub; no detection exists yet.
- No wrapper jar / `gradlew` script is included; Android Studio provides Gradle.

## Phase 2 test checklist (when a phone is available)

- Dashboard -> Start monitoring: front-camera preview appears, "MONITORING ACTIVE" dot pulses, timer counts up.
- Panel shows measured FPS and analysis frame size (expect ~640x480; FPS depends on the phone). No driver status is shown yet.
- Press Stop, or the system back button: camera releases (the camera indicator dot disappears) and no crash on re-entry.
- Home button then return: preview resumes. Revoke camera permission in settings, reopen: clear error card.
- Battery under 15% (not charging) and thermal SEVERE show warning cards.

## Known limitations (Phase 2)

- Not compiled or run on a device yet; first sync/run may need small fixes.
- Analysis runs at the camera's rate with KEEP_ONLY_LATEST; per-frame processing time is not reported until Phase 3 adds real work.
- Stop monitoring returns to the dashboard; trip saving and summary arrive in Phase 6.

## Phase 3 notes

- Model: `app/src/main/assets/face_landmarker.task` (MediaPipe float16, ~3.7 MB) is included. MediaPipe Tasks Vision 0.10.14.
- Per-frame values only: EAR, MAR, head yaw/pitch (landmark geometry, auto-calibrated on the first ~45 face frames, so look at the road at the start), eye-closure duration, blink and long-closure counts.
- Defaults live in `domain/model/DetectionConfig.kt`. EAR closed < 0.21, MAR open > 0.6, head yaw +-20 deg, pitch down 15 / up 20 deg. They are starting values and need tuning on a real phone and face.
- Unit tests for EAR / MAR / blink logic: `./gradlew test` (or run `GeometryAnalyzersTest` in Android Studio). Not executed yet.

### Phase 3 device checklist
- Face dots appear on the preview and follow you; the overlay is mirrored like the preview.
- Close eyes: eyes turn red, closure ms counts up, EAR drops. A normal blink adds to "Blinks", a >1.5 s closure to "long closures".
- Open mouth wide: MAR rises above 0.6, mouth dots turn yellow.
- Turn head left/right and look up/down: direction changes. **If left and right are swapped, the yaw sign in `HeadPoseAnalyzer` needs flipping**; I could not verify the front-camera orientation without a device.
- Cover the camera or leave the frame: "Not detected" appears, and closure timers reset.
- Note FPS and ms per frame for the Phase 7 report.

### Phase 3 limitations
- Head pose is a geometric approximation, not solvePnP; angles are indicative only.
- Glasses, sunglasses, low light and extreme angles reduce landmark quality; EAR threshold is not personalised.
- One face only (the first detected).

## Phase 4: behaviour analysis and risk

Flow: `FaceAnalysis` (per frame) -> `DrowsinessDetector` (60 s window: long closures, PERCLOS-style closed-eye share),
`YawnEventTracker` (mouth open >= 1.5 s = estimated yawn), `DistractionDetector` (look-away >= 2 s, 300 ms return grace)
-> `DriverRiskAnalyzer` (weighted 0-100 score, eyes 0.5 / distraction 0.3 / yawning 0.2) -> `DriverBehaviorEngine` (status + counted-once events).

- **Levels:** SAFE < 20, ATTENTION 20-39, WARNING 40-64, HIGH RISK >= 65, taking the higher of the score level and an indicator rule
  (one sustained indicator = WARNING; two together, or eyes closed >= 3 s = HIGH RISK).
- **No double counting:** each behaviour group feeds the score through its single strongest signal, and each episode
  raises one event (drowsiness events are also at least 5 s apart).
- **Score** rises with a 1 s time constant and decays with 6 s, so it does not flicker.
- **Sensitivity:** `BehaviorConfig.forSensitivity(...)` scales the time thresholds (Settings UI in Phase 8).
- The score is a hand-weighted prototype indicator, not a medically validated fatigue measure.
- Unit tests: `DriverBehaviorEngineTest` (blinks ignored, 2 s closure = one event, brief vs sustained look-away,
  talking vs yawn, lost face, combined = HIGH RISK, decay). Not executed yet.

### Phase 4 device checklist
- Blink normally for a minute: status stays ATTENTIVE, score near 0.
- Close eyes 2 s: DROWSY, one event counted, WARNING banner. Close 3+ s: HIGH RISK.
- Look at a side mirror for 3 s: DISTRACTED, one distraction event. A 1 s glance changes nothing but a brief ATTENTION.
- Open mouth wide for 2+ s: "ESTIMATED YAWN", counter +1. Talking does not count.
- Cover the camera for 6 s: "FACE NOT VISIBLE", not drowsiness.
- Stop the behaviour: score falls over several seconds.

### Phase 4 limitations
- All thresholds are untuned defaults. Real-world tuning (and personal calibration) is a Phase 7 task.
- Events are kept in memory only; Room persistence is Phase 6. No audio yet (Phase 5).

## Phase 5: alerts

`SafetyEvent` -> `AlertController` (`AlertPolicy` cooldown, one alert per batch, most urgent first) -> banner on the
Monitoring screen + `AudioAlertManager` (Android TextToSpeech, on-device, ducks music, own audio attributes).

- Messages: drowsiness "Warning! Signs of driver drowsiness detected."; distraction "Please keep your eyes on the road.";
  yawning "Please pay attention to driving."; face not visible "Please keep your face visible to the camera."
- Settings (Dashboard -> Voice alert settings): voice on/off, volume, cooldown 5-60 s (default 10), **Test alert sound**.
  Stored in DataStore. Visual banners always show; voice can be off.
- Cooldown: no alert within the cooldown, except a *more severe* alert after at least 3 s.
- Each alert records its event timestamp, severity and whether it was spoken (`AlertRecord`, kept in memory until Phase 6).
- If no TTS engine or voice data exists, the screen says so and visual alerts continue.
- Unit tests: `AlertControllerTest` (cooldown, severity override, priority, voice off / not ready). Not executed yet.

### Phase 5 device checklist
- Settings -> Test alert sound: phrase is spoken; volume slider changes loudness (phone media volume also applies).
- Monitoring: hold eyes closed 2 s -> banner + spoken drowsiness warning once. Repeat inside the cooldown -> no second voice.
- Look away 3 s -> "Please keep your eyes on the road." Turn voice off -> banner only.
- Playing music: it ducks during the warning.
- Device with TTS disabled: "Voice alerts unavailable" note, no crash.

### Phase 5 limitations
- Settings screen currently holds only voice alerts; sensitivity/privacy/history controls arrive in Phase 8.
- Speech language follows the phone locale (falls back to US English); messages are English only.
- Alerts are not yet saved (Phase 6). Alert volume is relative to the phone's media volume.

## Phase 6: local storage, summary, history

- **Room** (`data/database`): `trips` and `safety_events` (events cascade-delete with their trip). Trip + events are saved in one transaction.
  Only statistics and event times/descriptions are stored: no images, video or landmarks.
- **Stop** (button or system back) saves the session and opens the **Trip Summary**: duration, drowsiness / distraction /
  estimated-yawning counts, total alerts, average and peak risk, and the event timeline (marks which events raised an alert).
  Sessions shorter than 5 s, or where the camera never started, are not saved.
- **History** (Dashboard -> Trip history): date/time, duration, warnings, average risk; open a trip, delete one, or clear all (with confirmation).
- **Dashboard** now shows real totals (monitoring time, warnings) and the latest trip, read live from the database.
- Dependencies: Room 2.6.1 with KSP `2.0.21-1.0.28` (must match Kotlin 2.0.21).

### Phase 6 device checklist
- Monitor 20+ s, trigger an event or two, press Stop: summary opens with matching numbers and timeline. Done returns to the dashboard.
- Dashboard totals and Recent trip update; Trip history lists the trip; reopen it from the list.
- Delete one trip, then Clear all (both ask to confirm); dashboard returns to zeros.
- Stop within 5 s: back on the dashboard, nothing saved.
- Force-close the app while monitoring: that unfinished session is lost (known limitation).

### Phase 6 limitations
- Unfinished sessions (app killed, phone died) are not recovered.
- Timeline is capped at 500 events per trip. No charts or export yet (possible future analytics).
- Not compiled or run on a device. If KSP/Room sync fails, check the KSP version against the Kotlin version first.

## Phase 8: Settings

Dashboard -> Settings. All options are wired to real behaviour (stored in DataStore):

| Setting | Effect |
|---|---|
| Spoken warnings, volume, cooldown, Test alert | Phase 5 alert system |
| Drowsiness sensitivity (Low / Medium / High) | Scales the eye-closure thresholds (long closure 2.25 s / 1.5 s / 1.05 s), read at session start |
| Distraction sensitivity | Scales look-away thresholds (3.0 s / 2.0 s / 1.4 s), read at session start |
| Show camera preview | Off hides the picture (alpha 0); analysis continues. Live |
| Show face landmarks | Toggles the overlay. Live |
| Save trip history | Off: sessions are not stored and no summary is shown |
| Clear trip history | Deletes all trips and events, with confirmation |
| About | Version, technology, disclaimer |

The Settings screen shows the actual seconds for the chosen sensitivity, computed from `BehaviorConfig.forSensitivity`.
Unit test: `BehaviorConfigTest` (ordering, medium = defaults, 1.2 s closure fires under High but not Medium). Not executed yet.

### Phase 8 device checklist
- Set drowsiness to High, close eyes ~1.2 s: event fires; Medium: it does not (restart the session after changing).
- Preview off: picture disappears, landmark/status panel still updates. Landmarks off: dots disappear.
- Save history off: Stop returns to dashboard, nothing in history. Clear history empties History and the dashboard totals.
- Settings values persist after closing the app.

### Phase 8 limitations
- Sensitivity only scales time thresholds; EAR / MAR / head-angle thresholds are not user-adjustable yet (needs per-driver calibration).
- Sensitivity changes do not affect a session already running.

## Update log after first device test
- **Landmark rotation fix:** frames are rotated upright before MediaPipe; EAR, MAR, head pose and the overlay share one coordinate frame.
- **Per-driver eye calibration** and a *Recalibrate to my face* button.
- **Yawning more sensitive:** MAR open > 0.40, held 1.2 s; MAR and its threshold are shown on screen.
- **GPU option** (Settings -> Performance, experimental): falls back to CPU automatically; the screen shows which runs.
- **ABI filter:** `arm64-v8a` only (smaller APK). Emulators (x86) cannot run face analysis.
- Viva documentation: `docs/PROJECT_REPORT.md`.

## Enhancements (after device testing)
- **CSV export:** Trip history -> Export CSV. One row per event with trip columns, ISO-8601 UTC times, shared through the system share sheet (data leaves the phone only if you choose an app). Ready for pandas/Excel.
- **Escalating alerts:** voice for every alert; a short vibration for warnings; for severe alerts (high risk, or a second drowsiness alert within 3 minutes) a long vibration and a loud tone on the alarm volume; three drowsiness alerts in 10 minutes replace the message with a take-a-break suggestion. Vibration and tone have switches in Settings, plus a test button.
- **Detection confidence:** mean brightness of the face and its size in frame are measured every frame. Low light/backlight, overexposure or a small face show a warning that detection may be unreliable. The status line shows the brightness value (`Light 120`).

## Medium enhancements
- **Trip charts and fatigue trend:** every trip stores a sample every 5 s (risk, closed-eye share, cumulative blinks;
  database version 2 with a migration that keeps old trips). The trip summary shows a risk-over-time chart, a blink-rate
  chart and, for trips of 10+ minutes, an early-vs-late comparison. Indicative only.
- **Pause alerts when parked (optional, off by default):** Settings -> Driving detection. Reads GPS speed (location
  permission requested only when you turn it on). Alerts pause after 2 minutes below about 10 km/h, never at a red light,
  and stay on whenever there is no GPS fix. Events are still recorded. Speed is read only, never stored or sent.
- **Offline evaluation harness:** `tools/` (Python). See `tools/README.md`.
- **Not built: saved driver profiles.** The app already recalibrates to each face in about 3 seconds each session, and a
  stored baseline would go stale (glasses, lighting, seat position). Revisit if multi-driver analytics is added.

## Gaze (pupil) tracking
Head pose alone cannot tell where the eyes point. `GazeAnalyzer` measures the iris centre inside each eye (MediaPipe iris
landmarks 468-477) against the eye corners, subtracts a baseline learned while looking at the road, and adds the result to
the head pose. Distraction now uses this combined gaze direction: eyes glancing sideways with a still head count, and a
head turned with the eyes still on the road does not. With eyes closed only the head is used. The monitoring screen has a
*Gaze (eyes)* row and the overlay marks the iris centres in white. Press *Recalibrate to my face* after moving the phone.
Limits: coarse at phone frame rates, not an eye tracker; glasses glare, eyelids and extreme angles degrade it.

## UI design system
- **Palette:** flat near-black background, one azure accent, muted status colours (`ui/theme/Color.kt`). No gradients.
- **Type:** Barlow (UI) and Barlow Condensed (numerals), bundled in `res/font`, SIL Open Font License (`docs/FONT_LICENSE_BARLOW.txt`).
  Sentence case throughout; tabular numerals for live values.
- **Components** (`ui/components/Cards.kt`): flat surfaces (outlined only when they carry a status), `RiskGauge` (270-degree arc),
  `ListRow`, `CheckLine`, `HairlineDivider`, tinted `DestructiveButton`.
- **Settings** use grouped rows with hairline dividers and a segmented control instead of a card per option.
- **Dashboard:** readiness checklist, one primary action, totals, latest trip, destinations. Monitoring: gauge-led status panel.

## Reliability and usability additions
- **Floating window (picture-in-picture):** leaving the app during a session (home, recents, another app) shrinks it into a small
  window showing the risk score and status, with a coloured frame at WARNING or above. The camera keeps running while the window
  is visible, so voice alerts and vibration continue over a navigation app. Tap the window to return. Closing it pauses analysis
  (the camera stops with the app). Toggle in Settings -> While driving. Needs a device that supports picture-in-picture.
- **Autosave:** every minute the trip so far is written to the database and the final save rewrites the same row, so a crash,
  a dead battery or a killed app leaves a trip up to a minute short instead of nothing. With history turned off nothing is kept.
- **Positioning check:** at the start of each session a dashed face oval and checklist (face found, lighting, distance, framing)
  guide placement, with a hint for the first problem. It disappears after two seconds of good placement, or on Skip.
  Logic in `domain/SetupReadiness.kt` (unit tested).
- **Dim screen:** optional, Settings -> While driving. Lowers brightness for the session and restores it on exit.

## Verification status
The pure-Kotlin logic (detectors, risk engine, gaze, alerts, driving gate, CSV, trends, setup readiness) is compiled with the
real Kotlin 2.0.21 compiler and its 66 unit tests run outside Android Studio. Android-specific code (screens, camera, Room,
picture-in-picture) cannot be built outside Android Studio and needs your build and a device pass.

## Validation mode (measure the app against your own labels)
Settings -> Evaluation -> Validation mode adds four buttons to the monitoring screen: Normal, Eyes closed, Yawning, Looking away.
Tap one while you do that behaviour for a few seconds, tap it again to stop. After the session the trip summary shows, per
behaviour, how many stretches were detected and the average delay, plus false alarms per minute during "Normal" stretches.
Rules (`domain/ValidationEvaluator.kt`, unit tested): a stretch is detected if the matching event occurs between its start
and 3 s after its end; stretches under 2 s are skipped (the detectors need about 1.2 to 2 s by design); face-not-visible
events are not counted as false alarms. Labels are stored with the trip (database version 3, migration keeps older data).
Suggested protocol for the report: 2 minutes Normal, then five 5-second repetitions each of Eyes closed, Yawning and Looking
away with Normal in between; repeat in different lighting and with and without glasses; record the numbers.

## Polish and release
- Splash, onboarding and trip summary redesigned (icon per onboarding page, risk gauge on the summary).
- Alerts: large type for warnings and above; the banner is an assertive live region for screen readers.
- Launcher icon updated, with a monochrome layer for themed icons. Release signing and R8 rules: see `RELEASE.md`.
- Version 1.0.0-rc1.

## Viva and testing documents

- `docs/VIVA_PACK.md`: pitch, demo script, slide outline, likely questions with answers, numbers cheat-sheet.
- `docs/TEST_CHECKLIST.md`: final on-device test checklist (sections A–K) with a validation protocol.
- `docs/architecture.png` / `docs/architecture.svg`: pipeline diagram for slides and the report.
- `docs/PROJECT_REPORT.md`: architecture, algorithms, results tables, limitations.

## Download the APK
Go to **Releases** and download `DriveSenseAI.apk` (needs an arm64 Android 8.0+ phone; allow "install unknown apps").
The APK is a debug-signed prototype build produced by `.github/workflows/build-apk.yml`.
