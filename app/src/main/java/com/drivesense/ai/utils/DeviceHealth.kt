package com.drivesense.ai.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

data class DeviceHealth(
    val batteryPercent: Int = 100,
    val charging: Boolean = true,
    val overheating: Boolean = false,
) {
    val lowBattery: Boolean get() = !charging && batteryPercent <= LOW_BATTERY_PERCENT

    private companion object {
        const val LOW_BATTERY_PERCENT = 15
    }
}

/** Emits battery level and thermal state changes. Thermal status needs API 29+; older devices report false. */
fun deviceHealthFlow(context: Context): Flow<DeviceHealth> = callbackFlow {
    val appContext = context.applicationContext
    var current = DeviceHealth()

    fun batteryOf(intent: Intent?): DeviceHealth {
        if (intent == null) return current
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else current.batteryPercent
        return current.copy(batteryPercent = percent, charging = charging)
    }

    val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            current = batteryOf(intent)
            trySend(current)
        }
    }
    // ACTION_BATTERY_CHANGED is sticky, so this also returns the current state immediately.
    val sticky = ContextCompat.registerReceiver(
        appContext, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
    )
    current = batteryOf(sticky)
    trySend(current)

    var thermalListener: PowerManager.OnThermalStatusChangedListener? = null
    val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val listener = PowerManager.OnThermalStatusChangedListener { status ->
            current = current.copy(overheating = status >= PowerManager.THERMAL_STATUS_SEVERE)
            trySend(current)
        }
        thermalListener = listener
        powerManager.addThermalStatusListener(ContextCompat.getMainExecutor(appContext), listener)
    }

    awaitClose {
        appContext.unregisterReceiver(receiver)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            thermalListener?.let { powerManager.removeThermalStatusListener(it) }
        }
    }
}.distinctUntilChanged()
