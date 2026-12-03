package com.drivesense.ai.domain

import com.drivesense.ai.domain.model.TripSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripTrendAnalyzerTest {

    /** A sample every 5 s; blinks accumulate at the given rate. */
    private fun trip(seconds: Int, blinksPerMin: (Int) -> Float, risk: (Int) -> Int = { 0 }): List<TripSample> {
        var blinks = 0f
        return (0..seconds step 5).map { t ->
            if (t > 0) blinks += blinksPerMin(t) * 5f / 60f
            TripSample(t, risk(t), 0f, blinks.toInt())
        }
    }

    @Test
    fun steadyBlinkRateIsReportedAsThatRate() {
        val series = TripTrendAnalyzer.blinkRateSeries(trip(300, { 15f }))
        assertTrue(series.isNotEmpty())
        assertEquals(15f, series.last().perMinute, 1.5f)
    }

    @Test
    fun noRateUntilThirtySecondsOfHistory() {
        assertTrue(TripTrendAnalyzer.blinkRateSeries(trip(25, { 15f })).isEmpty())
    }

    @Test
    fun shortTripHasNoTrend() {
        assertNull(TripTrendAnalyzer.analyze(trip(300, { 15f })))
    }

    @Test
    fun risingBlinkRateAndRiskShowAsPositiveChange() {
        val samples = trip(
            1800,
            { t -> if (t < 600) 12f else if (t < 1200) 16f else 24f },
            { t -> if (t < 900) 5 else 30 },
        )
        val trend = TripTrendAnalyzer.analyze(samples)
        assertNotNull(trend)
        assertTrue(trend!!.blinkRateLate > trend.blinkRateEarly)
        assertTrue(trend.riskLate > trend.riskEarly)
        assertTrue(trend.blinkRateChange!! > 0.5f)
    }

    @Test
    fun steadyTripShowsNearZeroChange() {
        val trend = TripTrendAnalyzer.analyze(trip(1800, { 15f }, { 3 }))
        assertEquals(0f, trend!!.blinkRateChange!!, 0.15f)
    }
}
