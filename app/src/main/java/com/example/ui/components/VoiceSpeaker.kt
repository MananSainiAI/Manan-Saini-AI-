package com.example.ui.components

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

@Stable
class VoiceSpeaker(context: Context) {
    private val _speakingId = mutableStateOf<String?>(null)
    val speakingId: State<String?> = _speakingId

    private var ready = false
    private var jarvisProfileEnabled = true
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                applyVoiceProfile()
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        if (_speakingId.value == utteranceId) {
                            _speakingId.value = null
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (_speakingId.value == utteranceId) {
                            _speakingId.value = null
                        }
                    }
                })
            }
        }
    }

    private fun applyVoiceProfile() {
        val engine = tts ?: return
        if (!ready) return
        if (jarvisProfileEnabled) {
            val britishVoice = runCatching {
                engine.voices?.firstOrNull { voice ->
                    voice.locale.language == "en" &&
                        voice.locale.country.equals("GB", ignoreCase = true) &&
                        !voice.isNetworkConnectionRequired
                } ?: engine.voices?.firstOrNull { voice ->
                    voice.locale.language == "en" &&
                        voice.locale.country.equals("GB", ignoreCase = true)
                }
            }.getOrNull()
            if (britishVoice != null) {
                engine.voice = britishVoice
            } else {
                engine.language = Locale.UK
            }
            engine.setSpeechRate(0.99f)
            engine.setPitch(0.92f)
        } else {
            engine.language = Locale.getDefault()
            engine.setSpeechRate(1.02f)
            engine.setPitch(1.0f)
        }
    }

    fun setJarvisProfile(enabled: Boolean) {
        if (jarvisProfileEnabled == enabled) return
        jarvisProfileEnabled = enabled
        applyVoiceProfile()
    }

    fun toggleSpeak(id: String, rawMarkdown: String) {
        if (_speakingId.value == id) {
            stop()
            return
        }
        speakText(id, rawMarkdown)
    }

    fun speakText(id: String, rawMarkdown: String) {
        val engine = tts ?: return
        if (!ready) return
        val cleanText = rawMarkdown
            .replace(Regex("```[\\s\\S]*?```"), " Code block omitted. ")
            .replace(Regex("[#*_`>~]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(3800)
        if (cleanText.isBlank()) return
        _speakingId.value = id
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    fun stop() {
        tts?.stop()
        _speakingId.value = null
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        _speakingId.value = null
    }
}

@Composable
fun rememberVoiceSpeaker(): VoiceSpeaker {
    val context = LocalContext.current
    val speaker = remember(context) { VoiceSpeaker(context) }
    DisposableEffect(speaker) {
        onDispose { speaker.shutdown() }
    }
    return speaker
}
