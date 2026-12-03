package com.drivesense.ai.domain.model

data class TripSummary(
    val id: Long,
    val startTimeMillis: Long,
    val durationSec: Long,
    val averageRisk: Int,
    val maxRisk: Int,
    val drowsinessEvents: Int,
    val yawningEvents: Int,
    val distractionEvents: Int,
    /** Alerts actually issued (shown and, if enabled, spoken). */
    val totalAlerts: Int,
)

/** [alerted] is true when this event produced an alert rather than being suppressed by the cooldown. */
data class TripEvent(val event: SafetyEvent, val alerted: Boolean)

/**
 * One point of a trip's time series, recorded every few seconds. [blinks] is cumulative since the trip started;
 * blink rate is derived from differences, see TripTrendAnalyzer.
 */
data class TripSample(val offsetSec: Int, val risk: Int, val perclos: Float, val blinks: Int)

data class TripDetail(
    val summary: TripSummary,
    val events: List<TripEvent>,
    val samples: List<TripSample> = emptyList(),
    val labels: List<LabelSpan> = emptyList(),
)

/** Everything needed to save a finished monitoring session. */
data class FinishedTrip(
    val startTimeMillis: Long,
    val durationSec: Long,
    val averageRisk: Int,
    val maxRisk: Int,
    val events: List<TripEvent>,
    val totalAlerts: Int,
    val samples: List<TripSample> = emptyList(),
    val labels: List<LabelSpan> = emptyList(),
)
