package app.leftover.ui.add

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.leftover.domain.SpokenTranscript

/**
 * Wraps Android's [SpeechRecognizer]. It uses the on-device recognizer when the phone has one (Android 13+) and otherwise
 * asks the system recognizer to prefer offline mode. Depending on the phone's speech service, audio may still be
 * processed by that service; Leftover itself never stores or sends audio.
 */
class SpeechController(private val context: Context, private val language: String, private val onFinalText: (String) -> Unit) {
    var listening by mutableStateOf(false)
        private set

    /** The mic is really open. Words said before this would be lost, so the page asks for a moment until then. */
    var ready by mutableStateOf(false)
        private set
    var partial by mutableStateOf("")
        private set

    /** How loud it is right now, 0 to 1, for the wave on screen. Nothing is kept. */
    var level by mutableFloatStateOf(0f)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    private var recognizer: SpeechRecognizer? = null
    private var said = SpokenTranscript()
    private val main = Handler(Looper.getMainLooper())
    private var retried = false

    val available: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun start() {
        retried = false
        open(onDevice = true)
    }

    private fun open(onDevice: Boolean) {
        message = null
        partial = ""
        said = SpokenTranscript()
        if (!available) {
            message = "Speech recognition isn't available on this phone. Type it instead."
            return
        }
        destroy()
        val created = if (onDevice && Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
        created.setRecognitionListener(listener)
        recognizer = created
        listening = true
        created.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                // Time to think between one entry and the next. A phone may ignore it; tapping stop always works.
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2_500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2_500L)
            },
        )
    }

    fun stop() {
        recognizer?.stopListening()
    }

    fun destroy() {
        main.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
        listening = false
        ready = false
    }

    fun permissionDenied() {
        message = "Leftover needs the microphone to hear you. You can allow it, or type the entry instead."
    }

    /** Hands over what was said and closes the mic, so nothing that arrives late can change it. */
    private fun finish() {
        val text = said.text
        destroy()
        if (text.isBlank()) message = NOT_HEARD else onFinalText(text)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { listening = true; ready = true }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            said.hear(partialResults.words())
            partial = said.text
        }

        override fun onResults(results: Bundle?) {
            said.hear(results.words())
            finish()
        }

        override fun onError(error: Int) {
            // Whatever was heard before it stopped is still worth checking.
            if (said.text.isNotBlank()) return finish()
            if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) return finish()
            val denied = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
            if (!retried && !denied) {
                // Busy from last time, or the on-device voice has no such language: once more, with the phone's usual service.
                retried = true
                ready = false
                main.postDelayed({ open(onDevice = error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) }, 350)
                return
            }
            destroy()
            message = if (denied) "Leftover needs the microphone to hear you." else "Speech recognition isn't working right now. You can type the entry instead."
        }
    }

    private fun Bundle?.words() = this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

    companion object { const val NOT_HEARD = "Didn't catch that. Try: \"Spent 200 on lunch today\"." }
}
