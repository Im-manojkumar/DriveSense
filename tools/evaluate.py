#!/usr/bin/env python3
"""Offline evaluation of DriveSense AI's detection logic on your own videos or on public datasets.

Two modes (see tools/README.md for dataset layouts):

  clips   classify whole video clips as normal / yawn / drowsy and report a confusion matrix, precision, recall, F1
  frames  measure EAR / MAR on labelled images, report per-class statistics, ROC AUC and the best threshold

It uses the same MediaPipe face_landmarker.task model and the same logic as the app (drivesense_logic.py).
Results show how the algorithm behaves on that data; they are not a safety certification.
"""
import argparse
import csv
import sys
from pathlib import Path

import drivesense_logic as L

DEFAULT_MODEL = Path(__file__).resolve().parent.parent / "app/src/main/assets/face_landmarker.task"
IMAGE_EXTS = {".jpg", ".jpeg", ".png", ".bmp"}


def make_landmarker(model_path, video):
    from mediapipe.tasks import python as mp_python
    from mediapipe.tasks.python import vision

    options = vision.FaceLandmarkerOptions(
        base_options=mp_python.BaseOptions(model_asset_path=str(model_path)),
        running_mode=vision.RunningMode.VIDEO if video else vision.RunningMode.IMAGE,
        num_faces=1,
        min_face_detection_confidence=0.5,
        min_face_presence_confidence=0.5,
        min_tracking_confidence=0.5,
    )
    return vision.FaceLandmarker.create_from_options(options)


def landmarks_of(result):
    if not result.face_landmarks:
        return None
    return [(p.x, p.y) for p in result.face_landmarks[0]]


def mp_image(bgr):
    import cv2
    import mediapipe as mp

    return mp.Image(image_format=mp.ImageFormat.SRGB, data=cv2.cvtColor(bgr, cv2.COLOR_BGR2RGB))


# ------------------------------------------------------------------ clips mode
def clip_frames(path, landmarker, target_fps):
    """Yield (ts_ms, landmarks or None), subsampled to about target_fps to mimic a phone's frame rate."""
    import cv2

    cap = cv2.VideoCapture(str(path))
    if not cap.isOpened():
        raise RuntimeError(f"cannot open {path}")
    fps = cap.get(cv2.CAP_PROP_FPS) or 30.0
    step = max(1, round(fps / target_fps)) if target_fps else 1
    index, last_ts, size = 0, -1, None
    try:
        while True:
            ok, frame = cap.read()
            if not ok:
                break
            if index % step == 0:
                size = frame.shape[1], frame.shape[0]
                ts = int(index * 1000 / fps)
                ts = max(ts, last_ts + 1)  # VIDEO mode needs strictly increasing timestamps
                last_ts = ts
                yield ts, landmarks_of(landmarker.detect_for_video(mp_image(frame), ts)), size
            index += 1
    finally:
        cap.release()


def run_clips(args):
    labels = ["normal", "yawn", "drowsy"]
    rows = list(csv.DictReader(open(args.labels, newline="")))
    base = Path(args.labels).parent
    y_true, y_pred, out_rows = [], [], []
    for row in rows:
        path = base / row["path"]
        truth = row["label"].strip().lower()
        if truth not in labels:
            sys.exit(f"unknown label '{truth}' for {row['path']} (use {labels})")
        landmarker = make_landmarker(args.model, video=True)  # fresh tracker per clip
        frames, size = [], (1, 1)
        for ts, lm, size in clip_frames(path, landmarker, args.fps):
            frames.append((ts, lm))
        landmarker.close()
        result = L.analyze_clip(frames, size[0], size[1])
        pred = L.predict_label(result)
        y_true.append(truth)
        y_pred.append(pred)
        out_rows.append({"path": row["path"], "truth": truth, "pred": pred, **result})
        print(f"{row['path']}: truth={truth} pred={pred} {result}")
    if not y_true:
        sys.exit("no clips listed")
    print_report(y_true, y_pred, labels)
    if args.out:
        with open(args.out, "w", newline="") as f:
            w = csv.DictWriter(f, fieldnames=list(out_rows[0]))
            w.writeheader()
            w.writerows(out_rows)
        print(f"per-clip results written to {args.out}")


