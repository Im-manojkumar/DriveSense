package com.drivesense.ai.alerts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class VoiceStatus { INITIALIZING, READY, UNAVAILABLE }

/**
 * Android TextToSpeech wrapper. Speech is on-device (no internet needed if the engine has voice data).
 * Music is ducked while a warning plays. Call [shutdown] when done.
 */
class AudioAlertManager(context: Context) : AlertSpeaker {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private var tts: TextToSpeech? = null
    private var focusRequest: AudioFocusRequest? = null

    private val _status = MutableStateFlow(VoiceStatus.INITIALIZING)
    val status: StateFlow<VoiceStatus> = _status.asStateFlow()

    override val isReady: Boolean get() = _status.value == VoiceStatus.READY

    init {
        tts = TextToSpeech(appContext) { result ->
            if (result == TextToSpeech.SUCCESS) configure() else _status.value = VoiceStatus.UNAVAILABLE
        }
    }

    private fun configure() {
        val engine = tts ?: return
        if (!selectLanguage(engine)) {
            _status.value = VoiceStatus.UNAVAILABLE
            return
        }
        engine.setAudioAttributes(attributes)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = abandonFocus()

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = abandonFocus()
        })
        _status.value = VoiceStatus.READY
    }

    private fun selectLanguage(engine: TextToSpeech): Boolean {
        for (locale in listOf(Locale.getDefault(), Locale.US)) {
            val r = engine.setLanguage(locale)
            if (r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED) return true
        }
        return false
    }

    override fun speak(text: String, volume: Float): Boolean {
        val engine = tts
        if (engine == null || !isReady) return false
        requestFocus()
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
        }
        val ok = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "drivesense-${System.nanoTime()}") ==
            TextToSpeech.SUCCESS
        if (!ok) abandonFocus()
        return ok
    }

    private fun requestFocus() {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .build()
        focusRequest = request
        audioManager.requestAudioFocus(request)
    }

    private fun abandonFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        abandonFocus()
        _status.value = VoiceStatus.UNAVAILABLE
    }
}
