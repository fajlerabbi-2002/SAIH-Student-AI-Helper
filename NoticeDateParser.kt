package com.example.studentaihelper.utils

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object NoticeDateParser {

    private val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd",
        "MMM d, yyyy",
        "MMMM d, yyyy",
        "dd MMM yyyy",
        "d MMM yyyy",
        "dd-MM-yyyy",
        "dd/MM/yyyy",
        "MM/dd/yyyy"
    )

    fun parse(value: String): Long? {
        val normalized = value.trim().substringBefore('.').removeSuffix("Z")
        for (pattern in patterns) {
            val formatter = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("Asia/Dhaka")
            }
            val parsed = runCatching { formatter.parse(normalized) }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return null
    }
}
