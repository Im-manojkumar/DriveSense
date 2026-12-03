package com.drivesense.ai.alerts

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator

/**
 * Vibration and alarm tone. The tone uses the alarm volume (not media volume), so it stays audible when music is
 * quiet. A device without a vibrator or a tone generator simply skips that effect.
 */
class AndroidAlertEffects(context: Context) : AlertEffects {

    private val vibrator: Vibrator? = context.applicationContext.getSystemService(Vibrator::class.java)
    private var tone: ToneGenerator? = null

    override fun vibrate(severe: Boolean) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val pattern = if (severe) longArrayOf(0, 600, 200, 600, 200, 600) else longArrayOf(0, 300)
        v.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    override fun playAlarmTone() {
        try {
            val generator = tone ?: ToneGenerator(AudioManager.STREAM_ALARM, 100).also { tone = it }
            generator.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, TONE_MS)
        } catch (e: RuntimeException) {
            // Some devices cannot create a tone generator; voice and vibration still work.
        }
    }

    fun release() {
        tone?.release()
        tone = null
        vibrator?.cancel()
    }

    private companion object {
        const val TONE_MS = 900
    }
}
