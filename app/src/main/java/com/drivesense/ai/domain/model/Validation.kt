package com.drivesense.ai.domain.model

/** What the driver says they are doing, entered by hand in validation mode. */
enum class ValidationLabel(val title: String) {
    NORMAL("Normal"),
    DROWSY("Eyes closed"),
    YAWN("Yawning"),
    LOOKING_AWAY("Looking away"),
}

/** A stretch of the session with a known behaviour. Times are milliseconds from the start of the session. */
data class LabelSpan(val label: ValidationLabel, val startMs: Long, val endMs: Long)
