package com.drivesense.ai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.drivesense.ai.ui.theme.DriveColors
import com.drivesense.ai.utils.formatDuration

/**
 * A simple line chart with no chart library. [points] are (seconds into the trip, value). The y axis runs from 0 to
 * [yMax]; [guides] draws faint horizontal lines (for example the risk level boundaries).
 */
@Composable
fun LineChart(
    points: List<Pair<Int, Float>>,
    yMax: Float,
    color: Color,
    modifier: Modifier = Modifier,
    guides: List<Float> = emptyList(),
    height: Dp = 120.dp,
) {
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val w = size.width
            val h = size.height
            drawLine(DriveColors.CardBorder, Offset(0f, h), Offset(w, h), strokeWidth = 2f)
            for (g in guides) {
                val y = h - (g / yMax).coerceIn(0f, 1f) * h
                drawLine(DriveColors.CardBorder.copy(alpha = 0.6f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }
            if (points.size < 2) return@Canvas
            val x0 = points.first().first.toFloat()
            val span = (points.last().first - points.first().first).coerceAtLeast(1).toFloat()
            val path = Path()
            points.forEachIndexed { i, (t, v) ->
                val x = (t - x0) / span * w
                val y = h - (v / yMax).coerceIn(0f, 1f) * h
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color, style = Stroke(width = 4f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
            Text("0", style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary)
            Text(
                points.lastOrNull()?.let { formatDuration(it.first.toLong()) } ?: "",
                style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary,
            )
        }
    }
}
