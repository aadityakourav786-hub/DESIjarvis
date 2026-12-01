package com.example.system

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceAssistantManager"

data class VoiceOption(
    val name: String,
    val displayLabel: String,
    val localeTag: String,
    val isMaleLikely: Boolean
)

enum class ListeningMode {
    NONE,
    COMMAND,
    WAKE_WORD
}

class VoiceAssistantManager(
    private val context: Context,
    private val onCommandRecognized: (String) -> Unit,
    private val onWakeWordTriggered: (String) -> Unit,
    private val onVoiceError: (String) -> Unit
) : TextToSpeech.OnInitListener {

    private val mainHandler = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null

    private val _ttsReady = MutableStateFlow(false)
    val ttsReady: StateFlow<Boolean> = _ttsReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _listeningMode = MutableStateFlow(ListeningMode.NONE)
    val listeningMode: StateFlow<ListeningMode> = _listeningMode.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    private val _activeVoiceLabel = MutableStateFlow("Hindi Male (Default)")
    val activeVoiceLabel: StateFlow<String> = _activeVoiceLabel.asStateFlow()

    private var desiredVoiceName: String = ""
    private var desiredPitch: Float = 0.88f
    private var desiredRate: Float = 1.0f
    private var currentLanguageTag: String = "hi-IN"
    private var keepWakeWordActive: Boolean = false

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val hiLocale = Locale("hi", "IN")
            val result = tts?.setLanguage(hiLocale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale("en", "IN"))
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                    mainHandler.post {
                        if (keepWakeWordActive && _listeningMode.value == ListeningMode.NONE) {
                            startWakeWordCycle()
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                    mainHandler.post {
                        if (keepWakeWordActive && _listeningMode.value == ListeningMode.NONE) {
                            startWakeWordCycle()
                        }
                    }
                }
            })
            loadVoices()
            applyVoiceConfig(desiredVoiceName, desiredPitch, desiredRate)
            _ttsReady.value = true
        } else {
            Log.e(TAG, "TTS initialization failed with status $status")
            _ttsReady.value = false
        }
    }

    private fun loadVoices() {
        val voices = tts?.voices.orEmpty()
        val relevant = voices
            .filter { voice ->
                val lang = voice.locale.language.lowercase()
                lang == "hi" || (lang == "en" && voice.locale.country.equals("IN", ignoreCase = true))
            }
            .sortedWith(
                compareByDescending<Voice> { it.locale.language == "hi" }
                    .thenByDescending { isLikelyMaleVoice(it) }
                    .thenBy { it.name }
            )

        val options = relevant.map { voice ->
            val male = isLikelyMaleVoice(voice)
            val langLabel = if (voice.locale.language == "hi") "Hindi" else "Indian English"
            val tag = if (male) "Male" else "Standard"
            VoiceOption(
                name = voice.name,
                displayLabel = "$langLabel · $tag (${voice.name.takeLast(6)})",
                localeTag = voice.locale.toLanguageTag(),
                isMaleLikely = male
            )
        }
        _availableVoices.value = options
    }

    private fun isLikelyMaleVoice(voice: Voice): Boolean {
        val lower = voice.name.lowercase()
        val features = voice.features?.joinToString(" ")?.lowercase().orEmpty()
        // Common Google TTS Hindi male voice identifiers & feature flags
        return lower.contains("male") ||
            lower.contains("hid") ||
            lower.contains("hie") ||
            lower.contains("-b-") ||
            lower.contains("-d-") ||
            features.contains("male")
    }

    fun applyVoiceConfig(preferredVoiceName: String, pitch: Float, rate: Float) {
        desiredVoiceName = preferredVoiceName
        desiredPitch = pitch.coerceIn(0.6f, 1.4f)
        desiredRate = rate.coerceIn(0.6f, 1.5f)

        val engine = tts ?: return
        engine.setPitch(desiredPitch)
        engine.setSpeechRate(desiredRate)

        val voices = engine.voices.orEmpty()
        val chosen = if (preferredVoiceName.isNotBlank()) {
            voices.firstOrNull { it.name == preferredVoiceName }
        } else {
            // Auto-select best Hindi male voice
            voices.firstOrNull {
                it.locale.language.equals("hi", ignoreCase = true) && isLikelyMaleVoice(it)
            } ?: voices.firstOrNull {
                it.locale.language.equals("hi", ignoreCase = true)
            }
        }

        if (chosen != null) {
            engine.voice = chosen
            val tag = if (isLikelyMaleVoice(chosen)) "Hindi Male" else chosen.locale.displayLanguage
            _activeVoiceLabel.value = "$tag (${chosen.name.takeLast(6)})"
        } else {
            _activeVoiceLabel.value = "Hindi Male (Tuned Pitch)"
        }
    }

    fun speak(text: String) {
        if (!_ttsReady.value || text.isBlank()) return
        val cleanText = text
            .replace(Regex("[*#`~_]+"), " ")
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(900)

        if (cleanText.isBlank()) return

        // Pause wake word while speaking so Jarvis doesn't trigger itself
        if (_listeningMode.value == ListeningMode.WAKE_WORD) {
            stopRecognizerInternal(resetMode = true)
        }

        val utteranceId = UUID.randomUUID().toString()
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun setLanguageTag(tag: String) {
        currentLanguageTag = tag
    }

    fun startCommandListening(languageTag: String = currentLanguageTag) {
        currentLanguageTag = languageTag
        if (!hasRecordAudioPermission()) {
            onVoiceError("Microphone permission is required for voice commands.")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onVoiceError("Speech recognition service is not available on this device.")
            return
        }
        stopSpeaking()
        mainHandler.post {
            stopRecognizerInternal(resetMode = false)
            _listeningMode.value = ListeningMode.COMMAND
            _partialTranscript.value = ""
            startRecognizer(languageTag, isWakeWord = false)
        }
    }

    fun setWakeWordEnabled(enabled: Boolean, languageTag: String = currentLanguageTag) {
        currentLanguageTag = languageTag
        keepWakeWordActive = enabled
        mainHandler.post {
            if (enabled) {
                if (!hasRecordAudioPermission()) {
                    keepWakeWordActive = false
                    onVoiceError("Grant Microphone permission to enable 'Hello Radhe Radhe Bhai' wake word.")
                    return@post
                }
                if (_listeningMode.value == ListeningMode.NONE && !_isSpeaking.value) {
                    startWakeWordCycle()
                }
            } else {
                if (_listeningMode.value == ListeningMode.WAKE_WORD) {
                    stopRecognizerInternal(resetMode = true)
                }
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            stopRecognizerInternal(resetMode = true)
        }
    }

    private fun startWakeWordCycle() {
        if (!keepWakeWordActive || !hasRecordAudioPermission()) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return
        if (_isSpeaking.value) return

        stopRecognizerInternal(resetMode = false)
        _listeningMode.value = ListeningMode.WAKE_WORD
        _partialTranscript.value = ""
        startRecognizer(currentLanguageTag, isWakeWord = true)
    }

    private fun startRecognizer(languageTag: String, isWakeWord: Boolean) {
        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _rmsLevel.value = 0.1f
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                    _rmsLevel.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _rmsLevel.value = 0f
                }

                override fun onError(error: Int) {
                    _rmsLevel.value = 0f
                    if (isWakeWord) {
                        _listeningMode.value = ListeningMode.NONE
                        if (keepWakeWordActive &&
                            (error == SpeechRecognizer.ERROR_NO_MATCH ||
                                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                                error == SpeechRecognizer.ERROR_CLIENT)
                        ) {
                            mainHandler.postDelayed({ startWakeWordCycle() }, 450L)
                        } else if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            keepWakeWordActive = false
                            onVoiceError("Microphone permission denied for wake word.")
                        } else if (keepWakeWordActive) {
                            mainHandler.postDelayed({ startWakeWordCycle() }, 1200L)
                        }
                    } else {
                        _listeningMode.value = ListeningMode.NONE
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "Awaz samajh nahi aayi, dobara bolein."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Koi voice input nahi mila."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Speech recognition network error. Type karke bhi pooch sakte hain."
                            else -> "Voice input error ($error)."
                        }
                        onVoiceError(msg)
                        if (keepWakeWordActive) {
                            mainHandler.postDelayed({ startWakeWordCycle() }, 800L)
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    _rmsLevel.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val text = matches.firstOrNull().orEmpty().trim()
                    _partialTranscript.value = ""

                    if (isWakeWord) {
                        _listeningMode.value = ListeningMode.NONE
                        val trailing = extractWakeWordTrailingCommand(text)
                        if (trailing != null) {
                            onWakeWordTriggered(trailing)
                        } else if (keepWakeWordActive) {
                            mainHandler.postDelayed({ startWakeWordCycle() }, 300L)
                        }
                    } else {
                        _listeningMode.value = ListeningMode.NONE
                        if (text.isNotBlank()) {
                            onCommandRecognized(text)
                        } else {
                            onVoiceError("Kuch sunai nahi diya, please try again.")
                        }
                        if (keepWakeWordActive && !_isSpeaking.value) {
                            mainHandler.postDelayed({ startWakeWordCycle() }, 1200L)
                        }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (!isWakeWord) {
                        _partialTranscript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed starting SpeechRecognizer", e)
            _listeningMode.value = ListeningMode.NONE
            onVoiceError(e.localizedMessage ?: "Unable to start microphone.")
        }
    }

    private fun stopRecognizerInternal(resetMode: Boolean) {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        _rmsLevel.value = 0f
        if (resetMode) {
            _listeningMode.value = ListeningMode.NONE
            _partialTranscript.value = ""
        }
    }

    fun release() {
        keepWakeWordActive = false
        mainHandler.post {
            stopRecognizerInternal(resetMode = true)
        }
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    companion object {
        private val wakePatterns = listOf(
            "hello radhe radhe bhai",
            "radhe radhe bhai",
            "hello radhe radhe",
            "radhe radhe",
            "हेलो राधे राधे भाई",
            "राधे राधे भाई",
            "हेलो राधे राधे",
            "राधे राधे"
        )

        fun extractWakeWordTrailingCommand(transcript: String): String? {
            if (transcript.isBlank()) return null
            val normalized = transcript.lowercase()
                .replace(Regex("[,!.?]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()

            for (pattern in wakePatterns) {
                val idx = normalized.indexOf(pattern)
                if (idx >= 0) {
                    return normalized.substring(idx + pattern.length).trim()
                }
            }
            return null
        }
    }
}
