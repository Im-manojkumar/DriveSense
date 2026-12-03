# DriveSense AI: Project Report (for demonstration and viva)

**Title:** On-Device AI-Based Intelligent Driver Monitoring and Risk Assessment System
**Status:** driver-assistance prototype. Not a certified automotive safety system. It cannot guarantee accident prevention.

## 1. Problem and approach
Drowsy and distracted driving are major causes of road accidents. DriveSense AI uses a phone's front camera on the
dashboard to watch the driver's face and warns by voice when it sees sustained unsafe behaviour. All processing is on
the phone; no video or face image is stored or uploaded.

## 2. Pipeline
```
Front camera -> CameraX ImageAnalysis (640x480, KEEP_ONLY_LATEST, own thread)
 -> rotate frame upright -> MediaPipe Face Landmarker (478 landmarks)
 -> per-frame features: EAR (eyes), MAR (mouth), head yaw/pitch
 -> temporal analysis: DrowsinessDetector, YawnEventTracker, DistractionDetector
 -> DriverRiskAnalyzer (0-100 score, SAFE / ATTENTION / WARNING / HIGH RISK)
 -> AlertController (cooldown) -> banner + Android TextToSpeech
 -> events and statistics saved in Room when the trip ends
```
UI (Jetpack Compose, MVVM, StateFlow) only observes immutable results; it never runs AI code.

## 3. Algorithms
**Eye Aspect Ratio** (Soukupova and Cech, 2016): `EAR = (|p2-p6| + |p3-p5|) / (2 |p1-p4|)` over six landmarks per eye;
distances in pixels so a non-square frame does not distort the ratio. It falls towards 0 when the eye closes.
- *Per-driver calibration:* over the first 45 face frames the 75th percentile of EAR is taken as the driver's relaxed
  open-eye value; the closed threshold is 0.72 x that (clamped 0.10 to 0.30). This replaced a fixed 0.21 cutoff, which
  mis-read naturally narrow eyes as closed.
- *Hysteresis:* eyes count as reopened only above threshold x 1.1, so noisy frames do not split one closure.

**Mouth Aspect Ratio:** `MAR = mean vertical inner-lip gap (3 pairs) / mouth width`. Open above 0.40, stays open until
below 0.32. Mouth opening alone is not a yawn, so a *sustained* opening (>= 1.2 s) is counted as an **estimated
yawning event**.

**Head pose (landmark geometry):** yaw from the nose tip's position between the two cheek edges; pitch from the nose
tip between the eye line and the chin. Both are relative to a baseline learned in the first 45 frames, so the driver
looks at the road at the start. Directions: forward, left, right, up, down (yaw +-20 deg, pitch down 15 / up 20 deg).
Approximate; not solvePnP.

**Gaze (pupils):** the iris centre (landmarks 468-477) is measured against the eye corners, averaged over both
eyes, and compared with a baseline learned while the driver looks ahead. Eye yaw = 35 deg per unit of offset, pitch 50 deg;
added to the head pose to give an overall gaze direction used for distraction. A head turned with the eyes
counter-rotated back on the road still reads forward; with the eyes closed only the head counts. Approximate.

**Temporal analysis (reduces false alarms):**
- Blink (50-500 ms closure) is ignored: it adds nothing to the closed-eye share or the risk score. A *long closure* is >= 1.5 s.
- PERCLOS-style share of closed-eye time over a 60 s window; repeated long closures raise drowsiness to HIGH.
- Distraction: head turned away >= 2.0 s (brief returns under 0.3 s do not reset it). A missing face is reported as
  "face not visible", never as drowsiness.
- Each episode raises one event; drowsiness events are at least 5 s apart.

**Risk score (prototype, not medically validated):** `score = 0.5 x eyes + 0.3 x distraction + 0.2 x yawning`, each
factor 0-100 taken as the strongest of its own signals (no double counting). The score rises with a 1 s time constant
and decays with 6 s. Levels: SAFE < 20, ATTENTION 20-39, WARNING 40-64, HIGH RISK >= 65; one sustained indicator forces
at least WARNING, two together (or eyes closed >= 3 s) force HIGH RISK.

**Alerts:** voice messages via Android TextToSpeech with a configurable cooldown (5-60 s); a more severe alert may
interrupt the cooldown after 3 s. Visual banner always shows.

