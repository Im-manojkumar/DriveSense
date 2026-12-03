package com.drivesense.ai.domain

import com.drivesense.ai.domain.model.LabelSpan
import com.drivesense.ai.domain.model.SafetyEvent
import com.drivesense.ai.domain.model.SafetyEventType
import com.drivesense.ai.domain.model.ValidationLabel

data class LabelResult(
    val label: ValidationLabel,
    /** Spans long enough to judge. */
    val spans: Int,
    val detected: Int,
    /** Mean seconds from the start of a detected span to the app's event; null if nothing was detected. */
    val meanLatencySec: Float?,
    val totalSec: Float,
) {
    val recall: Float? get() = if (spans > 0) detected.toFloat() / spans else null
}

data class ValidationReport(
    /** One entry per behaviour the driver labelled, in label order. */
    val results: List<LabelResult>,
    /** Events raised during stretches labelled Normal. */
    val falseAlarms: Int,
    val normalMinutes: Float,
    /** Spans too short for the app to be expected to react (under [ValidationEvaluator.MIN_SPAN_MS]). */
    val skippedSpans: Int,
) {
    val falseAlarmsPerMinute: Float? get() = if (normalMinutes > 0f) falseAlarms / normalMinutes else null
}

/**
 * Compares what the driver said they were doing with what the app detected.
 *
 *  - Eyes closed / yawning / looking away: a span counts as detected if the matching event happens between its start and
 *    its end plus a short grace period.
 *  - Normal: any drowsiness, yawning or distraction event during the span is a false alarm.
 *  - Spans shorter than [MIN_SPAN_MS] are skipped: the detectors need about 1.2 to 2 seconds of behaviour by design.
 *
 * This measures the app against the driver's own labels in one sitting. It is a useful check, not a clinical trial.
 */
object ValidationEvaluator {
    const val MIN_SPAN_MS = 2_000L
    const val GRACE_MS = 3_000L

    fun evaluate(spans: List<LabelSpan>, events: List<SafetyEvent>, tripStartMs: Long): ValidationReport {
        val offsets = events.map { (it.timeMillis - tripStartMs) to it.type }
        val usable = spans.filter { it.endMs - it.startMs >= MIN_SPAN_MS }
        val skipped = spans.size - usable.size

        val results = ValidationLabel.entries
            .filter { it != ValidationLabel.NORMAL }
            .mapNotNull { label ->
                val mine = usable.filter { it.label == label }
                if (mine.isEmpty()) return@mapNotNull null
                val latencies = mine.mapNotNull { span ->
                    offsets.filter { (t, type) -> matches(label, type) && t >= span.startMs && t <= span.endMs + GRACE_MS }
                        .minOfOrNull { (t, _) -> (t - span.startMs).coerceAtLeast(0L) }
                }
                LabelResult(
                    label = label,
                    spans = mine.size,
                    detected = latencies.size,
                    meanLatencySec = if (latencies.isEmpty()) null else latencies.average().toFloat() / 1000f,
                    totalSec = mine.sumOf { it.endMs - it.startMs } / 1000f,
                )
            }

        val normal = usable.filter { it.label == ValidationLabel.NORMAL }
        val falseAlarms = normal.sumOf { span ->
            offsets.count { (t, type) -> type != SafetyEventType.FACE_NOT_VISIBLE && t >= span.startMs && t <= span.endMs }
        }
        return ValidationReport(
            results = results,
            falseAlarms = falseAlarms,
            normalMinutes = normal.sumOf { it.endMs - it.startMs } / 60_000f,
            skippedSpans = skipped,
        )
    }

    private fun matches(label: ValidationLabel, type: SafetyEventType): Boolean = when (label) {
        ValidationLabel.DROWSY -> type == SafetyEventType.DROWSINESS
        ValidationLabel.YAWN -> type == SafetyEventType.YAWNING
        ValidationLabel.LOOKING_AWAY -> type == SafetyEventType.DISTRACTION
        ValidationLabel.NORMAL -> false
    }
}
