
package com.atlas.assistant

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class AtlasVoiceCore(
    context: Context,
    private val onCommand: (String) -> Unit,
    private val onStatus: (String) -> Unit
) {

    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null

    private var active = false
    private var ready = false
    private var waitingForCommand = false
    private var speaking = false
    private var processing = false

    private val speechIntent = Intent(
        RecognizerIntent.ACTION_RECOGNIZE_SPEECH
    ).apply {
        putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        )
        putExtra(
            RecognizerIntent.EXTRA_LANGUAGE,
            "ms-MY"
        )
        putExtra(
            RecognizerIntent.EXTRA_PARTIAL_RESULTS,
            false
        )
        putExtra(
            RecognizerIntent.EXTRA_MAX_RESULTS,
            3
        )
    }

    // RecognitionListener diisytiharkan sebelum init.
    private val recognitionListener =
        object : RecognitionListener {

            override fun onReadyForSpeech(params: Bundle?) {
                onStatus(
                    if (waitingForCommand)
                        "Mendengar arahan"
                    else
                        "Menunggu panggilan ATLAS"
                )
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                restartListening()
            }

            override fun onResults(results: Bundle?) {

                val matches = results?.getStringArrayList(
                    SpeechRecognizer.RESULTS_RECOGNITION
                )

                val text = matches
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()

                if (text.isNotBlank()) {
                    processRecognizedText(text)
                } else {
                    restartListening()
                }
            }

            override fun onPartialResults(
                partialResults: Bundle?
            ) {}

            override fun onEvent(
                eventType: Int,
                params: Bundle?
            ) {}
        }

    init {

        if (SpeechRecognizer.isRecognitionAvailable(appContext)) {

            recognizer =
                SpeechRecognizer.createSpeechRecognizer(appContext)

            recognizer?.setRecognitionListener(
                recognitionListener
            )

        } else {
            onStatus("Pengecaman suara tidak tersedia")
        }

        tts = TextToSpeech(appContext) { result ->

            if (result == TextToSpeech.SUCCESS) {

                val language = tts?.setLanguage(
                    Locale("ms", "MY")
                )

                ready =
                    language != TextToSpeech.LANG_MISSING_DATA &&
                    language != TextToSpeech.LANG_NOT_SUPPORTED

                if (!ready) {
                    tts?.setLanguage(Locale.getDefault())
                    onStatus("Bahasa Melayu tidak tersedia")
                }

            } else {
                onStatus("Enjin suara gagal dimulakan")
            }
        }

        tts?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {

                override fun onStart(utteranceId: String?) {

                    handler.post {
                        speaking = true
                        onStatus("ATLAS sedang bercakap")
                    }
                }

                override fun onDone(utteranceId: String?) {

                    handler.post {
                        speaking = false

                        if (active && !processing) {
                            listen()
                        }
                    }
                }

                override fun onError(utteranceId: String?) {

                    handler.post {
                        speaking = false
                        restartListening()
                    }
                }
            }
        )
    }

    fun start() {

        if (recognizer == null) {
            onStatus("Pengecaman suara tidak tersedia")
            return
        }

        active = true
        waitingForCommand = false
        processing = false

        onStatus("Menunggu panggilan ATLAS")
        listen()
    }

    fun stop() {

        active = false
        waitingForCommand = false
        processing = false
        speaking = false

        handler.removeCallbacksAndMessages(null)

        recognizer?.cancel()
        tts?.stop()

        onStatus("Suara tidak aktif")
    }

    fun setProcessing(value: Boolean) {

        processing = value

        if (value) {
            waitingForCommand = false
            recognizer?.cancel()
            onStatus("ATLAS sedang berfikir")
        }
    }

    fun speakReply(message: String) {

        if (!active) return

        if (!ready) {
            onStatus("Enjin suara belum bersedia")
            restartListening()
            return
        }

        processing = false
        waitingForCommand = false
        speaking = true

        recognizer?.cancel()

        tts?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "ATLAS_REPLY"
        )
    }

    private fun listen() {

        if (!active || processing || speaking) return

        handler.postDelayed({

            if (!active || processing || speaking) {
                return@postDelayed
            }

            try {
                recognizer?.startListening(speechIntent)
            } catch (_: Exception) {
                restartListening()
            }

        }, 500)
    }

    private fun restartListening() {

        if (!active || processing || speaking) return

        handler.postDelayed({
            listen()
        }, 1200)
    }

    private fun detectWakeWord(text: String): String? {

        val normalized = text
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val wakeWords = listOf(
            "hey atlas",
            "hai atlas",
            "hi atlas",
            "atlas"
        )

        for (word in wakeWords) {

            val position = normalized.indexOf(word)

            if (position >= 0) {
                return normalized
                    .substring(position + word.length)
                    .trim()
            }
        }

        return null
    }

    private fun processRecognizedText(text: String) {

        if (!active || processing || speaking) return

        if (waitingForCommand) {

            waitingForCommand = false
            processing = true

            onStatus("Arahan diterima")
            onCommand(text)

            return
        }

        val command = detectWakeWord(text)

        if (command != null) {

            if (command.isNotBlank()) {

                processing = true

                onStatus("Arahan diterima")
                onCommand(command)

            } else {

                waitingForCommand = true

                onStatus("Ya, Tuan. Saya mendengar.")
                speakWakeResponse()
            }

        } else {
            restartListening()
        }
    }

    private fun speakWakeResponse() {

        if (!active) return

        if (ready) {

            speaking = true

            tts?.speak(
                "Ya, Tuan. Saya mendengar.",
                TextToSpeech.QUEUE_FLUSH,
                null,
                "ATLAS_WAKE"
            )

        } else {
            restartListening()
        }
    }

    fun release() {

        stop()

        recognizer?.destroy()
        recognizer = null

        tts?.shutdown()
        tts = null
    }
}