## 4. Software structure
`ai/` detectors and risk engine, `camera/` CameraX session and analyzer, `alerts/` TTS and policy, `data/` Room and
DataStore, `domain/model` pure data classes, `ui/` Compose screens, `navigation/`, `utils/`. The detectors are plain
Kotlin with no Android UI dependency and are covered by JVM unit tests (`app/src/test`).

## 4b. Additional features
CSV export of trip history for offline analysis; escalating alerts (voice, vibration, alarm tone, break suggestion after
repeated drowsiness); a detection-confidence check (brightness and face size) that warns when lighting or distance make
results unreliable.

## 4c. Analysis and evaluation features
- *Trip charts and fatigue trend:* a 5-second time series per trip (risk, PERCLOS, cumulative blinks) drawn as charts;
  blink rate over a trailing minute and a first-third versus last-third comparison for trips of 10+ minutes.
- *Optional parked-alert pause:* GPS speed gates alerts (paused after 2 minutes under about 10 km/h; open when GPS is
  unavailable); events are still recorded.
- *Offline evaluation:* `tools/evaluate.py` runs the same model and a Python port of the logic on labelled clips or
  images and reports a confusion matrix, precision, recall, F1, ROC AUC and a data-driven threshold. Results table:

| Dataset / clips | Mode | Size | Result |
|---|---|---|---|
| (to be filled) | clips | ___ clips | accuracy ___, drowsy F1 ___, yawn F1 ___ |
| (to be filled) | frames, EAR closed vs open | ___ images | AUC ___, best threshold ___ |

## 4d. Self-validation
Validation mode lets the driver label what they are doing during a session. `ValidationEvaluator` then compares the labels with the
app's events and reports per-behaviour detection rate, mean detection delay and false alarms per minute of normal driving. Record
results here:

| Condition | Behaviour | Stretches | Detected | Mean delay (s) |
|---|---|---|---|---|
| normal light | Eyes closed | ___ | ___ | ___ |
| normal light | Yawning | ___ | ___ | ___ |
| normal light | Looking away | ___ | ___ | ___ |
| normal light | Normal (false alarms / min) | ___ min | ___ | n/a |

## 5. Privacy and safety
Face analysis on-device; no backend; exporting history is user-initiated and goes only to the app the user picks; GPS speed is used only if the user enables it and is never stored or sent; no video or images stored; only trip statistics and event times are saved and can
be deleted. Camera permission is requested after explanation. Accuracy depends on camera position, lighting,
sunglasses and device quality. Set the phone up before driving, never while moving.

## 6. Testing
- **Unit tests (JVM):** EAR/MAR maths, blink vs long closure, calibration for narrow eyes, temporal events, risk
  levels and decay, alert cooldown, sensitivity scaling.
- **Device tests:** see the table below; record your own results.

| Test | Condition | Result |
|---|---|---|
| Build and install | Physical arm64 Android phone | Works |
| Personal calibration | Normal light, front camera | Calibrates on start |
| Eye closure alarm | Eyes closed about 2 s | Alarm raised |
| Yawning detection | Mouth wide open | Detected |
| Voice alerts | Android TextToSpeech | Spoken warnings heard |
| Frame rate (CPU) | Test phone | about 7 FPS, about 129 ms per frame in an earlier reading |
| Frame rate (GPU option) | Test phone | not measured yet |
| Sustained run | 10 minutes continuous | Stable; phone did not get hot |
| Dim light | Not tested (camera quality) | not tested |
| Glasses / sunglasses | not tested | not tested |
| Head left / right direction | Normal light | Correct in both directions |
| Blink false-alarm rate (1 min) | Normal light | Score rose occasionally; fixed by excluding blink-length closures, to be re-tested |
| Trip summary | Normal light | Works |
| History, delete, settings switches | not recorded | not recorded |

## 7. Limitations
Thresholds are starting values tuned only on a few faces; the risk weights are hand-chosen; head pose is
approximate; one face only; sunglasses, strong backlight and extreme angles degrade landmarks; the app is English-only;
interrupted sessions (app killed) are not saved.

## 8. Future work (not implemented)
YOLO phone-use detection, seat-belt detection, custom CNN eye-state classifier, on-device model-based personalised
thresholds, fatigue trend prediction, GPS emergency sharing, accelerometer accident detection, fleet dashboard,
driver behaviour analytics, multi-driver comparison.

---
See also: `docs/architecture.png` (pipeline diagram), `docs/VIVA_PACK.md` (presentation material) and `docs/TEST_CHECKLIST.md` (device test protocol used to fill the results tables).
