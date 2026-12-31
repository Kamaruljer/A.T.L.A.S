
package com.atlas.assistant.ai

import com.atlas.assistant.data.ChatMessageEntity

interface AIProvider {

    suspend fun generateReply(
        message: String,
        history: List<ChatMessageEntity>
    ): String

}
