package com.jayconnelly.teetime.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Speaks the cached schedule without Gemini. Used before Firebase is connected, and for the Read button. */
class ScheduleSpeaker(context: Context) : TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(context.applicationContext, this)
    private var ready = false

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        tts.language = Locale.US
        ready = true
    }

    fun speak(text: String) {
        if (!ready) return
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "schedule")
    }

    fun shutdown() {
        tts.shutdown()
    }
}
