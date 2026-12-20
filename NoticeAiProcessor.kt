package com.example.studentaihelper.ai

import com.example.studentaihelper.settings.PreferenceManager

class NoticeAiProcessor(
    private val aiService: FreeAIService,
    private val preferences: PreferenceManager
) {

    suspend fun summarizeNotice(
        title: String,
        category: String,
        content: String
    ): AiSummaryResult? {
        if (!preferences.isAiEnabled) {
            return null
        }

        aiService.updateApiKey(preferences.apiKey)
        return aiService.summarizeNotice(title, category, content)
    }
}
