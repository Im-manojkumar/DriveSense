package com.drivesense.ai.utils

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Shared between the monitoring screen and the activity, which has to decide about picture-in-picture. */
object SessionState {
    /** True while the monitoring screen has a running camera. */
    @Volatile var monitoring: Boolean = false

    /** The "floating window" setting, mirrored here because the activity reads it from a lifecycle callback. */
    @Volatile var pipEnabled: Boolean = true
}

/** True while the app is shown in the small floating window. Compose reads it to switch to the compact layout. */
object PipState {
    var inPip by mutableStateOf(false)
}
