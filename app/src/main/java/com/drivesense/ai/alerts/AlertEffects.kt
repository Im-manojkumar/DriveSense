package com.drivesense.ai.alerts

/** Non-speech alert outputs, behind an interface so the escalation logic is unit-testable. */
interface AlertEffects {
    /** [severe] selects the long, repeated pattern instead of a single short buzz. */
    fun vibrate(severe: Boolean)

    /** Plays a loud tone on the alarm stream. */
    fun playAlarmTone()
}
