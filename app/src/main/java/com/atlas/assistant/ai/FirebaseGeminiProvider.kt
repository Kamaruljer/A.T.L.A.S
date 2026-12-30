package com.atlas.assistant.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend

class FirebaseGeminiProvider : AIProvider {

    private val model = Firebase.ai(
        backend = GenerativeBackend.googleAI()
    ).generativeModel("gemini-3.5-flash-lite")

    override suspend fun generateReply(
        message: String
    ): String {

        val response = model.generateContent(message)

        return response.text
            ?: "Tiada jawapan diterima."
    }
}
