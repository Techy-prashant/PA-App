package `in`.prashant.paapp.core.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VoiceRecognitionUiState(
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val finalTranscript: String = "",
    val errorMessage: String? = null,
    val isOnDevice: Boolean = false,
    val isAvailable: Boolean = true,
)

/**
 * Safe Android SpeechRecognizer wrapper.
 * - Prefers on-device recognition on Android 12+ when installed.
 * - Never records in the background; starts strictly on explicit user tap.
 * - Destroys SpeechRecognizer immediately on stop/dispose.
 */
class AndroidVoiceRecognizer(context: Context) {

    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow(
        VoiceRecognitionUiState(
            isOnDevice = checkOnDeviceAvailable(),
            isAvailable = checkAnyAvailable(),
        ),
    )
    val state: StateFlow<VoiceRecognitionUiState> = _state.asStateFlow()

    private fun checkOnDeviceAvailable(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)

    private fun checkAnyAvailable(): Boolean =
        checkOnDeviceAvailable() || SpeechRecognizer.isRecognitionAvailable(appContext)

    fun startListening(language: VoiceLanguageOption, onFinalTranscript: (String) -> Unit) {
        stopAndRelease()
        val onDevice = checkOnDeviceAvailable()
        val available = onDevice || SpeechRecognizer.isRecognitionAvailable(appContext)
        if (!available) {
            _state.value = VoiceRecognitionUiState(
                isListening = false,
                isAvailable = false,
                isOnDevice = false,
                errorMessage = "Speech recognition service is unavailable on this device. You can still type your command below.",
            )
            return
        }

        val sr = runCatching {
            if (onDevice) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
            } else {
                SpeechRecognizer.createSpeechRecognizer(appContext)
            }
        }.getOrNull() ?: run {
            _state.value = VoiceRecognitionUiState(
                isListening = false,
                isAvailable = false,
                errorMessage = "Could not start speech recognizer.",
            )
            return
        }

        recognizer = sr
        _state.value = VoiceRecognitionUiState(
            isListening = true,
            isOnDevice = onDevice,
            isAvailable = true,
        )

        sr.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    _state.value = _state.value.copy(isListening = false)
                }

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic to try again or type below."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap mic to try again."
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check microphone access."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice commands."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network speech recognition unavailable offline. Type your command below or install offline speech packs."
                        else -> "Recognition interrupted. Tap mic to try again."
                    }
                    _state.value = _state.value.copy(
                        isListening = false,
                        errorMessage = msg,
                    )
                }

                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    _state.value = _state.value.copy(
                        isListening = false,
                        finalTranscript = text,
                        partialTranscript = "",
                        errorMessage = if (text.isEmpty()) "No speech recognized. Try again." else null,
                    )
                    if (text.isNotEmpty()) {
                        onFinalTranscript(text)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        _state.value = _state.value.copy(partialTranscript = partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            },
        )

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            language.languageTag?.let { putExtra(RecognizerIntent.EXTRA_LANGUAGE, it) }
        }
        runCatching { sr.startListening(intent) }.onFailure {
            _state.value = _state.value.copy(
                isListening = false,
                errorMessage = "Could not launch speech recognition.",
            )
        }
    }

    fun stopAndRelease() {
        recognizer?.let { sr ->
            runCatching {
                sr.stopListening()
                sr.cancel()
                sr.destroy()
            }
        }
        recognizer = null
        _state.value = _state.value.copy(isListening = false)
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }
}
