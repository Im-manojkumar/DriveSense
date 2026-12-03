package com.drivesense.ai.camera

import android.content.Context
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.drivesense.ai.domain.model.SessionConfig
import com.drivesense.ai.domain.model.FrameResult
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Owns the CameraX session: front camera preview + a low-resolution analysis stream.
 * Call [start] once and [stop] when leaving the screen; both must run on the main thread.
 */
class DriveCameraManager(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var analysisExecutor: ExecutorService? = null
    private var analysis: ImageAnalysis? = null
    private var analyzer: ImageAnalyzer? = null
    private var released = false

    fun start(
        lifecycleOwner: LifecycleOwner,
        config: SessionConfig,
        surfaceProvider: Preview.SurfaceProvider,
        onStarted: () -> Unit,
        onError: (String) -> Unit,
        onResult: (FrameResult) -> Unit,
        onStats: (FrameStats) -> Unit,
        onGpuFallback: () -> Unit = {},
    ) {
        released = false
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (released) return@addListener
            try {
                val provider = future.get()
                if (!provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    onError("No front camera was found on this device.")
                    return@addListener
                }

                // Same 4:3 aspect as the analysis stream, so landmarks line up with the preview.
                val preview = Preview.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                            .build(),
                    )
                    .build().also { it.setSurfaceProvider(surfaceProvider) }

                // 640x480 is enough for face landmarks and keeps per-frame cost low.
                // RGBA output is what MediaPipe's image wrapper consumes in Phase 3.
                val analysisUseCase = ImageAnalysis.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    Size(ANALYSIS_WIDTH, ANALYSIS_HEIGHT),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                                ),
                            )
                            .build(),
                    )
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()

                val executor = Executors.newSingleThreadExecutor()
                analysisExecutor = executor
                val imageAnalyzer = ImageAnalyzer(context, config, onResult, onStats, onError, onGpuFallback)
                analysisUseCase.setAnalyzer(executor, imageAnalyzer)
                analysis = analysisUseCase
                analyzer = imageAnalyzer

                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysisUseCase)
                cameraProvider = provider
                onStarted()
            } catch (e: Exception) {
                onError("Camera could not be started: ${e.message ?: e.javaClass.simpleName}")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun recalibrate() {
        analyzer?.requestRecalibration()
    }

    fun stop() {
        released = true
        cameraProvider?.unbindAll()
        cameraProvider = null
        analysis?.clearAnalyzer()
        analysis = null
        // Close the model on the analysis thread so it cannot race an in-flight frame.
        val imageAnalyzer = analyzer
        analyzer = null
        analysisExecutor?.let { executor ->
            if (imageAnalyzer != null) executor.execute { imageAnalyzer.release() }
            executor.shutdown()
        }
        analysisExecutor = null
    }

    private companion object {
        const val ANALYSIS_WIDTH = 640
        const val ANALYSIS_HEIGHT = 480
    }
}
