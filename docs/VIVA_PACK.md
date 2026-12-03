# DriveSense AI: viva and demo pack

Everything here matches the code as built. Where a number must come from *your* testing, it says so. Do not quote an
accuracy figure that you have not measured (see section 8).

---

## 1. The one-minute pitch
> Drowsy and distracted driving cause a large share of road accidents. DriveSense AI turns an ordinary Android phone,
> mounted on the dashboard, into a driver-monitoring assistant. The front camera is analysed entirely on the phone with
> Google's MediaPipe Face Landmarker. From the landmarks I compute eye openness, mouth opening, head pose and where the
> pupils point, then judge them over time rather than frame by frame, so a blink is not drowsiness and a quick mirror
> check is not distraction. The result is a 0 to 100 risk indicator and spoken, vibrating and visual warnings. No video
> is stored or uploaded, trips are saved locally, and the app calibrates itself to each driver.

**What I built versus what I used.** I used a *pretrained* landmark model (MediaPipe). I did not train a neural network.
My work is the feature engineering, the temporal decision logic, the risk model, the per-driver calibration, the alert
system, the Android app, the privacy design and the evaluation tooling. Say this yourself before an examiner asks.

---

## 2. Architecture
![Pipeline](architecture.png)

Walk through it left to right, top to bottom:
1. **CameraX** delivers 640 x 480 frames; `KEEP_ONLY_LATEST` drops old frames so the app never falls behind.
2. Frames are rotated upright (the phone sensor is sideways) and given to **MediaPipe**, which returns 478 landmarks
   including both irises.
3. **Per-frame features:** EAR, MAR, head yaw and pitch, gaze from the iris, plus brightness and face size.
4. **Temporal detectors** turn features into events over time: drowsiness, yawning, distraction.
5. **Risk analyzer** combines them into a score and a level, counting each episode once.
6. **Outputs:** the alert controller (voice, vibration, tone), the Compose UI, and Room and DataStore for storage.

Code layout: `ai/` (detectors and risk engine, pure Kotlin, unit tested), `camera/`, `alerts/`, `data/`, `domain/`,
`ui/`, `navigation/`. UI is MVVM with StateFlow; AI never runs on the UI thread.

---

## 3. The algorithms in plain language

**EAR, Eye Aspect Ratio** (Soukupova and Cech, 2016).
`EAR = (|p2-p6| + |p3-p5|) / (2 |p1-p4|)` over six landmarks per eye: the vertical gaps divided by the width. About
0.2 to 0.3 for open eyes, near 0 when closed. A fixed threshold fails for people with narrow eyes (a test photo of a face
with open eyes measured 0.204, below a typical 0.21 cutoff), so the app **calibrates per driver**: over the first 45
frames it takes the 75th percentile of EAR as the open-eye baseline (the percentile ignores blinks during calibration) and
sets the closed threshold at 72% of it, kept between 0.10 and 0.30. Re-opening needs 10% above the threshold (hysteresis),
so noise does not split one closure into two.

**Blink versus drowsiness.** Closures up to 0.5 s are blinks and count for nothing. A closure of 1.5 s or more is a
*long closure* and raises a drowsiness event. Two long closures within a minute, or a PERCLOS-style share of 30% or more
of closed-eye time over a 60 s window (blinks excluded), also count. Each closure is counted once and drowsiness events
are at least 5 s apart.

**PERCLOS** is the percentage of time the eyes are closed over a window, a standard drowsiness measure in the
literature. Mine is "PERCLOS-style": closed time beyond blink length over a rolling 60 s window.

**MAR, Mouth Aspect Ratio.** Mean vertical gap of three inner-lip pairs divided by mouth width. Open above 0.40, and it
stays "open" until it falls below 0.32. Mouth opening alone is not a yawn, since talking opens the mouth, so only an opening
held for 1.2 s or more counts, and it is called an *estimated* yawning event.

