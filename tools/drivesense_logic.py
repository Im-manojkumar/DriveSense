"""Python port of DriveSense AI's detection logic, so the same algorithms can be evaluated offline on datasets.

It mirrors the Kotlin code in app/src/main/java/com/drivesense/ai/ai (EAR, MAR, per-driver eye calibration,
DrowsinessDetector, YawnEventTracker) with the same default thresholds. It has no third-party dependencies.
Head pose and distraction are not ported (datasets rarely label them).
"""
import math
from collections import deque
from dataclasses import dataclass

RIGHT_EYE = [33, 160, 158, 133, 153, 144]
LEFT_EYE = [362, 385, 387, 263, 373, 380]
MOUTH_PAIRS = [(82, 87), (13, 14), (312, 317)]
MOUTH_LEFT, MOUTH_RIGHT = 78, 308


# ---------------------------------------------------------------- geometry (landmarks are (x, y) in 0..1)
def _dist(a, b, w, h):
    return math.hypot((a[0] - b[0]) * w, (a[1] - b[1]) * h)


def ear(lm, idx, w, h):
    horizontal = _dist(lm[idx[0]], lm[idx[3]], w, h)
    if horizontal < 1e-3:
        return 0.0
    vertical = _dist(lm[idx[1]], lm[idx[5]], w, h) + _dist(lm[idx[2]], lm[idx[4]], w, h)
    return vertical / (2.0 * horizontal)


def mean_ear(lm, w, h):
    return (ear(lm, LEFT_EYE, w, h) + ear(lm, RIGHT_EYE, w, h)) / 2.0


def mar(lm, w, h):
    width = _dist(lm[MOUTH_LEFT], lm[MOUTH_RIGHT], w, h)
    if width < 1e-3:
        return 0.0
    vertical = sum(_dist(lm[a], lm[b], w, h) for a, b in MOUTH_PAIRS) / len(MOUTH_PAIRS)
    return vertical / width


# ---------------------------------------------------------------- configuration (same defaults as the app)
@dataclass
class Config:
    calibration_frames: int = 45
    closed_ratio: float = 0.72
    min_threshold: float = 0.10
    max_threshold: float = 0.30
    reopen_margin_ratio: float = 0.10
    blink_max_ms: int = 500
    long_closure_ms: int = 1500
    window_ms: int = 60_000
    min_coverage_ms: int = 15_000
    repeated_long_closures: int = 2
    perclos_high: float = 0.30
    event_gap_ms: int = 5_000
    mar_open: float = 0.40
    mar_close_ratio: float = 0.8
    yawn_min_ms: int = 1_200
    max_frame_gap_ms: int = 500


