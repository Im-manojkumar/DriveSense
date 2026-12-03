package com.drivesense.ai.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import com.drivesense.ai.ui.components.RiskGauge
import com.drivesense.ai.ui.components.riskScoreLabel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.drivesense.ai.alerts.AlertMessages
import com.drivesense.ai.domain.model.TripEvent
import com.drivesense.ai.ui.alerts.alertColor
import com.drivesense.ai.ui.alerts.severityLabel
import com.drivesense.ai.ui.components.DriveCard
import com.drivesense.ai.ui.components.GradientBackground
import com.drivesense.ai.domain.TripTrendAnalyzer
import com.drivesense.ai.ui.components.LineChart
import com.drivesense.ai.ui.components.PrimaryButton
import com.drivesense.ai.domain.ValidationEvaluator
import com.drivesense.ai.domain.ValidationReport
import com.drivesense.ai.ui.components.StatTile
import com.drivesense.ai.ui.components.StatusRow
import com.drivesense.ai.ui.components.riskScoreColor
import com.drivesense.ai.ui.theme.DriveColors
import com.drivesense.ai.utils.formatDateTime
import com.drivesense.ai.utils.formatDuration
import com.drivesense.ai.utils.formatTime

/** Shown after Stop, and when opening a trip from history. Also the place to delete a single trip. */
@Composable
fun TripSummaryScreen(onBack: () -> Unit, viewModel: TripSummaryViewModel = viewModel()) {
    val detail by viewModel.trip.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }

    GradientBackground {
        val trip = detail
        if (trip == null) {
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(24.dp), verticalArrangement = Arrangement.Center) {
                Text("Trip not found.", style = MaterialTheme.typography.bodyLarge, color = DriveColors.TextSecondary)
                PrimaryButton("Back", onBack, Modifier.padding(top = 16.dp))
            }
            return@GradientBackground
        }
        val s = trip.summary

        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Trip summary", style = MaterialTheme.typography.labelMedium, color = DriveColors.TextSecondary)
                Text(formatDateTime(s.startTimeMillis), style = MaterialTheme.typography.headlineMedium)
            }
            item {
                DriveCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RiskGauge(
                            score = s.averageRisk,
                            color = riskScoreColor(s.averageRisk),
                            label = riskScoreLabel(s.averageRisk),
                            modifier = Modifier.padding(end = 18.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            StatusRow("Duration", formatDuration(s.durationSec), DriveColors.TextPrimary)
                            StatusRow("Peak risk", "${s.maxRisk}", riskScoreColor(s.maxRisk))
                            StatusRow("Alerts", "${s.totalAlerts}", DriveColors.TextPrimary)
                        }
                    }
                    Text(
                        "Average risk over the trip. A prototype indicator, not a medical score.",
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.labelSmall, color = DriveColors.TextTertiary,
                    )
                }
            }
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = DriveColors.Card, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(vertical = 14.dp)) {
                        EventCount("Drowsiness", s.drowsinessEvents, Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(36.dp).background(DriveColors.CardBorder).align(Alignment.CenterVertically))
                        EventCount("Distraction", s.distractionEvents, Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(36.dp).background(DriveColors.CardBorder).align(Alignment.CenterVertically))
                        EventCount("Yawning (est.)", s.yawningEvents, Modifier.weight(1f))
                    }
                }
            }
            if (trip.labels.isNotEmpty()) {
                item { ValidationCard(ValidationEvaluator.evaluate(trip.labels, trip.events.map { it.event }, s.startTimeMillis)) }
            }
            item {
                DriveCard {
                    Text("Risk over time", style = MaterialTheme.typography.labelMedium, color = DriveColors.TextSecondary)
                    if (trip.samples.size < 2) {
                        Text(
                            "Not enough data for a chart (trips under about 10 seconds, or saved before charts existed).",
                            Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        LineChart(
                            points = trip.samples.map { it.offsetSec to it.risk.toFloat() },
                            yMax = 100f,
                            color = DriveColors.Cyan,
                            guides = listOf(20f, 40f, 65f),
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Text(
                            "Guides mark ATTENTION (20), WARNING (40) and HIGH RISK (65).",
                            style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary,
                        )
                    }
                }
            }
            item {
                val rates = TripTrendAnalyzer.blinkRateSeries(trip.samples)
                val trend = TripTrendAnalyzer.analyze(trip.samples)
                DriveCard {
                    Text("Blink rate and fatigue trend", style = MaterialTheme.typography.labelMedium, color = DriveColors.TextSecondary)
                    if (rates.size < 2) {
                        Text(
                            "A blink-rate chart needs at least about a minute of data.",
                            Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        LineChart(
                            points = rates.map { it.offsetSec to it.perMinute },
                            yMax = maxOf(40f, rates.maxOf { it.perMinute }),
                            color = DriveColors.ElectricBlue,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Text(
                            "Blinks per minute, averaged over the previous minute.",
                            style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary,
                        )
                    }
                    Text(
                        when {
                            trend == null -> "A trend needs a trip of 10 minutes or more."
                            else -> {
                                val change = trend.blinkRateChange
                                val blink = if (change == null) {
                                    "Blink rate: %.0f per minute early, %.0f late.".format(trend.blinkRateEarly, trend.blinkRateLate)
                                } else {
                                    "Blink rate: %.0f per minute early, %.0f late (%+.0f%%).".format(
                                        trend.blinkRateEarly, trend.blinkRateLate, change * 100,
                                    )
                                }
                                blink + "  Average risk: %.0f early, %.0f late.".format(trend.riskEarly, trend.riskLate)
                            }
                        },
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Rising blink rate and risk late in a long trip can accompany fatigue. Indicative only, not a diagnosis.",
                        style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary,
                    )
                }
            }
            item {
                Text("Safety event timeline", style = MaterialTheme.typography.labelMedium, color = DriveColors.TextSecondary)
                if (trip.events.isEmpty()) {
                    Text(
                        "No unsafe behaviour was detected during this trip.",
                        Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            items(trip.events) { TimelineRow(it) }
            item {
                Text(
                    "Prototype risk indicator, not a medically validated score or a certified safety system.",
                    style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary,
                )
                PrimaryButton("Done", onBack, Modifier.padding(top = 8.dp))
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Delete this trip", color = DriveColors.HighRisk)
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this trip?") },
            text = { Text("It will be permanently removed from this phone.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; viewModel.delete(onBack) }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun EventCount(label: String, count: Int, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$count", style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary)
    }
}

@Composable
private fun ValidationCard(report: ValidationReport) {
    DriveCard {
        Text("Validation results", style = MaterialTheme.typography.labelMedium, color = DriveColors.TextSecondary)
        if (report.results.isEmpty() && report.normalMinutes == 0f) {
            Text(
                "No labelled stretch was long enough to judge. Hold each behaviour for at least 2 seconds.",
                Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            report.results.forEach { r ->
                val latency = r.meanLatencySec?.let { "  (avg %.1f s)".format(it) } ?: ""
                StatusRow(
                    r.label.title,
                    "${r.detected} of ${r.spans} detected$latency",
                    when {
                        r.detected == r.spans -> DriveColors.Safe
                        r.detected == 0 -> DriveColors.HighRisk
                        else -> DriveColors.Warning
                    },
                )
            }
            if (report.normalMinutes > 0f) {
                StatusRow(
                    "Normal: false alarms",
                    "${report.falseAlarms} in %.1f min".format(report.normalMinutes),
                    if (report.falseAlarms == 0) DriveColors.Safe else DriveColors.Warning,
                )
            }
        }
        if (report.skippedSpans > 0) {
            Text(
                "${report.skippedSpans} stretch(es) under 2 s were skipped.",
                Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.labelSmall, color = DriveColors.TextTertiary,
            )
        }
        Text(
            "Your own labels in one sitting. A useful check, not a clinical trial.",
            Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.labelSmall, color = DriveColors.TextTertiary,
        )
    }
}

@Composable
private fun TimelineRow(item: TripEvent) {
    val color = item.event.level.alertColor()
    DriveCard(accent = color) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(AlertMessages.titleFor(item.event.type), style = MaterialTheme.typography.titleMedium)
            Text(formatTime(item.event.timeMillis), style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary)
        }
        Text(item.event.detail, style = MaterialTheme.typography.bodyMedium, color = DriveColors.TextSecondary)
        Text(
            "${item.event.level.severityLabel()}  ·  " + if (item.alerted) "alert issued" else "no alert (cooldown or info)",
            style = MaterialTheme.typography.labelSmall, color = color,
        )
    }
}
