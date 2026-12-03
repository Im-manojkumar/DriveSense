package com.drivesense.ai.camera

/** Measured pipeline statistics over the last ~1 second window. */
data class FrameStats(
    val fps: Float,
    val avgProcessingMs: Float,
    /** "GPU" or "CPU" once the model is loaded. */
    val engine: String = "",
)
