package com.rehabbrace.app.exercise

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Built-in Android Voice Coach for hands-free guided elbow rehab.
 * Speaks calm step-by-step instructions (bend up, hold, lower slowly, safety warnings).
 */
class VoiceCoach(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    var muted: Boolean = false

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.US
                    tts?.setSpeechRate(0.95f)
                    ready = true
                }
            }
        } catch (_: Throwable) {}
    }

    fun speak(message: String, interrupt: Boolean = true) {
        if (muted || !ready) return
        try {
            val mode = if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts?.speak(message, mode, null, "e_rahab_${System.currentTimeMillis()}")
        } catch (_: Throwable) {}
    }

    fun stop() {
        try { tts?.stop() } catch (_: Throwable) {}
    }

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {}
        tts = null
        ready = false
    }
}
