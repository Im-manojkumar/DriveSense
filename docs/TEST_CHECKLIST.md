# DriveSense AI: device test checklist

Tick each line on a real phone. Use a debug build first, then repeat section J on a release build.
Write what you saw in **Notes** for anything that fails, and send me the notes and, for crashes, the Logcat lines that
start with `FATAL EXCEPTION`.

Phone: __________   Android version: ______   Build: ______   Date: ______

Set-up: phone in a stand at eye level, 40 to 60 cm away, light on your face, volume up, Do Not Disturb off.

## A. Install and first run
| # | Test | Expected | Pass | Notes |
|---|---|---|---|---|
| A1 | Install over the previous version (do not uninstall) | Installs; old trips are still in history |  ☐ |  |
| A2 | Clear app data, launch | Splash, then 5 onboarding pages with icons |  ☐ |  |
| A3 | Last page: Allow camera and continue | System prompt; dashboard opens whichever you pick |  ☐ |  |
| A4 | Dashboard readiness | Camera found, access allowed, face analysis "Ready (on-device)" |  ☐ |  |
| A5 | Deny the camera, tap Start | Explains and offers Open settings |  ☐ |  |

## B. Monitoring basics
| # | Test | Expected | Pass | Notes |
|---|---|---|---|---|
| B1 | Start monitoring | Preview, face dots, timer running |  ☐ |  |
| B2 | Positioning guide | Oval and checklist; hint for the first problem; closes after 2 s of good placement, or on Skip |  ☐ |  |
| B3 | Calibration | "Calibrating" note ends in a few seconds; head and gaze read Forward |  ☐ |  |
| B4 | EAR line | Open-eye EAR clearly above its closed threshold; closing eyes drops below it |  ☐ |  |
| B5 | White iris dots | Sit on your pupils |  ☐ |  |
| B6 | FPS line | Shows FPS, ms per frame and CPU or GPU. Value: ______ FPS, ______ ms |  ☐ |  |
| B7 | Recalibrate button | Restarts calibration |  ☐ |  |
| B8 | Panel handle | Drag to resize; tap to collapse and expand |  ☐ |  |
| B9 | Stop button and system Back | Both end the session and open the trip summary (after 5 s or more) |  ☐ |  |

## C. Detection
| # | Test | Expected | Pass | Notes |
|---|---|---|---|---|
| C1 | Blink normally for 1 minute | No alert; risk stays near 0 |  ☐ |  |
| C2 | Close eyes for 2 s | One drowsiness event, warning banner |  ☐ |  |
| C3 | Look left, then right, with the head | Direction labels match what you did (not swapped) |  ☐ |  |
| C4 | Look left, then right, with the eyes only (head still) | Gaze changes to Left / Right; distraction after about 2 s |  ☐ |  |
| C5 | Head turned, eyes kept on the camera | Gaze stays Forward |  ☐ |  |
| C6 | Look down, then up | Down and Up appear (up and down are weaker) |  ☐ |  |
| C7 | Mouth wide open for 2 s | "Yawn (est.)" and one yawning event |  ☐ |  |
| C8 | Talk for 10 s | No yawn event |  ☐ |  |
| C9 | Cover the camera for 6 s | "Face not visible", not drowsiness |  ☐ |  |
| C10 | Sit in a dim spot or with a window behind you | Lighting warning appears |  ☐ |  |
| C11 | Move the phone far away | "Move the phone closer" warning |  ☐ |  |
| C12 | Wear glasses (if you do) | Eyes still detected; note any problems |  ☐ |  |

## D. Alerts
| # | Test | Expected | Pass | Notes |
|---|---|---|---|---|
| D1 | Trigger an alert | Banner with severity, time and what fired; voice speaks |  ☐ |  |
| D2 | Trigger again within the cooldown | No second voice |  ☐ |  |
| D3 | Warning-level alert | Short vibration |  ☐ |  |
| D4 | Repeat drowsiness within 3 minutes | Alarm tone and long vibration |  ☐ |  |
| D5 | Three drowsiness alerts within 10 minutes | Message becomes the take-a-break suggestion |  ☐ |  |
| D6 | Settings: voice off, vibration off, tone off | Each switch takes effect |  ☐ |  |
| D7 | Settings: Test buttons | Voice and tone-plus-vibration tests work |  ☐ |  |
| D8 | Music playing | It ducks during a spoken warning |  ☐ |  |

