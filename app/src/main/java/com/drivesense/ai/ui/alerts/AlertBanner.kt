package com.drivesense.ai.ui.alerts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.drivesense.ai.alerts.AlertMessages
import com.drivesense.ai.alerts.AlertRecord
import com.drivesense.ai.domain.model.RiskLevel
import com.drivesense.ai.ui.theme.DriveColors
import java.text.DateFormat
import java.util.Date

fun RiskLevel.alertColor(): Color = when (this) {
    RiskLevel.SAFE -> DriveColors.Safe
    RiskLevel.ATTENTION -> DriveColors.Attention
    RiskLevel.WARNING -> DriveColors.Warning
    RiskLevel.HIGH_RISK -> DriveColors.HighRisk
}

fun RiskLevel.severityLabel(): String = when (this) {
    RiskLevel.SAFE -> "Info"
    RiskLevel.ATTENTION -> "Attention"
    RiskLevel.WARNING -> "Warning"
    RiskLevel.HIGH_RISK -> "High risk"
}

/**
 * Banner shown while an alert is active. Warnings and above use large type so they can be read in a glance, and the
 * banner is an assertive live region so a screen reader announces it as soon as it appears.
 */
@Composable
fun AlertBanner(alert: AlertRecord, modifier: Modifier = Modifier) {
    val color = alert.event.level.alertColor()
    val prominent = alert.event.level >= RiskLevel.WARNING
    val title = AlertMessages.titleFor(alert.event.type)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = LiveRegionMode.Assertive
                contentDescription = "${alert.event.level.severityLabel()} alert. $title. ${alert.event.detail}"
            },
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.20f),
        border = BorderStroke(2.dp, color),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(alert.event.level.severityLabel(), style = MaterialTheme.typography.labelLarge, color = color)
                Text(
                    DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(alert.event.timeMillis)),
                    style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary,
                )
            }
            Text(
                title,
                Modifier.padding(top = 4.dp),
                style = if (prominent) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleLarge,
            )
            Text(
                alert.event.detail,
                style = if (prominent) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                color = DriveColors.TextPrimary,
            )
            Text(
                buildString {
                    append(if (alert.spoken) "Voice: \"${alert.message}\"" else "Voice alert off or unavailable")
                    if (alert.toneSounded) append("  ·  Alarm tone")
                    if (alert.vibrated) append("  ·  Vibration")
                },
                Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary,
            )
        }
    }
}