**Head pose** is computed from landmark geometry, not solvePnP: yaw from where the nose tip sits between the cheek
edges, pitch from where it sits between the eye line and the chin, both against a baseline learned at the start. The
thresholds are plus or minus 20 degrees yaw, 15 down and 20 up. It is approximate.

**Gaze (pupils).** The iris centre is measured against the eye corners (in half-eye-width units), averaged over both eyes
and compared with the start baseline. It is converted to degrees (35 per unit sideways, 50 per unit vertically) and added to
the head pose, so a head turned left with eyes back on the road still reads "forward", and eyes glancing sideways with a
still head are caught. With the eyes closed only the head counts.

**Distraction.** Looking away for 2.0 s or more is one event; brief returns under 0.3 s do not reset it; 4 s is severe. A
missing face is reported as "face not visible", never as drowsiness.

**Risk score.** `0.5 x eyes + 0.3 x distraction + 0.2 x yawning`, each factor 0 to 100 taken as the strongest of its own
signals (so one behaviour is never counted twice), smoothed so it rises fast (1 s) and falls slowly (6 s). Levels: SAFE
below 20, ATTENTION 20 to 39, WARNING 40 to 64, HIGH RISK 65 and above. One sustained indicator forces at least WARNING;
two together, or eyes closed 3 s or more, force HIGH RISK. It is a prototype indicator, **not** a medically validated score.

**Alerts.** Voice via Android TextToSpeech with a cooldown (default 10 s, 5 to 60). A more severe alert may interrupt it
after 3 s. Severe alerts add a long vibration and an alarm tone on the alarm volume. Three drowsiness alerts in 10 minutes
replace the message with a take-a-break suggestion.

---

## 4. Five-minute demo script
Do a full dry run twice. Turn on **airplane mode** first to prove it works offline.

| Time | Do | Say |
|---|---|---|
| 0:00 | Dashboard | "Readiness checklist: camera, permission, face analysis. This is a prototype assistant." |
| 0:30 | Start monitoring, face the phone | "It guides placement: lighting, distance, framing. Then it calibrates to my eyes and head in about 3 seconds." |
| 1:15 | Point at the white iris dots and EAR line | "The white dots are my pupils. This is my own eye-closed threshold, not a fixed number." |
| 1:40 | Blink normally for 10 s | "Blinks are ignored. Risk stays at zero." |
| 2:00 | Close eyes for 2 s | "A 1.5 s closure counts as a drowsiness event. Voice, vibration, banner." |
| 2:30 | Look sideways with eyes only, then turn head | "Gaze uses the pupils, not just the head." |
| 3:00 | Hold mouth wide for 2 s | "An estimated yawn: only a sustained opening counts, so talking is ignored." |
| 3:20 | Press Home | "It keeps monitoring in a floating window over a navigation app." Return. |
| 3:50 | Stop, open the trip summary | "Risk gauge, event timeline, charts. Saved only on this phone." |
| 4:20 | Show the validation card from a saved session | "I labelled what I did and compared it with the app: X of Y detected, Z false alarms per minute." |
| 4:45 | Settings: sensitivity and privacy | "Everything is adjustable. No video is stored." |

**Fallbacks.** Detection odd: tap *Recalibrate to my face*. No voice: the banner and vibration still work. Camera or
phone fails: play the backup recording (make one). Bright window behind you: turn around; the app warns about lighting.

**Before you walk in.** Battery above 60% and charger ready, Do Not Disturb off, volume up, camera permission granted,
phone in a stand at eye level 40 to 60 cm away, light on your face, no sunglasses, a second charged phone as a spare,
screenshots of every screen and a screen recording as a last resort.

---

