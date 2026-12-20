package com.example.studentaihelper.utils

import com.example.studentaihelper.data.model.ImportanceLevel
import java.util.regex.Pattern

object ImportanceAnalyzer {

    private val HIGH_PRIORITY_KEYWORDS = listOf(
        "exam", "mid-term", "mid term", "final", "registration", "deadline",
        "result", "admit card", "class", "schedule", "routine", "semester",
        "payment", "tuition", "fee", "holiday", "offday", "off day", "orientation",
        "scholarship", "assignment", "reschedule", "postponement", "cancellation",
        "important", "urgent", "notice for students"
    )

    private val HIGH_PRIORITY_CATEGORIES = listOf(
        "exam related", "class related", "semester", "course related", "admission", "general", "offday"
    )

    private val LOW_PRIORITY_CATEGORIES = listOf(
        "tender", "procurement", "administrative"
    )

    fun analyzeImportance(title: String, category: String = ""): ImportanceLevel {
        val lowerTitle = title.lowercase()
        val lowerCategory = category.lowercase()

        // Explicit low priority category check
        if (LOW_PRIORITY_CATEGORIES.any { lowerCategory.contains(it) }) {
            return ImportanceLevel.LOW
        }

        // High priority check by keywords
        val keywordMatchCount = HIGH_PRIORITY_KEYWORDS.count { lowerTitle.contains(it) }
        if (keywordMatchCount >= 1 || HIGH_PRIORITY_CATEGORIES.any { lowerCategory.contains(it) }) {
            return ImportanceLevel.HIGH
        }

        return ImportanceLevel.MEDIUM
    }

    fun extractDeadline(text: String): String? {
        if (text.isEmpty()) return null

        // Regular expressions for detecting deadline phrases and dates
        val patterns = listOf(
            Pattern.compile("(?i)(deadline|last date|submit by|due date|closes on)[:\\s]+([0-9]{1,2}[\\s/-]+[A-Za-z0-9]+[\\s/-]+[0-9]{2,4})"),
            Pattern.compile("(?i)(deadline|last date|submit by|due date)[:\\s]+([0-9]{1,2}[.-/][0-9]{1,2}[.-/][0-9]{2,4})"),
            Pattern.compile("(?i)(by|until|before)\\s+([0-9]{1,2}\\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\s+[0-9]{2,4})")
        )

        for (pattern in patterns) {
            val matcher = pattern.matcher(text)
            if (matcher.find()) {
                val groupCount = matcher.groupCount()
                if (groupCount >= 2) {
                    return matcher.group(2)?.trim()
                } else if (groupCount >= 1) {
                    return matcher.group(1)?.trim()
                }
            }
        }

        return null
    }
}
