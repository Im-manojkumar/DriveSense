package com.drivesense.ai.utils

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

fun Context.hasLocationPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

fun Context.hasFrontCamera(): Boolean =
    packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)

/** What can honestly be said about the face-analysis engine before monitoring starts. */
data class AiEngineStatus(val text: String, val ok: Boolean)

/**
 * The model loads when monitoring starts, so the dashboard reports whether it can: the model file is bundled
 * and this CPU is one MediaPipe's native library supports (arm64).
 */
fun Context.aiEngineStatus(): AiEngineStatus {
    val modelPresent = try {
        assets.open("face_landmarker.task").use { true }
    } catch (e: java.io.IOException) {
        false
    }
    return when {
        !modelPresent -> AiEngineStatus("Model file missing", false)
        "arm64-v8a" !in Build.SUPPORTED_ABIS -> AiEngineStatus("CPU not supported", false)
        else -> AiEngineStatus("Ready (on-device)", true)
    }
}

fun Context.openAppSettings() {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}
