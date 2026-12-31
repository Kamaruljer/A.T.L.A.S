
package com.atlas.assistant

import android.content.Context
import android.content.Intent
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
    private var textToSpeech: TextToSpeech? = null

    private var isActive = false
    private var isReady = false
    private var isWaitingForCommand = false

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
            true
        )
        putExtra(
            RecognizerIntent.EXTRA_MAX_RESULTS,
            3
        )
    }

    init {
        if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(
                appContext
            )

            recognizer?.setRecognitionListener(
                recognitionListener
            )
        } else {
            onStatus("Pengecaman suara tidak tersedia")
        }

        textToSpeech = TextToSpeech(appContext) { result ->

            if (result == TextToSpeech.SUCCESS) {

                val languageResult = textToSpeech?.setLanguage(
                    Locale("ms", "MY")
                )

                isReady =
                    languageResult != TextToSpeech.LANG_MISSING_DATA &&
                    languageResult != TextToSpeech.LANG_NOT_SUPPORTED

                if (!isReady) {
                    textToSpeech?.setLanguage(Locale.US)
                    onStatus("Bahasa Melayu tidak tersedia")
                }
            }
        }
    }

    fun start() {

        if (recognizer == null) {
            onStatus("Pengecaman suara tidak tersedia")
            return
        }

        isActive = true
        isWaitingForCommand = false

        listen()
    }

    fun stop() {

        isActive = false
        isWaitingForCommand = false

        handler.removeCallbacksAndMessages(null)

        recognizer?.cancel()
        textToSpeech?.stop()

        onStatus("Suara tidak aktif")
    }

    fun speakReply(message: String) {

        if (!isActive) return

        onStatus("ATLAS sedang bercakap")

        if (!isReady) {
            onStatus("Sistem suara belum bersedia")
            return
        }

        textToSpeech?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "ATLAS_REPLY"
        )
    }

    private fun listen() {

        if (!isActive) return

        handler.postDelayed({

            if (isActive) {

                try {
                    recognizer?.startListening(speechIntent)
                    onStatus(
                        if (isWaitingForCommand)
                            "Mendengar arahan"
                        else
                            "Menunggu ATLAS"
                    )
                } catch (e: Exception) {
                    restartListening()
                }
            }

        }, 400)
    }

    private fun restartListening() {

        if (!isActive) return

        handler.postDelayed({
            listen()
        }, 1000)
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

    private val recognitionListener =
        object : RecognitionListener {

            override fun onReadyForSpeech(params: android.os.Bundle?) {}

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {

                restartListening()
            }

            override fun onResults(results: android.os.Bundle?) {

                val matches = results?.getStringArrayList(
                    SpeechRecognizer.RESULTS_RECOGNITION
                )

                val recognizedText = matches?.firstOrNull()
                    ?.trim()
                    .orEmpty()

                if (recognizedText.isBlank()) {
                    restartListening()
                    return
                }

                if (isWaitingForCommand) {

                    isWaitingForCommand = false

                    onStatus("Arahan diterima")
                    onCommand(recognizedText)

                } else {

                    val command = detectWakeWord(recognizedText)

                    if (command != null) {

                        isWaitingForCommand = true

                        onStatus("ATLAS diaktifkan")

                        if (command.isNotBlank()) {
                            isWaitingForCommand = false
                            onCommand(command)
                        } else {
                            speakWakeResponse()
                        }

                    } else {
                        restartListening()
                    }
                }
            }

            override fun onPartialResults(
                partialResults: android.os.Bundle?
            ) {}

            override fun onEvent(
                eventType: Int,
                params: android.os.Bundle?
            ) {}
        }

    private fun speakWakeResponse() {

        if (!isActive) return

        if (!isReady) {
            restartListening()
            return
        }

        textToSpeech?.speak(
            "Ya, Tuan. Saya mendengar.",
            TextToSpeech.QUEUE_FLUSH,
            null,
            "ATLAS_WAKE"
        )

        textToSpeech?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {

                override fun onStart(utteranceId: String?) {}

                override fun onDone(utteranceId: String?) {

                    if (utteranceId == "ATLAS_WAKE") {
                        handler.post {
                            listen()
                        }
                    }
                }

                override fun onError(utteranceId: String?) {
                    restartListening()
                }
            }
        )
    }

    fun release() {

        stop()

        recognizer?.destroy()
        recognizer = null

        textToSpeech?.shutdown()
        textToSpeech = null
    }
}