def print_report(y_true, y_pred, labels):
    m = L.confusion_matrix(y_true, y_pred, labels)
    print("\nConfusion matrix (rows = truth, columns = prediction)")
    print("            " + "".join(f"{l:>9}" for l in labels))
    for label, row in zip(labels, m):
        print(f"{label:>10}  " + "".join(f"{v:>9}" for v in row))
    print("\nclass       precision  recall     F1   support")
    prf = L.precision_recall_f1(m, labels)
    for i, label in enumerate(labels):
        p, r, f1 = prf[label]
        print(f"{label:<10}  {p:9.2f} {r:7.2f} {f1:7.2f} {sum(m[i]):8d}")
    acc = sum(m[i][i] for i in range(len(labels))) / len(y_true)
    print(f"\naccuracy {acc:.2%} on {len(y_true)} clips")


# ------------------------------------------------------------------ frames mode
def run_frames(args):
    import cv2

    root = Path(args.folder)
    classes = sorted(d.name for d in root.iterdir() if d.is_dir())
    if not classes:
        sys.exit("expected one sub-folder per class")
    landmarker = make_landmarker(args.model, video=False)
    values, missed, total = {}, {}, {}
    for cls in classes:
        values[cls], missed[cls], total[cls] = [], 0, 0
        for img_path in sorted(p for p in (root / cls).rglob("*") if p.suffix.lower() in IMAGE_EXTS):
            frame = cv2.imread(str(img_path))
            if frame is None:
                continue
            total[cls] += 1
            lm = landmarks_of(landmarker.detect(mp_image(frame)))
            if lm is None:
                missed[cls] += 1
                continue
            h, w = frame.shape[:2]
            values[cls].append(L.mean_ear(lm, w, h) if args.feature == "ear" else L.mar(lm, w, h))
    landmarker.close()
    print(f"feature: {args.feature.upper()}")
    for cls in classes:
        v = values[cls]
        mean = sum(v) / len(v) if v else float("nan")
        sd = (sum((x - mean) ** 2 for x in v) / len(v)) ** 0.5 if v else float("nan")
        print(f"{cls:<20} images={total[cls]:5d} face not found={missed[cls]:4d} mean={mean:.3f} sd={sd:.3f}")
    if args.positive and args.negative:
        pos, neg = values[args.positive], values[args.negative]
        low = args.feature == "ear"  # a closed eye has LOW EAR; an open mouth has HIGH MAR
        auc = L.roc_auc([-x for x in pos], [-x for x in neg]) if low else L.roc_auc(pos, neg)
        t, tpr, fpr = L.best_threshold(pos, neg, positive_is_low=low)
        print(f"\n'{args.positive}' vs '{args.negative}': ROC AUC = {auc:.3f}")
        print(f"best threshold (Youden's J) = {t:.3f}  true-positive rate {tpr:.2%}  false-positive rate {fpr:.2%}")
        print("The app's current thresholds: EAR is relative to each driver's baseline; MAR open > 0.40.")


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--model", default=str(DEFAULT_MODEL), help="path to face_landmarker.task")
    sub = p.add_subparsers(dest="mode", required=True)
    c = sub.add_parser("clips", help="classify labelled video clips")
    c.add_argument("labels", help="CSV with columns path,label (label: normal | yawn | drowsy); paths relative to the CSV")
    c.add_argument("--fps", type=float, default=10.0, help="frame rate to sample at (default 10, like a phone; 0 = all)")
    c.add_argument("--out", help="write per-clip results to this CSV")
    c.set_defaults(func=run_clips)
    f = sub.add_parser("frames", help="EAR/MAR statistics on labelled images")
    f.add_argument("folder", help="folder with one sub-folder of images per class")
    f.add_argument("--feature", choices=["ear", "mar"], default="ear")
    f.add_argument("--positive", help="class name of the positive class, e.g. closed or yawn")
    f.add_argument("--negative", help="class name of the negative class, e.g. open or normal")
    f.set_defaults(func=run_frames)
    args = p.parse_args()
    args.func(args)


if __name__ == "__main__":
    main()