## 5. Slide outline (about 12 slides)
1. **Title.** Name, one-line description, your name and guide.
2. **Problem.** Drowsy and distracted driving; why a phone (everyone has one, no extra hardware).
3. **Objectives and scope.** Drowsiness, yawning, head and gaze, risk score, alerts, privacy. Not a certified safety system.
4. **Related approaches.** Typical student projects use a fixed EAR threshold on a laptop with a buzzer; commercial systems
   use dedicated infrared hardware. Where this project sits.
5. **Architecture.** The diagram above.
6. **Computer vision.** Landmarks, EAR and MAR with the formula and a labelled eye diagram.
7. **Temporal analysis.** Blink versus closure, PERCLOS, one event per episode. A timeline sketch.
8. **Head pose and gaze.** Why head alone is not enough; the iris offset.
9. **Risk model.** Weights, levels, smoothing, anti double-counting.
10. **The app.** Screenshots: dashboard, live monitoring, alert, trip summary with charts.
11. **Evaluation.** Validation-mode results table, unit tests (73), measured frame rate, limits of the test.
12. **Privacy, limitations, future work.** On-device, no video stored; honest limits; CNN eye-state, phone-use detection,
    fleet analytics.
13. **Demo / thank you.**

---

## 6. Likely questions, with answers

**Concept and novelty**
1. *What is new compared with other drowsiness projects?* A full on-device Android app rather than a script, per-driver
   calibration instead of a fixed threshold, temporal logic with PERCLOS and blink rejection, head plus pupil gaze, a
   risk score that counts each behaviour once, escalating alerts, local trip analytics and a built-in way to measure
   itself (validation mode). I do not claim a new algorithm; I claim a careful, tested, usable system.
2. *Did you train a model?* No. The landmark model is pretrained (MediaPipe). My contribution is everything built on top
   of it. A custom CNN for eye state is future work.
3. *Why rule-based and not deep learning for the decision?* Interpretability (I can explain every alert), no large labelled
   in-vehicle dataset, tiny compute cost on a phone, and thresholds I can tune and test. Learned models could replace the
   decision layer later; the architecture keeps detectors separate for that reason.
4. *Why MediaPipe?* Pretrained, runs on-device in real time, gives 478 landmarks including irises, Apache-licensed.

**Algorithms**
5. *Define EAR and why it works.* Vertical eye gaps over eye width; it drops sharply when the eye closes and is largely
   independent of face size and distance.
6. *Why calibrate?* Eye shape varies; a fixed 0.21 would treat some people's open eyes as closed. A test photo with open
   eyes measured 0.204. Calibration uses the driver's own relaxed baseline.
7. *How do you tell a blink from drowsiness?* Duration: up to 0.5 s is a blink and counts for nothing; 1.5 s or more is a
   long closure; repeated closures and PERCLOS over 60 s add evidence.
8. *Can talking trigger a yawn?* Rarely: a yawn needs the mouth held open over MAR 0.40 for 1.2 s continuously, and it is
   labelled "estimated".
9. *How is head pose computed? Why not solvePnP?* From landmark geometry relative to a start baseline. It needs no camera
   calibration and is cheap. It is approximate; solvePnP with the facial transformation matrix is a possible upgrade.
10. *How does gaze work and how accurate is it?* Iris offset inside the eye, averaged over both eyes, added to the head
    pose. It is reliable for left and right glances and weak for up and down. It is not an eye tracker.
11. *Why does the risk score use weights 0.5, 0.3 and 0.2?* Eye closure is the strongest drowsiness cue, distraction next,
    yawning weakest. They are hand-chosen and tunable, not learned. I say so in the app and the report.
12. *How do you avoid double counting?* Each behaviour group contributes through its single strongest signal, and each
    episode raises one event.
13. *Why a smoothed score?* A raw score flickers frame to frame. It rises in about 1 s and decays over about 6 s.

**Engineering**
14. *What frame rate do you get?* About 7 FPS on an early build and up to about 27 FPS on my test phone with the current
    one (state your own current figure, with the phone model). The app shows FPS and milliseconds per frame live.
