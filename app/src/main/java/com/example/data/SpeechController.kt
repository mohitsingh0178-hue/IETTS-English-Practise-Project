package com.example.data

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "SpeechController"

data class SpeechState(
    val isListening: Boolean = false,
    val isSpeakingTts: Boolean = false,
    val speakingId: String? = null,
    val rmsNormalized: Float = 0f,
    val partialTranscript: String = "",
    val speechAvailable: Boolean = true,
    val statusNotice: String? = null
)

class SpeechController(private val context: Context) {
    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var ttsInitializing = false
    private var pendingSpeak: (() -> Unit)? = null

    private val _state = MutableStateFlow(SpeechState())
    val state: StateFlow<SpeechState> = _state.asStateFlow()

    private var onFinalResultCallback: ((String) -> Unit)? = null

    private fun ensureTtsInitialized(onReady: () -> Unit) {
        if (ttsReady && textToSpeech != null) {
            onReady()
            return
        }
        pendingSpeak = onReady
        if (ttsInitializing) return
        ttsInitializing = true
        textToSpeech = TextToSpeech(appContext) { status ->
            ttsInitializing = false
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                textToSpeech?.language = Locale.US
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.value = _state.value.copy(
                            isSpeakingTts = true,
                            speakingId = utteranceId
                        )
                    }

                    override fun onDone(utteranceId: String?) {
                        _state.value = _state.value.copy(
                            isSpeakingTts = false,
                            speakingId = null
                        )
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.value = _state.value.copy(
                            isSpeakingTts = false,
                            speakingId = null
                        )
                    }
                })
                pendingSpeak?.invoke()
                pendingSpeak = null
            } else {
                pendingSpeak = null
            }
        }
    }

    fun speak(
        text: String,
        utteranceId: String = "tts_${System.currentTimeMillis()}",
        accent: AccentFocus = AccentFocus.AMERICAN,
        speechRate: Float = 1.0f
    ) {
        if (text.isBlank()) return
        ensureTtsInitialized {
            val locale = when (accent) {
                AccentFocus.BRITISH -> Locale.UK
                AccentFocus.AMERICAN -> Locale.US
                AccentFocus.AUSTRALIAN -> Locale("en", "AU")
            }
            textToSpeech?.language = locale
            textToSpeech?.setSpeechRate(speechRate.coerceIn(0.75f, 1.35f))
            textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }
    }

    fun stopSpeaking() {
        pendingSpeak = null
        textToSpeech?.stop()
        _state.value = _state.value.copy(isSpeakingTts = false, speakingId = null)
    }

    fun startListening(
        accent: AccentFocus = AccentFocus.AMERICAN,
        onFinalResult: (String) -> Unit
    ) {
        stopSpeaking()
        onFinalResultCallback = onFinalResult

        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _state.value = _state.value.copy(
                isListening = false,
                speechAvailable = false,
                statusNotice = "Voice recognition unavailable on this device. Use the keyboard button to type."
            )
            return
        }

        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _state.value = _state.value.copy(
                            isListening = true,
                            statusNotice = null
                        )
                    }

                    override fun onBeginningOfSpeech() = Unit

                    override fun onRmsChanged(rmsdB: Float) {
                        val norm = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                        _state.value = _state.value.copy(rmsNormalized = norm)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        _state.value = _state.value.copy(isListening = false, rmsNormalized = 0f)
                    }

                    override fun onError(error: Int) {
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — tap the mic or use keyboard."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out. Tap mic to speak again."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                            else -> "Voice input paused. You can tap mic again or type."
                        }
                        Log.w(TAG, "SpeechRecognizer error code=$error")
                        _state.value = _state.value.copy(
                            isListening = false,
                            rmsNormalized = 0f,
                            statusNotice = msg
                        )
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull().orEmpty().trim()
                        _state.value = _state.value.copy(
                            isListening = false,
                            rmsNormalized = 0f,
                            partialTranscript = ""
                        )
                        if (text.isNotBlank()) {
                            onFinalResultCallback?.invoke(text)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            _state.value = _state.value.copy(partialTranscript = partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, accent.bcp47)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            _state.value = _state.value.copy(isListening = true, statusNotice = null)
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            _state.value = _state.value.copy(
                isListening = false,
                statusNotice = "Microphone unavailable — tap keyboard to type your answer."
            )
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(isListening = false, rmsNormalized = 0f)
    }

    fun clearNotice() {
        _state.value = _state.value.copy(statusNotice = null)
    }

    fun release() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }
        textToSpeech = null
    }
}
