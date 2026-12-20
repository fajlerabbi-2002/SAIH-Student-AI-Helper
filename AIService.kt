package com.example.studentaihelper.ai

interface AIService {
    suspend fun summarizeNotice(title: String, category: String, content: String): AiSummaryResult
}
