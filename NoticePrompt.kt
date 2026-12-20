package com.example.studentaihelper.ai

object NoticePrompt {

    fun buildPrompt(title: String, category: String, content: String): String {
        val truncatedContent = if (content.length > 2000) content.take(2000) + "..." else content
        return """
            You are an AI assistant for university students at BUBT (Bangladesh University of Business and Technology).
            Analyze the following notice and return a JSON object ONLY with no markdown formatting or extra text.
            
            Notice Title: $title
            Category: $category
            Notice Content: $truncatedContent
            
            Format of JSON response:
            {
              "importance": "HIGH" | "MEDIUM" | "LOW",
              "summary": "1-2 concise sentence Bengali or English summary of the notice",
              "deadline": "YYYY-MM-DD or date string if mentioned, else null",
              "targetStudents": "Who this notice is for, e.g. All Students, Fall 2026 Batch, else null",
              "requiredAction": "What student needs to do, else null"
            }
            
            Rules:
            1. Do NOT invent information or deadlines if not present in the notice text.
            2. If deadline is not found, set "deadline" to null.
            3. Keep summary short, helpful and accurate.
        """.trimIndent()
    }
}
