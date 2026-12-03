package com.drivesense.ai.alerts

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrivingGateTest {

    private val gate = DrivingGate()

    @Test
    fun withoutAnyGpsFixAlertsStayOn() {
        assertTrue(gate.allowsAlerts(0))
        assertTrue(gate.allowsAlerts(10 * 60_000L))
    }

    @Test
    fun parkedWithAFixPausesAlerts() {
        gate.onSpeed(0f, 1_000)
        assertFalse(gate.allowsAlerts(2_000))
    }

    @Test
    fun movingFasterThanAboutTenKmhAllowsAlerts() {
        gate.onSpeed(8f, 1_000)
        assertTrue(gate.allowsAlerts(2_000))
    }

    @Test
    fun stoppingAtARedLightDoesNotSilenceAlerts() {
        gate.onSpeed(15f, 0)
        var t = 0L
        while (t < 90_000) { t += 1_000; gate.onSpeed(0f, t) } // stopped for 90 s with GPS still reporting
        assertTrue(gate.allowsAlerts(t))
    }

    @Test
    fun alertsPauseAfterTwoMinutesStopped() {
        gate.onSpeed(15f, 0)
        var t = 0L
        while (t < 130_000) { t += 1_000; gate.onSpeed(0f, t) }
        assertFalse(gate.allowsAlerts(t))
    }

    @Test
    fun lostGpsFixReopensTheGate() {
        gate.onSpeed(0f, 0)
        assertFalse(gate.allowsAlerts(5_000))
        assertTrue(gate.allowsAlerts(20_000)) // no fix for more than 15 s
    }

    @Test
    fun resetForgetsEverything() {
        gate.onSpeed(0f, 0)
        gate.reset()
        assertTrue(gate.allowsAlerts(1_000))
    }
}
