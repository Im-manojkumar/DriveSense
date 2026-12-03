package com.drivesense.ai.ui.monitoring

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.runtime.Composable
import com.drivesense.ai.ai.LandmarkIndices
import com.drivesense.ai.domain.model.EyeState
import com.drivesense.ai.domain.model.FaceAnalysis
import com.drivesense.ai.ui.theme.DriveColors
import kotlin.math.max

/**
 * Draws the tracked landmarks over the preview. The preview is mirrored and cropped (FILL_CENTER),
 * the analysed image is neither, so x is flipped and the same scale/crop is applied here.
 */
@Composable
fun FaceOverlay(analysis: FaceAnalysis?, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        if (analysis == null || !analysis.faceDetected || analysis.landmarks.isEmpty()) return@Canvas

        val imgW = analysis.imageWidth.toFloat()
        val imgH = analysis.imageHeight.toFloat()
        val scale = max(size.width / imgW, size.height / imgH)
        val dx = (size.width - imgW * scale) / 2f
        val dy = (size.height - imgH * scale) / 2f

        fun point(i: Int): Offset {
            val l = analysis.landmarks[i]
            return Offset(dx + (1f - l.x) * imgW * scale, dy + l.y * imgH * scale)
        }

        val all = analysis.landmarks.indices.map(::point)
        drawPoints(all, PointMode.Points, DriveColors.Cyan.copy(alpha = 0.45f), 4f, StrokeCap.Round)

        val eyeColor: Color = if (analysis.eyes?.state == EyeState.CLOSED) DriveColors.HighRisk else DriveColors.Safe
        val eyePoints = (LandmarkIndices.LEFT_EYE + LandmarkIndices.RIGHT_EYE).map(::point)
        drawPoints(eyePoints, PointMode.Points, eyeColor, 9f, StrokeCap.Round)

        // Iris centres, so the driver can see the pupils being tracked.
        if (analysis.landmarks.size >= LandmarkIndices.IRIS_LANDMARK_COUNT) {
            val irisCenters = listOf(LandmarkIndices.RIGHT_IRIS_CENTER, LandmarkIndices.LEFT_IRIS_CENTER).map(::point)
            drawPoints(irisCenters, PointMode.Points, Color.White, 12f, StrokeCap.Round)
        }

        val mouthIdx = LandmarkIndices.MOUTH_VERTICAL_PAIRS.flatMap { it.toList() } +
            LandmarkIndices.MOUTH_LEFT_CORNER + LandmarkIndices.MOUTH_RIGHT_CORNER
        val mouthColor = if (analysis.mouth?.isOpen == true) DriveColors.Attention else DriveColors.ElectricBlue
        drawPoints(mouthIdx.map(::point), PointMode.Points, mouthColor, 9f, StrokeCap.Round)
    }
}
