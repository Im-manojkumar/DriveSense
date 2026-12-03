package com.drivesense.ai.domain

import com.drivesense.ai.domain.model.TripSample

/** A blink-rate reading: blinks per minute over the preceding window, at [offsetSec] into the trip. */
data class RatePoint(val offsetSec: Int, val perMinute: Float)

data class TripTrend(
    val blinkRateEarly: Float,
    val blinkRateLate: Float,
    val riskEarly: Float,
    val riskLate: Float,
) {
    /** Relative change in blink rate from the first to the last third; null when the early rate is near zero. */
    val blinkRateChange: Float? get() = if (blinkRateEarly >= 1f) (blinkRateLate - blinkRateEarly) / blinkRateEarly else null
}

/**
 * Turns a trip's samples into a blink-rate series and a first-third versus last-third comparison.
 * Rising blink rate and risk late in a long trip can accompany fatigue. This is indicative only, not a diagnosis.
 */
object TripTrendAnalyzer {
    const val WINDOW_SEC = 60
    const val MIN_WINDOW_SEC = 30
    const val MIN_TREND_TRIP_SEC = 600

    /** Trailing-window blink rate at each sample that has at least [MIN_WINDOW_SEC] of history. */
    fun blinkRateSeries(samples: List<TripSample>): List<RatePoint> {
        val out = ArrayList<RatePoint>()
        var start = 0
        for (i in samples.indices) {
            val now = samples[i]
            while (start < i && samples[start].offsetSec < now.offsetSec - WINDOW_SEC) start++
            val span = now.offsetSec - samples[start].offsetSec
            if (span >= MIN_WINDOW_SEC) {
                val blinks = (now.blinks - samples[start].blinks).coerceAtLeast(0)
                out += RatePoint(now.offsetSec, blinks * 60f / span)
            }
        }
        return out
    }

    /** Null for short trips (under 10 minutes) or when there is not enough data in each third. */
    fun analyze(samples: List<TripSample>): TripTrend? {
        if (samples.size < 6) return null
        val total = samples.last().offsetSec
        if (total < MIN_TREND_TRIP_SEC) return null
        val rates = blinkRateSeries(samples)
        val third = total / 3
        val earlyRates = rates.filter { it.offsetSec <= third }
        val lateRates = rates.filter { it.offsetSec >= total - third }
        val earlyRisk = samples.filter { it.offsetSec <= third }
        val lateRisk = samples.filter { it.offsetSec >= total - third }
        if (earlyRates.isEmpty() || lateRates.isEmpty() || earlyRisk.isEmpty() || lateRisk.isEmpty()) return null
        return TripTrend(
            blinkRateEarly = earlyRates.map { it.perMinute }.average().toFloat(),
            blinkRateLate = lateRates.map { it.perMinute }.average().toFloat(),
            riskEarly = earlyRisk.map { it.risk }.average().toFloat(),
            riskLate = lateRisk.map { it.risk }.average().toFloat(),
        )
    }
}
