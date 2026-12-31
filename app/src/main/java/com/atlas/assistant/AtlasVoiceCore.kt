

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

    // Keadaan sistem suara
    private var active = false
    private var conversationActive = false
    private var ready = false
    private var speaking = false
    private var processing = false
    private var listening = false
    private var released = false

    private var pendingSpeech: String? = null

    // Tempoh sebelum kembali ke Standby
    private val standbyTimeout = 30_000L

    private val standbyRunnable = Runnable {
        if (active && conversationActive &&
            !processing && !speaking && !released
        ) {
            conversationActive = false
            onStatus("Standby - Menunggu panggilan ATLAS")
            listen()
        }
    }

    private val listenRunnable = Runnable {
        if (active && !processing && !speaking &&
            !released && !listening
        ) {
            startRecognition()
        }
    }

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
            RecognizerIntent.EXTRA_MAX_RESULTS,
            3
        )
        putExtra(
            RecognizerIntent.EXTRA_PARTIAL_RESULTS,
            false
        )
    }

    private val recognitionListener =
        object : RecognitionListener {

            override fun onReadyForSpeech(params: Bundle?) {
                listening = true

                onStatus(
                    if (conversationActive)
                        "ATLAS aktif - Mendengar arahan"
                    else
                        "Standby - Menunggu panggilan ATLAS"
                )
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                listening = false
                onStatus("Memproses suara")
            }

            override fun onError(error: Int) {
                listening = false

                if (!active || processing || speaking || released) {
                    return
                }

                if (error ==
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                ) {
                    onStatus("Kebenaran mikrofon diperlukan")
                    stop()
                    return
                }

                if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                    handler.postDelayed({
                        listen()
                    }, 1500)
                    return
                }

                listen()
            }

            override fun onResults(results: Bundle?) {
                listening = false

                val matches = results?.getStringArrayList(
                    SpeechRecognizer.RESULTS_RECOGNITION
                )

                val text = matches?.firstOrNull()
                    ?.trim()
                    .orEmpty()

                if (text.isNotBlank()) {
                    processRecognizedText(text)
                } else {
                    listen()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}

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

            if (released) return@TextToSpeech

            if (result == TextToSpeech.SUCCESS) {

                var languageResult = tts?.setLanguage(
                    Locale("ms", "MY")
                ) ?: TextToSpeech.LANG_NOT_SUPPORTED

                if (languageResult ==
                    TextToSpeech.LANG_MISSING_DATA ||
                    languageResult ==
                    TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    languageResult = tts?.setLanguage(
                        Locale("ms")
                    ) ?: TextToSpeech.LANG_NOT_SUPPORTED
                }

                if (languageResult ==
                    TextToSpeech.LANG_MISSING_DATA ||
                    languageResult ==
                    TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    languageResult = tts?.setLanguage(
                        Locale.getDefault()
                    ) ?: TextToSpeech.LANG_NOT_SUPPORTED
                }

                ready =
                    languageResult != TextToSpeech.LANG_MISSING_DATA &&
                    languageResult != TextToSpeech.LANG_NOT_SUPPORTED

                if (!ready) {
                    onStatus("Bahasa suara tidak tersedia")
                }

                val pending = pendingSpeech
                pendingSpeech = null

                if (pending != null && ready && active) {
                    speakInternal(pending, "ATLAS_REPLY")
                } else if (active) {
                    listen()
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

                        if (active && !processing && !released) {

                            if (conversationActive) {
                                resetStandbyTimer()
                                onStatus("ATLAS aktif - Sedia menerima arahan")
                            } else {
                                onStatus("Standby - Menunggu panggilan ATLAS")
                            }

                            listen()
                        }
                    }
                }

                override fun onError(utteranceId: String?) {
                    handler.post {
                        speaking = false

                        if (active && !processing && !released) {
                            if (conversationActive) {
                                resetStandbyTimer()
                            }
                            listen()
                        }
                    }
                }
            }
        )
    }

    // Menghidupkan sistem suara
    fun start() {
        if (released || recognizer == null) {
            onStatus("Pengecaman suara tidak tersedia")
            return
        }

        if (active) return

        active = true
        conversationActive = false
        processing = false
        speaking = false
        listening = false

        onStatus("Standby - Menunggu panggilan ATLAS")
        listen()
    }

    // Mematikan sistem suara
    fun stop() {
        active = false
        conversationActive = false
        processing = false
        speaking = false
        listening = false

        handler.removeCallbacksAndMessages(null)

        recognizer?.cancel()
        tts?.stop()

        pendingSpeech = null

        onStatus("Suara tidak aktif")
    }

    // Mengawal proses AI
    fun setProcessing(value: Boolean) {
        if (released || !active) return

        processing = value

        if (value) {
            handler.removeCallbacks(standbyRunnable)
            handler.removeCallbacks(listenRunnable)

            listening = false
            recognizer?.cancel()

            onStatus("ATLAS sedang berfikir")

        } else {
            if (conversationActive) {
                resetStandbyTimer()
            }

            onStatus("ATLAS bersedia")
            listen()
        }
    }

    // Membaca jawapan AI
    fun speakReply(message: String) {
        if (!active || released || message.isBlank()) return

        processing = false
        listening = false

        handler.removeCallbacks(listenRunnable)
        recognizer?.cancel()

        if (!ready) {
            pendingSpeech = message
            onStatus("Menunggu enjin suara")
            return
        }

        speakInternal(message, "ATLAS_REPLY")
    }

    private fun speakInternal(
        message: String,
        utteranceId: String
    ) {
        if (!active || released || !ready) return

        speaking = true

        tts?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            null,
            utteranceId
        )
    }

    // Menjadualkan pendengaran
    private fun listen() {
        if (!active || processing || speaking ||
            released || recognizer == null
        ) return

        handler.removeCallbacks(listenRunnable)
        handler.postDelayed(listenRunnable, 500)
    }

    private fun startRecognition() {
        if (!active || processing || speaking ||
            released || listening
        ) return

        try {
            recognizer?.startListening(speechIntent)
        } catch (_: Exception) {
            listening = false

            handler.postDelayed({
                listen()
            }, 1500)
        }
    }

    // Membersihkan teks suara
    private fun normalizeText(text: String): String {
        return text
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    // Mengesan panggilan ATLAS
    private fun detectWakeWord(text: String): String? {
        val normalized = normalizeText(text)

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

    // Mengesan arahan tidur
    private fun isSleepCommand(text: String): Boolean {
        val normalized = normalizeText(text)

        return normalized == "tidur atlas" ||
            normalized == "atlas tidur" ||
            normalized == "hey atlas tidur" ||
            normalized == "hai atlas tidur" ||
            normalized == "sleep atlas" ||
            normalized == "standby atlas"
    }

    // Kembali ke Standby
    private fun returnToStandby() {
        conversationActive = false
        processing = false

        handler.removeCallbacks(standbyRunnable)
        handler.removeCallbacks(listenRunnable)

        recognizer?.cancel()
        listening = false

        onStatus("ATLAS kembali ke Standby")

        if (ready) {
            speakInternal(
                "Baik, Tuan. Saya kembali ke mod Standby.",
                "ATLAS_SLEEP"
            )
        } else {
            listen()
        }
    }

    // Mengira semula tempoh tidak aktif
    private fun resetStandbyTimer() {
        handler.removeCallbacks(standbyRunnable)

        if (conversationActive && active && !released) {
            handler.postDelayed(
                standbyRunnable,
                standbyTimeout
            )
        }
    }

    // Memproses suara yang dikenal pasti
    private fun processRecognizedText(text: String) {

        if (!active || processing || speaking || released) return

        val normalized = normalizeText(text)

        if (normalized.isBlank()) {
            listen()
            return
        }

        // Mod aktif: arahan biasa diterima
        if (conversationActive) {

            if (isSleepCommand(normalized)) {
                returnToStandby()
                return
            }

            processing = true
            handler.removeCallbacks(standbyRunnable)

            onStatus("Arahan diterima")
            onCommand(text)
            return
        }

        // Mod Standby: hanya panggilan ATLAS diterima
        val command = detectWakeWord(text)

        if (command != null) {

            conversationActive = true
            resetStandbyTimer()

            if (command.isNotBlank()) {

                processing = true
                handler.removeCallbacks(standbyRunnable)

                onStatus("ATLAS diaktifkan - Arahan diterima")
                onCommand(command)

            } else {

                onStatus("ATLAS diaktifkan")

                speakInternal(
                    "Ya, Tuan. Saya mendengar.",
                    "ATLAS_WAKE"
                )
            }

        } else {
            listen()
        }
    }

    // Membersihkan sumber sistem
    fun release() {
        if (released) return

        stop()
        released = true

        recognizer?.destroy()
        recognizer = null

        tts?.shutdown()
        tts = null

        pendingSpeech = null
    }
}
