package com.example.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.DebateDefaults
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque
import java.util.Locale

private const val TAG = "DebateSpeechQueue"

data class SpeechItem(
    val id: String,
    val text: String,
    val voiceId: String
)

class DebateSpeechQueue(context: Context) {

    private val queue = ArrayDeque<SpeechItem>()
    private val lock = Any()
    private var isReady = false
    private var isSpeaking = false
    private var isShutdown = false

    private val _speakingId = MutableStateFlow<String?>(null)
    val speakingId: StateFlow<String?> = _speakingId.asStateFlow()

    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            synchronized(lock) {
                if (isShutdown) return@synchronized
                if (status == TextToSpeech.SUCCESS) {
                    isReady = true
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _speakingId.value = utteranceId
                        }

                        override fun onDone(utteranceId: String?) {
                            onUtteranceFinished(utteranceId)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            onUtteranceFinished(utteranceId)
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            Log.w(TAG, "TTS error ($errorCode) for utterance $utteranceId")
                            onUtteranceFinished(utteranceId)
                        }
                    })
                    processNextLocked()
                } else {
                    Log.w(TAG, "TextToSpeech initialization failed with status $status")
                }
            }
        }
    }

    fun enqueue(item: SpeechItem) {
        if (item.text.isBlank()) return
        synchronized(lock) {
            if (isShutdown) return
            queue.addLast(item)
            if (isReady && !isSpeaking) {
                processNextLocked()
            }
        }
    }

    fun speakNow(item: SpeechItem) {
        if (item.text.isBlank()) return
        synchronized(lock) {
            if (isShutdown) return
            queue.clear()
            tts?.stop()
            isSpeaking = false
            _speakingId.value = null
            queue.addLast(item)
            if (isReady) {
                processNextLocked()
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            queue.clear()
            tts?.stop()
            isSpeaking = false
            _speakingId.value = null
        }
    }

    fun shutdown() {
        synchronized(lock) {
            isShutdown = true
            isReady = false
            isSpeaking = false
            queue.clear()
            _speakingId.value = null
            tts?.stop()
            tts?.shutdown()
            tts = null
        }
    }

    private fun onUtteranceFinished(utteranceId: String?) {
        synchronized(lock) {
            if (_speakingId.value == utteranceId) {
                _speakingId.value = null
            }
            isSpeaking = false
            processNextLocked()
        }
    }

    private fun processNextLocked() {
        if (isShutdown || !isReady || isSpeaking) return
        val engine = tts ?: return
        val next = queue.pollFirst() ?: run {
            _speakingId.value = null
            return
        }

        val voiceOption = DebateDefaults.findVoice(next.voiceId)
        val locale = Locale.forLanguageTag(voiceOption.localeTag)
        engine.language = locale
        engine.setPitch(voiceOption.pitch)
        engine.setSpeechRate(voiceOption.speechRate)

        try {
            val matchingVoices = engine.voices
                ?.filter { !it.isNetworkConnectionRequired && it.locale.language == locale.language }
                .orEmpty()
            val countryMatches = matchingVoices.filter { it.locale.country == locale.country }
                .ifEmpty { matchingVoices }
            val chosen = if (countryMatches.size > 1) {
                val femaleHint = listOf("female", "sfg", "tpf", "iol", "sfb", "iob", "sfd")
                val maleHint = listOf("male", "iom", "tpm", "sfg", "iog", "sfe")
                val hints = if (voiceOption.preferFemale) femaleHint else maleHint
                countryMatches.firstOrNull { v ->
                    hints.any { h -> v.name.lowercase().contains(h) }
                } ?: countryMatches[Math.abs(voiceOption.id.hashCode()) % countryMatches.size]
            } else {
                countryMatches.firstOrNull()
            }
            if (chosen != null) {
                engine.voice = chosen
            }
        } catch (e: Exception) {
            Log.d(TAG, "Using default TTS voice for locale ${voiceOption.localeTag}", e)
        }

        val cleanText = next.text
            .replace(Regex("[*_`#]+"), "")
            .trim()
            .take(3900)

        isSpeaking = true
        _speakingId.value = next.id
        val result = engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, next.id)
        if (result == TextToSpeech.ERROR) {
            isSpeaking = false
            _speakingId.value = null
            processNextLocked()
        }
    }
}
