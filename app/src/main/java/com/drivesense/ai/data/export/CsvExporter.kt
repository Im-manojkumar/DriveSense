package com.drivesense.ai.data.export

import com.drivesense.ai.domain.model.TripDetail
import java.time.Instant

/**
 * Flattens trips and events into one CSV, one row per event (a trip without events gets one row with empty event
 * columns). Times are ISO-8601 UTC so the file loads cleanly into pandas, Excel or R.
 */
object CsvExporter {

    val HEADER = listOf(
        "trip_id", "trip_start_utc", "trip_duration_sec", "trip_avg_risk", "trip_peak_risk", "trip_total_alerts",
        "event_time_utc", "event_type", "event_severity", "event_alert_issued", "event_detail",
    )

    fun build(trips: List<TripDetail>): String {
        val out = StringBuilder()
        out.append(HEADER.joinToString(",")).append("\r\n")
        for (trip in trips) {
            val s = trip.summary
            val tripCols = listOf(
                s.id.toString(), Instant.ofEpochMilli(s.startTimeMillis).toString(), s.durationSec.toString(),
                s.averageRisk.toString(), s.maxRisk.toString(), s.totalAlerts.toString(),
            )
            if (trip.events.isEmpty()) {
                out.append((tripCols + List(5) { "" }).joinToString(",") { escape(it) }).append("\r\n")
            } else {
                for (e in trip.events) {
                    val row = tripCols + listOf(
                        Instant.ofEpochMilli(e.event.timeMillis).toString(),
                        e.event.type.name, e.event.level.name, e.alerted.toString(), e.event.detail,
                    )
                    out.append(row.joinToString(",") { escape(it) }).append("\r\n")
                }
            }
        }
        return out.toString()
    }

    internal fun escape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
}
