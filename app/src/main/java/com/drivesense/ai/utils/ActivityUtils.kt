package com.drivesense.ai.utils

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/** The hosting activity of a Compose context, which may be wrapped. Null if there is none. */
fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
