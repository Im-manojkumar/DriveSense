package com.drivesense.ai.alerts

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat

/** Reads vehicle speed from GPS for [DrivingGate]. Speed only: positions are neither stored nor sent anywhere. */
class SpeedMonitor(context: Context, private val onSpeed: (speedMps: Float) -> Unit) {

    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(LocationManager::class.java)
    private var listener: LocationListenerCompat? = null

    /** Returns false when speed cannot be read (permission missing, GPS off or unavailable). */
    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (listener != null) return true
        val m = manager ?: return false
        val granted = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted || !m.isProviderEnabled(LocationManager.GPS_PROVIDER)) return false
        val l = LocationListenerCompat { location -> if (location.hasSpeed()) onSpeed(location.speed) }
        return try {
            m.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, l, Looper.getMainLooper())
            listener = l
            true
        } catch (e: SecurityException) {
            false
        }
    }

    fun stop() {
        listener?.let { manager?.removeUpdates(it) }
        listener = null
    }
}
