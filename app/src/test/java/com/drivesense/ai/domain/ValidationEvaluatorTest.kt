package com.drivesense.ai.domain

import com.drivesense.ai.domain.model.LabelSpan
import com.drivesense.ai.domain.model.RiskLevel
import com.drivesense.ai.domain.model.SafetyEvent
import com.drivesense.ai.domain.model.SafetyEventType
import com.drivesense.ai.domain.model.ValidationLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidationEvaluatorTest {

    private val start = 1_000_000L

    private fun event(type: SafetyEventType, offsetMs: Long) =
        SafetyEvent(type, RiskLevel.WARNING, start + offsetMs, "")

    private fun span(label: ValidationLabel, from: Long, to: Long) = LabelSpan(label, from, to)

    @Test
    fun detectedSpanReportsLatency() {
        val r = ValidationEvaluator.evaluate(
            listOf(span(ValidationLabel.DROWSY, 10_000, 16_000)),
            listOf(event(SafetyEventType.DROWSINESS, 11_800)),
            start,
        )
        val d = r.results.single()
        assertEquals(1, d.spans)
        assertEquals(1, d.detected)
        assertEquals(1.8f, d.meanLatencySec!!, 0.01f)
        assertEquals(1f, d.recall!!, 0.001f)
    }

    @Test
    fun missedSpanCountsAgainstRecall() {
        val r = ValidationEvaluator.evaluate(
            listOf(span(ValidationLabel.YAWN, 0, 5_000), span(ValidationLabel.YAWN, 20_000, 25_000)),
            listOf(event(SafetyEventType.YAWNING, 2_000)),
            start,
        )
        val d = r.results.single()
        assertEquals(2, d.spans)
        assertEquals(1, d.detected)
        assertEquals(0.5f, d.recall!!, 0.001f)
    }

    @Test
    fun anEventJustAfterTheSpanStillCountsWithinTheGrace() {
        val late = ValidationEvaluator.evaluate(
            listOf(span(ValidationLabel.LOOKING_AWAY, 0, 4_000)),
            listOf(event(SafetyEventType.DISTRACTION, 6_500)), // 2.5 s after the span ended
            start,
        )
        assertEquals(1, late.results.single().detected)
        val tooLate = ValidationEvaluator.evaluate(
            listOf(span(ValidationLabel.LOOKING_AWAY, 0, 4_000)),
            listOf(event(SafetyEventType.DISTRACTION, 8_000)), // 4 s after
            start,
        )
        assertEquals(0, tooLate.results.single().detected)
        assertNull(tooLate.results.single().meanLatencySec)
    }

    @Test
    fun aDifferentKindOfEventDoesNotCount() {
        val r = ValidationEvaluator.evaluate(
            listOf(span(ValidationLabel.DROWSY, 0, 6_000)),
            listOf(event(SafetyEventType.YAWNING, 2_000), event(SafetyEventType.DISTRACTION, 3_000)),
            start,
        )
        assertEquals(0, r.results.single().detected)
    }

    @Test
    fun eventsDuringNormalAreFalseAlarmsAndFaceLossIsIgnored() {
        val r = ValidationEvaluator.evaluate(
            listOf(span(ValidationLabel.NORMAL, 0, 120_000)),
            listOf(
                event(SafetyEventType.DROWSINESS, 30_000),
                event(SafetyEventType.DISTRACTION, 90_000),
                event(SafetyEventType.FACE_NOT_VISIBLE, 100_000),
                event(SafetyEventType.YAWNING, 200_000), // outside the span
            ),
            start,
        )
        assertEquals(2, r.falseAlarms)
        assertEquals(2f, r.normalMinutes, 0.001f)
        assertEquals(1f, r.falseAlarmsPerMinute!!, 0.001f)
        assertEquals(0, r.results.size)
    }

    @Test
    fun spansShorterThanTwoSecondsAreSkippedNotCountedAsMisses() {
        val r = ValidationEvaluator.evaluate(
            listOf(span(ValidationLabel.DROWSY, 0, 1_000), span(ValidationLabel.NORMAL, 5_000, 5_500)),
            emptyList(),
            start,
        )
        assertEquals(2, r.skippedSpans)
        assertEquals(0, r.results.size)
        assertNull(r.falseAlarmsPerMinute)
    }

    @Test
    fun noLabelsGivesAnEmptyReport() {
        val r = ValidationEvaluator.evaluate(emptyList(), listOf(event(SafetyEventType.DROWSINESS, 1_000)), start)
        assertEquals(0, r.results.size)
        assertEquals(0, r.falseAlarms)
        assertNotNull(r)
    }
}
