package com.drivesense.ai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.drivesense.ai.ui.theme.DriveColors

/** Vector logo: a watchful eye inside a tracking ring. [ringSweep] in 0..1 animates the ring. */
@Composable
fun DriveSenseLogo(modifier: Modifier = Modifier, size: Dp = 120.dp, ringSweep: Float = 1f) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.035f
        val brush = Brush.linearGradient(
            colors = listOf(DriveColors.ElectricBlue, DriveColors.Cyan),
            start = Offset.Zero,
            end = Offset(w, h),
        )

        // Tracking ring
        drawArc(
            brush = brush,
            startAngle = -90f,
            sweepAngle = 360f * ringSweep.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(w - stroke, h - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )

        // Eye outline
        val eye = Path().apply {
            moveTo(w * 0.22f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.24f, w * 0.78f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.76f, w * 0.22f, h * 0.5f)
            close()
        }
        drawPath(eye, brush = brush, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Iris + pupil
        drawCircle(brush = brush, radius = w * 0.11f, center = center)
        drawCircle(color = DriveColors.Navy, radius = w * 0.045f, center = center)
    }
}