# ---------------------------------------------------------------- eyes
class EyeTracker:
    """Per-driver EAR calibration, closed/open state with hysteresis, and closure duration."""

    def __init__(self, cfg=None):
        self.cfg = cfg or Config()
        self.samples = []
        self.calibrated = self.cfg.calibration_frames <= 0
        self.threshold = 0.21  # only used when calibration is disabled
        self.closed_since = None

    def update(self, ear_value, ts_ms):
        """Returns (closed, closure_ms, calibrating)."""
        c = self.cfg
        if not self.calibrated:
            self.samples.append(ear_value)
            if len(self.samples) >= c.calibration_frames:
                s = sorted(self.samples)
                baseline = s[min(len(s) * 3 // 4, len(s) - 1)]
                self.threshold = min(max(baseline * c.closed_ratio, c.min_threshold), c.max_threshold)
                self.calibrated = True
            return False, 0, True
        if self.closed_since is not None:
            closed = ear_value < self.threshold * (1 + c.reopen_margin_ratio)
        else:
            closed = ear_value < self.threshold
        if closed:
            if self.closed_since is None:
                self.closed_since = ts_ms
            return True, ts_ms - self.closed_since, False
        self.closed_since = None
        return False, 0, False

    def face_lost(self):
        self.closed_since = None


class DrowsinessDetector:
    """Blinks (<= blink_max_ms) never count. Long closure, repeated long closures or high PERCLOS raise HIGH."""

    def __init__(self, cfg=None):
        self.cfg = cfg or Config()
        self.samples = deque()  # (ts, dt, sustained_closed)
        self.long_closures = deque()
        self.episode_counted = False
        self.last_event = -10 ** 12
        self.prev_high = False

    def update(self, ts, dt, eyes):
        """eyes: None (no face) or (closed, closure_ms). Returns (is_high, new_event)."""
        c = self.cfg
        closure = 0
        new_long = False
        if eyes is not None:
            closed, closure_ms = eyes
            self.samples.append((ts, dt, closed and closure_ms > c.blink_max_ms))
            if closed:
                closure = closure_ms
                if not self.episode_counted and closure >= c.long_closure_ms:
                    self.episode_counted = True
                    self.long_closures.append(ts)
                    new_long = True
            else:
                self.episode_counted = False
        else:
            self.episode_counted = False
        while self.samples and self.samples[0][0] < ts - c.window_ms:
            self.samples.popleft()
        while self.long_closures and self.long_closures[0] < ts - c.window_ms:
            self.long_closures.popleft()
        closed_ms = sum(dt_ for _, dt_, s in self.samples if s)
        covered = sum(dt_ for _, dt_, _ in self.samples)
        perclos = closed_ms / max(covered, c.min_coverage_ms)
        high = (closure >= c.long_closure_ms or len(self.long_closures) >= c.repeated_long_closures
                or perclos >= c.perclos_high)
        entered = high and not self.prev_high
        self.prev_high = high
        event = (new_long or entered) and ts - self.last_event >= c.event_gap_ms
        if event:
            self.last_event = ts
        return high, event


class YawnTracker:
    """Counts a yawning-like event when MAR stays open for yawn_min_ms. Hysteresis keeps one opening in one piece."""

    def __init__(self, cfg=None):
        self.cfg = cfg or Config()
        self.open_since = None
        self.counted = False

    def update(self, mar_value, ts_ms):
        c = self.cfg
        if mar_value is None:
            self.open_since, self.counted = None, False
            return False
        threshold = c.mar_open * c.mar_close_ratio if self.open_since is not None else c.mar_open
        if mar_value > threshold:
            if self.open_since is None:
                self.open_since = ts_ms
            if not self.counted and ts_ms - self.open_since >= c.yawn_min_ms:
                self.counted = True
                return True
        else:
            self.open_since, self.counted = None, False
        return False


# ---------------------------------------------------------------- whole clip
def analyze_clip(frames, w, h, cfg=None):
    """frames: iterable of (ts_ms, landmarks or None). Returns dict with event counts and frame statistics."""
    cfg = cfg or Config()
    eyes_t, drowsy, yawn = EyeTracker(cfg), DrowsinessDetector(cfg), YawnTracker(cfg)
    last_ts = None
    n = faces = 0
    drowsy_events = yawn_events = 0
    for ts, lm in frames:
        n += 1
        dt = 0 if last_ts is None else min(max(ts - last_ts, 0), cfg.max_frame_gap_ms)
        last_ts = ts
        if lm is None:
            eyes_t.face_lost()
            _, ev = drowsy.update(ts, dt, None)
            yawn.update(None, ts)
        else:
            faces += 1
            closed, closure, calibrating = eyes_t.update(mean_ear(lm, w, h), ts)
            _, ev = drowsy.update(ts, dt, (closed, closure))
            if yawn.update(mar(lm, w, h), ts):
                yawn_events += 1
        if ev:
            drowsy_events += 1
    return {"frames": n, "face_frames": faces, "drowsy_events": drowsy_events, "yawn_events": yawn_events}


def predict_label(result):
    if result["drowsy_events"] > 0:
        return "drowsy"
    if result["yawn_events"] > 0:
        return "yawn"
    return "normal"


# ---------------------------------------------------------------- metrics
def confusion_matrix(y_true, y_pred, labels):
    index = {l: i for i, l in enumerate(labels)}
    m = [[0] * len(labels) for _ in labels]
    for t, p in zip(y_true, y_pred):
        m[index[t]][index[p]] += 1
    return m


def precision_recall_f1(matrix, labels):
    out = {}
    for i, label in enumerate(labels):
        tp = matrix[i][i]
        fp = sum(matrix[r][i] for r in range(len(labels))) - tp
        fn = sum(matrix[i]) - tp
        p = tp / (tp + fp) if tp + fp else 0.0
        r = tp / (tp + fn) if tp + fn else 0.0
        f1 = 2 * p * r / (p + r) if p + r else 0.0
        out[label] = (p, r, f1)
    return out


def roc_auc(positive_scores, negative_scores):
    """P(random positive scores higher than random negative); ties count half. Higher score = more positive."""
    if not positive_scores or not negative_scores:
        return float("nan")
    ranked = sorted([(s, 1) for s in positive_scores] + [(s, 0) for s in negative_scores])
    rank_sum, i = 0.0, 0
    while i < len(ranked):
        j = i
        while j + 1 < len(ranked) and ranked[j + 1][0] == ranked[i][0]:
            j += 1
        avg_rank = (i + j) / 2.0 + 1
        rank_sum += avg_rank * sum(lbl for _, lbl in ranked[i:j + 1])
        i = j + 1
    n_pos, n_neg = len(positive_scores), len(negative_scores)
    return (rank_sum - n_pos * (n_pos + 1) / 2.0) / (n_pos * n_neg)


def best_threshold(positive_scores, negative_scores, positive_is_low):
    """Threshold maximising Youden's J (TPR - FPR). Returns (threshold, tpr, fpr)."""
    candidates = sorted(set(positive_scores) | set(negative_scores))
    best = (None, -1.0, 0.0, 0.0)
    for t in candidates:
        if positive_is_low:
            tpr = sum(s <= t for s in positive_scores) / len(positive_scores)
            fpr = sum(s <= t for s in negative_scores) / len(negative_scores)
        else:
            tpr = sum(s >= t for s in positive_scores) / len(positive_scores)
            fpr = sum(s >= t for s in negative_scores) / len(negative_scores)
        if tpr - fpr > best[1]:
            best = (t, tpr - fpr, tpr, fpr)
    return best[0], best[2], best[3]
