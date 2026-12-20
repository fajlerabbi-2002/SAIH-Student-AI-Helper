package com.example.studentaihelper.data.model

enum class AiStatus {
    NOT_REQUESTED,
    SUCCESS,
    LIMIT_REACHED,
    FAILED,
    OFFLINE;

    companion object {
        fun fromString(value: String?): AiStatus {
            return when (value?.trim()?.uppercase()) {
                "SUCCESS" -> SUCCESS
                "LIMIT_REACHED" -> LIMIT_REACHED
                "FAILED" -> FAILED
                "OFFLINE" -> OFFLINE
                else -> NOT_REQUESTED
            }
        }
    }
}
