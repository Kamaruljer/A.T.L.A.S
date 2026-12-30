package com.atlas.assistant.ai

interface AIProvider {

    suspend fun generateReply(
        message: String
    ): String

}
