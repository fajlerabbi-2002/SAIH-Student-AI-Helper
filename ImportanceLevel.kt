package com.example.studentaihelper.data.model

enum class ImportanceLevel {
    HIGH,
    MEDIUM,
    LOW;

    companion object {
        fun fromString(value: String?): ImportanceLevel {
            return when (value?.trim()?.uppercase()) {
                "HIGH" -> HIGH
                "MEDIUM" -> MEDIUM
                "LOW" -> LOW
                else -> MEDIUM
            }
        }
    }
}