15. *How do you keep the UI smooth?* Analysis runs on a single background thread, the newest frame wins, and the UI only
    observes immutable state via StateFlow.
16. *What happens when the GPU option fails?* It falls back to the CPU automatically and switches the option off.
17. *Why Room and DataStore?* Room for trips, events, charts and labels (with real migrations); DataStore for settings.
18. *What if the app is killed mid-trip?* It autosaves every minute, so at most a minute is lost.
19. *Does it work while I use navigation?* A floating window keeps the camera running over other apps while visible.
20. *How is it tested?* 73 unit tests on the detection, risk, alert and trend logic, compiled and run with the real Kotlin
    compiler; device checklists for the Android parts; validation mode for measured detection rates.

**Privacy and safety**
21. *Is video stored or sent anywhere?* No. Frames are analysed in memory and discarded; only statistics and event times
    are stored, and you can delete them. Location, if you enable the parked-pause option, is used for speed only and
    never stored or sent.
22. *Is this a safety device?* No. It is a driver-assistance prototype and cannot guarantee accident prevention. The app
    and report say so. The score is not medically validated.
23. *Could an alert distract the driver?* Possibly; that is why alerts are short, spoken, rate-limited by a cooldown,
    and the screen shows a large simple banner. The phone must be set up before driving.
24. *What about false alarms and missed detections?* Report your validation-mode numbers. Explain the trade-off: higher
    sensitivity warns sooner but raises false alarms; both are adjustable.

**Limitations**
25. *When does it fail?* Sunglasses, strong backlight, very low light, extreme head angles, a phone mounted too low or
    too far. The app measures brightness and face size and warns when conditions are poor. Glasses glare can disturb iris
    tracking.
26. *No night or infrared mode?* Correct: phone cameras are not infrared. It is a stated limitation.
27. *Only one driver?* It tracks the first face; multi-driver analysis is future work.
28. *Why not detect phone use or seat belts?* Out of scope for this version; they are listed as extensions (YOLO-based).

**Future work**
29. Custom CNN eye-state classifier (compare with EAR, especially with glasses); phone-use detection; solvePnP head pose;
    fatigue trend prediction across trips; accident detection from the accelerometer; fleet dashboard.

---

## 7. Numbers worth memorising
| Item | Value |
|---|---|
| Landmarks | 478 (including 10 iris points) |
| Analysis resolution | 640 x 480 |
| Calibration | first 45 frames; threshold = 0.72 x 75th percentile of EAR; clamp 0.10 to 0.30 |
| Blink | closure up to 0.5 s |
| Long closure | 1.5 s or more |
| PERCLOS window and trigger | 60 s; 30% (moderate 15%) |
| MAR open | above 0.40 (stays open until 0.32); yawn needs 1.2 s |
| Head | yaw plus or minus 20 deg; pitch down 15, up 20 |
| Distraction | 2.0 s (attention 1.0 s, severe 4.0 s) |
| Risk weights | eyes 0.5, distraction 0.3, yawning 0.2 |
| Risk levels | 20 / 40 / 65 |
| Score smoothing | rises 1 s, falls 6 s |
| Alert cooldown | 10 s default (5 to 60); severe override after 3 s |
| Break suggestion | 3 drowsiness alerts in 10 minutes |
| Autosave | every 60 s |
| Chart sample | every 5 s |
| Unit tests | 73 |
| Your measured FPS | ____ on ____ (fill in) |

---

## 8. Honesty rules for the viva
- Say "pretrained landmark model" and describe your own contribution clearly.
- Quote only numbers you measured (validation mode, the frame-rate readout). If you did not test glasses or low light, say
  "not tested" and list it as a limitation.
- Never say "accurate to X%" without the test it came from. Say what the test was: your own labelled session, how many
  repetitions, which conditions.
- Do not call the risk score medical or clinical.
- It is fine to say "this threshold is a starting value that I tuned on my own face; a larger study would be needed".
