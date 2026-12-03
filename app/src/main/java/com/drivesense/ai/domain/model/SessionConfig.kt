package com.drivesense.ai.domain.model

/** Everything fixed at the start of a monitoring session. */
data class SessionConfig(
    val behavior: BehaviorConfig = BehaviorConfig(),
    /** Try the phone's GPU for face landmarks; falls back to CPU if it cannot be created. */
    val useGpu: Boolean = false,
)