## E. Session features
| # | Test | Expected | Pass | Notes |
|---|---|---|---|---|
| E1 | Press Home during a session | Floating window with score and status; camera and alerts keep working |  ☐ |  |
| E2 | Open another app, then tap the window | Returns to the full screen |  ☐ |  |
| E3 | Run 2 minutes, force-close the app from recents | A trip is in history (up to a minute short) |  ☐ |  |
| E4 | Settings: Dim screen | Screen dims in the session and brightness is restored afterwards |  ☐ |  |
| E5 | Settings: Pause alerts when parked (optional, needs GPS) | Permission prompt; note shows when parked; alerts stay on without GPS |  ☐ |  |

## F. Trips, charts, export
| # | Test | Expected | Pass | Notes |
|---|---|---|---|---|
| F1 | Stop a session of 5 s or more | Summary: risk gauge, duration, peak, alerts, event counts, timeline |  ☐ |  |
| F2 | Session over 1 minute | Charts appear (risk over time, blink rate) |  ☐ |  |
| F3 | Session of 10 minutes or more | Fatigue trend text appears |  ☐ |  |
| F4 | History list | Date, duration, warnings, average risk with coloured edge |  ☐ |  |
| F5 | Delete one trip; Clear all | Both ask to confirm and work |  ☐ |  |
| F6 | Export CSV | Share sheet opens; file opens on a PC with one row per event |  ☐ |  |
| F7 | Dashboard totals | Match the trips in history |  ☐ |  |
| F8 | Settings: Save trip history off | Stop returns to the dashboard; nothing saved |  ☐ |  |

## G. Settings and persistence
| # | Test | Expected | Pass | Notes |
|---|---|---|---|---|
| G1 | Change sensitivity to High, close eyes for 1.2 s (new session) | Long closure now counts; at Medium it does not |  ☐ |  |
| G2 | Preview off, landmarks off | Picture or dots disappear immediately; analysis continues |  ☐ |  |
| G3 | GPU on (experimental) | Runs on GPU, or falls back to CPU with a note and the option switches itself off |  ☐ |  |
| G4 | Close and reopen the app | Every setting is remembered |  ☐ |  |
| G5 | About | Version 1.0.0-rc1, disclaimer, credits |  ☐ |  |

## H. Validation protocol (this produces your report numbers)
Settings, Evaluation, **Validation mode** on. For each condition below, in one session:
1. Tap **Normal** and act normally for 2 minutes. Tap it again.
2. Five times each: tap **Eyes closed**, close your eyes for 5 s, tap it again, then Normal for 5 s.
3. Five times: **Yawning**, mouth wide open for 5 s.
4. Five times: **Looking away**, glance sideways for 5 s (eyes only once, head turned once).
Stop, open the trip summary, and copy the validation card.

| Condition | Behaviour | Detected / stretches | Mean delay (s) | False alarms in Normal (per min) |
|---|---|---|---|---|
| Normal light | Eyes closed |  |  |  |
| Normal light | Yawning |  |  |  |
| Normal light | Looking away |  |  |  |
| Dim light | Eyes closed |  |  |  |
| With glasses | Eyes closed |  |  |  |
| Phone slightly off-centre | Looking away |  |  |  |

## I. Performance and heat
| Measure | Result |
|---|---|
| FPS and ms per frame (CPU), phone model |  |
| FPS and ms per frame (GPU, if it works) |  |
| Battery drop over 10 minutes |  |
| Phone temperature after 10 minutes (cool / warm / hot) |  |
| Any crash, freeze or memory warning in 10 minutes |  |

## J. Release build (after `RELEASE.md`)
| # | Test | Expected | Pass | Notes |
|---|---|---|---|---|
| J1 | Install the release APK | Installs and launches |  ☐ |  |
| J2 | Start monitoring | Face dots and calibration (MediaPipe survives minification) |  ☐ |  |
| J3 | Close eyes for 2 s | Alert |  ☐ |  |
| J4 | Stop, open history and charts | Trip saved (Room) |  ☐ |  |
| J5 | Export CSV | Share sheet opens (file provider) |  ☐ |  |
| J6 | Floating window | Works |  ☐ |  |
| J7 | Settings persist after closing | Yes |  ☐ |  |

## K. Edge cases
| # | Test | Expected | Pass | Notes |
|---|---|---|---|---|
| K1 | Airplane mode on, full session | Everything works offline |  ☐ |  |
| K2 | Rotate the phone | Stays portrait; no crash |  ☐ |  |
| K3 | Revoke camera permission in system settings mid-session | Clear message, no crash |  ☐ |  |
| K4 | Receive a phone call mid-session | No crash; session recovers or ends cleanly |  ☐ |  |
| K5 | Device with no text-to-speech voice data (if available) | Note says voice is unavailable; banner still works |  ☐ |  |

## Overall
- Blocking problems: ______________________________________________
- Annoying problems: ______________________________________________
- Looks wrong or hard to read on screen: _______________________________
