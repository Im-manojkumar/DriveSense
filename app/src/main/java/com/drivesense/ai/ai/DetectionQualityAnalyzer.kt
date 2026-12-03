package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.DetectionQuality

/**
 * Judges whether a frame is good enough to trust. Poor light, a backlit face or a tiny face make landmark and EAR
 * readings unreliable, so the app says so instead of silently working worse.
 */
object DetectionQualityAnalyzer {
    /** Mean brightness below this (0..255) is too dark. A backlit face reads dark here too. */
    const val LOW_BRIGHTNESS = 55f
    const val HIGH_BRIGHTNESS = 215f

    /** The face should span at least this fraction of the frame width. */
    const val MIN_FACE_WIDTH = 0.22f

    /** [brightness] below 0 means unknown; [faceWidthFraction] is null when no face was found. */
    fun classify(brightness: Float, faceWidthFraction: Float?): DetectionQuality = when {
        brightness in 0f..LOW_BRIGHTNESS -> DetectionQuality.LOW_LIGHT
        brightness > HIGH_BRIGHTNESS -> DetectionQuality.TOO_BRIGHT
        faceWidthFraction != null && faceWidthFraction < MIN_FACE_WIDTH -> DetectionQuality.FACE_TOO_SMALL
        else -> DetectionQuality.GOOD
    }
}
