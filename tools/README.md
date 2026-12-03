# Offline evaluation tools

These scripts run the same face-landmark model (`app/src/main/assets/face_landmarker.task`) and a Python port of the
app's detection logic on your own recordings or on public datasets, so the project can report measured numbers
(confusion matrix, precision, recall, F1, ROC AUC) instead of impressions.

```
pip install -r requirements.txt
python -m unittest test_logic          # checks the Python port (no dataset needed)
```

## 1. Clips: normal / yawn / drowsy
Record or download short clips and list them in a CSV next to the videos:

```
path,label
clips/driver1_alert.mp4,normal
clips/driver1_yawn.mp4,yawn
clips/driver1_eyes_closed.mp4,drowsy
```
Labels are `normal`, `yawn` or `drowsy`. Then:
```
python evaluate.py clips labels.csv --fps 10 --out results.csv
```
Each clip gets one predicted label: `drowsy` if the logic raises a drowsiness event (eyes closed 1.5 s or more, repeated
long closures, or high closed-eye share), else `yawn` if it counts an estimated yawn (mouth open 1.2 s or more), else
`normal`. `--fps 10` samples frames at about the rate your phone achieved, which matters for blink handling.

Suitable data: your own clips (best, because you control the labels), or video datasets with yawning / talking /
normal driving such as YawDD. Check each dataset's licence and access terms; they are not included here.

## 2. Frames: EAR / MAR thresholds from labelled images
Put images in one sub-folder per class, for example `closed/`, `open/` (eyes) or `yawn/`, `normal/` (mouth):
```
python evaluate.py frames images/ --feature ear --positive closed --negative open
python evaluate.py frames images/ --feature mar --positive yawn   --negative normal
```
It prints the mean and spread of the feature per class, how many faces were not found, the ROC AUC, and the threshold
that best separates the classes (Youden's J). Face-image drowsiness datasets (for example the Kaggle "Driver Drowsiness
Dataset") fit this mode.

## Reading the results honestly
- Report the dataset, how many clips or images, and the frame rate used.
- The app calibrates EAR per driver from the first 3 seconds; clips mode does the same per clip, but frames mode
  evaluates single images, so its EAR threshold is a population-level one.
- Good results on your own clips do not prove performance in a real vehicle: lighting, camera position, glasses and
  vibration all differ.
- A smoke test on one portrait photo (open eyes) measured EAR about 0.20, which is why a fixed 0.21 cutoff is wrong
  and the app learns each driver's own baseline.
