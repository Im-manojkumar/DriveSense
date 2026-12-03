package com.drivesense.ai.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import com.drivesense.ai.domain.model.Landmark
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import java.io.Closeable

/** [landmarks] is null when no face was found. [luma] is mean brightness (0..255) of the face area or the frame. */
data class Detection(val landmarks: List<Landmark>?, val luma: Float)

/**
 * Thin wrapper over MediaPipe Face Landmarker (VIDEO mode, synchronous, one face).
 * Not thread-safe: use from the single analysis thread only.
 */
class FaceLandmarkDetector private constructor(
    private val landmarker: FaceLandmarker,
    /** "GPU" or "CPU": what is actually running. */
    val delegateName: String,
) : Closeable {

    /** Landmarks of the first face (or null) plus the measured brightness. */
    fun detect(image: ImageProxy, timestampMs: Long): Detection {
        // The sensor image is sideways on a portrait phone. Rotate it upright ourselves so the returned
        // landmarks are unambiguously normalised to the upright image (width x height from the pipeline).
        val raw = image.toBitmap()
        val rotation = image.imageInfo.rotationDegrees
        val upright = if (rotation == 0) raw else {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also { raw.recycle() }
        }
        val mpImage = BitmapImageBuilder(upright).build()
        try {
            val result = landmarker.detectForVideo(mpImage, timestampMs)
            val face = result.faceLandmarks().firstOrNull()?.map { Landmark(it.x(), it.y(), it.z()) }
            val luma = if (face == null) {
                meanLuma(upright, 0f, 0f, 1f, 1f)
            } else {
                meanLuma(upright, face.minOf { it.x }, face.minOf { it.y }, face.maxOf { it.x }, face.maxOf { it.y })
            }
            return Detection(face, luma)
        } finally {
            mpImage.close()
        }
    }

    /** Mean luma over a coarse grid inside a normalised box: cheap enough to run on every frame. */
    private fun meanLuma(bitmap: Bitmap, left: Float, top: Float, right: Float, bottom: Float): Float {
        val w = bitmap.width
        val h = bitmap.height
        var sum = 0f
        for (i in 0 until GRID) {
            val y = ((top + (bottom - top) * (i + 0.5f) / GRID) * h).toInt().coerceIn(0, h - 1)
            for (j in 0 until GRID) {
                val x = ((left + (right - left) * (j + 0.5f) / GRID) * w).toInt().coerceIn(0, w - 1)
                val c = bitmap.getPixel(x, y)
                sum += 0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)
            }
        }
        return sum / (GRID * GRID)
    }

    override fun close() = landmarker.close()

    companion object {
        const val MODEL_ASSET = "face_landmarker.task"
        private const val GRID = 12

        /**
         * Throws if the model asset is missing or MediaPipe cannot load. With [useGpu], a GPU failure falls back
         * to CPU, so the GPU option can never make monitoring unavailable.
         */
        fun create(context: Context, useGpu: Boolean = false): FaceLandmarkDetector {
            if (useGpu) {
                try {
                    return build(context, Delegate.GPU)
                } catch (e: Throwable) {
                    // fall through to CPU
                }
            }
            return build(context, Delegate.CPU)
        }

        private fun build(context: Context, delegate: Delegate): FaceLandmarkDetector {
            val options = FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL_ASSET).setDelegate(delegate).build())
                .setRunningMode(RunningMode.VIDEO)
                .setNumFaces(1)
                .setMinFaceDetectionConfidence(0.5f)
                .setMinFacePresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .build()
            val landmarker = FaceLandmarker.createFromOptions(context.applicationContext, options)
            return FaceLandmarkDetector(landmarker, if (delegate == Delegate.GPU) "GPU" else "CPU")
        }
    }
}
