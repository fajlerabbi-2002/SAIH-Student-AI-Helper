package com.example.studentaihelper.ai

import com.example.studentaihelper.data.model.AiStatus
import com.example.studentaihelper.utils.ImportanceAnalyzer
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class FreeAIService(private var apiKey: String = "") : AIService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun updateApiKey(key: String) {
        this.apiKey = key
    }

    override suspend fun summarizeNotice(
        title: String,
        category: String,
        content: String
    ): AiSummaryResult = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        
        // If no API key provided, return heuristic local fallback
        if (trimmedKey.isEmpty()) {
            return@withContext generateLocalFallbackSummary(
                title, category, content, 
                "API Key not configured. Using local summary."
            )
        }

        try {
            val promptText = NoticePrompt.buildPrompt(title, category, content)
            val requestUrl = "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=$trimmedKey"

            val jsonBody = JsonObject().apply {
                add("contents", com.google.gson.JsonArray().apply {
                    add(JsonObject().apply {
                        add("parts", com.google.gson.JsonArray().apply {
                            add(JsonObject().apply {
                                addProperty("text", promptText)
                            })
                        })
                    })
                })
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val request = Request.Builder()
                .url(requestUrl)
                .post(jsonBody.toString().toRequestBody(mediaType))
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 429) {
                    return@withContext generateLocalFallbackSummary(
                        title, category, content,
                        "AI limit reached. Free AI usage limit has been reached.",
                        AiStatus.LIMIT_REACHED
                    )
                }

                if (!response.isSuccessful) {
                    return@withContext generateLocalFallbackSummary(
                        title, category, content,
                        "AI Service HTTP ${response.code}",
                        AiStatus.FAILED
                    )
                }

                val responseBodyStr = response.body?.string() ?: ""
                val parsedResult = parseGeminiResponse(responseBodyStr, title, category)
                return@withContext parsedResult
            }
        } catch (e: Exception) {
            return@withContext generateLocalFallbackSummary(
                title, category, content,
                "AI summary temporarily unavailable: ${e.localizedMessage}",
                AiStatus.FAILED
            )
        }
    }

    private fun parseGeminiResponse(jsonResponse: String, title: String, category: String): AiSummaryResult {
        return try {
            val rootObj = JsonParser.parseString(jsonResponse).asJsonObject
            val candidates = rootObj.getAsJsonArray("candidates")
            if (candidates != null && candidates.size() > 0) {
                val firstCandidate = candidates[0].asJsonObject
                val contentObj = firstCandidate.getAsJsonObject("content")
                val parts = contentObj.getAsJsonArray("parts")
                if (parts != null && parts.size() > 0) {
                    var rawText = parts[0].asJsonObject.get("text").asString.trim()
                    
                    // Clean code fence formatting if present
                    if (rawText.startsWith("```json")) {
                        rawText = rawText.removePrefix("```json").removeSuffix("```").trim()
                    } else if (rawText.startsWith("```")) {
                        rawText = rawText.removePrefix("```").removeSuffix("```").trim()
                    }

                    val jsonResult = JsonParser.parseString(rawText).asJsonObject
                    val importanceStr = jsonResult.get("importance")?.asString ?: ImportanceAnalyzer.analyzeImportance(title, category).name
                    val summaryStr = jsonResult.get("summary")?.asString ?: title
                    val deadlineStr = if (jsonResult.has("deadline") && !jsonResult.get("deadline").isJsonNull) jsonResult.get("deadline").asString else ImportanceAnalyzer.extractDeadline(title + " " + summaryStr)
                    val targetStr = if (jsonResult.has("targetStudents") && !jsonResult.get("targetStudents").isJsonNull) jsonResult.get("targetStudents").asString else "All BUBT Students"
                    val actionStr = if (jsonResult.has("requiredAction") && !jsonResult.get("requiredAction").isJsonNull) jsonResult.get("requiredAction").asString else null

                    return AiSummaryResult(
                        importance = importanceStr,
                        summary = summaryStr,
                        deadline = deadlineStr,
                        targetStudents = targetStr,
                        requiredAction = actionStr,
                        status = AiStatus.SUCCESS
                    )
                }
            }
            generateLocalFallbackSummary(title, category, "", "Failed to parse AI response")
        } catch (e: Exception) {
            generateLocalFallbackSummary(title, category, "", "AI parsing exception: ${e.message}")
        }
    }

    private fun generateLocalFallbackSummary(
        title: String,
        category: String,
        content: String,
        reason: String,
        status: AiStatus = AiStatus.FAILED
    ): AiSummaryResult {
        val importance = ImportanceAnalyzer.analyzeImportance(title, category).name
        val deadline = ImportanceAnalyzer.extractDeadline("$title $content")
        val summaryText = "BUBT has published a notice: \"$title\"."

        return AiSummaryResult(
            importance = importance,
            summary = summaryText,
            deadline = deadline,
            targetStudents = "BUBT Students",
            requiredAction = "Tap to view the original notice on BUBT website.",
            status = status,
            errorMessage = reason
        )
    }
}
