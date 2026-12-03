package com.drivesense.ai.alerts

import com.drivesense.ai.data.preferences.AlertSettings
import com.drivesense.ai.domain.model.RiskLevel
import com.drivesense.ai.domain.model.SafetyEvent
import com.drivesense.ai.domain.model.SafetyEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertControllerTest {

    private class FakeSpeaker(override var isReady: Boolean = true) : AlertSpeaker {
        val spoken = mutableListOf<Pair<String, Float>>()
        override fun speak(text: String, volume: Float): Boolean {
            spoken += text to volume
            return true
        }
    }

    private class FakeEffects : AlertEffects {
        val vibrations = mutableListOf<Boolean>()
        var tones = 0
        override fun vibrate(severe: Boolean) { vibrations += severe }
        override fun playAlarmTone() { tones++ }
    }

    private var now = 0L
    private val speaker = FakeSpeaker()
    private val effects = FakeEffects()
    private val controller = AlertController(speaker, clockMs = { now }, effects = effects)
    private val settings = AlertSettings(voiceEnabled = true, volume = 0.5f, cooldownSec = 10)

    private fun event(type: SafetyEventType, level: RiskLevel = RiskLevel.WARNING) =
        SafetyEvent(type, level, timeMillis = 0L, detail = "")

    @Test
    fun firstEventIsSpokenWithConfiguredVolumeAndMatchingMessage() {
        val alert = controller.handle(listOf(event(SafetyEventType.DISTRACTION)), settings)
        assertNotNull(alert)
        assertTrue(alert!!.spoken)
        assertEquals("Please keep your eyes on the road." to 0.5f, speaker.spoken.single())
    }

    @Test
    fun eventsInsideCooldownAreSuppressedAndAllowedAfterIt() {
        controller.handle(listOf(event(SafetyEventType.DISTRACTION)), settings)
        now = 5_000
        assertNull(controller.handle(listOf(event(SafetyEventType.DISTRACTION)), settings))
        now = 10_000
        assertNotNull(controller.handle(listOf(event(SafetyEventType.DISTRACTION)), settings))
        assertEquals(2, speaker.spoken.size)
    }

    @Test
    fun moreSevereEventMayBreakCooldownOnlyAfterMinimumGap() {
        controller.handle(listOf(event(SafetyEventType.YAWNING, RiskLevel.ATTENTION)), settings)
        now = 1_000
        assertNull(controller.handle(listOf(event(SafetyEventType.DROWSINESS, RiskLevel.HIGH_RISK)), settings))
        now = 3_000
        assertNotNull(controller.handle(listOf(event(SafetyEventType.DROWSINESS, RiskLevel.HIGH_RISK)), settings))
    }

    @Test
    fun simultaneousEventsProduceOneAlertForTheMostUrgent() {
        val alert = controller.handle(
            listOf(
                event(SafetyEventType.YAWNING, RiskLevel.ATTENTION),
                event(SafetyEventType.DROWSINESS, RiskLevel.WARNING),
                event(SafetyEventType.DISTRACTION, RiskLevel.WARNING),
            ),
            settings,
        )
        assertEquals(SafetyEventType.DROWSINESS, alert!!.event.type)
        assertEquals(1, speaker.spoken.size)
    }

    @Test
    fun voiceOffStillIssuesVisualAlertButSpeaksNothing() {
        val alert = controller.handle(listOf(event(SafetyEventType.DISTRACTION)), settings.copy(voiceEnabled = false))
        assertNotNull(alert)
        assertFalse(alert!!.spoken)
        assertTrue(speaker.spoken.isEmpty())
    }

    @Test
    fun warningVibratesBrieflyWithoutTone() {
        controller.handle(listOf(event(SafetyEventType.DISTRACTION, RiskLevel.WARNING)), settings)
        assertEquals(listOf(false), effects.vibrations)
        assertEquals(0, effects.tones)
    }

    @Test
    fun highRiskVibratesLongAndSoundsTheAlarm() {
        val alert = controller.handle(listOf(event(SafetyEventType.DROWSINESS, RiskLevel.HIGH_RISK)), settings)
        assertEquals(listOf(true), effects.vibrations)
        assertEquals(1, effects.tones)
        assertTrue(alert!!.vibrated && alert.toneSounded)
    }

    @Test
    fun attentionLevelAlertsAreSpokenOnlyWithoutVibration() {
        controller.handle(listOf(event(SafetyEventType.YAWNING, RiskLevel.ATTENTION)), settings)
        assertTrue(effects.vibrations.isEmpty())
        assertEquals(0, effects.tones)
    }

    @Test
    fun switchesTurnVibrationAndToneOff() {
        controller.handle(
            listOf(event(SafetyEventType.DROWSINESS, RiskLevel.HIGH_RISK)),
            settings.copy(vibrationEnabled = false, alarmToneEnabled = false),
        )
        assertTrue(effects.vibrations.isEmpty())
        assertEquals(0, effects.tones)
    }

    @Test
    fun repeatedDrowsinessEscalatesThenSuggestsABreak() {
        val drowsy = listOf(event(SafetyEventType.DROWSINESS, RiskLevel.WARNING))
        val first = controller.handle(drowsy, settings)
        assertFalse(first!!.toneSounded)
        now = 11_000
        val second = controller.handle(drowsy, settings)
        assertTrue(second!!.toneSounded) // second drowsiness alert within 3 minutes is severe
        now = 22_000
        val third = controller.handle(drowsy, settings)
        assertTrue(third!!.breakSuggested)
        assertEquals(AlertMessages.BREAK, third.message)
        assertEquals(AlertMessages.BREAK, speaker.spoken.last().first)
    }

    @Test
    fun drowsinessAlertsFarApartDoNotEscalate() {
        val drowsy = listOf(event(SafetyEventType.DROWSINESS, RiskLevel.WARNING))
        controller.handle(drowsy, settings)
        now = 5 * 60_000L
        val later = controller.handle(drowsy, settings)
        assertFalse(later!!.toneSounded)
        assertFalse(later.breakSuggested)
    }

    @Test
    fun speakerNotReadyIsReportedAsNotSpoken() {
        speaker.isReady = false
        val alert = controller.handle(listOf(event(SafetyEventType.DROWSINESS)), settings)
        assertFalse(alert!!.spoken)
    }
}
