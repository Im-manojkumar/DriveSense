import math
import unittest

import drivesense_logic as L


def face(eye_open, mouth_open, w=100, h=100):
    """Synthetic 478-landmark face: eyes 20 px wide with the given vertical opening, mouth 40 px wide."""
    lm = [(0.0, 0.0)] * 478
    lm = list(lm)

    def eye(idx, left):
        cy = 0.5
        lm[idx[0]] = (left, cy)
        lm[idx[3]] = (left + 0.2, cy)
        lm[idx[1]] = (left + 0.05, cy - eye_open / 2)
        lm[idx[5]] = (left + 0.05, cy + eye_open / 2)
        lm[idx[2]] = (left + 0.15, cy - eye_open / 2)
        lm[idx[4]] = (left + 0.15, cy + eye_open / 2)

    eye(L.RIGHT_EYE, 0.1)
    eye(L.LEFT_EYE, 0.6)
    lm[L.MOUTH_LEFT] = (0.3, 0.7)
    lm[L.MOUTH_RIGHT] = (0.7, 0.7)
    for i, (a, b) in enumerate(L.MOUTH_PAIRS):
        x = 0.4 + 0.1 * i
        lm[a] = (x, 0.7 - mouth_open / 2)
        lm[b] = (x, 0.7 + mouth_open / 2)
    return lm


def clip(segments, step=100):
    """segments: list of (seconds, eye_open, mouth_open). Returns frames [(ts_ms, landmarks)]."""
    frames, ts = [], 0
    for seconds, eo, mo in segments:
        for _ in range(int(seconds * 1000 / step)):
            frames.append((ts, face(eo, mo)))
            ts += step
    return frames


OPEN, CLOSED = 0.10, 0.02          # EAR 0.5 and 0.1 with the synthetic geometry
NARROW_OPEN = 0.04                  # EAR 0.2: below the old fixed 0.21 cutoff


class Geometry(unittest.TestCase):
    def test_ear_and_mar_values(self):
        self.assertAlmostEqual(L.mean_ear(face(0.1, 0), 100, 100), 0.5, places=4)
        self.assertAlmostEqual(L.mean_ear(face(0.02, 0), 100, 100), 0.1, places=4)
        self.assertAlmostEqual(L.mar(face(0.1, 0.3), 100, 100), 0.75, places=4)


class Events(unittest.TestCase):
    def test_blinks_never_raise_drowsiness(self):
        segs = []
        for _ in range(20):
            segs += [(2.8, OPEN, 0), (0.2, CLOSED, 0)]
        self.assertEqual(L.analyze_clip(clip(segs), 100, 100)["drowsy_events"], 0)

    def test_two_second_closure_is_one_event(self):
        r = L.analyze_clip(clip([(5, OPEN, 0), (2, CLOSED, 0), (3, OPEN, 0)]), 100, 100)
        self.assertEqual(r["drowsy_events"], 1)

    def test_narrow_eyes_are_calibrated_not_called_closed(self):
        r = L.analyze_clip(clip([(10, NARROW_OPEN, 0)]), 100, 100)
        self.assertEqual(r["drowsy_events"], 0)

    def test_long_yawn_is_counted_talking_is_not(self):
        talking = L.analyze_clip(clip([(5, OPEN, 0), (0.6, OPEN, 0.3), (1, OPEN, 0), (0.6, OPEN, 0.3), (3, OPEN, 0)]), 100, 100)
        self.assertEqual(talking["yawn_events"], 0)
        yawn = L.analyze_clip(clip([(5, OPEN, 0), (2.5, OPEN, 0.3), (3, OPEN, 0)]), 100, 100)
        self.assertEqual(yawn["yawn_events"], 1)

    def test_label_priority(self):
        self.assertEqual(L.predict_label({"drowsy_events": 1, "yawn_events": 1}), "drowsy")
        self.assertEqual(L.predict_label({"drowsy_events": 0, "yawn_events": 2}), "yawn")
        self.assertEqual(L.predict_label({"drowsy_events": 0, "yawn_events": 0}), "normal")

    def test_lost_face_is_not_a_closure(self):
        frames = clip([(5, OPEN, 0)]) + [(5000 + i * 100, None) for i in range(60)]
        self.assertEqual(L.analyze_clip(frames, 100, 100)["drowsy_events"], 0)


class Metrics(unittest.TestCase):
    def test_confusion_and_f1(self):
        labels = ["normal", "yawn", "drowsy"]
        m = L.confusion_matrix(["normal", "normal", "yawn", "drowsy"], ["normal", "yawn", "yawn", "drowsy"], labels)
        self.assertEqual(m, [[1, 1, 0], [0, 1, 0], [0, 0, 1]])
        prf = L.precision_recall_f1(m, labels)
        self.assertAlmostEqual(prf["yawn"][0], 0.5)   # precision: 1 of 2 predicted yawns
        self.assertAlmostEqual(prf["yawn"][1], 1.0)   # recall
        self.assertAlmostEqual(prf["normal"][1], 0.5)

    def test_auc_perfect_random_and_ties(self):
        self.assertEqual(L.roc_auc([0.9, 0.8], [0.1, 0.2]), 1.0)
        self.assertEqual(L.roc_auc([0.1, 0.2], [0.9, 0.8]), 0.0)
        self.assertEqual(L.roc_auc([0.5], [0.5]), 0.5)

    def test_best_threshold_separates_classes(self):
        t, tpr, fpr = L.best_threshold([0.1, 0.12, 0.15], [0.3, 0.35, 0.4], positive_is_low=True)
        self.assertTrue(0.15 <= t < 0.3)
        self.assertEqual((tpr, fpr), (1.0, 0.0))


if __name__ == "__main__":
    unittest.main()
