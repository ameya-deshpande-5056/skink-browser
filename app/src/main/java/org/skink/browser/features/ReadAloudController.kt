package org.skink.browser.features

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Lazy-initialized TextToSpeech controller for Read Aloud; releases engine immediately on stop().
 */
class ReadAloudController(private val appContext: Context) {
    private var tts: TextToSpeech? = null
    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    fun speak(text: String) {
        val clean = text.trim().take(12_000)
        if (clean.isEmpty()) return
        stop()
        _isSpeaking.value = true
        lateinit var engine: TextToSpeech
        engine = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine.language = Locale.getDefault()
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { stop() }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { stop() }
                })
                engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "skink_read_aloud")
            } else {
                stop()
            }
        }
        tts = engine
    }

    fun stop() {
        _isSpeaking.value = false
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
