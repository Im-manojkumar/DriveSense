package com.drivesense.ai.camera

import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.drivesense.ai.ai.DriverMonitoringPipeline
import com.drivesense.ai.ai.FaceLandmarkDetector
import com.drivesense.ai.domain.model.SessionConfig
import com.drivesense.ai.domain.model.FrameResult

/**
 * Receives frames on the analysis thread (already throttled by KEEP_ONLY_LATEST) and runs them through the
 * AI pipeline. The pipeline is created lazily on this thread because loading the model takes a moment.
 * Call [release] on the same executor before shutting it down.
 */
class ImageAnalyzer(
    private val context: Context,
    private val config: SessionConfig,
    private val onResult: (FrameResult) -> Unit,
    private val onStats: (FrameStats) -> Unit,
    private val onError: (String) -> Unit,
    /** Called once if the GPU delegate fails while running and the analyzer switched to CPU. */
    private val onGpuFallback: () -> Unit = {},
) : ImageAnalysis.Analyzer {

    private var pipeline: DriverMonitoringPipeline? = null
    private var initFailed = false
    @Volatile private var recalibrateRequested = false
    private var errorReported = false
    private var forceCpu = false
    private var gpuFallbackDone = false

    private var windowStartMs = SystemClock.elapsedRealtime()
    private var framesInWindow = 0
    private var processingNsInWindow = 0L

    override fun analyze(image: ImageProxy) {
        val startNs = System.nanoTime()
        var processed = false
        try {
            val p = pipeline ?: createPipeline() ?: return
            if (recalibrateRequested) {
                recalibrateRequested = false
                p.recalibrate()
            }
            onResult(p.process(image))
            processed = true
        } catch (e: Throwable) {
            onFrameFailed(e)
        } finally {
            // Always release the frame, otherwise CameraX stops delivering new ones.
            image.close()
        }

        // Only frames that were really analysed count toward FPS and timing; failed frames must not look like speed.
        if (processed) {
            framesInWindow++
            processingNsInWindow += System.nanoTime() - startNs
        }
        val now = SystemClock.elapsedRealtime()
        val elapsed = now - windowStartMs
        if (elapsed >= STATS_WINDOW_MS) {
            onStats(
                FrameStats(
                    fps = framesInWindow * 1000f / elapsed,
                    avgProcessingMs = if (framesInWindow > 0) processingNsInWindow / 1_000_000f / framesInWindow else 0f,
                    engine = pipeline?.engineName.orEmpty(),
                ),
            )
            framesInWindow = 0
            processingNsInWindow = 0
            windowStartMs = now
        }
    }

    private fun createPipeline(): DriverMonitoringPipeline? {
        if (initFailed) return null
        return try {
            DriverMonitoringPipeline(
                context,
                config.behavior,
                detector = FaceLandmarkDetector.create(context, config.useGpu && !forceCpu),
            ).also { pipeline = it }
        } catch (e: UnsatisfiedLinkError) {
            // MediaPipe ships native code for ARM only; x86 emulators cannot load it.
            initFailed = true
            reportOnce(
                "Face analysis is not supported on this CPU (${Build.SUPPORTED_ABIS.firstOrNull()}). " +
                    "MediaPipe needs an ARM device, such as a real phone. The camera preview still works.",
            )
            null
        } catch (e: Throwable) {
            initFailed = true
            reportOnce("AI model could not be loaded: ${e.message ?: e.javaClass.simpleName}")
            null
        }
    }

    /**
     * The GPU delegate can be created and still fail on the first real frame on some phones. Switch to the CPU for
     * the rest of the session instead of failing every frame. Any other failure is reported once.
     */
    private fun onFrameFailed(e: Throwable) {
        val p = pipeline
        if (p != null && p.engineName == "GPU" && !gpuFallbackDone) {
            gpuFallbackDone = true
            forceCpu = true
            try {
                p.close()
            } catch (ignored: Throwable) {
                // the failed GPU graph may not close cleanly; it is being discarded anyway
            }
            pipeline = null
            onGpuFallback()
        } else {
            reportOnce("Face analysis failed: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun reportOnce(message: String) {
        if (errorReported) return
        errorReported = true
        onError(message)
    }

    /** Safe to call from any thread; applied on the next frame. */
    fun requestRecalibration() {
        recalibrateRequested = true
    }

    fun release() {
        pipeline?.close()
        pipeline = null
    }

    private companion object {
        const val STATS_WINDOW_MS = 1000L
    }
}
