package com.drivesense.ai.ai

import android.content.Context
import androidx.camera.core.ImageProxy
import com.drivesense.ai.domain.model.BehaviorConfig
import com.drivesense.ai.domain.model.EyeConfig
import com.drivesense.ai.domain.model.EyeState
import com.drivesense.ai.domain.model.FaceAnalysis
import com.drivesense.ai.domain.model.FrameResult
import com.drivesense.ai.domain.model.Landmark
import kotlin.math.abs
import java.io.Closeable

/**
 * Frame in, result out: landmarks -> EAR / MAR / head pose -> temporal behaviour analysis -> risk.
 * Runs entirely on the camera analysis thread; the UI only receives immutable [FaceAnalysis] values.
 */
class DriverMonitoringPipeline(
    context: Context,
    config: BehaviorConfig = BehaviorConfig(),
    private val detector: FaceLandmarkDetector = FaceLandmarkDetector.create(context),
    // Keep the displayed long-closure counter on the same threshold as the drowsiness detector.
    private val eyes: EyeTrackingAnalyzer = EyeTrackingAnalyzer(EyeConfig(longClosureMs = config.drowsiness.longClosureMs)),
    private val mouth: YawningDetector = YawningDetector(),
    private val head: HeadPoseAnalyzer = HeadPoseAnalyzer(),
    private val gaze: GazeAnalyzer = GazeAnalyzer(),
    private val behavior: DriverBehaviorEngine = DriverBehaviorEngine(config),
) : Closeable {

    private var lastTimestampMs = -1L
    private var smoothedBrightness = -1f

    fun process(image: ImageProxy): FrameResult {
        val face = analyzeFace(image)
        return FrameResult(face, behavior.update(face))
    }

    private fun analyzeFace(image: ImageProxy): FaceAnalysis {
        val startNs = System.nanoTime()

        // MediaPipe VIDEO mode requires strictly increasing timestamps.
        var ts = image.imageInfo.timestamp / 1_000_000
        if (ts <= lastTimestampMs) ts = lastTimestampMs + 1
        lastTimestampMs = ts

        val rotated = image.imageInfo.rotationDegrees % 180 != 0
        val w = if (rotated) image.height else image.width
        val h = if (rotated) image.width else image.height

        val detection = detector.detect(image, ts)
        // Smoothed so a passing shadow does not flicker the warning.
        smoothedBrightness = if (smoothedBrightness < 0f) detection.luma else 0.85f * smoothedBrightness + 0.15f * detection.luma
        val landmarks = detection.landmarks
        if (landmarks == null) {
            eyes.onFaceLost()
            mouth.onFaceLost()
            return FaceAnalysis(
                ts, false, false, emptyList(), null, null, null, w, h, elapsedMs(startNs),
                brightness = smoothedBrightness,
                quality = DetectionQualityAnalyzer.classify(smoothedBrightness, null),
            )
        }
        val faceWidth = abs(landmarks[LandmarkIndices.FACE_EDGE_B].x - landmarks[LandmarkIndices.FACE_EDGE_A].x)

        val eyeMetrics = eyes.analyze(landmarks, w, h, ts)
        val headPose = head.analyze(landmarks)
        return FaceAnalysis(
            timestampMs = ts,
            faceDetected = true,
            faceFullyInFrame = isFullyInFrame(landmarks),
            landmarks = landmarks,
            eyes = eyeMetrics,
            mouth = mouth.analyze(landmarks, w, h, ts),
            head = headPose,
            gaze = gaze.analyze(landmarks, w, h, headPose, eyesOpen = eyeMetrics.state == EyeState.OPEN),
            imageWidth = w,
            imageHeight = h,
            inferenceMs = elapsedMs(startNs),
            brightness = smoothedBrightness,
            quality = DetectionQualityAnalyzer.classify(smoothedBrightness, faceWidth),
        )
    }

    /** "GPU" or "CPU". */
    val engineName: String get() = detector.delegateName

    /** Re-learn the driver's neutral head position and natural eye openness. */
    fun recalibrate() {
        eyes.recalibrate()
        head.recalibrate()
        gaze.recalibrate()
    }

    override fun close() = detector.close()

    private fun isFullyInFrame(l: List<Landmark>): Boolean =
        l.all { it.x in EDGE_MARGIN..(1f - EDGE_MARGIN) && it.y in EDGE_MARGIN..(1f - EDGE_MARGIN) }

    private fun elapsedMs(startNs: Long) = (System.nanoTime() - startNs) / 1_000_000f

    private companion object {
        const val EDGE_MARGIN = 0.01f
    }
}
