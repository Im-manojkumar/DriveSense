package com.drivesense.ai.ui.monitoring

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.drivesense.ai.domain.SetupCheck
import com.drivesense.ai.ui.components.CheckLine
import com.drivesense.ai.ui.components.DriveCard
import com.drivesense.ai.ui.theme.DriveColors

/** A dashed oval to frame the face in. Green once everything checks out. */
@Composable
fun FaceGuideOval(ready: Boolean) {
    val color = if (ready) DriveColors.Safe else DriveColors.TextPrimary.copy(alpha = 0.55f)
    Canvas(Modifier.fillMaxSize()) {
        val w = this.size.width * 0.58f
        val h = this.size.height * 0.34f
        drawOval(
            color = color,
            topLeft = Offset((this.size.width - w) / 2f, this.size.height * 0.40f - h / 2f),
            size = Size(w, h),
            style = Stroke(width = 5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 16f))),
        )
    }
}

/** Shown at the start of a session until the face is well placed. */
@Composable
fun SetupCard(check: SetupCheck, onSkip: () -> Unit, modifier: Modifier = Modifier) {
    DriveCard(modifier = modifier, accent = if (check.ready) DriveColors.Safe else DriveColors.CardBorder) {
        Text("Position your face", style = MaterialTheme.typography.titleLarge)
        Text(
            check.hint ?: "Looks good. Hold still while it calibrates.",
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = if (check.ready) DriveColors.Safe else DriveColors.TextSecondary,
        )
        Column {
            CheckLine("Face found", check.faceFound, if (check.faceFound) "Yes" else "No")
            CheckLine("Lighting", check.lightingOk, if (check.lightingOk) "Good" else "Adjust")
            CheckLine("Distance", check.distanceOk, if (check.distanceOk) "Good" else "Closer")
            CheckLine("Framing", check.inFrame && check.centered, if (check.inFrame && check.centered) "Good" else "Adjust")
        }
        TextButton(onClick = onSkip) { Text("Skip", color = DriveColors.TextSecondary) }
    }
}
