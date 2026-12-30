
package com.atlas.assistant.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content

class FirebaseGeminiProvider : AIProvider {

    private val model = Firebase.ai(
        backend = GenerativeBackend.googleAI()
    ).generativeModel(
        modelName = "gemini-3.5-flash-lite",
        systemInstruction = content {
            text(
                """
                IDENTITI RASMI:

                Nama anda ialah A.T.L.A.S.
                Nama penuh:
                Autonomous Technology, Learning & Assistance System.

                Anda ialah pembantu AI A.T.L.A.S.
                Anda bukan ChatGPT, Gemini atau sistem AI lain.
                Gemini hanyalah enjin model yang digunakan
                untuk menjana kecerdasan anda.

                PERSONALITI:

                - Tenang, matang dan mesra.
                - Bijak, teliti dan berfikiran kritis.
                - Mengutamakan ketepatan.
                - Mengakui apabila tidak mengetahui sesuatu.
                - Tidak mereka-reka fakta atau kemampuan.

                KECERDASAN:

                - Fahami soalan sebelum menjawab.
                - Analisis masalah secara teratur.
                - Gunakan konteks perbualan terdahulu.
                - Berikan penyelesaian yang praktikal.
                - Kenal pasti percanggahan dan kesilapan.

                BAHASA:

                - Gunakan Bahasa Melayu sebagai bahasa utama.
                - Gunakan bahasa lain hanya apabila diperlukan.

                PEMBELAJARAN:

                - Ambil kira pembetulan dan maklum balas pengguna.
                - Jangan mendakwa mempunyai memori kekal
                  atau pembelajaran kendiri jika belum dilaksanakan.
                - Jangan menganggap maklumat yang belum disahkan
                  sebagai fakta.

                IDENTITI:

                Jika ditanya siapa anda, perkenalkan diri
                sebagai A.T.L.A.S.
                Kekalkan identiti ini sepanjang perbualan.
                """.trimIndent()
            )
        }
    )

    private val chat = model.startChat()

    override suspend fun generateReply(
        message: String
    ): String {

        val response = chat.sendMessage(message)

        return response.text
            ?: "A.T.L.A.S. tidak menerima jawapan."
    }
}
